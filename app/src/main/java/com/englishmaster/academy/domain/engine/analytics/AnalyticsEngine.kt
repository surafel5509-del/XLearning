package com.englishmaster.academy.domain.engine.analytics

import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.Skill
import com.englishmaster.academy.domain.model.DailyActivityStat
import com.englishmaster.academy.domain.model.SkillAccuracyStat
import com.englishmaster.academy.domain.model.TopicWeaknessStat
import com.englishmaster.academy.domain.model.ActivityEntry
import com.englishmaster.academy.domain.model.Lesson
import com.englishmaster.academy.domain.model.PlanTask
import com.englishmaster.academy.domain.model.PlanTaskType
import com.englishmaster.academy.domain.model.StudyPlan
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

data class LearnerRank(
    val levelNumber: Int,
    val titleEn: String,
    val titleAm: String,
    val xpIntoLevel: Long,
    val xpForNextLevel: Long,
    val fraction: Float
)

data class StreakResult(
    val currentStreak: Int,
    val longestStreak: Int,
    val isActiveToday: Boolean,
    val streakAtRisk: Boolean
)

data class WeaknessInsight(
    val skill: Skill,
    val topicTag: String,
    val displayTopic: String,
    val severity: Float,
    val errorRate: Float,
    val occurrences: Int,
    val recommendationEn: String,
    val recommendationAm: String
)

data class SkillSummary(
    val skill: Skill,
    val correct: Long,
    val total: Long,
    val sessions: Int
) {
    val accuracyPercent: Int get() = if (total > 0) ((correct * 100L) / total).toInt() else 0
}

object XpCalculator {
    private val rankTitles = listOf(
        "Novice" to "ጀማሪ ተማሪ",
        "Explorer" to "አስሳች",
        "Scholar" to "ጠቢብ ተማሪ",
        "Communicator" to "ተግባቢ",
        "Linguist" to "የቋንቋ ባለሙያ",
        "Master" to "ብልጽግና ባለቤት"
    )

    /** XP required to advance from rank (n-1) to rank n: 100, 200, 300, ... */
    fun xpRequiredForLevel(levelNumber: Int): Long = 100L * levelNumber.coerceAtLeast(1)

    fun rankForXp(totalXp: Long): LearnerRank {
        var level = 1
        var remaining = totalXp.coerceAtLeast(0)
        while (remaining >= xpRequiredForLevel(level) && level < 100) {
            remaining -= xpRequiredForLevel(level)
            level++
        }
        val needed = xpRequiredForLevel(level)
        val titleIdx = ((level - 1) / 3).coerceAtMost(rankTitles.lastIndex)
        val (en, am) = rankTitles[titleIdx]
        return LearnerRank(
            levelNumber = level,
            titleEn = "$en $level",
            titleAm = "$am $level",
            xpIntoLevel = remaining,
            xpForNextLevel = needed,
            fraction = (remaining.toFloat() / needed).coerceIn(0f, 1f)
        )
    }

    /** Prevents XP farming: full reward on first completion, 25% (min 5) on repeat practice. */
    fun completionXp(baseXp: Int, isFirstCompletion: Boolean, accuracyPercent: Int): Int {
        val safeBase = baseXp.coerceAtLeast(0)
        if (!isFirstCompletion) return (safeBase / 4).coerceIn(5, safeBase.coerceAtLeast(5))
        val bonus = when {
            accuracyPercent >= 95 -> (safeBase * 0.25f).roundToInt()
            accuracyPercent >= 80 -> (safeBase * 0.10f).roundToInt()
            else -> 0
        }
        return safeBase + bonus
    }

    fun starsFor(accuracyPercent: Int, completed: Boolean = true): Int = when {
        !completed -> 0
        accuracyPercent >= 90 -> 3
        accuracyPercent >= 70 -> 2
        accuracyPercent >= 50 -> 1
        else -> 0
    }
}

object StreakCalculator {
    const val MIN_DAILY_XP = 10

