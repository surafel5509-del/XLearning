package com.englishmaster.academy.domain.model

import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.ContentTrack
import com.englishmaster.academy.core.common.ExamKind
import com.englishmaster.academy.core.common.ListeningGenre
import com.englishmaster.academy.core.common.PhraseKind
import com.englishmaster.academy.core.common.QuestionType
import com.englishmaster.academy.core.common.ReadingGenre
import com.englishmaster.academy.core.common.Skill
import com.englishmaster.academy.core.common.SpeakingCategory

data class AcademyLevel(
    val level: CefrLevel,
    val descriptionEn: String,
    val descriptionAm: String,
    val objectivesEn: List<String>,
    val objectivesAm: List<String>
)

data class CourseUnit(
    val id: String,
    val level: CefrLevel,
    val unitNumber: Int,
    val titleEn: String,
    val titleAm: String,
    val theme: String,
    val summaryEn: String,
    val summaryAm: String,
    val unitTestExamId: String
)

enum class BlockKind { HEADING, PARAGRAPH, EXAMPLE, TIP, FORMULA, DIALOGUE, WARNING, AMHARIC_NOTE }

data class ContentBlock(
    val kind: BlockKind,
    val textEn: String,
    val textAm: String = "",
    val items: List<String> = emptyList()
)

data class SpeakingTask(
    val promptEn: String,
    val promptAm: String,
    val sampleAnswerEn: String,
    val keyPhrases: List<String>
)

enum class WritingGenre(val titleEn: String, val titleAm: String) {
    SENTENCE("Sentence Construction", "አረፍተ ነገር መገንባት"),
    PARAGRAPH("Paragraph", "አንቀጽ"),
    ESSAY("Essay", "ጽሑፍ (Essay)"),
    LETTER_FORMAL("Formal Letter", "መደበኛ ደብዳቤ"),
    LETTER_INFORMAL("Informal Letter", "ለጓደኛ የሚጻፍ ደብዳቤ"),
    EMAIL_FORMAL("Formal Email", "መደበኛ ኢሜይል"),
    EMAIL_INFORMAL("Informal Email", "ለጓደኛ የሚጻፍ ኢሜይል"),
    DESCRIPTIVE("Descriptive", "መግለጫዊ"),
    NARRATIVE("Narrative", "ተረት አፈታሪክ"),
    ARGUMENTATIVE("Argumentative", "ክርክር የተመሰረተበት");

    companion object {
        fun fromName(value: String?): WritingGenre = entries.firstOrNull { it.name.equals(value, true) } ?: PARAGRAPH
    }
}

data class WritingTask(
    val id: String,
    val level: CefrLevel,
    val genre: WritingGenre,
    val titleEn: String,
    val titleAm: String,
    val promptEn: String,
    val promptAm: String,
    val minWords: Int,
    val targetWords: Int,
    val structureHints: List<String>,
    val usefulPhrases: List<String>,
    val modelAnswerEn: String,
    val modelAnswerNotes: List<String>
)

data class Lesson(
    val id: String,
    val level: CefrLevel,
    val unitId: String?,
    val track: ContentTrack,
    val lessonNumber: Int,
    val titleEn: String,
    val titleAm: String,
    val objectives: List<String>,
    val grammarTopicIds: List<String>,
    val vocabWordIds: List<Long>,
    val readingPassageId: String?,
    val listeningTrackId: String?,
    val speakingScenarioId: String?,
    val speakingTask: SpeakingTask?,
    val writingTask: WritingTask?,
    val contentBlocks: List<ContentBlock>,
    val exerciseQuestionIds: List<String>,
    val estimatedMinutes: Int,
    val xpReward: Int
)

data class GrammarSection(
    val headingEn: String,
    val headingAm: String,
    val bodyEn: String,
    val bodyAm: String = "",
    val bulletPoints: List<String> = emptyList()
)

data class ExamplePair(val en: String, val am: String = "", val noteEn: String = "")

data class MistakePair(
    val wrong: String,
    val correct: String,
    val explanationEn: String,
    val explanationAm: String = ""
)

data class FormulaRow(val form: String, val structureEn: String, val exampleEn: String)

data class GrammarTopic(
    val id: String,
    val level: CefrLevel,
    val category: String,
    val titleEn: String,
    val titleAm: String,
    val summaryEn: String,
    val summaryAm: String,
    val sections: List<GrammarSection>,
    val explanationAm: String,
    val formulae: List<FormulaRow>,
    val examples: List<ExamplePair>,
    val commonMistakes: List<MistakePair>,
    val exerciseQuestionIds: List<String>
)

data class VocabWord(
    val id: Long,
    val word: String,
    val normalizedWord: String,
    val partOfSpeech: String,
    val level: CefrLevel,
    val category: String,
    val definitionEn: String,
    val translationAm: String,
    val exampleEn: String,
    val exampleAm: String,
    val ipaUs: String,
    val ipaGb: String,
    val synonyms: List<String>,
    val antonyms: List<String>,
    val bundledAudioUs: String?,
    val bundledAudioGb: String?,
    val frequencyRank: Int,
    val translationSource: String
) {
    val isCuratedAmharic: Boolean get() = translationSource == "CURATED"
}

