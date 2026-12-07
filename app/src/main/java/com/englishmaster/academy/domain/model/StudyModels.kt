package com.englishmaster.academy.domain.model

import com.englishmaster.academy.core.common.BookmarkType
import com.englishmaster.academy.core.common.Skill
import com.englishmaster.academy.core.common.SrsCardState
import java.time.LocalDate

data class SrsFields(
    val easeFactor: Float = 2.5f,
    val intervalDays: Int = 0,
    val repetitions: Int = 0,
    val lapses: Int = 0,
    val dueAtMillis: Long = 0L,
    val state: SrsCardState = SrsCardState.NEW,
    val lastReviewedAt: Long? = null
)

data class VocabProgress(
    val profileId: String,
    val wordId: Long,
    val isFavorite: Boolean = false,
    val isInNotebook: Boolean = false,
    val personalNote: String = "",
    val masteryLevel: Int = 0,
    val timesSeen: Int = 0,
    val timesCorrect: Int = 0,
    val timesWrong: Int = 0,
    val srs: SrsFields = SrsFields()
)

data class FlashcardDeck(
    val id: String,
    val profileId: String,
    val name: String,
    val description: String,
    val levelFilter: String?,
    val categoryFilter: String?,
    val createdAt: Long
)

data class FlashcardItem(
    val key: String,
    val wordId: Long?,
    val customCardId: Long?,
    val deckId: String?,
    val front: String,
    val backEn: String,
    val backAm: String,
    val example: String,
    val ipa: String,
    val audioUs: String?,
    val audioGb: String?,
    val masteryLevel: Int,
    val srs: SrsFields
)

data class MistakeRecord(
    val id: Long = 0,
    val profileId: String,
    val questionId: String?,
    val sourceType: String,
    val skill: Skill,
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

enum class PlanTaskType(val labelEn: String, val labelAm: String) {
    LESSON("Lesson", "ትምህርት"),
    SRS_REVIEW("Flashcard Review", "የካርዶች ድግግሞሽ"),
    NEW_WORDS("New Vocabulary", "አዲስ ቃላት"),
    GRAMMAR_FIX("Weakness Practice", "የድክመት ልምምድ"),
    READING("Reading", "ንባብ"),
    LISTENING("Listening", "ማዳመጥ"),
    SPEAKING("Speaking", "ንግግር"),
    WRITING("Writing", "ጽሑፍ"),
    GAME("Game", "ጨዋታ")
}

data class PlanTask(
    val id: String,
    val type: PlanTaskType,
    val titleEn: String,
    val titleAm: String,
    val refId: String,
    val estimatedMinutes: Int,
    val xpReward: Int,
    val completed: Boolean = false
)

data class StudyPlan(
    val profileId: String,
    val date: LocalDate,
    val targetMinutes: Int,
    val completedMinutes: Int,
    val tasks: List<PlanTask>,
    val generatedBy: String
) {
    val earnedMinutesFromTasks: Int get() = tasks.filter { it.completed }.sumOf { it.estimatedMinutes }
}

data class UserAchievement(
    val profileId: String,
    val achievementId: String,
    val unlockedAt: Long?,
    val progressValue: Int,
    val claimedXp: Boolean
)

data class WritingEntry(
    val id: Long = 0,
    val profileId: String,
    val assignmentId: String?,
    val title: String,
    val genre: WritingGenre,
    val promptText: String,
    val contentText: String,
    val wordCount: Int,
    val overallScore: Int,
    val createdAt: Long,
    val updatedAt: Long
)

data class PersonalNote(
    val id: Long = 0,
    val profileId: String,
    val title: String,
    val body: String,
    val linkedType: BookmarkType?,
    val linkedId: String?,
    val tags: List<String>,
    val colorKey: String,
    val isPinned: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

data class Bookmark(
    val profileId: String,
    val itemType: BookmarkType,
    val itemId: String,
    val title: String,
    val subtitle: String,
    val createdAt: Long
)
