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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.englishmaster.academy.domain.engine.illustrations.PictureConceptItem
import com.englishmaster.academy.domain.engine.path.LearningPathStop
import com.englishmaster.academy.domain.engine.path.PathStopKind
import com.englishmaster.academy.domain.engine.path.PathStopStatus
import com.englishmaster.academy.ui.illustrations.IllustrationArt
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.tr

fun pathStopIcon(stop: LearningPathStop): ImageVector = when {
    stop.status == PathStopStatus.LOCKED -> AcademyBoldIcons.Lock
    stop.kind == PathStopKind.REVIEW_CHEST -> AcademyBoldIcons.Chest
    stop.kind == PathStopKind.UNIT_EXAM -> AcademyBoldIcons.Trophy
    stop.kind == PathStopKind.LEVEL_FINAL -> AcademyBoldIcons.GradCap
    stop.status == PathStopStatus.COMPLETED -> AcademyBoldIcons.Check
    else -> when ((stop.lessonOrdinal ?: 1) % 4) {
        0 -> AcademyBoldIcons.Mic
        1 -> AcademyBoldIcons.Star
        2 -> AcademyBoldIcons.BookOpen
        else -> AcademyBoldIcons.Headphones
    }
}

/** Colorful full-width section ribbon ("Unit 1 · Greetings") with bottom lip, Guide toggle and unit progress. */
@Composable
fun SectionRibbonBanner(
    overline: String,
    title: String,
    subtitle: String,
    done: Int,
    total: Int,
    tone: VibrantTone,
    guideExpanded: Boolean,
    onToggleGuide: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val spec = vibrantSpec(tone)
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(shape)
            .background(spec.lip)
            .padding(bottom = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(spec.fill)
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        overline,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = spec.onFill,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = spec.onFill,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val guideInk = spec.lightInk
                val guideInteraction = remember { MutableInteractionSource() }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    contentColor = guideInk,
                    modifier = Modifier
                        .then(if (testTag != null) Modifier.testTag("${testTag}_guide") else Modifier)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            interactionSource = guideInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onToggleGuide
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Default.MenuBook, contentDescription = null, tint = guideInk, modifier = Modifier.size(16.dp))
                        Text(
                            if (guideExpanded) tr("Hide", "ደብቅ") else tr("Guide", "መመሪያ"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = guideInk
                        )
                    }
                }
            }
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = spec.onFill,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val fraction = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
                Box(
                    Modifier.weight(1f).height(8.dp).clip(CircleShape).background(spec.lip.copy(alpha = 0.55f))
                ) {
                    if (fraction > 0f) {
                        Box(Modifier.fillMaxWidth(fraction).height(8.dp).clip(CircleShape).background(spec.onFill))
                    }
                }
                Text(
                    "$done/$total",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = spec.onFill
                )
            }
        }
    }
}

