package com.englishmaster.academy.data.seed

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val SeedJson: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
    isLenient = true
}

@Serializable
data class SeedManifestDto(
    val seedVersion: Int,
    val totalShards: Int,
    val counts: Map<String, Int> = emptyMap(),
    val shards: List<SeedShardEntryDto>
)

@Serializable
data class SeedShardEntryDto(
    val file: String,
    val version: Int,
    val rowCount: Int,
    val compressedBytes: Long,
    val sha256: String,
    val jsonBytes: Long = 0L,
    val jsonSha256: String = ""
)

@Serializable
data class CurriculumShardDto(
    val version: Int = 1,
    val levels: List<LevelDto> = emptyList(),
    val units: List<UnitDto> = emptyList(),
    val achievements: List<AchievementDto> = emptyList()
)

@Serializable
data class LevelDto(
    val code: String,
    val sortOrder: Int,
    val titleEn: String,
    val titleAm: String,
    val descriptionEn: String = "",
    val descriptionAm: String = "",
    val objectivesEn: List<String> = emptyList(),
    val objectivesAm: List<String> = emptyList(),
    val targetVocabCount: Int = 0,
    val targetHours: Int = 0,
    val colorHex: String = "#3AAFA9"
)

@Serializable
data class UnitDto(
    val id: String,
    val levelCode: String,
    val unitNumber: Int,
    val titleEn: String,
    val titleAm: String,
    val theme: String = "",
    val summaryEn: String = "",
    val summaryAm: String = "",
    val unitTestExamId: String
)

@Serializable
data class AchievementDto(
    val id: String,
    val titleEn: String,
    val titleAm: String,
    val descriptionEn: String = "",
    val descriptionAm: String = "",
    val iconName: String = "star",
    val category: String = "MILESTONE",
    val xpReward: Int = 0,
    val conditionType: String,
    val conditionTarget: Int = 1,
    val tier: String = "BRONZE"
)

@Serializable
data class ContentBlockDto(
    val kind: String,
    val textEn: String = "",
    val textAm: String = "",
    val items: List<String> = emptyList()
)

@Serializable
data class SpeakingTaskDto(
    val promptEn: String,
    val promptAm: String = "",
    val sampleAnswerEn: String = "",
    val keyPhrases: List<String> = emptyList()
)

@Serializable
data class WritingTaskDto(
    val id: String,
    val level: String,
    val genre: String,
    val titleEn: String,
    val titleAm: String = "",
    val promptEn: String = "",
    val promptAm: String = "",
    val minWords: Int = 30,
    val targetWords: Int = 80,
    val structureHints: List<String> = emptyList(),
    val usefulPhrases: List<String> = emptyList(),
    val modelAnswerEn: String = "",
    val modelAnswerNotes: List<String> = emptyList()
)

@Serializable
data class LessonDto(
    val id: String,
    val levelCode: String,
    val unitId: String? = null,
    val track: String = "CORE",
    val lessonNumber: Int = 1,
    val titleEn: String,
    val titleAm: String = "",
    val objectives: List<String> = emptyList(),
    val grammarTopicIds: List<String> = emptyList(),
    @SerialName("vocabWords") val vocabWordIds: List<Long> = emptyList(),
    val readingPassageId: String? = null,
    val listeningTrackId: String? = null,
    val speakingScenarioId: String? = null,
    val speakingTask: SpeakingTaskDto? = null,
    val writingTask: WritingTaskDto? = null,
    val contentBlocks: List<ContentBlockDto> = emptyList(),
    val contentAmBlocks: List<ContentBlockDto> = emptyList(),
    val exerciseQuestionIds: List<String> = emptyList(),
    val estimatedMinutes: Int = 15,
    val xpReward: Int = 30
)

@Serializable
data class GrammarSectionDto(
    val headingEn: String = "",
    val headingAm: String = "",
    val bodyEn: String = "",
    val bodyAm: String = "",
    val bulletPoints: List<String> = emptyList()
)

@Serializable
data class ExamplePairDto(
    val en: String,
    val am: String = "",
    val noteEn: String = ""
)

@Serializable
data class MistakePairDto(
    val wrong: String,
    val correct: String,
    val explanationEn: String = "",
    val explanationAm: String = ""
)

@Serializable
data class FormulaRowDto(
    val form: String,
    val structureEn: String,
    val exampleEn: String = ""
)

@Serializable
data class GrammarTopicDto(
    val id: String,
    val levelCode: String,
    val category: String,
    val titleEn: String,
    val titleAm: String = "",
    val summaryEn: String = "",
    val summaryAm: String = "",
    val explanationAm: String = "",
    val sections: List<GrammarSectionDto> = emptyList(),
    val formulae: List<FormulaRowDto> = emptyList(),
    val examples: List<ExamplePairDto> = emptyList(),
    val commonMistakes: List<MistakePairDto> = emptyList(),
    val exerciseQuestionIds: List<String> = emptyList(),
    val orderIndex: Int = 0
)

@Serializable
data class GrammarGlossaryTermDto(
    val termEn: String,
    val termAm: String,
    val definitionEn: String = "",
    val definitionAm: String = "",
    val exampleEn: String = ""
)

@Serializable
data class GrammarShardDto(
    val topics: List<GrammarTopicDto> = emptyList(),
    val glossary: List<GrammarGlossaryTermDto> = emptyList()
)

