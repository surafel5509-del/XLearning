"""Builds PhraseEntity records across all six PhraseKind categories:
PHRASAL_VERB, IDIOM, PROVERB, EXPRESSION, COLLOCATION, CONFUSED_WORDS.
Every row carries an explicit `meaningSource` describing provenance of English & Amharic text.
"""
from __future__ import annotations

import json
import re
from collections import Counter, defaultdict
from pathlib import Path
from typing import Any

from common import (
    CEFR_RANK,
    RAW_DIR,
    WordNetDb,
    detokenize_bnc,
    normalize_cefr,
    stable_id,
)
from curated.confused_collocations_am import COLLOCATION_AM, CONFUSED_PAIRS_AM
from curated.idioms_curated_a import IDIOMS_A
from curated.idioms_curated_b import IDIOMS_B
from curated.idioms_curated_c import IDIOMS_C
from curated.idioms_curated_d import IDIOMS_D
from curated.idioms_extra_am import IDIOMS_EXTRA_AM
from curated.phrasal_verbs_curated import PHRASAL_VERBS_CURATED
from curated.phrasal_verbs_extra_am import PV_EXTRA_AM
from curated.proverbs_expressions import EXPRESSIONS, PROVERBS

EC_DIR = RAW_DIR / "englishcue" / "data"


def _ec_file(pattern: str) -> list[dict[str, Any]]:
    matches = sorted(EC_DIR.glob(pattern))
    if not matches:
        raise FileNotFoundError(f"EnglishCue file not found for {pattern}")
    return json.loads(matches[0].read_text(encoding="utf-8"))["data"]


def simple_key(s: str) -> str:
    s = s.lower().strip()
    s = re.sub(r"^(?:a|an|the)\s+", "", s)
    s = re.sub(r"[^a-z0-9 ]", " ", s)
    return re.sub(r"\s+", " ", s).strip()


_VARIANTS = [
    (r"\bbeat about the bush\b", "beat around the bush"),
    (r"\bpinch of salt\b", "grain of salt"),
    (r"\bon the grapevine\b", "through the grapevine"),
    (r"\bheard it\b", "hear it"),
    (r"\bspilt\b", "spilled"),
    (r"\bchomp at\b", "champ at"),
    (r"\bpulling xpron leg\b", "pull xpron leg"),
    (r"\bhave an axe to grind\b", "axe to grind"),
    (r"\bout on a limb\b", "go out on a limb"),
    (r"\bfixed in xpron ways\b", "set in xpron ways"),
    (r"\bit never rains but it pours\b", "when it rains it pours"),
    (r"\bnever bite the hand that feeds you\b", "dont bite the hand that feeds you"),
    (r"\brome was not built in one day\b", "rome wasnt built in a day"),
    (r"\bnever bite\b", "dont bite"),
    (r"\bwake up on the wrong side of the bed\b", "get up on the wrong side of the bed"),
    (r"\bwear your heart on your sleeve\b", "wear xpron heart on xpron sleeve"),
]


def norm_phrase(s: str) -> str:
    s = s.lower().strip()
    s = re.sub(r"^(?:a|an|the)\s+", "", s)
    s = re.sub(r"\b(someone's|somebody's|one's|your|his|her|their|my)\b", "xpron", s)
    s = re.sub(r"\b(someone|somebody|one)\b", "xpron", s)
    s = re.sub(r"[^a-z0-9 ]", " ", s)
    s = re.sub(r"\s+", " ", s).strip()
    for pat, rep in _VARIANTS:
        s = re.sub(pat, rep, s)
    return s


def norm_proverb(s: str) -> str:
    s = simple_key(s)
    s = re.sub(r"\b(a|an|the)\b", " ", s)
    s = re.sub(r"\b(his|its|your|their)\b", "its", s)
    return re.sub(r"\s+", " ", s).strip()


