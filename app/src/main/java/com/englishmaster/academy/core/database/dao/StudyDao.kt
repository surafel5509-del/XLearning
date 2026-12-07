package com.englishmaster.academy.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.englishmaster.academy.core.database.entity.CustomFlashcardEntity
import com.englishmaster.academy.core.database.entity.FlashcardDeckEntity
import com.englishmaster.academy.core.database.entity.MistakeEntity
import com.englishmaster.academy.core.database.entity.StudyPlanEntity
import com.englishmaster.academy.domain.model.TopicWeaknessStat
import com.englishmaster.academy.core.database.entity.UserAchievementEntity
import com.englishmaster.academy.core.database.entity.VocabProgressEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StudyDao {
    // ---- Vocabulary progress / SRS / Favorites / Personal Notebook ----
    @Query("SELECT * FROM vocab_progress WHERE profileId = :profileId AND wordId = :wordId LIMIT 1")
    suspend fun getVocabProgress(profileId: String, wordId: Long): VocabProgressEntity?

    @Query("SELECT * FROM vocab_progress WHERE profileId = :profileId AND wordId = :wordId LIMIT 1")
    fun observeVocabProgress(profileId: String, wordId: Long): Flow<VocabProgressEntity?>

    @Query("SELECT * FROM vocab_progress WHERE profileId = :profileId")
    fun observeAllVocabProgress(profileId: String): Flow<List<VocabProgressEntity>>

    @Query("SELECT * FROM vocab_progress WHERE profileId = :profileId")
    suspend fun getAllVocabProgress(profileId: String): List<VocabProgressEntity>

    @Query("SELECT * FROM vocab_progress WHERE profileId = :profileId AND isFavorite = 1 ORDER BY lastReviewedAt DESC")
    fun observeFavoriteWords(profileId: String): Flow<List<VocabProgressEntity>>

    @Query("SELECT * FROM vocab_progress WHERE profileId = :profileId AND isInNotebook = 1 ORDER BY wordId DESC")
    fun observeNotebookWords(profileId: String): Flow<List<VocabProgressEntity>>

    @Query(
        """
        SELECT * FROM vocab_progress
        WHERE profileId = :profileId AND (srsState != 'NEW' OR srsEnrolled = 1) AND srsDueAt <= :nowMillis
        ORDER BY srsDueAt ASC LIMIT :limit
        """
    )
    suspend fun getDueReviews(profileId: String, nowMillis: Long, limit: Int): List<VocabProgressEntity>

    @Query(
        """
        SELECT COUNT(*) FROM vocab_progress
        WHERE profileId = :profileId AND (srsState != 'NEW' OR srsEnrolled = 1) AND srsDueAt <= :nowMillis
        """
    )
    fun observeDueReviewCount(profileId: String, nowMillis: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM vocab_progress WHERE profileId = :profileId AND masteryLevel >= 4")
    fun observeMasteredWordCount(profileId: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM vocab_progress WHERE profileId = :profileId AND masteryLevel >= 4")
    suspend fun countMasteredWords(profileId: String): Int

    @Query(
        """
        SELECT v.* FROM vocabulary v
        LEFT JOIN vocab_progress p ON p.wordId = v.id AND p.profileId = :profileId
        WHERE p.wordId IS NULL AND v.levelCode IN (:levels)
        ORDER BY v.frequencyRank ASC LIMIT :limit
        """
    )
    suspend fun getNewWordsForSrs(profileId: String, levels: List<String>, limit: Int): List<com.englishmaster.academy.core.database.entity.VocabWordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVocabProgress(progress: VocabProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVocabProgressBatch(items: List<VocabProgressEntity>)

    @Query("DELETE FROM vocab_progress WHERE profileId = :profileId AND wordId = :wordId")
    suspend fun deleteVocabProgress(profileId: String, wordId: Long)

    // ---- Flashcard decks & custom cards ----
    @Query("SELECT * FROM flashcard_decks WHERE profileId = :profileId ORDER BY createdAt DESC")
    fun observeDecks(profileId: String): Flow<List<FlashcardDeckEntity>>

    @Query("SELECT * FROM flashcard_decks WHERE id = :deckId AND profileId = :profileId")
    suspend fun getOwnedDeck(deckId: String, profileId: String): FlashcardDeckEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeck(deck: FlashcardDeckEntity)

    @Query("DELETE FROM flashcard_decks WHERE id = :deckId AND profileId = :profileId")
    suspend fun deleteDeck(deckId: String, profileId: String)

    @Query("SELECT * FROM custom_flashcards WHERE profileId = :profileId AND deckId = :deckId ORDER BY id ASC")
    fun observeCustomCards(profileId: String, deckId: String): Flow<List<CustomFlashcardEntity>>

    @Query("SELECT * FROM custom_flashcards WHERE id = :id LIMIT 1")
    suspend fun getCustomCard(id: Long): CustomFlashcardEntity?

    @Query("SELECT * FROM custom_flashcards WHERE profileId = :profileId")
    suspend fun getAllCustomCards(profileId: String): List<CustomFlashcardEntity>

    @Query("SELECT * FROM custom_flashcards WHERE profileId = :profileId AND srsDueAt <= :nowMillis ORDER BY srsDueAt ASC LIMIT :limit")
    suspend fun getDueCustomCards(profileId: String, nowMillis: Long, limit: Int): List<CustomFlashcardEntity>

    @Query(
        """
        SELECT * FROM custom_flashcards
        WHERE profileId = :profileId AND deckId = :deckId AND srsDueAt <= :nowMillis
        ORDER BY srsDueAt ASC LIMIT :limit
        """
    )
    suspend fun getDueCustomCardsForDeck(profileId: String, deckId: String, nowMillis: Long, limit: Int): List<CustomFlashcardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomCard(card: CustomFlashcardEntity): Long

    @Query("DELETE FROM custom_flashcards WHERE id = :id AND profileId = :profileId")
    suspend fun deleteCustomCard(id: Long, profileId: String)

    @Query("DELETE FROM custom_flashcards WHERE deckId = :deckId AND profileId = :profileId")
    suspend fun deleteCardsInDeck(deckId: String, profileId: String)

    // ---- Mistake Detection Notebook ----
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMistake(mistake: MistakeEntity): Long

    @Query(
        """
        SELECT * FROM mistakes
        WHERE profileId = :profileId AND questionId IS NOT NULL AND questionId = :questionId AND resolved = 0
        ORDER BY lastOccurredAt DESC LIMIT 1
        """
    )
    suspend fun findOpenMistakeByQuestion(profileId: String, questionId: String): MistakeEntity?

    @Query("SELECT * FROM mistakes WHERE profileId = :profileId ORDER BY resolved ASC, lastOccurredAt DESC")
    fun observeMistakes(profileId: String): Flow<List<MistakeEntity>>

    @Query("SELECT * FROM mistakes WHERE profileId = :profileId AND resolved = 0 ORDER BY lastOccurredAt DESC")
    suspend fun getUnresolvedMistakes(profileId: String): List<MistakeEntity>

    @Query("SELECT * FROM mistakes WHERE id = :id LIMIT 1")
    suspend fun getMistakeById(id: Long): MistakeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun updateMistake(mistake: MistakeEntity)

    @Query("UPDATE mistakes SET resolved = 1 WHERE id = :id AND profileId = :profileId")
    suspend fun markMistakeResolved(id: Long, profileId: String)

    @Query("DELETE FROM mistakes WHERE id = :id AND profileId = :profileId")
    suspend fun deleteMistake(id: Long, profileId: String)

    @Query(
        """
        SELECT topicTag,
               skill,
               COUNT(*) AS wrongCount,
               SUM(occurrences) AS totalOccurrences,
               SUM(CASE WHEN resolved = 0 THEN 1 ELSE 0 END) AS unresolvedCount
        FROM mistakes
        WHERE profileId = :profileId AND topicTag != ''
        GROUP BY topicTag, skill
        HAVING SUM(occurrences) >= :minOccurrences
        ORDER BY (CAST(SUM(occurrences) AS REAL) * (1.0 + SUM(CASE WHEN resolved = 0 THEN 1 ELSE 0 END))) DESC
        LIMIT :limit
        """
    )
    suspend fun getWeakestTopics(profileId: String, minOccurrences: Int, limit: Int): List<TopicWeaknessStat>

    // ---- Study Plans ----
    @Query("SELECT * FROM study_plans WHERE profileId = :profileId AND date = :date LIMIT 1")
    suspend fun getStudyPlan(profileId: String, date: String): StudyPlanEntity?

    @Query("SELECT * FROM study_plans WHERE profileId = :profileId AND date = :date LIMIT 1")
    fun observeStudyPlan(profileId: String, date: String): Flow<StudyPlanEntity?>

    @Query("SELECT * FROM study_plans WHERE profileId = :profileId ORDER BY date DESC LIMIT :limit")
    suspend fun getRecentStudyPlans(profileId: String, limit: Int): List<StudyPlanEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudyPlan(plan: StudyPlanEntity)

    // ---- User achievements ----
    @Query("SELECT * FROM user_achievements WHERE profileId = :profileId")
    fun observeUserAchievements(profileId: String): Flow<List<UserAchievementEntity>>

    @Query("SELECT * FROM user_achievements WHERE profileId = :profileId")
    suspend fun getUserAchievements(profileId: String): List<UserAchievementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserAchievements(items: List<UserAchievementEntity>)

    @Query("SELECT COUNT(*) FROM user_achievements WHERE profileId = :profileId AND unlockedAt IS NOT NULL")
    suspend fun countUnlockedAchievements(profileId: String): Int

    // ---- Per-profile cleanup ----
    @Query("DELETE FROM vocab_progress WHERE profileId = :profileId")
    suspend fun deleteVocabProgressFor(profileId: String)

    @Query("DELETE FROM flashcard_decks WHERE profileId = :profileId")
    suspend fun deleteDecksFor(profileId: String)

    @Query("DELETE FROM custom_flashcards WHERE profileId = :profileId")
    suspend fun deleteCustomCardsFor(profileId: String)

    @Query("DELETE FROM mistakes WHERE profileId = :profileId")
    suspend fun deleteMistakesFor(profileId: String)

    @Query("DELETE FROM study_plans WHERE profileId = :profileId")
    suspend fun deleteStudyPlansFor(profileId: String)

    @Query("DELETE FROM user_achievements WHERE profileId = :profileId")
    suspend fun deleteUserAchievementsFor(profileId: String)
}
