package com.englishmaster.academy.ui.illustrations

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.englishmaster.academy.domain.engine.illustrations.PictureConceptItem
import com.englishmaster.academy.ui.components.AcademyBoldIcons
import com.englishmaster.academy.ui.components.isDarkSurface
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.theme.tr

private fun darkerInk(color: Color): Color {
    // Deterministic darkened lip tone that stays in the same hue family instead of harsh black shadows.
    return Color(
        red = (color.red * 0.72f).coerceIn(0f, 1f),
        green = (color.green * 0.72f).coerceIn(0f, 1f),
        blue = (color.blue * 0.72f).coerceIn(0f, 1f),
        alpha = 1f
    )
}

/**
 * Tactile push-down button with a real bottom lip that compresses ~4dp on press.
 * Honors Reduce Motion by snapping instead of springing. Min touch height is >= 52dp.
 */
@Composable
fun ChunkyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    lipColor: Color = darkerInk(containerColor),
    minHeight: Dp = 52.dp,
    corner: Dp = 16.dp,
    depth: Dp = 4.dp,
    testTag: String? = null
) {
    val reduceMotion = LocalAcademyUi.current.reduceMotion
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val active = enabled && !loading
    val travel by animateDpAsState(
        targetValue = if (pressed && active) depth - 1.dp else 0.dp,
        animationSpec = if (reduceMotion) tween(0) else spring(stiffness = 900f, dampingRatio = 0.72f),
        label = "chunky_press"
    )
    val shape = RoundedCornerShape(corner)
    val faceColor = if (active) containerColor else MaterialTheme.colorScheme.surfaceContainerHigh
    val inkColor = if (active) contentColor else MaterialTheme.colorScheme.onSurfaceVariant
    val baseColor = if (active) lipColor else MaterialTheme.colorScheme.outlineVariant

    // Sized root owns BOTH testTag + clickable(OnClick/Role.Button) so accessibility & UI tests see one
    // non-zero-bounds button; the inner face only animates press travel while sharing `interaction`.
    Box(
        modifier = modifier
            .heightIn(min = minHeight + depth)
            .padding(bottom = depth)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = active,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Box(
            Modifier
                .matchParentSize()
                .offset(y = depth)
                .clip(shape)
                .background(baseColor)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .offset(y = travel)
                .clip(shape)
                .background(faceColor)
                .padding(horizontal = 18.dp, vertical = 13.dp),
            contentAlignment = Alignment.Center
        ) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.2.dp, color = inkColor)
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = inkColor)
                    Text(
                        text = text,
                        color = inkColor,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** Warm-yellow accent CTA (Continue / Play / Start) with guaranteed dark-amber text contrast. */
@Composable
fun SunnyChunkyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = AcademyBoldIcons.Star,
    testTag: String? = null
) {
    val brand = academyBrand
    ChunkyButton(
        text = text, onClick = onClick, modifier = modifier, enabled = enabled, loading = loading, icon = icon,
        containerColor = brand.sunny, contentColor = brand.onSunny, lipColor = Color(0xFFD97706), testTag = testTag
    )
}

enum class ChoiceVisualState { IDLE, SELECTED, CORRECT, WRONG, DIMMED }

enum class PastelTone { BLUE, MINT, PEACH, LEMON, LAVENDER }

@Composable
fun pastelColors(tone: PastelTone): Pair<Color, Color> {
    val b = academyBrand
    return when (tone) {
        PastelTone.BLUE -> b.pastelBlue to b.onPastelBlue
        PastelTone.MINT -> b.pastelMint to b.onPastelMint
        PastelTone.PEACH -> b.pastelPeach to b.onPastelPeach
        PastelTone.LEMON -> b.pastelLemon to b.onPastelLemon
        PastelTone.LAVENDER -> b.pastelLavender to b.onPastelLavender
    }
}

@Composable
private fun choiceColors(state: ChoiceVisualState): Triple<Color, Color, Color> {
    val scheme = MaterialTheme.colorScheme
    val brand = academyBrand
    val dark = isDarkSurface()
    return when (state) {
        ChoiceVisualState.IDLE -> Triple(
            scheme.surface,
            scheme.outlineVariant,
            scheme.outlineVariant
        )
        ChoiceVisualState.SELECTED -> Triple(
            scheme.primaryContainer.copy(alpha = if (dark) 0.65f else 0.75f),
            scheme.primary,
            darkerInk(scheme.primary)
        )
        ChoiceVisualState.CORRECT -> Triple(
            brand.successContainer,
            brand.success,
            if (dark) Color(0xFF22C55E) else Color(0xFF166534)
        )
        ChoiceVisualState.WRONG -> Triple(
            brand.dangerContainer,
            brand.danger,
            if (dark) Color(0xFF991B1B) else Color(0xFFB91C1C)
        )
        ChoiceVisualState.DIMMED -> Triple(
            scheme.surfaceContainerLow,
            scheme.outlineVariant.copy(alpha = 0.6f),
            scheme.outlineVariant.copy(alpha = 0.6f)
        )
    }
}

