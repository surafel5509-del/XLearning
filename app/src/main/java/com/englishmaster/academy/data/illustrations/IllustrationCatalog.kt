package com.englishmaster.academy.data.illustrations

import android.content.Context
import com.englishmaster.academy.core.common.DispatcherProvider
import com.englishmaster.academy.domain.engine.illustrations.PictureCategoryInfo
import com.englishmaster.academy.domain.engine.illustrations.PictureConceptItem
import com.englishmaster.academy.domain.engine.illustrations.PictureQuizPlanner
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class IllustrationCategoryDto(
    val key: String,
    val labelEn: String,
    val labelAm: String
)

@Serializable
data class IllustrationAnchorDto(
    val word: String? = null,
    val wordId: Long? = null,
    val labelAm: String? = null,
    val position: String? = null,
    val hasBundledAudioUs: Boolean = false
)

@Serializable
data class IllustrationItemDto(
    val id: String,
    val globalOrder: Int,
    val batch: String,
    val batchIndex: Int,
    val category: String,
    val subcategory: String = "",
    val assetPath: String? = null,
    val shipped: Boolean = false,
    val role: String = "",
    val style: String = "",
    val concept: String,
    val conceptOrder: Int? = null,
    val digit: Int? = null,
    val labelEn: String,
    val labelAm: String,
    val definitionEn: String = "",
    val exampleEn: String = "",
    val exampleAm: String = "",
    val wordId: Long? = null,
    val headword: String? = null,
    val levelCode: String? = null,
    val hasBundledAudioUs: Boolean = false,
    val anchor: IllustrationAnchorDto? = null,
    val primaryForConcept: Boolean = false,
    val quizEligible: Boolean = false,
    val choiceGroup: String? = null,
    val mascotEligible: Boolean = false,
    val rewardEligible: Boolean = false,
    val bannerEligible: Boolean = false,
    val width: Int = 1,
    val height: Int = 1,
    val hasAlpha: Boolean = false,
    val framed: Boolean = false
) {
    fun toDomain(): PictureConceptItem? {
        val path = assetPath ?: return null
        if (!shipped) return null
        return PictureConceptItem(
            id = id, globalOrder = globalOrder, batch = batch, batchIndex = batchIndex,
            category = category, subcategory = subcategory, assetPath = path,
            concept = concept, conceptOrder = conceptOrder, digit = digit,
            labelEn = labelEn, labelAm = labelAm, definitionEn = definitionEn,
            exampleEn = exampleEn, exampleAm = exampleAm,
            wordId = wordId, headword = headword, levelCode = levelCode,
            hasBundledAudioUs = hasBundledAudioUs,
            role = role, style = style, choiceGroup = choiceGroup,
            quizEligible = quizEligible, mascotEligible = mascotEligible,
            rewardEligible = rewardEligible, bannerEligible = bannerEligible,
            primaryForConcept = primaryForConcept,
            width = width.coerceAtLeast(1), height = height.coerceAtLeast(1),
            hasAlpha = hasAlpha, framed = framed,
            anchorWord = anchor?.word, anchorWordId = anchor?.wordId,
            anchorLabelAm = anchor?.labelAm, anchorPosition = anchor?.position,
            anchorHasAudio = anchor?.hasBundledAudioUs == true
        )
    }
}

@Serializable
data class IllustrationManifestDto(
    val schemaVersion: Int,
    val totalUploaded: Int,
    val shippedCount: Int,
    val excludedCount: Int,
    val standaloneDigits: List<Int> = emptyList(),
    val categories: List<IllustrationCategoryDto> = emptyList(),
    val items: List<IllustrationItemDto> = emptyList()
)

data class IllustrationCatalogSnapshot(
    val schemaVersion: Int = 0,
    val totalUploaded: Int = 0,
    val shippedCount: Int = 0,
    val excludedCount: Int = 0,
    val standaloneDigits: List<Int> = emptyList(),
    val categories: List<PictureCategoryInfo> = emptyList(),
    val categoryQuizCounts: Map<String, Int> = emptyMap(),
    val items: List<PictureConceptItem> = emptyList(),
    val error: String? = null
) {
    val isReady: Boolean get() = schemaVersion > 0 && error == null && items.isNotEmpty()
    val itemsByWordId: Map<Long, PictureConceptItem> by lazy {
        items.filter { it.wordId != null }
            .sortedWith(compareBy<PictureConceptItem>({ if (it.primaryForConcept) 0 else 1 }, { it.globalOrder }))
            .distinctBy { it.wordId!! }
            .associateBy { it.wordId!! }
    }
    val primaryByConcept: Map<String, PictureConceptItem> by lazy {
        items.sortedWith(compareBy<PictureConceptItem>({ if (it.primaryForConcept) 0 else 1 }, { it.globalOrder }))
            .distinctBy { it.concept }
            .associateBy { it.concept }
    }

    fun category(key: String): List<PictureConceptItem> = PictureQuizPlanner.orderedGallery(items, key)
    fun quizPool(categoryKey: String): List<PictureConceptItem> = PictureQuizPlanner.primaryQuizPool(items.filter { it.category == categoryKey })
    fun mixedQuizPool(categoryKeys: Set<String>): List<PictureConceptItem> =
        PictureQuizPlanner.primaryQuizPool(items.filter { it.category in categoryKeys })
    val itemsById: Map<String, PictureConceptItem> by lazy { items.associateBy { it.id } }

    fun forWordId(wordId: Long): PictureConceptItem? = itemsByWordId[wordId]
    fun forConcept(concept: String): PictureConceptItem? = primaryByConcept[concept]
    fun byId(id: String): PictureConceptItem? = itemsById[id]
    /** Expressive bundled character pose (cheer/point/thinker) with safe fallback to deterministic mascot picker. */
    fun coach(preferredId: String, contextKey: String): PictureConceptItem? =
        byId(preferredId)?.takeIf { !it.framed } ?: mascot(contextKey)
    fun mascot(contextKey: String): PictureConceptItem? = PictureQuizPlanner.pickMascot(items, contextKey)
    fun reward(percent: Int): PictureConceptItem? = PictureQuizPlanner.pickReward(items, percent)
    fun banner(preferredConcept: String): PictureConceptItem? =
        forConcept(preferredConcept)?.takeIf { it.bannerEligible }
            ?: items.firstOrNull { it.bannerEligible }
}

