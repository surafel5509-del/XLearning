package com.englishmaster.academy.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.englishmaster.academy.core.database.entity.ActivityLogEntity
import com.englishmaster.academy.domain.model.DailyActivityStat
import com.englishmaster.academy.core.database.entity.ExamAttemptEntity
import com.englishmaster.academy.core.database.entity.GameSessionEntity
import com.englishmaster.academy.core.database.entity.LessonProgressEntity
import com.englishmaster.academy.core.database.entity.ListeningProgressEntity
import com.englishmaster.academy.core.database.entity.ProfileEntity
import com.englishmaster.academy.core.database.entity.ReadingProgressEntity
import com.englishmaster.academy.domain.model.SkillAccuracyStat
import com.englishmaster.academy.core.database.entity.SpeakingProgressEntity
import com.englishmaster.academy.core.database.entity.TutorMessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LearnerDao {
    // ---- Profiles ----
    @Query("SELECT * FROM profiles ORDER BY createdAt ASC")
    fun observeProfiles(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles ORDER BY createdAt ASC")
    suspend fun getProfiles(): List<ProfileEntity>

    @Query("SELECT * FROM profiles WHERE id = :profileId LIMIT 1")
    suspend fun getProfile(profileId: String): ProfileEntity?

    @Query("SELECT * FROM profiles WHERE id = :profileId LIMIT 1")
    fun observeProfile(profileId: String): Flow<ProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: ProfileEntity)

    @Update
    suspend fun updateProfile(profile: ProfileEntity)

    @Query("DELETE FROM profiles WHERE id = :profileId")
    suspend fun deleteProfile(profileId: String)

    @Query("SELECT COUNT(*) FROM profiles")
    suspend fun countProfiles(): Int

    // ---- Lesson progress ----
    @Query("SELECT * FROM lesson_progress WHERE profileId = :profileId AND lessonId = :lessonId LIMIT 1")
    suspend fun getLessonProgress(profileId: String, lessonId: String): LessonProgressEntity?

    @Query("SELECT * FROM lesson_progress WHERE profileId = :profileId AND lessonId = :lessonId LIMIT 1")
    fun observeLessonProgress(profileId: String, lessonId: String): Flow<LessonProgressEntity?>

    @Query("SELECT * FROM lesson_progress WHERE profileId = :profileId")
    fun observeAllLessonProgress(profileId: String): Flow<List<LessonProgressEntity>>

    @Query("SELECT * FROM lesson_progress WHERE profileId = :profileId AND status = 'IN_PROGRESS' ORDER BY lastOpenedAt DESC LIMIT 1")
    suspend fun getLastInProgressLesson(profileId: String): LessonProgressEntity?

    @Query("SELECT * FROM lesson_progress WHERE profileId = :profileId ORDER BY lastOpenedAt DESC LIMIT 1")
    suspend fun getLastOpenedLesson(profileId: String): LessonProgressEntity?

    @Query(
        """
        SELECT COUNT(*) FROM lesson_progress lp
        JOIN lessons l ON l.id = lp.lessonId
        WHERE lp.profileId = :profileId AND lp.status = 'COMPLETED' AND l.levelCode = :levelCode AND l.track = 'CORE'
        """
    )
    suspend fun countCompletedCoreLessons(profileId: String, levelCode: String): Int

    @Query("SELECT COUNT(*) FROM lesson_progress WHERE profileId = :profileId AND status = 'COMPLETED'")
    fun observeCompletedLessonCount(profileId: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLessonProgress(progress: LessonProgressEntity)

    // ---- Exam attempts ----
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExamAttempt(attempt: ExamAttemptEntity): Long

    @Query("SELECT * FROM exam_attempts WHERE profileId = :profileId ORDER BY finishedAt DESC")
    fun observeExamAttempts(profileId: String): Flow<List<ExamAttemptEntity>>

    @Query("SELECT * FROM exam_attempts WHERE profileId = :profileId AND examId = :examId ORDER BY scorePercent DESC LIMIT 1")
    suspend fun getBestExamAttempt(profileId: String, examId: String): ExamAttemptEntity?

    @Query("SELECT * FROM exam_attempts WHERE profileId = :profileId AND examId = :examId ORDER BY finishedAt DESC")
    fun observeAttemptsForExam(profileId: String, examId: String): Flow<List<ExamAttemptEntity>>

    @Query("SELECT COUNT(*) FROM exam_attempts WHERE profileId = :profileId AND passed = 1")
    suspend fun countPassedExams(profileId: String): Int

    // ---- Reading / Listening / Speaking progress ----
    @Query("SELECT * FROM reading_progress WHERE profileId = :profileId AND passageId = :passageId LIMIT 1")
    suspend fun getReadingProgress(profileId: String, passageId: String): ReadingProgressEntity?

    @Query("SELECT * FROM reading_progress WHERE profileId = :profileId AND passageId = :passageId LIMIT 1")
    fun observeReadingProgress(profileId: String, passageId: String): Flow<ReadingProgressEntity?>

    @Query("SELECT * FROM reading_progress WHERE profileId = :profileId")
    fun observeAllReadingProgress(profileId: String): Flow<List<ReadingProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReadingProgress(progress: ReadingProgressEntity)

    @Query("SELECT * FROM listening_progress WHERE profileId = :profileId AND trackId = :trackId LIMIT 1")
    suspend fun getListeningProgress(profileId: String, trackId: String): ListeningProgressEntity?

    @Query("SELECT * FROM listening_progress WHERE profileId = :profileId AND trackId = :trackId LIMIT 1")
    fun observeListeningProgress(profileId: String, trackId: String): Flow<ListeningProgressEntity?>

    @Query("SELECT * FROM listening_progress WHERE profileId = :profileId")
    fun observeAllListeningProgress(profileId: String): Flow<List<ListeningProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertListeningProgress(progress: ListeningProgressEntity)

    @Query("SELECT * FROM speaking_progress WHERE profileId = :profileId AND scenarioId = :scenarioId LIMIT 1")
    suspend fun getSpeakingProgress(profileId: String, scenarioId: String): SpeakingProgressEntity?

    @Query("SELECT * FROM speaking_progress WHERE profileId = :profileId AND scenarioId = :scenarioId LIMIT 1")
    fun observeSpeakingProgress(profileId: String, scenarioId: String): Flow<SpeakingProgressEntity?>

    @Query("SELECT * FROM speaking_progress WHERE profileId = :profileId")
    fun observeAllSpeakingProgress(profileId: String): Flow<List<SpeakingProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSpeakingProgress(progress: SpeakingProgressEntity)

    // ---- Activity log & analytics ----
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivity(log: ActivityLogEntity): Long

    @Query("SELECT * FROM activity_log WHERE profileId = :profileId ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecentActivity(profileId: String, limit: Int): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_log WHERE profileId = :profileId AND timestamp >= :sinceMillis ORDER BY timestamp DESC")
    suspend fun getActivitiesSince(profileId: String, sinceMillis: Long): List<ActivityLogEntity>

    @Query("SELECT * FROM activity_log WHERE profileId = :profileId ORDER BY timestamp DESC")
    suspend fun getAllActivities(profileId: String): List<ActivityLogEntity>

    @Query(
        """
        SELECT date, SUM(xpEarned) AS totalXp, SUM(durationSeconds) AS totalSeconds, COUNT(*) AS activities
        FROM activity_log
        WHERE profileId = :profileId AND date >= :startDate
        GROUP BY date
        ORDER BY date ASC
        """
    )
    suspend fun getDailyStatsSince(profileId: String, startDate: String): List<DailyActivityStat>

    @Query(
        """
        SELECT date, SUM(xpEarned) AS totalXp, SUM(durationSeconds) AS totalSeconds, COUNT(*) AS activities
        FROM activity_log
        WHERE profileId = :profileId AND date = :date
        GROUP BY date
        """
    )
    fun observeTodayStats(profileId: String, date: String): Flow<DailyActivityStat?>

    @Query(
        """
        SELECT date, SUM(xpEarned) AS totalXp, SUM(durationSeconds) AS totalSeconds, COUNT(*) AS activities
        FROM activity_log
        WHERE profileId = :profileId AND date >= :startDate
        GROUP BY date
        ORDER BY date ASC
        """
    )
    fun observeDailyStatsSince(profileId: String, startDate: String): Flow<List<DailyActivityStat>>

    @Query(
        """
        SELECT skill,
               SUM(correctCount) AS correct,
               SUM(totalCount) AS total,
               COUNT(*) AS sessions
        FROM activity_log
        WHERE profileId = :profileId AND totalCount > 0
        GROUP BY skill
        ORDER BY skill ASC
        """
    )
    suspend fun getSkillAccuracyStats(profileId: String): List<SkillAccuracyStat>

    @Query(
        """
        SELECT skill,
               SUM(correctCount) AS correct,
               SUM(totalCount) AS total,
               COUNT(*) AS sessions
        FROM activity_log
        WHERE profileId = :profileId AND totalCount > 0
        GROUP BY skill
        ORDER BY skill ASC
        """
    )
    fun observeSkillAccuracyStats(profileId: String): Flow<List<SkillAccuracyStat>>

    @Query("SELECT COUNT(DISTINCT date) FROM activity_log WHERE profileId = :profileId AND xpEarned > 0")
    suspend fun countActiveDays(profileId: String): Int

    @Query("SELECT COALESCE(SUM(xpEarned), 0) FROM activity_log WHERE profileId = :profileId")
    suspend fun sumXpFromLog(profileId: String): Long

    // ---- Games ----
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGameSession(session: GameSessionEntity): Long

    @Query("SELECT * FROM game_sessions WHERE profileId = :profileId ORDER BY playedAt DESC LIMIT :limit")
    fun observeGameSessions(profileId: String, limit: Int): Flow<List<GameSessionEntity>>

    @Query("SELECT MAX(score) FROM game_sessions WHERE profileId = :profileId AND gameType = :gameType")
    suspend fun getHighScore(profileId: String, gameType: String): Int?

    @Query("SELECT MAX(score) FROM game_sessions WHERE profileId = :profileId AND gameType = :gameType")
    fun observeHighScores(profileId: String, gameType: String): Flow<Int?>

    @Query("SELECT COUNT(*) FROM game_sessions WHERE profileId = :profileId")
    suspend fun countGamesPlayed(profileId: String): Int

    @Query("SELECT COUNT(*) FROM game_sessions WHERE profileId = :profileId AND won = 1")
    suspend fun countGamesWon(profileId: String): Int

    // ---- Master AI Tutor history ----
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTutorMessage(message: TutorMessageEntity): Long

    @Query("SELECT * FROM tutor_messages WHERE profileId = :profileId ORDER BY timestamp ASC, id ASC LIMIT :limit")
    fun observeTutorMessages(profileId: String, limit: Int): Flow<List<TutorMessageEntity>>

    @Query("SELECT * FROM tutor_messages WHERE profileId = :profileId ORDER BY id DESC LIMIT :limit")
    suspend fun getRecentTutorMessages(profileId: String, limit: Int): List<TutorMessageEntity>

    @Query("DELETE FROM tutor_messages WHERE profileId = :profileId")
    suspend fun clearTutorMessages(profileId: String)

    // ---- Per-profile data deletion (GDPR-style user control) ----
    @Query("DELETE FROM lesson_progress WHERE profileId = :profileId")
    suspend fun deleteLessonProgressFor(profileId: String)

    @Query("DELETE FROM exam_attempts WHERE profileId = :profileId")
    suspend fun deleteExamAttemptsFor(profileId: String)

    @Query("DELETE FROM reading_progress WHERE profileId = :profileId")
    suspend fun deleteReadingProgressFor(profileId: String)

    @Query("DELETE FROM listening_progress WHERE profileId = :profileId")
    suspend fun deleteListeningProgressFor(profileId: String)

    @Query("DELETE FROM speaking_progress WHERE profileId = :profileId")
    suspend fun deleteSpeakingProgressFor(profileId: String)

    @Query("DELETE FROM activity_log WHERE profileId = :profileId")
    suspend fun deleteActivitiesFor(profileId: String)

    @Query("DELETE FROM game_sessions WHERE profileId = :profileId")
    suspend fun deleteGameSessionsFor(profileId: String)

    @Query("DELETE FROM tutor_messages WHERE profileId = :profileId")
    suspend fun deleteTutorMessagesFor(profileId: String)
}
