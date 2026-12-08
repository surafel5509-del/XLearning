package com.englishmaster.academy.core.common

enum class CefrLevel(
    val code: String,
    val rank: Int,
    val titleEn: String,
    val titleAm: String,
    val shortLabel: String,
    val colorHex: String,
    val targetVocab: Int,
    val targetHours: Int
) {
    PRE_A1("PRE_A1", 0, "Absolute Beginner", "ፍጹም ጀማሪ", "Pre-A1", "#5B8DEF", 250, 30),
    A1("A1", 1, "Beginner", "ጀማሪ", "A1", "#3AAFA9", 700, 70),
    A2("A2", 2, "Elementary", "መካከለኛ ጀማሪ", "A2", "#38B000", 1500, 110),
    B1("B1", 3, "Intermediate", "መካከለኛ", "B1", "#F59E0B", 2500, 170),
    B2("B2", 4, "Upper Intermediate", "ከፍተኛ መካከለኛ", "B2", "#F97316", 4000, 220),
    C1("C1", 5, "Advanced", "ላቀ", "C1", "#8B5CF6", 6000, 260),
    C2("C2", 6, "Proficiency", "ባለሙያ ደረጃ", "C2", "#EC4899", 8500, 320);

    val next: CefrLevel? get() = entries.getOrNull(ordinal + 1)
    val previous: CefrLevel? get() = entries.getOrNull(ordinal - 1)

    companion object {
        fun fromCode(code: String?): CefrLevel =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) || it.name.equals(code, ignoreCase = true) }
                ?: when (code?.uppercase()?.replace("-", "_")) {
                    "PREA1", "0", "PRE_A1" -> PRE_A1
                    else -> A1
                }

        fun fromRank(rank: Int): CefrLevel = entries.firstOrNull { it.rank == rank } ?: A1
    }
}

enum class Skill(val labelEn: String, val labelAm: String) {
    GRAMMAR("Grammar", "ሰዋሰው"),
    VOCABULARY("Vocabulary", "ቃላት"),
    READING("Reading", "ንባብ"),
    LISTENING("Listening", "ማዳመጥ"),
    SPEAKING("Speaking", "ንግግር"),
    WRITING("Writing", "ጽሑፍ"),
    PRONUNCIATION("Pronunciation", "አጠራር"),
    PHRASES("Phrases & Idioms", "ሐረጎች እና አረፍተ ነገሮች"),
    MIXED("Mixed Skills", "ድብልቅ ችሎታዎች");

    companion object {
        fun fromName(value: String?): Skill = entries.firstOrNull { it.name.equals(value, true) } ?: MIXED
    }
}

enum class ContentTrack(val titleEn: String, val titleAm: String) {
    CORE("Core Curriculum", "ዋና ሥርዓተ ትምህርት"),
    BUSINESS("Business English Academy", "የቢዝነስ እንግሊዝኛ አካዳሚ"),
    ACADEMIC("Academic English Academy", "የአካዳሚክ እንግሊዝኛ አካዳሚ"),
    UNIVERSITY("University Preparation", "የዩኒቨርሲቲ ዝግጅት"),
    INTERVIEW("Interview Preparation", "የቃለ መጠይቅ ዝግጅት");

    companion object {
        fun fromName(value: String?): ContentTrack = entries.firstOrNull { it.name.equals(value, true) } ?: CORE
    }
}

enum class QuestionType {
    MCQ, FILL_BLANK, REORDER, TRUE_FALSE, MATCHING, DICTATION, ERROR_CORRECTION;

    companion object {
        fun fromName(value: String?): QuestionType = entries.firstOrNull { it.name.equals(value, true) } ?: MCQ
    }
}

enum class ExamKind(val titleEn: String, val titleAm: String) {
    UNIT_TEST("Unit Test", "የክፍል ፈተና"),
    LEVEL_FINAL("Level Final Exam", "የደረጃ መጨረሻ ፈተና"),
    GRAMMAR_EXAM("Grammar Examination", "የሰዋሰው ፈተና"),
    PLACEMENT("Placement Test", "የደረጃ መለየት ፈተና"),
    IELTS_STYLE("IELTS-Style Practice", "የIELTS አይነት ልምምድ"),
    TOEFL_STYLE("TOEFL-Style Practice", "የTOEFL አይነት ልምምድ"),
    UNIVERSITY("University Readiness Exam", "የዩኒቨርሲቲ ዝግጅት ፈተና"),
    INTERVIEW("Interview Assessment", "የቃለ መጠይቅ ግምገማ");

