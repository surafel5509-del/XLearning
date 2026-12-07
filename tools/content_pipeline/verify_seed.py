"""Referential, enum, linguistic, and Room-compatible SQLite verification of built seed shards."""
from __future__ import annotations

import collections
import json
import re
import sqlite3
from pathlib import Path
from typing import Any

from common import OUTPUT_DIR, is_ethiopic

ENUMS = {
    "CefrLevel": {"PRE_A1", "A1", "A2", "B1", "B2", "C1", "C2"},
    "Skill": {"GRAMMAR", "VOCABULARY", "READING", "LISTENING", "SPEAKING", "WRITING", "PRONUNCIATION", "PHRASES", "MIXED"},
    "ContentTrack": {"CORE", "BUSINESS", "ACADEMIC", "UNIVERSITY", "INTERVIEW"},
    "QuestionType": {"MCQ", "FILL_BLANK", "REORDER", "TRUE_FALSE", "MATCHING", "DICTATION", "ERROR_CORRECTION"},
    "ExamKind": {"UNIT_TEST", "LEVEL_FINAL", "GRAMMAR_EXAM", "PLACEMENT", "IELTS_STYLE", "TOEFL_STYLE", "UNIVERSITY", "INTERVIEW"},
    "PhraseKind": {"PHRASAL_VERB", "IDIOM", "PROVERB", "EXPRESSION", "COLLOCATION", "CONFUSED_WORDS"},
    "ReadingGenre": {"SHORT_STORY", "LONG_STORY", "FABLE", "EDUCATIONAL", "EVERYDAY", "SCIENCE", "HISTORY", "BUSINESS", "ACADEMIC"},
    "ListeningGenre": {"SHORT_CONVERSATION", "LONG_CONVERSATION", "STORY", "NEWS", "ANNOUNCEMENT", "LECTURE"},
    "SpeakingCategory": {"SELF_INTRO", "FAMILY", "SCHOOL", "WORKPLACE", "SHOPPING", "TRAVEL", "RESTAURANT", "AIRPORT",
                         "HOSPITAL", "INTERVIEW", "BUSINESS_MEETING", "PUBLIC_SPEAKING", "MAKING_FRIENDS", "DIRECTIONS", "DAILY"},
    "BlockKind": {"HEADING", "PARAGRAPH", "EXAMPLE", "TIP", "FORMULA", "DIALOGUE", "WARNING", "AMHARIC_NOTE"},
    "WritingGenre": {"SENTENCE", "PARAGRAPH", "ESSAY", "LETTER_FORMAL", "LETTER_INFORMAL", "EMAIL_FORMAL", "EMAIL_INFORMAL",
                     "DESCRIPTIVE", "NARRATIVE", "ARGUMENTATIVE"},
    "ChoiceQuality": {"BEST", "ACCEPTABLE", "POOR"},
}

