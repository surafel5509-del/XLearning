@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.englishmaster.academy.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.englishmaster.academy.MainActivity
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

/**
 * End-to-end JVM/Robolectric regression for the reported crash:
 * fresh install -> onboarding -> tap "Start learning" -> Home dashboard + all top-level tabs.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class MainActivityStartLearningTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test(timeout = 240_000L)
    fun startLearningEntersDashboardAndEveryTopTabWithoutCrashing() {
        compose.mainClock.autoAdvance = false
        // Cold launch imports the 25 bundled shards into the real app database first (wall-clock IO).
        compose.awaitMatcher(hasSetTextAction(), wallTimeoutMs = 120_000L, description = "onboarding name field")
        compose.onAllNodesWithText("Your name or nickname")[0].performTextInput("Selam")
        compose.pumpUi()

        repeat(3) {
            compose.onNodeWithText("Continue").assertIsDisplayed().performClick()
            compose.pumpUi()
        }

        compose.onNodeWithText("Start learning").assertIsDisplayed().performClick()
        compose.awaitText("Continue learning", wallTimeoutMs = 45_000L)

        compose.onNodeWithText("Hello, Selam!").assertIsDisplayed()
        compose.onNodeWithText("Continue learning").assertIsDisplayed()
        assertThat(compose.onAllNodesWithText("No active learner profile").fetchSemanticsNodes()).isEmpty()

        for (route in listOf("learn", "skills", "practice", "more", "home")) {
            compose.onNodeWithTag("top_nav_$route").assertIsDisplayed().performClick()
            compose.pumpUi(stepMs = 150L, wallSleepMs = 120L)
        }
        compose.awaitText("Continue learning", wallTimeoutMs = 30_000L)
        compose.onNodeWithText("Continue learning").assertIsDisplayed()
    }
}
