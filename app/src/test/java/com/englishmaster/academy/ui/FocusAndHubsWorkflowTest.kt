@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.englishmaster.academy.ui

import android.app.Application
import android.os.Looper
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.englishmaster.academy.RobolectricTestSupport
import com.englishmaster.academy.core.common.AppResult
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.ui.entry.AppEntryState
import com.englishmaster.academy.ui.home.FocusSessionViewModel
import com.englishmaster.academy.ui.navigation.AcademyAppShell
import com.englishmaster.academy.ui.theme.AcademyTheme
import com.google.common.truth.Truth.assertThat
import java.time.Duration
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
 * End-to-end compact-phone workflow over the real bundled seed, real Room DB and real container DI:
 * (a) off-main rapid double invocation proves FocusSessionViewModel's in-flight guard writes exactly once;
 * (b) Home → Focus Session (UI completion, pause, skip) → back to Home → Learn / Skills / Practice hubs
 *     → More → Focus Session deep link.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class FocusAndHubsWorkflowTest {

    @get:Rule
    val compose = createComposeRule()

    private fun pumpMain(stepMs: Long = 100L) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(stepMs))
        Thread.sleep(25L)
    }

    private fun awaitWall(description: String, timeoutMs: Long = 15_000L, condition: () -> Boolean) {
        val deadline = System.nanoTime() / 1_000_000L + timeoutMs
        while (System.nanoTime() / 1_000_000L < deadline) {
            pumpMain()
            if (runCatching(condition).getOrDefault(false)) return
        }
        throw AssertionError("Timed out waiting for $description")
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    @Test
    fun focusSessionDoubleTapGuardAndModernHubsWorkAcrossRealShell() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = RobolectricTestSupport.inMemoryDb(app)
        val container = RobolectricTestSupport.container(app, db)
        try {
            val (entry, profileId, initialDone, totalTasks) = runBlocking {
                val imported = container.seedImporter.ensureImported()
                assertThat(imported).isInstanceOf(AppResult.Success::class.java)
                val profile = container.learnerRepository.createProfile("Focus Learner", CefrLevel.A1)
                val plan = container.analyticsRepository.getOrGeneratePlan(profile, null, emptyList())
                assertThat(plan).isNotNull()
                assertThat(plan!!.tasks.size).isAtLeast(2)
                val openCount = plan.tasks.count { !it.completed }
                assertThat(openCount).isAtLeast(2)
                val state = AppEntryState(
                    preferences = container.preferences.preferences.first(),
                    seed = (imported as AppResult.Success).data.copy(inProgress = false),
                    profiles = listOf(profile),
                    activeProfile = profile,
                    resolved = true
                )
                Quad(state, profile.id, plan.tasks.count { it.completed }, plan.tasks.size)
            }

            // (a) Off-main rapid double call: call 1 flips `updatingTask` synchronously before Main runs;
            // call 2 is rejected immediately, even with Unconfined test dispatchers.
            val guardVm = FocusSessionViewModel(container)
            awaitWall("guard VM initial plan load") {
                val s = guardVm.state.value
                !s.loading && s.currentTask != null
            }
            guardVm.completeCurrentAndAdvance()
            assertThat(guardVm.state.value.updatingTask).isTrue()
            guardVm.completeCurrentAndAdvance()
            awaitWall("single guarded completion persisted") {
                val s = guardVm.state.value
                val stored = runBlocking { container.learnerRepository.getStudyPlan(profileId) }
                !s.updatingTask && stored != null &&
                    stored.tasks.count { it.completed } == initialDone + 1 && stored.generatedBy == "MANUAL"
            }
            repeat(4) { pumpMain() }
            val guardedPlan = runBlocking { container.learnerRepository.getStudyPlan(profileId) }!!
            assertThat(guardedPlan.tasks.count { it.completed }).isEqualTo(initialDone + 1)
            assertThat(guardedPlan.tasks).hasSize(totalTasks)

            // (b) Full shell workflow on a compact phone viewport (bottom navigation).
            compose.setContent {
                AcademyTheme {
                    AcademyAppShell(
                        container = container,
                        entry = entry,
                        windowSizeClass = WindowSizeClass.calculateFromSize(DpSize(390.dp, 844.dp)),
                        openDailyPlanSignal = 0
                    )
                }
            }

            compose.awaitMatcher(hasTestTag("home_root_list"), wallTimeoutMs = 30_000L, description = "Home command center")
            compose.onNodeWithText("Hello, Focus Learner!").assertIsDisplayed()
            compose.awaitMatcher(hasTestTag("home_start_focus"), wallTimeoutMs = 15_000L, description = "Home Focus CTA")
            compose.onNodeWithTag("home_start_focus").assertIsDisplayed().performClick()

            compose.awaitMatcher(hasTestTag("focus_session_root"), wallTimeoutMs = 20_000L, description = "Focus Session runner")
            compose.awaitMatcher(hasTestTag("focus_complete_next"), wallTimeoutMs = 20_000L, description = "Focus complete CTA")
            compose.onNodeWithTag("focus_pause_toggle").assertIsDisplayed()
            compose.onNodeWithTag("focus_open_activity").assertIsDisplayed()
            compose.onNodeWithTag("focus_skip").assertIsDisplayed()

            val beforeUiClick = runBlocking { container.learnerRepository.getStudyPlan(profileId) }!!.tasks.count { it.completed }
            compose.onNodeWithTag("focus_complete_next").performClick()
            compose.awaitCondition("UI completion persisted", wallTimeoutMs = 10_000L) {
                val stored = runBlocking { container.learnerRepository.getStudyPlan(profileId) }
                stored != null && stored.tasks.count { it.completed } == beforeUiClick + 1
            }

            // Pause + skip keep the runner interactive without mutating completed counts again.
            compose.onNodeWithTag("focus_pause_toggle").performClick()
            compose.pumpUi(stepMs = 120L, wallSleepMs = 40L)
            compose.onNodeWithTag("focus_skip").performClick()
            compose.pumpUi(stepMs = 120L, wallSleepMs = 40L)
            val afterSkip = runBlocking { container.learnerRepository.getStudyPlan(profileId) }!!
            assertThat(afterSkip.tasks.count { it.completed }).isEqualTo(beforeUiClick + 1)

            // Back to Home (ON_RESUME refresh) and through every upgraded top-level hub.
            compose.onNodeWithContentDescription("Back").assertIsDisplayed().performClick()
            compose.awaitMatcher(hasTestTag("home_root_list"), wallTimeoutMs = 15_000L, description = "Home after Focus back")

            compose.onNodeWithTag("top_nav_learn").assertIsDisplayed().performClick()
            compose.awaitMatcher(hasText("Pre-A1 to C2 journey", substring = true), wallTimeoutMs = 15_000L, description = "Learn CEFR stepper")

            compose.onNodeWithTag("top_nav_skills").assertIsDisplayed().performClick()
            compose.awaitMatcher(hasText("Core skill studios", substring = true), wallTimeoutMs = 15_000L, description = "Skills studios")

            compose.onNodeWithTag("top_nav_practice").assertIsDisplayed().performClick()
            compose.awaitMatcher(hasText("Exam readiness", substring = true), wallTimeoutMs = 15_000L, description = "Practice exam readiness")

            // More → Guided Focus Session deep link opens the same runner.
            compose.onNodeWithTag("top_nav_more").assertIsDisplayed().performClick()
            compose.awaitText("Guided Focus Session", wallTimeoutMs = 15_000L)
            compose.onNodeWithText("Guided Focus Session").assertIsDisplayed().performClick()
            compose.awaitMatcher(hasTestTag("focus_session_root"), wallTimeoutMs = 15_000L, description = "Focus from More tools")
        } finally {
            compose.runOnIdle { }
            container.shutdown()
            db.close()
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
