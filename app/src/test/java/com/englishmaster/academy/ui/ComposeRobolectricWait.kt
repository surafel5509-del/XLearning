package com.englishmaster.academy.ui

import android.os.Looper
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import org.robolectric.Shadows.shadowOf

/**
 * Robolectric's Compose test clock AND `SystemClock` are virtual under `@LooperMode(PAUSED)`: `waitUntil`,
 * `SystemClock.elapsedRealtime()` and `SystemClock.sleep()` burn virtual time without yielding to real IO threads.
 * Measure deadlines with `System.nanoTime()`, yield with `Thread.sleep`, and step frames in bounded increments
 * with `autoAdvance = false` so indeterminate progress indicators never keep `waitForIdle()` spinning forever.
 */
fun ComposeContentTestRule.pumpUi(stepMs: Long = 100L, wallSleepMs: Long = 40L) {
    mainClock.autoAdvance = false
    shadowOf(Looper.getMainLooper()).idle()
    // Never swallow frame/composition exceptions: surface the real crash immediately instead of timing out later.
    mainClock.advanceTimeBy(stepMs)
    shadowOf(Looper.getMainLooper()).idle()
    if (wallSleepMs > 0) Thread.sleep(wallSleepMs)
}

private fun wallNowMs(): Long = System.nanoTime() / 1_000_000L

private fun ComposeContentTestRule.semanticsDump(): String =
    runCatching { onRoot().printToString(maxDepth = 8).take(3_000) }
        .getOrElse { "semantics unavailable: ${it.message}" }

fun ComposeContentTestRule.awaitText(text: String, wallTimeoutMs: Long = 30_000L, substring: Boolean = false) {
    awaitMatcher(hasText(text, substring = substring), wallTimeoutMs, "text '$text'")
}

fun ComposeContentTestRule.awaitMatcher(
    matcher: SemanticsMatcher,
    wallTimeoutMs: Long = 30_000L,
    description: String = matcher.toString()
) {
    val start = wallNowMs()
    val deadline = start + wallTimeoutMs
    while (wallNowMs() < deadline) {
        try {
            pumpUi()
        } catch (t: Throwable) {
            throw AssertionError("Frame/composition failed while waiting for $description: ${t.message}", t)
        }
        val matches = runCatching { onAllNodes(matcher).fetchSemanticsNodes() }.getOrDefault(emptyList())
        if (matches.isNotEmpty()) return
    }
    throw AssertionError(
        "Timed out after ${wallNowMs() - start}ms (real wall clock) waiting for $description.\n" +
            "Semantics tree:\n${semanticsDump()}"
    )
}
