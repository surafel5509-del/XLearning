package com.englishmaster.academy.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.englishmaster.academy.RobolectricTestSupport
import com.englishmaster.academy.core.common.*
import com.englishmaster.academy.core.database.AcademyDatabase
import com.englishmaster.academy.data.mapper.turnAudio
import com.englishmaster.academy.data.seed.SeedImporter
import com.englishmaster.academy.di.AppContainer
import com.englishmaster.academy.domain.engine.search.SearchResultType
import com.englishmaster.academy.domain.engine.tutor.TutorContext
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Imports the real bundled seed + exercises repositories against it (Robolectric, offline). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PackagedSeedIntegrationTest {
    private lateinit var db: AcademyDatabase
    private lateinit var container: AppContainer

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        db = RobolectricTestSupport.inMemoryDb(app)
        container = RobolectricTestSupport.container(app, db)
    }

    @After
    fun tearDown() {
        container.shutdown()
        db.close()
    }

    @Test
    fun `bundled seed imports once verifies counts and serves search srs games placement and tutor`() = runTest {
        val labels = mutableListOf<String>()
        val imported = container.seedImporter.ensureImported(force = true) { label, _ -> labels += label }
        assertWithMessage("seed import (seed entries=%s): %s", bundledSeedEntries(), imported)
            .that(imported).isInstanceOf(AppResult.Success::class.java)
        assertThat((imported as AppResult.Success).data.ready).isTrue()
        assertThat(labels).isNotEmpty()
        assertThat(container.seedImporter.isUpToDate()).isTrue()

        assertThat(container.vocabularyRepository.countAll()).isEqualTo(14_615)
        assertThat(db.contentDao().countQuestions()).isEqualTo(1_294)

        // Second call short-circuits when manifest digest matches.
        val second = container.seedImporter.ensureImported()
        assertThat((second as AppResult.Success).data.ready).isTrue()

        // Search: <2 chars returns empty; real word resolves; FTS injection does not throw.
        assertThat(container.searchRepository.search("a")).isEmpty()
        val hits = container.searchRepository.search("coffee", CefrLevel.A1, perTypeLimit = 5)
        assertThat(hits.any { it.type == SearchResultType.WORD }).isTrue()
        container.searchRepository.search("cof* OR \" : NEAR(")

        // Deterministic word of the day for fixed clock.
        val w1 = container.vocabularyRepository.wordOfTheDay(container.clock.currentEpochDay())
        val w2 = container.vocabularyRepository.wordOfTheDay(container.clock.currentEpochDay())
        assertThat(w1).isNotNull()
        assertThat(w1).isEqualTo(w2)

        // SRS end-to-end on a real word.
        val profile = container.learnerRepository.createProfile("Test Learner", CefrLevel.A1, dailyGoalMinutes = 15)
        val word = w1!!
        container.studyRepository.addWordToSrs(profile.id, word.id)
        val session = container.studyRepository.buildStudySession(profile.id, listOf(CefrLevel.A1), maxReviews = 10, maxNew = 5)
        assertThat(session).isNotEmpty()
        val updated = container.studyRepository.reviewCard(profile.id, session.first(), SrsRating.GOOD, sessionElapsedSeconds = 12)
        assertThat(updated.lastReviewedAt).isEqualTo(RobolectricTestSupport.BASE_MILLIS)

        // Real crossword & placement pack.
        val puzzle = container.gameRepository.buildCrossword(CefrLevel.A1, seed = 42L)
        assertThat(puzzle.placedWords).isNotEmpty()
        val placement = container.assessmentRepository.loadPlacement()
        assertThat(placement).isNotNull()
        val perfect = container.assessmentRepository.scorePlacement(
            placement!!.questions, placement.questions.associate { it.id to it.correctAnswer }
        )
        assertThat(perfect.overallPercent).isEqualTo(100)

        // Speaking GB dialogue turns resolve bundled GB twin clips.
        val scenario = container.contentRepository.observeSpeakings(null).first().first { it.dialogue.isNotEmpty() }
        val entity = container.contentRepository.getSpeakingEntity(scenario.id)!!
        val gbTurn = entity.turnAudio(0, Accent.GB.name)
        assertThat(gbTurn).isNotNull()
        assertThat(gbTurn!!.endsWith("_gb.mp3")).isTrue()
        val usTurn = entity.turnAudio(0, Accent.US.name)
        assertThat(usTurn!!.endsWith("_us.mp3")).isTrue()

        // Offline translator & MASTER Tutor against real bundled knowledge.
        val translator = container.vocabularyRepository.translator()
        val tr = translator.translate("coffee")
        assertThat(tr.translatedText.any { it.code in 0x1200..0x137F }).isTrue()

        val tutor = container.createTutorEngine()
        val reply = tutor.respond("help", TutorContext(profile.id, profile.displayName, profile.currentLevel))
        assertThat(reply.text.lowercase()).contains("offline")
        val grounded = tutor.respond(
            "explain present perfect", TutorContext(profile.id, profile.displayName, profile.currentLevel)
        )
        assertThat(grounded.refs).isNotEmpty()
        container.learnerRepository.saveTutorMessage(
            profile.id, "assistant", grounded.text, grounded.intent.name, grounded.refs
        )
        val savedChat = container.learnerRepository.getRecentTutorMessages(profile.id, limit = 5).last()
        assertThat(savedChat.refs).isEqualTo(grounded.refs)

        // Dashboard + planner generate a plan for the new profile; tasksJson round-trips via PlanTaskDto.
        val dash = container.analyticsRepository.loadDashboard(profile)
        assertThat(dash.studyPlan).isNotNull()
        assertThat(dash.profile.id).isEqualTo(profile.id)
        val plan = dash.studyPlan!!
        assertThat(plan.tasks).isNotEmpty()
        val toggled = plan.copy(
            tasks = plan.tasks.mapIndexed { i, task -> if (i == 0) task.copy(completed = true) else task }
        )
        container.learnerRepository.saveStudyPlan(toggled)
        assertThat(container.learnerRepository.getStudyPlan(profile.id, plan.date)).isEqualTo(toggled)

        // Re-import (force) keeps vocabulary FTS contentId == vocabulary.id after clear + reinsert.
        val forced = container.seedImporter.ensureImported(force = true)
        assertThat(forced).isInstanceOf(AppResult.Success::class.java)
        val coffee = container.vocabularyRepository.searchWords("coffee", limit = 3).firstOrNull()
        assertThat(coffee?.word).isEqualTo("coffee")
        assertThat(SeedImporter.MANIFEST_PACK).isNotEmpty()
    }

    private fun bundledSeedEntries(): String = runCatching {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.assets.list("seed")?.sorted()?.joinToString(",") ?: "<null>"
    }.getOrElse { "list failed: ${it.message}" }

    @Test
    fun `explicit srs enrollment and named decks schedule isolate and guard ownership`() = runTest {
        val imported = container.seedImporter.ensureImported(force = true)
        assertWithMessage("seed import (seed entries=%s): %s", bundledSeedEntries(), imported)
            .that(imported).isInstanceOf(AppResult.Success::class.java)
        val p1 = container.learnerRepository.createProfile("A1 Learner", CefrLevel.A1, dailyGoalMinutes = 15)
        val p2 = container.learnerRepository.createProfile("Other Learner", CefrLevel.B1, dailyGoalMinutes = 15)

        val highWord = container.vocabularyRepository.getRandomWords(listOf(CefrLevel.C1), limit = 1).first()
        val favWord = container.vocabularyRepository.getRandomWords(listOf(CefrLevel.A2), limit = 1).first()
        assertThat(highWord.level).isEqualTo(CefrLevel.C1)

        // Favoriting alone must NOT enroll a word into due SRS.
        container.studyRepository.toggleFavorite(p1.id, favWord.id)
        assertThat(container.studyRepository.observeDueCount(p1.id).first()).isEqualTo(0)

        // Explicit "Add to SRS" from dictionary must become due immediately even above current level & maxNew = 0.
        container.studyRepository.addWordToSrs(p1.id, highWord.id)
        assertThat(container.studyRepository.observeDueCount(p1.id).first()).isEqualTo(1)
        val dueOnly = container.studyRepository.buildStudySession(p1.id, listOf(CefrLevel.A1), maxReviews = 10, maxNew = 0)
        assertThat(dueOnly.map { it.key }).contains("w_${highWord.id}")

        // Deck A floods > maxReviews older custom cards; Deck B holds 1 custom + 1 dictionary word added twice.
        val deckA = container.studyRepository.createDeck(p1.id, "Bulk Deck")
        val deckB = container.studyRepository.createDeck(p1.id, "Focus Deck")
        repeat(45) { i ->
            val id = container.studyRepository.saveCustomCard(p1.id, deckA.id, "bulk-$i", "meaning-$i")
            assertThat(id).isGreaterThan(0L)
        }
        val customB = container.studyRepository.saveCustomCard(p1.id, deckB.id, "serendipity", "pleasant discovery")
        val linked1 = container.studyRepository.addWordToDeck(p1.id, deckB.id, favWord)
        val linked2 = container.studyRepository.addWordToDeck(p1.id, deckB.id, favWord)
        assertThat(linked1).isGreaterThan(0L)
        assertThat(linked2).isEqualTo(linked1)
        assertThat(container.studyRepository.observeCustomCards(p1.id, deckB.id).first()).hasSize(2)

        val deckBQueue = container.studyRepository.buildStudySession(
            p1.id, listOf(CefrLevel.A1), maxReviews = 40, maxNew = 0, deckId = deckB.id
        )
        assertThat(deckBQueue.map { it.key }).containsExactly("c_$customB", "c_$linked1")
        assertThat(deckBQueue.map { it.wordId }).doesNotContain(highWord.id)

        // Cross-profile callers cannot append into, overwrite, or delete p1's deck cards.
        assertThat(container.studyRepository.saveCustomCard(p2.id, deckB.id, "intruder", "no")).isEqualTo(0L)
        assertThat(
            container.studyRepository.saveCustomCard(p2.id, deckB.id, "hijack", "no", id = customB)
        ).isEqualTo(0L)
        container.studyRepository.deleteCustomCard(p2.id, customB)
        assertThat(db.studyDao().getCustomCard(customB)!!.frontText).isEqualTo("serendipity")
        container.studyRepository.deleteDeck(p2.id, deckB.id)
        assertThat(container.studyRepository.observeCustomCards(p1.id, deckB.id).first()).hasSize(2)
        container.studyRepository.deleteDeck(p1.id, deckA.id)
        assertThat(container.studyRepository.observeDecks(p1.id).first().map { it.id }).containsExactly(deckB.id)
        assertThat(container.studyRepository.observeCustomCards(p1.id, deckA.id).first()).isEmpty()

        // Rating a dictionary-linked deck card must advance custom_flashcards (not only vocab_progress).
        val linkedItem = deckBQueue.first { it.customCardId == linked1 }
        container.studyRepository.reviewCard(p1.id, linkedItem, SrsRating.GOOD)
        val scheduled = db.studyDao().getCustomCard(linked1)!!
        assertThat(scheduled.srsState).isNotEqualTo("NEW")
        assertThat(scheduled.srsDueAt).isGreaterThan(RobolectricTestSupport.BASE_MILLIS)

        val afterReview = container.studyRepository.buildStudySession(
            p1.id, listOf(CefrLevel.A1), maxReviews = 40, maxNew = 0, deckId = deckB.id
        )
        assertThat(afterReview.map { it.key }).containsExactly("c_$customB")

        container.studyRepository.deleteCustomCard(p1.id, customB)
        assertThat(db.studyDao().getCustomCard(customB)).isNull()
    }
}
