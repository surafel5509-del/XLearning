"""Master offline content builder for English Master Academy.

Usage (from repo root):
    PYTHONPATH=tools/content_pipeline tools/.venv/bin/python -m build_all [--skip-audio] [--workers 2]

Produces:
  app/src/main/assets/seed/manifest.json
  app/src/main/assets/seed/*.json.gz   (deterministic mtime=0 gzip + SHA-256 manifest)
  app/src/main/assets/audio/...        (Piper 16 kHz mono 40 kbps MP3s)
  tools/content_pipeline/output/verify.db + build_report.json
"""
from __future__ import annotations

import hashlib
import argparse
import collections
import json
import re
import time
from pathlib import Path
from typing import Any

from audio_builder import AudioTask, Segment, synthesize_all
from common import (
    ASSETS_DIR,
    AUDIO_ASSETS_DIR,
    CEFR_ORDER,
    CEFR_RANK,
    OUTPUT_DIR,
    SEED_ASSETS_DIR,
    canonical_json_bytes,
    is_ethiopic,
    write_gzipped_json,
)
from curated.achievements import ACHIEVEMENTS
from curated.amharic_core import PHRASE_BANK
from curated.curriculum import build_curriculum
from curated.exam_helpers import DIFF_BY_LEVEL
from curated.exams import build_all_exams
from curated.grammar_advanced import ADVANCED_TOPICS
from curated.grammar_foundations import FOUNDATION_TOPICS
from curated.grammar_glossary import GRAMMAR_TERM_GLOSSARY
from curated.grammar_intermediate import INTERMEDIATE_TOPICS
from curated.levels import LEVELS
from curated.listening import LISTENING_TRACKS
from curated.phrases import build_phrases
from curated.pronunciation import build_pronunciation_items, piper_text_for_item
from curated.reading import build_reading_passages
from curated.speaking import SPEAKING_SCENARIOS
from curated.tracks import build_track_lessons
from curated.tracks_academic import build_academic_lessons
from curated.tracks_univ_interview import build_interview_lessons, build_university_lessons
from vocab_builder import build_vocabulary

SEED_VERSION = 2

LEVEL_META = {
    "PRE_A1": (0, "Absolute Beginner", "ፍጹም ጀማሪ", "#5B8DEF", 250, 30),
    "A1": (1, "Beginner", "ጀማሪ", "#3AAFA9", 700, 70),
    "A2": (2, "Elementary", "መካከለኛ ጀማሪ", "#38B000", 1500, 110),
    "B1": (3, "Intermediate", "መካከለኛ", "#F59E0B", 2500, 170),
    "B2": (4, "Upper Intermediate", "ከፍተኛ መካከለኛ", "#F97316", 4000, 220),
    "C1": (5, "Advanced", "ላቀ", "#8B5CF6", 6000, 260),
    "C2": (6, "Proficiency", "ባለሙያ ደረጃ", "#EC4899", 8500, 320),
}

TRACK_VOCAB_CATEGORIES = {
    "BUSINESS": ["Work & Society", "Money & Shopping", "Language & Communication"],
    "ACADEMIC": ["Education & Thinking", "Abstract Ideas", "Science & Nature"],
    "UNIVERSITY": ["Education & Thinking", "Places & Travel", "Society & Community"],
    "INTERVIEW": ["Work & Society", "Goals & Motivation", "People & Family"],
}

US_GB_LEMMA_HINTS = {
    "colour": "color", "favourite": "favorite", "organise": "organize", "analyse": "analyze",
    "honour": "honor", "labour": "labor", "behaviour": "behavior", "centre": "center",
    "theatre": "theater", "grey": "gray", "traveller": "traveler", "programme": "program",
}