def norm_pv(s: str) -> str:
    s = re.sub(r"\((?:with|of)\)", "", s.lower())
    s = re.sub(r"\b(someone|somebody|one)\b", "xpron", s)
    s = re.sub(r"[^a-z0-9 ]", " ", s)
    return re.sub(r"\s+", " ", s).strip()


# --- Filtering & routing for noisy idioms.js (MIT) ---
IJ_DROP = {
    "ethnic cleansing", "french kiss", "peeping tom", "flip the bird", "full monty", "in the buff",
    "tie one on", "liquor someone up", "piss in ones cornflakes", "cut the cheese", "screw the pooch",
    "sleep with the fishes", "in like flynn", "funny farm", "hell in a handbasket", "bust ones chops",
    "dont have a cow", "split the whistle", "van goghs ear for music", "twenty three skidoo",
    "every butt has a silver lining", "ivy league", "jaywalk", "bakers dozen", "charley horse",
    "flea market", "green room", "high five", "hocus pocus", "fools gold", "skid row", "sixth sense",
    "southpaw", "doozy", "mumbo jumbo", "fuddy duddy", "cup of joe", "scapegoat", "raincheck",
    "ring fencing", "kitty corner", "basket case", "bed of roses", "thumb ones nose",
    "from scratch to make from scratch", "eighty six", "joshing me", "finger lickin good",
    "sunny smile", "sitting shotgun", "son of a gun",
}

IJ_DEF_OVERRIDES = {
    "cut the mustard": "succeed; meet the required standard or expectations",
    "taste of your own medicine": "suffer the same unpleasant treatment that you have given to others",
    "all thumbs": "clumsy and awkward, especially with one's hands",
    "axe to grind": "have a private, often selfish reason for doing or saying something",
    "barking up the wrong tree": "pursue a mistaken line of thought or course of action; blame the wrong person",
    "blue moon": "a very rare event (usually in 'once in a blue moon')",
    "chink in ones armor": "a small weakness in someone or something that is otherwise strong",
    "cold shoulder": "deliberately unfriendly or ignoring treatment of someone",
    "cross your fingers": "hope strongly for good luck or a particular outcome",
    "devils advocate": "someone who argues against a popular view in order to test its strength",
    "down to the wire": "until the very last moment before a deadline or result",
    "dry run": "a practice or rehearsal of an event before the real performance",
    "field day": "an opportunity for unrestrained enjoyment, criticism, or success",
    "flash in the pan": "a sudden brief success that is not repeated",
    "gut feeling": "an instinctive intuition rather than a reasoned judgment",
    "hat trick": "three consecutive successes by one person, such as three goals in one match",
    "he lost his head": "lose self-control through anger, panic, or strong emotion",
    "head over heels": "completely and deeply (in love)",
    "in the heat of the moment": "said or done while overwhelmed by strong emotion without thinking calmly",
    "in your face": "aggressively obvious, bold, or confrontational",
    "its anyones call": "a situation whose outcome is impossible to predict",
    "knee jerk reaction": "an automatic, unthinking response",
    "long in the tooth": "rather old or aging",
    "make no bones about": "state or do something openly without hesitation or apology",
    "new york minute": "a very brief instant of time",
    "no dice": "no success, permission, or agreement; refusal",
    "not playing with a full deck": "lacking good sense or intelligence (informal, potentially insulting)",
    "off on the wrong foot": "make a bad start to a relationship or activity",
    "on pins and needles": "in a state of tense nervous anticipation",
    "pedal to the metal": "go or work at maximum speed or effort",
    "pulling your leg": "teasing or tricking someone as a joke",
    "saved by the bell": "rescued from an awkward or difficult situation at the last moment",
    "scot free": "escape without deserved punishment or payment",
    "smell something fishy": "suspect that something is dishonest or wrong",
    "spitting image": "an exact visual likeness of another person",
    "the whole nine yards": "everything possible; the full extent",
    "til the cows come home": "for a very long, indefinite time",
    "tongue in cheek": "meant humorously or ironically, not seriously",
    "wild and woolly": "rough, uncontrolled, and lacking order",
    "bitter pill": "an unpleasant fact or situation that must be accepted",
    "by the seat of ones pants": "by instinct and improvisation rather than planning or training",
    "cat nap": "a short, light sleep during the day",
    "drop a dime": "inform on someone to the police; make a phone call (US slang)",
    "have eyes in the back of ones head": "notice everything, even what happens behind you",
    "no horse in this race": "have no personal stake or interest in an outcome",
    "off ones trolley": "acting crazy or irrational (British informal)",
    "off ones rocker": "acting crazy or irrational (informal)",
    "pop ones clogs": "die (British informal euphemism)",
    "preaching to the choir": "trying to convince people who already agree with you",
    "pushing up daisies": "dead and buried (humorous euphemism)",
    "put the cat among the pigeons": "say or do something that causes sudden trouble or controversy",
    "right as rain": "completely healthy, well, or in good order",
    "shoot the breeze": "chat casually about unimportant things",
    "shooting fish in a barrel": "something extremely easy to do",
    "spin ones wheels": "expend effort without making any progress",
    "take the biscuit": "be the most extreme or surprising example (usually bad; British)",
    "throw under the bus": "betray or sacrifice someone else to protect one's own interests",
    "trip the light fantastic": "dance lightly (humorous or literary)",
    "x marks the spot": "used to indicate the exact location of something",
    "come hell or high water": "no matter what difficulties or obstacles arise",
    "go out on a limb": "take a risk by supporting someone or stating a bold opinion",
    "apple of my eye": "the person one loves and cherishes above all others",
    "chip on his shoulder": "a lingering feeling of resentment about past unfair treatment",
    "wear your heart on your sleeve": "show your emotions openly rather than hiding them",
}

