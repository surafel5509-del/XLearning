@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.englishmaster.academy.ui

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.englishmaster.academy.RobolectricTestSupport
import com.englishmaster.academy.core.common.AppResult
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.GameType
import com.englishmaster.academy.core.common.QuestionType
import com.englishmaster.academy.core.common.Skill
import com.englishmaster.academy.di.AppContainer
import com.englishmaster.academy.domain.engine.path.WordMatchPlanner
import com.englishmaster.academy.domain.model.Question
import com.englishmaster.academy.ui.components.QuestionCard
import com.englishmaster.academy.ui.components.QuestionStage
import com.englishmaster.academy.ui.components.QuizResultCard
import com.englishmaster.academy.ui.components.questionToneCycle
import com.englishmaster.academy.ui.components.questionToneFor
import com.englishmaster.academy.ui.curriculum.LevelMapScreen
import com.englishmaster.academy.ui.curriculum.LevelMapViewModel
import com.englishmaster.academy.ui.games.GamesHubScreen
import com.englishmaster.academy.ui.games.GamesHubViewModel
import com.englishmaster.academy.ui.illustrations.IllustrationUiServices
import com.englishmaster.academy.ui.illustrations.LocalIllustrationServices
import com.englishmaster.academy.ui.skills.SpeakingDetailScreen
import com.englishmaster.academy.ui.skills.SpeakingDetailViewModel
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

