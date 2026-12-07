"""Reading passage builder + Python mirror of ReadabilityAnalyzer.kt."""
from __future__ import annotations

import math
import re

WORD_RE = re.compile(r"[A-Za-z]+(?:'[A-Za-z]+)?")
SENT_RE = re.compile(r"[^.!?]+[.!?]+|[^.!?]+$")
TARGET_WPM = {"PRE_A1": 60, "A1": 80, "A2": 100, "B1": 125, "B2": 150, "C1": 180, "C2": 200}


def count_syllables(raw_word: str) -> int:
    lower = raw_word.lower()
    w = re.sub(r"[^a-z]", "", lower)
    if not w:
        return 0
    if len(w) <= 3:
        return 1
    if w.endswith("es") and not w.endswith(("aes", "ees", "oes", "ses", "xes", "zes", "ches", "shes")):
        w = w[:-1]
    if w.endswith("e") and not w.endswith(("le", "ee", "ye")):
        w = w[:-1]
    if lower.endswith("ed") and not lower.endswith(("ted", "ded")) and len(lower) > 4 and w.endswith("ed"):
        w = w[:-2] + "d"
    count = 0
    prev_vowel = False
    for ch in w:
        is_vowel = ch in "aeiouy"
        if is_vowel and not prev_vowel:
            count += 1
        prev_vowel = is_vowel
    return max(1, count)


def readability(text: str) -> tuple[int, float]:
    words = [m.group(0).lower() for m in WORD_RE.finditer(text)]
    wc = len(words)
    if wc == 0:
        return 0, 0.0
    sentences = max(1, sum(1 for m in SENT_RE.finditer(text) if WORD_RE.search(m.group(0))))
    syllables = max(1, sum(count_syllables(w) for w in words))
    wps = wc / sentences
    spw = syllables / wc
    grade = max(0.0, 0.39 * wps + 11.8 * spw - 15.59)
    return wc, round(grade, 2)


def mcq(prompt, opts, ans, expl_en, expl_am):
    assert ans in opts, (prompt, ans, opts)
    assert len(set(opts)) == len(opts), (prompt, opts)
    return ("MCQ", prompt, opts, ans, expl_en, expl_am)


def tf(prompt, is_true, expl_en, expl_am):
    ans = "True" if is_true else "False"
    return ("TRUE_FALSE", prompt, ["True", "False"], ans, expl_en, expl_am)


def fb(prompt, answer, opts, expl_en, expl_am):
    assert answer in opts, (prompt, answer, opts)
    assert len(set(opts)) == len(opts), (prompt, opts)
    return ("FILL_BLANK", prompt, opts, answer, expl_en, expl_am)


def passage(
    pid: str,
    level: str,
    genre: str,
    title_en: str,
    subtitle: str,
    paragraphs: list[str],
    summary_am: str,
    vocab_words: list[str],
    questions: list[tuple],
    attribution: str = "Original — English Master Academy (CC-BY-4.0)",
    min_words: int = 500,
) -> dict:
    paras = [re.sub(r"\s+", " ", p).strip() for p in paragraphs if p.strip()]
    assert paras, pid
    body = "\n\n".join(paras)
    assert "[Illustration" not in body, f"Unclean illustration tag in {pid}"
    wc, grade = readability(body)
    assert wc >= min_words, f"{pid} has only {wc} words (min {min_words})"
    assert len(questions) == 5, f"{pid} must have 5 questions, got {len(questions)}"
    qs = []
    for i, q in enumerate(questions, 1):
        qtype, prompt, opts, ans, ee, ea = q
        assert ans in opts and len(set(opts)) == len(opts), (pid, i, opts, ans)
        qs.append({
            "id": f"{pid}_q{i}",
            "skill": "READING",
            "type": qtype,
            "level": level,
            "ownerId": pid,
            "promptEn": prompt,
            "promptAm": "ጽሑፉን በመመርኮዝ ትክክለኛውን መልስ ይምረጡ።",
            "contextText": "",
            "options": opts,
            "correctAnswer": ans,
            "explanationEn": ee,
            "explanationAm": ea,
            "topicTag": genre.lower(),
            "difficulty": {"PRE_A1": 1, "A1": 1, "A2": 2, "B1": 2, "B2": 3, "C1": 3, "C2": 4}[level],
            "timeLimitSeconds": 90,
        })
    return {
        "id": pid,
        "level": level,
        "genre": genre,
        "titleEn": title_en,
        "subtitle": subtitle,
        "bodyText": body,
        "summaryAm": summary_am,
        "wordCount": wc,
        "estimatedMinutes": max(1, round(wc / TARGET_WPM[level])),
        "fleschKincaidGrade": grade,
        "sourceAttribution": attribution,
        "vocabWords": vocab_words,
        "questions": qs,
    }
