package com.englishmaster.academy.domain.model

import com.englishmaster.academy.core.common.Accent
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.GameType
import com.englishmaster.academy.core.common.Skill
import java.time.LocalDate

data class LearnerProfile(
    val id: String,
    val displayName: String,
    val avatarKey: String,
    val currentLevel: CefrLevel,
    val targetLevel: CefrLevel,
    val dailyGoalMinutes: Int,
    val dailyXpGoal: Int,
    val preferredAccent: Accent,
    val interests: List<String>,
    val onboardingCompleted: Boolean,
    val placementScore: Int?,
    val placementTakenAt: Long?,
    val totalXp: Long,
    val totalStudySeconds: Long,
    val currentStreak: Int,
    val longestStreak: Int,
    val lastActiveDate: LocalDate?,
    val createdAt: Long,
    val updatedAt: Long
)

enum class ProgressStatus { NOT_STARTED, IN_PROGRESS, COMPLETED }

data class LessonProgress(
    val profileId: String,
    val lessonId: String,
    val status: ProgressStatus,
    val percentComplete: Float,
    val scorePercent: Int?,
    val completedAt: Long?,
    val lastOpenedAt: Long,
    val timeSpentSeconds: Long,
    val xpEarned: Int
)

data class ExamAttempt(
    val id: Long,
    val profileId: String,
    val examId: String,
    val startedAt: Long,
    val finishedAt: Long,
    val scorePercent: Int,
    val correctCount: Int,
    val totalQuestions: Int,
    val passed: Boolean,
    val xpEarned: Int,
    val answers: Map<String, String>
)

data class ReadingProgress(
    val profileId: String,
    val passageId: String,
    val isBookmarked: Boolean,
    val scrollFraction: Float,
    val completed: Boolean,
    val bestWpm: Int,
    val lastQuizScore: Int?,
    val lastReadAt: Long
)

data class ListeningProgress(
    val profileId: String,
    val trackId: String,
    val completed: Boolean,
    val lastPositionMs: Long,
    val bestScorePercent: Int?,
    val playCount: Int,
    val lastListenedAt: Long
)

data class SpeakingProgress(
    val profileId: String,
    val scenarioId: String,
    val completedDialogue: Boolean,
    val completedSimulator: Boolean,
    val bestSimulatorScore: Int,
    val selfPracticeCount: Int,
    val lastPracticedAt: Long
)

data class ActivityEntry(
    val id: Long = 0,
    val profileId: String,
    val date: LocalDate,
    val timestamp: Long,
    val activityType: String,
    val skill: Skill,
    val refId: String,
    val title: String,
    val xpEarned: Int,
    val durationSeconds: Int,
    val correctCount: Int,
    val totalCount: Int,
    val metadata: Map<String, String> = emptyMap()
)

data class GameSession(
    val id: Long = 0,
    val profileId: String,
    val gameType: GameType,
    val score: Int,
    val stars: Int,
    val opponentScore: Int?,
    val won: Boolean?,
    val xpEarned: Int,
    val playedAt: Long
)

data class TutorChatMessage(
    val id: Long = 0,
    val profileId: String,
    val role: String,
    val content: String,
    val intent: String,
    val refs: List<TutorRef> = emptyList(),
    val timestamp: Long
)

data class TutorRef(val type: String, val id: String, val title: String)