/**
 * Offline loader + in-memory index for the 269 shipped uploads recorded in `illustrations/manifest.json`.
 * Excluded files (rifle, radiation sign, stock-watermark JPGs) are never returned even if present on disk.
 */
class IllustrationCatalog(
    private val context: Context,
    private val dispatchers: DispatcherProvider
) {
    companion object {
        const val MANIFEST_PATH = "illustrations/manifest.json"
        const val SUPPORTED_SCHEMA_VERSION = 1
    }

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)
    @Volatile private var loadDeferred: Deferred<IllustrationCatalogSnapshot>? = null
    private val latest = AtomicReference(IllustrationCatalogSnapshot())

    fun peek(): IllustrationCatalogSnapshot = latest.get()

    fun preload() {
        ensureStarted()
    }

    suspend fun load(): IllustrationCatalogSnapshot = ensureStarted().await()

    fun close() {
        scope.cancel()
    }

    /** Falls back to primary concept art when a multi-word headword has no direct binding (e.g. "hot dog" → dog). */
    fun resolveForHeadword(snapshot: IllustrationCatalogSnapshot, wordId: Long, headword: String): PictureConceptItem? {
        snapshot.forWordId(wordId)?.let { return it }
        val normalized = PictureQuizPlanner.normalizeToken(headword)
        if (normalized.isEmpty()) return null
        snapshot.forConcept(normalized.replace(' ', '_'))?.let { return it }
        val lastWord = normalized.substringAfterLast(' ')
        return snapshot.forConcept(lastWord)
    }

    private fun ensureStarted(): Deferred<IllustrationCatalogSnapshot> {
        loadDeferred?.let { return it }
        synchronized(this) {
            loadDeferred?.let { return it }
            val job = scope.async { readAndValidate() }
            loadDeferred = job
            return job
        }
    }

    private suspend fun readAndValidate(): IllustrationCatalogSnapshot = withContext(dispatchers.io) {
        val snapshot = runCatching {
            val text = context.assets.open(MANIFEST_PATH).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val dto = json.decodeFromString(IllustrationManifestDto.serializer(), text)
            require(dto.schemaVersion == SUPPORTED_SCHEMA_VERSION) { "Unsupported illustration schema ${dto.schemaVersion}" }
            require(dto.items.size == dto.totalUploaded) { "Manifest item count ${dto.items.size} != ${dto.totalUploaded}" }
            val shippedDtos = dto.items.filter { it.shipped }
            require(shippedDtos.size == dto.shippedCount) { "Shipped count mismatch" }
            val domain = shippedDtos.mapNotNull { it.toDomain() }.sortedBy { it.globalOrder }
            require(domain.size == dto.shippedCount) { "Shipped item without assetPath" }
            require(domain.distinctBy { it.assetPath }.size == domain.size) { "Duplicate shipped asset paths" }
            val categories = dto.categories.map { PictureCategoryInfo(it.key, it.labelEn, it.labelAm) }
            val quizCounts = dto.categories.associate { cat ->
                cat.key to PictureQuizPlanner.primaryQuizPool(domain.filter { it.category == cat.key }).size
            }
            IllustrationCatalogSnapshot(
                schemaVersion = dto.schemaVersion,
                totalUploaded = dto.totalUploaded,
                shippedCount = domain.size,
                excludedCount = dto.excludedCount,
                standaloneDigits = dto.standaloneDigits,
                categories = categories,
                categoryQuizCounts = quizCounts,
                items = domain
            )
        }.getOrElse { t ->
            IllustrationCatalogSnapshot(error = t.message ?: t.javaClass.simpleName)
        }
        latest.set(snapshot)
        snapshot
    }
}
