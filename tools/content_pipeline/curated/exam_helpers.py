"""Helpers for constructing exam questions and ExamEntity records."""
from __future__ import annotations

from typing import Any

DIFF_BY_LEVEL = {"PRE_A1": 1, "A1": 1, "A2": 2, "B1": 2, "B2": 3, "C1": 3, "C2": 4}


def q(
    qid: str,
    skill: str,
    level: str,
    owner: str,
    prompt_en: str,
    prompt_am: str,
    options: list[str] | None,
    answer: str,
    expl_en: str,
    expl_am: str,
    topic: str = "general",
    qtype: str = "MCQ",
    context: str = "",
    seconds: int = 60,
) -> dict[str, Any]:
    opts = list(options) if options else []
    if qtype in ("MCQ", "TRUE_FALSE"):
        assert answer in opts, f"{qid}: correct answer {answer!r} not in options {opts}"
        assert len(opts) == len(set(opts)), f"{qid}: duplicate options"
    return {
        "id": qid,
        "skill": skill,
        "type": qtype,
        "level": level,
        "ownerId": owner,
        "promptEn": prompt_en,
        "promptAm": prompt_am,
        "contextText": context,
        "options": opts,
        "correctAnswer": answer,
        "explanationEn": expl_en,
        "explanationAm": expl_am,
        "topicTag": topic,
        "difficulty": DIFF_BY_LEVEL.get(level, 2),
        "timeLimitSeconds": seconds,
    }


def exam(
    eid: str,
    kind: str,
    level: str,
    title_en: str,
    title_am: str,
    desc_en: str,
    desc_am: str,
    question_ids: list[str],
    minutes: int,
    pass_pct: int = 60,
    disclaimer: str = "",
) -> dict[str, Any]:
    return {
        "id": eid,
        "kind": kind,
        "levelCode": level,
        "titleEn": title_en,
        "titleAm": title_am,
        "descriptionEn": desc_en,
        "descriptionAm": desc_am,
        "questionIds": question_ids,
        "durationMinutes": minutes,
        "passingScorePercent": pass_pct,
        "disclaimer": disclaimer,
    }