    /**
     * A day counts toward the streak when the learner met `minDailyXp` (default: any meaningful study >= 10 XP).
     * Yesterday keeps the streak alive; today extends it.
     */
    fun calculate(
        activeDates: Collection<LocalDate>,
        today: LocalDate,
        previousLongest: Int = 0
    ): StreakResult {
        val dates = activeDates.toSet()
        if (dates.isEmpty()) {
            return StreakResult(0, previousLongest, isActiveToday = false, streakAtRisk = false)
        }
        var longest = previousLongest
        var run = 0
        var cursor: LocalDate? = null
        for (d in dates.sorted()) {
            run = if (cursor != null && d == cursor.plusDays(1)) run + 1 else 1
            if (run > longest) longest = run
            cursor = d
        }
        val activeToday = today in dates
        val activeYesterday = today.minusDays(1) in dates
        var current = 0
        if (activeToday || activeYesterday) {
            var check = if (activeToday) today else today.minusDays(1)
            while (check in dates) {
                current++
                check = check.minusDays(1)
            }
        }
        return StreakResult(
            currentStreak = current,
            longestStreak = maxOf(longest, current),
            isActiveToday = activeToday,
            streakAtRisk = !activeToday && activeYesterday
        )
    }
}

object WeaknessAnalyzer {
    fun analyze(
        skillStats: List<SkillAccuracyStat>,
        topicStats: List<TopicWeaknessStat>
    ): List<WeaknessInsight> {
        return topicStats.map { stat ->
            val skill = Skill.fromName(stat.skill)
            val errorRate = if (stat.totalOccurrences > 0) {
                1f // mistakes table records errors; unresolved fraction weights persistence
            } else 0f
            val unresolvedRatio = if (stat.wrongCount > 0) stat.unresolvedCount.toFloat() / stat.wrongCount else 0f
            val skillPenalty = skillStats.firstOrNull { it.skill == skill.name }
                ?.let { if (it.total >= 5) 1f - (it.correct.toFloat() / it.total) else 0.3f }
                ?: 0.3f
            val severity = (
                0.35f * unresolvedRatio +
                    0.35f * skillPenalty.coerceIn(0f, 1f) +
                    0.30f * (stat.totalOccurrences.coerceAtMost(10) / 10f)
                ).coerceIn(0f, 1f)
            val pretty = stat.topicTag.replace('_', ' ').replaceFirstChar { it.uppercase() }
            WeaknessInsight(
                skill = skill,
                topicTag = stat.topicTag,
                displayTopic = pretty,
                severity = severity,
                errorRate = errorRate,
                occurrences = stat.totalOccurrences,
                recommendationEn = "Review $pretty in ${skill.labelEn} Master and complete a focused 10-question practice set.",
                recommendationAm = "በ${skill.labelAm} ክፍል ውስጥ «$pretty»ን ይገምግሙ እና 10 ያህል የተዛባረረ ልምምድ ይስሩ።"
            )
        }.sortedByDescending { it.severity }
    }

    fun weakestSkills(skillStats: List<SkillAccuracyStat>): List<SkillSummary> =
        skillStats.filter { it.total > 0 }
            .map { SkillSummary(Skill.fromName(it.skill), it.correct, it.total, it.sessions) }
            .sortedBy { it.accuracyPercent }
}

object StudyPlannerEngine {
    data class PlannerInput(
        val profileId: String,
        val date: LocalDate,
        val dailyGoalMinutes: Int,
        val level: CefrLevel,
        val nextLesson: Lesson?,
        val dueReviewCount: Int,
        val weakestSkill: Skill?,
        val weakestTopicTag: String?,
        val interests: List<String>,
        val suggestedReadingId: String?,
        val suggestedReadingTitle: String?,
        val suggestedListeningId: String?,
        val suggestedListeningTitle: String?
    )

