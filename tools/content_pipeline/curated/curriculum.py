"""Assemble the 42-unit, 126-lesson bilingual CORE curriculum (PRE_A1 through C2)."""
from __future__ import annotations

from typing import Any

from common import CEFR_ORDER, CEFR_RANK
from curated.core_units_a import A1_UNITS, A2_UNITS, PRE_A1_UNITS
from curated.core_units_b import B1_UNITS, B2_UNITS, C1_UNITS, C2_UNITS
from curated.exam_helpers import DIFF_BY_LEVEL, q
from curated.extra_focus import EXTRA_FOCUS
from curated.track_helpers import _block

UNITS_BY_LEVEL: dict[str, list[dict[str, Any]]] = {
    "PRE_A1": PRE_A1_UNITS,
    "A1": A1_UNITS,
    "A2": A2_UNITS,
    "B1": B1_UNITS,
    "B2": B2_UNITS,
    "C1": C1_UNITS,
    "C2": C2_UNITS,
}

_VALID_GENRES = {
    "SENTENCE", "PARAGRAPH", "ESSAY", "LETTER_FORMAL", "LETTER_INFORMAL",
    "EMAIL_FORMAL", "EMAIL_INFORMAL", "DESCRIPTIVE", "NARRATIVE", "ARGUMENTATIVE",
}


def _grammar_slots(level_topics: list[dict]) -> list[list[dict]]:
    """Return up to 12 slots; each slot holds 1 topic (2 for contrast pair if >12)."""
    topics = list(level_topics)
    if len(topics) > 12:
        # Pair present perfect + present perfect continuous for contrast teaching when present.
        ids = [t["id"] for t in topics]
        if "gram_present_perfect" in ids and "gram_present_perfect_continuous" in ids:
            i1, i2 = ids.index("gram_present_perfect"), ids.index("gram_present_perfect_continuous")
            pair = [topics[i1], topics[i2]]
            rest = [t for i, t in enumerate(topics) if i not in (i1, i2)]
            topics = [pair] + rest
        else:
            topics = [[topics[0], topics[1]]] + topics[2:]
    while len(topics) > 12:
        last = topics.pop()
        prev = topics.pop()
        if isinstance(prev, list):
            topics.append(prev + (last if isinstance(last, list) else [last]))
        else:
            topics.append([prev] + (last if isinstance(last, list) else [last]))
    return [t if isinstance(t, list) else [t] for t in topics]