@Serializable
data class ReadingPassageDto(
    val id: String,
    val levelCode: String,
    val genre: String,
    val titleEn: String,
    val subtitle: String = "",
    val bodyText: String = "",
    val summaryAm: String = "",
    val wordCount: Int = 0,
    val estimatedMinutes: Int = 5,
    val fleschKincaidGrade: Float = 1f,
    val sourceAttribution: String = "Original content — English Master Academy",
    val vocabWordIds: List<Long> = emptyList(),
    val questionIds: List<String> = emptyList()
)

@Serializable
data class TranscriptLineDto(
    val speaker: String = "Narrator",
    val text: String = "",
    val startSeconds: Int = 0
)

@Serializable
data class ListeningTrackDto(
    val id: String,
    val levelCode: String,
    val genre: String,
    val titleEn: String,
    val titleAm: String = "",
    val accent: String = "US",
    val audioPath: String = "",
    val durationSeconds: Int = 60,
    val transcript: List<TranscriptLineDto> = emptyList(),
    val glossary: List<ExamplePairDto> = emptyList(),
    val questionIds: List<String> = emptyList(),
    val dictationText: String = ""
)

@Serializable
data class UsefulPhraseDto(
    val en: String,
    val am: String = "",
    val noteEn: String = ""
)

@Serializable
data class DialogueTurnDto(
    val speaker: String,
    val textEn: String,
    val textAm: String = "",
    val audioPath: String? = null,
    val noteEn: String = "",
    val audioPathsByAccent: Map<String, String> = emptyMap()
)

@Serializable
data class DialogueChoiceDto(
    val id: String,
    val textEn: String,
    val quality: String = "ACCEPTABLE",
    val feedbackEn: String = "",
    val feedbackAm: String = "",
    val nextNodeId: String? = null
)

@Serializable
data class DialogueNodeDto(
    val id: String,
    val npcLineEn: String = "",
    val npcLineAm: String = "",
    val npcAudioPath: String? = null,
    val choices: List<DialogueChoiceDto> = emptyList(),
    val isEnding: Boolean = false,
    val endingNoteEn: String = "",
    val npcAudioPathsByAccent: Map<String, String> = emptyMap()
)

@Serializable
data class SpeakingScenarioDto(
    val id: String,
    val levelCode: String,
    val category: String,
    val titleEn: String,
    val titleAm: String = "",
    val descriptionEn: String = "",
    val descriptionAm: String = "",
    val usefulPhrases: List<UsefulPhraseDto> = emptyList(),
    val dialogue: List<DialogueTurnDto> = emptyList(),
    val simulatorNodes: List<DialogueNodeDto> = emptyList(),
    val startNodeId: String = "start",
    val pronunciationFocus: List<String> = emptyList()
)

@Serializable
data class PronunciationItemDto(
    val id: String,
    val kind: String,
    val symbol: String = "",
    val titleEn: String = "",
    val titleAm: String = "",
    val descriptionEn: String = "",
    val descriptionAm: String = "",
    val exampleWords: List<String> = emptyList(),
    val audioUs: String? = null,
    val audioGb: String? = null,
    val tips: List<String> = emptyList()
)

@Serializable
data class ExamDto(
    val id: String,
    val kind: String,
    val levelCode: String,
    val titleEn: String,
    val titleAm: String = "",
    val descriptionEn: String = "",
    val descriptionAm: String = "",
    val questionIds: List<String> = emptyList(),
    val durationMinutes: Int = 20,
    val passingScorePercent: Int = 70,
    val disclaimer: String = ""
)

@Serializable
data class QuestionDto(
    val id: String,
    val skill: String,
    val type: String,
    val levelCode: String,
    val ownerId: String,
    val promptEn: String = "",
    val promptAm: String = "",
    val contextText: String = "",
    val options: List<String> = emptyList(),
    val correctAnswer: String = "",
    val explanationEn: String = "",
    val explanationAm: String = "",
    val topicTag: String = "",
    val difficulty: Int = 1,
    val timeLimitSeconds: Int = 60
)

@Serializable
data class VocabWordDto(
    val id: Long,
    val word: String,
    val normalizedWord: String,
    val partOfSpeech: String = "other",
    val levelCode: String = "A1",
    val category: String = "General",
    val definitionEn: String = "",
    val translationAm: String = "",
    val exampleEn: String = "",
    val exampleAm: String = "",
    val ipaUs: String = "",
    val ipaGb: String = "",
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
    val bundledAudioUs: String? = null,
    val bundledAudioGb: String? = null,
    val frequencyRank: Int = 99999,
    val translationSource: String = "PENDING"
)

@Serializable
data class PhraseExtraDto(
    val synonyms: List<String> = emptyList(),
    val similar: List<String> = emptyList(),
    val grammarNote: String = "",
    val structure: String = "",
    val registerNote: String = "",
    val attribution: String = "",
    val englishSource: String = "",
    val literalEn: String = ""
)

@Serializable
data class PhraseDto(
    val id: String,
    val kind: String,
    val phrase: String,
    val levelCode: String = "B1",
    val topic: String = "General",
    val register: String = "neutral",
    val meaningEn: String = "",
    val meaningAm: String = "",
    val exampleEn: String = "",
    val exampleAm: String = "",
    val extraJson: String = "{}",
    val meaningSource: String = "CURATED"
)

@Serializable
data class TranslatorPackDto(
    val version: Int = 1,
    val phraseBankEnToAm: Map<String, String> = emptyMap()
)