IRREGULAR_LEMMA = {
    "was": "be", "were": "be", "been": "be", "went": "go", "gone": "go", "saw": "see", "seen": "see",
    "ate": "eat", "eaten": "eat", "took": "take", "taken": "take", "gave": "give", "given": "give",
    "wrote": "write", "written": "write", "spoke": "speak", "spoken": "speak", "made": "make",
    "bought": "buy", "brought": "bring", "taught": "teach", "thought": "think", "knew": "know",
    "known": "know", "found": "find", "felt": "feel", "left": "leave", "met": "meet", "ran": "run",
    "said": "say", "told": "tell", "came": "come", "got": "get", "gotten": "get", "children": "child",
    "men": "man", "women": "woman", "people": "person", "mice": "mouse", "feet": "foot", "teeth": "tooth",
}


def _norm_gloss(am: str) -> str:
    first = re.split(r"[/፣,;(|]", am)[0].strip()
    return re.sub(r"\s+", " ", first)


def resolve_lemma_ids(
    lemmas: list[str],
    by_norm: dict[str, int],
    allowed_levels: set[str] | None = None,
    vocab_by_id: dict[int, dict] | None = None,
) -> list[int]:
    out: list[int] = []
    for raw in lemmas:
        w = raw.strip().lower()
        cands = [w]
        if w in IRREGULAR_LEMMA:
            cands.append(IRREGULAR_LEMMA[w])
        if w.endswith("s") and len(w) > 3:
            if w.endswith("ies"):
                cands.append(w[:-3] + "y")
            if w.endswith("es"):
                cands.append(w[:-2])
            cands.append(w[:-1])
        if w.endswith("ing") and len(w) > 4:
            cands.extend([w[:-3], w[:-3] + "e"])
        if w.endswith("ed") and len(w) > 3:
            cands.extend([w[:-2], w[:-1]])
        for c in cands:
            vid = by_norm.get(c)
            if vid is not None:
                if allowed_levels is not None and vocab_by_id is not None:
                    if vocab_by_id[vid]["levelCode"] not in allowed_levels:
                        continue
                if vid not in out:
                    out.append(vid)
                break
    return out


def _rename_level_key(rows: list[dict]) -> None:
    for r in rows:
        if "level" in r and "levelCode" not in r:
            r["levelCode"] = r.pop("level")


def _make_vocab_q(qid: str, owner_id: str, target: dict, pool: list[dict], direction: str) -> dict | None:
    """EN->AM (Amharic options) or AM->EN (English options) with non-overlapping distractors."""
    same_pos = [d for d in pool if d["id"] != target["id"] and d["partOfSpeech"] == target["partOfSpeech"]]
    fallback = [d for d in pool if d["id"] != target["id"]]
    chosen: list[dict] = []
    if direction == "EN_TO_AM":
        seen = {_norm_gloss(target["translationAm"])}
        for d in same_pos + fallback:
            g = _norm_gloss(d["translationAm"])
            if not g or g in seen:
                continue
            if any((g in og or og in g) for og in seen if min(len(g), len(og)) >= 3):
                continue
            seen.add(g)
            chosen.append(d)
            if len(chosen) == 3:
                break
        if len(chosen) < 3:
            return None
        opts = [target["translationAm"]] + [d["translationAm"] for d in chosen]
        ans = target["translationAm"]
        shift = sum(ord(c) for c in qid) % 4
        opts = opts[shift:] + opts[:shift]
        return {
            "id": qid, "skill": "VOCABULARY", "type": "MCQ", "level": target["levelCode"], "ownerId": owner_id,
            "promptEn": f"What is the best Amharic meaning of '{target['word']}' ({target['partOfSpeech']})?",
            "promptAm": f"የ«{target['word']}» ({target['partOfSpeech']}) ትክክለኛውን የአማርኛ ትርጉም ይምረጡ።",
            "contextText": target["exampleEn"],
            "options": opts,
            "correctAnswer": ans,
            "explanationEn": f"{target['word']} ({target['partOfSpeech']}): {target['definitionEn']}",
            "explanationAm": f"«{target['word']}» = {target['translationAm']}።",
            "topicTag": "vocab_" + target["normalizedWord"],
            "difficulty": DIFF_BY_LEVEL.get(target["levelCode"], 2),
            "timeLimitSeconds": 45,
        }
    else:
        seen_w = {target["normalizedWord"]}
        for d in same_pos + fallback:
            if d["normalizedWord"] in seen_w:
                continue
            if d["normalizedWord"] in target.get("synonyms", []) or target["normalizedWord"] in d.get("synonyms", []):
                continue
            seen_w.add(d["normalizedWord"])
            chosen.append(d)
            if len(chosen) == 3:
                break
        if len(chosen) < 3:
            return None
        gloss = _norm_gloss(target["translationAm"])
        opts = [target["word"]] + [d["word"] for d in chosen]
        ans = target["word"]
        shift = sum(ord(c) for c in qid) % 4
        opts = opts[shift:] + opts[:shift]
        return {
            "id": qid, "skill": "VOCABULARY", "type": "MCQ", "level": target["levelCode"], "ownerId": owner_id,
            "promptEn": f"Which English {target['partOfSpeech']} matches the Amharic «{gloss}»?",
            "promptAm": f"«{gloss}» የሚለውን የአማርኛ ቃል በእንግሊዝኛ የሚወክለው የትኛው ነው?",
            "contextText": target["exampleEn"],
            "options": opts,
            "correctAnswer": ans,
            "explanationEn": f"«{gloss}» corresponds to '{target['word']}' — {target['definitionEn']}",
            "explanationAm": f"«{gloss}» = {target['word']} ({target['translationAm']})።",
            "topicTag": "vocab_" + target["normalizedWord"],
            "difficulty": DIFF_BY_LEVEL.get(target["levelCode"], 2),
            "timeLimitSeconds": 45,
        }


