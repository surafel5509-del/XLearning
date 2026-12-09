package com.englishmaster.academy.ui

import android.os.Looper
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import kotlin.math.abs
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

/**
 * Steps the virtual clock until the semantics tree has been geometrically stable for [quietFrames] frames
 * (default 1.2 s) or [maxFrames] is reached, then returns. With `autoAdvance = false`, `waitForIdle()` — used by
 * `assertIsDisplayed()`, `performClick()`, `performScrollToNode()` and `runOnIdle()` — never returns while any
 * animation still awaits a frame, so the app's finite entrance / count-up / confetti animations have to be driven
 * to their end first. A late-arriving item (new node id) or an in-flight entrance (changing bounds) keeps the
 * loop going; an indeterminate progress indicator is not handled here because it animates forever.
 */
fun ComposeContentTestRule.settleMotion(maxFrames: Int = 80, stepMs: Long = 100L, quietFrames: Int = 12) {
    var quiet = 0
    var last = ""
    repeat(maxFrames) {
        pumpUi(stepMs = stepMs, wallSleepMs = 10L)
        val signature = runCatching { motionSignature() }.getOrDefault("")
        if (signature.isNotEmpty() && signature == last) {
            quiet++
            if (quiet >= quietFrames) return
        } else {
            quiet = 0
            last = signature
        }
    }
}

private fun ComposeContentTestRule.motionSignature(): String {
    val nodes = onAllNodes(SemanticsMatcher("any node") { true }, useUnmergedTree = true)
        .fetchSemanticsNodes(atLeastOneRootRequired = false)
    val sb = StringBuilder()
    for (node in nodes) {
        val b = node.boundsInRoot
        sb.append(node.id).append(':')
            .append(b.left.toInt()).append(',').append(b.top.toInt()).append(',')
            .append(b.right.toInt()).append(',').append(b.bottom.toInt()).append(';')
    }
    return sb.toString()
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
    var prevTargetTop: Float? = null
    var stillSteps = 0
    val trace = ArrayDeque<String>()
    // On a Column(verticalScroll).padding().testTag(rootTag) chain, ScrollBy lives on the inner scroll node,
    // not the tagged outer node; LazyColumn(modifier = ...testTag(rootTag)) owns it directly. Support both.
    val scrollOwner = SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy) and
        (hasTestTag(rootTag) or hasAnyAncestor(hasTestTag(rootTag)))
    for (step in 0..maxSteps) {
        if (wallNowMs() >= deadline) break
        // 400 ms of virtual time: long enough for a freshly composed item's 320 ms entrance animation to finish
        // before assertIsDisplayed() below asks the clock to be idle.
        repeat(4) { pumpUi(stepMs = 100L, wallSleepMs = 5L) }
        val composed = runCatching {
            onAllNodesWithTag(targetTag).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }.getOrDefault(false)
        val owners = runCatching {
            onAllNodes(scrollOwner, useUnmergedTree = true).fetchSemanticsNodes(atLeastOneRootRequired = false)
        }.getOrDefault(emptyList())
        val viewportBounds = owners.firstOrNull()?.boundsInRoot
            ?: runCatching { onNodeWithTag(rootTag).fetchSemanticsNode().boundsInRoot }.getOrNull()
        val rawTargetBounds = if (composed) {
            runCatching { onNodeWithTag(targetTag).fetchSemanticsNode().boundsInRoot }.getOrNull()
        } else null
        // Zero-area bounds carry no position information: default to forward (+stepPx) exploration rather than
        // mistaking Rect(0,0,0,0) for a target above the viewport.
        val targetBounds = rawTargetBounds?.takeIf { it.width > 0f && it.height > 0f }
        var delta = if (step % 2 == 0) stepPx else -stepPx
        if (composed) {
            val shown = runCatching { onNodeWithTag(targetTag).assertIsDisplayed() }
            if (shown.isSuccess) {
                val centerInViewport = targetBounds != null && (
                    viewportBounds == null || (
                        targetBounds.center.x >= viewportBounds.left + 2f &&
                            targetBounds.center.x <= viewportBounds.right - 2f &&
                            targetBounds.center.y >= viewportBounds.top + 6f &&
                            targetBounds.center.y <= viewportBounds.bottom - 6f
                        )
                    )
                if (centerInViewport) return
                lastFailure = "assertIsDisplayed passed but center ${targetBounds?.center} not safely inside $viewportBounds"
            } else {
                lastFailure = shown.exceptionOrNull()?.message?.lineSequence()?.firstOrNull()
            }
            if (targetBounds == null) {
                delta = stepPx
            } else if (viewportBounds != null && viewportBounds.height > 0f) {
                // Exact clamped distance to bring the target just inside the viewport (+margin), avoiding
                // fixed-step overshoot whether the target sits below OR above (e.g. theme_mode_LIGHT).
                val margin = 24f
                delta = when {
                    targetBounds.top > viewportBounds.bottom - 2f ->
                        (targetBounds.bottom - viewportBounds.bottom + margin).coerceIn(32f, stepPx)
                    targetBounds.bottom < viewportBounds.top + 2f ->
                        (targetBounds.top - viewportBounds.top - margin).coerceIn(-stepPx, -32f)
                    targetBounds.center.y >= viewportBounds.center.y ->
                        (targetBounds.bottom - viewportBounds.bottom + margin).coerceIn(32f, stepPx)
                    else -> (targetBounds.top - viewportBounds.top - margin).coerceIn(-stepPx, -32f)
                }
                val top = targetBounds.top
                stillSteps = if (prevTargetTop != null && abs(top - prevTargetTop!!) < 0.5f) stillSteps + 1 else 0
                prevTargetTop = top
            }
        }
        trace.addLast(
            "s$step raw=${rawTargetBounds?.top?.toInt()}..${rawTargetBounds?.bottom?.toInt()} " +
                "vp=${viewportBounds?.top?.toInt()}..${viewportBounds?.bottom?.toInt()} d=${delta.toInt()} owners=${owners.size}"
        )
        while (trace.size > 4) trace.removeFirst()

        val useTouchSwipe = owners.isEmpty() || stillSteps >= 2
        if (useTouchSwipe) {
            // Real user drag on the visible container: works regardless of which inner layout node owns scroll.
            runCatching {
                onNodeWithTag(rootTag).performTouchInput {
                    if (delta >= 0f) swipeUp(startY = bottom - 24f, endY = top + height * 0.35f, durationMillis = 300L)
                    else swipeDown(startY = top + 24f, endY = bottom - height * 0.35f, durationMillis = 300L)
                }
                repeat(6) { pumpUi(stepMs = 100L, wallSleepMs = 15L) }
                stillSteps = 0
            }.onFailure { t ->
                lastFailure = "swipe on '$rootTag' failed: ${t.message?.lineSequence()?.firstOrNull()}"
            }
        } else {
            runCatching {
                onAllNodes(scrollOwner, useUnmergedTree = true)[0]
                    .performSemanticsAction(SemanticsActions.ScrollBy) { scroll -> scroll(0f, delta) }
            }.onFailure { t ->
                lastFailure = "ScrollBy under '$rootTag' failed: ${t.message?.lineSequence()?.firstOrNull()}"
            }
        }
    }
    throw AssertionError(
        "Could not bring '$targetTag' into view inside '$rootTag' within $maxSteps steps / ${wallTimeoutMs}ms" +
            (lastFailure?.let { " ($it)" } ?: "") +
            " | trace: ${trace.joinToString(" ; ")}" +
            "; visible texts: ${visibleTextSummary()}"
    )
}

