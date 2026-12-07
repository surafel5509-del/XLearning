package com.englishmaster.academy.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.englishmaster.academy.core.database.entity.GrammarFtsEntity
import com.englishmaster.academy.core.database.entity.GrammarTopicEntity
import com.englishmaster.academy.core.database.entity.ListeningTrackEntity
import com.englishmaster.academy.core.database.entity.ReadingFtsEntity
import com.englishmaster.academy.core.database.entity.ReadingPassageEntity
import com.englishmaster.academy.core.database.entity.SpeakingScenarioEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SkillContentDao {
    // ---- Grammar ----
    @Query("SELECT * FROM grammar_topics ORDER BY orderIndex ASC")
    fun observeAllGrammarTopics(): Flow<List<GrammarTopicEntity>>

    @Query("SELECT * FROM grammar_topics WHERE (:levelCode IS NULL OR levelCode = :levelCode) AND (:category IS NULL OR category = :category) ORDER BY orderIndex ASC")
    fun observeGrammarTopics(levelCode: String?, category: String?): Flow<List<GrammarTopicEntity>>

    @Query("SELECT * FROM grammar_topics WHERE id = :id LIMIT 1")
    suspend fun getGrammarTopic(id: String): GrammarTopicEntity?

    @Query("SELECT * FROM grammar_topics WHERE id = :id LIMIT 1")
    fun observeGrammarTopic(id: String): Flow<GrammarTopicEntity?>

    @Query("SELECT * FROM grammar_topics WHERE id IN (:ids)")
    suspend fun getGrammarTopicsByIds(ids: List<String>): List<GrammarTopicEntity>

    @Query(
        """
        SELECT g.* FROM grammar_fts
        JOIN grammar_topics g ON g.id = grammar_fts.contentId
        WHERE grammar_fts MATCH :ftsQuery
        ORDER BY g.orderIndex ASC LIMIT :limit
        """
    )
    suspend fun searchGrammarFts(ftsQuery: String, limit: Int): List<GrammarTopicEntity>

    @Query("SELECT * FROM grammar_topics WHERE titleEn LIKE '%' || :query || '%' OR titleAm LIKE '%' || :query || '%' ORDER BY orderIndex ASC LIMIT :limit")
    suspend fun searchGrammarLike(query: String, limit: Int): List<GrammarTopicEntity>

    @Query("SELECT DISTINCT category FROM grammar_topics ORDER BY category ASC")
    fun observeGrammarCategories(): Flow<List<String>>

    @Query("SELECT COUNT(*) FROM grammar_topics")
    suspend fun countGrammarTopics(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGrammarTopics(items: List<GrammarTopicEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGrammarFts(items: List<GrammarFtsEntity>)

    // ---- Reading ----
    @Query("SELECT * FROM reading_passages WHERE id = :id LIMIT 1")
    suspend fun getReadingPassage(id: String): ReadingPassageEntity?

    @Query("SELECT * FROM reading_passages WHERE id = :id LIMIT 1")
    fun observeReadingPassage(id: String): Flow<ReadingPassageEntity?>

    @Query(
        """
        SELECT * FROM reading_passages
        WHERE (:levelCode IS NULL OR levelCode = :levelCode)
          AND (:genre IS NULL OR genre = :genre)
          AND (:maxMinutes IS NULL OR estimatedMinutes <= :maxMinutes)
        ORDER BY levelCode ASC, wordCount ASC, titleEn ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun browseReadingPassages(
        levelCode: String?,
        genre: String?,
        maxMinutes: Int?,
        limit: Int,
        offset: Int
    ): List<ReadingPassageEntity>

    @Query(
        """
        SELECT * FROM reading_passages
        WHERE (:levelCode IS NULL OR levelCode = :levelCode)
          AND (:genre IS NULL OR genre = :genre)
        ORDER BY levelCode ASC, wordCount ASC, titleEn ASC
        """
    )
    fun observeReadingPassages(levelCode: String?, genre: String?): Flow<List<ReadingPassageEntity>>

    @Query(
        """
        SELECT r.* FROM reading_fts
        JOIN reading_passages r ON r.id = reading_fts.contentId
        WHERE reading_fts MATCH :ftsQuery
        ORDER BY r.levelCode ASC LIMIT :limit
        """
    )
    suspend fun searchReadingFts(ftsQuery: String, limit: Int): List<ReadingPassageEntity>

    @Query("SELECT COUNT(*) FROM reading_passages")
    suspend fun countReadingPassages(): Int

    @Query("SELECT COUNT(*) FROM reading_passages WHERE levelCode = :levelCode")
    suspend fun countReadingByLevel(levelCode: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReadingPassages(items: List<ReadingPassageEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReadingFts(items: List<ReadingFtsEntity>)

    // ---- Listening ----
    @Query("SELECT * FROM listening_tracks WHERE id = :id LIMIT 1")
    suspend fun getListeningTrack(id: String): ListeningTrackEntity?

    @Query("SELECT * FROM listening_tracks WHERE id = :id LIMIT 1")
    fun observeListeningTrack(id: String): Flow<ListeningTrackEntity?>

    @Query(
        """
        SELECT * FROM listening_tracks
        WHERE (:levelCode IS NULL OR levelCode = :levelCode)
          AND (:genre IS NULL OR genre = :genre)
          AND (:accent IS NULL OR accent = :accent OR accent = 'MIXED')
        ORDER BY levelCode ASC, durationSeconds ASC
        """
    )
    fun observeListeningTracks(levelCode: String?, genre: String?, accent: String?): Flow<List<ListeningTrackEntity>>

    @Query("SELECT * FROM listening_tracks WHERE levelCode IN (:levels) ORDER BY RANDOM() LIMIT :limit")
    suspend fun getRandomListeningTracks(levels: List<String>, limit: Int): List<ListeningTrackEntity>

    @Query("SELECT COUNT(*) FROM listening_tracks")
    suspend fun countListeningTracks(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertListeningTracks(items: List<ListeningTrackEntity>)

    // ---- Speaking ----
    @Query("SELECT * FROM speaking_scenarios WHERE id = :id LIMIT 1")
    suspend fun getSpeakingScenario(id: String): SpeakingScenarioEntity?

    @Query("SELECT * FROM speaking_scenarios WHERE id = :id LIMIT 1")
    fun observeSpeakingScenario(id: String): Flow<SpeakingScenarioEntity?>

    @Query(
        """
        SELECT * FROM speaking_scenarios
        WHERE (:levelCode IS NULL OR levelCode = :levelCode)
          AND (:category IS NULL OR category = :category)
        ORDER BY levelCode ASC, titleEn ASC
        """
    )
    fun observeSpeakingScenarios(levelCode: String?, category: String?): Flow<List<SpeakingScenarioEntity>>

    @Query("SELECT COUNT(*) FROM speaking_scenarios")
    suspend fun countSpeakingScenarios(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSpeakingScenarios(items: List<SpeakingScenarioEntity>)

    // ---- Maintenance ----
    @Query("DELETE FROM grammar_topics")
    suspend fun clearGrammarTopics()

    @Query("DELETE FROM grammar_fts")
    suspend fun clearGrammarFts()

    @Query("DELETE FROM reading_passages")
    suspend fun clearReadingPassages()

    @Query("DELETE FROM reading_fts")
    suspend fun clearReadingFts()

    @Query("DELETE FROM listening_tracks")
    suspend fun clearListeningTracks()

    @Query("DELETE FROM speaking_scenarios")
    suspend fun clearSpeakingScenarios()
}