    companion object {
        fun fromName(value: String?): ExamKind = entries.firstOrNull { it.name.equals(value, true) } ?: UNIT_TEST
    }
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Selectable brand palettes (all pairs meet WCAG AA for primary/onPrimary and surface/onSurface). */
enum class AppThemePalette(val labelEn: String, val labelAm: String) {
    ROYAL_INDIGO("Academy Blue", "አካዳሚ ሰማያዊ"),
    EMERALD_SCHOLAR("Emerald Scholar", "ኤምራልድ"),
    OCEAN_BLUE("Ocean Blue", "ሰማያዊ"),
    TERRACOTTA("Terracotta", "ቴራኮታ"),
    VIOLET_NOVA("Violet Nova", "ቫዮሌት ኖቫ"),
    CRIMSON_ROSE("Crimson Rose", "ክሪምሰን ሮዝ");

    companion object {
        fun fromName(value: String?): AppThemePalette =
            entries.firstOrNull { it.name == value } ?: ROYAL_INDIGO
    }
}
enum class UiLanguage(val tag: String, val nativeLabel: String) { ENGLISH("en", "English"), AMHARIC("am", "አማርኛ") }
enum class LearningMode(val labelEn: String) {
    BILINGUAL("Bilingual (English + Amharic)"),
    ENGLISH_ONLY("English only (immersive)")
}
enum class Accent(val localeTag: String, val labelEn: String) {
    US("en-US", "American English"),
    GB("en-GB", "British English")
}

enum class PhraseKind(val titleEn: String, val titleAm: String) {
    PHRASAL_VERB("Phrasal Verbs", "ተሳታፊ ግሶች"),
    IDIOM("Idioms", "አረፍተ ነገሮች"),
    PROVERB("Proverbs", "ምሳሌያዊ አነጋገሮች"),
    EXPRESSION("Common Expressions", "ተልሳሳ የንግግር አገላለጾች"),
    COLLOCATION("Collocations", "በጋራ የሚጠቀሙ ቃላት"),
    CONFUSED_WORDS("Commonly Confused Words", "በብዛኝ የሚታወሩ ቃላት");

    companion object {
        fun fromName(value: String?): PhraseKind = entries.firstOrNull { it.name.equals(value, true) } ?: EXPRESSION
    }
}

enum class ReadingGenre(val titleEn: String, val titleAm: String) {
    SHORT_STORY("Short Stories", "አጫጭር ተረቶች"),
    LONG_STORY("Long Stories", "ረጅም ተረቶች"),
    FABLE("Fables & Morals", "ተረት ተረቶች"),
    EDUCATIONAL("Educational Articles", "ትምህርታዊ ጽሑፎች"),
    EVERYDAY("Everyday English", "የዕለት ተዕለት እንግሊዝኛ"),
    SCIENCE("Science", "ሳይንስ"),
    HISTORY("History", "ታሪክ"),
    BUSINESS("Business English", "የቢዝነስ እንግሊዝኛ"),
    ACADEMIC("Academic Passages", "አካዳሚክ ጽሑፎች");

    companion object {
        fun fromName(value: String?): ReadingGenre = entries.firstOrNull { it.name.equals(value, true) } ?: EDUCATIONAL
    }
}

enum class ListeningGenre(val titleEn: String) {
    SHORT_CONVERSATION("Short Conversation"),
    LONG_CONVERSATION("Long Conversation"),
    STORY("Story"),
    NEWS("News Report"),
    ANNOUNCEMENT("Announcement"),
    LECTURE("Mini Lecture");

    companion object {
        fun fromName(value: String?): ListeningGenre = entries.firstOrNull { it.name.equals(value, true) } ?: SHORT_CONVERSATION
    }
}

enum class SpeakingCategory(val titleEn: String, val titleAm: String) {
    SELF_INTRO("Self Introduction", "ራስን ማስተዋወቅ"),
    FAMILY("Family Conversations", "የቤተሰብ ውይይት"),
    SCHOOL("At School", "በትምህርት ቤት"),
    WORKPLACE("Workplace", "በስራ ቦታ"),
    SHOPPING("Shopping", "ግዢ"),
    TRAVEL("Travel", "ጉዞ"),
    RESTAURANT("At a Restaurant", "በምግብ ቤት"),
    AIRPORT("At the Airport", "በአውሮፕላን ማረፊያ"),
    HOSPITAL("At a Hospital", "በሆስፒታል"),
    INTERVIEW("Job Interviews", "የስራ ቃለ መጠይቅ"),
    BUSINESS_MEETING("Business Meetings", "የቢዝነስ ስብሰባ"),
    PUBLIC_SPEAKING("Public Speaking", "በሕዝብ ፊት ንግግር"),
    MAKING_FRIENDS("Making Friends", "ጓደኞችን መፍጠር"),
    DIRECTIONS("Asking for Directions", "አቅጣጫ መጠየቅ"),
    DAILY("Daily Communication", "ዕለታዊ ግንኙነት");