DDL = """
CREATE TABLE levels (code TEXT PRIMARY KEY, sortOrder INTEGER, titleEn TEXT, titleAm TEXT, descriptionEn TEXT,
  descriptionAm TEXT, objectivesJson TEXT, objectivesAmJson TEXT, targetVocabCount INTEGER, targetHours INTEGER, colorHex TEXT);
CREATE TABLE units (id TEXT PRIMARY KEY, levelCode TEXT, unitNumber INTEGER, titleEn TEXT, titleAm TEXT, theme TEXT,
  summaryEn TEXT, summaryAm TEXT, unitTestExamId TEXT);
CREATE TABLE lessons (id TEXT PRIMARY KEY, levelCode TEXT, unitId TEXT, track TEXT, lessonNumber INTEGER, titleEn TEXT,
  titleAm TEXT, objectivesJson TEXT, grammarTopicIdsJson TEXT, vocabWordIdsJson TEXT, readingPassageId TEXT,
  listeningTrackId TEXT, speakingScenarioId TEXT, speakingTaskJson TEXT, writingTaskJson TEXT, contentEnJson TEXT,
  contentAmJson TEXT, exerciseQuestionIdsJson TEXT, estimatedMinutes INTEGER, xpReward INTEGER);
CREATE TABLE grammar_topics (id TEXT PRIMARY KEY, levelCode TEXT, category TEXT, titleEn TEXT, titleAm TEXT,
  summaryEn TEXT, summaryAm TEXT, explanationEnJson TEXT, explanationAm TEXT, formulaeJson TEXT, examplesJson TEXT,
  commonMistakesJson TEXT, exerciseQuestionIdsJson TEXT, orderIndex INTEGER);
CREATE TABLE reading_passages (id TEXT PRIMARY KEY, levelCode TEXT, genre TEXT, titleEn TEXT, subtitle TEXT,
  bodyText TEXT, summaryAm TEXT, wordCount INTEGER, estimatedMinutes INTEGER, fleschKincaidGrade REAL,
  sourceAttribution TEXT, vocabWordIdsJson TEXT, questionIdsJson TEXT);
CREATE TABLE listening_tracks (id TEXT PRIMARY KEY, levelCode TEXT, genre TEXT, titleEn TEXT, titleAm TEXT, accent TEXT,
  audioPath TEXT, durationSeconds INTEGER, transcriptJson TEXT, glossaryJson TEXT, questionIdsJson TEXT, dictationText TEXT);
CREATE TABLE speaking_scenarios (id TEXT PRIMARY KEY, levelCode TEXT, category TEXT, titleEn TEXT, titleAm TEXT,
  descriptionEn TEXT, descriptionAm TEXT, usefulPhrasesJson TEXT, dialogueJson TEXT, branchingJson TEXT, pronunciationFocusJson TEXT);
CREATE TABLE pronunciation_items (id TEXT PRIMARY KEY, kind TEXT, symbol TEXT, titleEn TEXT, titleAm TEXT,
  descriptionEn TEXT, descriptionAm TEXT, exampleWordsJson TEXT, audioUs TEXT, audioGb TEXT, extraJson TEXT);
CREATE TABLE exams (id TEXT PRIMARY KEY, kind TEXT, levelCode TEXT, titleEn TEXT, titleAm TEXT, descriptionEn TEXT,
  descriptionAm TEXT, questionIdsJson TEXT, durationMinutes INTEGER, passingScorePercent INTEGER, disclaimer TEXT);
CREATE TABLE achievements_catalog (id TEXT PRIMARY KEY, titleEn TEXT, titleAm TEXT, descriptionEn TEXT, descriptionAm TEXT,
  iconName TEXT, category TEXT, xpReward INTEGER, conditionType TEXT, conditionTarget INTEGER, tier TEXT);
CREATE TABLE questions (id TEXT PRIMARY KEY, skill TEXT, type TEXT, levelCode TEXT, ownerId TEXT, promptEn TEXT,
  promptAm TEXT, contextText TEXT, optionsJson TEXT, correctAnswer TEXT, explanationEn TEXT, explanationAm TEXT,
  topicTag TEXT, difficulty INTEGER, timeLimitSeconds INTEGER);
CREATE TABLE vocabulary (id INTEGER PRIMARY KEY, word TEXT, normalizedWord TEXT, partOfSpeech TEXT, levelCode TEXT,
  category TEXT, definitionEn TEXT, translationAm TEXT, exampleEn TEXT, exampleAm TEXT, ipaUs TEXT, ipaGb TEXT,
  synonymsJson TEXT, antonymsJson TEXT, bundledAudioUs TEXT, bundledAudioGb TEXT, frequencyRank INTEGER, translationSource TEXT);
CREATE TABLE phrases (id TEXT PRIMARY KEY, kind TEXT, phrase TEXT, levelCode TEXT, topic TEXT, register TEXT,
  meaningEn TEXT, meaningAm TEXT, exampleEn TEXT, exampleAm TEXT, extraJson TEXT, meaningSource TEXT);
CREATE TABLE seed_metadata (packName TEXT PRIMARY KEY, version INTEGER, sha256 TEXT, rowCount INTEGER, importedAt INTEGER);
CREATE VIRTUAL TABLE vocabulary_fts USING fts4(contentId TEXT, word TEXT, definitionEn TEXT, translationAm TEXT, synonymsJson TEXT);
CREATE VIRTUAL TABLE phrases_fts USING fts4(contentId TEXT, phrase TEXT, meaningEn TEXT, meaningAm TEXT);
CREATE VIRTUAL TABLE grammar_fts USING fts4(contentId TEXT, titleEn TEXT, titleAm TEXT, summaryEn TEXT, explanationAm TEXT);
CREATE VIRTUAL TABLE reading_fts USING fts4(contentId TEXT, titleEn TEXT, bodyText TEXT);
"""

