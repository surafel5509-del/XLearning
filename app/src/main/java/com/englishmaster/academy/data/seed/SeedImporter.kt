package com.englishmaster.academy.data.seed

import android.content.Context
import android.content.res.AssetManager
import androidx.room.withTransaction
import com.englishmaster.academy.core.common.AppResult
import com.englishmaster.academy.core.common.ClockProvider
import com.englishmaster.academy.core.common.DispatcherProvider
import com.englishmaster.academy.core.database.AcademyDatabase
import com.englishmaster.academy.core.database.entity.SeedMetadataEntity
import com.englishmaster.academy.core.datastore.PreferencesManager
import com.englishmaster.academy.data.mapper.toEntity
import com.englishmaster.academy.data.mapper.toFts
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class SeedStatus(
    val ready: Boolean = false,
    val inProgress: Boolean = false,
    val seedVersion: Int = 0,
    val importedRows: Int = 0,
    val error: String? = null
)

/**
 * Imports the bundled gzipped content packs into Room exactly once per seed version.
 * Every shard's SHA-256 digest is verified against `seed/manifest.json` before any DB write;
 * all table + FTS4 inserts happen inside a single Room transaction so a failure leaves no partial seed.
 */
class SeedImporter(
    private val context: Context,
    private val db: AcademyDatabase,
    private val preferences: PreferencesManager,
    private val clock: ClockProvider,
    private val dispatchers: DispatcherProvider
) {
    companion object {
        const val MANIFEST_PACK = "__bundle_manifest__"
        const val BATCH = 500
        private val importMutex = Mutex()
    }

    private val assets: AssetManager get() = context.assets

    suspend fun isUpToDate(): Boolean = withContext(dispatchers.io) {
        val manifest = readManifest()
        val meta = db.contentDao().getSeedMetadata(MANIFEST_PACK)
        meta != null &&
            meta.version == manifest.seedVersion &&
            meta.sha256 == manifestHash(manifest) &&
            db.lexiconDao().countVocabulary() > 0 &&
            db.contentDao().countQuestions() > 0
    }

    suspend fun ensureImported(force: Boolean = false, onProgress: (String, Float) -> Unit = { _, _ -> }): AppResult<SeedStatus> =
        importMutex.withLock {
            withContext(dispatchers.io) {
                try {
                    val manifest = readManifest()
                    val manifestDigest = manifestHash(manifest)
                    val existing = db.contentDao().getSeedMetadata(MANIFEST_PACK)
                    if (!force && existing?.version == manifest.seedVersion &&
                        existing.sha256 == manifestDigest &&
                        db.lexiconDao().countVocabulary() > 0 &&
                        db.contentDao().countQuestions() > 0
                    ) {
                        return@withContext AppResult.Success(
                            SeedStatus(ready = true, seedVersion = manifest.seedVersion, importedRows = existing.rowCount)
                        )
                    }

                    val shardMap = manifest.shards.associateBy { it.file }
                    fun verifiedText(name: String): String {
                        val entry = shardMap[name] ?: error("Shard $name missing from manifest")
                        val raw = assets.openSeed("seed/$name").use { it.readBytes() }
                        val isGzip = raw.size >= 2 && raw[0] == 0x1f.toByte() && raw[1] == 0x8b.toByte()
                        val rawMatches = isGzip && sha256Hex(raw).equals(entry.sha256, ignoreCase = true)
                        if (rawMatches && entry.jsonSha256.isBlank()) {
                            return GZIPInputStream(raw.inputStream()).bufferedReader(Charsets.UTF_8).use { it.readText() }
                        }
                        // AAPT may strip .gz and decompress (or recompress) the asset stream; in that case verify
                        // the canonical decoded JSON bytes (seedVersion >= 2), never skipping integrity checks.
                        val decoded = if (isGzip) GZIPInputStream(raw.inputStream()).use { it.readBytes() } else raw
                        if (entry.jsonSha256.isNotBlank()) {
                            check(sha256Hex(decoded).equals(entry.jsonSha256, ignoreCase = true)) {
                                "SHA-256 mismatch for $name (decoded JSON)"
                            }
                            if (entry.jsonBytes > 0L) {
                                check(decoded.size.toLong() == entry.jsonBytes) { "Decoded byte count mismatch for $name" }
                            }
                        } else {
                            check(rawMatches) { "SHA-256 mismatch for $name" }
                        }
                        return decoded.toString(Charsets.UTF_8)
                    }

                    val totalSteps = manifest.shards.size.toFloat().coerceAtLeast(1f)
                    var step = 0
                    fun tick(label: String) {
                        step++
                        onProgress(label, step / totalSteps)
                    }

                    onProgress("Verifying curriculum…", 0.02f)
                    val curriculum = decodeShardText<CurriculumShardDto>(verifiedText("curriculum.json.gz")); tick("Curriculum verified")
                    val lessons = decodeShardText<List<LessonDto>>(verifiedText("lessons.json.gz")); tick("Lessons verified")
                    val grammar = decodeShardText<GrammarShardDto>(verifiedText("grammar.json.gz")); tick("Grammar verified")
                    val readings = decodeShardText<List<ReadingPassageDto>>(verifiedText("reading.json.gz")); tick("Reading verified")
                    val listenings = decodeShardText<List<ListeningTrackDto>>(verifiedText("listening.json.gz")); tick("Listening verified")
                    val speakings = decodeShardText<List<SpeakingScenarioDto>>(verifiedText("speaking.json.gz")); tick("Speaking verified")
                    val pron = decodeShardText<List<PronunciationItemDto>>(verifiedText("pronunciation.json.gz")); tick("Pronunciation verified")
                    val exams = decodeShardText<List<ExamDto>>(verifiedText("exams.json.gz")); tick("Exams verified")
                    // Verify translator pack integrity (read lazily on demand afterwards).
                    decodeShardText<TranslatorPackDto>(verifiedText("translator_pack.json.gz")); tick("Translator pack verified")

                    val questionShards = shardMap.keys.filter { it.startsWith("questions_") }.sorted()
                    val phraseShards = shardMap.keys.filter { it.startsWith("phrases_") }.sorted()
                    val vocabShards = shardMap.keys.filter { it.startsWith("vocab_") }.sorted()

                    val questions = questionShards.flatMap { name -> decodeShardText<List<QuestionDto>>(verifiedText(name)).also { tick(name) } }
                    val phrases = phraseShards.flatMap { name -> decodeShardText<List<PhraseDto>>(verifiedText(name)).also { tick(name) } }
                    val vocab = vocabShards.flatMap { name -> decodeShardText<List<VocabWordDto>>(verifiedText(name)).also { tick(name) } }

                    onProgress("Writing local database…", 0.9f)
                    val now = clock.nowMillis()
                    var totalRows = 0
                    db.withTransaction {
                        val cDao = db.contentDao()
                        val lDao = db.lexiconDao()
                        val sDao = db.skillContentDao()

                        // Clear existing content tables (learner profile/progress tables are untouched).
                        cDao.clearQuestions(); cDao.clearLessons(); cDao.clearUnits(); cDao.clearLevels()
                        cDao.clearExams(); cDao.clearAchievements()
                        sDao.clearGrammarFts(); sDao.clearGrammarTopics()
                        sDao.clearReadingFts(); sDao.clearReadingPassages()
                        sDao.clearListeningTracks(); sDao.clearSpeakingScenarios()
                        lDao.clearVocabularyFts(); lDao.clearVocabulary()
                        lDao.clearPhrasesFts(); lDao.clearPhrases(); lDao.clearPronunciation()

                        cDao.insertLevels(curriculum.levels.map { it.toEntity() })
                        cDao.insertUnits(curriculum.units.map { it.toEntity() })
                        cDao.insertAchievements(curriculum.achievements.map { it.toEntity() })
                        totalRows += curriculum.levels.size + curriculum.units.size + curriculum.achievements.size

                        lessons.map { it.toEntity() }.chunked(BATCH).forEach { cDao.insertLessons(it) }
                        totalRows += lessons.size

                        sDao.insertGrammarTopics(grammar.topics.map { it.toEntity() })
                        sDao.insertGrammarFts(grammar.topics.mapIndexed { i, g -> g.toFts(i) })
                        totalRows += grammar.topics.size

                        sDao.insertReadingPassages(readings.map { it.toEntity() })
                        sDao.insertReadingFts(readings.mapIndexed { i, r -> r.toFts(i) })
                        totalRows += readings.size

                        sDao.insertListeningTracks(listenings.map { it.toEntity() })
                        sDao.insertSpeakingScenarios(speakings.map { it.toEntity() })
                        lDao.insertPronunciation(pron.map { it.toEntity() })
                        cDao.insertExams(exams.map { it.toEntity() })
                        totalRows += listenings.size + speakings.size + pron.size + exams.size

                        questions.map { it.toEntity() }.chunked(BATCH).forEach { cDao.insertQuestions(it) }
                        totalRows += questions.size

                        phrases.mapIndexed { i, p -> p.toEntity() to p.toFts(i) }.chunked(BATCH).forEach { batch ->
                            lDao.insertPhrases(batch.map { it.first })
                            lDao.insertPhrasesFts(batch.map { it.second })
                        }
                        totalRows += phrases.size

                        vocab.mapIndexed { i, v -> v.toEntity() to v.toFts(i) }.chunked(BATCH).forEach { batch ->
                            lDao.insertVocabulary(batch.map { it.first })
                            lDao.insertVocabularyFts(batch.map { it.second })
                        }
                        totalRows += vocab.size

                        for (shard in manifest.shards) {
                            cDao.upsertSeedMetadata(
                                SeedMetadataEntity(shard.file, shard.version, shard.sha256, shard.rowCount, now)
                            )
                        }
                        cDao.upsertSeedMetadata(
                            SeedMetadataEntity(MANIFEST_PACK, manifest.seedVersion, manifestDigest, totalRows, now)
                        )
                    }

                    onProgress("Finalizing…", 0.98f)
                    val wordLevels = loadWordLevelLookup(vocab)
                    BundledKnowledgeCache.update(grammar.glossary, wordLevels)
                    preferences.setLastSeedNoticeVersion(manifest.seedVersion)
                    onProgress("Ready", 1f)
                    AppResult.Success(SeedStatus(ready = true, seedVersion = manifest.seedVersion, importedRows = totalRows))
                } catch (t: Throwable) {
                    AppResult.Error("Failed to import offline content pack: ${t.message ?: t.javaClass.simpleName}", t)
                }
            }
        }

    private inline fun <reified T> decodeShardText(text: String): T = SeedJson.decodeFromString(text)

    fun readManifest(): SeedManifestDto {
        val text = assets.openSeed("seed/manifest.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        return SeedJson.decodeFromString(text)
    }

    private fun manifestHash(manifest: SeedManifestDto): String =
        sha256Hex(manifest.shards.joinToString("|") { "${it.file}:${it.sha256}:${it.jsonSha256}:${it.rowCount}" }.toByteArray(Charsets.UTF_8))

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val out = ByteArrayOutputStream(digest.size * 2)
        for (b in digest) out.write(String.format("%02x", b.toInt() and 0xFF).toByteArray(Charsets.US_ASCII))
        return out.toString("US-ASCII")
    }

    private fun loadWordLevelLookup(vocab: List<VocabWordDto>): Map<String, com.englishmaster.academy.core.common.CefrLevel> {
        val map = HashMap<String, com.englishmaster.academy.core.common.CefrLevel>(vocab.size)
        for (v in vocab) {
            val lv = com.englishmaster.academy.core.common.CefrLevel.fromCode(v.levelCode)
            val prev = map[v.normalizedWord]
            if (prev == null || lv.rank < prev.rank) map[v.normalizedWord] = lv
        }
        return map
    }
}