WN_IDIOM_DROP = {
    "pissed off", "clean house", "catch fire", "kiss of life", "act of god",
    "take a leak", "turn a trick", "make hay", "take a powder",
}

PV_WN_DROP = {
    "steel onself for", "have it away", "have it off", "fuck about", "fuck around", "fuck off",
    "fuck up", "piss about", "piss around", "piss away", "piss off", "bugger about", "bugger around",
    "bugger off", "wank off", "jack off", "jerk off", "get one's rocks off", "suck off", "go down on",
    "gang bang", "shit oneself", "rid of",
}

PARTICLES = {
    "about", "above", "across", "after", "against", "ahead", "along", "apart", "around", "aside",
    "at", "away", "back", "before", "behind", "below", "between", "by", "down", "for", "forth",
    "forward", "in", "into", "of", "off", "on", "onto", "out", "over", "past", "round", "through",
    "to", "together", "under", "up", "upon", "with", "without",
}


def _difficulty_for(level: str) -> int:
    return {"PRE_A1": 1, "A1": 1, "A2": 2, "B1": 2, "B2": 3, "C1": 3, "C2": 4}.get(level, 2)


def _row(
    kind: str,
    phrase: str,
    level: str,
    topic: str,
    register: str,
    meaning_en: str,
    meaning_am: str,
    example_en: str,
    example_am: str = "",
    extra: dict[str, Any] | None = None,
    source: str = "curated",
    id_key: str | None = None,
) -> dict[str, Any]:
    level = normalize_cefr(level)
    key = id_key if id_key is not None else norm_phrase(phrase)
    extra = dict(extra or {})
    full_source = source
    if "WordNet" in source and "MAGPIE" in source:
        code = "WORDNET_MAGPIE"
        license_note = "Princeton WordNet 3.0 (WordNet License); example from MAGPIE corpus (CC0/CC BY)"
    elif "WordNet" in source:
        code = "WORDNET"
        license_note = "Princeton WordNet 3.0 (WordNet License)"
    elif "EnglishCue" in source:
        code = "ENGLISHCUE"
        license_note = "EnglishCue (CC BY 4.0)"
    elif "idioms.js" in source:
        code = "IDIOMASJS"
        license_note = "idioms.js (MIT License), editorially corrected"
    else:
        code = "CURATED"
        license_note = "Original English Master Academy editorial content (CC BY 4.0 cross-check where noted)"
    extra["attribution"] = license_note
    if meaning_am.strip():
        if source != "curated":
            extra.setdefault("englishSource", full_source)
        code = "CURATED"
    return {
        "id": stable_id("phr", f"{kind}|{key}", 12),
        "kind": kind,
        "phrase": phrase,
        "levelCode": level,
        "topic": topic,
        "register": register,
        "meaningEn": meaning_en.strip(),
        "meaningAm": meaning_am.strip(),
        "exampleEn": example_en.strip(),
        "exampleAm": example_am.strip(),
        "extraJson": json.dumps(extra, ensure_ascii=False, separators=(",", ":")),
        "meaningSource": code,
    }


