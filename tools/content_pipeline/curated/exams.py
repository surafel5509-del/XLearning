"""Aggregate all 62 exams: placement, special prep, 42 unit tests, 7 level finals, 4 grammar bands, 4 track finals."""
from __future__ import annotations

from typing import Any

from common import CEFR_ORDER
from curated.exam_helpers import exam
from curated.exams_placement import build_placement
from curated.exams_special import build_special_exams


def _even_sample(seq: list[str], n: int) -> list[str]:
    """Deterministically pick up to n items evenly spaced across the sequence (order preserved)."""
    dedup = list(dict.fromkeys(seq))
    if len(dedup) <= n or n >= len(dedup):
        return dedup
    if n <= 0:
        return []
    if n == 1:
        return [dedup[len(dedup) // 2]]
    return [dedup[round(i * (len(dedup) - 1) / (n - 1))] for i in range(n)]


def _lesson_pool(
    lesson: dict,
    q_by_id: dict[str, dict],
    reading_qs: dict[str, list[str]],
    listening_qs: dict[str, list[str]],
    gram_qs: dict[str, list[str]],
) -> dict[str, list[str]]:
    by_skill: dict[str, list[str]] = {"GRAMMAR": [], "READING": [], "LISTENING": [], "OTHER": []}
    for gid in lesson.get("grammarTopicIds", []):
        by_skill["GRAMMAR"].extend(gram_qs.get(gid, []))
    rid = lesson.get("readingPassageId")
    if rid:
        by_skill["READING"].extend(reading_qs.get(rid, []))
    lid = lesson.get("listeningTrackId")
    if lid:
        by_skill["LISTENING"].extend(listening_qs.get(lid, []))
    for qid in lesson.get("exerciseQuestionIds", []):
        qrow = q_by_id.get(qid)
        if not qrow:
            continue
        sk = qrow["skill"]
        if sk in ("GRAMMAR", "READING", "LISTENING"):
            if qid not in by_skill[sk]:
                by_skill[sk].append(qid)
        else:
            by_skill["OTHER"].append(qid)
    return by_skill


def build_all_exams(
    units: list[dict],
    core_lessons: list[dict],
    track_lessons: dict[str, list[dict]],
    grammar_topics: list[dict],
    reading_passages: list[dict],
    listening_tracks: list[dict],
    all_questions: list[dict],
) -> tuple[list[dict], list[dict], dict[str, dict[str, Any]]]:
    """Return (exams, new_questions, vocab_request_by_exam).

    vocab_request_by_exam[eid] = {"level": str, "count": int, "categories": list[str] | None,
                                  "prefixIds": list[str]} — build_all.py generates fresh vocab MCQs
    owned by eid, inserts them into the question bank, and appends their IDs after prefixIds.
    """
    exams: list[dict] = []
    new_qs: list[dict] = []
    vocab_req: dict[str, dict[str, Any]] = {}

    # 1. Placement + Special preparation exams (self-contained questions)
    pl_exam, pl_qs = build_placement()
    exams.append(pl_exam)
    new_qs.extend(pl_qs)
    sp_exams, sp_qs = build_special_exams()
    exams.extend(sp_exams)
    new_qs.extend(sp_qs)

    q_by_id = {row["id"]: row for row in all_questions}
    reading_qs = {r["id"]: [x["id"] for x in r["questions"]] for r in reading_passages}
    listening_qs = {t["id"]: [x["id"] for x in t["questions"]] for t in listening_tracks}
    gram_qs = {g["id"]: list(g["exerciseQuestionIds"]) for g in grammar_topics}
    lessons_by_unit: dict[str, list[dict]] = {}
    for lsn in core_lessons:
        lessons_by_unit.setdefault(lsn["unitId"], []).append(lsn)
    pool_cache = {
        lsn["id"]: _lesson_pool(lsn, q_by_id, reading_qs, listening_qs, gram_qs)
        for lsn in core_lessons
    }

    level_pools: dict[str, dict[str, list[str]]] = {
        lv: {"GRAMMAR": [], "READING": [], "LISTENING": [], "OTHER": []} for lv in CEFR_ORDER
    }
    for lsn in sorted(core_lessons, key=lambda x: (CEFR_ORDER.index(x["levelCode"]), x["lessonNumber"])):
        p = pool_cache[lsn["id"]]
        for sk in level_pools[lsn["levelCode"]]:
            level_pools[lsn["levelCode"]][sk].extend(p[sk])

    # 2. Unit tests (42)
    for un in units:
        uid, lv = un["id"], un["levelCode"]
        u_pool = {"GRAMMAR": [], "READING": [], "LISTENING": [], "OTHER": []}
        for lsn in sorted(lessons_by_unit[uid], key=lambda x: x["lessonNumber"]):
            p = pool_cache[lsn["id"]]
            for sk in u_pool:
                u_pool[sk].extend(p[sk])
        picked = (
            _even_sample(u_pool["GRAMMAR"], 4)
            + _even_sample(u_pool["READING"], 2)
            + _even_sample(u_pool["LISTENING"], 2)
            + _even_sample(u_pool["OTHER"], 2)
        )
        if len(picked) < 10:
            lp_all = [qid for sk in ("GRAMMAR", "READING", "LISTENING", "OTHER") for qid in level_pools[lv][sk]]
            backfill = _even_sample([qid for qid in lp_all if qid not in picked], 10 - len(picked))
            picked.extend(backfill)
        eid = un["unitTestExamId"]
        exams.append(exam(
            eid, "UNIT_TEST", lv,
            f"Unit {un['unitNumber']} Test: {un['titleEn']}",
            f"የክፍል {un['unitNumber']} ፈተና፦ {un['titleAm']}",
            f"Checks grammar, vocabulary, reading, listening, and functional English from {un['titleEn']}. Score 70% or more to unlock the next unit with mastery.",
            f"የ«{un['titleAm']}» ክፍል ሰዋሰው፣ ቃላት፣ ንባብ፣ ማዳመጥና ተግባራዊ እንግሊዝኛን ይገመግማል። ለማለፍ 70% ያግኙ።",
            picked, minutes=15, pass_pct=70,
        ))
        vocab_req[eid] = {"level": lv, "count": 4, "categories": un["vocabCategories"], "prefixIds": picked}

    # 3. Level finals (7)
    for lv in CEFR_ORDER:
        p = level_pools[lv]
        picked = (
            _even_sample(p["GRAMMAR"], 12)
            + _even_sample(p["READING"], 6)
            + _even_sample(p["LISTENING"], 4)
            + _even_sample(p["OTHER"], 4)
        )
        eid = f"exam_final_{lv.lower()}"
        exams.append(exam(
            eid, "LEVEL_FINAL", lv,
            f"{lv.replace('_', '-')} Final Mastery Examination",
            f"የ{lv.replace('_', '-')} ደረጃ መጨረሻ የብቃት ፈተና",
            f"Comprehensive assessment across all six {lv.replace('_', '-')} units: grammar, vocabulary, reading, listening, and communicative functions.",
            f"ስድስቱንም የ{lv.replace('_', '-')} ክፍሎች ያጠናቀቁ ችሎታዎችን በሰዋሰው፣ ቃላት፣ ንባብ፣ ማዳመጥና ግንኙነት የሚገመግም አጠቃላይ ፈተና።",
            picked, minutes=35, pass_pct=70,
        ))
        vocab_req[eid] = {"level": lv, "count": 6, "categories": None, "prefixIds": picked}

    # 4. Grammar band exams (4) — every one of the 55 topics represented
    bands = [
        ("exam_grammar_foundations", ["PRE_A1", "A1"], "A1", "Foundations Grammar Exam (Pre-A1–A1)", "የመሠረት ሰዋሰው ፈተና (Pre-A1–A1)", 2, 25),
        ("exam_grammar_intermediate", ["A2", "B1"], "B1", "Intermediate Grammar Exam (A2–B1)", "የመካከለኛ ሰዋሰው ፈተና (A2–B1)", 2, 35),
        ("exam_grammar_upper", ["B2"], "B2", "Upper-Intermediate Grammar Exam (B2)", "የከፍተኛ መካከለኛ ሰዋሰው ፈተና (B2)", 3, 20),
        ("exam_grammar_advanced", ["C1", "C2"], "C1", "Advanced & Mastery Grammar Exam (C1–C2)", "የላቀና የብቃት ሰዋሰው ፈተና (C1–C2)", 2, 25),
    ]
    for eid, lvs, rep_lv, ten, tam, per_topic, mins in bands:
        topics = sorted([g for g in grammar_topics if g["level"] in lvs], key=lambda g: g["orderIndex"])
        qids: list[str] = []
        for g in topics:
            qids.extend(g["exerciseQuestionIds"][:per_topic])
        exams.append(exam(
            eid, "GRAMMAR_EXAM", rep_lv, ten, tam,
            f"Draws from all {len(topics)} grammar topics in this band, including Amharic-transfer traps.",
            f"በዚህ ደረጃ ካሉት {len(topics)} የሰዋሰው ርዕሶች በአንድነት ይመርምራል፤ ከአማርኛ የሚመጡ የተለመዱ ስህተቶችን ጨምሮ።",
            qids, minutes=mins, pass_pct=70,
        ))

    # 5. Specialized track finals (4)
    track_specs = [
        ("BUSINESS", "exam_track_business_final", "LEVEL_FINAL", "B1", "Business English Academy Certificate Exam", "የቢዝነስ እንግሊዝኛ አካዳሚ የመጨረሻ ፈተና", 30),
        ("ACADEMIC", "exam_track_academic_final", "LEVEL_FINAL", "B2", "Academic English Academy Certificate Exam", "የአካዳሚክ እንግሊዝኛ አካዳሚ የመጨረሻ ፈተና", 30),
        ("UNIVERSITY", "exam_track_university_final", "UNIVERSITY", "B1", "University Preparation Final Assessment", "የዩኒቨርሲቲ ዝግጅት የመጨረሻ ግምገማ", 30),
        ("INTERVIEW", "exam_track_interview_final", "INTERVIEW", "B1", "Interview English Final Assessment", "የስራ ቃለ መጠይቅ እንግሊዝኛ የመጨረሻ ግምገማ", 25),
    ]
    for tname, eid, kind, lv, ten, tam, mins in track_specs:
        tls = sorted(track_lessons[tname], key=lambda x: x["lessonNumber"])
        qids = [qid for lsn in tls for qid in lsn["exerciseQuestionIds"]]
        exams.append(exam(
            eid, kind, lv, ten, tam,
            f"Covers all {len(tls)} lessons of the {tname.title()} track. Pass with 70% after completing the speaking and writing tasks.",
            f"የ{tam} ሁሉንም {len(tls)} ትምህርቶች ያጠቃልላል። የንግግርና የጽሑፍ ተግባራትን ከጨረሱ በኋላ 70% ያግኙ።",
            qids, minutes=mins, pass_pct=70,
        ))

    eids = [e["id"] for e in exams]
    assert len(eids) == len(set(eids)) == 62, f"Expected 62 unique exams, got {len(eids)}"
    nq_ids = [x["id"] for x in new_qs]
    assert len(nq_ids) == len(set(nq_ids))
    return exams, new_qs, vocab_req
