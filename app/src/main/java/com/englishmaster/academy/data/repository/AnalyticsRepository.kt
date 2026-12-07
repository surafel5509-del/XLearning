package com.englishmaster.academy.data.repository

import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.ClockProvider
import com.englishmaster.academy.core.database.AcademyDatabase
import com.englishmaster.academy.domain.engine.analytics.*
import com.englishmaster.academy.domain.model.*
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.YearMonth

data class DashboardSnapshot(
    val profile: LearnerProfile,
    val rank: LearnerRank,
    val todayStat: DailyActivityStat,
    val dueReviewCount: Int,
    val masteredWords: Int,
    val completedLessons: Int,
    val levelCoreCompleted: Int,
    val levelCoreTotal: Int,
    val nextLesson: Lesson?,
    val wordOfDay: VocabWord?,
    val studyPlan: StudyPlan?,
    val weaknesses: List<WeaknessInsight>,
    val recentActivity: List<ActivityEntry>,
    val today: LocalDate = LocalDate.of(2000, 1, 1),
    val weekSeries: List<DailyActivityStat> = emptyList(),
    val skillSummaries: List<SkillSummary> = emptyList(),
    val unresolvedMistakeCount: Int = 0
) {
    val goalFraction: Float get() =
        (todayStat.totalXp.toFloat() / profile.dailyXpGoal.coerceAtLeast(1)).let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0f }
    val levelFraction: Float get() =
        if (levelCoreTotal > 0) (levelCoreCompleted.toFloat() / levelCoreTotal).coerceIn(0f, 1f) else 0f
    val weekXp: Long get() = weekSeries.sumOf { it.totalXp }
    val weekSeconds: Long get() = weekSeries.sumOf { it.totalSeconds }
}

data class StatsSnapshot(
    val range: Pair<LocalDate, LocalDate>,
    val dailySeries: List<DailyActivityStat>,
    val weekSeries: List<DailyActivityStat>,
    val monthXp: Long,
    val monthSeconds: Long,
    val totalActiveDays: Int,
    val skillStats: List<SkillAccuracyStat>,
    val skillSummaries: List<SkillSummary>,
    val weaknesses: List<WeaknessInsight>,
    val examAttempts: List<ExamAttempt>,
    val gamesPlayed: Int,
    val gamesWon: Int
)

