"""Shared utilities for the English Master Academy content pipeline."""
from __future__ import annotations

import ctypes
import gzip
import hashlib
import json
import re
import unicodedata
import zipfile
from collections import defaultdict
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any

import espeakng_loader

ROOT = Path(__file__).resolve().parents[2]
PIPELINE_DIR = Path(__file__).resolve().parent
CACHE_DIR = PIPELINE_DIR / "cache"
RAW_DIR = CACHE_DIR / "raw_sources"
VOICES_DIR = CACHE_DIR / "voices"
OUTPUT_DIR = PIPELINE_DIR / "output"
ASSETS_DIR = ROOT / "app" / "src" / "main" / "assets"
SEED_ASSETS_DIR = ASSETS_DIR / "seed"
AUDIO_ASSETS_DIR = ASSETS_DIR / "audio"

CEFR_ORDER = ["PRE_A1", "A1", "A2", "B1", "B2", "C1", "C2"]
CEFR_RANK = {c: i for i, c in enumerate(CEFR_ORDER)}


def normalize_cefr(raw: str | None, default: str = "B1") -> str:
    if not raw:
        return default
    s = raw.strip().upper().replace("-", "_").replace(".", "")
    if s in ("PREA1", "PRE_A1", "A0", "0"):
        return "PRE_A1"
    m = re.match(r"^([ABC][12])", s)
    if m:
        return m.group(1)
    return s if s in CEFR_RANK else default


def stable_id(prefix: str, text: str, length: int = 10) -> str:
    h = hashlib.sha1(text.encode("utf-8")).hexdigest()[:length]
    return f"{prefix}_{h}"


def is_ethiopic(text: str) -> bool:
    return any("\u1200" <= ch <= "\u137f" for ch in text)


def clean_amharic(raw: str) -> str:
    """Normalize CC0 Ahun Amharic glosses: remove numbering noise, fix spacing and punctuation."""
    if not raw:
        return ""
    s = unicodedata.normalize("NFKC", raw)
    s = s.replace("፟", "").replace("\u00a0", " ").replace("Ã¸", "")
    s = s.replace("---", "…").replace("—", "…")
    s = re.sub(r"\(([^)]{1,6})\)", "", s)  # drop tiny pronoun hints like (ው), (ለት)
    # Normalize numbered senses like "1.ተወ 2.ጥሎ ሄደ" or "1 ገናና 2 ስመ ጥር" -> "ተወ / ጥሎ ሄደ"
    parts = re.split(r"(?:^|\s)\d+\s*[.):\-]?\s*", s)
    parts = [p.strip(" ;,፣/") for p in parts if p.strip(" ;,፣/")]
    if len(parts) > 1:
        s = " / ".join(parts[:3])
    else:
        s = parts[0] if parts else ""
    s = re.sub(r"\s+", " ", s).strip(" ;,፣")
    return s


def canonical_json_bytes(payload: Any) -> bytes:
    return json.dumps(payload, ensure_ascii=False, separators=(",", ":")).encode("utf-8")


def write_gzipped_json(path: Path, payload: Any) -> tuple[int, str]:
    path.parent.mkdir(parents=True, exist_ok=True)
    raw = canonical_json_bytes(payload)
    with gzip.GzipFile(filename=str(path), mode="wb", compresslevel=9, mtime=0) as gf:
        gf.write(raw)
    digest = hashlib.sha256(path.read_bytes()).hexdigest()
    return path.stat().st_size, digest


class EspeakIpa:
    """Direct bridge to espeak-ng for genuine US and British RP Unicode IPA transcriptions."""

    def __init__(self) -> None:
        self._lib = ctypes.CDLL(str(espeakng_loader.get_library_path()))
        self._lib.espeak_Initialize(2, 0, str(espeakng_loader.get_data_path()).encode(), 0)
        self._lib.espeak_SetVoiceByName.argtypes = [ctypes.c_char_p]
        self._lib.espeak_SetVoiceByName.restype = ctypes.c_int
        self._lib.espeak_TextToPhonemes.restype = ctypes.c_char_p
        self._lib.espeak_TextToPhonemes.argtypes = [ctypes.POINTER(ctypes.c_char_p), ctypes.c_int, ctypes.c_int]
        self._voice = None
        self._cache: dict[tuple[str, str], str] = {}

    def set_voice(self, voice: bytes) -> None:
        if self._voice != voice:
            rc = self._lib.espeak_SetVoiceByName(voice)
            if rc != 0:
                raise RuntimeError(f"espeak voice {voice} unavailable (rc={rc})")
            self._voice = voice

    def phonemize(self, text: str, accent: str = "US") -> str:
        key = (accent, text)
        if key in self._cache:
            return self._cache[key]
        self.set_voice(b"en-us" if accent == "US" else b"en-gb-x-rp")
        buf = ctypes.c_char_p(text.encode("utf-8"))
        ptr = ctypes.cast(ctypes.pointer(buf), ctypes.POINTER(ctypes.c_char_p))
        raw = self._lib.espeak_TextToPhonemes(ptr, 1, 0x02)
        ipa = (raw or b"").decode("utf-8", errors="ignore").strip()
        ipa = ipa.replace("\u0361", "").replace("_", " ").strip()
        ipa = re.sub(r"\s+", " ", ipa)
        self._cache[key] = ipa
        return ipa