/** 2×2 picture answer card: large art, slot badge, reveal label, and green-check / red-X result state. */
@Composable
fun PictureChoiceCard(
    item: PictureConceptItem,
    slotIndex: Int,
    state: ChoiceVisualState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showLabel: Boolean = state == ChoiceVisualState.CORRECT || state == ChoiceVisualState.WRONG,
    tone: PastelTone = PastelTone.entries[slotIndex % PastelTone.entries.size],
    testTag: String? = null
) {
    val reduceMotion = LocalAcademyUi.current.reduceMotion
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val depth = 4.dp
    val travel by animateDpAsState(
        targetValue = if (pressed && enabled) depth - 1.dp else 0.dp,
        animationSpec = if (reduceMotion) tween(0) else spring(stiffness = 900f, dampingRatio = 0.72f),
        label = "picture_choice_press"
    )
    val (bg, border, lip) = choiceColors(state)
    val (pastel, onPastel) = pastelColors(tone)
    val shape = RoundedCornerShape(20.dp)
    val stateDesc = when (state) {
        ChoiceVisualState.CORRECT -> tr("Correct answer", "ትክክለኛ መልስ")
        ChoiceVisualState.WRONG -> tr("Incorrect choice", "ተሳሳተ መልስ")
        ChoiceVisualState.SELECTED -> tr("Selected", "ተመርጧል")
        else -> null
    }
    val labelColor = when (state) {
        ChoiceVisualState.CORRECT -> academyBrand.onSuccessContainer
        ChoiceVisualState.WRONG -> academyBrand.onDangerContainer
        ChoiceVisualState.DIMMED -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurface
    }

    Box(
        modifier = modifier.padding(bottom = depth)
    ) {
        Box(Modifier.matchParentSize().offset(y = depth).clip(shape).background(lip.copy(alpha = if (state == ChoiceVisualState.IDLE) 0.75f else 1f)))
        Column(
            modifier = Modifier
                .fillMaxSize()
                .offset(y = travel)
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                .semantics { if (stateDesc != null) stateDescription = stateDesc }
                .clip(shape)
                .background(bg)
                .border(if (state == ChoiceVisualState.IDLE) 1.5.dp else 2.2.dp, border, shape)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick
                )
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = if (state == ChoiceVisualState.IDLE) pastel else border.copy(alpha = 0.18f)
                ) {
                    Text(
                        "${slotIndex + 1}",
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (state == ChoiceVisualState.IDLE) onPastel else border
                    )
                }
                when (state) {
                    ChoiceVisualState.CORRECT -> Icon(Icons.Default.CheckCircle, contentDescription = null, tint = academyBrand.success, modifier = Modifier.size(22.dp))
                    ChoiceVisualState.WRONG -> Icon(Icons.Default.Cancel, contentDescription = null, tint = academyBrand.danger, modifier = Modifier.size(22.dp))
                    else -> Box(Modifier.size(22.dp))
                }
            }
            IllustrationArt(
                item = item,
                modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 2.dp),
                targetPx = 384,
                corner = 14.dp,
                showHalo = !item.framed,
                tintPastel = pastel
            )
            if (showLabel) {
                Text(
                    item.labelEn,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = labelColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                )
            } else {
                Box(Modifier.height(4.dp))
            }
        }
    }
}

