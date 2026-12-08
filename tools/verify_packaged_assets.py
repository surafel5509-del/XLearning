#!/usr/bin/env python3
"""Verifies the *packaged* offline bundle in app/src/main/assets without raw source caches.

Checks:
  1. Every shard listed in seed/manifest.json exists, matches its compressedBytes and SHA-256,
     and gunzips to valid JSON with matching row counts.
  2. Runs content_pipeline.verify_seed.verify_all (enums, cross-shard foreign keys, MCQ answer
     validity, Amharic lint, FTS + DAO-equivalent SQLite queries) on the packaged shards.
  3. Every audio path referenced by vocabulary, listening, speaking, and pronunciation shards
     exists under app/src/main/assets/, is non-trivial, and starts with ID3 or an MPEG audio sync.
  4. Total MP3 count matches manifest.counts.audioClips and every MP3 is referenced.
  5. app/build.gradle.kts keeps `mp3` and `gz` in `noCompress` (required by AssetManager.openFd).
"""
from __future__ import annotations

import gzip
import hashlib
import json
import subprocess
import sys
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools" / "content_pipeline"))

from common import OUTPUT_DIR  # noqa: E402
from verify_seed import verify_all  # noqa: E402

SEED_DIR = ROOT / "app" / "src" / "main" / "assets" / "seed"
ASSETS_DIR = ROOT / "app" / "src" / "main" / "assets"


def load_list(shards: dict[str, Any], prefix: str) -> list[dict]:
    out: list[dict] = []
    for name in sorted(k for k in shards if k.startswith(prefix)):
        rows = shards[name]
        assert isinstance(rows, list), f"{name} must be a JSON list"
        out.extend(rows)
    return out


def collect_audio_paths(obj: Any, acc: set[str]) -> None:
    if isinstance(obj, dict):
        for k, v in obj.items():
            if isinstance(v, str) and (v.startswith("audio/") or v.endswith(".mp3")):
                acc.add(v.removeprefix("assets/"))
            else:
                collect_audio_paths(v, acc)
    elif isinstance(obj, list):
        for x in obj:
            collect_audio_paths(x, acc)


def looks_like_mp3(head: bytes) -> bool:
    if head.startswith(b"ID3"):
        return True
    # MPEG audio frame sync: 0xFFEx (MPEG1/2 Layer III typically 0xFFFB / 0xFFF3 / 0xFFE3)
    return len(head) >= 2 and head[0] == 0xFF and (head[1] & 0xE0) == 0xE0


