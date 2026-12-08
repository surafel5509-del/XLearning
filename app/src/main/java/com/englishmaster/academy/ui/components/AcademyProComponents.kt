@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.englishmaster.academy.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.Skill
import com.englishmaster.academy.domain.model.DailyActivityStat
import com.englishmaster.academy.domain.model.PlanTaskType
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.theme.badgeContentColor
import com.englishmaster.academy.ui.theme.tr
import java.time.DayOfWeek
import java.time.LocalDate
import androidx.compose.ui.semantics.Role

/** Compact uppercase section overline used above titles, heroes and card headers. */
@Composable
fun OverlineLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 1.1.sp,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

/**
 * Signature brand hero surface: palette-matched diagonal gradient, soft decorative rings, and `onHero`
 * content color so plain Text/Icon children stay readable on every palette.
 */
@Composable
fun AcademyHeroCard(
    modifier: Modifier = Modifier,
    corner: Dp = 26.dp,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val brand = academyBrand
    val shape = RoundedCornerShape(corner)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = Color.Transparent,
        shadowElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Brush.linearGradient(listOf(brand.heroStart, brand.heroEnd)))
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    color = brand.onHero.copy(alpha = 0.06f),
                    radius = size.minDimension * 0.62f,
                    center = Offset(size.width * 0.94f, size.height * 0.06f)
                )
                drawCircle(
                    color = brand.onHero.copy(alpha = 0.04f),
                    radius = size.minDimension * 0.42f,
                    center = Offset(size.width * 0.06f, size.height * 1.02f)
                )
            }
            CompositionLocalProvider(LocalContentColor provides brand.onHero) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(contentPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
fun HeroPill(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    iconTint: Color = academyBrand.heroHighlight
) {
    val brand = academyBrand
    Surface(
        modifier = modifier,
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(15.dp))
            Text(
                text,
                color = brand.onHero,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** High-contrast action button for gradient heroes (white on deep hero, or translucent tonal secondary). */
@Composable
fun HeroButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = true,
    enabled: Boolean = true
) {
    val brand = academyBrand
    val shape = RoundedCornerShape(14.dp)
    if (primary) {
        com.englishmaster.academy.ui.illustrations.ChunkyButton(
            text = text,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            icon = icon,
            containerColor = brand.sunny,
            contentColor = brand.onSunny,
            lipColor = Color(0xFFD97706),
            minHeight = 46.dp,
            corner = 14.dp,
            depth = 3.dp
        )
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.heightIn(min = 46.dp),
            enabled = enabled,
            shape = shape,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.38f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color.White.copy(alpha = 0.10f),
                contentColor = brand.onHero,
                disabledContentColor = brand.onHeroMuted
            ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(7.dp))
            }
            Text(text, maxLines = 2, textAlign = TextAlign.Center, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Canvas progress ring with finite-safe clamping and centered value/caption. */
@Composable
fun ProgressRing(
    fraction: Float,
    centerText: String,
    modifier: Modifier = Modifier,
    caption: String? = null,
    size: Dp = 76.dp,
    strokeWidth: Dp = 7.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = color.copy(alpha = if (isDarkSurface()) 0.22f else 0.14f),
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    captionColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    val safe = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
    val strokePx = with(LocalDensity.current) { strokeWidth.toPx() }
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasSize = this.size
            val inset = strokePx / 2f
            val arcSize = androidx.compose.ui.geometry.Size(
                width = (canvasSize.width - strokePx).coerceAtLeast(0f),
                height = (canvasSize.height - strokePx).coerceAtLeast(0f)
            )
            val topLeft = Offset(inset, inset)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (safe > 0f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * safe,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(strokeWidth + 2.dp)) {
            Text(
                centerText,
                style = if (size >= 72.dp) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
            if (caption != null && size >= 64.dp) {
                Text(
                    caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = captionColor,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Segmented step bar for Focus Session and multi-step flows. */
@Composable
fun SegmentedSteps(
    total: Int,
    activeIndex: Int,
    modifier: Modifier = Modifier,
    completedIndices: Set<Int> = emptySet(),
    color: Color = MaterialTheme.colorScheme.primary
) {
    if (total <= 0) return
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(total) { i ->
            val fill = when {
                i in completedIndices -> color
                i == activeIndex -> color.copy(alpha = 0.85f)
                else -> color.copy(alpha = if (isDarkSurface()) 0.22f else 0.15f)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(fill)
            )
        }
    }
}

/** Monday-first 7-day real activity strip with goal-met coloring and today highlight. */
@Composable
fun WeeklyActivityStrip(
    days: List<DailyActivityStat>,
    today: LocalDate,
    dailyXpGoal: Int,
    modifier: Modifier = Modifier
) {
    val monday = today.with(DayOfWeek.MONDAY)
    val byDate = days.associateBy { it.date }
    val week = (0L..6L).map { offset ->
        val d = monday.plusDays(offset)
        d to (byDate[d.toString()] ?: DailyActivityStat(d.toString(), 0L, 0L, 0))
    }
    val goal = dailyXpGoal.coerceAtLeast(10)
    val maxXp = maxOf(goal.toLong(), week.maxOfOrNull { it.second.totalXp } ?: 0L, 1L)
    val primary = MaterialTheme.colorScheme.primary
    val success = academyBrand.success
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val dayEn = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
    val dayAm = listOf("ሰኞ", "ማክ", "ረቡ", "ሐሙ", "ዓር", "ቅዳ", "እሁ")

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        week.forEachIndexed { idx, (date, stat) ->
            val isToday = date == today
            val metGoal = stat.totalXp >= goal
            val active = stat.totalXp >= 10L
            val frac = if (stat.totalXp > 0) (stat.totalXp.toFloat() / maxXp).coerceIn(0.10f, 1f) else 0f
            val barColor = when {
                metGoal -> success
                active -> primary
                stat.totalXp > 0 -> primary.copy(alpha = 0.55f)
                else -> Color.Transparent
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (metGoal) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = success, modifier = Modifier.size(13.dp))
                } else {
                    Text(
                        if (stat.totalXp > 0) "${stat.totalXp}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = muted,
                        maxLines = 1,
                        fontSize = 9.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(track),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    if (frac > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(frac)
                                .clip(RoundedCornerShape(6.dp))
                                .background(barColor)
                        )
                    }
                }
                Text(
                    tr(dayEn[idx], dayAm[idx]),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                    color = if (isToday) primary else muted,
                    maxLines = 1
                )
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(if (isToday) primary else Color.Transparent)
                )
            }
        }
    }
}

data class LevelJourneyItem(
    val level: CefrLevel,
    val completed: Int,
    val total: Int,
    val isCurrent: Boolean,
    val isTarget: Boolean
)

/** Connected Pre-A1 → C2 learning path with current/target/completed states and per-level progress. */
@Composable
fun CefrJourneyStepper(
    items: List<LevelJourneyItem>,
    onOpenLevel: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ui = LocalAcademyUi.current
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(0.dp),
        verticalAlignment = Alignment.Top
    ) {
        items.forEachIndexed { idx, item ->
            val lv = item.level
            val tint = lv.badgeContentColor()
            val allDone = item.total > 0 && item.completed >= item.total
            val pct = if (item.total > 0) ((item.completed * 100) / item.total).coerceIn(0, 100) else 0
            if (idx > 0) {
                Box(
                    modifier = Modifier
                        .padding(top = 21.dp)
                        .width(10.dp)
                        .height(2.dp)
                        .background(
                            if (allDone || items[idx - 1].let { it.total > 0 && it.completed >= it.total }) tint.copy(alpha = 0.6f)
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                )
            }
            Surface(
                onClick = { onOpenLevel(lv.code) },
                color = Color.Transparent,
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier.width(58.dp).padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = when {
                                item.isCurrent -> tint.copy(alpha = if (isDarkSurface()) 0.24f else 0.14f)
                                allDone -> academyBrand.successContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            border = BorderStroke(
                                if (item.isCurrent) 2.dp else 1.dp,
                                if (item.isCurrent || allDone) tint else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (allDone && !item.isCurrent) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = academyBrand.success, modifier = Modifier.size(20.dp))
                                } else {
                                    Text(
                                        lv.shortLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (item.isCurrent || allDone) tint else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        if (item.isTarget) {
                            Surface(
                                modifier = Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-3).dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiary
                            ) {
                                Icon(
                                    Icons.Default.Flag,
                                    contentDescription = tr("Target level", "ግብ ደረጃ"),
                                    tint = MaterialTheme.colorScheme.onTertiary,
                                    modifier = Modifier.padding(3.dp).size(10.dp)
                                )
                            }
                        }
                    }
                    Text(
                        if (ui.isAmharicUi && item.isCurrent) tr("Current", "አሁን") else "$pct%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (item.isCurrent) FontWeight.Bold else FontWeight.Normal,
                        color = if (item.isCurrent) tint else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Compact tonal quick-launch tile for 2- and 3-column dashboard grids. */
@Composable
fun QuickActionTile(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    tint: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    contentColor: Color? = null,
    tone: VibrantTone? = null
) {
    if (tone != null) {
        val spec = vibrantSpec(tone)
        val shape = RoundedCornerShape(18.dp)
        val interaction = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        Box(
            modifier = modifier
                .clip(shape)
                .background(spec.fill.copy(alpha = if (isDarkSurface()) 0.40f else 0.26f))
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    role = androidx.compose.ui.semantics.Role.Button,
                    onClick = onClick
                )
                .padding(bottom = 3.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(BorderStroke(1.2.dp, spec.fill.copy(alpha = 0.24f)), RoundedCornerShape(16.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    VibrantIconBadge(icon = icon, tone = tone, size = 36.dp, iconSize = 20.dp)
                    if (subtitle != null) {
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = spec.strongInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    minLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        return
    }
    val foreground = contentColor ?: tint
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        contentColor = contentColor ?: LocalContentColor.current,
        border = BorderStroke(1.dp, foreground.copy(alpha = if (containerColor == MaterialTheme.colorScheme.surfaceContainerLow) 0.16f else 0.22f))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                IconBadge(
                    icon = icon,
                    tint = foreground,
                    containerColor = foreground.copy(alpha = 0.12f),
                    size = 34.dp, iconSize = 18.dp, corner = 11.dp
                )
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = foreground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = contentColor ?: LocalContentColor.current,
                maxLines = 2,
                minLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Tonal contextual banner (streak risk, offline readiness, exam readiness, info) with optional CTA. */
@Composable
fun StatusBanner(
    icon: ImageVector,
    title: String,
    body: String?,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = tint.copy(alpha = if (isDarkSurface()) 0.16f else 0.08f),
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.24f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconBadge(icon = icon, tint = tint, size = 38.dp, iconSize = 20.dp, corner = 12.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (!body.isNullOrBlank()) {
                    Text(
                        body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (actionLabel != null && onAction != null) {
                TextButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                    Text(actionLabel, maxLines = 1, fontWeight = FontWeight.Bold)
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

fun PlanTaskType.taskIcon(): ImageVector = when (this) {
    PlanTaskType.LESSON -> AcademyBoldIcons.BookOpen
    PlanTaskType.SRS_REVIEW -> AcademyBoldIcons.Cards
    PlanTaskType.NEW_WORDS -> AcademyBoldIcons.Sparkles
    PlanTaskType.GRAMMAR_FIX -> AcademyBoldIcons.ShieldCheck
    PlanTaskType.READING -> AcademyBoldIcons.BookOpen
    PlanTaskType.LISTENING -> AcademyBoldIcons.Headphones
    PlanTaskType.SPEAKING -> AcademyBoldIcons.Mic
    PlanTaskType.WRITING -> AcademyBoldIcons.Pen
    PlanTaskType.GAME -> AcademyBoldIcons.Gamepad
}

fun Skill.skillIcon(): ImageVector = when (this) {
    Skill.GRAMMAR -> AcademyBoldIcons.Sparkles
    Skill.VOCABULARY -> AcademyBoldIcons.Cards
    Skill.READING -> AcademyBoldIcons.BookOpen
    Skill.LISTENING -> AcademyBoldIcons.Headphones
    Skill.SPEAKING -> AcademyBoldIcons.Mic
    Skill.WRITING -> AcademyBoldIcons.Pen
    Skill.PRONUNCIATION -> AcademyBoldIcons.Waveform
    Skill.PHRASES -> Icons.Default.FormatQuote
    Skill.MIXED -> AcademyBoldIcons.Target
}

/** Short EN/AM coaching hint shown inside Focus Session for each task type. */
fun planTaskFocusHint(type: PlanTaskType): Pair<String, String> = when (type) {
    PlanTaskType.SRS_REVIEW -> "Warm up memory first: rate recall honestly so SM-2 schedules each card at the right interval." to
        "ትውስታን በመጀመሪያ ያንቀሳቅሱ፦ ካርዶች በትክክለኛ ጊዜ እንዲደገሙ እርግጠኛነትዎን በሐቀኝነት ይምረጡ።"
    PlanTaskType.NEW_WORDS -> "Say each new word aloud, read the example, then connect it to one sentence from your day." to
        "እያንዳንዱን አዲስ ቃል በድምፅ ይናገሩ፣ ምሳሌውን ያንብቡና ከዕለት ተዕለት ኑሮዎ ጋር ያያይዙ።"
    PlanTaskType.LESSON -> "Read the objectives, study the examples, answer every exercise, then finish the lesson to bank XP." to
        "ግቦችን ያንብቡ፣ ምሳሌዎችን ይጠቀሙ፣ ልምምዶቹን ይመልሱና XP ለማግኘት ትምህርቱን ይጨርሱ።"
    PlanTaskType.GRAMMAR_FIX -> "Target recurring mistakes slowly first — accuracy before speed builds durable grammar." to
        "የሚደገሙ ስህተቶችን በመጀመሪያ ቀስ ብሎ በትክክል ይሰሩ — ትክክለኛነት ዘላቂ እውቀት ይገነባል።"
    PlanTaskType.READING -> "Read for gist first without stopping at every word, then re-read for detail and check comprehension." to
        "በመጀመሪያ አጠቃላይ ሀሳቡን ለመረዳት ያንብቡ፣ ከዚያ ዝርዝሩንና የማስረዳት ጥያቄዎችን ይገምግሙ።"
    PlanTaskType.LISTENING -> "Listen once without the transcript, then replay with A/B loop and shadow key phrases." to
        "አንድ ጊዜ ያለ ጽሑፍ ያድምጡ፣ ከዚያ ቁልፍ ሐረጎችን በመድገም ይከተሉ።"
    PlanTaskType.SPEAKING -> "Use the model phrases aloud; if no offline recognizer is available, record yourself and compare." to
        "የናሙና ሐረጎችን በድምፅ ይተገብሩ፤ መለያ ከሌለ ራስዎን ቀርጸው ከናሙናው ጋር ያነጻጽሩ።"
    PlanTaskType.WRITING -> "Plan 3 short points before writing, then apply one rubric correction at a time." to
        "ከመጻፍዎ በፊት 3 አጫጭር ነጥቦችን ያቅዱ፣ ከዚያ የምዘና ማስተካከያዎችን አንድ በአንድ ይተገብሩ።"
    PlanTaskType.GAME -> "Finish your focus block with a fast retrieval round to lock in today's words." to
        "የዛሬውን ትኩረት በፈጣን የቃላት መልሶ ማስታወስ ጨዋታ ያጠናቅቁ።"
}