@dataclass
class WordNetSynset:
    pos: str
    lexname: str
    lemmas: list[str]
    gloss: str
    definition: str
    examples: list[str]
    antonyms: dict[str, list[str]] = field(default_factory=lambda: defaultdict(list))
    similar: list[str] = field(default_factory=list)
    key: tuple[str, int] = ("", 0)


class WordNetDb:
    """Parses Princeton WordNet 3.0 data files from NLTK's corpus mirror."""

    POS_MAP = {"n": "noun", "v": "verb", "a": "adjective", "s": "adjective", "r": "adverb"}

    LEXNAME_CATEGORY = {
        "noun.animal": "Animals & Nature",
        "noun.plant": "Animals & Nature",
        "noun.food": "Food & Drink",
        "noun.body": "Body & Health",
        "noun.person": "People & Family",
        "noun.location": "Places & Travel",
        "noun.time": "Time & Dates",
        "noun.quantity": "Numbers & Quantity",
        "noun.group": "Society & Community",
        "noun.event": "Time & Events",
        "noun.act": "Actions & Activities",
        "noun.feeling": "Feelings & Emotions",
        "noun.state": "Abstract Ideas",
        "noun.attribute": "Qualities & Descriptions",
        "noun.cognition": "Education & Thinking",
        "noun.communication": "Language & Communication",
        "noun.possession": "Money & Shopping",
        "noun.artifact": "Objects & Home",
        "noun.substance": "Materials & Substances",
        "noun.process": "Science & Nature",
        "noun.motive": "Goals & Motivation",
        "noun.phenomenon": "Science & Nature",
        "noun.relation": "Abstract Ideas",
        "noun.shape": "Qualities & Descriptions",
        "verb.motion": "Movement & Travel",
        "verb.body": "Body & Health",
        "verb.consumption": "Food & Drink",
        "verb.communication": "Language & Communication",
        "verb.cognition": "Education & Thinking",
        "verb.emotion": "Feelings & Emotions",
        "verb.perception": "Senses & Perception",
        "verb.possession": "Money & Shopping",
        "verb.social": "Work & Society",
        "verb.competition": "Sports & Competition",
        "verb.creation": "Work & Creativity",
        "verb.change": "Actions & Activities",
        "verb.contact": "Actions & Activities",
        "verb.stative": "Actions & Activities",
        "verb.weather": "Animals & Nature",
        "adj.all": "Qualities & Descriptions",
        "adj.pert": "Qualities & Descriptions",
        "adv.all": "Language & Communication",
    }

    def __init__(self) -> None:
        zpath = RAW_DIR / "nltk_wordnet" / "packages" / "corpora" / "wordnet.zip"
        self.zf = zipfile.ZipFile(zpath)
        self.lexnames: dict[int, str] = {}
        for line in self.zf.read("wordnet/lexnames").decode("utf-8").splitlines():
            parts = line.split("\t")
            if len(parts) >= 2:
                self.lexnames[int(parts[0])] = parts[1].strip()
        self.synsets: dict[tuple[str, int], WordNetSynset] = {}
        self.by_lemma: dict[str, list[WordNetSynset]] = defaultdict(list)
        self._load()

    def _load(self) -> None:
        pending_antonyms: list[tuple[tuple[str, int], str, tuple[str, int], str]] = []
        pending_similar: list[tuple[tuple[str, int], tuple[str, int]]] = []
        pos_file = {"n": "noun", "v": "verb", "a": "adj", "r": "adv"}
        self.sense_counts: dict[str, int] = defaultdict(int)
        self.sense_rank: dict[tuple[str, str, int], int] = {}
        for file_pos, fname in pos_file.items():
            for line in self.zf.read(f"wordnet/index.{fname}").decode("utf-8").splitlines():
                if line and not line.startswith(" "):
                    parts = line.split()
                    if len(parts) >= 7:
                        lemma = parts[0].replace("_", " ").lower()
                        self.sense_counts[lemma] += int(parts[2])
                        p_cnt = int(parts[3])
                        for rank_i, off_s in enumerate(parts[6 + p_cnt:], 1):
                            if off_s.isdigit():
                                self.sense_rank[(lemma, file_pos, int(off_s))] = rank_i
        for file_pos, fname in pos_file.items():
            data = self.zf.read(f"wordnet/data.{fname}").decode("utf-8").splitlines()
            for line in data:
                if not line or line.startswith(" "):
                    continue
                head, _, raw_gloss = line.partition(" | ")
                toks = head.split()
                offset = int(toks[0])
                lex_num = int(toks[1])
                ss_type = toks[2]
                w_cnt = int(toks[3], 16)
                lemmas = []
                for i in range(w_cnt):
                    word = toks[4 + 2 * i].replace("_", " ")
                    # strip sense markers like (p) or (a)
                    word = re.sub(r"\([a-z]+\)$", "", word)
                    lemmas.append(word)
                idx = 4 + 2 * w_cnt
                p_cnt = int(toks[idx])
                idx += 1
                key = (file_pos, offset)
                gloss_parts = [g.strip() for g in raw_gloss.split(";") if g.strip()]
                defs = [g for g in gloss_parts if not g.startswith('"')]
                examples = [g.strip().strip('"') for g in gloss_parts if g.startswith('"')]
                definition = "; ".join(defs) if defs else raw_gloss.strip()
                definition = re.sub(r"\([^)]*?\bin this sense[^)]*?\)", "", definition).strip()
                syn = WordNetSynset(
                    pos=self.POS_MAP[ss_type],
                    lexname=self.lexnames.get(lex_num, ""),
                    lemmas=lemmas,
                    gloss=raw_gloss.strip(),
                    definition=definition,
                    examples=examples,
                    key=(file_pos, offset),
                )
                self.synsets[key] = syn
                for w in lemmas:
                    self.by_lemma[w.lower()].append(syn)

                for p in range(p_cnt):
                    base = idx + p * 4
                    symbol = toks[base]
                    target_offset = int(toks[base + 1])
                    target_pos = toks[base + 2]
                    src_tgt = toks[base + 3]
                    src_idx = int(src_tgt[:2], 16)
                    tgt_idx = int(src_tgt[2:], 16)
                    if target_pos == "s":
                        target_pos = "a"
                    if symbol == "!" and src_idx > 0 and tgt_idx > 0:
                        if src_idx <= len(lemmas):
                            pending_antonyms.append((key, lemmas[src_idx - 1], (target_pos, target_offset), ""))
                    elif symbol in ("&", "~") and src_idx == 0:
                        pending_similar.append((key, (target_pos, target_offset)))

        for src_key, src_word, tgt_key, _ in pending_antonyms:
            tgt = self.synsets.get(tgt_key)
            src = self.synsets.get(src_key)
            if not tgt or not src:
                continue
            # Antonyms apply to the first lemma of target synset (typically single-lemma antonym link)
            for tw in tgt.lemmas[:1]:
                if tw.lower() != src_word.lower() and tw not in src.antonyms[src_word.lower()]:
                    src.antonyms[src_word.lower()].append(tw)
        for src_key, tgt_key in pending_similar:
            tgt = self.synsets.get(tgt_key)
            src = self.synsets.get(src_key)
            if tgt and src:
                for tw in tgt.lemmas:
                    if tw not in src.lemmas and tw not in src.similar:
                        src.similar.append(tw)

    def category_for(self, syn: WordNetSynset) -> str:
        return self.LEXNAME_CATEGORY.get(syn.lexname, "General English")


def detokenize_bnc(text: str | list[str]) -> str:
    """Clean BNC tokenized MAGPIE sentences into natural English typography."""
    s = " ".join(text) if isinstance(text, list) else text
    s = s.replace(" 's", "'s").replace(" n't", "n't").replace(" 're", "'re").replace(" 've", "'ve")
    s = s.replace(" 'll", "'ll").replace(" 'd", "'d").replace(" 'm", "'m")
    s = re.sub(r"\s+([,.!?;:%])", r"\1", s)
    s = re.sub(r"([\"'`])\s+", r"\1", s)
    s = re.sub(r"\s+([\"'`])", r"\1", s)
    s = re.sub(r"\s+", " ", s).strip()
    return s


def strip_gutenberg(raw: str) -> str:
    text = raw.replace("\r\n", "\n")
    start = re.search(r"\*\*\*\s*START OF (?:THE|THIS) PROJECT GUTENBERG EBOOK.*?\*\*\*", text, re.I)
    end = re.search(r"\*\*\*\s*END OF (?:THE|THIS) PROJECT GUTENBERG EBOOK.*?\*\*\*", text, re.I)
    if start:
        text = text[start.end():]
    if end:
        text = text[:end.start()]
    return text
