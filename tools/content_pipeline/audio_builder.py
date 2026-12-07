"""Parallel, content-hash-cached offline Piper TTS -> 40 kbps mono MP3 builder.

Each AudioTask is a list of segments (accent, text, length_scale, pause_after_seconds).
Synthesizing turn-by-turn yields exact cumulative timestamps for listening transcripts.
Cache lives in tools/content_pipeline/cache/audio_cache/ (gitignored) so re-runs are instant.
"""
from __future__ import annotations

import hashlib
import io
import json
import multiprocessing as mp
import os
import re
import wave
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any

import lameenc

from common import CACHE_DIR, VOICES_DIR

AUDIO_CACHE_DIR = CACHE_DIR / "audio_cache"
BITRATE_KBPS = 40

_VOICE_FILES = {
    "US": ("en_US-amy-low.onnx", "en_US-amy-low.onnx.json"),
    "GB": ("en_GB-alan-low.onnx", "en_GB-alan-low.onnx.json"),
}

_LOCAL_VOICES: dict[str, Any] = {}


@dataclass
class Segment:
    accent: str  # "US" or "GB"
    text: str
    length_scale: float = 1.0
    pause_after: float = 0.35


@dataclass
class AudioTask:
    rel_path: str  # e.g. "audio/listening/lst_01_us.mp3"
    segments: list[Segment]
    meta: dict[str, Any] = field(default_factory=dict)  # caller data updated with timings

    @property
    def cache_key(self) -> str:
        payload = json.dumps(
            [(s.accent, s.text, round(s.length_scale, 3), round(s.pause_after, 3)) for s in self.segments],
            ensure_ascii=False,
            separators=(",", ":"),
        ) + f"|br{BITRATE_KBPS}"
        return hashlib.sha1(payload.encode("utf-8")).hexdigest()


@dataclass
class AudioResult:
    rel_path: str
    duration_seconds: float
    turn_starts: list[float]
    turn_durations: list[float]
    size_bytes: int


def _get_voice(accent: str) -> Any:
    accent = "GB" if accent.upper() in ("GB", "UK") else "US"
    if accent not in _LOCAL_VOICES:
        import warnings
        warnings.filterwarnings("ignore", category=DeprecationWarning)
        from piper import PiperVoice
        onnx_name, json_name = _VOICE_FILES[accent]
        _LOCAL_VOICES[accent] = PiperVoice.load(VOICES_DIR / onnx_name, VOICES_DIR / json_name)
    return _LOCAL_VOICES[accent]


def _clean_for_tts(text: str) -> str:
    s = text.replace("—", ", ").replace("–", " to ")
    s = re.sub(r"\[([^\]]+)\]", r"\1", s)
    s = re.sub(r"\s+", " ", s).strip()
    return s


def _render_task(task: AudioTask) -> tuple[AudioResult, dict[str, Any]]:
    AUDIO_CACHE_DIR.mkdir(parents=True, exist_ok=True)
    cache_mp3 = AUDIO_CACHE_DIR / f"{task.cache_key}.mp3"
    cache_meta = AUDIO_CACHE_DIR / f"{task.cache_key}.json"
    if cache_mp3.exists() and cache_meta.exists():
        info = json.loads(cache_meta.read_text(encoding="utf-8"))
        return (
            AudioResult(
                rel_path=task.rel_path,
                duration_seconds=info["duration"],
                turn_starts=info["turn_starts"],
                turn_durations=info["turn_durations"],
                size_bytes=cache_mp3.stat().st_size,
            ),
            task.meta,
        )

    from piper_tts import SynthesisConfig

    pcm_parts: list[bytes] = []
    turn_starts: list[float] = []
    turn_durations: list[float] = []
    sample_rate = 16000
    cursor_samples = 0

    for seg in task.segments:
        text = _clean_for_tts(seg.text)
        voice = _get_voice(seg.accent)
        sample_rate = voice.config.sample_rate
        buf = io.BytesIO()
        if text:
            with wave.open(buf, "wb") as wf:
                voice.synthesize_wav(
                    text,
                    wf,
                    syn_config=SynthesisConfig(
                        length_scale=seg.length_scale,
                        noise_scale=0.667,
                        noise_w_scale=0.8,
                        sentence_silence=0.18,
                    ),
                )
            raw_wav = buf.getvalue()
            pcm = raw_wav[44:] if raw_wav[:4] == b"RIFF" else b""
        else:
            pcm = b""

        # Trim trailing silence slightly so turn timings stay tight
        turn_starts.append(round(cursor_samples / sample_rate, 3))
        dur = len(pcm) / (sample_rate * 2)
        turn_durations.append(round(dur, 3))
        pcm_parts.append(pcm)
        cursor_samples += len(pcm) // 2
        if seg.pause_after > 0:
            gap_samples = int(seg.pause_after * sample_rate)
            pcm_parts.append(b"\x00\x00" * gap_samples)
            cursor_samples += gap_samples

    pcm_all = b"".join(pcm_parts)
    duration = len(pcm_all) / (sample_rate * 2)
    enc = lameenc.Encoder()
    enc.set_bit_rate(BITRATE_KBPS)
    enc.set_in_sample_rate(sample_rate)
    enc.set_channels(1)
    enc.set_quality(4)
    mp3_bytes = enc.encode(pcm_all) + enc.flush()
    tmp_path = cache_mp3.with_suffix(".tmp")
    tmp_path.write_bytes(mp3_bytes)
    os.replace(tmp_path, cache_mp3)
    info = {
        "duration": round(duration, 2),
        "turn_starts": turn_starts,
        "turn_durations": turn_durations,
    }
    cache_meta.write_text(json.dumps(info), encoding="utf-8")
    return (
        AudioResult(
            rel_path=task.rel_path,
            duration_seconds=info["duration"],
            turn_starts=turn_starts,
            turn_durations=turn_durations,
            size_bytes=len(mp3_bytes),
        ),
        task.meta,
    )


def synthesize_all(
    tasks: list[AudioTask],
    assets_root: Path,
    workers: int = 2,
    progress_every: int = 100,
) -> dict[str, AudioResult]:
    """Synthesize (or load from cache) all tasks and copy MP3s into assets_root / rel_path."""
    results: dict[str, AudioResult] = {}
    total = len(tasks)
    if total == 0:
        return results
    ctx = mp.get_context("fork")
    with ctx.Pool(processes=max(1, workers)) as pool:
        for i, (res, _meta) in enumerate(pool.imap_unordered(_render_task, tasks, chunksize=8), 1):
            results[res.rel_path] = res
            if i % progress_every == 0 or i == total:
                print(f"  [audio] {i}/{total} clips ready ({res.rel_path}, {res.duration_seconds:.1f}s)", flush=True)
    # Copy in deterministic order using task list -> cache_key
    for t in tasks:
        res = results[t.rel_path]
        dest = assets_root / t.rel_path
        dest.parent.mkdir(parents=True, exist_ok=True)
        src = AUDIO_CACHE_DIR / f"{t.cache_key}.mp3"
        if not dest.exists() or dest.stat().st_size != src.stat().st_size or dest.read_bytes()[:16] != src.read_bytes()[:16]:
            dest.write_bytes(src.read_bytes())
    return results
