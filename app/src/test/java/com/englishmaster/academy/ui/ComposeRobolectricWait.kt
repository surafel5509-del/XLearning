package com.englishmaster.academy.ui

import android.os.Looper
import android.os.SystemClock
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import org.robolectric.Shadows.shadowOf

/**
 * Robolectric's Compose test clock is virtual: `waitUntil` can burn 30,000 virtual ms in a few real ms while
 * Room/DataStore work is still running on real IO executors. Poll against wall-clock elapsed time while pumping
 * both the paused main looper and the Compose clock, and include a semantics dump if the deadline expires.
 */
fun ComposeContentTestRule.pumpUi(stepMs: Long = 100L, wallSleepMs: Long = 40L) {
    // Bounded frame stepping only: waitForIdle() is unbounded under Robolectric when indeterminate progress
    // indicators animate or window-inset traversals keep Choreographer busy.
    mainClock.autoAdvance = false
    shadowOf(Looper.getMainLooper()).idle()
    runCatching { mainClock.advanceTimeBy(stepMs) }
    shadowOf(Looper.getMainLooper()).idle()
    if (wallSleepMs > 0) SystemClock.sleep(wallSleepMs)
}

fun ComposeContentTestRule.awaitText(text: String, wallTimeoutMs: Long = 30_000L, substring: Boolean = false) {
    awaitMatcher(hasText(text, substring = substring), wallTimeoutMs, "text '$text'")
}

fun ComposeContentTestRule.awaitMatcher(
    matcher: SemanticsMatcher,
    wallTimeoutMs: Long = 30_000L,
    description: String = matcher.toString()
) {
    val deadline = SystemClock.elapsedRealtime() + wallTimeoutMs
    while (SystemClock.elapsedRealtime() < deadline) {
        pumpUi()
        val matches = runCatching { onAllNodes(matcher).fetchSemanticsNodes() }.getOrDefault(emptyList())
        if (matches.isNotEmpty()) return
    }
    val tree = runCatching { onRoot().printToString(maxDepth = 8).take(4_000) }
        .getOrElse { "semantics unavailable: ${it.message}" }
    throw AssertionError("Timed out after ${wallTimeoutMs}ms (wall clock) waiting for $description.\nSemantics tree:\n$tree")
}
