package com.englishmaster.academy.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "levels")
data class LevelEntity(
    @PrimaryKey val code: String,
    val sortOrder: Int,
    val titleEn: String,
    val titleAm: String,
    val descriptionEn: String,
    val descriptionAm: String,
    val objectivesJson: String,
    val objectivesAmJson: String,
    val targetVocabCount: Int,
    val targetHours: Int,
    val colorHex: String
)

@Entity(
    tableName = "units",
    indices = [Index(value = ["levelCode", "unitNumber"], unique = true)]
)
data class UnitEntity(
    @PrimaryKey val id: String,
    val levelCode: String,
    val unitNumber: Int,
    val titleEn: String,
    val titleAm: String,
    val theme: String,
    val summaryEn: String,
    val summaryAm: String,
    val unitTestExamId: String
)

@Entity(
    tableName = "lessons",
    indices = [
        Index(value = ["levelCode"]),
        Index(value = ["unitId"]),
        Index(value = ["track"]),
        Index(value = ["levelCode", "track", "lessonNumber"])
    ]
)
data class LessonEntity(
    @PrimaryKey val id: String,
    val levelCode: String,
    val unitId: String?,
    val track: String,
    val lessonNumber: Int,
    val titleEn: String,
    val titleAm: String,
    val objectivesJson: String,
    val grammarTopicIdsJson: String,
    val vocabWordIdsJson: String,
    val readingPassageId: String?,
    val listeningTrackId: String?,
    val speakingScenarioId: String?,
    val speakingTaskJson: String,
    val writingTaskJson: String,
    val contentEnJson: String,
    val contentAmJson: String,
    val exerciseQuestionIdsJson: String,
    val estimatedMinutes: Int,
    val xpReward: Int
)

@Entity(
    tableName = "grammar_topics",
    indices = [Index(value = ["levelCode"]), Index(value = ["category"]), Index(value = ["orderIndex"])]
)
data class GrammarTopicEntity(
    @PrimaryKey val id: String,
    val levelCode: String,
    val category: String,
    val titleEn: String,
    val titleAm: String,
    val summaryEn: String,
    val summaryAm: String,
    val explanationEnJson: String,
    val explanationAm: String,
    val formulaeJson: String,
    val examplesJson: String,
    val commonMistakesJson: String,
    val exerciseQuestionIdsJson: String,
    val orderIndex: Int
)

@Fts4
@Entity(tableName = "grammar_fts")
data class GrammarFtsEntity(
    @PrimaryKey @ColumnInfo(name = "rowid") val rowId: Int,
    val contentId: String,
    val titleEn: String,
    val titleAm: String,
    val summaryEn: String,
    val explanationAm: String
)

@Entity(
    tableName = "reading_passages",
    indices = [Index(value = ["levelCode"]), Index(value = ["genre"]), Index(value = ["levelCode", "genre"])]
)
data class ReadingPassageEntity(
    @PrimaryKey val id: String,
    val levelCode: String,
    val genre: String,
    val titleEn: String,
    val subtitle: String,
    val bodyText: String,
    val summaryAm: String,
    val wordCount: Int,
    val estimatedMinutes: Int,
    val fleschKincaidGrade: Float,
    val sourceAttribution: String,
    val vocabWordIdsJson: String,
    val questionIdsJson: String
)

@Fts4
@Entity(tableName = "reading_fts")
data class ReadingFtsEntity(
    @PrimaryKey @ColumnInfo(name = "rowid") val rowId: Int,
    val contentId: String,
    val titleEn: String,
    val bodyText: String
)

@Entity(
    tableName = "listening_tracks",
    indices = [Index(value = ["levelCode"]), Index(value = ["genre"]), Index(value = ["accent"])]
)
data class ListeningTrackEntity(
    @PrimaryKey val id: String,
    val levelCode: String,
    val genre: String,
    val titleEn: String,
    val titleAm: String,
    val accent: String,
    val audioPath: String,
    val durationSeconds: Int,
    val transcriptJson: String,
    val glossaryJson: String,
    val questionIdsJson: String,
    val dictationText: String
)

@Entity(
    tableName = "speaking_scenarios",
    indices = [Index(value = ["levelCode"]), Index(value = ["category"])]
)
data class SpeakingScenarioEntity(
    @PrimaryKey val id: String,
    val levelCode: String,
    val category: String,
    val titleEn: String,
    val titleAm: String,
    val descriptionEn: String,
    val descriptionAm: String,
    val usefulPhrasesJson: String,
    val dialogueJson: String,
    val branchingJson: String,
    val pronunciationFocusJson: String
)

@Entity(
    tableName = "pronunciation_items",
    indices = [Index(value = ["kind"])]
)
data class PronunciationEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val symbol: String,
    val titleEn: String,
    val titleAm: String,
    val descriptionEn: String,
    val descriptionAm: String,
    val exampleWordsJson: String,
    val audioUs: String?,
    val audioGb: String?,
    val extraJson: String
)

@Entity(
    tableName = "exams",
    indices = [Index(value = ["kind"]), Index(value = ["levelCode"])]
)
data class ExamEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val levelCode: String,
    val titleEn: String,
    val titleAm: String,
    val descriptionEn: String,
    val descriptionAm: String,
    val questionIdsJson: String,
    val durationMinutes: Int,
    val passingScorePercent: Int,
    val disclaimer: String
)

@Entity(tableName = "achievements_catalog")
data class AchievementEntity(
    @PrimaryKey val id: String,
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

@Entity(tableName = "seed_metadata")
data class SeedMetadataEntity(
    @PrimaryKey val packName: String,
    val version: Int,
    val sha256: String,
    val rowCount: Int,
    val importedAt: Long
)
