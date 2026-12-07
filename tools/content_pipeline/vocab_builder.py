"""Build the >=10,000-entry offline bilingual vocabulary with honest translationSource labels.

Sources & precedence:
  Amharic:   CURATED (amharic_core + curated glossaries/confused words) -> AHUN (CC0 Ahun lexicon) -> PENDING (never hallucinated)
  English:   CURATED / EnglishCue (CC BY 4.0) -> Princeton WordNet 3.0 -> Ahun Oxford-derived EN notes
  CEFR:      CURATED -> EnglishCue -> CEFR-J 1.5 / Octanove C1-C2 -> LexiCore 5000 -> calibrated heuristic
  Frequency: LexiCore global rank (1..5000) -> CEFR-J/LexiCore-derived ordering -> CEFR band + WordNet sense count
  IPA:       espeak-ng en-us and en-gb-x-rp Unicode phonemes (offline C library via espeakng_loader)
"""
from __future__ import annotations

import csv
import json
import re
import sqlite3
from collections import defaultdict
from typing import Any

from common import (
    CEFR_ORDER,
    CEFR_RANK,
    RAW_DIR,
    EspeakIpa,
    WordNetDb,
    clean_amharic,
    is_ethiopic,
    normalize_cefr,
)

POS_ALIASES = {
    "n": "noun", "noun": "noun", "v": "verb", "verb": "verb",
    "adj": "adjective", "adjective": "adjective", "a": "adjective", "s": "adjective",
    "adv": "adverb", "adverb": "adverb", "r": "adverb",
    "prep": "preposition", "preposition": "preposition",
    "conj": "conjunction", "conjunction": "conjunction",
    "pron": "pronoun", "pronoun": "pronoun",
    "det": "determiner", "determiner": "determiner", "article": "determiner",
    "interj": "interjection", "interjection": "interjection", "exclamation": "interjection",
    "num": "number", "number": "number", "numeral": "number",
    "modal": "modal", "aux": "modal", "auxiliary": "modal",
    "phrase": "other", "other": "other", "": "other",
}

MODALS = {"can", "could", "may", "might", "must", "shall", "should", "will", "would", "ought"}
PRONOUNS = {"i", "you", "he", "she", "it", "we", "they", "me", "him", "her", "us", "them",
            "myself", "yourself", "himself", "herself", "itself", "ourselves", "themselves",
            "who", "whom", "whose", "someone", "anyone", "everyone", "nobody", "somebody", "anybody", "everybody"}
DETERMINERS = {"a", "an", "the", "this", "that", "these", "those", "my", "your", "his", "our", "their", "its",
               "some", "any", "no", "every", "each", "either", "neither", "much", "many", "few", "little", "all", "both"}
PREPOSITIONS = {"in", "on", "at", "to", "for", "from", "with", "by", "of", "about", "into", "onto", "under",
                "over", "between", "among", "through", "during", "before", "after", "above", "below", "behind",
                "beside", "near", "against", "without", "within", "across", "along", "around", "towards", "toward", "until", "upon"}
CONJUNCTIONS = {"and", "but", "or", "because", "although", "though", "while", "whereas", "unless", "whether",
                "since", "so", "yet", "nor", "once", "whenever", "wherever", "if"}

_WORD_RE = re.compile(r"^[a-z][a-z'-]*$")
_LATIN_IN_AM = re.compile(r"[A-Za-z]{2,}")


def _norm_pos(raw: str | None) -> str:
    if not raw:
        return ""
    s = raw.strip().lower().rstrip(".")
    # Handle composite tags like "noun/verb" or "v. & n."
    for part in re.split(r"[/,&; ]+", s):
        if part in POS_ALIASES and POS_ALIASES[part] != "other":
            return POS_ALIASES[part]
    return POS_ALIASES.get(s, "")


def _valid_word(w: str) -> bool:
    if not _WORD_RE.match(w):
        return False
    if w.startswith("-") or w.endswith("-") or "--" in w:
        return False
    return len(w) >= 2 or w in ("a", "i")