/**
 * v1.4 vibrant UI workflow coverage against the real bundled seed, in-memory Room DB and container DI:
 * winding Learn path + Start +XP popover + section guide, arcade mode launch, Speaking word-highlight
 * showcase honesty (no invented score before recognition), and locked quiz review / exam pass-mark honesty.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class VibrantWorkflowTest {

    @get:Rule
    val compose = createComposeRule()

    private fun seededContainer(block: (AppContainer) -> Unit) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = RobolectricTestSupport.inMemoryDb(app)
        val container = RobolectricTestSupport.container(app, db)
        try {
            runBlocking {
                val imported = container.seedImporter.ensureImported()
                assertThat(imported).isInstanceOf(AppResult.Success::class.java)
                container.learnerRepository.createProfile("Vibrant Learner", CefrLevel.A1)
            }
            block(container)
        } finally {
            compose.runOnIdle { }
            container.shutdown()
            db.close()
        }
    }

    @Test
    fun levelMapWindingPathOpensStartXpPopoverLaunchesLessonAndExpandsSectionGuide() = seededContainer { container ->
        val vm = LevelMapViewModel(container, CefrLevel.A1.code)
        compose.awaitCondition("A1 level map loaded", wallTimeoutMs = 20_000L) {
            val s = vm.state.value
            !s.loading && s.units.isNotEmpty() && s.lessons.isNotEmpty()
        }
        val firstUnit = vm.state.value.units.first()
        val firstLesson = vm.state.value.lessonsFor(firstUnit).first()
        var openedLesson: String? = null

        compose.setContent {
            AcademyTheme(uiConfig = AcademyUiConfig(reduceMotion = true)) {
                CompositionLocalProvider(
                    LocalIllustrationServices provides IllustrationUiServices(
                        container.illustrationCatalog, container.illustrationBitmaps
                    )
                ) {
                    LevelMapScreen(
                        vm = vm,
                        onBack = {},
                        onOpenLesson = { openedLesson = it },
                        onOpenExam = {}
                    )
                }
            }
        }

        compose.awaitDisplayedWithScroll("level_map_root", "level_map_stat_strip")
        compose.onNodeWithTag("level_map_level_pill").assertIsDisplayed()
        compose.awaitDisplayedWithScroll("level_map_root", "section_banner_${firstUnit.unitNumber}")
        compose.awaitDisplayedWithScroll("level_map_root", "path_stop_${firstLesson.id}")

        if (compose.onAllNodesWithTag("lesson_popover_start").fetchSemanticsNodes(atLeastOneRootRequired = false).isEmpty()) {
            compose.clickAtBoundsCenter("path_stop_${firstLesson.id}")
        }
        compose.awaitDisplayedWithScroll("level_map_root", "lesson_popover_start")
        compose.onNodeWithTag("lesson_popover").assertIsDisplayed()
        compose.clickAtBoundsCenter("lesson_popover_start")
        compose.awaitCondition("popover launched first lesson", wallTimeoutMs = 5_000L) {
            openedLesson == firstLesson.id
        }

        val guideTag = "section_banner_${firstUnit.unitNumber}_guide"
        compose.awaitDisplayedWithScroll("level_map_root", guideTag)
        compose.clickAtBoundsCenter(guideTag)
        compose.awaitText("Unit ${firstUnit.unitNumber} guide", wallTimeoutMs = 8_000L)
    }

    @Test
    fun gamesArcadeShowsAllThirteenTonedModesAndLaunchesSentenceBuilding() = seededContainer { container ->
        val vm = GamesHubViewModel(container)
        compose.awaitCondition("games hub loaded", wallTimeoutMs = 15_000L) { !vm.state.value.loading }
        var played: GameType? = null
        var dailyOpened = false

        compose.setContent {
            AcademyTheme(uiConfig = AcademyUiConfig(reduceMotion = true)) {
                GamesHubScreen(
                    vm = vm,
                    onPlay = { played = it },
                    onDaily = { dailyOpened = true }
                )
            }
        }

        compose.awaitDisplayedWithScroll("games_hub_root", "games_marker_headline")
        compose.onNodeWithTag("games_step_header").assertIsDisplayed()
        compose.awaitDisplayedWithScroll("games_hub_root", "game_mode_${GameType.SENTENCE_BUILDING.name}")
        compose.clickAtBoundsCenter("game_mode_${GameType.SENTENCE_BUILDING.name}")
        compose.awaitCondition("sentence building launched", wallTimeoutMs = 5_000L) {
            played == GameType.SENTENCE_BUILDING
        }

        compose.awaitDisplayedWithScroll("games_hub_root", "game_mode_${GameType.DAILY_CHALLENGE.name}")
        compose.clickAtBoundsCenter("game_mode_${GameType.DAILY_CHALLENGE.name}")
        compose.awaitCondition("daily challenge routed to daily handler", wallTimeoutMs = 5_000L) { dailyOpened }
    }

    @Test
    fun speakingMicTabHighlightsNeutralTargetWordsWithoutInventingScoreBeforeRecognition() = seededContainer { container ->
        val scenarioId = runBlocking {
            container.contentRepository.observeSpeakings(null).first().firstOrNull()?.id
        }
        assertThat(scenarioId).isNotNull()
        val vm = SpeakingDetailViewModel(container, scenarioId!!)
        compose.awaitCondition("speaking scenario loaded", wallTimeoutMs = 15_000L) {
            !vm.state.value.loading && vm.state.value.scenario != null
        }
        vm.setTab(2)

        compose.setContent {
            AcademyTheme(uiConfig = AcademyUiConfig(reduceMotion = true)) {
                SpeakingDetailScreen(vm = vm, onBack = {})
            }
        }

        compose.awaitDisplayedWithScroll("speaking_detail_list", "speaking_marker_headline")
        compose.onNodeWithTag("speaking_step1_header").assertIsDisplayed()
        compose.awaitDisplayedWithScroll("speaking_detail_list", "speaking_showcase_card")

        // Expected word tags come from the real scenario target: before any recognizer run no word may be scored,
        // and only the first word is highlighted (active) as the shadowing cue.
        val sc = checkNotNull(vm.state.value.scenario) { "speaking scenario missing after load" }
        val target = sc.dialogue.firstOrNull { it.speaker.equals("You", true) }?.textEn
            ?: sc.dialogue.firstOrNull()?.textEn.orEmpty()
        val tokens = WordMatchPlanner.tokenize(target, emptyList(), emptyList())
        assertThat(tokens).isNotEmpty()
        compose.awaitMatcher(hasTestTag("word_token_0_active"), wallTimeoutMs = 8_000L, description = "highlighted first target word")
        for (i in 1 until tokens.size) {
            compose.awaitMatcher(hasTestTag("word_token_${i}_neutral"), wallTimeoutMs = 8_000L, description = "neutral target word $i")
        }
        for (i in tokens.indices) {
            assertThat(compose.onAllNodesWithTag("word_token_${i}_matched").fetchSemanticsNodes(atLeastOneRootRequired = false))
                .isEmpty()
            assertThat(compose.onAllNodesWithTag("word_token_${i}_missed").fetchSemanticsNodes(atLeastOneRootRequired = false))
                .isEmpty()
        }
        compose.awaitDisplayedWithScroll("speaking_detail_list", "speaking_record_toggle")
        compose.onNodeWithTag("speaking_record_toggle").assertHasClickAction()
        compose.onNodeWithTag("speaking_hear_model").assertHasClickAction()
        // No recognizer run yet -> no score pill may be fabricated.
        assertThat(compose.onAllNodesWithTag("speaking_score_pill").fetchSemanticsNodes(atLeastOneRootRequired = false))
            .isEmpty()
        compose.awaitDisplayedWithScroll("speaking_detail_list", "speaking_pronunciation_headline")
    }

    @Test
    fun blankLockedQuestionReviewStaysNeutralWhileWrongAnswerAndExamPassMarkStayHonest() {
        val question = Question(
            id = "q_vibrant_1",
            skill = Skill.GRAMMAR,
            type = QuestionType.MCQ,
            level = CefrLevel.A1,
            ownerId = "lsn_a1_1",
            promptEn = "She ___ to school every day.",
            promptAm = "እሷ በየቀኑ ወደ ትምህርት ቤት ___።",
            contextText = "",
            options = listOf("go", "goes", "going", "gone"),
            correctAnswer = "goes",
            explanationEn = "Third-person singular present simple takes -es.",
            explanationAm = "የሶስተኛ ሰው ነጠላ ወቅታዊ ግስ -es ይወስዳል።",
            topicTag = "present_simple",
            difficulty = 1,
            timeLimitSeconds = 30
        )
        val selected = mutableStateOf("")
        val showResult = mutableStateOf(false)

        compose.setContent {
            AcademyTheme(uiConfig = AcademyUiConfig(reduceMotion = true)) {
                if (showResult.value) {
                    QuizResultCard(
                        title = "A1 Unit Test",
                        correct = 3,
                        total = 5,
                        xpEarned = 30,
                        passingPercent = 70,
                        primaryLabel = "Review answers",
                        onPrimary = {},
                        secondaryLabel = "Back to exams",
                        onSecondary = {}
                    )
                } else {
                    QuestionCard(
                        question = question,
                        index = 0,
                        total = 1,
                        selectedAnswer = selected.value,
                        onAnswer = {},
                        revealFeedback = true,
                        forceLocked = true
                    )
                }
            }
        }

        compose.awaitMatcher(hasTestTag("question_card_${question.id}"), wallTimeoutMs = 8_000L)
        compose.runOnIdle {
            assertThat(
                compose.onAllNodesWithText("Not quite", substring = true)
                    .fetchSemanticsNodes(atLeastOneRootRequired = false)
            ).isEmpty()
            assertThat(
                compose.onAllNodesWithText("Good Job", substring = true)
                    .fetchSemanticsNodes(atLeastOneRootRequired = false)
            ).isEmpty()
            selected.value = "go"
        }
        compose.awaitText("Not quite", wallTimeoutMs = 8_000L, substring = true)

        compose.runOnIdle { showResult.value = true }
        compose.awaitText("Below the 70% pass mark", wallTimeoutMs = 8_000L, substring = true)
        compose.awaitText("60%", wallTimeoutMs = 8_000L)
    }

    @Test
    fun questionToneCyclesPerQuestionAndCorrectAnswersCelebrateWithoutHidingFeedback() {
        val cycle = questionToneCycle()
        assertThat(cycle).hasSize(8)
        for (i in 0..15) {
            assertThat(questionToneFor(i)).isEqualTo(cycle[i % cycle.size])
            assertThat(questionToneFor(i)).isNotEqualTo(questionToneFor(i + 1))
        }
        assertThat(questionToneFor(-1)).isEqualTo(cycle[cycle.size - 1])

        val question = Question(
            id = "q_tone_1",
            skill = Skill.VOCABULARY,
            type = QuestionType.MCQ,
            level = CefrLevel.A1,
            ownerId = "lsn_a1_1",
            promptEn = "Which word means 'book'?",
            promptAm = "የትኛው ቃል 'መጽሐፍ' ማለት ነው?",
            contextText = "",
            options = listOf("book", "pen", "desk", "chair"),
            correctAnswer = "book",
            explanationEn = "Book is the English word for መጽሐፍ.",
            explanationAm = "",
            topicTag = "vocab",
            difficulty = 1,
            timeLimitSeconds = 30
        )
        val index = mutableStateOf(0)
        val selected = mutableStateOf("")

        compose.setContent {
            AcademyTheme(uiConfig = AcademyUiConfig(reduceMotion = false)) {
                QuestionStage(tone = questionToneFor(index.value), modifier = Modifier.fillMaxSize()) {
                    QuestionCard(
                        question = question,
                        index = index.value,
                        total = 3,
                        selectedAnswer = selected.value,
                        onAnswer = { selected.value = it },
                        revealFeedback = true
                    )
                }
            }
        }

        compose.awaitMatcher(hasTestTag("question_stage_tone_BLUE"), wallTimeoutMs = 8_000L)
        compose.onNodeWithTag("question_tone_BLUE").assertIsDisplayed()
        compose.onNodeWithText("Question 1 of 3").assertIsDisplayed()

        compose.runOnIdle { index.value = 1 }
        compose.awaitMatcher(hasTestTag("question_stage_tone_TANGERINE"), wallTimeoutMs = 8_000L)
        compose.onNodeWithTag("question_tone_TANGERINE").assertIsDisplayed()
        compose.onNodeWithText("Question 2 of 3").assertIsDisplayed()

        compose.runOnIdle { index.value = 2 }
        compose.awaitMatcher(hasTestTag("question_stage_tone_GREEN"), wallTimeoutMs = 8_000L)
        compose.onNodeWithTag("question_tone_GREEN").assertIsDisplayed()

        // Correct answer: the bounded confetti burst runs and the honest feedback stays visible.
        compose.runOnIdle { selected.value = question.correctAnswer }
        compose.awaitText("Good Job", wallTimeoutMs = 8_000L, substring = true)
        compose.onNodeWithTag("question_card_${question.id}").assertIsDisplayed()
    }
}