def build_proverbs() -> list[dict[str, Any]]:
    rows = []
    for text, level, men, mam, ex in PROVERBS:
        rows.append(_row("PROVERB", text, level, "Wisdom & Proverbs", "neutral", men, mam, ex, "", source="curated"))
    return rows


def build_expressions() -> list[dict[str, Any]]:
    rows = []
    for text, level, topic, reg, mam, note in EXPRESSIONS:
        rows.append(_row(
            "EXPRESSION", text, level, topic, reg, note, mam, text, "",
            extra={"usageNoteEn": note}, source="curated",
        ))
    return rows


def build_collocations() -> list[dict[str, Any]]:
    data = _ec_file("*collocation*.json")
    rows = []
    seen: set[str] = set()
    for r in data:
        col = r["collocation"].strip()
        key = simple_key(col)
        if key in seen:
            continue
        seen.add(key)
        am = COLLOCATION_AM.get(col, "")
        rows.append(_row(
            "COLLOCATION", col, r.get("level", "B1"), r.get("group") or f"Collocations with {r.get('headword', '')}",
            "neutral", r["meaning"], am, r.get("example", ""), "",
            extra={"headword": r.get("headword", ""), "collocationType": r.get("kind", "")},
            source="EnglishCue CC BY 4.0 (English) + curated Amharic translation" if am else "EnglishCue CC BY 4.0",
        ))
    return rows


def build_confused_words() -> list[dict[str, Any]]:
    data = _ec_file("*confused*.json")
    rows = []
    seen: set[tuple[str, str]] = set()
    for r in data:
        pair = r["pair"]
        word = r["word"]
        if (pair, word.lower()) in seen:
            continue
        seen.add((pair, word.lower()))
        summary_am, word_map = CONFUSED_PAIRS_AM[pair]
        am = word_map[word]
        rows.append(_row(
            "CONFUSED_WORDS", word, r.get("level", "B1"), f"Confused words: {pair}",
            "neutral", f"{r['meaning']} (Confused with: {pair})", am, r.get("example", ""), "",
            extra={
                "pair": pair,
                "partOfSpeech": r.get("part_of_speech", ""),
                "tipEn": r.get("tip", ""),
                "contrastAm": summary_am,
            },
            source="EnglishCue CC BY 4.0 (English) + curated Amharic contrast",
            id_key=f"{pair}|{word.lower()}",
        ))
    return rows