AM_REQUIRED_KEYS = {
    "titleAm", "descriptionAm", "summaryAm", "promptAm", "explanationAm", "explanationAm",
    "headingAm", "bodyAm", "textAm", "am", "feedbackAm", "npcLineAm", "termAm", "definitionAm",
}
# Technical terms permitted inside Amharic prose without counting as untranslated text
ALLOWED_LATIN_IN_AM = re.compile(
    r"\b(?:SVO|SOV|V1|V2|UK|US|IELTS|TOEFL|CEFR|AI|TTS|IPA|SMS|TV|PC|IT|CEO|CV|Q[1-4]|"
    r"Pre-A1|A1|A2|B1|B2|C1|C2|Vowel|Consonant|Subject|Verb|Object|Present|Past|Future|Simple|"
    r"Continuous|Perfect|Passive|Active|Modal|Noun|Pronoun|Adjective|Adverb|Preposition|Conjunction|"
    r"Article|Determiner|Clause|Gerund|Infinitive|Participle|Comparative|Superlative|"
    r"I'm|don't|doesn't|didn't|can't|won't|isn't|aren't|wasn't|weren't|haven't|hasn't|hadn't|"
    r"it's|that's|there's|he's|she's|we're|they're|you're|I've|we've|they've|I'd|you'd|I'll|you'll|"
    r"WhatsApp|Telegram|Email|Essay|Wi-Fi|OK)\b"
)


def _j(v: Any) -> str:
    return json.dumps(v if v is not None else [], ensure_ascii=False)


def _lint_amharic(obj: Any, path: str, problems: list[str]) -> None:
    if isinstance(obj, dict):
        for k, v in obj.items():
            if isinstance(v, str) and k in AM_REQUIRED_KEYS and v.strip():
                if not is_ethiopic(v):
                    problems.append(f"Amharic field has no Ethiopic text at {path}.{k}: {v[:70]!r}")
                else:
                    eth_count = sum(1 for c in v if 0x1200 <= ord(c) <= 0x137F)
                    # Strip inline «English» or 'English' quotes, IPA slashes, and parentheticals
                    stripped = re.sub(r"[«\"']([^»\"']{1,120})[»\"']", " ", v)
                    stripped = re.sub(r"\([^)]*[A-Za-z][^)]*\)", " ", stripped)
                    stripped = re.sub(r"/[^/]{1,12}/", " ", stripped)
                    stripped = re.sub(r"[A-Za-z](?:-[A-Za-z])+\s*(?:→|->)", " ", stripped)
                    stripped = ALLOWED_LATIN_IN_AM.sub(" ", stripped)
                    lat_count = sum(1 for c in stripped if "A" <= c <= "z")
                    # Bilingual teaching notes may quote target English words; flag only if Latin exceeds Ethiopic
                    if eth_count < 8 or lat_count > 2 * eth_count:
                        words = re.findall(r"[A-Za-z]{2,}", stripped)
                        if words:
                            problems.append(f"Heavy Latin text in Amharic at {path}.{k}: {words[:6]} in {v[:90]!r}")
            else:
                _lint_amharic(v, f"{path}.{k}", problems)
    elif isinstance(obj, list):
        for i, v in enumerate(obj):
            _lint_amharic(v, f"{path}[{i}]", problems)


