package com.englishmaster.academy.data.repository

import androidx.room.withTransaction
import com.englishmaster.academy.core.common.Accent
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.ClockProvider
import com.englishmaster.academy.core.common.GameType
import com.englishmaster.academy.core.common.Skill
import com.englishmaster.academy.core.database.AcademyDatabase
import com.englishmaster.academy.core.database.entity.*
import com.englishmaster.academy.core.datastore.PreferencesManager
import com.englishmaster.academy.data.mapper.SeedCodecs
import com.englishmaster.academy.data.mapper.toDomain
import com.englishmaster.academy.domain.engine.analytics.ProgressAggregator
import com.englishmaster.academy.domain.engine.analytics.StreakCalculator
import com.englishmaster.academy.domain.engine.analytics.XpCalculator
import com.englishmaster.academy.domain.model.*
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class LearnerRepository(
    private val db: AcademyDatabase,
    private val preferences: PreferencesManager,
    private val clock: ClockProvider
) {
    private val dao get() = db.learnerDao()
    private val studyDao get() = db.studyDao()

    // ---------------- Profiles ----------------
    fun observeProfiles(): Flow<List<LearnerProfile>> = dao.observeProfiles().map { list -> list.map { it.toDomain() } }
    suspend fun getProfiles(): List<LearnerProfile> = dao.getProfiles().map { it.toDomain() }
    suspend fun getProfile(id: String): LearnerProfile? = dao.getProfile(id)?.toDomain()
    fun observeProfile(id: String?): Flow<LearnerProfile?> =
        if (id == null) flowOf(null) else dao.observeProfile(id).map { it?.toDomain() }

    fun observeActiveProfile(): Flow<LearnerProfile?> =
        kotlinx.coroutines.flow.combine(preferences.preferences, observeProfiles()) { prefs, profiles ->
            resolveActive(prefs.activeProfileId, profiles)?.also { active ->
                if (prefs.activeProfileId != active.id) preferences.setActiveProfileId(active.id)
            }
        }

    suspend fun getActiveProfile(): LearnerProfile? {
        val stored = preferences.preferences.first().activeProfileId
        val active = resolveActive(stored, getProfiles()) ?: return null
        if (stored != active.id) preferences.setActiveProfileId(active.id)
        return active
    }

    suspend fun createProfile(
        displayName: String,
        level: CefrLevel,
        targetLevel: CefrLevel = CefrLevel.B2,
        dailyGoalMinutes: Int = 20,
        dailyXpGoal: Int = 60,
        accent: Accent = Accent.US,
        interests: List<String> = emptyList(),
        avatarKey: String = "avatar_scholar",
        onboardingCompleted: Boolean = true,
        placementScore: Int? = null
    ): LearnerProfile {
        val now = clock.nowMillis()
        val entity = ProfileEntity(
            id = "prof_${UUID.randomUUID().toString().take(8)}",
            displayName = displayName.trim().ifBlank { "Learner" }.take(40),
            avatarKey = avatarKey,
            currentLevel = level.code,
            targetLevel = targetLevel.code,
            dailyGoalMinutes = dailyGoalMinutes.coerceIn(5, 180),
            dailyXpGoal = dailyXpGoal.coerceIn(10, 500),
            preferredAccent = accent.name,
            interestsJson = SeedCodecs.strings(interests),
            onboardingCompleted = onboardingCompleted,
            placementScore = placementScore,
            placementTakenAt = if (placementScore != null) now else null,
            totalXp = 0L, totalStudySeconds = 0L,
            currentStreak = 0, longestStreak = 0, lastActiveDate = null,
            createdAt = now, updatedAt = now
        )
        db.withTransaction {
            dao.upsertProfile(entity)
            initializeAchievementRows(entity.id)
        }
        preferences.setActiveProfileId(entity.id)
        preferences.setAccent(accent)
        return entity.toDomain()
    }

    suspend fun updateProfile(profile: LearnerProfile) {
        dao.updateProfile(profile.copy(updatedAt = clock.nowMillis()).toEntity())
    }

    suspend fun applyPlacement(profileId: String, level: CefrLevel, overallPercent: Int) {
        val existing = dao.getProfile(profileId) ?: return
        val now = clock.nowMillis()
        dao.updateProfile(
            existing.copy(
                currentLevel = level.code,
                placementScore = overallPercent,
                placementTakenAt = now,
                onboardingCompleted = true,
                updatedAt = now
            )
        )
    }

    suspend fun switchProfile(id: String) = preferences.setActiveProfileId(id)

    suspend fun deleteProfile(id: String) {
        val remaining = dao.getProfiles().filter { it.id != id }
        db.withTransaction {
            dao.deleteLessonProgressFor(id); dao.deleteExamAttemptsFor(id)
            dao.deleteReadingProgressFor(id); dao.deleteListeningProgressFor(id); dao.deleteSpeakingProgressFor(id)
            dao.deleteActivitiesFor(id); dao.deleteGameSessionsFor(id); dao.deleteTutorMessagesFor(id)
            studyDao.deleteVocabProgressFor(id); studyDao.deleteCustomCardsFor(id); studyDao.deleteDecksFor(id)
            studyDao.deleteMistakesFor(id); studyDao.deleteStudyPlansFor(id); studyDao.deleteUserAchievementsFor(id)
            db.notebookDao().deleteWritingEntriesFor(id); db.notebookDao().deleteNotesFor(id); db.notebookDao().deleteBookmarksFor(id)
            dao.deleteProfile(id)
        }
        val active = preferences.preferences.first().activeProfileId
        if (active == id) preferences.setActiveProfileId(remaining.firstOrNull()?.id)
    }

    // ---------------- Activity, XP & Streaks ----------------
    /**
     * Atomically appends an activity log, updates profile XP/time/streak, and refreshes streak-based achievements.
     */
    suspend fun recordActivity(
        profileId: String,
        activityType: String,
        skill: Skill,
        refId: String,
        title: String,
        xpEarned: Int,
        durationSeconds: Int,
        correctCount: Int = 0,
        totalCount: Int = 0,
        metadata: Map<String, String> = emptyMap()
    ): LearnerProfile? = db.withTransaction {
        val profile = dao.getProfile(profileId) ?: return@withTransaction null
        val now = clock.nowMillis()
        val today = clock.today()
        val safeXp = xpEarned.coerceAtLeast(0)
        val safeSecs = durationSeconds.coerceAtLeast(0)
        dao.insertActivity(
            ActivityLogEntity(
                profileId = profileId, date = today.toString(), timestamp = now,
                activityType = activityType, skill = skill.name, refId = refId, title = title.take(120),
                xpEarned = safeXp, durationSeconds = safeSecs, correctCount = correctCount, totalCount = totalCount,
                metadataJson = SeedCodecs.encode(metadata)
            )
        )
        val activeDates = ProgressAggregator.activeDatesFromActivities(
            dao.getAllActivities(profileId).map { it.toDomain() }, minDailyXp = 10
        )
        val streak = StreakCalculator.calculate(activeDates, today, profile.longestStreak)
        val updated = profile.copy(
            totalXp = profile.totalXp + safeXp,
            totalStudySeconds = profile.totalStudySeconds + safeSecs,
            currentStreak = streak.currentStreak,
            longestStreak = streak.longestStreak,
            lastActiveDate = if (streak.isActiveToday) today.toString() else profile.lastActiveDate,
            updatedAt = now
        )
        dao.updateProfile(updated)
        updated.toDomain()
    }

    fun observeTodayStats(profileId: String): Flow<DailyActivityStat?> =
        dao.observeTodayStats(profileId, clock.today().toString())
    fun observeDailyStatsSince(profileId: String, startDate: LocalDate): Flow<List<DailyActivityStat>> =
        dao.observeDailyStatsSince(profileId, startDate.toString())
    suspend fun getDailyStatsSince(profileId: String, startDate: LocalDate): List<DailyActivityStat> =
        dao.getDailyStatsSince(profileId, startDate.toString())
    fun observeSkillStats(profileId: String): Flow<List<SkillAccuracyStat>> = dao.observeSkillAccuracyStats(profileId)
    suspend fun getSkillStats(profileId: String): List<SkillAccuracyStat> = dao.getSkillAccuracyStats(profileId)
    fun observeRecentActivity(profileId: String, limit: Int = 20): Flow<List<ActivityEntry>> =
        dao.observeRecentActivity(profileId, limit).map { list -> list.map { it.toDomain() } }

    // ---------------- Lesson progress ----------------
    fun observeAllLessonProgress(profileId: String): Flow<Map<String, LessonProgress>> =
        dao.observeAllLessonProgress(profileId).map { list -> list.associate { it.lessonId to it.toDomain() } }
    fun observeLessonProgress(profileId: String, lessonId: String): Flow<LessonProgress?> =
        dao.observeLessonProgress(profileId, lessonId).map { it?.toDomain() }
    suspend fun getLessonProgress(profileId: String, lessonId: String): LessonProgress? =
        dao.getLessonProgress(profileId, lessonId)?.toDomain()
    fun observeCompletedLessonCount(profileId: String): Flow<Int> = dao.observeCompletedLessonCount(profileId)
    suspend fun countCompletedCoreLessons(profileId: String, level: CefrLevel): Int =
        dao.countCompletedCoreLessons(profileId, level.code)

    suspend fun markLessonOpened(profileId: String, lesson: Lesson) {
        val existing = dao.getLessonProgress(profileId, lesson.id)
        if (existing == null || existing.status == "NOT_STARTED") {
            dao.upsertLessonProgress(
                LessonProgressEntity(
                    profileId = profileId, lessonId = lesson.id,
                    status = if (existing?.status == "COMPLETED") "COMPLETED" else "IN_PROGRESS",
                    percentComplete = existing?.percentComplete ?: 0.1f,
                    scorePercent = existing?.scorePercent, completedAt = existing?.completedAt,
                    lastOpenedAt = clock.nowMillis(), timeSpentSeconds = existing?.timeSpentSeconds ?: 0L,
                    xpEarned = existing?.xpEarned ?: 0
                )
            )
        } else {
            dao.upsertLessonProgress(existing.copy(lastOpenedAt = clock.nowMillis()))
        }
    }

    suspend fun saveLessonDraftTime(profileId: String, lessonId: String, elapsedSeconds: Long, fraction: Float) {
        if (elapsedSeconds <= 0 && fraction <= 0f) return
        val existing = dao.getLessonProgress(profileId, lessonId) ?: return
        if (existing.status == "COMPLETED") return
        dao.upsertLessonProgress(
            existing.copy(
                percentComplete = maxOf(existing.percentComplete, fraction.coerceIn(0f, 0.95f)),
                timeSpentSeconds = existing.timeSpentSeconds + elapsedSeconds.coerceAtLeast(0L),
                lastOpenedAt = clock.nowMillis()
            )
        )
    }

    suspend fun completeLesson(
        profileId: String,
        lesson: Lesson,
        correctCount: Int,
        totalCount: Int,
        elapsedSeconds: Long
    ): LessonCompletionOutcome = db.withTransaction {
        val now = clock.nowMillis()
        val prev = dao.getLessonProgress(profileId, lesson.id)
        val firstTime = prev?.status != "COMPLETED"
        val percent = if (totalCount > 0) (correctCount * 100) / totalCount else 100
        val skill = when {
            lesson.track.name == "BUSINESS" || lesson.track.name == "INTERVIEW" -> Skill.SPEAKING
            lesson.track.name == "ACADEMIC" -> Skill.WRITING
            else -> Skill.MIXED
        }
        val xp = XpCalculator.completionXp(lesson.xpReward, firstTime, percent)
        val totalTime = (prev?.timeSpentSeconds ?: 0L) + elapsedSeconds.coerceAtLeast(0L)
        val earnedNow = if (firstTime) xp else (xp / 2).coerceAtLeast(5)
        dao.upsertLessonProgress(
            LessonProgressEntity(
                profileId = profileId, lessonId = lesson.id, status = "COMPLETED",
                percentComplete = 1f, scorePercent = maxOf(prev?.scorePercent ?: 0, percent),
                completedAt = prev?.completedAt ?: now, lastOpenedAt = now,
                timeSpentSeconds = totalTime, xpEarned = (prev?.xpEarned ?: 0) + earnedNow
            )
        )
        recordActivity(
            profileId, "LESSON", skill, lesson.id, lesson.titleEn, earnedNow,
            elapsedSeconds.toInt().coerceAtLeast(30), correctCount, totalCount,
            mapOf("track" to lesson.track.name, "level" to lesson.level.code)
        )
        evaluateAchievements(profileId)
        LessonCompletionOutcome(percent, XpCalculator.starsFor(percent), earnedNow, firstTime)
    }

    // ---------------- Exams ----------------
    fun observeExamAttempts(profileId: String): Flow<List<ExamAttempt>> =
        dao.observeExamAttempts(profileId).map { list -> list.map { it.toDomain() } }
    fun observeAttemptsForExam(profileId: String, examId: String): Flow<List<ExamAttempt>> =
        dao.observeAttemptsForExam(profileId, examId).map { list -> list.map { it.toDomain() } }
    suspend fun getBestExamAttempt(profileId: String, examId: String): ExamAttempt? =
        dao.getBestExamAttempt(profileId, examId)?.toDomain()

    suspend fun submitExamAttempt(
        profileId: String,
        exam: Exam,
        startedAt: Long,
        answers: Map<String, String>,
        questions: List<Question>,
        baseXp: Int = 60
    ): ExamAttempt = db.withTransaction {
        val now = clock.nowMillis()
        val correct = questions.count { it.isCorrect(answers[it.id]) }
        val total = questions.size.coerceAtLeast(1)
        val percent = (correct * 100) / total
        val passed = percent >= exam.passingScorePercent
        val best = dao.getBestExamAttempt(profileId, exam.id)
        val firstPass = best?.passed != true && passed
        val xp = if (firstPass) XpCalculator.completionXp(baseXp, true, percent)
        else XpCalculator.completionXp(baseXp / 2, false, percent)
        val elapsed = ((now - startedAt) / 1000L).toInt().coerceIn(10, exam.durationMinutes * 60 + 600)
        val entity = ExamAttemptEntity(
            profileId = profileId, examId = exam.id, startedAt = startedAt, finishedAt = now,
            scorePercent = percent, correctCount = correct, totalQuestions = questions.size,
            passed = passed, xpEarned = xp, answersJson = SeedCodecs.encode(answers)
        )
        val id = dao.insertExamAttempt(entity)
        val skill = if (questions.map { it.skill }.distinct().size == 1) questions.first().skill else Skill.MIXED
        recordActivity(
            profileId, "EXAM", skill, exam.id, exam.titleEn, xp, elapsed, correct, questions.size,
            mapOf("kind" to exam.kind.name, "passed" to passed.toString(), "perfect" to (percent == 100).toString())
        )
        evaluateAchievements(profileId)
        entity.copy(id = id).toDomain()
    }

    // ---------------- Reading / Listening / Speaking progress ----------------
    fun observeAllReadingProgress(profileId: String): Flow<Map<String, ReadingProgress>> =
        dao.observeAllReadingProgress(profileId).map { list -> list.associate { it.passageId to it.toDomain() } }
    fun observeReadingProgress(profileId: String, passageId: String): Flow<ReadingProgress?> =
        dao.observeReadingProgress(profileId, passageId).map { it?.toDomain() }
    suspend fun getReadingProgress(profileId: String, passageId: String): ReadingProgress? =
        dao.getReadingProgress(profileId, passageId)?.toDomain()

    suspend fun saveReadingPosition(profileId: String, passageId: String, scrollFraction: Float, bookmarked: Boolean?) {
        val prev = dao.getReadingProgress(profileId, passageId)
        dao.upsertReadingProgress(
            ReadingProgressEntity(
                profileId = profileId, passageId = passageId,
                isBookmarked = bookmarked ?: prev?.isBookmarked ?: false,
                scrollFraction = scrollFraction.coerceIn(0f, 1f),
                completed = prev?.completed ?: false, bestWpm = prev?.bestWpm ?: 0,
                lastQuizScore = prev?.lastQuizScore, lastReadAt = clock.nowMillis()
            )
        )
    }

    suspend fun completeReading(
        profileId: String, passage: ReadingPassage, elapsedMillis: Long, correct: Int, total: Int
    ): ReadingCompletionOutcome = db.withTransaction {
        val now = clock.nowMillis()
        val prev = dao.getReadingProgress(profileId, passage.id)
        val wpm = com.englishmaster.academy.domain.engine.readability.ReadabilityAnalyzer.calculateWpm(passage.wordCount, elapsedMillis)
        val bestWpm = maxOf(prev?.bestWpm ?: 0, wpm)
        val percent = if (total > 0) (correct * 100) / total else 100
        val first = prev?.completed != true
        val xp = XpCalculator.completionXp(15 + passage.level.rank * 3, first, percent)
        dao.upsertReadingProgress(
            ReadingProgressEntity(
                profileId = profileId, passageId = passage.id,
                isBookmarked = prev?.isBookmarked ?: false, scrollFraction = 1f,
                completed = true, bestWpm = bestWpm,
                lastQuizScore = maxOf(prev?.lastQuizScore ?: 0, percent), lastReadAt = now
            )
        )
        recordActivity(
            profileId, "READING", Skill.READING, passage.id, passage.titleEn, xp,
            (elapsedMillis / 1000L).toInt().coerceAtLeast(20), correct, total, mapOf("wpm" to wpm.toString())
        )
        evaluateAchievements(profileId)
        ReadingCompletionOutcome(wpm, bestWpm, percent, xp)
    }

    fun observeAllListeningProgress(profileId: String): Flow<Map<String, ListeningProgress>> =
        dao.observeAllListeningProgress(profileId).map { list -> list.associate { it.trackId to it.toDomain() } }
    fun observeListeningProgress(profileId: String, trackId: String): Flow<ListeningProgress?> =
        dao.observeListeningProgress(profileId, trackId).map { it?.toDomain() }
    suspend fun getListeningProgress(profileId: String, trackId: String): ListeningProgress? =
        dao.getListeningProgress(profileId, trackId)?.toDomain()

    suspend fun saveListeningPosition(profileId: String, trackId: String, positionMs: Long, incrementPlayCount: Boolean = false) {
        val prev = dao.getListeningProgress(profileId, trackId)
        dao.upsertListeningProgress(
            ListeningProgressEntity(
                profileId = profileId, trackId = trackId,
                completed = prev?.completed ?: false, lastPositionMs = positionMs.coerceAtLeast(0L),
                bestScorePercent = prev?.bestScorePercent,
                playCount = (prev?.playCount ?: 0) + if (incrementPlayCount) 1 else 0,
                lastListenedAt = clock.nowMillis()
            )
        )
    }

    suspend fun completeListening(
        profileId: String, track: ListeningTrack, correct: Int, total: Int, dictationCorrect: Boolean = false
    ): ListeningCompletionOutcome = db.withTransaction {
        val now = clock.nowMillis()
        val prev = dao.getListeningProgress(profileId, track.id)
        val percent = if (total > 0) (correct * 100) / total else 100
        val first = prev?.completed != true
        val xp = XpCalculator.completionXp(20 + track.level.rank * 3, first, percent) + if (dictationCorrect) 5 else 0
        dao.upsertListeningProgress(
            ListeningProgressEntity(
                profileId = profileId, trackId = track.id, completed = true,
                lastPositionMs = prev?.lastPositionMs ?: 0L,
                bestScorePercent = maxOf(prev?.bestScorePercent ?: 0, percent),
                playCount = maxOf(1, prev?.playCount ?: 0), lastListenedAt = now
            )
        )
        recordActivity(
            profileId, "LISTENING", Skill.LISTENING, track.id, track.titleEn, xp,
            track.durationSeconds.coerceAtLeast(30), correct, total,
            mapOf("dictationPassed" to (dictationCorrect && percent >= 70).toString())
        )
        evaluateAchievements(profileId)
        ListeningCompletionOutcome(percent, xp)
    }

    fun observeAllSpeakingProgress(profileId: String): Flow<Map<String, SpeakingProgress>> =
        dao.observeAllSpeakingProgress(profileId).map { list -> list.associate { it.scenarioId to it.toDomain() } }
    fun observeSpeakingProgress(profileId: String, scenarioId: String): Flow<SpeakingProgress?> =
        dao.observeSpeakingProgress(profileId, scenarioId).map { it?.toDomain() }
    suspend fun getSpeakingProgress(profileId: String, scenarioId: String): SpeakingProgress? =
        dao.getSpeakingProgress(profileId, scenarioId)?.toDomain()

    suspend fun recordSpeakingMilestone(
        profileId: String, scenario: SpeakingScenario, completedDialogue: Boolean = false,
        simulatorScorePercent: Int? = null, selfPracticeSeconds: Int = 0
    ): Int = db.withTransaction {
        val now = clock.nowMillis()
        val prev = dao.getSpeakingProgress(profileId, scenario.id)
        val simDone = simulatorScorePercent != null
        val firstDialogue = completedDialogue && prev?.completedDialogue != true
        val firstSim = simDone && prev?.completedSimulator != true
        val xp = (if (firstDialogue) 10 else 0) + (if (firstSim) 15 else if (simDone) 5 else 0) +
            if (selfPracticeSeconds >= 15) 5 else 0
        dao.upsertSpeakingProgress(
            SpeakingProgressEntity(
                profileId = profileId, scenarioId = scenario.id,
                completedDialogue = (prev?.completedDialogue ?: false) || completedDialogue,
                completedSimulator = (prev?.completedSimulator ?: false) || simDone,
                bestSimulatorScore = maxOf(prev?.bestSimulatorScore ?: 0, simulatorScorePercent ?: 0),
                selfPracticeCount = (prev?.selfPracticeCount ?: 0) + if (selfPracticeSeconds > 0) 1 else 0,
                lastPracticedAt = now
            )
        )
        if (xp > 0 || selfPracticeSeconds > 0) {
            recordActivity(
                profileId, "SPEAKING", Skill.SPEAKING, scenario.id, scenario.titleEn, xp,
                maxOf(selfPracticeSeconds, if (simDone) 120 else 60),
                ((simulatorScorePercent ?: 0) / 10), 10
            )
            evaluateAchievements(profileId)
        }
        xp
    }

    // ---------------- Games & Tutor history ----------------
    fun observeGameSessions(profileId: String, limit: Int = 30): Flow<List<GameSession>> =
        dao.observeGameSessions(profileId, limit).map { list -> list.map { it.toDomain() } }
    fun observeHighScore(profileId: String, gameType: GameType): Flow<Int?> = dao.observeHighScores(profileId, gameType.name)

    suspend fun recordGameSession(
        profileId: String, gameType: GameType, score: Int, stars: Int,
        opponentScore: Int?, won: Boolean?, xpEarned: Int,
        correctCount: Int = 0, totalCount: Int = 0, durationSeconds: Int = 60,
        metadata: Map<String, String> = emptyMap()
    ): Long = db.withTransaction {
        val now = clock.nowMillis()
        val id = dao.insertGameSession(
            GameSessionEntity(
                profileId = profileId, gameType = gameType.name, score = score, stars = stars.coerceIn(0, 3),
                opponentScore = opponentScore, won = won, xpEarned = xpEarned.coerceAtLeast(0), playedAt = now
            )
        )
        recordActivity(
            profileId, "GAME", gameType.skill, gameType.name, gameType.titleEn, xpEarned, durationSeconds,
            correctCount, totalCount, metadata + mapOf("won" to (won == true).toString(), "gameType" to gameType.name)
        )
        evaluateAchievements(profileId)
        id
    }

    fun observeTutorMessages(profileId: String, limit: Int = 120): Flow<List<TutorChatMessage>> =
        dao.observeTutorMessages(profileId, limit).map { list -> list.map { it.toDomain() } }
    suspend fun getRecentTutorMessages(profileId: String, limit: Int = 10): List<TutorChatMessage> =
        dao.getRecentTutorMessages(profileId, limit).map { it.toDomain() }.reversed()
    suspend fun saveTutorMessage(profileId: String, role: String, content: String, intent: String, refs: List<TutorRef> = emptyList()) {
        dao.insertTutorMessage(
            TutorMessageEntity(
                profileId = profileId, role = role, content = content, intent = intent,
                refsJson = SeedCodecs.encode(refs.map { it.toDto() }), timestamp = clock.nowMillis()
            )
        )
    }
    suspend fun clearTutorHistory(profileId: String) = dao.clearTutorMessages(profileId)

    // ---------------- Study Plans ----------------
    fun observeStudyPlan(profileId: String, date: LocalDate = clock.today()): Flow<StudyPlan?> =
        studyDao.observeStudyPlan(profileId, date.toString()).map { it?.toDomain() }
    suspend fun getStudyPlan(profileId: String, date: LocalDate = clock.today()): StudyPlan? =
        studyDao.getStudyPlan(profileId, date.toString())?.toDomain()
    suspend fun saveStudyPlan(plan: StudyPlan) = studyDao.upsertStudyPlan(plan.toEntity())

    // ---------------- Achievements ----------------
    fun observeUserAchievements(profileId: String): Flow<List<UserAchievement>> =
        studyDao.observeUserAchievements(profileId).map { list -> list.map { it.toDomain() } }

    private suspend fun initializeAchievementRows(profileId: String) {
        val catalog = db.contentDao().getAchievements()
        if (catalog.isEmpty()) return
        studyDao.upsertUserAchievements(catalog.map {
            UserAchievementEntity(profileId, it.id, unlockedAt = null, progressValue = 0, claimedXp = false)
        })
    }

    data class AchievementSnapshot(
        val lessonsCompleted: Int,
        val readingsCompleted: Int,
        val listeningsCompleted: Int,
        val speakingsCompleted: Int,
        val simulatorsCompleted: Int,
        val writingsSubmitted: Int,
        val writingHighScore: Boolean,
        val wordsMastered: Int,
        val srsReviews: Int,
        val examsPassed: Int,
        val finalsPassed: Int,
        val perfectScore: Boolean,
        val grammarCorrect: Long,
        val gamesPlayed: Int,
        val crosswordsSolved: Int,
        val rivalsDefeated: Int,
        val mistakesResolved: Int,
        val dictationPassed: Int,
        val placementDone: Boolean,
        val streakDays: Int,
        val totalXp: Long
    )

    suspend fun computeSnapshot(profileId: String): AchievementSnapshot? {
        val profile = dao.getProfile(profileId) ?: return null
        val lessons = dao.observeAllLessonProgress(profileId).first().count { it.status == "COMPLETED" }
        val readings = dao.observeAllReadingProgress(profileId).first().count { it.completed }
        val listenings = dao.observeAllListeningProgress(profileId).first().count { it.completed }
        val speakingList = dao.observeAllSpeakingProgress(profileId).first()
        val writings = db.notebookDao().getWritingEntries(profileId)
        val activities = dao.getAllActivities(profileId)
        val games = dao.observeGameSessions(profileId, 1000).first()
        val mistakes = studyDao.observeMistakes(profileId).first()
        val grammarCorrect = activities.filter { it.skill == Skill.GRAMMAR.name }.sumOf { it.correctCount.toLong() }
        val exams = dao.observeExamAttempts(profileId).first()
        val finalIds = db.contentDao().getAllExams()
            .filter { it.kind == "LEVEL_FINAL" || it.kind == "GRAMMAR_EXAM" }.map { it.id }.toSet()
        return AchievementSnapshot(
            lessonsCompleted = lessons,
            readingsCompleted = readings,
            listeningsCompleted = listenings,
            speakingsCompleted = speakingList.count { it.completedDialogue || it.completedSimulator },
            simulatorsCompleted = speakingList.count { it.completedSimulator },
            writingsSubmitted = writings.count { it.wordCount >= 20 },
            writingHighScore = writings.any { it.overallScore >= 85 && it.wordCount >= 20 },
            wordsMastered = studyDao.countMasteredWords(profileId),
            srsReviews = activities.filter { it.activityType == "SRS_REVIEW" }.sumOf { it.totalCount },
            examsPassed = exams.filter { it.passed }.map { it.examId }.distinct().size,
            finalsPassed = exams.filter { it.passed && it.examId in finalIds }.map { it.examId }.distinct().size,
            perfectScore = exams.any { it.scorePercent == 100 && it.totalQuestions >= 5 } ||
                games.any { it.score >= 100 && it.gameType == GameType.SPEED_QUIZ.name },
            grammarCorrect = grammarCorrect,
            gamesPlayed = games.size,
            crosswordsSolved = games.count { it.gameType == GameType.CROSSWORD.name && it.won == true },
            rivalsDefeated = games.count {
                it.won == true && it.gameType in setOf(GameType.LOCAL_RIVAL.name, GameType.GRAMMAR_BATTLE.name)
            },
            mistakesResolved = mistakes.count { it.resolved },
            dictationPassed = activities.count { it.metadataJson.contains("\"dictationPassed\":\"true\"") },
            placementDone = profile.placementTakenAt != null,
            streakDays = maxOf(profile.currentStreak, profile.longestStreak),
            totalXp = profile.totalXp
        )
    }

    /** Recomputes all achievement progress; newly unlocked achievements grant their XP once. */
    suspend fun evaluateAchievements(profileId: String): List<Achievement> = db.withTransaction {
        val catalog = db.contentDao().getAchievements()
        if (catalog.isEmpty()) return@withTransaction emptyList()
        val snapshot = computeSnapshot(profileId) ?: return@withTransaction emptyList()
        val existing = studyDao.getUserAchievements(profileId).associateBy { it.achievementId }
        val now = clock.nowMillis()
        val newlyUnlocked = mutableListOf<AchievementEntity>()
        val rows = catalog.map { cat ->
            val value = metricFor(cat.conditionType, snapshot).coerceAtMost(cat.conditionTarget.toLong()).toInt()
            val prev = existing[cat.id]
            val justUnlocked = prev?.unlockedAt == null && value >= cat.conditionTarget
            if (justUnlocked) newlyUnlocked += cat
            UserAchievementEntity(
                profileId = profileId, achievementId = cat.id,
                unlockedAt = prev?.unlockedAt ?: if (justUnlocked) now else null,
                progressValue = maxOf(prev?.progressValue ?: 0, value),
                claimedXp = prev?.claimedXp ?: justUnlocked
            )
        }
        studyDao.upsertUserAchievements(rows)
        val bonusXp = newlyUnlocked.sumOf { it.xpReward }
        if (bonusXp > 0) {
            val profile = dao.getProfile(profileId)
            if (profile != null) {
                dao.updateProfile(profile.copy(totalXp = profile.totalXp + bonusXp, updatedAt = now))
                dao.insertActivity(
                    ActivityLogEntity(
                        profileId = profileId, date = clock.today().toString(), timestamp = now,
                        activityType = "ACHIEVEMENT", skill = Skill.MIXED.name,
                        refId = newlyUnlocked.joinToString(",") { it.id },
                        title = "Unlocked: " + newlyUnlocked.joinToString(", ") { it.titleEn },
                        xpEarned = bonusXp, durationSeconds = 0, correctCount = 0, totalCount = 0,
                        metadataJson = "{}"
                    )
                )
            }
        }
        newlyUnlocked.map { it.toDomain() }
    }

    private fun metricFor(type: String, s: AchievementSnapshot): Long = when (type) {
        "PROFILE_CREATED" -> 1L
        "PLACEMENT_DONE" -> if (s.placementDone) 1L else 0L
        "LESSONS_COMPLETED" -> s.lessonsCompleted.toLong()
        "READINGS_COMPLETED" -> s.readingsCompleted.toLong()
        "LISTENINGS_COMPLETED" -> s.listeningsCompleted.toLong()
        "SPEAKINGS_COMPLETED" -> s.speakingsCompleted.toLong()
        "SIMULATORS_COMPLETED" -> s.simulatorsCompleted.toLong()
        "WRITINGS_SUBMITTED" -> s.writingsSubmitted.toLong()
        "WRITING_HIGH_SCORE" -> if (s.writingHighScore) 1L else 0L
        "WORDS_MASTERED" -> s.wordsMastered.toLong()
        "SRS_REVIEWS" -> s.srsReviews.toLong()
        "EXAMS_PASSED" -> s.examsPassed.toLong()
        "FINALS_PASSED" -> s.finalsPassed.toLong()
        "PERFECT_SCORE" -> if (s.perfectScore) 1L else 0L
        "GRAMMAR_CORRECT" -> s.grammarCorrect
        "GAMES_PLAYED" -> s.gamesPlayed.toLong()
        "CROSSWORDS_SOLVED" -> s.crosswordsSolved.toLong()
        "RIVALS_DEFEATED" -> s.rivalsDefeated.toLong()
        "MISTAKES_RESOLVED" -> s.mistakesResolved.toLong()
        "DICTATION_PASSED" -> s.dictationPassed.toLong()
        "STREAK_DAYS" -> s.streakDays.toLong()
        "TOTAL_XP" -> s.totalXp
        else -> 0L
    }

    // ---------------- Entity <-> Domain helpers ----------------
    fun ProfileEntity.toDomain() = LearnerProfile(
        id = id, displayName = displayName, avatarKey = avatarKey,
        currentLevel = CefrLevel.fromCode(currentLevel), targetLevel = CefrLevel.fromCode(targetLevel),
        dailyGoalMinutes = dailyGoalMinutes, dailyXpGoal = dailyXpGoal,
        preferredAccent = runCatching { Accent.valueOf(preferredAccent) }.getOrDefault(Accent.US),
        interests = SeedCodecs.parseStrings(interestsJson), onboardingCompleted = onboardingCompleted,
        placementScore = placementScore, placementTakenAt = placementTakenAt,
        totalXp = totalXp, totalStudySeconds = totalStudySeconds,
        currentStreak = currentStreak, longestStreak = longestStreak,
        lastActiveDate = lastActiveDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
        createdAt = createdAt, updatedAt = updatedAt
    )

    fun LearnerProfile.toEntity() = ProfileEntity(
        id = id, displayName = displayName, avatarKey = avatarKey,
        currentLevel = currentLevel.code, targetLevel = targetLevel.code,
        dailyGoalMinutes = dailyGoalMinutes, dailyXpGoal = dailyXpGoal, preferredAccent = preferredAccent.name,
        interestsJson = SeedCodecs.strings(interests), onboardingCompleted = onboardingCompleted,
        placementScore = placementScore, placementTakenAt = placementTakenAt,
        totalXp = totalXp, totalStudySeconds = totalStudySeconds,
        currentStreak = currentStreak, longestStreak = longestStreak,
        lastActiveDate = lastActiveDate?.toString(), createdAt = createdAt, updatedAt = updatedAt
    )

    fun LessonProgressEntity.toDomain() = LessonProgress(
        profileId, lessonId, runCatching { ProgressStatus.valueOf(status) }.getOrDefault(ProgressStatus.NOT_STARTED),
        percentComplete, scorePercent, completedAt, lastOpenedAt, timeSpentSeconds, xpEarned
    )
    fun ExamAttemptEntity.toDomain() = ExamAttempt(
        id, profileId, examId, startedAt, finishedAt, scorePercent, correctCount, totalQuestions, passed, xpEarned,
        SeedCodecs.decode(answersJson, emptyMap())
    )
    fun ReadingProgressEntity.toDomain() = ReadingProgress(
        profileId, passageId, isBookmarked, scrollFraction, completed, bestWpm, lastQuizScore, lastReadAt
    )
    fun ListeningProgressEntity.toDomain() = ListeningProgress(
        profileId, trackId, completed, lastPositionMs, bestScorePercent, playCount, lastListenedAt
    )
    fun SpeakingProgressEntity.toDomain() = SpeakingProgress(
        profileId, scenarioId, completedDialogue, completedSimulator, bestSimulatorScore, selfPracticeCount, lastPracticedAt
    )
    fun ActivityLogEntity.toDomain() = ActivityEntry(
        id, profileId, runCatching { LocalDate.parse(date) }.getOrElse { clock.today() }, timestamp, activityType,
        Skill.fromName(skill), refId, title, xpEarned, durationSeconds, correctCount, totalCount,
        SeedCodecs.decode(metadataJson, emptyMap())
    )
    fun GameSessionEntity.toDomain() = GameSession(
        id, profileId, GameType.fromName(gameType), score, stars, opponentScore, won, xpEarned, playedAt
    )
    fun TutorMessageEntity.toDomain() = TutorChatMessage(
        id, profileId, role, content, intent,
        SeedCodecs.decode<List<TutorRefDto>>(refsJson, emptyList()).map { it.toDomain() }, timestamp
    )
    fun StudyPlanEntity.toDomain() = StudyPlan(
        profileId, LocalDate.parse(date), targetMinutes, completedMinutes,
        SeedCodecs.decode<List<PlanTaskDto>>(tasksJson, emptyList()).map { it.toDomain() }, generatedBy
    )
    fun StudyPlan.toEntity() = StudyPlanEntity(
        profileId, date.toString(), targetMinutes, completedMinutes,
        SeedCodecs.encode(tasks.map { it.toDto() }), generatedBy
    )
    fun UserAchievementEntity.toDomain() = UserAchievement(profileId, achievementId, unlockedAt, progressValue, claimedXp)
}

/**
 * Falls back to a completed profile (then any profile) when DataStore `activeProfileId` is null or points at a
 * deleted profile, so an interrupted write never leaves the learner stuck with no active profile.
 */
fun resolveActive(storedId: String?, profiles: List<LearnerProfile>): LearnerProfile? =
    profiles.firstOrNull { it.id == storedId }
        ?: profiles.firstOrNull { it.onboardingCompleted }
        ?: profiles.firstOrNull()

data class LessonCompletionOutcome(val scorePercent: Int, val stars: Int, val xpEarned: Int, val firstCompletion: Boolean)
data class ReadingCompletionOutcome(val wpm: Int, val bestWpm: Int, val quizPercent: Int, val xpEarned: Int)
data class ListeningCompletionOutcome(val scorePercent: Int, val xpEarned: Int)
