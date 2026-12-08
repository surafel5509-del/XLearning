package com.englishmaster.academy.ui

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.core.app.ApplicationProvider
import com.englishmaster.academy.RobolectricTestSupport
import com.englishmaster.academy.core.common.AppResult
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.ThemeMode
import com.englishmaster.academy.domain.engine.illustrations.PictureConceptItem
import com.englishmaster.academy.domain.engine.illustrations.PictureQuizPlanner
import com.englishmaster.academy.ui.illustrations.IllustrationUiServices
import com.englishmaster.academy.ui.illustrations.LocalIllustrationServices
import com.englishmaster.academy.ui.pictures.PictureBrowseViewModel
import com.englishmaster.academy.ui.pictures.PictureCategoryScreen
import com.englishmaster.academy.ui.pictures.PictureQuizPhase
import com.englishmaster.academy.ui.pictures.PictureQuizScreen
import com.englishmaster.academy.ui.pictures.PictureQuizViewModel
import com.englishmaster.academy.ui.theme.AcademyTheme
import com.englishmaster.academy.ui.theme.AcademyUiConfig
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class PictureStudioWorkflowTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun eightRoundQuizLocksAnswersShowsFeedbackSheetPersistsXpAndOnlyBoundWordSrsThenIdles() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = RobolectricTestSupport.inMemoryDb(app)
        val container = RobolectricTestSupport.container(app, db)
        try {
            val profile = runBlocking {
                val imported = container.seedImporter.ensureImported()
                assertThat(imported).isInstanceOf(AppResult.Success::class.java)
                container.learnerRepository.createProfile("Picture Learner", CefrLevel.A1)
            }
            val xpBefore = runBlocking { container.learnerRepository.getProfile(profile.id)!!.totalXp }
            val vm = PictureQuizViewModel(container, "animals")
            compose.mainClock.autoAdvance = false
            compose.setContent {
                val services = IllustrationUiServices(container.illustrationCatalog, container.illustrationBitmaps)
                CompositionLocalProvider(LocalIllustrationServices provides services) {
                    AcademyTheme(themeMode = ThemeMode.LIGHT) {
                        PictureQuizScreen(
                            vm = vm,
                            onBack = {},
                            onExploreCategory = {}
                        )
                    }
                }
            }
            compose.awaitCondition("first picture round ready", wallTimeoutMs = 20_000L) {
                vm.state.value.phase == PictureQuizPhase.PLAYING && vm.state.value.round != null
            }

            data class Answered(val target: PictureConceptItem, val correct: Boolean)
            val answered = mutableListOf<Answered>()
            val totalRounds = vm.state.value.round!!.totalRounds
            assertThat(totalRounds).isEqualTo(PictureQuizPlanner.DEFAULT_ROUNDS)

            for (roundNo in 0 until totalRounds) {
                val round = vm.state.value.round ?: error("Missing round $roundNo")
                assertThat(round.roundIndex).isEqualTo(roundNo)
                assertThat(round.options).hasSize(4)
                val answerCorrectly = roundNo % 2 == 0
                val chosen = if (answerCorrectly) round.target
                    else round.options.first { it.concept != round.target.concept }

                compose.awaitMatcher(
                    hasTestTag("picture_choice_${chosen.concept}"),
                    wallTimeoutMs = 8_000L,
                    description = "choice ${chosen.concept} round $roundNo"
                )
                compose.onNodeWithTag("picture_choice_${chosen.concept}").assertIsDisplayed().performClick()
                // Second answer while revealed must be ignored by the ViewModel guard (UI cards also disable).
                val other = round.options.first { it.concept != chosen.concept }
                vm.choose(other)

                val expectedFeedbackTag = if (answerCorrectly) "feedback_correct" else "feedback_try_again"
                compose.awaitMatcher(hasTestTag(expectedFeedbackTag), wallTimeoutMs = 10_000L, description = expectedFeedbackTag)
                assertThat(vm.state.value.phase).isEqualTo(PictureQuizPhase.REVEALED)
                assertThat(vm.state.value.selectedConcept).isEqualTo(chosen.concept)
                assertThat(vm.state.value.results).hasSize(roundNo + 1)
                answered += Answered(round.target, answerCorrectly)

                // Let the modal feedback sheet finish its ~350ms slide-in before asserting viewport visibility.
                repeat(6) { compose.pumpUi(stepMs = 100L, wallSleepMs = 15L) }
                compose.onNodeWithTag("feedback_continue").assertIsDisplayed().performClick()
                if (roundNo + 1 < totalRounds) {
                    compose.awaitCondition("advanced past round $roundNo", wallTimeoutMs = 10_000L) {
                        val s = vm.state.value
                        s.phase == PictureQuizPhase.PLAYING && s.round?.roundIndex == roundNo + 1 && s.selectedConcept == null
                    }
                }
            }

            compose.awaitMatcher(hasTestTag("celebration_card"), wallTimeoutMs = 15_000L, description = "celebration card")
            compose.awaitCondition("session persisted", wallTimeoutMs = 10_000L) {
                vm.state.value.phase == PictureQuizPhase.FINISHED && !vm.state.value.saving && vm.state.value.summary != null
            }

            val expectedResults = answered.map { it.correct }
            val expectedScore = PictureQuizPlanner.scoreSession(expectedResults)
            val summary = vm.state.value.summary!!
            assertThat(summary.correct).isEqualTo(expectedScore.correct)
            assertThat(summary.total).isEqualTo(totalRounds)
            assertThat(summary.xpEarned).isEqualTo(expectedScore.xpEarned)

            println("[XL-STEP] all $totalRounds rounds answered & advanced; checking activity/XP")
            val activities = runBlocking { db.learnerDao().getAllActivities(profile.id) }
                .filter { it.activityType == "PICTURE_QUIZ" }
            assertThat(activities).hasSize(1)
            val log = activities.single()
            assertThat(log.correctCount).isEqualTo(expectedScore.correct)
            assertThat(log.totalCount).isEqualTo(totalRounds)
            assertThat(log.xpEarned).isEqualTo(expectedScore.xpEarned)

            val xpAfter = runBlocking { container.learnerRepository.getProfile(profile.id)!!.totalXp }
            assertThat(xpAfter >= xpBefore + expectedScore.xpEarned).isTrue()

            val boundTargets = answered.mapNotNull { a -> a.target.wordId?.let { it to a.correct } }.toMap()
            val srsRows = runBlocking { container.studyRepository.observeAllVocabProgress(profile.id).first() }
            println("[XL-STEP] activity, XP & ${srsRows.size} bound SRS rows verified")
            // Every tracked row corresponds to a sense-checked target; unbound concepts never invent a wordId.
            assertThat(srsRows.keys).isEqualTo(boundTargets.keys)
            boundTargets.forEach { (wid, wasCorrect) ->
                val vp = srsRows.getValue(wid)
                assertThat(vp.timesSeen >= 1).isTrue()
                if (wasCorrect) assertThat(vp.timesCorrect >= 1).isTrue() else assertThat(vp.timesWrong >= 1).isTrue()
            }

            // Celebration animation is finite (850ms): after ~1.5s of frames Compose idles cleanly.
            repeat(16) { compose.pumpUi(stepMs = 100L, wallSleepMs = 15L) }
            compose.runOnIdle {
                assertThat(vm.state.value.phase).isEqualTo(PictureQuizPhase.FINISHED)
            }

            compose.awaitDisplayedWithScroll("picture_result_root", "picture_play_again")
            val playAgainNode = compose.onNodeWithTag("picture_play_again").fetchSemanticsNode()
            val beforeClick = vm.state.value
            println(
                "[XL-STEP] play_again displayed: bounds=${playAgainNode.boundsInRoot} " +
                    "hasOnClick=${playAgainNode.config.contains(SemanticsActions.OnClick)} " +
                    "before=(phase=${beforeClick.phase}, session=${beforeClick.sessionNumber}, " +
                    "saving=${beforeClick.saving}, advancing=${vm.isAdvancing})"
            )
            compose.onNodeWithTag("picture_play_again").assertHasClickAction().performClick()
            compose.awaitCondition(
                "replay resets round state (after click: phase=${vm.state.value.phase}, " +
                    "session=${vm.state.value.sessionNumber}, results=${vm.state.value.results.size}, " +
                    "saving=${vm.state.value.saving}, advancing=${vm.isAdvancing})",
                wallTimeoutMs = 10_000L
            ) {
                val s = vm.state.value
                s.phase == PictureQuizPhase.PLAYING && s.sessionNumber == 2 && s.results.isEmpty() && s.round?.roundIndex == 0
            }
            println("[XL-STEP] play_again replay verified (session 2)")
        } finally {
            compose.runOnIdle { }
            container.shutdown()
            db.close()
        }
    }

    @Test
    fun alphabetCategoryOrdersPrimariesAToZAndShowsXAsFinalSoundInBox() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = RobolectricTestSupport.inMemoryDb(app)
        val container = RobolectricTestSupport.container(app, db)
        try {
            val vm = PictureBrowseViewModel(container)
            compose.mainClock.autoAdvance = false
            compose.setContent {
                val services = IllustrationUiServices(container.illustrationCatalog, container.illustrationBitmaps)
                CompositionLocalProvider(LocalIllustrationServices provides services) {
                    AcademyTheme(
                        themeMode = ThemeMode.LIGHT,
                        uiConfig = AcademyUiConfig(reduceMotion = true)
                    ) {
                        PictureCategoryScreen(
                            categoryKey = "abcd",
                            vm = vm,
                            onBack = {},
                            onPlay = {},
                            onOpenWord = {}
                        )
                    }
                }
            }
            compose.awaitMatcher(hasTestTag("picture_item_ill_022_letter_a"), wallTimeoutMs = 15_000L, description = "primary letter A tile")
            compose.awaitCondition("A-Z primaries ordered", wallTimeoutMs = 10_000L) {
                val primaries = vm.state.value.catalog.category("abcd").filter { it.primaryForConcept && it.conceptOrder != null }
                primaries.map { it.choiceLabel } == ('A'..'Z').map { it.toString() }
            }

            // Single-shot LazyList ScrollToIndex + bounded waits: performScrollToNode polls for lazy children
            // across frames and can spin indefinitely under autoAdvance=false + Robolectric NATIVE graphics.
            val gallery = vm.state.value.catalog.category("abcd")
            val xGridRow = gallery.indexOfFirst { it.id == "ill_036_letter_x" }.coerceAtLeast(0) / 3
            val leadingRows = 2 // play-category CTA + alphabet coach note
            compose.onNodeWithTag("picture_category_root").performScrollToIndex(leadingRows + xGridRow)
            compose.awaitMatcher(
                hasTestTag("picture_item_ill_036_letter_x"),
                wallTimeoutMs = 8_000L,
                description = "letter X tile after ScrollToIndex(${leadingRows + xGridRow})"
            )
            repeat(3) { compose.pumpUi(stepMs = 100L, wallSleepMs = 15L) }
            compose.onNodeWithTag("picture_item_ill_036_letter_x").assertIsDisplayed().performClick()
            compose.awaitText("X is the last sound in box", wallTimeoutMs = 10_000L, substring = true)
            compose.awaitMatcher(hasTestTag("picture_detail_listen"), wallTimeoutMs = 8_000L, description = "detail listen button")
            repeat(6) { compose.pumpUi(stepMs = 100L, wallSleepMs = 15L) }
            compose.onNodeWithTag("picture_detail_listen").assertIsDisplayed()
            compose.runOnIdle { }
        } finally {
            compose.runOnIdle { }
            container.shutdown()
            db.close()
        }
    }
}
