package com.englishmaster.academy.ui.illustrations

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.englishmaster.academy.core.audio.AudioPlaybackState
import com.englishmaster.academy.domain.engine.illustrations.PictureConceptItem
import com.englishmaster.academy.ui.components.AcademyBoldIcons
import com.englishmaster.academy.ui.components.isDarkSurface
import com.englishmaster.academy.ui.components.VibrantTone
import com.englishmaster.academy.ui.components.vibrantSpec
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.theme.tr
import com.englishmaster.academy.ui.util.formatClock
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.graphics.Color

enum class CoachTone { TIP, ENCOURAGE, THINK, CELEBRATE }

/** Friendly character coach: pastel speech card + verified mascot illustration + optional listen button. */
@Composable
fun CharacterCoachCard(
    mascot: PictureConceptItem?,
    messageEn: String,
    messageAm: String,
    modifier: Modifier = Modifier,
    titleEn: String? = null,
    titleAm: String? = null,
    tone: CoachTone = CoachTone.TIP,
    compact: Boolean = false,
    onSpeak: (() -> Unit)? = null
) {
    val brand = academyBrand
    val ui = LocalAcademyUi.current
    val (bg, ink) = when (tone) {
        CoachTone.TIP -> brand.pastelBlue to brand.onPastelBlue
        CoachTone.ENCOURAGE -> brand.pastelMint to brand.onPastelMint
        CoachTone.THINK -> brand.pastelLavender to brand.onPastelLavender
        CoachTone.CELEBRATE -> brand.pastelLemon to brand.onPastelLemon
    }
    val toneIcon: ImageVector = when (tone) {
        CoachTone.TIP -> AcademyBoldIcons.Sparkles
        CoachTone.ENCOURAGE -> AcademyBoldIcons.Star
        CoachTone.THINK -> AcademyBoldIcons.Target
        CoachTone.CELEBRATE -> AcademyBoldIcons.Trophy
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = bg,
        border = BorderStroke(1.dp, ink.copy(alpha = 0.16f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = if (compact) 10.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (mascot != null) {
                IllustrationArt(
                    item = mascot,
                    modifier = Modifier.size(if (compact) 52.dp else 68.dp),
                    targetPx = 256,
                    corner = 16.dp,
                    showHalo = false,
                    contentDescription = tr("Academy coach character", "የአካዳሚ አማካሪ ገጸ ባህሪ")
                )
            } else {
                Surface(shape = RoundedCornerShape(16.dp), color = ink.copy(alpha = 0.10f), modifier = Modifier.size(if (compact) 42.dp else 52.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(toneIcon, contentDescription = null, tint = ink, modifier = Modifier.size(24.dp))
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                val heading = when {
                    titleEn != null -> tr(titleEn, titleAm ?: titleEn)
                    else -> when (tone) {
                        CoachTone.TIP -> tr("Coach tip", "የአማካሪ ምክር")
                        CoachTone.ENCOURAGE -> tr("Keep going!", "ቀጥሉ!")
                        CoachTone.THINK -> tr("Think about it", "ያስቡበት")
                        CoachTone.CELEBRATE -> tr("Great work!", "ግሩም ሥራ!")
                    }
                }
                Text(heading, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = ink, maxLines = 1)
                Text(
                    messageEn,
                    style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                    color = ink,
                    maxLines = if (compact) 3 else 4,
                    overflow = TextOverflow.Ellipsis
                )
                if (ui.showAmharic && messageAm.isNotBlank() && messageAm != messageEn) {
                    Text(
                        messageAm,
                        style = MaterialTheme.typography.bodySmall,
                        color = ink.copy(alpha = 0.88f),
                        maxLines = if (compact) 2 else 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (onSpeak != null) {
                FilledTonalIconButton(onClick = onSpeak, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.VolumeUp, contentDescription = tr("Listen", "አዳምጥ"), tint = ink, modifier = Modifier.size(19.dp))
                }
            }
        }
    }
}

enum class AnswerOutcome { CORRECT, TRY_AGAIN }

/** Shared sheet body for Picture Studio, quizzes, listening & reading checks. */
@Composable
fun AnswerFeedbackPanel(
    outcome: AnswerOutcome,
    correctAnswerEn: String,
    modifier: Modifier = Modifier,
    correctAnswerAm: String? = null,
    explanationEn: String? = null,
    explanationAm: String? = null,
    primaryLabelEn: String = "Continue",
    primaryLabelAm: String = "ቀጥል",
    onPrimary: () -> Unit,
    primaryTestTag: String = "feedback_continue",
    secondaryLabelEn: String? = null,
    secondaryLabelAm: String? = null,
    onSecondary: (() -> Unit)? = null,
    onHearAnswer: (() -> Unit)? = null,
    showHandle: Boolean = false
) {
    val brand = academyBrand
    val ui = LocalAcademyUi.current
    val correct = outcome == AnswerOutcome.CORRECT
    val fbSpec = vibrantSpec(if (correct) VibrantTone.GREEN else VibrantTone.CORAL)
    val accent = fbSpec.fill
    val container = fbSpec.soft
    val onContainer = fbSpec.onSoft

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (showHandle) 0.dp else 10.dp
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (showHandle) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }
            Surface(
                modifier = Modifier.fillMaxWidth().testTag(if (correct) "feedback_correct" else "feedback_try_again"),
                shape = RoundedCornerShape(20.dp),
                color = container,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.30f))
            ) {
                Row(
                    Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(shape = CircleShape, color = accent, modifier = Modifier.size(38.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (correct) AcademyBoldIcons.Check else AcademyBoldIcons.Close,
                                contentDescription = null,
                                tint = fbSpec.onFill,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (correct) tr("Good Job!", "በጣም ጥሩ ሥራ!") else tr("Keep practicing!", "ለማተኮር ጥሩ ሙከራ!"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = onContainer
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                if (correct) correctAnswerEn else tr("Answer: $correctAnswerEn", "መልስ፦ $correctAnswerEn"),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                color = onContainer
                            )
                            if (onHearAnswer != null) {
                                IconButton(onClick = onHearAnswer, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.VolumeUp, contentDescription = tr("Hear answer", "መልሱን አዳምጥ"), tint = onContainer, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        if (ui.showAmharic && !correctAnswerAm.isNullOrBlank()) {
                            Text(correctAnswerAm, style = MaterialTheme.typography.bodyMedium, color = onContainer.copy(alpha = 0.9f))
                        }
                        if (!explanationEn.isNullOrBlank()) {
                            Text(explanationEn, style = MaterialTheme.typography.bodySmall, color = onContainer)
                        }
                        if (ui.showAmharic && !explanationAm.isNullOrBlank()) {
                            Text(explanationAm, style = MaterialTheme.typography.bodySmall, color = onContainer.copy(alpha = 0.9f))
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (secondaryLabelEn != null && onSecondary != null) {
                    TextButton(onClick = onSecondary, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(tr(secondaryLabelEn, secondaryLabelAm ?: secondaryLabelEn), fontWeight = FontWeight.Bold)
                    }
                }
                ChunkyButton(
                    text = tr(primaryLabelEn, primaryLabelAm),
                    onClick = onPrimary,
                    modifier = Modifier.weight(1f).padding(bottom = 0.dp),
                    icon = if (correct) AcademyBoldIcons.ArrowRight else AcademyBoldIcons.Refresh,
                    containerColor = if (correct) vibrantSpec(VibrantTone.LIME).fill else fbSpec.fill,
                    contentColor = if (correct) vibrantSpec(VibrantTone.LIME).onFill else fbSpec.onFill,
                    lipColor = if (correct) vibrantSpec(VibrantTone.LIME).lip else fbSpec.lip,
                    testTag = primaryTestTag
                )
            }
        }
    }
}

/**
 * True modal bottom sheet variant used by Picture Studio. Scrim/drag dismissal is held while an answer is
 * revealed so Continue remains the single, unambiguous step forward.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnswerFeedbackBottomSheet(
    outcome: AnswerOutcome,
    correctAnswerEn: String,
    correctAnswerAm: String?,
    explanationEn: String?,
    explanationAm: String?,
    primaryLabelEn: String,
    primaryLabelAm: String,
    onPrimary: () -> Unit,
    onHearAnswer: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden }
    )
    ModalBottomSheet(
        onDismissRequest = { /* Continue advances */ },
        sheetState = sheetState,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        AnswerFeedbackPanel(
            outcome = outcome,
            correctAnswerEn = correctAnswerEn,
            correctAnswerAm = correctAnswerAm,
            explanationEn = explanationEn,
            explanationAm = explanationAm,
            primaryLabelEn = primaryLabelEn,
            primaryLabelAm = primaryLabelAm,
            onPrimary = onPrimary,
            onHearAnswer = onHearAnswer,
            showHandle = true
        )
    }
}

/** Big tactile listen target for sound-to-picture / pronunciation prompts. */
@Composable
fun ListenPromptButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = false,
    captionEn: String = "Tap to listen",
    captionAm: String = "ለማዳመጥ ይንኩ",
    testTag: String = "listen_prompt_button"
) {
    val brand = academyBrand
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ChunkyButton(
            text = tr(captionEn, captionAm),
            onClick = onClick,
            icon = if (isPlaying) Icons.Default.GraphicEq else Icons.Default.VolumeUp,
            containerColor = brand.tangerine,
            contentColor = brand.onTangerine,
            lipColor = if (isDarkSurface()) Color(0xFFC2410C) else Color(0xFF9A3412),
            minHeight = 56.dp,
            corner = 20.dp,
            testTag = testTag
        )
    }
}

enum class MicUiState { IDLE, LISTENING, RECORDING, PROCESSING, SELF_RECORD_ONLY, UNAVAILABLE }

private data class MicSpec(val en: String, val am: String, val icon: ImageVector, val fill: Color, val ink: Color)

/** Honest microphone control: labels state + capability clearly, never invents offline phoneme scores. */
@Composable
fun MicPracticeButton(
    state: MicUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = state != MicUiState.PROCESSING && state != MicUiState.UNAVAILABLE,
    labelEn: String? = null,
    labelAm: String? = null,
    testTag: String = "mic_practice_button"
) {
    val brand = academyBrand
    val spec = when (state) {
        MicUiState.IDLE -> MicSpec("Hold-free tap to speak", "ለመናገር ይንኩ", AcademyBoldIcons.Mic, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
        MicUiState.LISTENING -> MicSpec("Listening… tap to stop", "እያዳመጥኩ ነው… ለማቆም ይንኩ", AcademyBoldIcons.Stop, brand.tangerine, brand.onTangerine)
        MicUiState.RECORDING -> MicSpec("Recording… tap to stop", "ቀረጻ ላይ… ለማቆም ይንኩ", AcademyBoldIcons.Stop, brand.danger, brand.onDanger)
        MicUiState.PROCESSING -> MicSpec("Checking words…", "ቃላትን በመመርመር ላይ…", AcademyBoldIcons.Waveform, MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant)
        MicUiState.SELF_RECORD_ONLY -> MicSpec("Record & compare", "ቀርጸው ያነጻጽሩ", AcademyBoldIcons.Waveform, brand.tangerine, brand.onTangerine)
        MicUiState.UNAVAILABLE -> MicSpec("Microphone unavailable", "ማይክሮፎን የለም", Icons.Default.MicOff, MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    ChunkyButton(
        text = tr(labelEn ?: spec.en, labelAm ?: spec.am),
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        loading = state == MicUiState.PROCESSING,
        icon = spec.icon,
        containerColor = spec.fill,
        contentColor = spec.ink,
        testTag = testTag
    )
}

/** Reusable audio transport row for Listening / Pronunciation / self-recording playback. */
@Composable
fun MiniAudioTransport(
    playback: AudioPlaybackState,
    onPlayPause: () -> Unit,
    onSeek: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onSkipBy: ((Int) -> Unit)? = null,
    onCycleSpeed: (() -> Float)? = null,
    speedLabel: String? = null,
    loopALabel: String? = null,
    loopBLabel: String? = null,
    onSetLoopA: (() -> Unit)? = null,
    onSetLoopB: (() -> Unit)? = null,
    onClearLoop: (() -> Unit)? = null
) {
    val brand = academyBrand
    val speed = speedLabel ?: "${trimSpeed(playback.speed)}×"
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f))
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(formatClock(playback.positionMs / 1000), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text(formatClock(playback.durationMs / 1000), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Slider(
                value = playback.progressFraction.coerceIn(0f, 1f),
                onValueChange = { f -> onSeek((f * playback.durationMs).toInt()) },
                enabled = playback.durationMs > 0,
                modifier = Modifier.fillMaxWidth().height(28.dp)
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onSkipBy != null) {
                    IconButton(onClick = { onSkipBy(-10_000) }) {
                        Icon(Icons.Default.FastRewind, contentDescription = tr("Back 10 seconds", "10 ሰከንድ ወደ ኋላ"))
                    }
                } else Spacer(Modifier.size(40.dp))
                Surface(
                    onClick = onPlayPause,
                    shape = CircleShape,
                    color = brand.tangerine,
                    contentColor = brand.onTangerine,
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (playback.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (playback.isPlaying) tr("Pause", "አቁም") else tr("Play", "አጫውት"),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                if (onSkipBy != null) {
                    IconButton(onClick = { onSkipBy(10_000) }) {
                        Icon(Icons.Default.FastForward, contentDescription = tr("Forward 10 seconds", "10 ሰከንድ ወደ ፊት"))
                    }
                } else Spacer(Modifier.size(40.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onCycleSpeed != null) {
                    Surface(
                        onClick = { onCycleSpeed() },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    ) {
                        Text(
                            speed,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                if (onSetLoopA != null) {
                    TextButton(onClick = onSetLoopA) { Text(loopALabel ?: tr("Set A", "A ምልክት"), fontWeight = FontWeight.Bold) }
                }
                if (onSetLoopB != null) {
                    TextButton(onClick = onSetLoopB) { Text(loopBLabel ?: tr("Set B", "B ምልክት"), fontWeight = FontWeight.Bold) }
                }
                if (onClearLoop != null && (loopALabel != null || loopBLabel != null)) {
                    TextButton(onClick = onClearLoop) { Text(tr("Clear", "አጽዳ")) }
                }
            }
        }
    }
}

private fun trimSpeed(speed: Float): String =
    if (speed == speed.toLong().toFloat()) speed.toInt().toString()
    else String.format(java.util.Locale.US, "%.2f", speed).trimEnd('0')

/**
 * Finite celebration: one 850ms sparkle pass + verified reward art + stars + XP.
 * No `rememberInfiniteTransition`, so Robolectric / accessibility idle checks always settle.
 */
@Composable
fun BoundedCelebrationCard(
    rewardItem: PictureConceptItem?,
    correct: Int,
    total: Int,
    xpEarned: Int,
    modifier: Modifier = Modifier,
    titleEn: String = "Round complete!",
    titleAm: String = "ውድድሩ ተጠናቅቋል!"
) {
    val reduceMotion = LocalAcademyUi.current.reduceMotion
    val brand = academyBrand
    val percent = if (total > 0) correct * 100 / total else 0
    val stars = when {
        total <= 0 -> 0
        percent >= 90 -> 3
        percent >= 60 -> 2
        else -> 1
    }
    val burst = remember(correct, total, xpEarned) { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(correct, total, xpEarned, reduceMotion) {
        if (reduceMotion) burst.snapTo(1f)
        else burst.animateTo(1f, tween(durationMillis = 850, easing = FastOutSlowInEasing))
    }
    val sparkleColors = listOf(Color(0xFFFBBF24), brand.success, brand.tangerine, MaterialTheme.colorScheme.primary)
    Surface(
        modifier = modifier.fillMaxWidth().testTag("celebration_card"),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, brand.sunny.copy(alpha = 0.7f))
    ) {
        Box(Modifier.fillMaxWidth()) {
            Canvas(Modifier.matchParentSize()) {
                val p = burst.value
                if (p <= 0f || p >= 1f || size.width <= 16f || size.height <= 16f) return@Canvas
                val cx = size.width / 2f
                val cy = size.height * 0.34f
                val alpha = (1f - p).coerceIn(0f, 1f)
                repeat(14) { i ->
                    val angle = (i * (360f / 14f) + 12f) * (Math.PI / 180.0)
                    val dist = (40.dp.toPx() + p * 110.dp.toPx()) * (0.75f + (i % 3) * 0.14f)
                    val x = (cx + cos(angle) * dist).toFloat().coerceIn(8f, size.width - 8f)
                    val y = (cy + sin(angle) * dist).toFloat().coerceIn(8f, size.height - 8f)
                    drawCircle(
                        color = sparkleColors[i % sparkleColors.size].copy(alpha = alpha),
                        radius = if (i % 2 == 0) 4.dp.toPx() else 2.6.dp.toPx(),
                        center = Offset(x, y)
                    )
                }
            }
            Column(
                Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (rewardItem != null) {
                    IllustrationArt(
                        item = rewardItem,
                        modifier = Modifier.size(124.dp),
                        targetPx = 384,
                        corner = 24.dp,
                        showHalo = true,
                        tintPastel = brand.pastelLemon
                    )
                }
                StarRatingRow(earned = stars, total = 3, size = 30.dp)
                Text(tr(titleEn, titleAm), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                Text(
                    tr("$correct / $total correct ($percent%)", "$correct / $total ትክክል ($percent%)"),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                XpPill(xp = xpEarned, showPlus = true)
                Text(
                    when {
                        percent >= 90 -> tr("Superstar accuracy! Keep this rhythm.", "ከፍተኛ ትክክለኛነት! በዚህ ሪትም ይቀጥሉ።")
                        percent >= 60 -> tr("Nice work! Review the missed pictures once more.", "ጥሩ ሥራ! የሳሉትን ስዕሎች እንደገና ይከልሱ።")
                        else -> tr("Every try grows your vocabulary. Play again!", "እያንዳንዱ ሙከራ ቃላትን ያዳብራል። እንደገና ይጫወቱ!")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun CategoryCountChip(text: String, tone: PastelTone, modifier: Modifier = Modifier) {
    val (bg, ink) = pastelColors(tone)
    Surface(modifier = modifier, shape = CircleShape, color = bg) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = ink,
            maxLines = 1
        )
    }
}
