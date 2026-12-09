@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.englishmaster.academy.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.englishmaster.academy.EnglishMasterApp
import com.englishmaster.academy.MainActivity
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

/**
 * End-to-end JVM/Robolectric regression for the reported crash:
 * fresh install -> onboarding -> double-tap "Start learning" -> Home dashboard + all top-level tabs,
 * asserting exactly one learner profile is created.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class MainActivityStartLearningTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun startLearningEntersDashboardAndEveryTopTabWithoutCrashing() {
        compose.mainClock.autoAdvance = false
        // Cold launch imports the 25 bundled shards into the real app database first (real wall-clock IO).
        compose.awaitMatcher(hasSetTextAction(), wallTimeoutMs = 120_000L, description = "onboarding name field")
        compose.onAllNodesWithText("Your name or nickname")[0].performTextInput("Selam")
        compose.pumpUi()

        repeat(3) {
            compose.onNodeWithText("Continue").assertIsDisplayed().performClick()
            compose.pumpUi()
        }

        compose.onNodeWithText("Start learning").assertIsDisplayed().performClick()
        // Rapid second tap before a frame runs must be ignored by OnboardingViewModel's saving guard.
        if (compose.onAllNodesWithText("Start learning").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()) {
            compose.onNodeWithText("Start learning").performClick()
        }

        compose.awaitMatcher(hasTestTag("home_root_list"), wallTimeoutMs = 45_000L, description = "Home dashboard")
        // Home animates its cards in (entrance + count-up + confetti); finish those before any waitForIdle() call.
        compose.settleMotion()
        compose.onNodeWithText("Hello, Selam!").assertIsDisplayed()
        compose.awaitDisplayedWithScroll("home_root_list", "home_continue_header")
        assertThat(compose.onAllNodesWithText("No active learner profile").fetchSemanticsNodes(atLeastOneRootRequired = false))
            .isEmpty()

        val app = ApplicationProvider.getApplicationContext<EnglishMasterApp>()
        compose.awaitCondition("single persisted Selam profile", wallTimeoutMs = 10_000L) {
            runBlocking { app.container.learnerRepository.getProfiles().count { it.displayName == "Selam" } == 1 }
        }

        for (route in listOf("learn", "skills", "practice", "more", "home")) {
            compose.onNodeWithTag("top_nav_$route").assertIsDisplayed().performClick()
            compose.pumpUi(stepMs = 150L, wallSleepMs = 120L)
            // Each tab animates its cards in; let that finish before the next idle-sensitive tap.
            compose.settleMotion()
        }
        compose.awaitMatcher(hasTestTag("home_root_list"), wallTimeoutMs = 30_000L, description = "Home after tab round-trip")
        compose.settleMotion()
        compose.onNodeWithText("Hello, Selam!").assertIsDisplayed()
        compose.awaitDisplayedWithScroll("home_root_list", "home_continue_header")
    }
}