def build_phrasal_verbs(wn: WordNetDb) -> list[dict[str, Any]]:
    rows: list[dict[str, Any]] = []
    seen: set[str] = set()
    curated_by_key = {norm_pv(r[0]): r for r in PHRASAL_VERBS_CURATED}

    # 1. Curated high-utility phrasal verbs (may be enriched by EnglishCue senses below)
    ec_by_pv: dict[str, list[dict[str, Any]]] = defaultdict(list)
    for r in _ec_file("*phrasal*.json"):
        ec_by_pv[r["phrasal_verb"].strip().lower()].append(r)

    emitted_ec_keys: set[str] = set()
    for pv, level, ptype, men, mam, ex_en, ex_am in PHRASAL_VERBS_CURATED:
        key = norm_pv(pv)
        if key in seen:
            continue
        seen.add(key)
        ec_matches = ec_by_pv.get(pv.lower(), [])
        if ec_matches:
            emitted_ec_keys.add(pv.lower())
            extra_defs = [m["meaning"] for m in ec_matches if m["meaning"].lower() not in men.lower()]
            if extra_defs:
                men = men + "; also: " + "; ".join(extra_defs)
        rows.append(_row(
            "PHRASAL_VERB", pv, level, "Everyday Phrasal Verbs", "neutral", men, mam, ex_en, ex_am,
            extra={"structure": ptype},
            source="curated bilingual entry (cross-checked with EnglishCue CC BY 4.0)",
            id_key=key,
        ))

    # 2. Remaining EnglishCue phrasal verbs, merging multiple senses per verb into one learner-friendly entry
    for pv_lower, senses in ec_by_pv.items():
        key = norm_pv(pv_lower)
        if key in seen or pv_lower in emitted_ec_keys:
            continue
        seen.add(key)
        am_senses = PV_EXTRA_AM.get(pv_lower)
        if isinstance(am_senses, str):
            am_senses = [am_senses]
        am_senses = am_senses or []
        defs = []
        ams = []
        examples = []
        for i, s in enumerate(senses, 1):
            defs.append(f"{i}. {s['meaning']}" if len(senses) > 1 else s["meaning"])
            if i - 1 < len(am_senses) and am_senses[i - 1]:
                ams.append(f"{i}. {am_senses[i - 1]}" if len(senses) > 1 else am_senses[i - 1])
            if s.get("example"):
                examples.append(s["example"])
        levels = [normalize_cefr(s.get("level", "B1")) for s in senses]
        level = min(levels, key=lambda c: CEFR_RANK[c])
        ptype = senses[0].get("type", "inseparable")
        rows.append(_row(
            "PHRASAL_VERB", pv_lower, level, "Everyday Phrasal Verbs", "neutral",
            " ".join(defs), " / ".join(ams), " / ".join(examples[:2]), "",
            extra={"structure": ptype, "synonyms": senses[0].get("synonyms", [])},
            source="EnglishCue CC BY 4.0 (English) + curated Amharic translation" if ams else "EnglishCue CC BY 4.0",
            id_key=key,
        ))

    # 3. Princeton WordNet 3.0 phrasal verbs (genuine base-form multiword VERBS with particles)
    wn_verbs = {l for l, ss in wn.by_lemma.items() if any(s.pos == "verb" for s in ss)}
    wn_candidates: dict[str, tuple[str, str, str, list[str]]] = {}
    for lemma, syns in wn.by_lemma.items():
        verb_syns = [s for s in syns if s.pos == "verb"]
        if not verb_syns:
            continue
        toks = lemma.split()
        if len(toks) < 2 or len(toks) > 3:
            continue
        if lemma.lower() in PV_WN_DROP:
            continue
        if toks[-1] not in PARTICLES:
            continue
        if toks[0] not in wn_verbs:
            continue
        if not re.fullmatch(r"[a-z][a-z'\- ]*", lemma):
            continue
        if any(len(t) < 2 for t in toks):
            continue
        # Best synset: prefer one with an example and concise definition
        best = sorted(verb_syns, key=lambda s: (-len(s.examples), len(s.definition)))[0]
        key = norm_pv(lemma)
        if key in seen:
            continue
        wn_candidates[key] = (lemma, best.definition, best.lexname, best.examples)

    # Order WordNet PVs by head-verb frequency so common ones come first, then include all valid ones
    def _head_rank(item: tuple[str, tuple[str, str, str, list[str]]]) -> tuple[int, str]:
        lemma = item[1][0]
        head = lemma.split()[0]
        return (-wn.sense_counts.get(head, 0), lemma)

    topic_map = {
        "verb.motion": "Movement & Travel",
        "verb.communication": "Communication",
        "verb.cognition": "Thinking & Learning",
        "verb.social": "Work & Society",
        "verb.change": "Change & Progress",
        "verb.consumption": "Food & Drink",
        "verb.emotion": "Feelings & Emotions",
        "verb.possession": "Money & Shopping",
        "verb.body": "Body & Health",
        "verb.creation": "Work & Creativity",
    }
    for rank_idx, (key, (lemma, definition, lexname, examples)) in enumerate(sorted(wn_candidates.items(), key=_head_rank)):
        # Approximate CEFR: common head verbs & short glosses -> B1/B2, rare/long -> C1
        head = lemma.split()[0]
        if rank_idx < 250:
            level = "B1"
        elif rank_idx < 700:
            level = "B2"
        else:
            level = "C1"
        rows.append(_row(
            "PHRASAL_VERB", lemma, level, topic_map.get(lexname, "General Phrasal Verbs"), "neutral",
            definition, "", examples[0] if examples else "", "",
            extra={"headVerb": head, "lexicographerFile": lexname},
            source="Princeton WordNet 3.0 (English definition; Amharic translation pending)",
            id_key=key,
        ))
    return rows


