@file:OptIn(ExperimentalLayoutApi::class)

package com.englishmaster.academy.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.englishmaster.academy.domain.engine.illustrations.PictureConceptItem
import com.englishmaster.academy.domain.engine.path.WordMatchState
import com.englishmaster.academy.domain.engine.path.WordMatchToken
import com.englishmaster.academy.ui.illustrations.AcademyAnimatedProgress
import com.englishmaster.academy.ui.illustrations.ChunkyButton
import com.englishmaster.academy.ui.illustrations.IllustrationArt
import com.englishmaster.academy.ui.theme.AcademyBrandColors
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.theme.tr

enum class VibrantTone { BLUE, GREEN, LIME, SUNNY, TANGERINE, VIOLET, CORAL, SKY }

@Immutable
data class VibrantToneSpec(
    val fill: Color,
    val onFill: Color,
    val lip: Color,
    val soft: Color,
    val onSoft: Color,
    /** High-contrast accent ink safe directly on Material surface (>= 4.5:1 light & dark). */
    val strongInk: Color,
    /** Always >= 4.5:1 against a solid Color.White face (even when the surrounding theme is dark). */
    val lightInk: Color,
    val page: Color
)

/**
 * Pure tone resolver so `ThemeDesignSystemTest` / `VibrantDesignSystemTest` can assert every pair in light & dark
 * without composition. Filled pairs (`onFill` on `fill`), soft pairs (`onSoft` on `soft`), marker text and page ink
 * all meet WCAG AA >= 4.5:1; `lip` is decorative 3D depth only.
 */
fun vibrantSpecFor(tone: VibrantTone, brand: AcademyBrandColors, dark: Boolean): VibrantToneSpec = when (tone) {
        VibrantTone.BLUE -> VibrantToneSpec(
            fill = if (dark) Color(0xFF60A5FA) else Color(0xFF1D4ED8),
            onFill = if (dark) Color(0xFF0B1B3A) else Color.White,
            lip = if (dark) Color(0xFF2563EB) else Color(0xFF1E3A8A),
            soft = brand.pastelBlue,
            onSoft = brand.onPastelBlue,
            strongInk = if (dark) brand.onPastelBlue else Color(0xFF1D4ED8),
            lightInk = Color(0xFF1D4ED8),
            page = brand.pageBlue
        )
        VibrantTone.GREEN -> VibrantToneSpec(
            fill = if (dark) Color(0xFF4ADE80) else Color(0xFF15803D),
            onFill = if (dark) Color(0xFF052E16) else Color.White,
            lip = if (dark) Color(0xFF16A34A) else Color(0xFF14532D),
            soft = brand.successContainer,
            onSoft = brand.onSuccessContainer,
            strongInk = if (dark) brand.onSuccessContainer else Color(0xFF166534),
            lightInk = Color(0xFF166534),
            page = brand.pageMint
        )
        VibrantTone.LIME -> VibrantToneSpec(
            fill = brand.vividGreen,
            onFill = brand.onVividGreen,
            lip = if (dark) Color(0xFF16A34A) else Color(0xFF15803D),
            soft = brand.successContainer,
            onSoft = brand.onSuccessContainer,
            strongInk = if (dark) brand.onSuccessContainer else Color(0xFF166534),
            lightInk = Color(0xFF166534),
            page = brand.pageMint
        )
        VibrantTone.SUNNY -> VibrantToneSpec(
            fill = brand.sunny,
            onFill = brand.onSunny,
            lip = Color(0xFFD97706),
            soft = brand.sunnyContainer,
            onSoft = brand.onSunnyContainer,
            strongInk = if (dark) brand.onSunnyContainer else Color(0xFF92400E),
            lightInk = Color(0xFF92400E),
            page = brand.pagePeach
        )
        VibrantTone.TANGERINE -> VibrantToneSpec(
            fill = brand.tangerine,
            onFill = brand.onTangerine,
            lip = if (dark) Color(0xFFC2410C) else Color(0xFF9A3412),
            soft = brand.tangerineContainer,
            onSoft = brand.onTangerineContainer,
            strongInk = if (dark) brand.onTangerineContainer else Color(0xFF9A3412),
            lightInk = Color(0xFF9A3412),
            page = brand.pagePeach
        )
        VibrantTone.VIOLET -> VibrantToneSpec(
            fill = brand.violet,
            onFill = brand.onViolet,
            lip = if (dark) Color(0xFF7C3AED) else Color(0xFF4C1D95),
            soft = brand.violetContainer,
            onSoft = brand.onVioletContainer,
            strongInk = if (dark) brand.onVioletContainer else brand.violet,
            lightInk = Color(0xFF6D28D9),
            page = brand.pageLavender
        )
        VibrantTone.CORAL -> VibrantToneSpec(
            fill = brand.coral,
            onFill = brand.onCoral,
            lip = if (dark) Color(0xFFE11D48) else Color(0xFF9F1239),
            soft = brand.coralContainer,
            onSoft = brand.onCoralContainer,
            strongInk = if (dark) brand.onCoralContainer else Color(0xFFBE123C),
            lightInk = Color(0xFFBE123C),
            page = brand.pagePeach
        )
        VibrantTone.SKY -> VibrantToneSpec(
            fill = brand.sky,
            onFill = brand.onSky,
            lip = if (dark) Color(0xFF0284C7) else Color(0xFF075985),
            soft = brand.infoContainer,
            onSoft = brand.onInfoContainer,
            strongInk = if (dark) brand.onInfoContainer else brand.sky,
            lightInk = Color(0xFF0369A1),
            page = brand.pageBlue
        )
    }


