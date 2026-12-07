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
        assertThat(imported).isInstanceOf(AppResult.Success::class.java)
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

        // Dashboard + planner generate a plan for the new profile.
        val dash = container.analyticsRepository.loadDashboard(profile)
        assertThat(dash.studyPlan).isNotNull()
        assertThat(dash.profile.id).isEqualTo(profile.id)

        // Re-import (force) keeps vocabulary FTS contentId == vocabulary.id after clear + reinsert.
        val forced = container.seedImporter.ensureImported(force = true)
        assertThat(forced).isInstanceOf(AppResult.Success::class.java)
        val coffee = container.vocabularyRepository.searchWords("coffee", limit = 3).firstOrNull()
        assertThat(coffee).isNotNull()
        assertThat(SeedImporter.MANIFEST_PACK).isNotEmpty()
    }
}
