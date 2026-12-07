@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.englishmaster.academy.ui

import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.englishmaster.academy.MainActivity
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

/**
 * End-to-end JVM/Robolectric regression for the reported crash:
 * fresh install -> onboarding -> tap "Start learning" -> Home dashboard + all top-level tabs.
 *
 * Guards against NavBackStackEntry ViewModel creation crashes (AppContainer DI), dashboard composition
 * crashes, and bottom-navigation crashes that repository-only tests cannot see.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class MainActivityStartLearningTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun pump() {
        shadowOf(Looper.getMainLooper()).idle()
        compose.mainClock.advanceTimeBy(300)
        compose.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun startLearningEntersDashboardAndEveryTopTabWithoutCrashing() {
        // Cold launch imports the 25 bundled shards into the app database first.
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), timeoutMillis = 120_000)
        pump()
        compose.onAllNodesWithText("Your name or nickname")[0].performTextInput("Selam")
        pump()

        repeat(3) {
            compose.onNodeWithText("Continue").assertIsDisplayed().performClick()
            pump()
        }

        compose.onNodeWithText("Start learning").assertIsDisplayed().performClick()
        compose.waitUntil(timeoutMillis = 30_000) {
            shadowOf(Looper.getMainLooper()).idle()
            compose.onAllNodesWithText("Continue learning").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("No active learner profile").fetchSemanticsNodes().isNotEmpty()
        }
        pump()

        compose.onNodeWithText("Hello, Selam!").assertIsDisplayed()
        compose.onNodeWithText("Continue learning").assertIsDisplayed()
        assertThat(
            compose.onAllNodesWithText("No active learner profile").fetchSemanticsNodes()
        ).isEmpty()

        for (tab in listOf("Learn", "Skills", "Practice", "More", "Home")) {
            compose.onNodeWithText(tab).assertIsDisplayed().performClick()
            pump()
        }
        compose.onNodeWithText("Continue learning").assertIsDisplayed()
    }
}
