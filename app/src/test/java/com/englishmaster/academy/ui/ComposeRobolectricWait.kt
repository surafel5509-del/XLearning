package com.englishmaster.academy.ui

import android.os.Looper
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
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
    runCatching { onRoot().printToString(maxDepth = 8).take(2_500) }
        .getOrElse { "semantics unavailable: ${it.message}" }

private fun ComposeContentTestRule.visibleTextSummary(): String = runCatching {
    val texts = mutableListOf<String>()
    val nodes = onAllNodes(hasText("", substring = true), useUnmergedTree = true)
        .fetchSemanticsNodes(atLeastOneRootRequired = false)
    for (node in nodes) {
        val chunks = node.config.getOrNull(SemanticsProperties.Text) ?: continue
        for (chunk in chunks) {
            val trimmed = chunk.text.trim()
            if (trimmed.isNotEmpty() && trimmed !in texts) texts += trimmed
        }
    }
    if (texts.isEmpty()) "(none)" else texts.take(14).joinToString(" | ") { it.take(40) }
}.getOrElse { "(unavailable: ${it.message})" }

fun ComposeContentTestRule.awaitText(text: String, wallTimeoutMs: Long = 30_000L, substring: Boolean = false) {
    awaitMatcher(hasText(text, substring = substring), wallTimeoutMs, "text '$text'")
}

fun ComposeContentTestRule.awaitCondition(
    description: String,
    wallTimeoutMs: Long = 10_000L,
    condition: () -> Boolean
) {
    val start = wallNowMs()
    val deadline = start + wallTimeoutMs
    var lastError: String? = null
    while (wallNowMs() < deadline) {
        try {
            pumpUi()
        } catch (t: Throwable) {
            throw AssertionError("Frame/composition failed while waiting for $description: ${t.message}", t)
        }
        val ok = runCatching { condition() }.fold(onSuccess = { it }, onFailure = {
            lastError = it.message
            false
        })
        if (ok) return
    }
    throw AssertionError(
        "Timed out after ${wallNowMs() - start}ms (real wall clock) waiting for $description" +
            (lastError?.let { " (last check: $it)" } ?: "") +
            "; visible texts: ${visibleTextSummary()}"
    )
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
        val matches = runCatching {
            onAllNodes(matcher).fetchSemanticsNodes(atLeastOneRootRequired = false)
        }.getOrDefault(emptyList())
        if (matches.isNotEmpty()) return
    }
    throw AssertionError(
        "Timed out after ${wallNowMs() - start}ms (real wall clock) waiting for $description; " +
            "visible texts: ${visibleTextSummary()}\nSemantics tree:\n${semanticsDump()}"
    )
}