/** Tactile word / letter / digit choice card used in Picture-to-Name rounds. */
@Composable
fun TextChoiceCard(
    label: String,
    slotIndex: Int,
    state: ChoiceVisualState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    subtitle: String? = null,
    tone: PastelTone = PastelTone.entries[slotIndex % PastelTone.entries.size],
    testTag: String? = null
) {
    val reduceMotion = LocalAcademyUi.current.reduceMotion
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val depth = 4.dp
    val travel by animateDpAsState(
        targetValue = if (pressed && enabled) depth - 1.dp else 0.dp,
        animationSpec = if (reduceMotion) tween(0) else spring(stiffness = 900f, dampingRatio = 0.72f),
        label = "text_choice_press"
    )
    val (bg, border, lip) = choiceColors(state)
    val (pastel, onPastel) = pastelColors(tone)
    val shape = RoundedCornerShape(18.dp)
    val mainColor = when (state) {
        ChoiceVisualState.CORRECT -> academyBrand.onSuccessContainer
        ChoiceVisualState.WRONG -> academyBrand.onDangerContainer
        ChoiceVisualState.DIMMED -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = modifier.padding(bottom = depth)
    ) {
        Box(Modifier.matchParentSize().offset(y = depth).clip(shape).background(lip.copy(alpha = if (state == ChoiceVisualState.IDLE) 0.75f else 1f)))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .offset(y = travel)
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                .clip(shape)
                .background(bg)
                .border(if (state == ChoiceVisualState.IDLE) 1.5.dp else 2.2.dp, border, shape)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(shape = CircleShape, color = if (state == ChoiceVisualState.IDLE) pastel else border.copy(alpha = 0.18f)) {
                Text(
                    "${slotIndex + 1}",
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (state == ChoiceVisualState.IDLE) onPastel else border
                )
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    label,
                    style = if (label.length <= 2) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = mainColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                if (!subtitle.isNullOrBlank() && state != ChoiceVisualState.IDLE) {
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = mainColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            when (state) {
                ChoiceVisualState.CORRECT -> Icon(Icons.Default.CheckCircle, null, tint = academyBrand.success, modifier = Modifier.size(22.dp))
                ChoiceVisualState.WRONG -> Icon(Icons.Default.Cancel, null, tint = academyBrand.danger, modifier = Modifier.size(22.dp))
                else -> Box(Modifier.size(22.dp))
            }
        }
    }
}

/** Rounded progress bar with finite animation + accessibility range semantics (never an infinite loop). */
@Composable
fun AcademyAnimatedProgress(
    fraction: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    height: Dp = 10.dp,
    showHighlight: Boolean = true
) {
    val reduceMotion = LocalAcademyUi.current.reduceMotion
    val safe = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
    val animated by animateFloatAsState(
        targetValue = safe,
        animationSpec = if (reduceMotion) tween(0) else tween(420, easing = FastOutSlowInEasing),
        label = "academy_progress"
    )
    val shape = CircleShape
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(safe, 0f..1f) }
            .clip(shape)
            .background(trackColor)
    ) {
        if (animated > 0.003f) {
            Box(
                Modifier
                    .fillMaxWidth(animated)
                    .height(height)
                    .clip(shape)
                    .background(color)
            ) {
                if (showHighlight && height >= 8.dp) {
                    val hi = if (color.luminance() < 0.45f) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.5f)
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .fillMaxWidth()
                            .height((height / 3.5f).coerceAtLeast(2.dp))
                            .clip(CircleShape)
                            .background(hi)
                    )
                }
            }
        }
    }
}

@Composable
fun XpPill(
    xp: Int,
    modifier: Modifier = Modifier,
    label: String = "XP",
    showPlus: Boolean = false
) {
    val brand = academyBrand
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = brand.sunnyContainer,
        border = BorderStroke(1.dp, brand.sunny.copy(alpha = 0.65f))
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(AcademyBoldIcons.Bolt, contentDescription = null, tint = brand.onSunnyContainer, modifier = Modifier.size(15.dp))
            Text(
                "${if (showPlus && xp > 0) "+" else ""}$xp $label",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = brand.onSunnyContainer,
                maxLines = 1
            )
        }
    }
}

@Composable
fun XpPill(
    xp: Long,
    modifier: Modifier = Modifier,
    label: String = "XP",
    showPlus: Boolean = false
) {
    XpPill(
        xp = xp.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(),
        modifier = modifier,
        label = label,
        showPlus = showPlus
    )
}

@Composable
fun StreakPill(days: Int, modifier: Modifier = Modifier) {
    val brand = academyBrand
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = brand.tangerineContainer,
        border = BorderStroke(1.dp, brand.tangerine.copy(alpha = 0.35f))
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(AcademyBoldIcons.Flame, contentDescription = null, tint = brand.onTangerineContainer, modifier = Modifier.size(15.dp))
            Text(
                tr("$days day streak", "$days ቀን ተከታታይ"),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = brand.onTangerineContainer,
                maxLines = 1
            )
        }
    }
}

@Composable
fun StarRatingRow(
    earned: Int,
    total: Int = 3,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    size: Dp = 28.dp
) {
    val reduceMotion = LocalAcademyUi.current.reduceMotion
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(total.coerceIn(1, 5)) { idx ->
            val filled = idx < earned
            val scale = remember { Animatable(1f) }
            LaunchedEffect(filled, animate, reduceMotion) {
                if (filled && animate && !reduceMotion) {
                    scale.snapTo(0.65f)
                    scale.animateTo(1.08f, spring(stiffness = 500f, dampingRatio = 0.55f))
                    scale.animateTo(1f, tween(120))
                } else {
                    scale.snapTo(1f)
                }
            }
            Icon(
                imageVector = if (filled) AcademyBoldIcons.Star else Icons.Outlined.StarOutline,
                contentDescription = null,
                tint = if (filled) Color(0xFFF59E0B) else MaterialTheme.colorScheme.outline,
                modifier = Modifier
                    .size(size)
                    .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            )
        }
    }
}
