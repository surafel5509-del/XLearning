"""Public-domain Project Gutenberg reading passages (500+ words each) with
Amharic summaries, vocabulary targets, and 5 comprehension questions each.

Texts are lightly normalized for modern screen reading: 19th-century printer's
syllable hyphens (e.g. 'to-mor-row', 'wom-an') are rejoined using Princeton
WordNet validation, illustration tags are removed, and archaic 'said,--' dashes
are regularized. Wording is otherwise preserved and attributed.
"""
from __future__ import annotations

import re
from functools import lru_cache
from pathlib import Path

from common import RAW_DIR, WordNetDb, strip_gutenberg
from .reading_helpers import mcq, passage, tf

BALDWIN_ATTR = (
    "Adapted formatting from James Baldwin, Fifty Famous Stories Retold (1896), "
    "Project Gutenberg #18442 — US Public Domain."
)
WONDER_ATTR = (
    "From Henry Chase Hill (ed.), The Wonder Book of Knowledge (1921), "
    "Project Gutenberg #41111 — US Public Domain. Historical 1921 account."
)


@lru_cache(maxsize=1)
def _wn_words() -> set[str]:
    db = WordNetDb()
    words = set(db.by_lemma.keys())
    words.update({
        "goodbye", "goodby", "nowadays", "woodcutter", "natured", "alfred",
        "cincinnatus", "androclus", "barmecide", "schacabac", "aberbrothock",
        "picciola", "charney", "dionysius", "pythias", "damon", "raleigh", "inchcape",
        "although", "something", "anything", "everything", "nothing", "everybody",
        "somebody", "anybody", "nobody", "everyone", "someone", "anyone", "uncared",
    })
    return words


_HYPHEN_TOKEN = re.compile(r"[A-Za-z]+(?:-[A-Za-z]+)+")


def _rejoin_hyphen(match: re.Match) -> str:
    tok = match.group(0)
    vocab = _wn_words()
    parts = tok.split("-")
    # Remove syllable apostrophes in proper names beforehand (handled separately)
    joined = "".join(parts)
    jl = joined.lower()
    stems = {jl}
    for suf, repl in (("s", ""), ("es", ""), ("ed", ""), ("ed", "e"), ("ing", ""), ("ing", "e"), ("ly", "")):
        if jl.endswith(suf) and len(jl) - len(suf) >= 3:
            stems.add(jl[: len(jl) - len(suf)] + repl)
    if len(jl) > 5 and jl.endswith("ed") and jl[-3] == jl[-4]:
        stems.add(jl[:-3])
    if stems & vocab:
        return joined
    # Capitalized non-compound proper names (Androclus, Cincinnatus, Schacabac...)
    known_compounds = {"good-by", "good-bye", "half-drowned", "now-a-days", "base-ball", "ship-wreck"}
    if tok[0].isupper() and tok.lower() not in known_compounds:
        # If at least two fragments aren't standalone common English words, it is a syllabified name
        non_words = sum(1 for p in parts if p.lower() not in vocab)
        if non_words >= 1 and len(parts) >= 2:
            return joined
    # Greedy left-merge then right-merge if pair forms a real word
    out = parts[0]
    for part in parts[1:]:
        cand = out.split("-")[-1] + part
        if cand.lower() in vocab:
            prefix = out[: len(out) - len(out.split("-")[-1])]
            out = prefix + cand
        else:
            out = out + "-" + part
    segs = out.split("-")
    i = 1
    merged = [segs[0]]
    while i < len(segs):
        cand = merged[-1] + segs[i]
        if cand.lower() in vocab:
            merged[-1] = cand
        else:
            merged.append(segs[i])
        i += 1
    # Also merge trailing pieces if they form a word (ill-na-tured -> ill-natured)
    if len(merged) >= 3 and "".join(merged[1:]).lower() in vocab:
        merged = [merged[0], "".join(merged[1:])]
    return "-".join(merged)


def normalize_pd_text(text: str) -> list[str]:
    text = re.sub(r"\[Illustration:[\s\S]*?\]", "", text)
    text = re.sub(r"\[Illustration\]", "", text)
    # Remove printer's pronunciation apostrophes in capitalized names: An'dro-clus -> Andro-clus
    text = re.sub(r"\b([A-Z][A-Za-z-]*)'([a-z]+)", r"\1\2", text)
    text = text.replace("good-by", "goodbye").replace("good-bye", "goodbye")
    text = _HYPHEN_TOKEN.sub(_rejoin_hyphen, text)
    text = text.replace(",--", ",").replace("—", " — ").replace("--", " — ")
    paras = []
    for p in re.split(r"\n\s*\n", text):
        s = re.sub(r"\s+", " ", p).strip()
        if s:
            paras.append(s)
    return paras


