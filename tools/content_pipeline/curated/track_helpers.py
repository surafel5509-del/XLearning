"""Shared lesson/task builders for specialized ContentTrack lessons."""
from __future__ import annotations

from typing import Any


def _block(kind: str, en: str, am: str = "", items: list[str] | None = None) -> dict[str, Any]:
    return {"kind": kind, "textEn": en, "textAm": am, "items": items or []}


def _lesson(
    track: str,
    num: int,
    slug: str,
    level: str,
    title_en: str,
    title_am: str,
    objectives: list[str],
    blocks: list[dict],
    speak_prompt: tuple[str, str],
    speak_sample: str,
    key_phrases: list[str],
    write_genre: str,
    write_title: tuple[str, str],
    write_prompt: tuple[str, str],
    min_words: int,
    target_words: int,
    hints: list[str],
    useful: list[str],
    model: str,
    model_notes: list[str],
    questions: list[dict],
) -> tuple[dict, list[dict]]:
    lid = f"lsn_{track.lower()}_{num:02d}_{slug}"
    w_id = f"wrt_{track.lower()}_{num:02d}"
    spk = {
        "promptEn": speak_prompt[0],
        "promptAm": speak_prompt[1],
        "sampleAnswerEn": speak_sample,
        "keyPhrases": key_phrases,
    }
    wrt = {
        "id": w_id,
        "level": level,
        "genre": write_genre,
        "titleEn": write_title[0],
        "titleAm": write_title[1],
        "promptEn": write_prompt[0],
        "promptAm": write_prompt[1],
        "minWords": min_words,
        "targetWords": target_words,
        "structureHints": hints,
        "usefulPhrases": useful,
        "modelAnswerEn": model,
        "modelAnswerNotes": model_notes,
    }
    for i, item in enumerate(questions, 1):
        item["id"] = f"{lid}_q{i}"
        item["ownerId"] = lid
    lesson = {
        "id": lid,
        "levelCode": level,
        "unitId": None,
        "track": track,
        "lessonNumber": num,
        "titleEn": title_en,
        "titleAm": title_am,
        "objectives": objectives,
        "grammarTopicIds": [],
        "vocabWords": [],  # populated by build_all from theme words
        "vocabThemes": useful,
        "readingPassageId": None,
        "listeningTrackId": None,
        "speakingScenarioId": None,
        "speakingTask": spk,
        "writingTask": wrt,
        "contentBlocks": blocks,
        "contentAmBlocks": [b for b in blocks if b["textAm"]],
        "exerciseQuestionIds": [item["id"] for item in questions],
        "estimatedMinutes": 30,
        "xpReward": 60,
    }
    return lesson, questions


