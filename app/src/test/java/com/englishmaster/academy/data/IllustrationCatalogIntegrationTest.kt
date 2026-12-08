package com.englishmaster.academy.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.englishmaster.academy.RobolectricTestSupport
import com.englishmaster.academy.core.common.AppResult
import com.englishmaster.academy.core.database.AcademyDatabase
import com.englishmaster.academy.core.illustrations.IllustrationBitmapCache
import com.englishmaster.academy.di.AppContainer
import com.englishmaster.academy.domain.engine.illustrations.PictureConceptItem
import com.englishmaster.academy.domain.engine.illustrations.PictureQuizPlanner
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Verifies the real packaged illustration manifest, per-item assets, sense bindings and safe decoder rules. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class IllustrationCatalogIntegrationTest {
    private lateinit var app: Application
    private lateinit var db: AcademyDatabase
    private lateinit var container: AppContainer

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        db = RobolectricTestSupport.inMemoryDb(app)
        container = RobolectricTestSupport.container(app, db)
    }

    @After
    fun tearDown() {
        container.shutdown()
        db.close()
    }

    @Test
    fun manifestLoadsAll269ShippedAssetsInRecordedOrderAndExcludesUnsafeOrStockFiles() = runBlocking {
        val snap = container.illustrationCatalog.load()
        assertThat(snap.error).isNull()
        assertThat(snap.schemaVersion).isEqualTo(1)
        assertThat(snap.totalUploaded).isEqualTo(274)
        assertThat(snap.shippedCount).isEqualTo(269)
        assertThat(snap.excludedCount).isEqualTo(5)
        assertThat(snap.items).hasSize(269)
        val orders = snap.items.map { it.globalOrder }
        assertThat(orders).isEqualTo(orders.sorted())
        assertThat(orders.toSet()).hasSize(269)
        assertThat(orders.all { it in 1..274 }).isTrue()

        val banned = setOf("rifle", "radiation_sign", "unicorn")
        assertThat(snap.items.none { it.concept in banned }).isTrue()
        assertThat(snap.categories.map { it.key }.toSet()).isEqualTo(
            setOf("abcd", "animals", "characters", "fruits", "numbers", "objects", "tools", "vegetables")
        )

        // Every shipped file exists inside assets/illustrations/<category>/ with a recognized image signature.
        snap.items.forEach { item ->
            assertWithMessage("folder for %s", item.id).that(item.assetPath.startsWith("illustrations/${item.category}/")).isTrue()
            val header = app.assets.open(item.assetPath).use { input ->
                val buf = ByteArray(16)
                val n = input.read(buf)
                assertWithMessage("non-empty %s", item.assetPath).that(n >= 12).isTrue()
                buf
            }
            val isPng = header[0] == 0x89.toByte() && header[1] == 0x50.toByte()
            val isWebp = header.copyOfRange(0, 4).decodeToString() == "RIFF" && header.copyOfRange(8, 12).decodeToString() == "WEBP"
            val isJpg = header[0] == 0xFF.toByte() && header[1] == 0xD8.toByte()
            assertWithMessage("image signature for %s", item.assetPath).that(isPng || isWebp || isJpg).isTrue()
        }

        // Stock-watermarked JPGs live only in docs/illustrations/excluded, never under app assets.
        // Robolectric's AssetManager.list("illustrations") returns nested relative paths (abcd/001_…webp)
        // rather than directory stubs, so compare top-level path segments.
        val rawEntries = app.assets.list("illustrations")?.toList().orEmpty()
        val topEntries = rawEntries.map { it.substringBefore('/') }.toSet()
        assertThat(topEntries).isEqualTo(
            setOf("manifest.json", "abcd", "animals", "characters", "fruits", "numbers", "objects", "tools", "vegetables")
        )
        assertThat(rawEntries.none { it == "excluded" || it.startsWith("excluded/") }).isTrue()
    }

    @Test
    fun alphabetDigitsSenseBindingsAndDistractorPoolsMatchLearningContract() = runBlocking {
        val imported = container.seedImporter.ensureImported()
        assertThat(imported).isInstanceOf(AppResult.Success::class.java)
        val snap = container.illustrationCatalog.load()

        // A–Z primaries in strict alphabetical order; X anchored to FINAL sound in box.
        val letters = snap.quizPool("abcd")
        assertThat(letters.map { it.choiceLabel }).isEqualTo(('A'..'Z').map { it.toString() })
        val x = letters.single { it.choiceLabel == "X" }
        assertThat(letters.indexOf(x)).isEqualTo(23)
        assertThat(x.anchorWord).isEqualTo("box")
        assertThat(x.anchorPosition).isEqualTo("FINAL")
        assertThat(x.wordId).isNull()

        // Standalone verified digits only: no fabricated 1 or 3.
        assertThat(snap.standaloneDigits).isEqualTo(listOf(0, 2, 4, 5, 6, 7, 8, 9))
        val digits = snap.quizPool("numbers")
        assertThat(digits.map { it.digit }).isEqualTo(listOf(0, 2, 4, 5, 6, 7, 8, 9))

        // Characters never enter lookalike people MCQ grids.
        assertThat(snap.quizPool("characters")).isEmpty()
        assertThat(snap.category("characters").any { it.mascotEligible }).isTrue()

        // 205 unambiguous quiz concepts; each has >=3 same-category compatible distractors.
        val allPrimary = PictureQuizPlanner.primaryQuizPool(snap.items)
        assertThat(allPrimary.map { it.concept }.distinct()).hasSize(205)
        val sharedWordIds = allPrimary.groupBy { it.wordId }.filterKeys { it != null }.filterValues { it.size > 1 }
        assertThat(sharedWordIds).isEmpty()
        allPrimary.forEach { target ->
            val pool = snap.items.filter { it.category == target.category }
            val distractors = PictureQuizPlanner.compatibleDistractors(target, pool)
            assertWithMessage("distractors for %s", target.concept).that(distractors.size >= 3).isTrue()
            val round = PictureQuizPlanner.buildRound(target, pool, roundIndex = 0, totalRounds = 8, seed = 9L)
            assertThat(round.options).hasSize(4)
        }

        // All 132 sense-checked wordIds exist in the real lexicon; bundled MP3 flags match real packaged audio.
        val boundIds = snap.items.mapNotNull { it.wordId }.toSet()
        assertThat(boundIds).hasSize(132)
        snap.items.filter { it.wordId != null && it.primaryForConcept }.forEach { item ->
            val word = container.vocabularyRepository.getWord(item.wordId!!)
            assertWithMessage("bound word %s -> %s", item.concept, item.wordId).that(word).isNotNull()
            if (item.hasBundledAudioUs) {
                val audio = word!!.bundledAudioUs
                assertWithMessage("audio path for %s", item.concept).that(audio).isNotNull()
                val clean = audio!!.removePrefix("assets/")
                val bytes = app.assets.open(clean).use { it.readBytes().size }
                assertWithMessage("bundled MP3 bytes for %s", item.concept).that(bytes > 100).isTrue()
            }
        }
    }

    @Test
    fun bitmapSamplerAndPathSanitizerRejectTraversalNonIllustrationAndMissingAssets() = runBlocking {
        assertThat(IllustrationBitmapCache.computeSampleSize(2048, 1024, 512)).isEqualTo(4)
        assertThat(IllustrationBitmapCache.computeSampleSize(700, 700, 512)).isEqualTo(1)
        assertThat(IllustrationBitmapCache.computeSampleSize(4000, 3000, 256)).isEqualTo(8)
        assertThat(IllustrationBitmapCache.computeSampleSize(0, 100, 512)).isEqualTo(1)

        val cache = container.illustrationBitmaps
        assertThat(cache.load("../seed/manifest.json")).isNull()
        assertThat(cache.load("illustrations/../../seed/manifest.json")).isNull()
        assertThat(cache.load("audio/us/0001.mp3")).isNull()
        assertThat(cache.load("illustrations/animals/not_a_real_file.png")).isNull()
        assertThat(cache.peek("../seed/manifest.json")).isNull()
    }
}