def verify_all(
    manifest: dict,
    all_qs: list[dict],
    exams: list[dict],
    lessons: list[dict],
    units: list[dict],
    vocab: list[dict],
    phrases: list[dict],
    gram: list[dict],
    readings: list[dict],
    listenings: list[dict],
    speakings: list[dict],
    pron: list[dict],
    audio_results: dict[str, Any],
) -> dict[str, Any]:
    errors: list[str] = []
    warnings: list[str] = []

    def check_unique(name: str, items: list[dict], key: str = "id") -> set:
        ids = [x[key] for x in items]
        dups = [i for i, c in collections.Counter(ids).items() if c > 1]
        if dups:
            errors.append(f"{name}: {len(dups)} duplicate IDs, e.g. {dups[:5]}")
        return set(ids)

    q_ids = check_unique("questions", all_qs)
    ex_ids = check_unique("exams", exams)
    lsn_ids = check_unique("lessons", lessons)
    unit_ids = check_unique("units", units)
    v_ids = check_unique("vocabulary", vocab)
    ph_ids = check_unique("phrases", phrases)
    g_ids = check_unique("grammar", gram)
    rd_ids = check_unique("reading", readings)
    ls_ids = check_unique("listening", listenings)
    sp_ids = check_unique("speaking", speakings)
    pr_ids = check_unique("pronunciation", pron)

    # Enum validation
    for row in all_qs:
        if row["skill"] not in ENUMS["Skill"]:
            errors.append(f"Bad skill {row['skill']} in {row['id']}")
        if row["type"] not in ENUMS["QuestionType"]:
            errors.append(f"Bad type {row['type']} in {row['id']}")
        if row["levelCode"] not in ENUMS["CefrLevel"]:
            errors.append(f"Bad level {row['levelCode']} in {row['id']}")
        opts = row["options"]
        norm_opts = [o.strip().lower() for o in opts]
        if row["type"] in ("MCQ", "TRUE_FALSE"):
            if len(set(norm_opts)) != len(norm_opts) or len(opts) < 2:
                errors.append(f"Duplicate/insufficient options in {row['id']}: {opts}")
            if row["correctAnswer"].strip().lower() not in norm_opts:
                errors.append(f"Correct answer not in options in {row['id']}: {row['correctAnswer']!r} vs {opts}")
        elif not row["correctAnswer"].strip():
            errors.append(f"Empty correctAnswer in {row['id']}")
    for name, rows, field, enum_name in (
        ("reading", readings, "genre", "ReadingGenre"),
        ("listening", listenings, "genre", "ListeningGenre"),
        ("speaking", speakings, "category", "SpeakingCategory"),
        ("phrases", phrases, "kind", "PhraseKind"),
        ("exams", exams, "kind", "ExamKind"),
        ("lessons", lessons, "track", "ContentTrack"),
    ):
        for r in rows:
            if r[field] not in ENUMS[enum_name]:
                errors.append(f"{name} {r['id']}: invalid {field}={r[field]!r}")
            if r.get("levelCode") not in ENUMS["CefrLevel"]:
                errors.append(f"{name} {r['id']}: invalid levelCode={r.get('levelCode')!r}")
    for lsn in lessons:
        wt = lsn.get("writingTask")
        if wt and wt["genre"] not in ENUMS["WritingGenre"]:
            errors.append(f"lesson {lsn['id']}: invalid writing genre {wt['genre']}")
        for b in lsn.get("contentBlocks", []):
            if b["kind"] not in ENUMS["BlockKind"]:
                errors.append(f"lesson {lsn['id']}: invalid block kind {b['kind']}")

    # Referential integrity
    for u in units:
        if u["unitTestExamId"] not in ex_ids:
            errors.append(f"unit {u['id']} references missing exam {u['unitTestExamId']}")
    for lsn in lessons:
        if lsn["unitId"] and lsn["unitId"] not in unit_ids:
            errors.append(f"lesson {lsn['id']} missing unit {lsn['unitId']}")
        for gid in lsn["grammarTopicIds"]:
            if gid not in g_ids:
                errors.append(f"lesson {lsn['id']} missing grammar {gid}")
        for vid in lsn["vocabWords"]:
            if vid not in v_ids:
                errors.append(f"lesson {lsn['id']} missing vocab {vid}")
        for key, pool in (("readingPassageId", rd_ids), ("listeningTrackId", ls_ids), ("speakingScenarioId", sp_ids)):
            if lsn.get(key) and lsn[key] not in pool:
                errors.append(f"lesson {lsn['id']} missing {key}={lsn[key]}")
        for qid in lsn["exerciseQuestionIds"]:
            if qid not in q_ids:
                errors.append(f"lesson {lsn['id']} missing question {qid}")
    for name, rows, qfield in (
        ("grammar", gram, "exerciseQuestionIds"), ("reading", readings, "questionIds"),
        ("listening", listenings, "questionIds"), ("exams", exams, "questionIds"),
    ):
        for r in rows:
            if not r[qfield]:
                errors.append(f"{name} {r['id']} has zero questions")
            for qid in r[qfield]:
                if qid not in q_ids:
                    errors.append(f"{name} {r['id']} references missing question {qid}")
    for rd in readings:
        for vid in rd.get("vocabWordIds", []):
            if vid not in v_ids:
                errors.append(f"reading {rd['id']} missing vocab {vid}")

    # Speaking dialogue graph reachability & endings
    for sc in speakings:
        nodes = {n["id"]: n for n in sc["simulatorNodes"]}
        if sc["startNodeId"] not in nodes:
            errors.append(f"speaking {sc['id']} startNodeId {sc['startNodeId']} missing")
            continue
        reachable = set()
        stack = [sc["startNodeId"]]
        while stack:
            nid = stack.pop()
            if nid in reachable:
                continue
            reachable.add(nid)
            n = nodes[nid]
            for ch in n.get("choices", []):
                if ch["quality"] not in ENUMS["ChoiceQuality"]:
                    errors.append(f"speaking {sc['id']} bad choice quality {ch['quality']}")
                nxt = ch.get("nextNodeId")
                if nxt:
                    if nxt not in nodes:
                        errors.append(f"speaking {sc['id']} missing nextNodeId {nxt}")
                    else:
                        stack.append(nxt)
                elif not n.get("isEnding"):
                    errors.append(f"speaking {sc['id']} non-ending node {nid} has null nextNodeId")
        if not any(nodes[nid].get("isEnding") for nid in reachable):
            errors.append(f"speaking {sc['id']} has no reachable ending node")
        if len(reachable) != len(nodes):
            warnings.append(f"speaking {sc['id']} has {len(nodes) - len(reachable)} unreachable nodes")

    # CORE lesson numbering 1..18 per level
    core_by_level = collections.defaultdict(list)
    for lsn in lessons:
        if lsn["track"] == "CORE":
            core_by_level[lsn["levelCode"]].append(lsn["lessonNumber"])
    for lv in ("PRE_A1", "A1", "A2", "B1", "B2", "C1", "C2"):
        if sorted(core_by_level[lv]) != list(range(1, 19)):
            errors.append(f"{lv} CORE lesson numbers != 1..18: {sorted(core_by_level[lv])}")

    # Audio path existence (when audio was built)
    if audio_results:
        missing_audio = [rel for rel in audio_results if not Path("app/src/main/assets", rel).exists()]
        if missing_audio:
            errors.append(f"{len(missing_audio)} audio files missing on disk: {missing_audio[:3]}")

    # Amharic lint
    am_problems: list[str] = []
    for name, rows in (("lessons", lessons), ("grammar", gram), ("questions", all_qs),
                       ("reading", readings), ("listening", listenings), ("speaking", speakings),
                       ("exams", exams), ("units", units)):
        for r in rows:
            _lint_amharic(r, f"{name}:{r['id']}", am_problems)
    curated_vocab = [r for r in vocab if r["translationSource"] == "CURATED"]
    for r in curated_vocab:
        if not is_ethiopic(r["translationAm"]):
            am_problems.append(f"CURATED vocab {r['word']} lacks Ethiopic translation")
    if len(am_problems) > 40:
        warnings.append(f"{len(am_problems)} Amharic lint notes (first 5: {am_problems[:5]})")
    elif am_problems:
        warnings.extend(am_problems)

    # SQLite verification
    db_path = OUTPUT_DIR / "verify.db"
    if db_path.exists():
        db_path.unlink()
    conn = sqlite3.connect(db_path)
    conn.executescript(DDL)
    with conn:
        conn.executemany("INSERT INTO seed_metadata VALUES (?,?,?,?,?)",
                         [(s["file"], s["version"], s["sha256"], s["rowCount"], 0) for s in manifest["shards"]])
        conn.executemany("INSERT INTO units VALUES (?,?,?,?,?,?,?,?,?)", [
            (u["id"], u["levelCode"], u["unitNumber"], u["titleEn"], u["titleAm"], u["theme"],
             u["summaryEn"], u["summaryAm"], u["unitTestExamId"]) for u in units
        ])
        conn.executemany("INSERT INTO lessons VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)", [
            (l["id"], l["levelCode"], l["unitId"], l["track"], l["lessonNumber"], l["titleEn"], l["titleAm"],
             _j(l["objectives"]), _j(l["grammarTopicIds"]), _j(l["vocabWords"]),
             l["readingPassageId"], l["listeningTrackId"], l["speakingScenarioId"],
             _j(l["speakingTask"]) if l["speakingTask"] else "null",
             _j(l["writingTask"]) if l["writingTask"] else "null",
             _j(l["contentBlocks"]), _j(l.get("contentAmBlocks", [])),
             _j(l["exerciseQuestionIds"]), l["estimatedMinutes"], l["xpReward"]) for l in lessons
        ])
        conn.executemany("INSERT INTO grammar_topics VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)", [
            (g["id"], g["levelCode"], g["category"], g["titleEn"], g["titleAm"], g["summaryEn"], g["summaryAm"],
             _j(g["sections"]), g["explanationAm"], _j(g["formulae"]), _j(g["examples"]), _j(g["commonMistakes"]),
             _j(g["exerciseQuestionIds"]), g["orderIndex"]) for g in gram
        ])
        conn.executemany("INSERT INTO grammar_fts VALUES (?,?,?,?,?)", [
            (g["id"], g["titleEn"], g["titleAm"], g["summaryEn"], g["explanationAm"]) for g in gram
        ])
        conn.executemany("INSERT INTO reading_passages VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)", [
            (r["id"], r["levelCode"], r["genre"], r["titleEn"], r["subtitle"], r["bodyText"], r["summaryAm"],
             r["wordCount"], r["estimatedMinutes"], r["fleschKincaidGrade"], r["sourceAttribution"],
             _j(r["vocabWordIds"]), _j(r["questionIds"])) for r in readings
        ])
        conn.executemany("INSERT INTO reading_fts VALUES (?,?,?)", [
            (r["id"], r["titleEn"], r["bodyText"]) for r in readings
        ])
        conn.executemany("INSERT INTO listening_tracks VALUES (?,?,?,?,?,?,?,?,?,?,?,?)", [
            (t["id"], t["levelCode"], t["genre"], t["titleEn"], t["titleAm"], t["accent"], t["audioPath"],
             t["durationSeconds"], _j(t["transcript"]), _j(t["glossary"]), _j(t["questionIds"]), t["dictationText"])
            for t in listenings
        ])
        conn.executemany("INSERT INTO speaking_scenarios VALUES (?,?,?,?,?,?,?,?,?,?,?)", [
            (s["id"], s["levelCode"], s["category"], s["titleEn"], s["titleAm"], s["descriptionEn"], s["descriptionAm"],
             _j(s["usefulPhrases"]), _j(s["dialogue"]),
             _j({"startNodeId": s["startNodeId"], "nodes": s["simulatorNodes"]}), _j(s["pronunciationFocus"]))
            for s in speakings
        ])
        conn.executemany("INSERT INTO pronunciation_items VALUES (?,?,?,?,?,?,?,?,?,?,?)", [
            (p["id"], p["kind"], p["symbol"], p["titleEn"], p["titleAm"], p["descriptionEn"], p["descriptionAm"],
             _j(p["exampleWords"]), p["audioUs"], p["audioGb"], _j({"tips": p["tips"]})) for p in pron
        ])
        conn.executemany("INSERT INTO exams VALUES (?,?,?,?,?,?,?,?,?,?,?)", [
            (e["id"], e["kind"], e["levelCode"], e["titleEn"], e["titleAm"], e["descriptionEn"], e["descriptionAm"],
             _j(e["questionIds"]), e["durationMinutes"], e["passingScorePercent"], e["disclaimer"]) for e in exams
        ])
        conn.executemany("INSERT INTO questions VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)", [
            (q["id"], q["skill"], q["type"], q["levelCode"], q["ownerId"], q["promptEn"], q["promptAm"],
             q["contextText"], _j(q["options"]), q["correctAnswer"], q["explanationEn"], q["explanationAm"],
             q["topicTag"], q["difficulty"], q["timeLimitSeconds"]) for q in all_qs
        ])
        conn.executemany("INSERT INTO vocabulary VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)", [
            (v["id"], v["word"], v["normalizedWord"], v["partOfSpeech"], v["levelCode"], v["category"],
             v["definitionEn"], v["translationAm"], v["exampleEn"], v["exampleAm"], v["ipaUs"], v["ipaGb"],
             _j(v["synonyms"]), _j(v["antonyms"]), v["bundledAudioUs"], v["bundledAudioGb"],
             v["frequencyRank"], v["translationSource"]) for v in vocab
        ])
        conn.executemany("INSERT INTO vocabulary_fts VALUES (?,?,?,?,?)", [
            (str(v["id"]), v["word"], v["definitionEn"], v["translationAm"], _j(v["synonyms"])) for v in vocab
        ])
        conn.executemany("INSERT INTO phrases VALUES (?,?,?,?,?,?,?,?,?,?,?,?)", [
            (p["id"], p["kind"], p["phrase"], p["levelCode"], p["topic"], p["register"], p["meaningEn"], p["meaningAm"],
             p["exampleEn"], p["exampleAm"], p["extraJson"], p["meaningSource"]) for p in phrases
        ])
        conn.executemany("INSERT INTO phrases_fts VALUES (?,?,?,?)", [
            (p["id"], p["phrase"], p["meaningEn"], p["meaningAm"]) for p in phrases
        ])

    # Exercise DAO-equivalent queries
    queries = {
        "fts_coffee": "SELECT v.word FROM vocabulary_fts f JOIN vocabulary v ON CAST(f.contentId AS INTEGER)=v.id WHERE vocabulary_fts MATCH 'coffee' LIMIT 5",
        "fts_idiom_break": "SELECT p.phrase FROM phrases_fts f JOIN phrases p ON f.contentId=p.id WHERE phrases_fts MATCH 'break*' LIMIT 5",
        "word_of_day_pool": "SELECT COUNT(*) FROM vocabulary WHERE translationSource='CURATED' AND levelCode IN ('PRE_A1','A1','A2','B1','B2')",
        "distractors_verb_B1": "SELECT COUNT(*) FROM vocabulary WHERE partOfSpeech='verb' AND levelCode='B1'",
        "lesson_grammar_join": "SELECT COUNT(*) FROM lessons l JOIN grammar_topics g ON ',' || replace(replace(l.grammarTopicIdsJson,'[',''),']','') || ',' LIKE '%,\"' || g.id || '\"%'",
    }
    q_results = {}
    for name, sql in queries.items():
        rows = conn.execute(sql).fetchall()
        q_results[name] = rows
        if not rows or (isinstance(rows[0][0], int) and rows[0][0] == 0):
            errors.append(f"SQLite query {name} returned empty/zero: {rows}")
    conn.close()

    print(f"[verify] errors={len(errors)}, warnings={len(warnings)}", flush=True)
    for e in errors[:25]:
        print("  ERROR:", e, flush=True)
    for w in warnings[:10]:
        print("  WARN:", w, flush=True)
    if errors:
        raise SystemExit(f"Seed verification failed with {len(errors)} error(s).")

    return {
        "status": "PASS",
        "errors": errors,
        "warnings": warnings[:50],
        "amharicLintNotes": len(am_problems),
        "sqliteQueries": {k: v for k, v in q_results.items()},
        "questionsBySkill": dict(collections.Counter(q["skill"] for q in all_qs)),
        "questionsByType": dict(collections.Counter(q["type"] for q in all_qs)),
        "examQuestionCounts": {"min": min(len(e["questionIds"]) for e in exams), "max": max(len(e["questionIds"]) for e in exams)},
        "top1800Pending": sum(1 for v in vocab[:1800] if v["translationSource"] == "PENDING"),
    }