@lru_cache(maxsize=1)
def _baldwin_story(heading: str) -> list[str]:
    raw = (RAW_DIR / "pg_fifty_stories" / "18442.txt").read_text(encoding="utf-8", errors="replace")
    txt = strip_gutenberg(raw)
    paras = re.split(r"\n\s*\n", txt)
    for i, p in enumerate(paras):
        t = " ".join(p.split())
        if t == heading:
            body: list[str] = []
            for q in paras[i + 1:]:
                qt = " ".join(q.split())
                if 4 < len(qt) < 55 and qt.isupper():
                    break
                body.append(q)
            return normalize_pd_text("\n\n".join(body))
    raise KeyError(f"Baldwin story not found: {heading}")


@lru_cache(maxsize=1)
def _wonder_oranges() -> list[str]:
    raw = (RAW_DIR / "pg_wonder_book" / "41111-0.txt").read_text(encoding="utf-8", errors="replace")
    wt = strip_gutenberg(raw)
    s = wt.find("The Story in a Box of California Oranges\n")
    e = wt.find("*       *       *", s)
    assert s > 0 and e > s
    paras = normalize_pd_text(wt[s:e])
    return [p for p in paras if not p.startswith("The Story in a Box")]


def build_gutenberg_passages() -> list[dict]:
    items = [
        passage(
            "rd_pd_alfred_cakes", "B1", "HISTORY",
            "King Alfred and the Cakes", "A classic tale of a king in disguise — James Baldwin (1896)",
            _baldwin_story("KING ALFRED AND THE CAKES."),
            "ዳኔዎች ከተሸነፈበት ትልቅ ውጊያ በኋላ ንጉሥ አልፍሬድ ብቻውን ሸሽቶ ወደ አንድ እንጨት ገላ መገዳት ቤት ገባ። ባለቤቷ እንደ ንጉሥ ሳታውቀው ለእሱ ምሳ በምትሰጠው ጊዜ እሳቷ ላይ የተቀመጡትን ኬኮች እንዳይጠቁሙ እንዲጠብቅ ጠየቀችው። አልፍሬድ ግን ሠራዊቱን እንዴት እንደገና በመሰብሰብ ጠላቶቹን እንደሚያሸንፍ በማሰብ ኬኮቹን ረሳቸውና ጠቁሙ። ሴቲትዋ ተቆጥታ ገሠጸችው፤ ንጉሡም ማንነቱን ሳይገልጽ በዝምታ ተቀበለ። ከጥቂት ቀናት በኋላ ሠራዊቱን አሰባስቦ ዳኔዎችን አሸነፈ።",
            ["fled", "hut", "hearth", "scattered", "ragged", "scolded", "gathered", "fierce"],
            [
                mcq("Why had King Alfred fled alone through the woods?",
                    ["The English army had been broken up and scattered", "He was visiting a woodcutter friend", "He wanted to learn baking", "The Danes had invited him to talk"],
                    "The English army had been broken up and scattered",
                    "After a great battle, 'the English army was broken up and scattered.'",
                    "ከትልቅ ውጊያ በኋላ የእንግሊዝ ሠራዊት ተበትኖ ስለነበር ብቻውን ሸሸ።"),
                mcq("Why did Alfred forget to watch the cakes?",
                    ["His mind was busy planning how to gather his army and drive out the Danes", "He fell fast asleep by the fire", "He disliked the woodcutter's wife", "He was looking for his horse"],
                    "His mind was busy planning how to gather his army and drive out the Danes",
                    "He forgot hunger and the cakes while 'making plans for tomorrow.'",
                    "ሠራዊቱን ሰብስቦ ዳኔዎችን ማስወጣት እንዳለበት በማሰብ ኬኮቹን ረሳ።"),
                mcq("What does 'burned to a crisp' mean in the passage?",
                    ["Completely overbaked and blackened", "Slightly warm and soft", "Raw in the middle", "Sweet and golden"],
                    "Completely overbaked and blackened",
                    "The cakes were smoking on the hearth because they were badly burned.",
                    "'burned to a crisp' ማለት ፈጽሞ ጠቅሞ ጥሪት መሆን ማለት ነው።"),
                tf("The woodcutter's wife knew she was speaking to the king.",
                   False,
                   "'She had no thought that he was the king.'",
                   "እሱ ንጉሥ መሆኑን ምንም አታውቅም ነበር።"),
                mcq("What can we infer about Alfred's character from his reaction to being scolded?",
                    ["He was humble enough not to reveal his rank in anger", "He was too frightened to speak", "He planned to punish her later", "He did not understand her language"],
                    "He was humble enough not to reveal his rank in anger",
                    "He 'laughed to himself' and accepted the scolding without pulling rank.",
                    "ማንነቱን በኩራት ሳይገልጽ በትሕትና መቀበሉ ባሕሪውን ያሳያል።"),
            ],
            attribution=BALDWIN_ATTR,
        ),
        passage(
            "rd_pd_androclus_lion", "B1", "SHORT_STORY",
            "Androclus and the Lion", "Kindness remembered — James Baldwin (1896)",
            _baldwin_story("ANDROCLUS AND THE LION."),
            "አንድሮክለስ የተባለ ባሪያ ከጭካኔ ጌታው ሸሽቶ ወደ ደን ገባ። በዋሻ ውስጥ ሳለ እግሩ በብላቴና ተወግሮ የሚሽከረከር አንበሳ ገባ። አንድሮክለስ ብላቴናውን አውጥቶለት ስለረዳው አንበሳው ጓደኛው ሆኖ በየቀኑ ምግብ ያመጣለት ነበር። ጊዜያዊ ወታደሮች አንድሮክለስን ይዘው ወደ ሮም ቢመልሡትም የሸሸ ባሪያ በረሃብ ያለ አንበሳ እንዲዋጋ ሕጉ ያስጠይቅ ነበር። በሜዳው ላይ የተለቀቀው አንበሳ ግን የዋሻው ጓደኛው ሲሆን ሳይጎዳው አንገቱን ለቀመለት። ሕዝቡም ለሁለቱም ነጻነት ጮኾ አወጡት።",
            ["slave", "cruel", "limped", "thorn", "paw", "befriended", "liberty", "rushed"],
            [
                mcq("Why was the lion limping when it entered the cave?",
                    ["A long, sharp thorn was stuck in its paw", "It had fought another lion", "It was old and blind", "A rock had fallen on its tail"],
                    "A long, sharp thorn was stuck in its paw",
                    "Androclus lifted the paw and saw 'a long, sharp thorn'.",
                    "ረጅምና ስለተነው ብላቴና በእግሩ ውስጥ ገብቶ ነበር።"),
                mcq("What was the punishment for a runaway slave in Rome at that time?",
                    ["Being made to fight a hungry lion", "Paying a large fine", "Working in a mine for ten years", "Leaving the city forever"],
                    "Being made to fight a hungry lion",
                    "The passage states the law directly: every runaway slave had to fight a hungry lion.",
                    "የሸሸ ባሪያ በረሃብ ከተጠመደ አንበሳ ጋር እንዲዋጋ ይደረግ ነበር።"),
                mcq("In this context, what does 'befriended' mean?",
                    ["Acted as a friend to", "Captured", "Paid money to", "Argued with"],
                    "Acted as a friend to",
                    "'No man has ever befriended me' = no human had shown him friendship.",
                    "'befriended' ማለት እንደ ጓደኛ ማድረግ / ወዳጅነት ማሳየት ነው።"),
                tf("Androclus cried out in terror when the lion reached him in the arena.",
                   False,
                   "He gave 'a great cry, not of fear, but of gladness' because he recognized his friend.",
                   "የጮኸው ከፍርሃት ሳይሆን ከደስታ ነበር፤ አንበሳውን አወቀው።"),
                mcq("What was the final outcome for Androclus and the lion?",
                    ["Both were freed and lived together in Rome", "Androclus was freed but the lion was kept caged", "Both were sent back to his master", "They escaped back to the forest"],
                    "Both were freed and lived together in Rome",
                    "The crowd demanded liberty for both, and they lived together in Rome.",
                    "ሁለቱም ነጻ ወጥተው በሮም አብረው ኖሩ።"),
            ],
            attribution=BALDWIN_ATTR,
        ),
        passage(
            "rd_pd_grace_darling", "B1", "HISTORY",
            "Grace Darling", "A lighthouse keeper's daughter braves a storm — James Baldwin (1896)",
            _baldwin_story("GRACE DARLING."),
            "የባህር መብራት ማረፊያ ጠባቂ ልጅ ግሬስ ዳርሊንግ በአውሎ ነፋስ ሌሊት የመርከብ አደጋ ደምቆ በደረሰባት ድንጋይ ላይ የተላሉትን ሰዎች ለመታደግ አባቷን አሳመነች። አባቷ በመጀመሪያ ማዕበሉ ከባድ ነው ብሎ ቢከለክልም፣ ግሬስ በከባዱ ባሕር ላይ ጀልባ በመንዳት ወደ መርከብ ቅሪቱ ደረሱ። አባቷ ሰዎችን ሲያወርድ እሷ ጀልባውን ከድንጋዩ እንዳይሰበር ቆጠበችው። ሁሉም ደህና ሲደርሱ የሰዎችን እንክብካቤ አደረገችላቸው። የጀግንነቷን ዝና ለማስታወስ በመቃብሯ ላይ የቀፎ ትይዛ የሴት ሐውልት ተቀርጿል።",
            ["wreck", "lighthouse", "oars", "clinging", "frail", "tender", "monument", "stormy"],
            [
                mcq("What first stopped Grace's father from wanting to row out?",
                    ["He knew the force of the mighty waves and thought they could not reach the wreck", "The boat had no oars", "He thought no one was alive", "He was waiting for a larger ship"],
                    "He knew the force of the mighty waves and thought they could not reach the wreck",
                    "'He was an old man, and he knew the force of the mighty waves.'",
                    "የማዕበሉን ጥንካሬ አውቆ ልደርሱ አይችሉም ብሎ አሰበ።"),
                mcq("What did Grace do while her father climbed onto the wreck?",
                    ["She held the boat steady against the waves and rocks", "She swam to the shore for help", "She lit the lighthouse lamp", "She cooked food for the sailors"],
                    "She held the boat steady against the waves and rocks",
                    "Grace held the frail boat so it wouldn't drift away or break on the rock.",
                    "ጀልባው እንዳይወሰድ ወይም በድንጋዩ እንዳይሰበር ይዛው ቆየች።"),
                mcq("What does 'frail' suggest about the boat?",
                    ["Delicate and easily damaged", "Very large and heavy", "Newly painted", "Powered by an engine"],
                    "Delicate and easily damaged",
                    "A 'frail boat' near sharp rocks is fragile and at risk of breaking.",
                    "'frail' ማለት ቀላል ሊሰበር የሚችል / በጣም አነሣሽ ያልጠነከረ ነው።"),
                tf("Grace was brave at sea but refused to care for the men afterward.",
                   False,
                   "She 'cared most kindly for the shipwrecked men' — tender as a nurse as well as brave.",
                   "በባህር ጀግና ስትሆን በኋላም እንደ ነርስ በርህራሄ እንከበከበቻቸው።"),
                mcq("What is carved on Grace Darling's monument?",
                    ["A woman lying at rest holding a boat's oar in her right hand", "A large sailing ship", "A lighthouse tower", "A lion and a crown"],
                    "A woman lying at rest holding a boat's oar in her right hand",
                    "The final sentence describes 'a woman lying at rest, with a boat's oar held fast in her right hand.'",
                    "ቀፎ በቀኝ እጇ ይዛ ተኝታ የተቀረጸ ሴት መልክ ነው።"),
            ],
            attribution=BALDWIN_ATTR,
        ),
        passage(
            "rd_pd_inchcape_rock", "B2", "SHORT_STORY",
            "The Inchcape Rock", "A warning bell and a pirate's cruel trick — James Baldwin (1896)",
            _baldwin_story("THE INCHCAPE ROCK."),
            "በስኮትላንድ የባህር ጠረፍ አቀባቢ ያለው የኢንችኬፕ ድንጋይ መርከቦችን ስላጠቃ አንድ አቦት (አባት) በተንሳፋፊ ቋጥ (buoy) ላይ ማዕበል ሲያነሣው የሚጮህ ደወል አስጠጋ። የባህር ሌባ ራልፍ ዘ ሮቨር የዚያን ደወል በቀልድ ቈርጦ ወደ ባህሩ ጠለለው። ብዙ ቀናት በኋላ በጥቁር ጭጋግ ውስጥ ሲመለስ ደወሉን በማለመሰማቱ መርከቡ በዚያው በኢንችኬፕ ድንጋዩ ላይ ተላላና ሰጠመ። ራልፍም በሠራው ክፋት ራሱ እንደተጎዳ ተመሰዘረ።",
            ["abbot", "buoy", "vessels", "steered", "plundered", "breakers", "lurch", "wretch"],
            [
                mcq("Why did the abbot place a bell on a buoy over the rock?",
                    ["So waves would ring it and warn sailors to steer around the hidden rock", "To call monks to prayer", "To catch fish", "To measure wind speed"],
                    "So waves would ring it and warn sailors to steer around the hidden rock",
                    "When sailors heard the bell, 'they knew just where the rock was, and they steered their vessels around it.'",
                    "ማዕበሉ ደወሉን ሲያንቀላፍለው መርከበኞች ድንጋዩ የት እንዳለ ይወቁ ዘንድ ነው።"),
                mcq("Why wasn't the bell ringing on the day Ralph cut it loose?",
                    ["The sea was calm with no waves to set the bell in motion", "The bell was broken by rust", "Sailors had muffled it", "It only rang at night"],
                    "The sea was calm with no waves to set the bell in motion",
                    "'The bell was not ringing that day. There were no waves to set it in motion.'",
                    "ባህሩ እንደ መስታወት ጸጥ ስላለ ማዕበል አልነበረም።"),
                mcq("What does 'scoured the seas' mean here?",
                    ["Searched and swept across the seas widely looking for ships to rob", "Cleaned the decks thoroughly", "Sailed slowly near shore", "Mapped the ocean floor"],
                    "Searched and swept across the seas widely looking for ships to rob",
                    "Ralph 'scoured the seas' and plundered many ships.",
                    "መርከቦችን ለመበዘበዝ ባህሩን በስፋት መፈለግ/ማጥራት ማለት ነው።"),
                tf("Ralph's own ship sank on the Inchcape Rock in thick fog.",
                   True,
                   "Returning in fog, he wished he could hear the bell — then crashed onto the very rock.",
                   "የራሱ መርከብ በጭጋግ ውስጥ በዚያው ድንጋይ ላይ ተላሎ ሰጠመ።"),
                mcq("What is the central irony of the story?",
                    ["Ralph's wish for the warning bell he destroyed comes too late to save him", "The abbot rewarded Ralph with gold", "The pirates saved the sailors", "The calm sea was more dangerous than the storm"],
                    "Ralph's wish for the warning bell he destroyed comes too late to save him",
                    "He removed the warning others needed, then needed that exact warning himself.",
                    "ራሱ ያጠፋውን የማስጠንቀቂያ ደወል በኋላ ራሱ ፈልጎታል።"),
            ],
            attribution=BALDWIN_ATTR,
        ),
        passage(
            "rd_pd_barmecide_feast", "B2", "SHORT_STORY",
            "The Barmecide Feast", "An imaginary banquet and a test of wit — James Baldwin (1896)",
            _baldwin_story("THE BARMECIDE FEAST."),
            "ባለጸጋ ሰው የሆነው ባርሜሲድ ለሁለት ቀን ሳይበላ የቆየውን ድኻ ሻካባክን ወደ ቤቱ ጋበዘው። ነገር ግን ውሃም ሳይመጣ እጁን እየታጠበ፣ ምግብም ሳይቀርብ እየቆረሰና እየበላ የሚመስል ተግባር ጀመረ። ሻካባክ ቀልዱን ተረድቶ እሱም እንደሚቀድስና እንደሚያመሰግን ግብዝ ተጫወተ። ወደ መጨረሻ ሲደርስ ወይን ሳይጠጣ እምቢ ባለውና በቁጥጥር ስር በመሆኑ ባርሜሲድ አድንቆት እንዲሁ ብልህና ትዕግሥተኛ በመሆኑ እውነተኛ ድግስ አቀረበለት፤ ከዚያም የቤቱ ሀላፊ ሆኖ እንዲኖር ጋበዘው።",
            ["rags", "scraps", "pretense", "carving", "hearty", "forbidden", "wits", "earnest"],
            [
                mcq("What did Schacabac see when the Barmecide pretended to wash his hands?",
                    ["No boy, no basin, and no water", "A golden basin of rose water", "Three servants with towels", "A fountain in the garden"],
                    "No boy, no basin, and no water",
                    "'Schacabac saw no boy, nor basin, nor water.'",
                    "ምንም ልጅም ሆነ መታጠቢያ ወይም ውሃ አልነበረም።"),
                mcq("How did Schacabac respond to the imaginary meal?",
                    ["He understood the joke and played along politely", "He shouted at the host and left", "He fell asleep at the table", "He demanded money instead"],
                    "He understood the joke and played along politely",
                    "He pretended to eat and praised the imaginary dishes.",
                    "ቀልዱን ተረድቶ በአክብሮት አብሮ ተጫወተ።"),
                mcq("In 'now we will sup in earnest', what does 'in earnest' mean?",
                    ["For real, seriously", "In anger", "Quickly", "In silence"],
                    "For real, seriously",
                    "Real servants and real food now replace the pretense.",
                    "'in earnest' ማለት በእውነት / በቁርጠኝነት (ከተቀለደ ሳይሆን) ነው።"),
                tf("Schacabac refused the imaginary wine because it was forbidden to him.",
                   True,
                   "He says 'I will drink no wine, for it is forbidden.'",
                   "ለእሱ የተከለከለ መሆኑን ነግሮ ወይን መጠጣት እምቢ አለ።"),
                mcq("Why did the Barmecide ask Schacabac to live with him and manage his house?",
                    ["He valued Schacabac's quick wits, self-restraint, and good understanding", "Schacabac was his long-lost brother", "He needed a cook", "He felt guilty for having no food"],
                    "He valued Schacabac's quick wits, self-restraint, and good understanding",
                    "'Your wits are quick, and you are ready always to make the best of everything.'",
                    "ብልህነቱን፣ ራስን የመቆጣጠር ችሎታውንና መልካም ምክሩን አድንቆታል።"),
            ],
            attribution=BALDWIN_ATTR,
        ),
        passage(
            "rd_pd_california_oranges", "B2", "EDUCATIONAL",
            "The Story in a Box of California Oranges", "Citrus growing and cooperative marketing in 1921 — The Wonder Book of Knowledge",
            _wonder_oranges(),
            "ይህ በ1921 የተጻፈ ትምህርታዊ ጽሑፍ ካሊፎርኒያ ውስጥ ብርቱካኖችና ሎሚዎች (citrus fruits) እንዴት እንደሚያድጉ፣ ጉዳት እንዳይደርስባቸው በሞላላ ውሃ እንደሚታጠቡና እንደሚደርቁ፣ በመለኪያ መሣሪያ በመጠናቸው እንዴት እንደሚመደቡ፣ በወረቀት ጠቅልለው በማቀዝቀዣ ባቡር መኪኖች ለስምንት ቀናት ተጓዝተው ወደ ምሥራቅ ገበያዎች እንደሚላኩ ይገልጻል። በመጨረሻም 8,000 አምራቾች የተቋቋሙባት ትርፍ ላታፈልግ የህብረት ስራ ማህበር (cooperative) የገበያ ወጪን በማራዘም ምርቱን ለሁሉም ተመጣጣኝ ዋጋ እንዳደረሰችው ያብራራል።",
            ["citrus", "citric", "graders", "tissue", "refrigerator", "nonprofit", "cooperative", "retail"],
            [
                mcq("Why are oranges and lemons called citrus fruits?",
                    ["Because of their content of citric acid", "Because they grow near cities", "Because they are always sweet", "Because they are shipped by rail"],
                    "Because of their content of citric acid",
                    "The second paragraph states: 'on account of their content of citric acid.'",
                    "በውስጣቸው ስላለው የሲትሪክ አሲድ (citric acid) ነው።"),
                mcq("How are oranges protected before being shipped?",
                    ["Each fruit is wrapped in tissue paper and packed firmly into a box", "They are frozen solid in water", "They are coated with wax and salt", "They are sealed in glass jars"],
                    "Each fruit is wrapped in tissue paper and packed firmly into a box",
                    "Packers 'place a tissue wrapper around it, and press it firmly into the shipping box.'",
                    "እያንዳንዱ ፍሬ በቲሹ ወረቀት ተጠቅሎ በጥብቅ ወደ ሳጥን ይጫናል።"),
                mcq("What does 'culls' refer to in the four grading classes?",
                    ["The lowest-quality class of fruit rejected from top grades", "The most expensive gift boxes", "Fruit pickers' tools", "A type of sweet lemon"],
                    "The lowest-quality class of fruit rejected from top grades",
                    "'Extra Choice, Choice, Standards and Culls' are listed 'in the order of their quality', making Culls the lowest.",
                    "በቅደም ተከተል በመጨረሻ ስላሉ ዝቅተኛ ጥራት ያላቸው ተጣራ ፍሬዎች ናቸው።"),
                tf("The 1921 California Fruit Growers' Exchange operated mainly to maximize private shareholder profit.",
                   False,
                   "It is described as 'a strictly non-profit, co-operative organization of 8,000 growers.'",
                   "ትርፍ ፈላጊ ሳይሆን የ8,000 አምራቾች የህብረት ስራ ማህበር ነበረች።"),
                mcq("According to the passage, why could US consumers buy citrus at affordable retail prices?",
                    ["The cooperative's marketing costs were lower than those of other crops", "The government gave oranges away free", "Refrigerator trains were unnecessary", "Oranges grew in every state"],
                    "The cooperative's marketing costs were lower than those of other crops",
                    "Lower cooperative marketing costs 'accounts in part for the fact' of affordable retail prices.",
                    "የማህበሩ የገበያ ማስገቢያ ወጪ ዝቅተኛ መሆኑ ተመጣጣኝ ዋጋን አስችሏል።"),
            ],
            attribution=WONDER_ATTR,
        ),
        passage(
            "rd_pd_bell_of_atri", "C1", "LONG_STORY",
            "The Bell of Atri", "When even a neglected horse found justice — James Baldwin (1896)",
            _baldwin_story("THE BELL OF ATRI."),
            "በአትሪ ከተማ ንጉሡ በገበያው አደባባይ ማንም ችግር ደርሶበት ሰው መጥቶ የሚንቀላፍለው የፍትሕ ደወል አስጠግጦ ከደወሉም ረጅም ገመድ እንዲንጠለጠል አደረገ። ጊዜ እየሄደ ሲሄድ ገመዱ ተሰብሮ በወይን ቅርንጫፍ ተተክሏል። አንድ ስስት ሀብታም የወታደር ፈረሱ ጎዶሎ ሲሆን ለእሱ መንከባከብ ትቶ በረሃብ እንዲንከራተት ሰረቀው። ረኃብተኛው ፈረስ አረጋግቶ የነበረውን አረንጓዴውን የወይን ቅርንጫፍ ለመብላት ሲጎትተው ደወሉ መንቀሳቀስ ጀመረ። ዳኞች መጥተው ፈረሱ በአገልጋዮቱ ሥራ ላይ የከፈለውን ክፍያ እንዲከፍሉት ወሰኑ፦ የሀብታሙ ገንዘብ እኩሌታ ለፈረሱ መጠለያ፣ ማሰማሪያና ምግብ እንዲያስገዛለት ይደረግ ዘንድ።",
            ["miser", "steed", "barren", "tendrils", "pleads", "peril", "graze", "judgment"],
            [
                mcq("What replaced the original rope of the Bell of Atri over time?",
                    ["A grapevine with fresh green leaves and tendrils", "An iron chain", "A silk ribbon", "A strip of leather"],
                    "A grapevine with fresh green leaves and tendrils",
                    "The horse saw 'the grapevine rope that hung from the bell of justice.'",
                    "የወይን ቅርንጫፍ (grapevine) ነበር የተሰቀለው።"),
                mcq("Why did the old horse pull on the vine?",
                    ["It was starving and wanted to eat the green leaves", "It knew how courts worked", "Its master ordered it to", "Boys tied it to the bell"],
                    "It was starving and wanted to eat the green leaves",
                    "'What a fine dinner they would be for a starving horse!'",
                    "ተርቦ አረንጓዴውን ቅጠል ለመብላት ጎትቶታል፤ ፈጽሞ ለፍርድ ቤት ሳይሆን።"),
                mcq("What does 'miser' mean in the passage?",
                    ["Someone who hoards wealth and spends as little as possible", "A brave soldier", "A cruel judge", "A traveling merchant"],
                    "Someone who hoards wealth and spends as little as possible",
                    "The master sat at home 'counting his bags of gold' while letting his horse starve.",
                    "'miser' ማለት ገንዘብ የሚከማችና መወጃን በከፍተኛ የሚጨቁን ስስት ሰው ነው።"),
                mcq("What sentence did the judges pass on the horse's master?",
                    ["Half his gold must be set aside for the horse's food, pasture, and warm stall", "He must pay ten silver coins", "He is banished from Atri", "He must give the horse away for free"],
                    "Half his gold must be set aside for the horse's food, pasture, and warm stall",
                    "The judges ordered that 'one half of all your gold shall be set aside...'.",
                    "የገንዘቡ እኩሌታ ለፈረሱ ምግብና መጠለያ እንዲውል ትዕዛዝ ሰጡ።"),
                mcq("Which theme best captures the story's message?",
                    ["Justice should protect even the powerless who cannot speak for themselves", "Wealth always wins in court", "Old animals are useless", "Judges should avoid working in the heat"],
                    "Justice should protect even the powerless who cannot speak for themselves",
                    "The judges take a dumb animal's accidental ringing as a genuine plea for justice.",
                    "ፍትሕ ለራሳቸው መናገር ለማይችሉ ደካሞችም መጠበቅ አለበት።"),
            ],
            attribution=BALDWIN_ATTR,
        ),
        passage(
            "rd_pd_cincinnatus", "C1", "HISTORY",
            "The Story of Cincinnatus", "From plow to absolute power — and back in sixteen days",
            _baldwin_story("THE STORY OF CINCINNATUS."),
            "ሲንሲናቶስ ሀብቱን አጥቶ በሮም አቀባቢ ባለው ትንሽ እርሻው ላይ በራሱ እጅ የሚሠራ አርሶ አደር ሆኖ ኖር። የተራሮቹ ወገኖች የሮምን ሠራዊት በጠባብ ሸለቆ ውስጥ ጥላቻ ውስጥ ሲያዝዙት የሮም ሽማግሌዎች ('Fathers') ሲንሲናቶስን ፍጹም ሥልጣን ሰጥተው ለመዳን ላኩበት። ከማርሻው በኩር ቀረበ፣ ወታደሮችንና ወጣቶችን ይዞ ጠላቶችን አሸነፈ። ራሱን ንጉሥ ሊያደርግ የሚችል ሲሆንም ሥልጣኑን ለሽማግሌዎች መልሶ በመስጠት ወደ እርሻው ተመለሰ፤ በሥልጣን የቆየው ለአሥራ ስድስት ቀናት ብቻ ነበር።",
            ["till", "plundering", "entrapped", "cloak", "errand", "banners", "noble", "grave"],
            [
                mcq("How had the Roman army been trapped?",
                    ["Mountain warriors blocked both ends of a narrow valley pass and threw rocks from above", "Their ships sank in a storm", "A bridge collapsed behind them", "They ran out of food in a desert"],
                    "Mountain warriors blocked both ends of a narrow valley pass and threw rocks from above",
                    "The survivors report the enemy 'were before us and behind us, and they were throwing rocks down upon us from above.'",
                    "ጠባቡን መተላለፊያ ከፊትና ከኋላ ዘግተው ከላይ ድንጋይ ይወረውሩባቸው ነበር።"),
                mcq("What did 'grave' mean when the Fathers 'were very grave'?",
                    ["Serious and solemn", "A burial place", "Angry and loud", "Careless"],
                    "Serious and solemn",
                    "Here 'grave' is an adjective describing solemn concern in a crisis.",
                    "እዚህ 'grave' ማለት ከባድ ጭንቀት የተሞላበት / ከባድ ቁጭት የያዘ ማለት ነው።"),
                mcq("What was Cincinnatus doing when the messengers arrived?",
                    ["Plowing his field", "Sitting in the Roman Senate", "Training soldiers", "Selling grain at market"],
                    "Plowing his field",
                    "'Cincinnatus was in the field plowing when the men... came in great haste.'",
                    "እርሻውን እያረሰ ነበር።"),
                tf("Cincinnatus kept absolute power until his death.",
                   False,
                   "He returned power to the Fathers after only sixteen days and went back to his farm.",
                   "ለ16 ቀናት ብቻ ነበር በሥልጣን የቆየው፤ ከዚያ መልሶ ሰጠ።"),
                mcq("Why is Cincinnatus presented as an admirable leader?",
                    ["He used emergency power only to save the republic and voluntarily gave it up", "He conquered foreign lands for gold", "He refused to help when asked", "He made himself king by force"],
                    "He used emergency power only to save the republic and voluntarily gave it up",
                    "Despite having power to become king, he surrendered it as soon as Rome was safe.",
                    "የድንገተኛ ሥልጣኑን አገሪቱን ካዳነ በኋላ በፈቃዱ መልሶ በመስጠቱ ነው።"),
            ],
            attribution=BALDWIN_ATTR,
        ),
        passage(
            "rd_pd_picciola", "C2", "LONG_STORY",
            "Picciola", "A prisoner's flower, compassion, and freedom — James Baldwin (1896)",
            _baldwin_story("PICCIOLA."),
            "በፈረንሣይ እስር ቤት ያለ ማንነት በዓመፅ ታስሮ የነበረው ቻርኒ መጽሐፍም፣ ብዕርም ወረቀትም አልነበረውም። አንድ ቀን በእስር ቤቱ ወጥ አደባባይ በድንጋዮች መካከል ብቅ ያለ ትንሽ ተክል አየ፤ በመጀመሪያ ሊረግጠው ቢልም መከላከያ ሽፋን እንዳለው ተረድቶ ተው። ተክሉን 'ፒቾላ' ብሎ ሰየመው፣ ከእንጨቱ መብራት አካባቢውን ጎራ ሠራለት፣ በገዳይ እሳት አረቦ ብዕርና በእጅ ጠባብ ላይ ጽሑፍ ጀመረ። ተክሉ ሲደርቅ የእስር ቤቱ ድንጋዮች መነሣት ስለነበረባቸው የጠላቱን ናፖሊየንን እርዳታ ለመማፀን ተገደደ። የናፖሊየን ሚስት ታሪኩን ሰምታ በሰው ልብ ህመም ተነክታ ድንጋዮቹን አስነሣችና ቻርኒንም ነጻ አወጣችው።",
            ["wrongfully", "sprouted", "scorched", "jailer", "withering", "droop", "cherished", "handkerchief"],
            [
                mcq("Why did Charney initially decide NOT to crush the sprout?",
                    ["He noticed a soft protective coating over its leaf", "The jailer threatened him", "It was already flowering", "He thought it was valuable medicine"],
                    "He noticed a soft protective coating over its leaf",
                    "'This coating is to keep it safe. I must not harm it.'",
                    "ቅጠሉ ላይ የነበረውን ለስላሳ መከላከያ ሽፋን አይቶ መጎዳት እንደሌለበት አሰበ።"),
                mcq("How did Charney manage to write about the plant without pen or paper?",
                    ["He made soot-and-water ink and wrote with a sharpened stick on his handkerchief", "He carved letters into the prison wall", "The jailer lent him a notebook", "He memorized a poem"],
                    "He made soot-and-water ink and wrote with a sharpened stick on his handkerchief",
                    "'with soot and water he made some ink; he spread out his handkerchief for paper; he used a sharpened stick for a pen'.",
                    "ከገዳይና ውሃ ቀለም ሠርቶ በስብስብ እንጨት በእጅ ጠባቡ ላይ ጻፈ።"),
                mcq("Why was the plant dying despite Charney giving it water?",
                    ["The prison-yard paving stones restricted its roots and would not let it live", "Insects ate its roots", "The jailer's dog dug it up", "Winter frost killed it"],
                    "The prison-yard paving stones restricted its roots and would not let it live",
                    "'The stones of the prison yard would not let the plant live' — they had to be taken up.",
                    "የእግሩ ድንጋዮች ሥሮቹ እንዳይሰፉና ተክሉ እንዳይኖር አግደውታል።"),
                mcq("What does Charney's decision to appeal to Napoleon reveal?",
                    ["His devotion to the plant overcame his pride and hatred of the emperor", "He wanted a personal pardon only", "He admired Napoleon's gardening", "He hoped for a cash reward"],
                    "His devotion to the plant overcame his pride and hatred of the emperor",
                    "It was hard 'to ask a favor of the man whom he hated... But for the sake of Picciola he would do it.'",
                    "ለፒቾላ መንፈስ ቀላሉ ኩራቱንና ለናፖሊየን የነበረውን ጥላቻ አሸንፏል።"),
                tf("It was Napoleon's wife whose compassion led to Charney's release.",
                   True,
                   "'The emperor's kind wife had heard the story... Surely... it can do us no good to keep such a man in prison.'",
                   "የናፖሊየን ሚስት በርህራሄ ተነክታ ነጻ እንዲወጣ መንስኤ ሆነች።"),
            ],
            attribution=BALDWIN_ATTR,
        ),
    ]
    return items


if __name__ == "__main__":
    ps = build_gutenberg_passages()
    for p in ps:
        print(p["id"], p["level"], p["wordCount"], "FK:", p["fleschKincaidGrade"])
        rem = re.findall(r"\b[A-Za-z]+-[A-Za-z]+-[A-Za-z]+\b", p["bodyText"])
        assert not rem, (p["id"], rem)
    print("Total PD passages:", len(ps))
