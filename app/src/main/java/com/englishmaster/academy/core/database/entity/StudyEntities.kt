package com.englishmaster.academy.core.database.entity

import kotlinx.serialization.Serializable

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "vocab_progress",
    primaryKeys = ["profileId", "wordId"],
    indices = [
        Index(value = ["profileId", "srsDueAt"]),
        Index(value = ["profileId", "isFavorite"]),
        Index(value = ["profileId", "isInNotebook"]),
        Index(value = ["profileId", "srsState"]),
        Index(value = ["wordId"])
    ]
)
@Serializable
data class VocabProgressEntity(
    val profileId: String,
    val wordId: Long,
    val isFavorite: Boolean = false,
    val isInNotebook: Boolean = false,
    val personalNote: String = "",
    val masteryLevel: Int = 0,
    val timesSeen: Int = 0,
    val timesCorrect: Int = 0,
    val timesWrong: Int = 0,
    val srsEaseFactor: Float = 2.5f,
    val srsIntervalDays: Int = 0,
    val srsRepetitions: Int = 0,
    val srsLapses: Int = 0,
    val srsDueAt: Long = 0L,
    val srsState: String = "NEW",
    // Pre-release schema v1 column; explicit SQL default keeps raw inserts and future migrations safe.
    @ColumnInfo(defaultValue = "0")
    val srsEnrolled: Boolean = false,
    val lastReviewedAt: Long? = null
)

@Entity(
    tableName = "flashcard_decks",
    indices = [Index(value = ["profileId"])]
)
@Serializable
data class FlashcardDeckEntity(
    @PrimaryKey val id: String,
    val profileId: String,
    val name: String,
    val description: String,
    val levelFilter: String?,
    val categoryFilter: String?,
    val createdAt: Long
)

@Entity(
    tableName = "custom_flashcards",
    indices = [Index(value = ["profileId"]), Index(value = ["deckId"]), Index(value = ["profileId", "srsDueAt"])]
)
@Serializable
data class CustomFlashcardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: String,
    val deckId: String,
    val wordId: Long?,
    val frontText: String,
    val backText: String,
    val backAm: String,
    val example: String,
    val srsEaseFactor: Float = 2.5f,
    val srsIntervalDays: Int = 0,
    val srsRepetitions: Int = 0,
    val srsLapses: Int = 0,
    val srsDueAt: Long = 0L,
    val srsState: String = "NEW",
    val lastReviewedAt: Long? = null
)

@Entity(
    tableName = "mistakes",
    indices = [
        Index(value = ["profileId"]),
        Index(value = ["profileId", "resolved"]),
        Index(value = ["profileId", "topicTag"]),
        Index(value = ["profileId", "skill"])
    ]
)
@Serializable
data class MistakeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: String,
    val questionId: String?,
    val sourceType: String,
    val skill: String,
    val topicTag: String,
    val promptText: String,
    val userAnswer: String,
    val correctAnswer: String,
    val explanationEn: String,
    val explanationAm: String,
    val resolved: Boolean = false,
    val occurrences: Int = 1,
    val lastOccurredAt: Long
)

@Entity(
    tableName = "study_plans",
    primaryKeys = ["profileId", "date"],
    indices = [Index(value = ["profileId"])]
)
@Serializable
data class StudyPlanEntity(
    val profileId: String,
    val date: String,
    val targetMinutes: Int,
    val completedMinutes: Int,
    val tasksJson: String,
    val generatedBy: String
)

@Entity(
    tableName = "user_achievements",
    primaryKeys = ["profileId", "achievementId"],
    indices = [Index(value = ["profileId"]), Index(value = ["achievementId"])]
)
@Serializable
data class UserAchievementEntity(
    val profileId: String,
    val achievementId: String,
    val unlockedAt: Long?,
    val progressValue: Int,
    val claimedXp: Boolean
)