/** In-memory cache populated after seed import (or lazily on first tutor/writing use). */
object BundledKnowledgeCache {
    @Volatile var grammarGlossary: List<GrammarGlossaryTermDto> = emptyList()
        private set
    @Volatile var wordLevels: Map<String, com.englishmaster.academy.core.common.CefrLevel> = emptyMap()
        private set

    fun update(glossary: List<GrammarGlossaryTermDto>, levels: Map<String, com.englishmaster.academy.core.common.CefrLevel>) {
        grammarGlossary = glossary
        wordLevels = levels
    }

    suspend fun ensureLoaded(context: Context, db: AcademyDatabase) {
        if (grammarGlossary.isNotEmpty() && wordLevels.isNotEmpty()) return
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            if (grammarGlossary.isEmpty()) {
                runCatching {
                    val text = GZIPInputStream(context.assets.openSeed("seed/grammar.json.gz")).bufferedReader(Charsets.UTF_8).use { it.readText() }
                    grammarGlossary = SeedJson.decodeFromString<GrammarShardDto>(text).glossary
                }
            }
            if (wordLevels.isEmpty() && db.lexiconDao().countVocabulary() > 0) {
                val levels = db.contentDao().getLevels().map { it.code }
                val map = HashMap<String, com.englishmaster.academy.core.common.CefrLevel>(20000)
                for (lv in levels) {
                    var offset = 0
                    while (true) {
                        val page = db.lexiconDao().browseVocabulary(lv, null, null, "", 2000, offset)
                        if (page.isEmpty()) break
                        for (w in page) {
                            val parsed = com.englishmaster.academy.core.common.CefrLevel.fromCode(w.levelCode)
                            val prev = map[w.normalizedWord]
                            if (prev == null || parsed.rank < prev.rank) map[w.normalizedWord] = parsed
                        }
                        offset += page.size
                        if (page.size < 2000) break
                    }
                }
                wordLevels = map
            }
        }
    }
}