def assign_lesson_vocab(lessons: list[dict], vocab_rows: list[dict]) -> None:
    by_level_cat: dict[tuple[str, str], list[dict]] = collections.defaultdict(list)
    by_level: dict[str, list[dict]] = collections.defaultdict(list)
    for r in vocab_rows:
        by_level[r["levelCode"]].append(r)
        by_level_cat[(r["levelCode"], r["category"])].append(r)

    used_by_level: dict[str, set[int]] = collections.defaultdict(set)
    for lsn in sorted(lessons, key=lambda l: (CEFR_RANK[l["levelCode"]], l["track"] != "CORE", l["lessonNumber"])):
        lv = lsn["levelCode"]
        cats = lsn.get("vocabThemes") or TRACK_VOCAB_CATEGORIES.get(lsn["track"], [])
        pool: list[dict] = []
        for c in cats:
            pool.extend(by_level_cat.get((lv, c), []))
        if not pool:
            pool = by_level[lv]
        # Prefer curated Amharic first, unused within level first, then frequency rank
        used = used_by_level[lv]
        ranked = sorted(
            pool,
            key=lambda r: (
                r["id"] in used,
                0 if r["translationSource"] == "CURATED" else (1 if r["translationSource"] == "AHUN" else 2),
                r["frequencyRank"],
            ),
        )
        want = 15 if lsn["track"] == "CORE" else 12
        picked = [r["id"] for r in ranked[:want]]
        if len(picked) < want:
            for r in by_level[lv]:
                if r["id"] not in picked:
                    picked.append(r["id"])
                if len(picked) >= want:
                    break
        lsn["vocabWords"] = picked
        used.update(picked)


def build_translator_pack(
    grammar_topics: list[dict],
    units: list[dict],
    all_lessons: list[dict],
    phrases: list[dict],
    speaking: list[dict],
) -> dict[str, Any]:
    bank: dict[str, str] = {k: v for k, v in PHRASE_BANK.items() if is_ethiopic(v)}

    def add(en: str, am: str) -> None:
        en = re.sub(r"\s+", " ", en or "").strip()
        am = re.sub(r"\s+", " ", am or "").strip()
        if not en or not is_ethiopic(am):
            return
        if len(en) < 2 or len(en) > 180:
            return
        if "—" in en and en.count("—") == 1:
            en = en.split("—")[0].strip()
        bank.setdefault(en, am)

    for g in grammar_topics:
        for ex in g.get("examples", []):
            add(ex["en"], ex.get("am", ""))
    for lsn in all_lessons:
        for b in lsn.get("contentBlocks", []):
            if b["kind"] == "EXAMPLE" and b.get("textAm"):
                add(b["textEn"], b["textAm"])
            for item in b.get("items", []):
                if " — " in item:
                    en, am = item.split(" — ", 1)
                    add(en, am)
    for ph in phrases:
        if ph.get("exampleAm"):
            add(ph["exampleEn"], ph["exampleAm"])
        if ph["kind"] == "EXPRESSION" and ph.get("meaningAm"):
            add(ph["phrase"], ph["meaningAm"])
    for sc in speaking:
        for up in sc.get("usefulPhrases", []):
            add(up["en"], up.get("am", ""))
    return {"version": SEED_VERSION, "phraseBankEnToAm": dict(sorted(bank.items()))}