def _load_magpie_by_norm() -> dict[str, dict[str, Any]]:
    best: dict[str, dict[str, Any]] = {}
    path = RAW_DIR / "magpie.jsonl"
    if not path.exists():
        return best
    for line in path.read_text(encoding="utf-8").splitlines():
        if not line.strip():
            continue
        r = json.loads(line)
        if r.get("label") != "i" or float(r.get("confidence", 0)) < 0.99:
            continue
        n = norm_phrase(r["idiom"])
        if n not in best or float(r.get("confidence", 0)) > float(best[n].get("confidence", 0)):
            best[n] = r
    return best


def build_idioms(wn: WordNetDb) -> list[dict[str, Any]]:
    rows: list[dict[str, Any]] = []
    seen: set[str] = set()
    prov_norms = {norm_proverb(p[0]) for p in PROVERBS}
    prov_simple = {simple_key(p[0]) for p in PROVERBS}
    expr_norms = {norm_phrase(e[0]) for e in EXPRESSIONS} | {
        "i bet", "you bet", "without a doubt", "rise and shine", "last but not least",
        "get over it", "lend me your ear", "lend me your ears", "keep an eye on him",
        "use your loaf", "put a sock in it", "x marks the spot",
    }
    pv_curated_norms = {norm_pv(r[0]) for r in PHRASAL_VERBS_CURATED}
    ec_pv_norms = {norm_pv(r["phrasal_verb"]) for r in _ec_file("*phrasal*.json")}
    pv_routed = pv_curated_norms | ec_pv_norms | {
        norm_pv(x) for x in [
            "pipe down", "chow down", "chew someone out", "crack someone up", "chalk up",
            "clam up", "pig out", "hit the sheets", "jump ship", "cut class", "change your mind",
            "give it a shot", "break a leg",
        ]
    }

    extra_proverb_norms = {
        norm_proverb(x) for x in [
            "a bird in the hand is worth two in the bush", "a fool and his money are easily parted",
            "a house divided against itself cannot stand", "a leopard can't change his spots",
            "a penny saved is a penny earned", "a picture paints a thousand words",
            "don't look a gift horse in the mouth", "drastic times call for drastic measures",
            "idle hands are the devil's tools", "the bigger they are the harder they fall",
            "variety is the spice of life", "you are what you eat", "you can't take it with you",
            "learn from your mistakes",
        ]
    }

    def is_proverb(text: str) -> bool:
        return norm_proverb(text) in prov_norms or norm_proverb(text) in extra_proverb_norms or simple_key(text) in prov_simple

    # 1. Curated A-D (full bilingual entries with examples)
    curated_all = IDIOMS_A + IDIOMS_B + IDIOMS_C + IDIOMS_D
    for idiom, level, topic, men, mam, ex in curated_all:
        key = norm_phrase(idiom)
        if key in seen or is_proverb(idiom):
            continue
        seen.add(key)
        rows.append(_row(
            "IDIOM", idiom, level, topic, "neutral", men, mam, ex, "",
            extra={"registerNote": "idiomatic"}, source="curated bilingual entry", id_key=key,
        ))

    magpie = _load_magpie_by_norm()

    # 2. EnglishCue idioms (CC BY 4.0) with curated Amharic translations
    for r in _ec_file("*idiom*.json"):
        idiom = r["idiom"].strip()
        key = norm_phrase(idiom)
        if key in seen or key in expr_norms or key in pv_routed or is_proverb(idiom):
            continue
        if simple_key(idiom) == "break a leg":
            continue  # already in COLLOCATION; keep single primary entry
        seen.add(key)
        sk = simple_key(idiom)
        am = IDIOMS_EXTRA_AM.get(sk, "")
        # Fallback for UK/US simple-key variants
        if not am and "grain of salt" in sk:
            am = IDIOMS_EXTRA_AM.get(sk.replace("grain of salt", "pinch of salt"), "")
        if not am and "off your chest" in sk:
            am = IDIOMS_EXTRA_AM.get(sk.replace("off your chest", "off one s chest"), "")
        if not am and "speak your mind" in sk:
            am = IDIOMS_EXTRA_AM.get(sk.replace("speak your mind", "speak one s mind"), "")
        if not am and "tip of my tongue" in sk:
            am = IDIOMS_EXTRA_AM.get(sk.replace("tip of my tongue", "tip of your tongue"), "")
        m_row = magpie.get(key)
        ex = r.get("example", "") or (detokenize_bnc(m_row["context"]) if m_row else "")
        rows.append(_row(
            "IDIOM", idiom, r.get("level", "B2"), r.get("topic", "General Idioms"),
            r.get("register", "neutral"), r["meaning"], am, ex, "",
            extra={"similar": r.get("similar", []), "corpusExample": bool(m_row and not r.get("example"))},
            source="EnglishCue CC BY 4.0 (English) + curated Amharic translation" if am else "EnglishCue CC BY 4.0",
            id_key=key,
        ))

    # 3. idioms.js (MIT), filtered & corrected definitions + curated Amharic
    ij_path = RAW_DIR / "idioms_js" / "package" / "idioms.js"
    if ij_path.exists():
        text = ij_path.read_text(encoding="utf-8", errors="ignore")
        for m in re.finditer(r'idiom:\s*"((?:[^"\\]|\\.)*)"\s*,\s*meaning:\s*"((?:[^"\\]|\\.)*)"', text):
            idiom = m.group(1).strip()
            raw_def = m.group(2).replace('\\"', '"').strip()
            sk = simple_key(idiom)
            key = norm_phrase(idiom)
            if sk in IJ_DROP or key in seen or key in expr_norms or key in pv_routed or is_proverb(idiom):
                continue
            if sk == "from scratch to make from scratch":
                continue
            seen.add(key)
            men = IJ_DEF_OVERRIDES.get(sk, raw_def.rstrip("."))
            am = IDIOMS_EXTRA_AM.get(sk, "")
            if not am and sk == "chip on his shoulder":
                am = IDIOMS_EXTRA_AM.get("chip on your shoulder", "")
            if not am and sk == "apple of my eye":
                am = IDIOMS_EXTRA_AM.get("apple of your eye", "")
            if not am and sk == "go out on a limb":
                am = IDIOMS_EXTRA_AM.get("out on a limb", "")
            if not am and sk in ("pulling your leg", "pull somebody s leg"):
                am = IDIOMS_EXTRA_AM.get("pulling your leg", "በቀልድ ማታለል / መሸለል")
            if not am and sk == "wear your heart on your sleeve":
                am = IDIOMS_EXTRA_AM.get("wear your heart on your sleeve", "")
            if not am and sk == "come hell or high water":
                am = "ምንም ችግር ቢያጋጥም / ምንም ቢሆን"
            m_row = magpie.get(key)
            ex = detokenize_bnc(m_row["context"]) if m_row else ""
            words = len(idiom.split())
            level = "B2" if words <= 4 else "C1"
            rows.append(_row(
                "IDIOM", idiom[0].upper() + idiom[1:] if idiom.isupper() else idiom,
                level, "General Idioms", "informal", men, am, ex, "",
                extra={"corpusExample": bool(m_row)},
                source="idioms.js MIT (English, editorially corrected) + curated Amharic" if am else "idioms.js MIT (editorially corrected)",
                id_key=key,
            ))

    # 4. WordNet 3.0 dictionary-verified idioms attested figuratively in MAGPIE / BNC
    wn_norm: dict[str, tuple[str, list[Any]]] = {}
    for lemma, syns in wn.by_lemma.items():
        if " " in lemma:
            wn_norm.setdefault(norm_phrase(lemma), (lemma, syns))

    wn_added: list[tuple[str, str, Any, str]] = []
    for key, m_row in magpie.items():
        if key in seen or key in WN_IDIOM_DROP or key in expr_norms or key in pv_routed:
            continue
        if key not in wn_norm or is_proverb(m_row["idiom"]):
            continue
        lemma, syns = wn_norm[key]
        # Prefer figurative/idiomatic synset over literal sense
        if key == "take stock":
            best = next((s for s in syns if "critically" in s.definition), syns[0])
        elif key == "take the floor":
            best = next((s for s in syns if "speak" in s.definition), syns[0])
        else:
            best = sorted(syns, key=lambda s: (-len(s.examples), len(s.definition)))[0]
        if best.pos == "verb" and norm_pv(lemma) in pv_routed:
            continue
        seen.add(key)
        ex = detokenize_bnc(m_row["context"])
        wn_added.append((key, lemma, best, ex))

    wn_added.sort(key=lambda t: (-wn.sense_counts.get(t[1].split()[0], 0), t[1]))
    for idx, (key, lemma, best, ex) in enumerate(wn_added):
        level = "B2" if idx < 90 else "C1"
        am = IDIOMS_EXTRA_AM.get(simple_key(lemma), "")
        rows.append(_row(
            "IDIOM", lemma, level, "Corpus-Attested Idioms", "neutral", best.definition, am, ex, "",
            extra={"partOfSpeech": best.pos, "lexicographerFile": best.lexname, "corpusExample": True},
            source="Princeton WordNet 3.0 + MAGPIE/BNC example" + (" + curated Amharic" if am else " (English; Amharic pending)"),
            id_key=key,
        ))
    return rows


def build_phrases(wn: WordNetDb | None = None) -> list[dict[str, Any]]:
    wn = wn or WordNetDb()
    groups = {
        "PHRASAL_VERB": build_phrasal_verbs(wn),
        "IDIOM": build_idioms(wn),
        "PROVERB": build_proverbs(),
        "EXPRESSION": build_expressions(),
        "COLLOCATION": build_collocations(),
        "CONFUSED_WORDS": build_confused_words(),
    }
    all_rows: list[dict[str, Any]] = []
    for kind, rows in groups.items():
        with_am = sum(1 for r in rows if r["meaningAm"])
        print(f"[phrases] {kind:16s} total={len(rows):5d}  with_amharic={with_am:5d}")
        all_rows.extend(rows)
    # Cross-kind duplicate ID check
    ids = [r["id"] for r in all_rows]
    dup_ids = [k for k, v in Counter(ids).items() if v > 1]
    if dup_ids:
        raise AssertionError(f"Duplicate phrase IDs: {dup_ids[:10]}")
    return all_rows


if __name__ == "__main__":
    res = build_phrases()
    print("TOTAL PHRASE ROWS:", len(res))