/** Big circular/shield tactile path stop with 6dp bottom lip, START badge, earned stars & accessible state. */
@Composable
fun PathNodeButton(
    stop: LearningPathStop,
    tone: VibrantTone,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 70.dp,
    testTag: String? = null
) {
    val base = vibrantSpec(tone)
    val sunny = vibrantSpec(VibrantTone.SUNNY)
    val lime = vibrantSpec(VibrantTone.LIME)
    val spec = when {
        stop.kind == PathStopKind.REVIEW_CHEST && stop.status == PathStopStatus.COMPLETED -> sunny
        stop.kind != PathStopKind.LESSON && stop.status == PathStopStatus.COMPLETED -> sunny
        stop.kind == PathStopKind.UNIT_EXAM && stop.status != PathStopStatus.COMPLETED -> vibrantSpec(VibrantTone.VIOLET)
        stop.kind == PathStopKind.LEVEL_FINAL && stop.status != PathStopStatus.COMPLETED -> sunny
        stop.status == PathStopStatus.CURRENT -> lime
        else -> base
    }
    val unlocked = stop.status != PathStopStatus.LOCKED
    val face = when {
        !unlocked -> MaterialTheme.colorScheme.surfaceContainerHigh
        stop.status == PathStopStatus.OPEN && stop.kind == PathStopKind.LESSON -> spec.soft
        else -> spec.fill
    }
    val lip = when {
        !unlocked -> MaterialTheme.colorScheme.outlineVariant
        stop.status == PathStopStatus.OPEN && stop.kind == PathStopKind.LESSON -> spec.fill.copy(alpha = 0.45f)
        else -> spec.lip
    }
    val glyph = when {
        !unlocked -> MaterialTheme.colorScheme.onSurfaceVariant
        stop.status == PathStopStatus.OPEN && stop.kind == PathStopKind.LESSON -> spec.strongInk
        else -> spec.onFill
    }
    val isExam = stop.kind != PathStopKind.LESSON && stop.kind != PathStopKind.REVIEW_CHEST
    val shape = if (isExam) RoundedCornerShape(24.dp) else CircleShape
    val innerShape = if (isExam) RoundedCornerShape(21.dp) else CircleShape
    val interaction = remember { MutableInteractionSource() }
    val stateText = when (stop.status) {
        PathStopStatus.COMPLETED -> tr("Completed · ${stop.stars} of 3 stars", "ተጠናቅቋል · ${stop.stars} ከ3 ኮከቦች")
        PathStopStatus.CURRENT -> tr("Current stop", "የአሁን ማደሪያ")
        PathStopStatus.OPEN -> tr("Available", "ክፍት ነው")
        PathStopStatus.LOCKED -> tr("Locked", "ተቆልፏል")
    }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (stop.stars > 0 && stop.kind == PathStopKind.LESSON) {
            Row(horizontalArrangement = Arrangement.spacedBy(1.dp), modifier = Modifier.padding(bottom = 2.dp)) {
                repeat(3) { i ->
                    Icon(
                        AcademyBoldIcons.Star,
                        contentDescription = null,
                        tint = if (i < stop.stars) sunny.strongInk else MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.size(if (i == 1) 14.dp else 12.dp).offset(y = if (i == 1) (-2).dp else 0.dp)
                    )
                }
            }
        } else if (stop.status == PathStopStatus.CURRENT) {
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.5.dp, base.fill),
                modifier = Modifier.padding(bottom = 4.dp)
            ) {
                Text(
                    tr("START!", "ጀምር!"),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = base.strongInk
                )
            }
        } else {
            Spacer(Modifier.height(6.dp))
        }
        // Outer sized halo Box owns testTag + state + clickable together (one merged semantics node).
        Box(
            modifier = Modifier
                .size(size + if (stop.status == PathStopStatus.CURRENT || selected) 10.dp else 0.dp)
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                .clip(CircleShape)
                .background(
                    if (stop.status == PathStopStatus.CURRENT || selected) base.fill.copy(alpha = 0.24f) else Color.Transparent
                )
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = unlocked,
                    role = Role.Button,
                    onClick = onClick
                )
                .semantics {
                    contentDescription = stop.title
                    stateDescription = stateText
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(size)
                    .clip(shape)
                    .background(lip),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(size - 6.dp)
                        .offset(y = (-3).dp)
                        .clip(innerShape)
                        .background(face)
                        .then(
                            if (stop.status == PathStopStatus.OPEN && stop.kind == PathStopKind.LESSON)
                                Modifier.border(BorderStroke(2.dp, base.fill.copy(alpha = 0.45f)), innerShape)
                            else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (!isExam && stop.kind != PathStopKind.REVIEW_CHEST) {
                        Box(
                            Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 8.dp)
                                .width(size * 0.42f)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(glyph.copy(alpha = 0.20f))
                        )
                    }
                    Icon(
                        pathStopIcon(stop),
                        contentDescription = null,
                        tint = glyph,
                        modifier = Modifier.size(size * 0.44f)
                    )
                }
            }
        }
    }
}

/**
 * One stop on the winding trail: weight-driven sway keeps nodes on-screen on narrow phones, faint stepping stones
 * lead down the trail, a bundled character stands on the opposite side, and selection expands [popover] below.
 */