    fun generateDailyPlan(input: PlannerInput): StudyPlan {
        val budget = input.dailyGoalMinutes.coerceIn(5, 240)
        val tasks = mutableListOf<PlanTask>()
        var used = 0

        fun add(type: PlanTaskType, en: String, am: String, ref: String, minutes: Int, xp: Int) {
            val m = minutes.coerceAtLeast(2)
            if (used + m <= budget + 2 || tasks.isEmpty()) {
                tasks += PlanTask(
                    id = "${input.date}_${type.name}_${tasks.size}",
                    type = type,
                    titleEn = en,
                    titleAm = am,
                    refId = ref,
                    estimatedMinutes = m,
                    xpReward = xp
                )
                used += m
            }
        }

        // 1. SRS reviews protect long-term retention first.
        if (input.dueReviewCount > 0) {
            val mins = ((input.dueReviewCount + 3) / 4).coerceIn(3, maxOf(3, budget / 3))
            add(
                PlanTaskType.SRS_REVIEW,
                "Review ${input.dueReviewCount} due flashcards",
                "${input.dueReviewCount} የተመለሱ ካርዶችን ድግግሞሽ",
                "SRS",
                mins,
                mins * 3
            )
        } else {
            add(PlanTaskType.NEW_WORDS, "Learn 8 new ${input.level.shortLabel} words", "8 አዲስ የ${input.level.shortLabel} ቃላት ይማሩ", "NEW_WORDS", 4, 12)
        }

        // 2. Main curriculum lesson is the backbone of the day.
        input.nextLesson?.let { lesson ->
            val mins = lesson.estimatedMinutes.coerceIn(5, maxOf(5, (budget * 0.45f).roundToInt()))
            add(PlanTaskType.LESSON, lesson.titleEn, lesson.titleAm, lesson.id, mins, lesson.xpReward)
        }

        // 3. Targeted weakness repair.
        val weakSkill = input.weakestSkill ?: Skill.GRAMMAR
        val topicLabel = input.weakestTopicTag?.replace('_', ' ') ?: weakSkill.labelEn
        add(
            PlanTaskType.GRAMMAR_FIX,
            "Focused practice: $topicLabel",
            "የተዛባረረ ልምምድ፦ $topicLabel",
            input.weakestTopicTag ?: weakSkill.name,
            5,
            15
        )

        // 4. Rotate receptive/productive skills by weekday to keep the plan varied and interest-aligned.
        when (input.date.dayOfWeek) {
            DayOfWeek.MONDAY, DayOfWeek.THURSDAY -> if (input.suggestedReadingId != null) {
                add(PlanTaskType.READING, input.suggestedReadingTitle ?: "Graded reading", "የተደረጁ ንባቦች", input.suggestedReadingId, 6, 15)
            }
            DayOfWeek.TUESDAY, DayOfWeek.FRIDAY -> if (input.suggestedListeningId != null) {
                add(PlanTaskType.LISTENING, input.suggestedListeningTitle ?: "Listening practice", "የማዳመጥ ልምምድ", input.suggestedListeningId, 6, 15)
            }
            DayOfWeek.WEDNESDAY, DayOfWeek.SATURDAY -> add(
                PlanTaskType.SPEAKING,
                "Conversation simulator practice",
                "የንግግር ልምምድ",
                "SPEAKING",
                5,
                15
            )
            else -> add(
                PlanTaskType.WRITING,
                "Weekly writing check-up",
                "የሳምንት የጽሑፍ ልምምድ",
                "WRITING",
                8,
                20
            )
        }

        // Top up short plans with a quick vocabulary game.
        if (used + 3 <= budget) {
            add(PlanTaskType.GAME, "3-minute Word Matching", "የ3 ደቂቃ ቃላት ማጣመድ", "WORD_MATCHING", 3, 10)
        }

        return StudyPlan(
            profileId = input.profileId,
            date = input.date,
            targetMinutes = budget,
            completedMinutes = 0,
            tasks = tasks,
            generatedBy = "AUTO_WEAKNESS"
        )
    }
}

object ProgressAggregator {
    fun seriesForRange(
        stats: List<DailyActivityStat>,
        startDate: LocalDate,
        endDate: LocalDate
    ): List<DailyActivityStat> {
        val byDate = stats.associateBy { it.date }
        val out = mutableListOf<DailyActivityStat>()
        var d = startDate
        while (!d.isAfter(endDate)) {
            out += byDate[d.toString()] ?: DailyActivityStat(d.toString(), 0L, 0L, 0)
            d = d.plusDays(1)
        }
        return out
    }

    fun currentWeekRange(today: LocalDate): Pair<LocalDate, LocalDate> {
        val monday = today.with(DayOfWeek.MONDAY)
        return monday to monday.plusDays(6)
    }

    fun lastNDays(today: LocalDate, days: Int): Pair<LocalDate, LocalDate> =
        today.minusDays((days - 1).coerceAtLeast(0).toLong()) to today

    fun monthlyTotals(
        stats: List<DailyActivityStat>,
        month: YearMonth
    ): Pair<Long, Long> {
        val prefix = month.toString() // YYYY-MM
        val inMonth = stats.filter { it.date.startsWith(prefix) }
        return inMonth.sumOf { it.totalXp } to inMonth.sumOf { it.totalSeconds }
    }

    fun activeDatesFromActivities(entries: List<ActivityEntry>, minDailyXp: Int = StreakCalculator.MIN_DAILY_XP): Set<LocalDate> =
        entries.groupBy { it.date }
            .filterValues { list -> list.sumOf { it.xpEarned } >= minDailyXp }
            .keys
}