@Composable
fun vibrantSpec(tone: VibrantTone): VibrantToneSpec = vibrantSpecFor(tone, academyBrand, isDarkSurface())

@Composable
fun vibrantPageBrush(tone: VibrantTone): Brush {
    val spec = vibrantSpec(tone)
    val base = MaterialTheme.colorScheme.background
    return Brush.verticalGradient(listOf(spec.page, spec.page.copy(alpha = 0.55f), base))
}

/** Bold colorful primary CTA with ExtraBold label, heavy icon and compressed bottom lip. */
@Composable
fun ColorfulChunkyButton(
    text: String,
    onClick: () -> Unit,
    tone: VibrantTone = VibrantTone.BLUE,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = AcademyBoldIcons.ArrowRight,
    testTag: String? = null,
    minHeight: Dp = 54.dp
) {
    val spec = vibrantSpec(tone)
    ChunkyButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        loading = loading,
        icon = icon,
        containerColor = spec.fill,
        contentColor = spec.onFill,
        lipColor = spec.lip,
        minHeight = minHeight,
        corner = 16.dp,
        depth = 4.dp,
        testTag = testTag
    )
}

/** Bold outlined secondary CTA: crisp surface face, 2dp tone border + matching bottom lip, ExtraBold colored label. */
@Composable
fun OutlineChunkyButton(
    text: String,
    onClick: () -> Unit,
    tone: VibrantTone = VibrantTone.BLUE,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    testTag: String? = null,
    minHeight: Dp = 50.dp
) {
    val spec = vibrantSpec(tone)
    val disabled = MaterialTheme.colorScheme.onSurfaceVariant
    val face = if (enabled) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerHigh
    val ink = if (enabled) spec.strongInk else disabled
    val edge = if (enabled) spec.fill.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier = modifier
            .heightIn(min = minHeight + 3.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(shape)
            .background(edge)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(bottom = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        // The face matches the button's own size instead of the parent's max width: a wrap-content sibling
        // (e.g. "Back") must never swallow a whole Row and starve a weighted CTA down to zero width.
        Box(
            Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(13.dp))
                .background(face)
                .border(BorderStroke(1.6.dp, edge), RoundedCornerShape(13.dp))
        )
        Row(
            modifier = Modifier
                .defaultMinSize(minHeight = minHeight)
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Reference-slide step indicator: solid ink circle with bold number + long fine rule ending in an open arrow. */
@Composable
fun StepArrowHeader(
    step: Int,
    modifier: Modifier = Modifier,
    label: String? = null,
    testTag: String = "step_arrow_header"
) {
    val dark = isDarkSurface()
    val circle = if (dark) Color(0xFFF8FAFC) else Color(0xFF111318)
    val onCircle = if (dark) Color(0xFF111318) else Color.White
    Row(
        modifier = modifier.fillMaxWidth().testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier.size(42.dp).clip(CircleShape).background(circle),
            contentAlignment = Alignment.Center
        ) {
            Text(
                step.coerceAtLeast(0).toString(),
                color = onCircle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black
            )
        }
        Canvas(Modifier.weight(1f).height(24.dp)) {
            val cy = size.height / 2f
            val endX = size.width - 12f
            val stroke = 2.4f
            drawLine(circle, start = Offset(0f, cy), end = Offset(endX, cy), strokeWidth = stroke, cap = StrokeCap.Round)
            val wing = 11f
            drawLine(circle, Offset(endX - wing, cy - wing), Offset(endX, cy), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(circle, Offset(endX - wing, cy + wing), Offset(endX, cy), strokeWidth = stroke, cap = StrokeCap.Round)
        }
        if (label != null) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

/**
 * Slightly tilted highlighter slab behind bold white/dark-ink words with a soft multi-layer color glow.
 * Uses layered translucent rounded slabs (works on minSdk 26 — no API 31 RenderEffect blur required).
 */
@Composable
fun MarkerHighlightText(
    text: String,
    tone: VibrantTone,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 28.sp,
    tiltDegrees: Float = -2f,
    testTag: String? = null
) {
    val spec = vibrantSpec(tone)
    val shape = RoundedCornerShape(9.dp)
    Box(
        modifier = modifier.then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.graphicsLayer { rotationZ = tiltDegrees },
            contentAlignment = Alignment.Center
        ) {
            Box {
                // Soft outer halo layers behind the opaque marker slab.
                Text(
                    text = text,
                    fontSize = fontSize,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = fontSize * 1.22f,
                    color = Color.Transparent,
                    modifier = Modifier
                        .padding(horizontal = 2.dp, vertical = 1.dp)
                        .background(spec.fill.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 11.dp, vertical = 5.dp)
                )
                Text(
                    text = text,
                    fontSize = fontSize,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = fontSize * 1.22f,
                    color = spec.onFill,
                    maxLines = 2,
                    modifier = Modifier
                        .clip(shape)
                        .background(spec.fill)
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
    }
}

/** Heavy ink headline with one colorful marker-highlighted phrase (e.g. "Master your [speaking] skills"). */
@Composable
fun MarkerHeadline(
    lead: String,
    highlight: String,
    tail: String,
    tone: VibrantTone,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 28.sp,
    testTag: String? = null
) {
    val ink = academyBrand.inkStrong
    FlowRow(
        modifier = modifier.fillMaxWidth().then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (lead.isNotBlank()) {
            Text(
                lead,
                color = ink,
                fontSize = fontSize,
                lineHeight = fontSize * 1.18f,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.5).sp
            )
        }
        MarkerHighlightText(text = highlight, tone = tone, fontSize = fontSize)
        if (tail.isNotBlank()) {
            Text(
                tail,
                color = ink,
                fontSize = fontSize,
                lineHeight = fontSize * 1.18f,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.5).sp
            )
        }
    }
}

/** Bold tonal or filled pill with optional heavy glyph. */
@Composable
fun TonePill(
    text: String,
    tone: VibrantTone,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    filled: Boolean = false,
    testTag: String? = null
) {
    val spec = vibrantSpec(tone)
    val bg = if (filled) spec.fill else spec.soft
    val ink = if (filled) spec.onFill else spec.onSoft
    Surface(
        modifier = modifier.then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        shape = RoundedCornerShape(11.dp),
        color = bg,
        contentColor = ink,
        border = if (filled) null else BorderStroke(1.dp, spec.fill.copy(alpha = 0.22f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(14.dp))
            Text(
                text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Duotone bold squircle icon: tonal well + crisp rim + subtle bottom depth + heavy glyph (or solid filled variant). */
@Composable
fun VibrantIconBadge(
    icon: ImageVector,
    tone: VibrantTone,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    iconSize: Dp = size * 0.54f,
    filled: Boolean = false
) {
    val spec = vibrantSpec(tone)
    val corner = size * 0.32f
    val shape = RoundedCornerShape(corner)
    val bg = if (filled) spec.fill else spec.soft
    val glyph = if (filled) spec.onFill else spec.strongInk
    val lip = if (filled) spec.lip else spec.fill.copy(alpha = if (isDarkSurface()) 0.35f else 0.22f)
    Box(
        modifier = modifier.size(size).clip(shape).background(lip).padding(bottom = 2.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size - 2.5.dp)
                .clip(RoundedCornerShape(corner - 1.dp))
                .background(bg)
                .border(BorderStroke(1.dp, spec.fill.copy(alpha = if (filled) 0f else 0.24f)), RoundedCornerShape(corner - 1.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = glyph, modifier = Modifier.size(iconSize))
        }
    }
}

/** Circular ✓ / ✕ badge + bold percentage on a soft pill (e.g. `✕ 32.3%`), driven only by real recognizer data. */
@Composable
fun ScoreFeedbackPill(
    percentLabel: String,
    positive: Boolean,
    modifier: Modifier = Modifier,
    positiveLabel: String = tr("Good match", "ጥሩ ተዛማጅነት"),
    negativeLabel: String = tr("Needs practice", "ልምምድ ይፈልጋል"),
    testTag: String = "score_feedback_pill"
) {
    val tone = if (positive) VibrantTone.GREEN else VibrantTone.CORAL
    val spec = vibrantSpec(tone)
    Row(
        modifier = modifier.testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier.size(38.dp).clip(CircleShape).background(spec.fill),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (positive) AcademyBoldIcons.Check else AcademyBoldIcons.Close,
                contentDescription = if (positive) positiveLabel else negativeLabel,
                tint = spec.onFill,
                modifier = Modifier.size(22.dp)
            )
        }
        Surface(shape = RoundedCornerShape(12.dp), color = spec.soft) {
            Text(
                percentLabel,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = spec.strongInk
            )
        }
    }
}

/** Word-by-word colored phrase: matched (blue/green bold), missed (coral slab), neutral (readable soft gray). */
@Composable
fun WordMatchHighlight(
    tokens: List<WordMatchToken>,
    modifier: Modifier = Modifier,
    activeTone: VibrantTone = VibrantTone.BLUE,
    emphasizeIndex: Int? = null,
    fontSize: TextUnit = 22.sp,
    center: Boolean = false
) {
    val brand = academyBrand
    val active = vibrantSpec(activeTone)
    val good = vibrantSpec(VibrantTone.GREEN)
    val bad = vibrantSpec(VibrantTone.CORAL)
    FlowRow(
        modifier = modifier.then(if (center) Modifier.fillMaxWidth() else Modifier),
        horizontalArrangement = Arrangement.spacedBy(6.dp, if (center) Alignment.CenterHorizontally else Alignment.Start),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        tokens.forEachIndexed { index, token ->
            val emphasized = index == emphasizeIndex
            val stateName = if (emphasized) "active" else token.state.name.lowercase()
            val bg: Color
            val fg: Color
            when {
                emphasized -> { bg = active.fill; fg = active.onFill }
                token.state == WordMatchState.MATCHED -> { bg = good.soft; fg = good.onSoft }
                token.state == WordMatchState.MISSED -> { bg = bad.soft; fg = bad.strongInk }
                else -> { bg = brand.wordNeutralBg; fg = brand.wordNeutralInk }
            }
            Surface(
                modifier = Modifier.testTag("word_token_${index}_$stateName"),
                shape = RoundedCornerShape(9.dp),
                color = bg,
                contentColor = fg,
                border = if (token.state == WordMatchState.MISSED) BorderStroke(1.dp, bad.fill.copy(alpha = 0.35f)) else null
            ) {
                Text(
                    token.surface,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    fontSize = fontSize,
                    lineHeight = fontSize * 1.3f,
                    fontWeight = if (token.state == WordMatchState.NEUTRAL && !emphasized) FontWeight.Bold else FontWeight.ExtraBold,
                    color = fg
                )
            }
        }
    }
}

/** Big rounded-square tactile waveform / mic button like the speaking showcase slide. */
@Composable
fun WaveformRoundButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    tone: VibrantTone = VibrantTone.BLUE,
    icon: ImageVector = AcademyBoldIcons.Waveform,
    size: Dp = 64.dp,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val spec = vibrantSpec(tone)
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(size * 0.34f)
    val face = if (enabled) spec.fill else MaterialTheme.colorScheme.surfaceContainerHigh
    val ink = if (enabled) spec.onFill else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = modifier
            .size(size)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(shape)
            .background(if (enabled) spec.lip else MaterialTheme.colorScheme.outlineVariant)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(size - 5.dp)
                .clip(RoundedCornerShape(size * 0.31f))
                .background(face),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = contentDescription, tint = ink, modifier = Modifier.size(size * 0.48f))
        }
    }
}

/**
 * Large crisp white showcase card from the reference slides: thin tone progress bar, expressive bundled character,
 * optional real score pill + word-level highlighted phrase, caption and centered chunky action row.
 */
@Composable
fun CharacterShowcaseCard(
    tone: VibrantTone,
    character: PictureConceptItem?,
    tokens: List<WordMatchToken>,
    progressFraction: Float,
    modifier: Modifier = Modifier,
    emphasizeIndex: Int? = null,
    scorePercentLabel: String? = null,
    scorePositive: Boolean = false,
    caption: String? = null,
    characterSize: Dp = 168.dp,
    testTag: String? = null,
    actionContent: (@Composable () -> Unit)? = null
) {
    val spec = vibrantSpec(tone)
    val brand = academyBrand
    Surface(
        modifier = modifier.fillMaxWidth().then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        shape = RoundedCornerShape(30.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, spec.fill.copy(alpha = if (isDarkSurface()) 0.35f else 0.14f)),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AcademyAnimatedProgress(
                fraction = progressFraction,
                modifier = Modifier.fillMaxWidth(),
                color = spec.fill,
                trackColor = spec.soft,
                height = 6.dp
            )
            if (scorePercentLabel != null) {
                ScoreFeedbackPill(percentLabel = scorePercentLabel, positive = scorePositive)
            }
            Box(
                modifier = Modifier.fillMaxWidth().heightIn(min = characterSize),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(characterSize * 0.92f)
                        .offset(y = 8.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(spec.soft, spec.soft.copy(alpha = 0.45f), Color.Transparent)
                            )
                        )
                )
                if (character != null) {
                    IllustrationArt(
                        item = character,
                        modifier = Modifier.size(characterSize),
                        targetPx = 384,
                        showHalo = false,
                        contentDescription = tr("Academy character coach", "የአካዳሚ ገጸ ባህሪ")
                    )
                } else {
                    VibrantIconBadge(AcademyBoldIcons.Sparkles, tone, size = 76.dp, filled = true)
                }
            }
            WordMatchHighlight(
                tokens = tokens,
                activeTone = tone,
                emphasizeIndex = emphasizeIndex,
                fontSize = 22.sp,
                center = true
            )
            if (!caption.isNullOrBlank()) {
                Text(
                    caption,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = brand.wordNeutralInk,
                    textAlign = TextAlign.Center
                )
            }
            if (actionContent != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) { actionContent() }
            } else if (LocalAcademyUi.current.reduceMotion) {
                Spacer(Modifier.height(2.dp))
            }
        }
    }
}

/** Small static loading spinner used inside compact colorful buttons when a save/check is in flight. */
@Composable
fun InlineButtonSpinner(color: Color, modifier: Modifier = Modifier) {
    CircularProgressIndicator(modifier.size(18.dp), strokeWidth = 2.2.dp, color = color)
}
