package com.englishmaster.academy.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.englishmaster.academy.core.database.entity.PhraseEntity
import com.englishmaster.academy.core.database.entity.PhraseFtsEntity
import com.englishmaster.academy.core.database.entity.PronunciationEntity
import com.englishmaster.academy.core.database.entity.VocabFtsEntity
import com.englishmaster.academy.core.database.entity.VocabWordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LexiconDao {
    // ---- Vocabulary ----
    @Query("SELECT * FROM vocabulary WHERE id = :id LIMIT 1")
    suspend fun getWordById(id: Long): VocabWordEntity?

    @Query("SELECT * FROM vocabulary WHERE id = :id LIMIT 1")
    fun observeWordById(id: Long): Flow<VocabWordEntity?>

    @Query("SELECT * FROM vocabulary WHERE id IN (:ids)")
    suspend fun getWordsByIds(ids: List<Long>): List<VocabWordEntity>

    @Query("SELECT * FROM vocabulary WHERE normalizedWord = :normalized ORDER BY frequencyRank ASC")
    suspend fun getWordsByHeadword(normalized: String): List<VocabWordEntity>

    @Query("SELECT * FROM vocabulary WHERE normalizedWord = :normalized LIMIT 1")
    suspend fun findExactWord(normalized: String): VocabWordEntity?

    @Query(
        """
        SELECT v.* FROM vocabulary_fts
        JOIN vocabulary v ON v.id = CAST(vocabulary_fts.contentId AS INTEGER)
        WHERE vocabulary_fts MATCH :ftsQuery
        ORDER BY v.frequencyRank ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun searchVocabularyFts(ftsQuery: String, limit: Int, offset: Int): List<VocabWordEntity>

    @Query(
        """
        SELECT * FROM vocabulary
        WHERE (:levelCode IS NULL OR levelCode = :levelCode)
          AND (:category IS NULL OR category = :category)
          AND (:partOfSpeech IS NULL OR partOfSpeech = :partOfSpeech)
          AND (normalizedWord LIKE :prefix || '%')
        ORDER BY frequencyRank ASC, word ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun browseVocabulary(
        levelCode: String?,
        category: String?,
        partOfSpeech: String?,
        prefix: String,
        limit: Int,
        offset: Int
    ): List<VocabWordEntity>

    @Query(
        """
        SELECT * FROM vocabulary
        WHERE (:levelCode IS NULL OR levelCode = :levelCode)
          AND (:category IS NULL OR category = :category)
        ORDER BY frequencyRank ASC, word ASC
        LIMIT :limit OFFSET :offset
        """
    )
    fun pagingSourceFallback(
        levelCode: String?,
        category: String?,
        limit: Int,
        offset: Int
    ): List<VocabWordEntity>

    @Query(
        """
        SELECT * FROM vocabulary
        WHERE (:levelCode IS NULL OR levelCode = :levelCode)
          AND (:category IS NULL OR category = :category)
        ORDER BY frequencyRank ASC, word ASC
        """
    )
    fun observeFilteredVocabulary(levelCode: String?, category: String?): Flow<List<VocabWordEntity>>

    @Query("SELECT DISTINCT category FROM vocabulary ORDER BY category ASC")
    fun observeVocabCategories(): Flow<List<String>>

    @Query("SELECT COUNT(*) FROM vocabulary")
    suspend fun countVocabulary(): Int

    @Query("SELECT COUNT(*) FROM vocabulary WHERE levelCode IN (:levels)")
    suspend fun countVocabularyInLevels(levels: List<String>): Int

    @Query(
        """
        SELECT * FROM vocabulary
        WHERE translationSource = 'CURATED' AND levelCode IN ('PRE_A1', 'A1', 'A2', 'B1', 'B2')
        ORDER BY frequencyRank ASC
        """
    )
    suspend fun getWordOfDayPool(): List<VocabWordEntity>

    @Query(
        """
        SELECT * FROM vocabulary
        WHERE levelCode IN (:levels)
        ORDER BY RANDOM() LIMIT :limit
        """
    )
    suspend fun getRandomWords(levels: List<String>, limit: Int): List<VocabWordEntity>

    @Query(
        """
        SELECT * FROM vocabulary
        WHERE levelCode IN (:levels) AND bundledAudioUs IS NOT NULL
        ORDER BY RANDOM() LIMIT :limit
        """
    )
    suspend fun getRandomAudioWords(levels: List<String>, limit: Int): List<VocabWordEntity>

    @Query(
        """
        SELECT * FROM vocabulary
        WHERE partOfSpeech = :pos AND levelCode IN (:levels) AND id != :excludeId
        ORDER BY RANDOM() LIMIT :limit
        """
    )
    suspend fun getDistractorWords(pos: String, levels: List<String>, excludeId: Long, limit: Int): List<VocabWordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVocabulary(items: List<VocabWordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVocabularyFts(items: List<VocabFtsEntity>)

    // ---- Phrases / Phrasal Verbs / Idioms / Proverbs / Collocations ----
    @Query("SELECT * FROM phrases WHERE id = :id LIMIT 1")
    suspend fun getPhrase(id: String): PhraseEntity?

    @Query("SELECT * FROM phrases WHERE kind = :kind ORDER BY phrase ASC")
    fun observePhrasesByKind(kind: String): Flow<List<PhraseEntity>>

    @Query("SELECT * FROM phrases WHERE kind = :kind AND (:levelCode IS NULL OR levelCode = :levelCode) ORDER BY phrase ASC")
    fun observePhrases(kind: String, levelCode: String?): Flow<List<PhraseEntity>>

    @Query(
        """
        SELECT p.* FROM phrases_fts
        JOIN phrases p ON p.id = phrases_fts.contentId
        WHERE phrases_fts MATCH :ftsQuery AND (:kind IS NULL OR p.kind = :kind)
        ORDER BY p.phrase ASC LIMIT :limit
        """
    )
    suspend fun searchPhrasesFts(ftsQuery: String, kind: String?, limit: Int): List<PhraseEntity>

    @Query("SELECT COUNT(*) FROM phrases WHERE kind = :kind")
    suspend fun countPhrases(kind: String): Int

    @Query("SELECT * FROM phrases WHERE kind = :kind ORDER BY RANDOM() LIMIT :limit")
    suspend fun getRandomPhrases(kind: String, limit: Int): List<PhraseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhrases(items: List<PhraseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhrasesFts(items: List<PhraseFtsEntity>)

    // ---- Pronunciation ----
    @Query("SELECT * FROM pronunciation_items WHERE kind = :kind ORDER BY id ASC")
    fun observePronunciationByKind(kind: String): Flow<List<PronunciationEntity>>

    @Query("SELECT * FROM pronunciation_items ORDER BY kind ASC, id ASC")
    fun observeAllPronunciation(): Flow<List<PronunciationEntity>>

    @Query("SELECT * FROM pronunciation_items WHERE id = :id LIMIT 1")
    suspend fun getPronunciationItem(id: String): PronunciationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPronunciation(items: List<PronunciationEntity>)

    // ---- Maintenance ----
    @Query("DELETE FROM vocabulary")
    suspend fun clearVocabulary()

    @Query("DELETE FROM vocabulary_fts")
    suspend fun clearVocabularyFts()

    @Query("DELETE FROM phrases")
    suspend fun clearPhrases()

    @Query("DELETE FROM phrases_fts")
    suspend fun clearPhrasesFts()

    @Query("DELETE FROM pronunciation_items")
    suspend fun clearPronunciation()
}
