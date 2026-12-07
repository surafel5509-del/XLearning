package com.englishmaster.academy.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.englishmaster.academy.core.database.entity.AchievementEntity
import com.englishmaster.academy.core.database.entity.ExamEntity
import com.englishmaster.academy.core.database.entity.LessonEntity
import com.englishmaster.academy.core.database.entity.LevelEntity
import com.englishmaster.academy.core.database.entity.QuestionEntity
import com.englishmaster.academy.core.database.entity.SeedMetadataEntity
import com.englishmaster.academy.core.database.entity.UnitEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ContentDao {
    // ---- Levels ----
    @Query("SELECT * FROM levels ORDER BY sortOrder ASC")
    fun observeLevels(): Flow<List<LevelEntity>>

    @Query("SELECT * FROM levels ORDER BY sortOrder ASC")
    suspend fun getLevels(): List<LevelEntity>

    @Query("SELECT * FROM levels WHERE code = :code LIMIT 1")
    suspend fun getLevel(code: String): LevelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLevels(items: List<LevelEntity>)

    // ---- Units ----
    @Query("SELECT * FROM units WHERE levelCode = :levelCode ORDER BY unitNumber ASC")
    fun observeUnits(levelCode: String): Flow<List<UnitEntity>>

    @Query("SELECT * FROM units WHERE levelCode = :levelCode ORDER BY unitNumber ASC")
    suspend fun getUnits(levelCode: String): List<UnitEntity>

    @Query("SELECT * FROM units WHERE id = :unitId LIMIT 1")
    suspend fun getUnit(unitId: String): UnitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUnits(items: List<UnitEntity>)

    // ---- Lessons ----
    @Query("SELECT * FROM lessons WHERE levelCode = :levelCode AND track = :track ORDER BY lessonNumber ASC")
    fun observeLessons(levelCode: String, track: String): Flow<List<LessonEntity>>

    @Query("SELECT * FROM lessons WHERE unitId = :unitId ORDER BY lessonNumber ASC")
    suspend fun getLessonsForUnit(unitId: String): List<LessonEntity>

    @Query("SELECT * FROM lessons WHERE track = :track ORDER BY levelCode ASC, lessonNumber ASC")
    fun observeTrackLessons(track: String): Flow<List<LessonEntity>>

    @Query("SELECT * FROM lessons WHERE id = :lessonId LIMIT 1")
    suspend fun getLesson(lessonId: String): LessonEntity?

    @Query("SELECT * FROM lessons WHERE id = :lessonId LIMIT 1")
    fun observeLesson(lessonId: String): Flow<LessonEntity?>

    @Query(
        """
        SELECT * FROM lessons
        WHERE levelCode = :levelCode AND track = 'CORE' AND lessonNumber >
            (SELECT COALESCE(l.lessonNumber, 0) FROM lessons l WHERE l.id = :currentLessonId)
        ORDER BY lessonNumber ASC LIMIT 1
        """
    )
    suspend fun getNextLesson(levelCode: String, currentLessonId: String): LessonEntity?

    @Query("SELECT * FROM lessons WHERE levelCode = :levelCode AND track = 'CORE' ORDER BY lessonNumber ASC LIMIT 1")
    suspend fun getFirstLesson(levelCode: String): LessonEntity?

    @Query("SELECT COUNT(*) FROM lessons WHERE levelCode = :levelCode AND track = 'CORE'")
    suspend fun countCoreLessons(levelCode: String): Int

    @Query("SELECT * FROM lessons ORDER BY levelCode ASC, lessonNumber ASC")
    suspend fun getAllLessons(): List<LessonEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLessons(items: List<LessonEntity>)

    // ---- Questions ----
    @Query("SELECT * FROM questions WHERE id IN (:ids)")
    suspend fun getQuestionsByIds(ids: List<String>): List<QuestionEntity>

    @Query("SELECT * FROM questions WHERE ownerId = :ownerId ORDER BY difficulty ASC, id ASC")
    suspend fun getQuestionsForOwner(ownerId: String): List<QuestionEntity>

    @Query("SELECT * FROM questions WHERE ownerId = :ownerId ORDER BY RANDOM() LIMIT :limit")
    suspend fun getRandomQuestionsForOwner(ownerId: String, limit: Int): List<QuestionEntity>

    @Query(
        """
        SELECT * FROM questions
        WHERE skill IN (:skills) AND levelCode IN (:levels)
        ORDER BY RANDOM() LIMIT :limit
        """
    )
    suspend fun getCustomQuizQuestions(skills: List<String>, levels: List<String>, limit: Int): List<QuestionEntity>

    @Query(
        """
        SELECT * FROM questions
        WHERE skill IN (:skills) AND levelCode IN (:levels) AND topicTag IN (:topics)
        ORDER BY RANDOM() LIMIT :limit
        """
    )
    suspend fun getCustomQuizByTopics(
        skills: List<String>,
        levels: List<String>,
        topics: List<String>,
        limit: Int
    ): List<QuestionEntity>

    @Query("SELECT * FROM questions WHERE id = :id LIMIT 1")
    suspend fun getQuestion(id: String): QuestionEntity?

    @Query("SELECT COUNT(*) FROM questions")
    suspend fun countQuestions(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestions(items: List<QuestionEntity>)

    // ---- Exams ----
    @Query("SELECT * FROM exams WHERE id = :examId LIMIT 1")
    suspend fun getExam(examId: String): ExamEntity?

    @Query("SELECT * FROM exams WHERE id = :examId LIMIT 1")
    fun observeExam(examId: String): Flow<ExamEntity?>

    @Query("SELECT * FROM exams WHERE kind = :kind ORDER BY levelCode ASC, id ASC")
    fun observeExamsByKind(kind: String): Flow<List<ExamEntity>>

    @Query("SELECT * FROM exams WHERE kind IN (:kinds) ORDER BY kind ASC, levelCode ASC, id ASC")
    fun observeExamsByKinds(kinds: List<String>): Flow<List<ExamEntity>>

    @Query("SELECT * FROM exams WHERE levelCode = :levelCode AND kind = :kind LIMIT 1")
    suspend fun getExamForLevel(levelCode: String, kind: String): ExamEntity?

    @Query("SELECT * FROM exams ORDER BY kind ASC, levelCode ASC, id ASC")
    suspend fun getAllExams(): List<ExamEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExams(items: List<ExamEntity>)

    // ---- Achievements catalog ----
    @Query("SELECT * FROM achievements_catalog ORDER BY category ASC, conditionTarget ASC")
    fun observeAchievements(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements_catalog ORDER BY category ASC, conditionTarget ASC")
    suspend fun getAchievements(): List<AchievementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAchievements(items: List<AchievementEntity>)

    // ---- Seed metadata & maintenance ----
    @Query("SELECT * FROM seed_metadata WHERE packName = :packName LIMIT 1")
    suspend fun getSeedMetadata(packName: String): SeedMetadataEntity?

    @Query("SELECT * FROM seed_metadata ORDER BY packName ASC")
    fun observeSeedMetadata(): Flow<List<SeedMetadataEntity>>

    @Query("SELECT * FROM seed_metadata ORDER BY packName ASC")
    suspend fun getAllSeedMetadata(): List<SeedMetadataEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSeedMetadata(item: SeedMetadataEntity)

    @Query("DELETE FROM levels")
    suspend fun clearLevels()

    @Query("DELETE FROM units")
    suspend fun clearUnits()

    @Query("DELETE FROM lessons")
    suspend fun clearLessons()

    @Query("DELETE FROM questions")
    suspend fun clearQuestions()

    @Query("DELETE FROM exams")
    suspend fun clearExams()

    @Query("DELETE FROM achievements_catalog")
    suspend fun clearAchievements()

    @Query("DELETE FROM seed_metadata WHERE packName = :packName")
    suspend fun deleteSeedMetadata(packName: String)
}