def build_curriculum(
    grammar_topics: list[dict],
    reading_passages: list[dict],
    listening_tracks: list[dict],
    speaking_scenarios: list[dict],
) -> tuple[list[dict], list[dict], list[dict]]:
    """Return (units, core_lessons, new_questions).

    Every level has 6 units × 3 lessons (A: grammar/focus 1, B: grammar/focus 2,
    C: communicative speaking & writing workshop). lessonNumber runs 1..18 per level.
    """
    units: list[dict] = []
    lessons: list[dict] = []
    new_qs: list[dict] = []
    covered_grammar: set[str] = set()

    for level in CEFR_ORDER:
        uspecs = UNITS_BY_LEVEL[level]
        assert len(uspecs) == 6, f"{level}: expected 6 units"
        lvl_gram = sorted([g for g in grammar_topics if g["level"] == level], key=lambda g: g["orderIndex"])
        g_slots = _grammar_slots(lvl_gram)
        e_slots = list(EXTRA_FOCUS.get(level, []))
        assert len(g_slots) + len(e_slots) == 12, f"{level}: {len(g_slots)} grammar + {len(e_slots)} extra != 12"

        # Even A/B slots (0,2,4,6,8,10) get grammar first; odd slots (1,3,5,7,9,11) get extras first,
        # then remaining grammar; leftover even slots get any remaining extras.
        g_iter, e_iter = iter(g_slots), iter(e_slots)
        slots: list[tuple[str, Any]] = [("", None)] * 12
        for i in range(0, 12, 2):
            g = next(g_iter, None)
            if g is not None:
                slots[i] = ("GRAMMAR", g)
        for i in range(1, 12, 2):
            e = next(e_iter, None)
            if e is not None:
                slots[i] = ("FOCUS", e)
            else:
                g = next(g_iter, None)
                if g is not None:
                    slots[i] = ("GRAMMAR", g)
        for i in range(0, 12, 2):
            if not slots[i][0]:
                e = next(e_iter, None)
                assert e is not None
                slots[i] = ("FOCUS", e)
        assert next(g_iter, None) is None and next(e_iter, None) is None

        reads = [r for r in reading_passages if r["level"] == level]
        listens = [t for t in listening_tracks if t["level"] == level]
        speaks = [s for s in speaking_scenarios if s["level"] == level]
        if not speaks and CEFR_RANK[level] > 0:
            speaks = [s for s in speaking_scenarios if s["level"] == CEFR_ORDER[CEFR_RANK[level] - 1]]
        skill_i = 0

        for u_idx, us in enumerate(uspecs):
            u_num = u_idx + 1
            uid = f"unit_{level.lower()}_{u_num}"
            exam_id = f"exam_{uid}"
            assert us["genre"] in _VALID_GENRES, f"{uid}: bad genre {us['genre']}"
            fn_en = [x[0] for x in us["functions"]]
            units.append({
                "id": uid,
                "levelCode": level,
                "unitNumber": u_num,
                "titleEn": us["titleEn"],
                "titleAm": us["titleAm"],
                "theme": us["theme"],
                "summaryEn": us["summaryEn"],
                "summaryAm": us["summaryAm"],
                "unitTestExamId": exam_id,
                "vocabCategories": us["categories"],
            })

            # --- Lessons A & B ---
            for ab in (0, 1):
                lnum = u_idx * 3 + ab + 1
                lid = f"lsn_core_{level.lower()}_{lnum:02d}"
                kind, payload = slots[u_idx * 2 + ab]
                rd = reads[skill_i % len(reads)]["id"] if reads and ab == 0 else None
                lt = listens[skill_i % len(listens)]["id"] if listens and ab == 1 else None
                if ab == 1:
                    skill_i += 1

                common_blocks = [
                    _block("HEADING", f"Unit {u_num}: {us['titleEn']}", us["titleAm"]),
                    _block("EXAMPLE", "Key expressions for this unit", "የዚህ ክፍል ቁልፍ አገላለጾች",
                           [f"{en} — {am}" for en, am in us["functions"]]),
                    _block("AMHARIC_NOTE", us["noteEn"], us["noteAm"]),
                ]
                if kind == "GRAMMAR":
                    topics = payload
                    g_ids = [t["id"] for t in topics]
                    covered_grammar.update(g_ids)
                    if len(topics) == 1:
                        t0 = topics[0]
                        t_en, t_am = f"{t0['titleEn']} in Context", f"{t0['titleAm']} በተግባር"
                        obj = [us["summaryEn"], t0["summaryEn"]]
                        intro = _block("PARAGRAPH", t0["summaryEn"], t0["summaryAm"])
                        ex_items = [f"{e['en']} — {e['am']}" for e in t0["examples"][:3]]
                    else:
                        t_en = f"{topics[0]['titleEn']} vs. {topics[1]['titleEn']}"
                        t_am = f"{topics[0]['titleAm']} እና {topics[1]['titleAm']} ንጽጽር"
                        obj = [us["summaryEn"]] + [t["summaryEn"] for t in topics]
                        intro = _block("PARAGRAPH", "Contrast these two closely related structures in authentic communication.",
                                       "እነዚህን ቅርብ የሆኑ ሁለት መዋቅሮች ልዩነታቸውን በተግባር አይ።")
                        ex_items = [f"{e['en']} — {e['am']}" for t in topics for e in t["examples"][:2]]
                    blocks = [common_blocks[0], intro,
                              _block("EXAMPLE", "Model sentences", "ናሙና ዓረፍተ ነገሮች", ex_items),
                              common_blocks[1], common_blocks[2],
                              _block("TIP", "Open the Grammar tab for full rules, formulae, and common Amharic-transfer mistakes, then complete the exercises below.",
                                     "ሙሉ ህጎችንና የተለመዱ ስህተቶችን በሰዋሰው (Grammar) ክፍል አንብበህ ከዚያ የታችሉትን ልምምዶች ፍታ።")]
                    q_ids = [qid for t in topics for qid in t["exerciseQuestionIds"]]
                else:
                    fo = payload
                    g_ids = []
                    t_en, t_am = fo["titleEn"], fo["titleAm"]
                    obj = [us["summaryEn"], fo["summaryEn"]]
                    blocks = [
                        common_blocks[0],
                        _block("PARAGRAPH", fo["summaryEn"], fo["summaryAm"]),
                        _block("HEADING", "Core principles", "ዋና መርሆዎች"),
                        *[_block("PARAGRAPH", en, am) for en, am in fo["points"]],
                        _block("EXAMPLE", "In practice", "በተግባር", [f"{en} — {am}" for en, am in fo["examples"]]),
                        common_blocks[1], common_blocks[2],
                    ]
                    slug = f"{level.lower()}_{lnum:02d}"
                    fqs = []
                    for pe, pa, opts, ans, ee, ea, tag in fo["questions"]:
                        fqs.append(q("", "MIXED", level, lid, pe, pa, opts, ans, ee, ea,
                                     topic=tag, seconds=60))
                    for qi, item in enumerate(fqs, 1):
                        item["id"] = f"{lid}_q{qi}"
                    new_qs.extend(fqs)
                    q_ids = [item["id"] for item in fqs]

                lessons.append({
                    "id": lid,
                    "levelCode": level,
                    "unitId": uid,
                    "track": "CORE",
                    "lessonNumber": lnum,
                    "titleEn": t_en,
                    "titleAm": t_am,
                    "objectives": obj,
                    "grammarTopicIds": g_ids,
                    "vocabWords": [],
                    "vocabThemes": us["categories"],
                    "readingPassageId": rd,
                    "listeningTrackId": lt,
                    "speakingScenarioId": None,
                    "speakingTask": None,
                    "writingTask": None,
                    "contentBlocks": blocks,
                    "contentAmBlocks": [b for b in blocks if b["textAm"]],
                    "exerciseQuestionIds": q_ids,
                    "estimatedMinutes": 25,
                    "xpReward": 50,
                })

            # --- Lesson C: Communicative Workshop ---
            lnum = u_idx * 3 + 3
            lid = f"lsn_core_{level.lower()}_{lnum:02d}"
            sc = speaks[(u_idx - 1) % len(speaks)]["id"] if speaks else None
            rd = reads[(skill_i) % len(reads)]["id"] if reads and skill_i < len(reads) else None
            lt = listens[(skill_i) % len(listens)]["id"] if listens and skill_i < len(listens) else None
            skill_i += 1
            blocks = [
                _block("HEADING", f"Workshop: {us['titleEn']}", f"የተግባር ሙከራ፦ {us['titleAm']}"),
                _block("PARAGRAPH", us["summaryEn"], us["summaryAm"]),
                _block("HEADING", "Language you can use", "ሊጠቀምባቸው የምትችላቸው አገላለጾች"),
                _block("EXAMPLE", us["functions"][0][0], us["functions"][0][1],
                       [f"{en} — {am}" for en, am in us["functions"][1:]]),
                _block("AMHARIC_NOTE", us["noteEn"], us["noteAm"]),
                _block("HEADING", "Speaking model", "የንግግር ናሙና"),
                _block("DIALOGUE", us["sample"], us["speakAm"]),
                _block("TIP", "Record yourself answering the speaking task before reading the model writing. Then draft your writing task, check it against the model, and log one mistake to your notebook.",
                       "በስልክህ ራስህን ቅርጸህ ናሙናውን ከማንበብ በፊት ንግግርህን ሞክር፤ ከዚያ ጽሑፍህን ጽፈህ አንድ ስህተትህን በማስታወሻ ደብተርህ መዝግብ።"),
            ]
            wrt = {
                "id": f"wrt_core_{level.lower()}_{u_num:02d}",
                "level": level,
                "genre": us["genre"],
                "titleEn": us["wtEn"],
                "titleAm": us["wtAm"],
                "promptEn": us["wpEn"],
                "promptAm": us["wpAm"],
                "minWords": us["minWords"],
                "targetWords": us["targetWords"],
                "structureHints": [
                    f"Match the {us['genre'].replace('_', ' ').lower()} register for {level}.",
                    "Use at least three of this unit's key expressions naturally.",
                    "Check verb forms and avoid word-for-word Amharic transfer.",
                ],
                "usefulPhrases": fn_en,
                "modelAnswerEn": us["model"],
                "modelAnswerNotes": us["notes"],
            }
            spk = {
                "promptEn": us["speakEn"],
                "promptAm": us["speakAm"],
                "sampleAnswerEn": us["sample"],
                "keyPhrases": fn_en[:4],
            }
            wqs = []
            for pe, pa, opts, ans, ee, ea, tag in us["questions"]:
                wqs.append(q("", "MIXED", level, lid, pe, pa, opts, ans, ee, ea,
                             topic=tag, seconds=60))
            for qi, item in enumerate(wqs, 1):
                item["id"] = f"{lid}_q{qi}"
            new_qs.extend(wqs)
            lessons.append({
                "id": lid,
                "levelCode": level,
                "unitId": uid,
                "track": "CORE",
                "lessonNumber": lnum,
                "titleEn": f"{us['titleEn']}: Speaking & Writing",
                "titleAm": f"{us['titleAm']}፦ ንግግርና ጽሑፍ",
                "objectives": [
                    f"Communicate effectively on {us['theme'].lower()} at {level} level.",
                    f"Deliver the speaking task clearly using unit expressions.",
                    f"Produce a {us['genre'].replace('_', ' ').lower()} text of {us['minWords']}–{us['targetWords']} words.",
                ],
                "grammarTopicIds": [],
                "vocabWords": [],
                "vocabThemes": us["categories"],
                "readingPassageId": rd,
                "listeningTrackId": lt,
                "speakingScenarioId": sc,
                "speakingTask": spk,
                "writingTask": wrt,
                "contentBlocks": blocks,
                "contentAmBlocks": [b for b in blocks if b["textAm"]],
                "exerciseQuestionIds": [item["id"] for item in wqs],
                "estimatedMinutes": 30,
                "xpReward": 60,
            })

    assert covered_grammar == {g["id"] for g in grammar_topics}, "Not all grammar topics placed in CORE"
    lesson_ids = [l["id"] for l in lessons]
    assert len(lesson_ids) == len(set(lesson_ids)) == 126
    q_ids = [item["id"] for item in new_qs]
    assert len(q_ids) == len(set(q_ids))
    return units, lessons, new_qs