def _clean_am_gloss(raw: str) -> str:
    raw = re.sub(r"\+[A-Za-z]+\+", "", raw or "")
    c = clean_amharic(raw)
    if not c or not is_ethiopic(c):
        return ""
    # Drop tiny grammatical abbreviations left in Latin (e.g. pl., esp.) only if pure Latin tokens remain long
    tokens = _LATIN_IN_AM.findall(c)
    if any(len(t) > 3 and t.lower() not in ("august", "march", "may") for t in tokens):
        return ""
    c = re.sub(r"\b(pl|sg|esp|usu|fig|lit|derog|arch|colloq)\.?", "", c, flags=re.I)
    c = re.sub(r"\s{2,}", " ", c).strip(" /,፣;")
    return c[:220]


def _fix_latin1_mojibake(s: str) -> str:
    if "Ã" in s or "â" in s or "ø" in s:
        try:
            return s.encode("latin-1").decode("utf-8")
        except (UnicodeEncodeError, UnicodeDecodeError):
            return s.replace("Ã¸", "•")
    return s


def _parse_ahun_en(raw: str) -> tuple[str, str]:
    """Extract (pos, concise definition) from Ahun's Oxford-style EN column."""
    if not raw:
        return "", ""
    s = _fix_latin1_mojibake(raw)
    s = re.sub(r"\s+", " ", s).strip()
    m = re.match(r"^([a-z]+\.(?:\s*&\s*[a-z]+\.)?)\s+(.*)$", s)
    pos_raw, rest = (m.group(1), m.group(2)) if m else ("", s)
    # Cut at first numbered sense 2 or derived-form diamond; keep sense 1 concise
    rest = re.split(r"\s(?:--?[a-z]+\.|[♦•])\s*|\s[2-9]\s(?=[a-z(])", rest)[0]
    rest = re.sub(r"^\d+\s*", "", rest).strip(" ;.")
    rest = re.sub(r"^(?:archaic|formal|colloq\.|Naut\.|Law|US|Brit\.)\s+", "", rest)
    if len(rest) > 240:
        rest = rest[:237].rsplit(" ", 1)[0] + "…"
    return _norm_pos(pos_raw), rest


def _heuristic_cefr(word: str, sense_count: int, has_ahun: bool) -> str:
    if sense_count >= 14 and len(word) <= 5:
        return "A2"
    if sense_count >= 8 and len(word) <= 7:
        return "B1"
    if len(word) <= 7 and sense_count >= 3:
        return "B1"
    if len(word) <= 9 and sense_count >= 2:
        return "B2"
    if len(word) >= 11 or sense_count <= 1:
        return "C1" if len(word) < 13 else "C2"
    return "B2" if has_ahun else "C1"


