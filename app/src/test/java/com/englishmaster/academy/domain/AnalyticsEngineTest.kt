package com.englishmaster.academy.domain

import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.Skill
import com.englishmaster.academy.domain.engine.analytics.*
import com.englishmaster.academy.domain.model.PlanTaskType
import com.englishmaster.academy.domain.model.SkillAccuracyStat
import com.englishmaster.academy.domain.model.TopicWeaknessStat
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class AnalyticsEngineTest {

    @Test
    fun `xp ranks are monotonic and clamp negative xp`() {
        val zero = XpCalculator.rankForXp(0)
        val neg = XpCalculator.rankForXp(-50)
        assertThat(neg.levelNumber).isEqualTo(zero.levelNumber)
        assertThat(zero.levelNumber).isEqualTo(1)
        assertThat(zero.fraction).isEqualTo(0f)

        val boundary = XpCalculator.rankForXp(XpCalculator.xpRequiredForLevel(1))
        assertThat(boundary.levelNumber).isEqualTo(2)
        assertThat(boundary.xpIntoLevel).isEqualTo(0L)

        var prev = -1
        for (xp in listOf(0L, 99L, 100L, 299L, 300L, 1_000L, 50_000L, 1_000_000L)) {
            val r = XpCalculator.rankForXp(xp)
            assertThat(r.levelNumber >= prev).isTrue()
            prev = r.levelNumber
            assertThat(r.fraction >= 0f && r.fraction <= 1f).isTrue()
            if (r.levelNumber < 100) assertThat(r.fraction < 1f).isTrue()
        }
    }

    @Test
    fun `completion xp rewards first completion and stars match accuracy`() {
        val firstPerfect = XpCalculator.completionXp(40, isFirstCompletion = true, accuracyPercent = 100)
        val repeatPerfect = XpCalculator.completionXp(40, isFirstCompletion = false, accuracyPercent = 100)
        val firstLow = XpCalculator.completionXp(40, isFirstCompletion = true, accuracyPercent = 50)
        assertThat(firstPerfect > repeatPerfect).isTrue()
        assertThat(firstPerfect > firstLow).isTrue()
        assertThat(repeatPerfect > 0).isTrue()

        assertThat(XpCalculator.starsFor(100, completed = false)).isEqualTo(0)
        assertThat(XpCalculator.starsFor(95)).isEqualTo(3)
        assertThat(XpCalculator.starsFor(95) >= XpCalculator.starsFor(75)).isTrue()
        assertThat(XpCalculator.starsFor(75) >= XpCalculator.starsFor(60)).isTrue()
    }

    @Test
    fun `streaks keep yesterday alive detect risk and reset after gaps`() {
        val today = LocalDate.of(2026, 12, 6)
        val threeDays = listOf(today.minusDays(2), today.minusDays(1), today)
        val active = StreakCalculator.calculate(threeDays, today)
        assertThat(active.currentStreak).isEqualTo(3)
        assertThat(active.longestStreak).isEqualTo(3)
        assertThat(active.isActiveToday).isTrue()
        assertThat(active.streakAtRisk).isFalse()

        val atRisk = StreakCalculator.calculate(threeDays.dropLast(1), today)
        assertThat(atRisk.currentStreak).isEqualTo(2)
        assertThat(atRisk.isActiveToday).isFalse()
        assertThat(atRisk.streakAtRisk).isTrue()

        val broken = StreakCalculator.calculate(listOf(today.minusDays(5), today.minusDays(3)), today, previousLongest = 7)
        assertThat(broken.currentStreak).isEqualTo(0)
        assertThat(broken.longestStreak).isEqualTo(7)
        assertThat(StreakCalculator.calculate(emptyList(), today).currentStreak).isEqualTo(0)
    }

    @Test
    fun `weakness analyzer sorts by severity and handles empty denominators`() {
        val topics = listOf(
            TopicWeaknessStat("present_simple", "GRAMMAR", wrongCount = 6, totalOccurrences = 9, unresolvedCount = 6),
            TopicWeaknessStat("articles", "GRAMMAR", wrongCount = 1, totalOccurrences = 1, unresolvedCount = 0)
        )
        val skills = listOf(
            SkillAccuracyStat("GRAMMAR", correct = 4, total = 12, sessions = 3),
            SkillAccuracyStat("READING", correct = 0, total = 0, sessions = 0)
        )
        val insights = WeaknessAnalyzer.analyze(skills, topics)
        assertThat(insights).hasSize(2)
        assertThat(insights.first().topicTag).isEqualTo("present_simple")
        assertThat(insights[0].severity >= insights[1].severity).isTrue()
        assertThat(insights.first().recommendationAm.isNotBlank()).isTrue()

        val weakest = WeaknessAnalyzer.weakestSkills(skills)
        assertThat(weakest).hasSize(1) // zero-total skill excluded
        assertThat(weakest.first().accuracyPercent).isEqualTo(33)
    }

    @Test
    fun `daily plan fits time budget and targets srs lesson and weakness`() {
        val today = LocalDate.of(2026, 12, 6)
        val plan = StudyPlannerEngine.generateDailyPlan(
            StudyPlannerEngine.PlannerInput(
                profileId = "p1", date = today, dailyGoalMinutes = 20, level = CefrLevel.A2,
                nextLesson = TestFixtures.lesson(level = CefrLevel.A2), dueReviewCount = 18,
                weakestSkill = Skill.GRAMMAR, weakestTopicTag = "past_simple",
                interests = listOf("Work & career"),
                suggestedReadingId = "rd_a2_01", suggestedReadingTitle = "At the Market",
                suggestedListeningId = "ls_a2_01", suggestedListeningTitle = "Bus Announcement"
            )
        )
        assertThat(plan.profileId).isEqualTo("p1")
        assertThat(plan.date).isEqualTo(today)
        assertThat(plan.targetMinutes).isEqualTo(20)
        assertThat(plan.tasks).isNotEmpty()
        val types = plan.tasks.map { it.type }.toSet()
        assertThat(PlanTaskType.SRS_REVIEW in types).isTrue()
        assertThat(PlanTaskType.LESSON in types).isTrue()
        assertThat(plan.tasks.sumOf { it.estimatedMinutes } <= 22).isTrue()
        assertThat(plan.tasks.map { it.id }.distinct().size).isEqualTo(plan.tasks.size)
        assertThat(plan.completedMinutes).isEqualTo(0)

        val marked = plan.copy(tasks = plan.tasks.mapIndexed { i, t -> if (i == 0) t.copy(completed = true) else t })
        assertThat(marked.earnedMinutesFromTasks).isEqualTo(plan.tasks.first().estimatedMinutes)

        val tiny = plan.copy(tasks = emptyList())
        assertThat(tiny.earnedMinutesFromTasks).isEqualTo(0)
    }

    @Test
    fun `date ranges and active-day filtering are timezone-safe local dates`() {
        val sunday = LocalDate.of(2026, 12, 6)
        val week = ProgressAggregator.currentWeekRange(sunday)
        assertThat(week.first.dayOfWeek).isEqualTo(DayOfWeek.MONDAY)
        assertThat(week.second).isEqualTo(sunday)

        val last7 = ProgressAggregator.lastNDays(sunday, 7)
        assertThat(last7.second).isEqualTo(sunday)
        assertThat(last7.second.toEpochDay() - last7.first.toEpochDay()).isEqualTo(6L)

        val acts = listOf(
            TestFixturesActivity(sunday, xp = 4),
            TestFixturesActivity(sunday, xp = 8),
            TestFixturesActivity(sunday.minusDays(1), xp = 9)
        )
        val active = ProgressAggregator.activeDatesFromActivities(acts, minDailyXp = 10)
        assertThat(active).isEqualTo(setOf(sunday))
    }

    private fun TestFixturesActivity(date: LocalDate, xp: Int) = com.englishmaster.academy.domain.model.ActivityEntry(
        profileId = "p1", date = date, timestamp = date.toEpochDay() * 86_400_000L,
        activityType = "PRACTICE", skill = Skill.GRAMMAR, refId = "q1", title = "Practice",
        xpEarned = xp, durationSeconds = 60, correctCount = 1, totalCount = 1
    )
}