class AnalyticsRepository(
    private val db: AcademyDatabase,
    private val contentRepository: ContentRepository,
    private val learnerRepository: LearnerRepository,
    private val vocabularyRepository: VocabularyRepository,
    private val studyRepository: StudyRepository,
    private val clock: ClockProvider
) {
    suspend fun loadDashboard(profile: LearnerProfile): DashboardSnapshot {
        val pid = profile.id
        val today = clock.today()
        val todayStat = learnerRepository.observeTodayStats(pid).first()
            ?: DailyActivityStat(today.toString(), 0L, 0L, 0)
        val nextLesson = contentRepository.getRecommendedLesson(pid, profile.currentLevel)
        val wotd = vocabularyRepository.wordOfTheDay(clock.currentEpochDay())
        val rawSkillStats = learnerRepository.getSkillStats(pid)
        val weaknesses = WeaknessAnalyzer.analyze(
            rawSkillStats,
            db.studyDao().getWeakestTopics(pid, minOccurrences = 2, limit = 5)
        )
        val (weekStart, weekEnd) = ProgressAggregator.currentWeekRange(today)
        val weekSeries = ProgressAggregator.seriesForRange(
            learnerRepository.getDailyStatsSince(pid, weekStart), weekStart, weekEnd
        )
        val plan = getOrGeneratePlan(profile, nextLesson, weaknesses)
        return DashboardSnapshot(
            profile = profile,
            rank = XpCalculator.rankForXp(profile.totalXp),
            todayStat = todayStat,
            dueReviewCount = studyRepository.observeDueCount(pid).first(),
            masteredWords = studyRepository.observeMasteredCount(pid).first(),
            completedLessons = learnerRepository.observeCompletedLessonCount(pid).first(),
            levelCoreCompleted = learnerRepository.countCompletedCoreLessons(pid, profile.currentLevel),
            levelCoreTotal = contentRepository.countCoreLessons(profile.currentLevel),
            nextLesson = nextLesson,
            wordOfDay = wotd,
            studyPlan = plan,
            weaknesses = weaknesses,
            recentActivity = learnerRepository.observeRecentActivity(pid, 8).first(),
            today = today,
            weekSeries = weekSeries,
            skillSummaries = rawSkillStats.map { s ->
                SkillSummary(com.englishmaster.academy.core.common.Skill.fromName(s.skill), s.correct, s.total, s.sessions)
            },
            unresolvedMistakeCount = db.studyDao().getUnresolvedMistakes(pid).size
        )
    }

    suspend fun getOrGeneratePlan(
        profile: LearnerProfile,
        nextLesson: Lesson?,
        weaknesses: List<WeaknessInsight>
    ): StudyPlan? {
        val today = clock.today()
        val existing = learnerRepository.getStudyPlan(profile.id, today)
        if (existing != null && existing.generatedBy == "MANUAL") return existing
        val readings = contentRepository.observeReadings(profile.currentLevel).first()
        val listenings = contentRepository.observeListenings(profile.currentLevel).first()
        val weakest = weaknesses.firstOrNull()
        val generated = StudyPlannerEngine.generateDailyPlan(
            StudyPlannerEngine.PlannerInput(
                profileId = profile.id,
                date = today,
                dailyGoalMinutes = profile.dailyGoalMinutes,
                level = profile.currentLevel,
                nextLesson = nextLesson,
                dueReviewCount = studyRepository.observeDueCount(profile.id).first(),
                weakestSkill = weakest?.skill,
                weakestTopicTag = weakest?.topicTag,
                interests = profile.interests,
                suggestedReadingId = readings.firstOrNull()?.id,
                suggestedReadingTitle = readings.firstOrNull()?.titleEn,
                suggestedListeningId = listenings.firstOrNull()?.id,
                suggestedListeningTitle = listenings.firstOrNull()?.titleEn
            )
        )
        val merged = if (existing != null) {
            val doneRefs = existing.tasks.filter { it.completed }.map { it.id to it.refId }.toSet()
            generated.copy(tasks = generated.tasks.map { t ->
                if (t.id in doneRefs.map { it.first } || (t.refId != "SRS" && t.refId in doneRefs.map { it.second })) t.copy(completed = true) else t
            })
        } else generated
        val withMinutes = merged.copy(completedMinutes = merged.earnedMinutesFromTasks)
        learnerRepository.saveStudyPlan(withMinutes)
        return withMinutes
    }

    suspend fun togglePlanTask(profile: LearnerProfile, taskId: String): StudyPlan? {
        val plan = learnerRepository.getStudyPlan(profile.id) ?: return null
        val updated = plan.copy(
            tasks = plan.tasks.map { if (it.id == taskId) it.copy(completed = !it.completed) else it },
            generatedBy = "MANUAL"
        ).let { it.copy(completedMinutes = it.earnedMinutesFromTasks) }
        learnerRepository.saveStudyPlan(updated)
        return updated
    }

    suspend fun loadStats(profileId: String, days: Int = 30, month: YearMonth = YearMonth.from(clock.today())): StatsSnapshot {
        val today = clock.today()
        val (start, end) = ProgressAggregator.lastNDays(today, days)
        val rawSinceMonth = learnerRepository.getDailyStatsSince(profileId, month.atDay(1).minusMonths(1))
        val series = ProgressAggregator.seriesForRange(rawSinceMonth.filter { it.date >= start.toString() }, start, end)
        val (wStart, wEnd) = ProgressAggregator.currentWeekRange(today)
        val week = ProgressAggregator.seriesForRange(rawSinceMonth.filter { it.date >= wStart.toString() }, wStart, wEnd)
        val (mXp, mSecs) = ProgressAggregator.monthlyTotals(rawSinceMonth, month)
        val skillStats = learnerRepository.getSkillStats(profileId)
        val weaknesses = WeaknessAnalyzer.analyze(
            skillStats, db.studyDao().getWeakestTopics(profileId, minOccurrences = 1, limit = 6)
        )
        return StatsSnapshot(
            range = start to end,
            dailySeries = series,
            weekSeries = week,
            monthXp = mXp,
            monthSeconds = mSecs,
            totalActiveDays = db.learnerDao().countActiveDays(profileId),
            skillStats = skillStats,
            skillSummaries = skillStats.map { s ->
                SkillSummary(com.englishmaster.academy.core.common.Skill.fromName(s.skill), s.correct, s.total, s.sessions)
            },
            weaknesses = weaknesses,
            examAttempts = learnerRepository.observeExamAttempts(profileId).first().take(15),
            gamesPlayed = db.learnerDao().countGamesPlayed(profileId),
            gamesWon = db.learnerDao().countGamesWon(profileId)
        )
    }
}