def main() -> int:
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    errors: list[str] = []

    manifest = json.loads((SEED_DIR / "manifest.json").read_text(encoding="utf-8"))
    if len(manifest["shards"]) != manifest["totalShards"]:
        errors.append(f"totalShards={manifest['totalShards']} != {len(manifest['shards'])}")

    shards: dict[str, Any] = {}
    for entry in manifest["shards"]:
        p = SEED_DIR / entry["file"]
        if not p.exists():
            errors.append(f"Missing shard {entry['file']}")
            continue
        raw = p.read_bytes()
        if len(raw) != entry["compressedBytes"]:
            errors.append(f"{entry['file']}: bytes {len(raw)} != {entry['compressedBytes']}")
        digest = hashlib.sha256(raw).hexdigest()
        if digest != entry["sha256"]:
            errors.append(f"{entry['file']}: sha256 {digest} != {entry['sha256']}")
        try:
            decoded = gzip.decompress(raw)
            if "jsonSha256" in entry:
                if len(decoded) != entry["jsonBytes"]:
                    errors.append(f"{entry['file']}: jsonBytes {len(decoded)} != {entry['jsonBytes']}")
                jd = hashlib.sha256(decoded).hexdigest()
                if jd != entry["jsonSha256"]:
                    errors.append(f"{entry['file']}: jsonSha256 {jd} != {entry['jsonSha256']}")
            elif manifest.get("seedVersion", 1) >= 2:
                errors.append(f"{entry['file']}: missing jsonSha256 required for seedVersion >= 2")
            shards[entry["file"]] = json.loads(decoded.decode("utf-8"))
        except Exception as e:  # noqa: BLE001
            errors.append(f"{entry['file']}: cannot gunzip/parse: {e}")

    curriculum = shards.get("curriculum.json.gz", {})
    grammar = shards.get("grammar.json.gz", {})
    translator = shards.get("translator_pack.json.gz", {})
    all_qs = load_list(shards, "questions_")
    phrases = load_list(shards, "phrases_")
    vocab = load_list(shards, "vocab_")
    exams = shards.get("exams.json.gz", [])
    lessons = shards.get("lessons.json.gz", [])
    readings = shards.get("reading.json.gz", [])
    listenings = shards.get("listening.json.gz", [])
    speakings = shards.get("speaking.json.gz", [])
    pron = shards.get("pronunciation.json.gz", [])
    gram = grammar.get("topics", [])
    units = curriculum.get("units", [])

    counts = manifest["counts"]
    actual_counts = {
        "levels": len(curriculum.get("levels", [])),
        "units": len(units),
        "lessons": len(lessons),
        "coreLessons": sum(1 for l in lessons if l.get("track") == "CORE"),
        "trackLessons": sum(1 for l in lessons if l.get("track") != "CORE"),
        "grammarTopics": len(gram),
        "grammarGlossary": len(grammar.get("glossary", [])),
        "readingPassages": len(readings),
        "listeningTracks": len(listenings),
        "speakingScenarios": len(speakings),
        "pronunciationItems": len(pron),
        "phrases": len(phrases),
        "vocabulary": len(vocab),
        "questions": len(all_qs),
        "exams": len(exams),
        "achievements": len(curriculum.get("achievements", [])),
        "translatorPhrases": len(translator.get("phraseBankEnToAm", {})),
    }
    for k, v in actual_counts.items():
        if counts.get(k) != v:
            errors.append(f"manifest.counts.{k}={counts.get(k)} != actual {v}")

    # Audio audit across every packaged content shard
    referenced: set[str] = set()
    for data in (vocab, listenings, speakings, pron, lessons):
        collect_audio_paths(data, referenced)
    # Mirrors SpeakingScenarioDto.toEntity() + SpeakingScenarioEntity.turnAudio():
    # full-dialogue clips follow audio/speaking/{id}_{accent}.mp3, and turn clips are US/GB twins.
    for sc in speakings:
        for accent in ("us", "gb"):
            referenced.add(f"audio/speaking/{sc['id']}_{accent}.mp3")
        for turn in sc.get("dialogue", []):
            base = turn.get("audioPath")
            if isinstance(base, str) and base.endswith(("_us.mp3", "_gb.mp3")):
                stem = base.rsplit("_", 1)[0]
                referenced.add(f"{stem}_us.mp3")
                referenced.add(f"{stem}_gb.mp3")

    mp3s = {str(p.relative_to(ASSETS_DIR)).replace("\\", "/") for p in (ASSETS_DIR / "audio").rglob("*.mp3")}
    total_audio_bytes = 0
    for rel in sorted(referenced):
        fp = ASSETS_DIR / rel
        if not fp.exists():
            errors.append(f"Missing audio asset: {rel}")
            continue
        size = fp.stat().st_size
        total_audio_bytes += size
        if size < 200:
            errors.append(f"Suspiciously tiny MP3 ({size} B): {rel}")
        with fp.open("rb") as fh:
            if not looks_like_mp3(fh.read(3)):
                errors.append(f"Invalid MP3 header: {rel}")

    missing_from_disk = referenced - mp3s
    orphans = mp3s - referenced
    for m in sorted(missing_from_disk)[:20]:
        errors.append(f"Referenced but absent on disk: {m}")
    for o in sorted(orphans)[:20]:
        errors.append(f"Unreferenced bundled MP3: {o}")
    if counts.get("audioClips") != len(mp3s):
        errors.append(f"audioClips={counts.get('audioClips')} != {len(mp3s)} MP3s on disk")

    # Speaking turnAudio() resolves accent twins by suffix; enforce 1:1 US/GB pairing on disk.
    speaking_mp3s = {m for m in mp3s if m.startswith("audio/speaking/")}
    for m in sorted(speaking_mp3s):
        if m.endswith("_us.mp3") and m[:-7] + "_gb.mp3" not in speaking_mp3s:
            errors.append(f"Speaking US clip lacks GB twin: {m}")
        elif m.endswith("_gb.mp3") and m[:-7] + "_us.mp3" not in speaking_mp3s:
            errors.append(f"Speaking GB clip lacks US twin: {m}")

    gradle_text = (ROOT / "app" / "build.gradle.kts").read_text(encoding="utf-8")
    if '"mp3"' not in gradle_text or '"gz"' not in gradle_text:
        errors.append("app/build.gradle.kts must keep mp3 and gz in packaging.resources.noCompress")

    import re
    manifest_txt = (ROOT / "app" / "src" / "main" / "AndroidManifest.xml").read_text(encoding="utf-8")
    manifest_no_comments = re.sub(r"<!--.*?-->", "", manifest_txt, flags=re.S)
    if "android.permission.INTERNET" in manifest_no_comments:
        errors.append("AndroidManifest.xml must NOT declare INTERNET permission")

    report = verify_all(
        manifest, all_qs, exams, lessons, units, vocab, phrases, gram,
        readings, listenings, speakings, pron, {rel: True for rel in referenced},
    )
    errors.extend(report.get("errors", []))

    # Illustration bundle: deterministic order, folder integrity, A-Z/digit coverage, sense-checked wordIds,
    # bilingual gloss completeness, and exclusion of watermarked / unsafe uploads from app/src/main/assets.
    illus_run = subprocess.run(
        [sys.executable, str(ROOT / "tools" / "illustrations" / "organize_illustrations.py"), "--verify"],
        cwd=str(ROOT), capture_output=True, text=True,
    )
    if illus_run.stdout.strip():
        print("[illustrations]", illus_run.stdout.strip())
    if illus_run.returncode != 0:
        for line in illus_run.stderr.strip().splitlines():
            errors.append(line)
        if not illus_run.stderr.strip():
            errors.append(f"Illustration verifier exited {illus_run.returncode}")
    illus_manifest = json.loads((ASSETS_DIR / "illustrations" / "manifest.json").read_text(encoding="utf-8"))

    summary = {
        "status": "PASS" if not errors else "FAIL",
        "seedVersion": manifest["seedVersion"],
        "shardsVerified": len(shards),
        "counts": actual_counts,
        "illustrations": {
            "totalUploaded": illus_manifest["totalUploaded"],
            "shipped": illus_manifest["shippedCount"],
            "excluded": illus_manifest["excludedCount"],
            "senseCheckedWordIds": len({r["wordId"] for r in illus_manifest["items"] if r["shipped"] and r["wordId"]}),
            "quizConcepts": len({r["concept"] for r in illus_manifest["items"] if r["quizEligible"]}),
        },
        "audio": {
            "mp3OnDisk": len(mp3s),
            "referencedClips": len(referenced),
            "orphans": len(orphans),
            "megabytes": round(total_audio_bytes / 1e6, 2),
        },
        "amharicLintNotes": report.get("amharicLintNotes"),
        "warnings": len(report.get("warnings", [])),
        "errors": errors,
    }
    (OUTPUT_DIR / "packaged_assets_report.json").write_text(
        json.dumps(summary, ensure_ascii=False, indent=2), encoding="utf-8"
    )
    print(
        f"[packaged-assets] {summary['status']} shards={len(shards)} "
        f"vocab={actual_counts['vocabulary']} questions={actual_counts['questions']} "
        f"mp3={len(mp3s)} ({summary['audio']['megabytes']} MB) "
        f"amharicLintNotes={summary['amharicLintNotes']} errors={len(errors)}"
    )
    for e in errors[:25]:
        print("  ERROR:", e)
    return 1 if errors else 0


if __name__ == "__main__":
    raise SystemExit(main())
