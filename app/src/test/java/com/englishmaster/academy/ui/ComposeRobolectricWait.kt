package com.englishmaster.academy.ui

import android.os.Looper
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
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

/**
 * Wall-bounded alternative to `performScrollTo()` / `performScrollToNode()` for screens tested with
 * `mainClock.autoAdvance = false` under Robolectric NATIVE graphics. Compose's built-in scroll-to loops poll
 * viewport visibility without advancing the test frame clock and can park the main thread indefinitely when
 * the target sits below the fold. Each step here dispatches one synchronous `ScrollBy` delta, pumps real
 * frames for measure/layout (and lazy composition), and re-checks visibility with a hard step + wall cap.
 */
fun ComposeContentTestRule.awaitDisplayedWithScroll(
    rootTag: String,
    targetTag: String,
    stepPx: Float = 680f,
    maxSteps: Int = 16,
    wallTimeoutMs: Long = 12_000L
) {
    val deadline = wallNowMs() + wallTimeoutMs
    var lastFailure: String? = null
    // On a Column(verticalScroll).padding().testTag(rootTag) chain, ScrollBy lives on the inner scroll node,
    // not the tagged outer node; LazyColumn(modifier = ...testTag(rootTag)) owns it directly. Support both.
    val scrollOwner = SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy) and
        (hasTestTag(rootTag) or hasAnyAncestor(hasTestTag(rootTag)))
    for (step in 0..maxSteps) {
        if (wallNowMs() >= deadline) break
        pumpUi(stepMs = 100L, wallSleepMs = 20L)
        val composed = runCatching {
            onAllNodesWithTag(targetTag).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }.getOrDefault(false)
        val owners = runCatching {
            onAllNodes(scrollOwner, useUnmergedTree = true).fetchSemanticsNodes(atLeastOneRootRequired = false)
        }.getOrDefault(emptyList())
        val viewportBounds = owners.firstOrNull()?.boundsInRoot
            ?: runCatching { onNodeWithTag(rootTag).fetchSemanticsNode().boundsInRoot }.getOrNull()
        var delta = if (step % 2 == 0) stepPx else -stepPx
        if (composed) {
            val shown = runCatching { onNodeWithTag(targetTag).assertIsDisplayed() }
            if (shown.isSuccess) return
            lastFailure = shown.exceptionOrNull()?.message?.lineSequence()?.firstOrNull()
            // For already-composed nodes, scroll toward the target whether it sits below OR above the viewport
            // (e.g. returning from palette_CRIMSON_ROSE back up to theme_mode_LIGHT in Settings).
            val targetBounds = runCatching { onNodeWithTag(targetTag).fetchSemanticsNode().boundsInRoot }.getOrNull()
            if (targetBounds != null && viewportBounds != null && viewportBounds.height > 0f) {
                delta = when {
                    targetBounds.bottom <= viewportBounds.top + 2f -> -stepPx
                    targetBounds.top >= viewportBounds.bottom - 2f -> stepPx
                    else -> if (targetBounds.center.y < viewportBounds.center.y) -stepPx else stepPx
                }
            }
        }
        if (owners.isEmpty()) {
            lastFailure = "no SemanticsActions.ScrollBy node at or beneath '$rootTag'"
            continue
        }
        runCatching {
            onAllNodes(scrollOwner, useUnmergedTree = true)[0]
                .performSemanticsAction(SemanticsActions.ScrollBy) { scroll -> scroll(0f, delta) }
        }.onFailure { t ->
            lastFailure = "ScrollBy under '$rootTag' failed: ${t.message?.lineSequence()?.firstOrNull()}"
        }
    }
    throw AssertionError(
        "Could not bring '$targetTag' into view inside '$rootTag' within $maxSteps steps / ${wallTimeoutMs}ms" +
            (lastFailure?.let { " ($it)" } ?: "") + "; visible texts: ${visibleTextSummary()}"
    )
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
