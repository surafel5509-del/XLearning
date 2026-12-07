"""Helpers for authoring validated, bilingual grammar topics and exercises."""


def topic(
    tid: str,
    level: str,
    category: str,
    title_en: str,
    title_am: str,
    summary_en: str,
    summary_am: str,
    explanation_am: str,
    sections: list[dict],
    formulae: list[tuple[str, str, str]],
    examples: list[tuple[str, str, str]],
    mistakes: list[tuple[str, str, str, str]],
    exercises: list[tuple[str, list[str], int, str, str]],
    order: int = 0,
) -> dict:
    """Build a grammar topic dict. Exercises are (prompt, options, correct_index, expl_en, expl_am)."""
    assert len(examples) >= 4, f"{tid}: need >=4 examples"
    assert len(mistakes) >= 2, f"{tid}: need >=2 mistakes"
    assert len(exercises) >= 4, f"{tid}: need >=4 exercises"
    qs = []
    for i, (prompt, opts, ans_idx, expl_en, expl_am) in enumerate(exercises, 1):
        assert 0 <= ans_idx < len(opts), f"{tid} q{i}: bad answer index"
        assert len(set(opts)) == len(opts), f"{tid} q{i}: duplicate options"
        qid = f"{tid}_q{i}"
        qs.append({
            "id": qid,
            "skill": "GRAMMAR",
            "type": "MCQ" if len(opts) >= 3 else "TRUE_FALSE",
            "level": level,
            "ownerId": tid,
            "promptEn": prompt,
            "promptAm": "ትክክለኛውን አማራጭ ይምረጡ።",
            "contextText": "",
            "options": opts,
            "correctAnswer": opts[ans_idx],
            "explanationEn": expl_en,
            "explanationAm": expl_am,
            "topicTag": tid.replace("gram_", ""),
            "difficulty": min(5, max(1, order // 13 + 1)),
            "timeLimitSeconds": 45,
        })
    return {
        "id": tid,
        "level": level,
        "category": category,
        "titleEn": title_en,
        "titleAm": title_am,
        "summaryEn": summary_en,
        "summaryAm": summary_am,
        "explanationAm": explanation_am,
        "sections": [
            {
                "headingEn": s["en"],
                "headingAm": s.get("am", ""),
                "bodyEn": s["body"],
                "bodyAm": s.get("bodyAm", ""),
                "bulletPoints": s.get("bullets", []),
            }
            for s in sections
        ],
        "formulae": [{"form": f, "structureEn": st, "exampleEn": ex} for f, st, ex in formulae],
        "examples": [{"en": en, "am": am, "noteEn": note} for en, am, note in examples],
        "commonMistakes": [
            {"wrong": w, "correct": c, "explanationEn": ee, "explanationAm": ea}
            for w, c, ee, ea in mistakes
        ],
        "exerciseQuestionIds": [q["id"] for q in qs],
        "orderIndex": order,
        "questions": qs,
    }
