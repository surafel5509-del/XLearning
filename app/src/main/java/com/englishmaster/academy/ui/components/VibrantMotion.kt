package com.englishmaster.academy.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.academyBrand
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/**
 * Deterministic accent for question [index]. The order is chosen so that neighbouring questions never share a
 * page color (blue → peach → mint → lavender → peach → blue → peach → mint), which makes every "Next" tap
 * visibly change the whole stage.
 */
private val QUESTION_TONE_CYCLE = listOf(
    VibrantTone.BLUE,
    VibrantTone.TANGERINE,
    VibrantTone.GREEN,
    VibrantTone.VIOLET,
    VibrantTone.SUNNY,
    VibrantTone.SKY,
    VibrantTone.CORAL,
    VibrantTone.LIME
)

fun questionToneFor(index: Int): VibrantTone = QUESTION_TONE_CYCLE[Math.floorMod(index, QUESTION_TONE_CYCLE.size)]

/** Every tone used by [questionToneFor], in cycle order (exposed for tests). */
fun questionToneCycle(): List<VibrantTone> = QUESTION_TONE_CYCLE

/**
 * Bounded fade + rise entrance keyed by [key] (≈320 ms after [delayMs]). Under **Reduce motion** the content is
 * shown immediately with no offset and no animation.
 */
@Composable
fun AnimatedEntrance(
    key: Any?,
    modifier: Modifier = Modifier,
    delayMs: Long = 0L,
    riseDp: Float = 18f,
    content: @Composable () -> Unit
) {
    val reduce = LocalAcademyUi.current.reduceMotion
    if (reduce) {
        Box(modifier) { content() }
        return
    }
    val progress = remember(key) { Animatable(0f) }
    LaunchedEffect(key) {
        progress.snapTo(0f)
        if (delayMs > 0) delay(delayMs)
        progress.animateTo(1f, tween(durationMillis = 320, easing = FastOutSlowInEasing))
    }
    Box(
        modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * riseDp.dp.toPx()
        }
    ) { content() }
}

/**
 * Bold page wash for question screens. The tint cross-fades (≈420 ms) whenever [tone] changes, so the whole
 * background follows the question; **Reduce motion** snaps instead.
 */
@Composable
fun Modifier.questionStage(tone: VibrantTone): Modifier {
    val reduce = LocalAcademyUi.current.reduceMotion
    val spec = vibrantSpec(tone)
    val dark = isDarkSurface()
    val base = MaterialTheme.colorScheme.background
    val topTarget = spec.fill.copy(alpha = if (dark) 0.36f else 0.26f)
    val midTarget = spec.soft.copy(alpha = if (dark) 0.50f else 0.80f)
    val colorSpec = tween<Color>(durationMillis = if (reduce) 0 else 420)
    val top by animateColorAsState(topTarget, colorSpec, label = "stage_top")
    val mid by animateColorAsState(midTarget, colorSpec, label = "stage_mid")
    return this
        .background(Brush.verticalGradient(listOf(top, mid, base)))
        .testTag("question_stage_tone_${tone.name}")
}

@Composable
fun QuestionStage(
    tone: VibrantTone,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier.questionStage(tone)) { content() }
}

private class ConfettiPiece(
    val angleDeg: Float,
    val distance: Float,
    val radius: Float,
    val colorIndex: Int,
    val delay: Float
)

/**
 * Single-pass confetti burst (≈900 ms) for correct answers and passed results. Nothing is composed when [trigger]
 * is `null` or **Reduce motion** is on, and the burst never loops.
 */
@Composable
fun ConfettiBurst(
    trigger: Any?,
    modifier: Modifier = Modifier,
    pieces: Int = 26
) {
    val reduce = LocalAcademyUi.current.reduceMotion
    if (reduce || trigger == null) return
    val brand = academyBrand
    val dark = isDarkSurface()
    val palette = VibrantTone.entries.map { vibrantSpecFor(it, brand, dark).fill }
    val progress = remember(trigger) { Animatable(0f) }
    LaunchedEffect(trigger) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 900, easing = LinearOutSlowInEasing))
    }
    val seeds = remember(trigger, pieces) {
        List(pieces) { i ->
            ConfettiPiece(
                angleDeg = (i * 137.5f) % 360f,
                distance = 0.45f + 0.55f * ((i * 7) % 10) / 10f,
                radius = 3f + ((i * 3) % 5),
                colorIndex = i % palette.size,
                delay = ((i * 5) % 10) / 40f
            )
        }
    }
    Canvas(modifier) {
        if (size.width < 8f || size.height < 8f) return@Canvas
        val cx = size.width / 2f
        val cy = size.height * 0.38f
        val reach = size.minDimension * 0.46f
        seeds.forEach { piece ->
            val local = ((progress.value - piece.delay) / (1f - piece.delay)).coerceIn(0f, 1f)
            if (local <= 0f) return@forEach
            val eased = 1f - (1f - local) * (1f - local)
            val rad = Math.toRadians(piece.angleDeg.toDouble())
            val x = cx + cos(rad).toFloat() * reach * piece.distance * eased
            val y = cy + sin(rad).toFloat() * reach * piece.distance * eased + 26f * local * local
            drawCircle(
                color = palette[piece.colorIndex % palette.size].copy(alpha = (1f - local).coerceIn(0f, 1f)),
                radius = piece.radius * (1f - 0.35f * local),
                center = Offset(x, y)
            )
        }
    }
}

/**
 * Bounded count-up number (12 steps × 35 ms). Under **Reduce motion** the final [value] is shown immediately.
 */
/** Bounded count-up state (12 steps × 35 ms); returns [value] immediately under **Reduce motion**. */
@Composable
fun rememberCountUp(value: Int): Int {
    val reduce = LocalAcademyUi.current.reduceMotion
    val shown = remember { mutableIntStateOf(if (reduce) value else 0) }
    LaunchedEffect(value, reduce) {
        if (reduce) {
            shown.intValue = value
            return@LaunchedEffect
        }
        val start = shown.intValue
        if (start == value) return@LaunchedEffect
        for (i in 1..12) {
            delay(35)
            shown.intValue = start + ((value - start) * i) / 12
        }
        shown.intValue = value
    }
    return shown.intValue
}

@Composable
fun AnimatedCountUp(
    value: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.headlineSmall,
    color: Color = MaterialTheme.colorScheme.onSurface,
    prefix: String = "",
    suffix: String = ""
) {
    Text(
        text = "$prefix${rememberCountUp(value)}$suffix",
        modifier = modifier,
        style = style,
        color = color,
        fontWeight = FontWeight.ExtraBold
    )
}