/**
 * Activates a control brought into view by [awaitDisplayedWithScroll] via its verified semantics [SemanticsActions.OnClick].
 * Under Robolectric NATIVE graphics + `autoAdvance = false`, touch injection (`performClick()` / root `click(offset)`)
 * after manual `ScrollBy` / swipe scrolling is unreliable even when `boundsInRoot` center is well inside the window,
 * `assertIsDisplayed()` passes, `OnClick` is present, and no save/advance guard is active (run 48069329069:
 * `Rect(16, 652, 374, 704)` inside `390x844`, `hasOnClick=true`). This still verifies the real testTag -> enabled
 * OnClick wiring on the displayed node without depending on Robolectric's native ViewRootImpl touch delivery.
 */
fun ComposeContentTestRule.clickAtBoundsCenter(tag: String) {
    pumpUi(stepMs = 50L, wallSleepMs = 15L)
    val interaction = onNodeWithTag(tag).assertHasClickAction()
    val target = interaction.fetchSemanticsNode()
    val rootBounds = onRoot().fetchSemanticsNode().boundsInRoot
    val point = target.boundsInRoot.center
    check(
        target.boundsInRoot.width > 0f && target.boundsInRoot.height > 0f &&
            point.x >= rootBounds.left + 1f && point.x <= rootBounds.right - 1f &&
            point.y >= rootBounds.top + 1f && point.y <= rootBounds.bottom - 1f
    ) {
        "Center $point of '$tag' (${target.boundsInRoot}) lies outside root window bounds $rootBounds"
    }
    interaction.performSemanticsAction(SemanticsActions.OnClick)
    pumpUi(stepMs = 100L, wallSleepMs = 20L)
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