    companion object {
        fun fromName(value: String?): SpeakingCategory = entries.firstOrNull { it.name.equals(value, true) } ?: DAILY
    }
}

enum class GameType(
    val titleEn: String,
    val titleAm: String,
    val skill: Skill,
    val baseXp: Int,
    val descriptionEn: String
) {
    WORD_MATCHING("Word Matching", "ቃላት ማጣመድ", Skill.VOCABULARY, 20, "Match English words with their Amharic or English meanings against the clock."),
    WORD_PUZZLE("Word Puzzle", "የቃላት እንቆቅልሽ", Skill.VOCABULARY, 25, "Deduce the hidden word from progressive letter and meaning clues."),
    SPELLING_CHALLENGE("Spelling Challenge", "የፊደል አጻጻፍ", Skill.VOCABULARY, 20, "Listen or read the definition and spell the word accurately."),
    GRAMMAR_BATTLE("Grammar Battle", "የሰዋሰው ውድድር", Skill.GRAMMAR, 30, "Face a local rule-based rival in a best-of-10 grammar duel."),
    SENTENCE_BUILDING("Sentence Building", "አረፍተ ነገር መገንባት", Skill.GRAMMAR, 25, "Arrange shuffled words into grammatically correct English sentences."),
    MEMORY_CARDS("Vocabulary Memory", "የቃላት ትውስታ ካርዶች", Skill.VOCABULARY, 20, "Flip cards and pair words with translations in as few moves as possible."),
    CROSSWORD("Crossword", "ክሮስወርድ", Skill.VOCABULARY, 35, "Solve an intersecting crossword grid generated from your current level."),
    WORD_SCRAMBLE("Word Scramble", "ቃላት ማሰለፍ", Skill.VOCABULARY, 15, "Unscramble mixed-up letters to form the correct word."),
    MISSING_WORD("Missing Word", "የጎደለ ቃል", Skill.GRAMMAR, 15, "Choose the missing word that completes each sentence naturally."),
    LISTENING_CHALLENGE("Listening Challenge", "የማዳመጥ ፈተና", Skill.LISTENING, 25, "Listen to a bundled audio clip and identify what was said."),
    SPEED_QUIZ("Speed Quiz", "የፍጥነት ጥያቄዎች", Skill.MIXED, 20, "Answer as many mixed questions as you can in 60 seconds."),
    DAILY_CHALLENGE("Daily Challenge", "የዕለቱ ፈተና", Skill.MIXED, 30, "A fresh deterministic set of 10 challenges every calendar day."),
    LOCAL_RIVAL("Academy Rival Cup", "የአካዳሚ ውድድር", Skill.MIXED, 40, "Compete across three rounds against simulated local rivals with distinct skill profiles.");

    companion object {
        fun fromName(value: String?): GameType = entries.firstOrNull { it.name.equals(value, true) } ?: WORD_MATCHING
    }
}

/** Self-assessed recall quality for the Spaced Repetition System (SM-2 derived). */
enum class SrsRating(val grade: Int, val labelEn: String, val labelAm: String) {
    AGAIN(1, "Again", "እንደገና"),
    HARD(3, "Hard", "ከባድ"),
    GOOD(4, "Good", "ጥሩ"),
    EASY(5, "Easy", "ቀላል")
}

enum class SrsCardState { NEW, LEARNING, REVIEW, RELEARNING, MASTERED }

enum class BookmarkType(val labelEn: String) {
    LESSON("Lesson"), WORD("Word"), GRAMMAR("Grammar"), READING("Reading"),
    LISTENING("Listening"), PHRASE("Phrase"), SPEAKING("Speaking"), NOTE("Note");

    companion object {
        fun fromName(value: String?): BookmarkType = entries.firstOrNull { it.name.equals(value, true) } ?: LESSON
    }
}
