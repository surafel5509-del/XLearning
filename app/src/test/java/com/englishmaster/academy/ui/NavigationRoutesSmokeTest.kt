package com.englishmaster.academy.ui

import android.app.Application
import android.os.Looper
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.englishmaster.academy.RobolectricTestSupport
import com.englishmaster.academy.core.common.AppResult
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.ContentTrack
import com.englishmaster.academy.core.common.GameType
import com.englishmaster.academy.core.common.PhraseKind
import com.englishmaster.academy.di.AppContainer
import com.englishmaster.academy.ui.entry.AppEntryState
import com.englishmaster.academy.ui.navigation.AcademyAppShell
import com.englishmaster.academy.ui.navigation.AcademyNavGraph
import com.englishmaster.academy.ui.navigation.Routes
import com.englishmaster.academy.ui.theme.AcademyTheme
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

/**
 * Mounts every registered destination with real ViewModels, real Room DAOs and the real bundled seed.
 * Any exception thrown during ViewModel creation or Compose composition fails the test with the route name.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class NavigationRoutesSmokeTest {

    @get:Rule
    val compose = createComposeRule()

    private fun pump() {
        compose.mainClock.autoAdvance = false
        repeat(3) { compose.pumpUi(stepMs = 200L, wallSleepMs = 30L) }
    }

    @Test
    fun everyTopLevelAndDetailRouteComposesWithRealSeedAndViewModels() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = RobolectricTestSupport.inMemoryDb(app)
        val container = RobolectricTestSupport.container(app, db)
        lateinit var nav: NavHostController
        try {
            val (entry, routes) = runBlocking {
                val imported = container.seedImporter.ensureImported()
                assertThat(imported).isInstanceOf(AppResult.Success::class.java)
                val profile = container.learnerRepository.createProfile(
                    displayName = "Route Tester", level = CefrLevel.A1
                )
                val lessonId = db.contentDao().getFirstLesson("A1")!!.id
                val wordId = db.lexiconDao().getRandomWords(listOf("A1"), 1).first().id
                val grammarId = db.skillContentDao().observeAllGrammarTopics().first().first().id
                val readingId = db.skillContentDao().observeReadingPassages(null, null).first().first().id
                val listeningId = db.skillContentDao().observeListeningTracks(null, null, null).first().first().id
                val speakingId = db.skillContentDao().observeSpeakingScenarios(null, null).first().first().id
                val examId = db.contentDao().getAllExams().first { !it.kind.equals("PLACEMENT", true) }.id
                val entryState = AppEntryState(
                    preferences = container.preferences.preferences.first(),
                    seed = (imported as AppResult.Success).data.copy(inProgress = false),
                    profiles = listOf(profile),
                    activeProfile = profile,
                    resolved = true
                )
                val targets = buildList<Pair<String, String>> {
                    add(Routes.HOME to Routes.HOME)
                    add(Routes.LEARN to Routes.LEARN)
                    add(Routes.SKILLS to Routes.SKILLS)
                    add(Routes.PRACTICE to Routes.PRACTICE)
                    add(Routes.MORE to Routes.MORE)
                    add(Routes.level("A1") to "level/{code}")
                    add(Routes.level("PRE_A1") to "level/{code}")
                    add(Routes.track(ContentTrack.BUSINESS) to "track/{track}")
                    add(Routes.lesson(lessonId) to "lesson/{id}")
                    add(Routes.PICTURES to Routes.PICTURES)
                    add(Routes.pictureCategory("abcd") to "pictures/{category}")
                    add(Routes.pictureCategory("numbers") to "pictures/{category}")
                    add(Routes.pictureQuiz("animals") to "picture_quiz?category={category}")
                    add(Routes.DICTIONARY to Routes.DICTIONARY)
                    add(Routes.word(wordId) to "word/{id}")
                    add(Routes.GRAMMAR to Routes.GRAMMAR)
                    add(Routes.grammarTopic(grammarId) to "grammar/{id}")
                    PhraseKind.entries.forEach { kind -> add(Routes.phrases(kind) to "phrases?kind={kind}") }
                    add(Routes.PRONUNCIATION to Routes.PRONUNCIATION)
                    add(Routes.READING to Routes.READING)
                    add(Routes.readingPassage(readingId) to "reading/{id}")
                    add(Routes.LISTENING to Routes.LISTENING)
                    add(Routes.listeningTrack(listeningId) to "listening/{id}")
                    add(Routes.SPEAKING to Routes.SPEAKING)
                    add(Routes.speakingScenario(speakingId) to "speaking/{id}")
                    add(Routes.writing() to "writing?taskId={taskId}")
                    add(Routes.TRANSLATOR to Routes.TRANSLATOR)
                    add(Routes.TUTOR to Routes.TUTOR)
                    add(Routes.EXAMS to Routes.EXAMS)
                    add(Routes.exam(examId) to "exam/{id}")
                    add(Routes.quiz("daily") to "quiz?mode={mode}&topic={topic}")
                    add(Routes.quiz("custom") to "quiz?mode={mode}&topic={topic}")
                    add(Routes.quiz("weakness") to "quiz?mode={mode}&topic={topic}")
                    add(Routes.placement(fromSettings = true) to "placement?fromSettings={fromSettings}")
                    add(Routes.GAMES to Routes.GAMES)
                    GameType.entries.forEach { game -> add(Routes.game(game) to "game/{type}") }
                    add(Routes.flashcards() to "flashcards?deckId={deckId}")
                    add(Routes.DECKS to Routes.DECKS)
                    listOf("mistakes", "words", "notes", "bookmarks").forEach { tab ->
                        add(Routes.notebook(tab) to "notebook?tab={tab}")
                    }
                    add(Routes.SEARCH to Routes.SEARCH)
                    add(Routes.FOCUS to Routes.FOCUS)
                    add(Routes.STATS to Routes.STATS)
                    add(Routes.ACHIEVEMENTS to Routes.ACHIEVEMENTS)
                    add(Routes.SETTINGS to Routes.SETTINGS)
                    add(Routes.PROFILES to Routes.PROFILES)
                    add(Routes.BACKUP to Routes.BACKUP)
                    add(Routes.ABOUT to Routes.ABOUT)
                }
                entryState to targets
            }

            compose.setContent {
                nav = rememberNavController()
                AcademyTheme {
                    AcademyNavGraph(
                        nav = nav, container = container, entry = entry, modifier = Modifier.fillMaxSize(),
                        navigateTop = { r -> nav.navigate(r) { launchSingleTop = true } },
                        open = { r -> nav.navigate(r) { launchSingleTop = true } },
                        back = { nav.popBackStack() },
                        openPlanTask = {}, openBookmark = {}, openSearchResult = {}, openTutorRef = {}
                    )
                }
            }
            pump()

            routes.forEach { (route, pattern) ->
                try {
                    compose.runOnIdle { nav.navigate(route) { launchSingleTop = true } }
                    pump()
                    compose.runOnIdle {
                        assertWithMessage("Current destination after navigating to $route")
                            .that(nav.currentDestination?.route).isEqualTo(pattern)
                    }
                } catch (t: Throwable) {
                    throw AssertionError("Route crashed during composition: $route (${t.message})", t)
                }
            }
        } finally {
            compose.runOnIdle { }
            container.shutdown()
            db.close()
        }
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    @Test
    fun wideWindowNavigationRailSwitchesTopDestinations() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = RobolectricTestSupport.inMemoryDb(app)
        val container = RobolectricTestSupport.container(app, db)
        try {
            val entry = runBlocking {
                val imported = container.seedImporter.ensureImported() as AppResult.Success
                val profile = container.learnerRepository.createProfile("Tablet Learner", CefrLevel.A1)
                AppEntryState(
                    preferences = container.preferences.preferences.first(),
                    seed = imported.data.copy(inProgress = false),
                    profiles = listOf(profile), activeProfile = profile, resolved = true
                )
            }
            compose.setContent {
                AcademyTheme {
                    AcademyAppShell(
                        container = container,
                        entry = entry,
                        windowSizeClass = WindowSizeClass.calculateFromSize(DpSize(960.dp, 720.dp)),
                        openDailyPlanSignal = 0
                    )
                }
            }
            compose.awaitMatcher(hasTestTag("home_root_list"), wallTimeoutMs = 30_000L, description = "wide Home dashboard")
            // Home animates its cards in; finish that before idle-sensitive assertions and use the bounded
            // scroll helper (performScrollToNode can park the main thread under autoAdvance = false).
            compose.settleMotion()
            compose.onNodeWithText("Hello, Tablet Learner!").assertIsDisplayed()
            compose.awaitDisplayedWithScroll("home_root_list", "home_continue_header")
            for (route in listOf("learn", "skills", "practice", "more", "home")) {
                compose.onNodeWithTag("top_nav_$route").assertIsDisplayed().performClick()
                compose.pumpUi(stepMs = 150L, wallSleepMs = 120L)
                compose.settleMotion()
            }
            compose.awaitMatcher(hasTestTag("home_root_list"), wallTimeoutMs = 30_000L, description = "wide Home after rail round-trip")
            compose.settleMotion()
            compose.onNodeWithText("Hello, Tablet Learner!").assertIsDisplayed()
            compose.awaitDisplayedWithScroll("home_root_list", "home_continue_header")
        } finally {
            container.shutdown()
            db.close()
        }
    }
}
