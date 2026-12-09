package com.englishmaster.academy.data.repository

import android.content.Context
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.database.AcademyDatabase
import com.englishmaster.academy.data.mapper.toDomain
import com.englishmaster.academy.data.seed.SeedJson
import com.englishmaster.academy.data.seed.TranslatorPackDto
import com.englishmaster.academy.data.seed.openSeed
import com.englishmaster.academy.domain.engine.search.DailyChallengeSelector
import com.englishmaster.academy.domain.engine.search.FtsQuerySanitizer
import com.englishmaster.academy.domain.engine.search.SearchRanker
import com.englishmaster.academy.domain.engine.translator.CuratedPhrasePairs
import com.englishmaster.academy.domain.engine.translator.LocalPhraseTranslator
import com.englishmaster.academy.domain.engine.tutor.TutorKnowledgeBase
import com.englishmaster.academy.domain.engine.writing.WritingFeedbackEngine
import com.englishmaster.academy.data.seed.BundledKnowledgeCache
import com.englishmaster.academy.domain.model.GrammarTopic
import com.englishmaster.academy.domain.model.MistakePair
import com.englishmaster.academy.domain.model.PhraseEntry
import com.englishmaster.academy.domain.model.VocabWord
import java.util.Locale
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class VocabularyRepository(
    private val appContext: Context,
    private val db: AcademyDatabase
) : TutorKnowledgeBase {
    private val dao get() = db.lexiconDao()
    private val skillDao get() = db.skillContentDao()
    private val translatorMutex = Mutex()
    @Volatile private var cachedTranslator: LocalPhraseTranslator? = null

    suspend fun getWord(id: Long): VocabWord? = dao.getWordById(id)?.toDomain()
    fun observeWord(id: Long): Flow<VocabWord?> = dao.observeWordById(id).map { it?.toDomain() }
    suspend fun getWords(ids: List<Long>): List<VocabWord> {
        if (ids.isEmpty()) return emptyList()
        val byId = ids.distinct().chunked(500).flatMap { dao.getWordsByIds(it) }.associateBy { it.id }
        return ids.mapNotNull { byId[it]?.toDomain() }
    }

    suspend fun findExactWord(text: String): VocabWord? =
        dao.findExactWord(text.trim().lowercase(Locale.ROOT))?.toDomain()

    /**
     * Ranked dictionary search: exact headword first, then prefix headwords, then FTS4 matches
     * re-ranked by title proximity and CEFR relevance, plus Amharic substring fallback.
     */
    suspend fun searchWords(
        rawQuery: String,
        userLevel: CefrLevel = CefrLevel.A1,
        level: CefrLevel? = null,
        category: String? = null,
        limit: Int = 60
    ): List<VocabWord> {
        val q = rawQuery.trim()
        if (q.isBlank()) return emptyList()
        val norm = q.lowercase(Locale.ROOT)
        val results = LinkedHashMap<Long, Pair<VocabWord, Int>>()

        fun addAll(words: List<VocabWord>, bonus: Int = 0) {
            for (w in words) {
                if (level != null && w.level != level) continue
                if (category != null && w.category != category) continue
                val score = SearchRanker.score(w.word, "${w.definitionEn} ${w.translationAm}", norm, w.level.code, userLevel) + bonus
                val prev = results[w.id]
                if (prev == null || score > prev.second) results[w.id] = w to score
            }
        }

        addAll(dao.getWordsByHeadword(norm).map { it.toDomain() }, bonus = 150)
        if (results.size < limit) {
            addAll(dao.browseVocabulary(level?.code, category, null, norm, limit, 0).map { it.toDomain() }, bonus = 40)
        }
        if (results.size < limit) {
            val fts = FtsQuerySanitizer.toPrefixMatchQuery(norm)
            if (fts != null) {
                runCatching { dao.searchVocabularyFts(fts, limit * 2, 0) }.onSuccess { addAll(it.map { e -> e.toDomain() }) }
            }
        }
        if (results.size < limit && q.any { it.code in 0x1200..0x137F }) {
            // FTS4 unicode61 tokenizer does not segment Ethiopic consistently across Android versions;
            // scan curated/frequent entries with LIKE via a bounded prefix browse.
            val singleTerm = FtsQuerySanitizer.toSingleTermQuery(q)
            if (singleTerm != null) {
                runCatching { dao.searchVocabularyFts(singleTerm, limit, 0) }
                    .onSuccess { addAll(it.map { e -> e.toDomain() }) }
            }
        }
        return results.entries.sortedWith(compareByDescending<Map.Entry<Long, Pair<VocabWord, Int>>> { it.value.second }
            .thenBy { it.value.first.frequencyRank })
            .take(limit).map { it.value.first }
    }

    suspend fun browse(
        level: CefrLevel? = null,
        category: String? = null,
        partOfSpeech: String? = null,
        letterPrefix: String = "",
        limit: Int = 60,
        offset: Int = 0
    ): List<VocabWord> = dao.browseVocabulary(
        level?.code, category, partOfSpeech, letterPrefix.lowercase(Locale.ROOT), limit, offset
    ).map { it.toDomain() }

    fun observeFiltered(level: CefrLevel?, category: String?): Flow<List<VocabWord>> =
        dao.observeFilteredVocabulary(level?.code, category).map { list -> list.map { it.toDomain() } }

    fun observeCategories(): Flow<List<String>> = dao.observeVocabCategories()
    suspend fun countAll(): Int = dao.countVocabulary()
    suspend fun countInLevels(levels: List<CefrLevel>): Int = dao.countVocabularyInLevels(levels.map { it.code })

    suspend fun wordOfTheDay(epochDay: Long): VocabWord? =
        DailyChallengeSelector.pickDaily(dao.getWordOfDayPool().map { it.toDomain() }, epochDay, "wotd")

    suspend fun getRandomWords(levels: List<CefrLevel>, limit: Int): List<VocabWord> =
        dao.getRandomWords(levels.map { it.code }, limit).map { it.toDomain() }

    suspend fun getDistractors(pos: String, levels: List<CefrLevel>, excludeId: Long, limit: Int = 3): List<VocabWord> =
        dao.getDistractorWords(pos, levels.map { it.code }, excludeId, limit).map { it.toDomain() }

    // ---- Offline Translator & Writing Engine ----
    suspend fun translator(): LocalPhraseTranslator = cachedTranslator ?: translatorMutex.withLock {
        cachedTranslator ?: withContext(Dispatchers.IO) {
            val bank = runCatching {
                GZIPInputStream(appContext.assets.openSeed("seed/translator_pack.json.gz"))
                    .bufferedReader(Charsets.UTF_8).use { it.readText() }
            }.mapCatching { SeedJson.decodeFromString<TranslatorPackDto>(it).phraseBankEnToAm }
                .getOrDefault(emptyMap())

            // Build gloss map from CURATED + AHUN + frequent PENDING entries (bounded ~4,500 headwords).
            val glosses = LinkedHashMap<String, List<String>>(6000)
            val partsOfSpeech = LinkedHashMap<String, String>(6000)
            for (lv in CefrLevel.entries) {
                var offset = 0
                while (offset < 1400) {
                    val page = dao.browseVocabulary(lv.code, null, null, "", 500, offset)
                    if (page.isEmpty()) break
                    for (w in page) {
                        if (w.translationAm.isNotBlank() && w.translationAm.any { it.code in 0x1200..0x137F }) {
                            glosses.putIfAbsent(w.normalizedWord, listOf(w.translationAm))
                            partsOfSpeech.putIfAbsent(w.normalizedWord, w.partOfSpeech)
                        }
                    }
                    offset += page.size
                    if (page.size < 500) break
                }
            }
            LocalPhraseTranslator(
                phraseBankEnToAm = bank + CuratedPhrasePairs.enToAm,
                enToAmGlosses = glosses,
                enPartsOfSpeech = partsOfSpeech
            ).also { cachedTranslator = it }
        }
    }

    suspend fun writingEngine(): WritingFeedbackEngine {
        BundledKnowledgeCache.ensureLoaded(appContext, db)
        return WritingFeedbackEngine(wordLevelLookup = BundledKnowledgeCache.wordLevels)
    }

    // ---- TutorKnowledgeBase implementation ----
    override suspend fun lookupWords(query: String, limit: Int): List<VocabWord> =
        searchWords(query, limit = limit).take(limit)

    override suspend fun lookupGrammar(query: String, limit: Int): List<GrammarTopic> {
        val q = query.trim()
        if (q.isBlank()) return emptyList()
        val out = LinkedHashMap<String, GrammarTopic>()
        FtsQuerySanitizer.toPrefixMatchQuery(q)?.let { fts ->
            runCatching { skillDao.searchGrammarFts(fts, limit * 2) }.onSuccess { list ->
                list.forEach { out[it.id] = it.toDomain() }
            }
        }
        if (out.size < limit) {
            skillDao.searchGrammarLike(q, limit * 2).forEach { out.putIfAbsent(it.id, it.toDomain()) }
        }
        // Match category names like "tenses" or "conditionals" against topic titles/categories.
        if (out.isEmpty()) {
            val tokens = q.lowercase(Locale.ROOT).split(Regex("\\s+")).filter { it.length >= 4 }
            if (tokens.isNotEmpty()) {
                for (token in tokens) {
                    skillDao.searchGrammarLike(token.removeSuffix("s"), limit).forEach { out.putIfAbsent(it.id, it.toDomain()) }
                    if (out.isNotEmpty()) break
                }
            }
        }
        return out.values.take(limit)
    }

    override suspend fun lookupPhrases(query: String, limit: Int): List<PhraseEntry> {
        val fts = FtsQuerySanitizer.toPrefixMatchQuery(query) ?: return emptyList()
        return runCatching { dao.searchPhrasesFts(fts, null, limit) }.getOrDefault(emptyList()).map { it.toDomain() }
    }

    override suspend fun lookupCommonMistakes(query: String, limit: Int): List<MistakePair> {
        val topics = lookupGrammar(query, limit = 6)
        val q = query.lowercase(Locale.ROOT)
        val tokens = q.split(Regex("[^a-z']+")).filter { it.length >= 3 }.toSet()
        return topics.flatMap { it.commonMistakes }
            .sortedByDescending { m ->
                val hay = "${m.wrong} ${m.correct} ${m.explanationEn}".lowercase(Locale.ROOT)
                tokens.count { hay.contains(it) }
            }
            .take(limit)
    }
}