def build_audio_tasks(
    vocab_rows: list[dict],
    pron_items: list[dict],
    listening: list[dict],
    speaking: list[dict],
) -> list[AudioTask]:
    tasks: list[AudioTask] = []
    for r in vocab_rows:
        txt = r.pop("_synthesizeText", None)
        if txt:
            spoken = txt if txt == "I" else txt.lower()
            tasks.append(AudioTask(r["bundledAudioUs"], [Segment("US", f"{spoken}.", 1.0, 0.05)]))
            tasks.append(AudioTask(r["bundledAudioGb"], [Segment("GB", f"{spoken}.", 1.0, 0.05)]))
    for item in pron_items:
        for acc, key in (("US", "audioUs"), ("GB", "audioGb")):
            rel = item.get(key)
            if not rel:
                rel = f"audio/pronunciation/{item['id']}_{acc.lower()}.mp3"
                item[key] = rel
            txt = piper_text_for_item(item, acc)
            tasks.append(AudioTask(rel, [Segment(acc, txt, 0.95, 0.05)]))

    for tr in listening:
        acc = tr.get("accent", "US")
        acc = "GB" if acc in ("GB", "UK") else "US"
        segs: list[Segment] = []
        speakers: dict[str, float] = {}
        for line in tr["transcript"]:
            spk = line.get("speaker", "Narrator")
            if spk not in speakers:
                idx = len(speakers)
                speakers[spk] = [1.0, 1.08, 0.95, 1.04][idx % 4]
            segs.append(Segment(acc, line["text"], speakers[spk], 0.35))
        rel = tr["audioPath"]
        tasks.append(AudioTask(rel, segs, meta={"kind": "listening", "id": tr["id"]}))

    for sc in speaking:
        dialogue = sc.get("dialogue", [])
        if not dialogue:
            continue
        for acc in ("US", "GB"):
            segs = []
            speakers: dict[str, float] = {}
            for i, turn in enumerate(dialogue):
                spk = turn.get("speaker", "A")
                if spk not in speakers:
                    speakers[spk] = [1.0, 1.08, 0.95][len(speakers) % 3]
                txt = turn.get("textEn", "")
                ls = speakers[spk]
                segs.append(Segment(acc, txt, ls, 0.35))
                turn_rel = f"audio/speaking/{sc['id']}_turn{i + 1:02d}_{acc.lower()}.mp3"
                tasks.append(AudioTask(turn_rel, [Segment(acc, txt, ls, 0.05)]))
                if acc == "US" or not turn.get("audioPathsByAccent"):
                    turn.setdefault("audioPathsByAccent", {})[acc] = turn_rel
                if acc == "US":
                    turn["audioPath"] = turn_rel
            rel = f"audio/speaking/{sc['id']}_{acc.lower()}.mp3"
            tasks.append(AudioTask(rel, segs, meta={"kind": "speaking", "id": sc["id"], "accent": acc}))

        for node in sc.get("simulatorNodes", []):
            if not node.get("npcLineEn"):
                continue
            by_acc = {}
            for acc in ("US", "GB"):
                npc_rel = f"audio/speaking/{sc['id']}_{node['id']}_{acc.lower()}.mp3"
                tasks.append(AudioTask(npc_rel, [Segment(acc, node["npcLineEn"], 1.0, 0.05)]))
                by_acc[acc] = npc_rel
            node["npcAudioPath"] = by_acc["US"]
            node["npcAudioPathsByAccent"] = by_acc
    return tasks