data class ReadingPassage(
    val id: String,
    val level: CefrLevel,
    val genre: ReadingGenre,
    val titleEn: String,
    val subtitle: String,
    val paragraphs: List<String>,
    val summaryAm: String,
    val wordCount: Int,
    val estimatedMinutes: Int,
    val fleschKincaidGrade: Float,
    val sourceAttribution: String,
    val vocabWordIds: List<Long>,
    val questionIds: List<String>
) {
    val bodyText: String get() = paragraphs.joinToString("\n\n")
}

data class TranscriptLine(
    val speaker: String,
    val text: String,
    val startSeconds: Int = 0
)

data class ListeningTrack(
    val id: String,
    val level: CefrLevel,
    val genre: ListeningGenre,
    val titleEn: String,
    val titleAm: String,
    val accent: String,
    val audioPath: String,
    val durationSeconds: Int,
    val transcript: List<TranscriptLine>,
    val glossary: List<ExamplePair>,
    val questionIds: List<String>,
    val dictationText: String
)

data class UsefulPhrase(val en: String, val am: String, val noteEn: String = "")

data class DialogueTurn(
    val speaker: String,
    val textEn: String,
    val textAm: String = "",
    val audioPath: String? = null,
    val noteEn: String = ""
)

enum class ChoiceQuality(val points: Int) { BEST(10), ACCEPTABLE(6), POOR(2) }

data class DialogueChoice(
    val id: String,
    val textEn: String,
    val quality: ChoiceQuality,
    val feedbackEn: String,
    val feedbackAm: String,
    val nextNodeId: String?
)

data class DialogueNode(
    val id: String,
    val npcLineEn: String,
    val npcLineAm: String = "",
    val npcAudioPath: String? = null,
    val choices: List<DialogueChoice> = emptyList(),
    val isEnding: Boolean = false,
    val endingNoteEn: String = ""
)

data class SpeakingScenario(
    val id: String,
    val level: CefrLevel,
    val category: SpeakingCategory,
    val titleEn: String,
    val titleAm: String,
    val descriptionEn: String,
    val descriptionAm: String,
    val usefulPhrases: List<UsefulPhrase>,
    val dialogue: List<DialogueTurn>,
    val simulatorNodes: List<DialogueNode>,
    val startNodeId: String,
    val pronunciationFocus: List<String>
)

data class PhraseEntry(
    val id: String,
    val kind: PhraseKind,
    val phrase: String,
    val level: CefrLevel,
    val topic: String,
    val register: String,
    val meaningEn: String,
    val meaningAm: String,
    val exampleEn: String,
    val exampleAm: String,
    val synonyms: List<String> = emptyList(),
    val similar: List<String> = emptyList(),
    val grammarNote: String = "",
    val meaningSource: String = "CURATED"
)

data class PronunciationItem(
    val id: String,
    val kind: String,
    val symbol: String,
    val titleEn: String,
    val titleAm: String,
    val descriptionEn: String,
    val descriptionAm: String,
    val exampleWords: List<String>,
    val audioUs: String?,
    val audioGb: String?,
    val tips: List<String>
)

data class Question(
    val id: String,
    val skill: Skill,
    val type: QuestionType,
    val level: CefrLevel,
    val ownerId: String,
    val promptEn: String,
    val promptAm: String,
    val contextText: String,
    val options: List<String>,
    val correctAnswer: String,
    val explanationEn: String,
    val explanationAm: String,
    val topicTag: String,
    val difficulty: Int,
    val timeLimitSeconds: Int
) {
    fun isCorrect(userAnswer: String?): Boolean {
        if (userAnswer == null) return false
        val normalize = { s: String ->
            s.trim().lowercase()
                .replace(Regex("[.!?]+$"), "")
                .replace(Regex("\\s+"), " ")
        }
        return normalize(userAnswer) == normalize(correctAnswer) ||
            options.getOrNull(userAnswer.toIntOrNull() ?: -1)?.let { normalize(it) == normalize(correctAnswer) } == true
    }

    fun shuffledOptions(seed: Long): List<String> {
        if (type == QuestionType.TRUE_FALSE || options.size <= 2) return options
        return options.shuffled(java.util.Random(id.hashCode().toLong() xor seed))
    }
}

data class Exam(
    val id: String,
    val kind: ExamKind,
    val level: CefrLevel,
    val titleEn: String,
    val titleAm: String,
    val descriptionEn: String,
    val descriptionAm: String,
    val questionIds: List<String>,
    val durationMinutes: Int,
    val passingScorePercent: Int,
    val disclaimer: String
)

data class Achievement(
    val id: String,
    val titleEn: String,
    val titleAm: String,
    val descriptionEn: String,
    val descriptionAm: String,
    val iconName: String,
    val category: String,
    val xpReward: Int,
    val conditionType: String,
    val conditionTarget: Int,
    val tier: String
)