@Composable
fun WindingPathStopRow(
    stop: LearningPathStop,
    tone: VibrantTone,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    companion: PictureConceptItem? = null,
    nextSway: Float? = null,
    testTag: String? = null,
    popover: (@Composable () -> Unit)? = null
) {
    val sway = stop.swayFraction.coerceIn(-0.72f, 0.72f)
    val leftWeight = (1f + sway).coerceIn(0.2f, 1.8f)
    val rightWeight = (2f - leftWeight).coerceAtLeast(0.2f)
    val stoneColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.9f)
    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (nextSway != null) {
                val direction = (nextSway - sway).coerceIn(-1.4f, 1.4f)
                Canvas(
                    Modifier.fillMaxWidth().height(34.dp).align(Alignment.BottomCenter)
                ) {
                    val span = size.width * 0.26f
                    val cx = size.width / 2f + span * sway * 0.78f
                    repeat(3) { i ->
                        val t = (i + 1) / 4f
                        val x = cx + (direction * 16f * t)
                        val y = 6f + t * 22f
                        drawLine(
                            color = stoneColor,
                            start = Offset(x - 5f, y),
                            end = Offset(x + 5f, y),
                            strokeWidth = 5f,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                        )
                    }
                }
            }
            if (companion != null && stop.showCompanion) {
                val companionOnLeft = sway >= -0.1f
                Box(
                    modifier = Modifier
                        .align(if (companionOnLeft) Alignment.CenterStart else Alignment.CenterEnd)
                        .padding(horizontal = 8.dp)
                        .offset(y = 8.dp)
                ) {
                    IllustrationArt(
                        item = companion,
                        modifier = Modifier.size(82.dp),
                        targetPx = 224,
                        showHalo = false,
                        contentDescription = tr("Learning path companion", "የመንገድ አጋር ገጸ ባህሪ")
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(leftWeight))
                PathNodeButton(
                    stop = stop,
                    tone = tone,
                    selected = selected,
                    onClick = onClick,
                    testTag = testTag
                )
                Spacer(Modifier.weight(rightWeight))
            }
        }
        if (selected && popover != null) {
            popover()
        }
    }
}

/** Floating-style lesson tooltip card with pointer, lesson x/y counter, best score and bold Start +XP CTA. */
@Composable
fun LessonPopoverCard(
    stop: LearningPathStop,
    tone: VibrantTone,
    primaryLabel: String,
    onPrimary: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryText: String? = null,
    amharicTitle: String? = null,
    testTag: String? = null,
    primaryTestTag: String? = null
) {
    val spec = vibrantSpec(
        when {
            stop.kind == PathStopKind.UNIT_EXAM && stop.status != PathStopStatus.COMPLETED -> VibrantTone.VIOLET
            stop.kind == PathStopKind.REVIEW_CHEST -> VibrantTone.TANGERINE
            else -> tone
        }
    )
    val ui = LocalAcademyUi.current
    Column(
        modifier = modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(Modifier.width(24.dp).height(10.dp)) {
            val tri = Path().apply {
                moveTo(size.width / 2f, 0f)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(tri, spec.fill)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                .clip(RoundedCornerShape(20.dp))
                .background(spec.lip)
                .padding(bottom = 4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(spec.fill)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    stop.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = spec.onFill,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (ui.showAmharic && !amharicTitle.isNullOrBlank() && amharicTitle != stop.title) {
                    Text(
                        amharicTitle,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = spec.onFill,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val meta = when (stop.kind) {
                    PathStopKind.LESSON -> buildString {
                        append(tr("Lesson ${stop.lessonOrdinal}/${stop.lessonCount}", "ትምህርት ${stop.lessonOrdinal}/${stop.lessonCount}"))
                        if (stop.estimatedMinutes > 0) append(" · ~${stop.estimatedMinutes} min")
                        stop.bestScorePercent?.let { append(" · Best $it%") }
                    }
                    PathStopKind.REVIEW_CHEST -> tr("Trail reward · keep your momentum", "የመንገድ ሽልማት · ቀጥሉ")
                    PathStopKind.UNIT_EXAM -> if (stop.status == PathStopStatus.COMPLETED)
                        tr("Passed · retake anytime", "ዓልፈዋል · እንደገና ይውሰዱ")
                    else tr("Unit checkpoint · test what you learned", "የክፍል ምዕራፍ ፈተና")
                    PathStopKind.LEVEL_FINAL -> tr("${stop.lessonCount} questions · ${stop.estimatedMinutes} min", "${stop.lessonCount} ጥያቄዎች · ${stop.estimatedMinutes} ደቂቃ")
                }
                Text(meta, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = spec.onFill)
                if (!secondaryText.isNullOrBlank()) {
                    Text(
                        secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = spec.onFill,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val ctaInk = spec.lightInk
                val ctaInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .then(if (primaryTestTag != null) Modifier.testTag(primaryTestTag) else Modifier)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = if (isDarkSurface()) 0.88f else 0.70f))
                        .clickable(
                            interactionSource = ctaInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onPrimary
                        )
                        .padding(bottom = 3.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 45.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            if (stop.status == PathStopStatus.COMPLETED) AcademyBoldIcons.Refresh else AcademyBoldIcons.Play,
                            contentDescription = null,
                            tint = ctaInk,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            primaryLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = ctaInk,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