def build_vocabulary(
    grammar_topics: list[dict] | None = None,
    listening_tracks: list[dict] | None = None,
    speaking_scenarios: list[dict] | None = None,
    bundled_audio_top_n: int = 800,
) -> tuple[list[dict], dict[str, Any]]:
    """Return (vocab_rows_sorted_by_frequencyRank, stats). IDs are deterministic 1..N."""
    from curated.amharic_core import CORE_AMHARIC_LEXICON
    from curated.amharic_everyday import EVERYDAY_ENTRIES
    from curated.confused_collocations_am import CONFUSED_PAIRS_AM

    wn = WordNetDb()
    ipa = EspeakIpa()

    # ---- 1. Curated Amharic lexicon + curated bilingual sentences ----
    curated_am: dict[str, str] = {}
    curated_ex: dict[str, tuple[str, str]] = {}
    curated_cat: dict[str, str] = {}
    curated_cefr: dict[str, str] = {}
    for w, (am, ex_en, ex_am) in CORE_AMHARIC_LEXICON.items():
        w = w.lower()
        if _valid_word(w) and is_ethiopic(am):
            curated_am[w] = am.strip()
            curated_ex[w] = (ex_en.strip(), ex_am.strip())
            curated_cat[w] = "Core Foundations"
            curated_cefr[w] = "PRE_A1"

    # Sentence pairs from grammar examples (for exampleAm matching)
    sent_pairs: dict[str, str] = {}
    word_to_pair: dict[str, list[tuple[str, str]]] = defaultdict(list)
    for g in grammar_topics or []:
        for ex in g.get("examples", []):
            en, am = ex["en"].strip(), ex.get("am", "").strip()
            if en and is_ethiopic(am):
                sent_pairs[en.lower()] = am
                for tok in set(re.findall(r"[a-z]+", en.lower())):
                    if len(tok) >= 3:
                        word_to_pair[tok].append((en, am))

    # Listening glossary + speaking phrases (single words)
    for t in listening_tracks or []:
        for gl in t.get("glossary", []):
            w = gl["en"].strip().lower()
            if _valid_word(w) and is_ethiopic(gl.get("am", "")) and w not in curated_am:
                curated_am[w] = gl["am"].strip()
                curated_cat.setdefault(w, t.get("genre", "Listening"))
    for sc in speaking_scenarios or []:
        for ph in sc.get("usefulPhrases", []):
            w = ph["en"].strip().lower()
            if _valid_word(w) and is_ethiopic(ph.get("am", "")) and w not in curated_am:
                curated_am[w] = ph["am"].strip()

    # Confused pairs: gloss per word (only single concise Amharic glosses, no Latin)
    for pair, (_, glosses) in CONFUSED_PAIRS_AM.items():
        for w, gl in glosses.items():
            w = w.strip().lower()
            if _valid_word(w) and w not in curated_am:
                c = _clean_am_gloss(gl)
                if c and not _LATIN_IN_AM.search(c):
                    curated_am[w] = c

    # ---- 2. Load EnglishCue, CEFR-J, Octanove, LexiCore, Ahun ----
    ec_dir = RAW_DIR / "englishcue" / "data"
    ec_vocab = json.loads((ec_dir / "english-vocabulary-by-topic.json").read_text(encoding="utf-8"))["data"]
    ec_verbs = json.loads((ec_dir / "english-verb-forms.json").read_text(encoding="utf-8"))["data"]
    ec_confused = json.loads((ec_dir / "commonly-confused-english-words.json").read_text(encoding="utf-8"))["data"]

    ec_info: dict[str, dict[str, Any]] = {}
    for row in ec_vocab:
        w = row["word"].strip().lower()
        if not _valid_word(w):
            continue
        topic = re.sub(r"\s*\(.*?\)", "", row.get("topic", "")).strip() or "Thematic Vocabulary"
        prev = ec_info.get(w)
        if prev is None or CEFR_RANK[normalize_cefr(row.get("level"))] < CEFR_RANK[prev["cefr"]]:
            ec_info[w] = {
                "pos": _norm_pos(row.get("part_of_speech")),
                "cefr": normalize_cefr(row.get("level")),
                "def": (row.get("meaning") or "").strip(),
                "ex": (row.get("example") or "").strip(),
                "cat": topic,
            }
    for row in ec_verbs:
        w = row["verb"].strip().lower()
        if not _valid_word(w):
            continue
        prev = ec_info.get(w)
        entry = {
            "pos": "verb",
            "cefr": normalize_cefr(row.get("level")),
            "def": (row.get("meaning") or "").strip(),
            "ex": "",
            "cat": "Actions & Activities",
        }
        if prev is None:
            ec_info[w] = entry
        elif not prev["def"]:
            prev["def"] = entry["def"]
    for row in ec_confused:
        w = row["word"].strip().lower()
        if not _valid_word(w):
            continue
        ec_info.setdefault(w, {
            "pos": _norm_pos(row.get("part_of_speech")),
            "cefr": normalize_cefr(row.get("level")),
            "def": (row.get("meaning") or "").strip(),
            "ex": (row.get("example") or "").strip(),
            "cat": "Commonly Confused Words",
        })

    cefr_map: dict[str, tuple[str, str]] = {}  # word -> (cefr, pos)
    for rel in ("cefrj/cefrj-vocabulary-profile-1.5.csv", "cefrj/octanove-vocabulary-profile-c1c2-1.0.csv"):
        with open(RAW_DIR / rel, encoding="utf-8") as fh:
            for row in csv.DictReader(fh):
                hw = row["headword"].split("/")[0].strip().lower()
                if not _valid_word(hw):
                    continue
                lv = normalize_cefr(row.get("CEFR"))
                pos = _norm_pos(row.get("pos"))
                if hw not in cefr_map or CEFR_RANK[lv] < CEFR_RANK[cefr_map[hw][0]]:
                    cefr_map[hw] = (lv, pos or cefr_map.get(hw, ("", ""))[1])

    lexi_rank: dict[str, int] = {}
    lexi_cefr: dict[str, tuple[str, str]] = {}
    with open(RAW_DIR / "lexicore" / "data" / "LexiCore_5000.csv", encoding="utf-8") as fh:
        for row in csv.DictReader(fh):
            w = row["word"].strip().lower()
            if not _valid_word(w):
                continue
            lexi_rank[w] = int(row["rank_global"])
            lexi_cefr[w] = (normalize_cefr(row.get("cefr_level")), _norm_pos(row.get("pos")))

    ahun_am: dict[str, str] = {}
    ahun_en: dict[str, tuple[str, str]] = {}
    with sqlite3.connect(RAW_DIR / "amharic_lexicon" / "ahun.sqlite") as con:
        for w_raw, en_raw, am_raw in con.execute("SELECT _id, EN, AMH FROM dictionary"):
            w = (w_raw or "").strip().lower()
            if not _valid_word(w):
                continue
            am = _clean_am_gloss(am_raw or "")
            if am and w not in ahun_am:
                ahun_am[w] = am
            pos, definition = _parse_ahun_en(en_raw or "")
            if definition and w not in ahun_en:
                ahun_en[w] = (pos, definition)

    candidates = (
        set(curated_am) | set(EVERYDAY_ENTRIES) | set(ec_info) | set(cefr_map)
        | set(lexi_rank) | set(ahun_am) | set(ahun_en)
    ) - {"non", "sub", "max", "ex"}

    def _fmt_def(d: str) -> str:
        d = re.sub(r"\s+", " ", d).strip()
        d = d.replace("`", "'")
        if d and d[0].islower():
            d = d[0].upper() + d[1:]
        if d and d[-1] not in ".!?":
            d += "."
        return d

    records: list[dict[str, Any]] = []
    for w in sorted(candidates):
        ev = EVERYDAY_ENTRIES.get(w)
        syns = wn.by_lemma.get(w, [])
        ec = ec_info.get(w)
        if ev:
            desired_pos = ev[0]
        else:
            desired_pos = (ec or {}).get("pos") or cefr_map.get(w, ("", ""))[1] or lexi_cefr.get(w, ("", ""))[1]
        syn = None
        if syns:
            if w in CONJUNCTIONS:
                desired_pos = desired_pos or "adverb"
            ranked = sorted(
                syns,
                key=lambda s: (
                    0 if s.pos == desired_pos else 1,
                    wn.sense_rank.get((w, s.key[0], s.key[1]), 999),
                ),
            )
            syn = ranked[0]

        pos = (
            ev[0] if ev else
            "modal" if w in MODALS else
            "conjunction" if w in CONJUNCTIONS else
            "determiner" if w in DETERMINERS and not desired_pos else
            "preposition" if w in PREPOSITIONS and not desired_pos else
            desired_pos
            or (syn.pos if syn else "")
            or ahun_en.get(w, ("", ""))[0]
            or ("pronoun" if w in PRONOUNS else "")
            or ("determiner" if w in DETERMINERS else "")
            or ("preposition" if w in PREPOSITIONS else "")
            or "other"
        )

        # Level precedence: EVERYDAY/CURATED core -> CEFR-J/Octanove -> EnglishCue -> LexiCore -> heuristic
        if ev:
            lv = ev[1]
        elif w in curated_cefr and w in CORE_AMHARIC_LEXICON:
            lv = curated_cefr[w]
            if w not in ("i", "you", "he", "she", "it", "we", "they", "yes", "no", "hello", "red", "blue",
                         "green", "black", "white", "one", "two", "three", "four", "five", "six", "seven",
                         "eight", "nine", "ten", "mother", "father", "book", "pen", "water", "house", "cat", "dog"):
                lv = "A1"
        elif w in cefr_map:
            lv = cefr_map[w][0]
        elif ec and ec.get("cefr"):
            lv = ec["cefr"]
        elif w in lexi_cefr:
            lv = lexi_cefr[w][0]
        else:
            lv = _heuristic_cefr(w, wn.sense_counts.get(w, 1), w in ahun_am)

        # Amharic
        if ev:
            am = ev[3]
            tsource = "CURATED"
        elif w in curated_am:
            am = curated_am[w]
            tsource = "CURATED"
        elif w in ahun_am:
            am = ahun_am[w]
            tsource = "AHUN"
        else:
            am = ""
            tsource = "PENDING"

        # English definition: EVERYDAY -> EnglishCue (ESL sense) -> WordNet sense #1 -> Ahun EN
        ec_def = ((ec or {}).get("def") or "").strip()
        if ec_def.endswith("...") or len(ec_def) < 8:
            ec_def = ""
        if ev:
            definition = ev[2]
        elif ec_def:
            definition = ec_def
        elif syn:
            definition = syn.definition
        else:
            definition = ahun_en.get(w, ("", ""))[1]
        if not definition and am:
            definition = f"English {pos} corresponding to Amharic '{am.split('/')[0].strip()}'."
        if not definition:
            continue
        definition = _fmt_def(definition)

        ex_en, ex_am = "", ""
        if ev:
            ex_en, ex_am = ev[4], ev[5]
        elif w in curated_ex:
            ex_en, ex_am = curated_ex[w]
        if not ex_en and ec and ec.get("ex"):
            ex_en = ec["ex"].strip()
            ex_am = sent_pairs.get(ex_en.lower(), "")
        if not ex_en and syn and syn.examples:
            ex_en = syn.examples[0].strip()
            if ex_en and ex_en[0].islower():
                ex_en = ex_en[0].upper() + ex_en[1:]
            if ex_en and ex_en[-1] not in ".!?":
                ex_en += "."
            ex_am = sent_pairs.get(ex_en.lower(), "")
        if not ex_am and tsource == "CURATED" and w in word_to_pair:
            for cand_en, cand_am in word_to_pair[w][:1]:
                if not ex_en:
                    ex_en = cand_en
                ex_am = cand_am

        # Category
        if w in curated_cat and tsource == "CURATED":
            cat = curated_cat[w] if curated_cat[w] in WordNetDb.LEXNAME_CATEGORY.values() or curated_cat[w] == "Core Foundations" else "Core Foundations"
        elif ec and ec.get("cat") and CEFR_RANK.get(lv, 3) <= 4:
            cat = ec["cat"]
        elif syn:
            cat = wn.category_for(syn)
        else:
            cat = "General English"

        synonyms: list[str] = []
        antonyms: list[str] = []
        common_vocab = set(cefr_map) | set(ec_info) | set(curated_am) | set(EVERYDAY_ENTRIES)
        # Use WordNet sense synonyms only when the chosen synset actually matches the final POS/sense we ship.
        use_syn_sense = syn is not None and ev is None and syn.pos == pos
        if use_syn_sense:
            for lemma in syn.lemmas + syn.similar:
                lw = lemma.lower()
                if lw != w and " " not in lw and _valid_word(lw) and lw in common_vocab and lw not in synonyms:
                    synonyms.append(lw)
            for a in syn.antonyms.get(w, []):
                aw = a.lower()
                if aw != w and " " not in aw and _valid_word(aw) and aw in common_vocab and aw not in antonyms:
                    antonyms.append(aw)
        # US/GB spelling cross-variants as explicit related forms (first in synonyms for clarity)
        variants: list[str] = []
        if w.endswith("ize") and (w[:-3] + "ise") in candidates:
            variants.append(w[:-3] + "ise")
        if w.endswith("ise") and (w[:-3] + "ize") in candidates:
            variants.append(w[:-3] + "ize")
        if w.endswith("or") and (w[:-2] + "our") in candidates:
            variants.append(w[:-2] + "our")
        if w.endswith("our") and (w[:-2] + "or") in candidates:
            variants.append(w[:-2] + "or")
        if w.endswith("er") and (w[:-2] + "re") in candidates:
            variants.append(w[:-2] + "re")
        if w.endswith("re") and (w[:-2] + "er") in candidates:
            variants.append(w[:-2] + "er")
        explicit_variants = {
            "color": "colour", "colour": "color", "gray": "grey", "grey": "gray",
            "program": "programme", "programme": "program", "traveler": "traveller",
            "traveller": "traveler", "jewelry": "jewellery", "jewellery": "jewelry",
            "yogurt": "yoghurt", "yoghurt": "yogurt", "chili": "chilli", "chilli": "chili",
            "practise": "practice", "mom": "mum", "mum": "mom", "math": "maths", "maths": "math",
        }
        if w in explicit_variants and explicit_variants[w] in candidates:
            variants.append(explicit_variants[w])
        for v in variants:
            if v not in synonyms:
                synonyms.insert(0, v)
        synonyms = synonyms[:6]
        antonyms = antonyms[:4]

        ipa_us = ipa.phonemize(w, "US")
        ipa_gb = ipa.phonemize(w, "GB")

        # Frequency sort key: LexiCore global rank first, then CEFR band & WordNet polysemy & alpha
        if w in lexi_rank:
            sort_key = (0, lexi_rank[w], 0, w)
        else:
            sort_key = (1, CEFR_RANK[lv] * 100000 - min(wn.sense_counts.get(w, 1), 50) * 1000, len(w), w)

        records.append({
            "_sort": sort_key,
            "word": "I" if w == "i" else w,
            "normalizedWord": w,
            "partOfSpeech": pos,
            "levelCode": lv,
            "category": cat,
            "definitionEn": definition,
            "translationAm": am,
            "exampleEn": ex_en,
            "exampleAm": ex_am,
            "ipaUs": f"/{ipa_us}/" if ipa_us else "",
            "ipaGb": f"/{ipa_gb}/" if ipa_gb else "",
            "synonyms": synonyms,
            "antonyms": antonyms,
            "translationSource": tsource,
        })

    records.sort(key=lambda r: r["_sort"])
    rows: list[dict[str, Any]] = []
    bundled_count = 0
    for idx, r in enumerate(records, 1):
        r.pop("_sort")
        r["id"] = idx
        r["frequencyRank"] = idx
        # Bundle offline MP3 audio for top N most frequent words AND all PRE_A1/A1 curated words up to cap
        want_audio = idx <= bundled_audio_top_n or (r["translationSource"] == "CURATED" and r["levelCode"] in ("PRE_A1", "A1") and bundled_count < bundled_audio_top_n + 250)
        if want_audio:
            r["bundledAudioUs"] = f"audio/vocab/{idx}_us.mp3"
            r["bundledAudioGb"] = f"audio/vocab/{idx}_gb.mp3"
            r["_synthesizeText"] = r["word"]
            bundled_count += 1
        else:
            r["bundledAudioUs"] = None
            r["bundledAudioGb"] = None
        rows.append(r)

    src_counts: dict[str, int] = defaultdict(int)
    lvl_counts: dict[str, int] = defaultdict(int)
    for r in rows:
        src_counts[r["translationSource"]] += 1
        lvl_counts[r["levelCode"]] += 1

    assert len(rows) >= 10000, f"Vocabulary count {len(rows)} < 10,000"
    stats = {
        "total": len(rows),
        "bySource": dict(src_counts),
        "byLevel": {k: lvl_counts[k] for k in CEFR_ORDER},
        "bundledAudioWords": bundled_count,
        "crosswordEligible": sum(1 for r in rows if 3 <= len(r["normalizedWord"]) <= 9 and r["normalizedWord"].isalpha()),
    }
    return rows, stats