def run(skip_audio: bool = False, workers: int = 2) -> dict[str, Any]:
    t0 = time.time()
    print("== English Master Academy: Offline Content Build ==", flush=True)
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)

    # 1. Base curated content
    gram_topics = sorted(FOUNDATION_TOPICS + INTERMEDIATE_TOPICS + ADVANCED_TOPICS, key=lambda g: g["orderIndex"])
    readings = build_reading_passages()
    listenings = [json.loads(json.dumps(t)) for t in LISTENING_TRACKS]
    speakings = SPEAKING_SCENARIOS
    pron_items = build_pronunciation_items()
    phrases = build_phrases()

    # 2. Curriculum + specialized tracks
    units, core_lessons, core_qs = build_curriculum(gram_topics, readings, listenings, speakings)
    track_lessons: dict[str, list[dict]] = {}
    track_qs: list[dict] = []
    for tname, fn in (
        ("BUSINESS", build_track_lessons),
        ("ACADEMIC", build_academic_lessons),
        ("UNIVERSITY", build_university_lessons),
        ("INTERVIEW", build_interview_lessons),
    ):
        ls, qs = fn()
        track_lessons[tname] = ls
        track_qs.extend(qs)
    all_lessons = core_lessons + [l for ls in track_lessons.values() for l in ls]

    # 3. Vocabulary
    vocab_rows, vocab_stats = build_vocabulary(gram_topics, listenings, speakings)
    print(f"[vocab] {vocab_stats}", flush=True)
    vocab_by_id = {r["id"]: r for r in vocab_rows}
    by_norm: dict[str, int] = {}
    for r in vocab_rows:
        by_norm.setdefault(r["normalizedWord"], r["id"])

    assign_lesson_vocab(all_lessons, vocab_rows)
    for rd in readings:
        rd["vocabWordIds"] = resolve_lemma_ids(rd.get("vocabWords", []), by_norm)
        rd["questionIds"] = [q["id"] for q in rd["questions"]]
        rd["paragraphs"] = [p.strip() for p in rd["bodyText"].split("\n\n") if p.strip()]
    for tr in listenings:
        tr["questionIds"] = [q["id"] for q in tr["questions"]]

    # 4. Base question bank + lesson vocab MCQs
    all_qs: list[dict] = (
        [q for g in gram_topics for q in g["questions"]]
        + [q for r in readings for q in r["questions"]]
        + [q for t in listenings for q in t["questions"]]
        + core_qs
        + track_qs
    )
    vocab_with_am_by_level: dict[str, list[dict]] = collections.defaultdict(list)
    for r in vocab_rows:
        if r["translationAm"]:
            vocab_with_am_by_level[r["levelCode"]].append(r)

    lesson_vocab_qs: list[dict] = []
    for lsn in all_lessons:
        if lsn["track"] != "CORE" or lsn["speakingTask"] is not None:
            continue
        pool = [vocab_by_id[i] for i in lsn["vocabWords"] if vocab_by_id[i]["translationAm"]]
        lvl_pool = vocab_with_am_by_level[lsn["levelCode"]]
        added = 0
        for idx, target in enumerate(pool):
            if added >= 2:
                break
            qid = f"{lsn['id']}_vq{idx + 1}"
            direction = "EN_TO_AM" if idx % 2 == 0 else "AM_TO_EN"
            row = _make_vocab_q(qid, lsn["id"], target, lvl_pool, direction)
            if row:
                lesson_vocab_qs.append(row)
                lsn["exerciseQuestionIds"].append(qid)
                added += 1
    all_qs.extend(lesson_vocab_qs)

    # 5. Exams + exam-owned vocab MCQs
    exams, exam_qs, vocab_req = build_all_exams(
        units, core_lessons, track_lessons, gram_topics, readings, listenings, all_qs
    )
    all_qs.extend(exam_qs)
    exam_vocab_qs: list[dict] = []
    for ex in exams:
        req = vocab_req.get(ex["id"])
        if not req:
            continue
        lv = req["level"]
        cats = set(req["categories"] or [])
        lvl_pool = vocab_with_am_by_level[lv]
        cat_pool = [r for r in lvl_pool if not cats or r["category"] in cats]
        if len(cat_pool) < req["count"] * 3:
            cat_pool = lvl_pool
        # Spread across pool deterministically so repeated builds pick stable varied targets
        step = max(1, len(cat_pool) // max(1, req["count"] + 2))
        offset = sum(ord(c) for c in ex["id"]) % max(1, step)
        targets = cat_pool[offset::step][: req["count"]]
        if len(targets) < req["count"]:
            used_t = {t["id"] for t in targets}
            targets += [r for r in lvl_pool if r["id"] not in used_t][: req["count"] - len(targets)]
        added_ids = []
        for i, target in enumerate(targets, 1):
            qid = f"{ex['id']}_vq{i}"
            direction = "EN_TO_AM" if i % 2 == 1 else "AM_TO_EN"
            row = _make_vocab_q(qid, ex["id"], target, lvl_pool, direction)
            if row:
                exam_vocab_qs.append(row)
                added_ids.append(qid)
        ex["questionIds"].extend(added_ids)
    all_qs.extend(exam_vocab_qs)

    # 6. Levels payload aligned with LevelEntity / CefrLevel enum
    levels_out = []
    for item in LEVELS:
        code = item["code"]
        order, ten, tam, color, tvoc, thrs = LEVEL_META[code]
        levels_out.append({
            "code": code, "sortOrder": order, "titleEn": ten, "titleAm": tam,
            "descriptionEn": item["descriptionEn"], "descriptionAm": item["descriptionAm"],
            "objectivesEn": item["objectivesEn"], "objectivesAm": item["objectivesAm"],
            "targetVocabCount": tvoc, "targetHours": thrs, "colorHex": color,
        })

    # 7. Audio
    audio_tasks = build_audio_tasks(vocab_rows, pron_items, listenings, speakings)
    if not skip_audio:
        print(f"[audio] Synthesizing {len(audio_tasks)} MP3 clips (workers={workers})...", flush=True)
        audio_results = synthesize_all(audio_tasks, ASSETS_DIR, workers=workers)
    else:
        print(f"[audio] Skipped ({len(audio_tasks)} tasks planned)", flush=True)
        audio_results = {}

    for tr in listenings:
        res = audio_results.get(tr["audioPath"])
        if res and len(res.turn_starts) == len(tr["transcript"]):
            for line, st in zip(tr["transcript"], res.turn_starts):
                line["startSeconds"] = int(round(st))
            tr["durationSeconds"] = int(round(res.duration_seconds))

    # Normalize top-level `level` -> `levelCode` everywhere (Room column naming convention).
    _rename_level_key(gram_topics)
    _rename_level_key(readings)
    _rename_level_key(listenings)
    _rename_level_key(speakings)
    _rename_level_key(all_qs)
    for r in readings:
        _rename_level_key(r["questions"])
    for tr in listenings:
        _rename_level_key(tr["questions"])
    for g in gram_topics:
        _rename_level_key(g["questions"])

    glossary_rows = [
        {"termEn": t[0], "termAm": t[1], "definitionEn": t[2], "definitionAm": t[3], "exampleEn": t[4]}
        for t in GRAMMAR_TERM_GLOSSARY
    ]

    # Strip private helper keys from vocab rows
    for r in vocab_rows:
        r.pop("_synthesizeText", None)

    # 8. Translator pack
    translator_pack = build_translator_pack(gram_topics, units, all_lessons, phrases, speakings)

    # 9. Write seed shards + manifest
    SEED_ASSETS_DIR.mkdir(parents=True, exist_ok=True)
    for old in SEED_ASSETS_DIR.glob("*.json.gz"):
        old.unlink()
    shards: list[tuple[str, Any, int]] = [
        ("curriculum.json.gz", {"version": SEED_VERSION, "levels": levels_out, "units": units, "achievements": ACHIEVEMENTS},
         len(levels_out) + len(units) + len(ACHIEVEMENTS)),
        ("lessons.json.gz", all_lessons, len(all_lessons)),
        ("grammar.json.gz", {"topics": gram_topics, "glossary": glossary_rows}, len(gram_topics) + len(glossary_rows)),
        ("reading.json.gz", readings, len(readings)),
        ("listening.json.gz", listenings, len(listenings)),
        ("speaking.json.gz", speakings, len(speakings)),
        ("pronunciation.json.gz", pron_items, len(pron_items)),
        ("exams.json.gz", exams, len(exams)),
        ("translator_pack.json.gz", translator_pack, len(translator_pack["phraseBankEnToAm"])),
    ]
    for idx in range(0, len(all_qs), 400):
        chunk = all_qs[idx: idx + 400]
        shards.append((f"questions_{idx // 400 + 1:02d}.json.gz", chunk, len(chunk)))
    for idx in range(0, len(phrases), 1000):
        chunk = phrases[idx: idx + 1000]
        shards.append((f"phrases_{idx // 1000 + 1:02d}.json.gz", chunk, len(chunk)))
    for idx in range(0, len(vocab_rows), 2000):
        chunk = vocab_rows[idx: idx + 2000]
        shards.append((f"vocab_{idx // 2000 + 1:02d}.json.gz", chunk, len(chunk)))

    manifest_entries = []
    total_seed_bytes = 0
    for fname, payload, count in shards:
        size, digest = write_gzipped_json(SEED_ASSETS_DIR / fname, payload)
        # AAPT asset merging may strip ".gz" and decompress/recompress the stream; the app always verifies
        # canonical decoded JSON bytes (jsonSha256) when raw gzip bytes were rewritten by packaging.
        raw_json = canonical_json_bytes(payload)
        total_seed_bytes += size
        manifest_entries.append({
            "file": fname, "version": SEED_VERSION, "rowCount": count,
            "compressedBytes": size, "sha256": digest,
            "jsonBytes": len(raw_json), "jsonSha256": hashlib.sha256(raw_json).hexdigest(),
        })

    audio_files = sorted(AUDIO_ASSETS_DIR.rglob("*.mp3")) if AUDIO_ASSETS_DIR.exists() else []
    audio_bytes = sum(p.stat().st_size for p in audio_files)
    manifest = {
        "seedVersion": SEED_VERSION,
        "totalShards": len(manifest_entries),
        "counts": {
            "levels": len(levels_out), "units": len(units), "lessons": len(all_lessons),
            "coreLessons": len(core_lessons), "trackLessons": len(all_lessons) - len(core_lessons),
            "grammarTopics": len(gram_topics), "grammarGlossary": len(glossary_rows),
            "readingPassages": len(readings), "listeningTracks": len(listenings),
            "speakingScenarios": len(speakings), "pronunciationItems": len(pron_items),
            "phrases": len(phrases), "vocabulary": len(vocab_rows),
            "questions": len(all_qs), "exams": len(exams), "achievements": len(ACHIEVEMENTS),
            "translatorPhrases": len(translator_pack["phraseBankEnToAm"]),
            "audioClips": len(audio_tasks),
        },
        "shards": manifest_entries,
    }
    (SEED_ASSETS_DIR / "manifest.json").write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8"
    )

    # 10. Referential & schema validation + SQLite verification
    from verify_seed import verify_all
    report = verify_all(manifest, all_qs, exams, all_lessons, units, vocab_rows, phrases, gram_topics,
                        readings, listenings, speakings, pron_items, audio_results if not skip_audio else {})
    report["vocabStats"] = vocab_stats
    report["seedCompressedMB"] = round(total_seed_bytes / 1e6, 2)
    report["bundledAudioMB"] = round(audio_bytes / 1e6, 2)
    report["elapsedSeconds"] = round(time.time() - t0, 1)
    (OUTPUT_DIR / "build_report.json").write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"[done] in {report['elapsedSeconds']}s | seed={report['seedCompressedMB']} MB | audio={report['bundledAudioMB']} MB", flush=True)
    return report


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--skip-audio", action="store_true")
    ap.add_argument("--workers", type=int, default=2)
    args = ap.parse_args()
    run(skip_audio=args.skip_audio, workers=args.workers)
