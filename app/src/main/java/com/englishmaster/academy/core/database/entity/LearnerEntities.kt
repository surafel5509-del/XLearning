package com.englishmaster.academy.core.database.entity

import kotlinx.serialization.Serializable

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "profiles")
@Serializable
data class ProfileEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val avatarKey: String,
    val currentLevel: String,
    val targetLevel: String,
    val dailyGoalMinutes: Int,
    val dailyXpGoal: Int,
    val preferredAccent: String,
    val interestsJson: String,
    val onboardingCompleted: Boolean,
    val placementScore: Int?,
    val placementTakenAt: Long?,
    val totalXp: Long,
    val totalStudySeconds: Long,
    val currentStreak: Int,
    val longestStreak: Int,
    val lastActiveDate: String?,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "lesson_progress",
    primaryKeys = ["profileId", "lessonId"],
    indices = [Index(value = ["profileId"]), Index(value = ["profileId", "status"]), Index(value = ["lessonId"])]
)
@Serializable
data class LessonProgressEntity(
    val profileId: String,
    val lessonId: String,
    val status: String,
    val percentComplete: Float,
    val scorePercent: Int?,
    val completedAt: Long?,
    val lastOpenedAt: Long,
    val timeSpentSeconds: Long,
    val xpEarned: Int
)

@Entity(
    tableName = "exam_attempts",
    indices = [Index(value = ["profileId"]), Index(value = ["profileId", "examId"]), Index(value = ["examId"])]
)
@Serializable
data class ExamAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: String,
    val examId: String,
    val startedAt: Long,
    val finishedAt: Long,
    val scorePercent: Int,
    val correctCount: Int,
    val totalQuestions: Int,
    val passed: Boolean,
    val xpEarned: Int,
    val answersJson: String
)

@Entity(
    tableName = "reading_progress",
    primaryKeys = ["profileId", "passageId"],
    indices = [Index(value = ["profileId"]), Index(value = ["profileId", "completed"]), Index(value = ["passageId"])]
)
@Serializable
data class ReadingProgressEntity(
    val profileId: String,
    val passageId: String,
    val isBookmarked: Boolean,
    val scrollFraction: Float,
    val completed: Boolean,
    val bestWpm: Int,
    val lastQuizScore: Int?,
    val lastReadAt: Long
)

@Entity(
    tableName = "listening_progress",
    primaryKeys = ["profileId", "trackId"],
    indices = [Index(value = ["profileId"]), Index(value = ["trackId"])]
)
@Serializable
data class ListeningProgressEntity(
    val profileId: String,
    val trackId: String,
    val completed: Boolean,
    val lastPositionMs: Long,
    val bestScorePercent: Int?,
    val playCount: Int,
    val lastListenedAt: Long
)

@Entity(
    tableName = "speaking_progress",
    primaryKeys = ["profileId", "scenarioId"],
    indices = [Index(value = ["profileId"]), Index(value = ["scenarioId"])]
)
@Serializable
data class SpeakingProgressEntity(
    val profileId: String,
    val scenarioId: String,
    val completedDialogue: Boolean,
    val completedSimulator: Boolean,
    val bestSimulatorScore: Int,
    val selfPracticeCount: Int,
    val lastPracticedAt: Long
)

@Entity(
    tableName = "activity_log",
    indices = [
        Index(value = ["profileId"]),
        Index(value = ["profileId", "date"]),
        Index(value = ["profileId", "timestamp"]),
        Index(value = ["profileId", "activityType"])
    ]
)
@Serializable
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: String,
    val date: String,
    val timestamp: Long,
    val activityType: String,
    val skill: String,
    val refId: String,
    val title: String,
    val xpEarned: Int,
    val durationSeconds: Int,
    val correctCount: Int,
    val totalCount: Int,
    val metadataJson: String
)

@Entity(
    tableName = "game_sessions",
    indices = [Index(value = ["profileId"]), Index(value = ["profileId", "gameType"])]
)
@Serializable
data class GameSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: String,
    val gameType: String,
    val score: Int,
    val stars: Int,
    val opponentScore: Int?,
    val won: Boolean?,
    val xpEarned: Int,
    val playedAt: Long
)

@Entity(
    tableName = "tutor_messages",
    indices = [Index(value = ["profileId", "timestamp"])]
)
@Serializable
data class TutorMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: String,
    val role: String,
    val content: String,
    val intent: String,
    val refsJson: String,
    val timestamp: Long
)
