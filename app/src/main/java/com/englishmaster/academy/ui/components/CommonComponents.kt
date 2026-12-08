package com.englishmaster.academy.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.domain.model.BlockKind
import com.englishmaster.academy.domain.model.ContentBlock
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.theme.accentColor
import com.englishmaster.academy.ui.theme.badgeContentColor
import com.englishmaster.academy.ui.theme.tr
import com.englishmaster.academy.ui.util.AcademyViewModel
import androidx.compose.ui.platform.testTag
import com.englishmaster.academy.ui.illustrations.AcademyAnimatedProgress

/** Squircle icon container used across cards, list rows and metrics for a consistent visual language. */
@Composable
fun IconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = tint.copy(alpha = if (isDarkSurface()) 0.22f else 0.12f),
    size: Dp = 42.dp,
    iconSize: Dp = (size.value * 0.52f).dp,
    corner: Dp = (size.value * 0.32f).dp
) {
    Box(
        modifier = modifier.size(size).clip(RoundedCornerShape(corner))
            .background(tint.copy(alpha = if (isDarkSurface()) 0.32f else 0.20f))
            .padding(bottom = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.size(size - 2.dp).clip(RoundedCornerShape(corner - 1.dp)).background(containerColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
        }
    }
}

@Composable
fun isDarkSurface(): Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.2f

/** Standard elevated-looking tonal surface with a hairline border instead of heavy drop shadows. */
@Composable
fun AcademyCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f),
    shape: RoundedCornerShape = RoundedCornerShape(20.dp),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = CardDefaults.cardColors(containerColor = containerColor)
    val border = BorderStroke(1.dp, borderColor)
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier, shape = shape, colors = colors, border = border) {
            Column(Modifier.fillMaxWidth().padding(contentPadding), content = content)
        }
    } else {
        Card(modifier = modifier, shape = shape, colors = colors, border = border) {
            Column(Modifier.fillMaxWidth().padding(contentPadding), content = content)
        }
    }
}

/** Rich list row inside hub/settings cards: icon badge + title/subtitle + optional trailing value + chevron. */
@Composable
fun AcademyActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    trailingText: String? = null,
    showChevron: Boolean = true,
    tone: VibrantTone? = null
) {
    val spec = tone?.let { vibrantSpec(it) }
    val accent = spec?.strongInk ?: tint
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, if (spec != null) spec.fill.copy(alpha = 0.25f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (spec != null) VibrantIconBadge(icon = icon, tone = tone!!, size = 44.dp)
            else IconBadge(icon = icon, tint = tint)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (trailingText != null) {
                Surface(
                    color = spec?.soft ?: tint.copy(alpha = if (isDarkSurface()) 0.22f else 0.10f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        trailingText, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold,
                        color = spec?.onSoft ?: tint, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            if (showChevron) {
                Icon(
                    Icons.Default.ChevronRight, contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/** Deterministic gradient initials avatar (no network images). */
@Composable
fun AvatarInitials(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    val brand = academyBrand
    val initials = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        .take(2).joinToString("") { it.first().uppercase() }.ifBlank { "EM" }
    Box(
        modifier = modifier.size(size).clip(CircleShape)
            .background(Brush.linearGradient(listOf(brand.heroEnd, MaterialTheme.colorScheme.secondary))),
        contentAlignment = Alignment.Center
    ) {
        Text(
            initials, color = Color.White, fontWeight = FontWeight.Bold,
            style = if (size >= 44.dp) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge
        )
    }
}

/** Keyboard- and gesture-safe bottom action bar for onboarding, placement, quizzes and editors. */
@Composable
fun AcademyBottomActionBar(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 6.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            Column(
                modifier = Modifier.fillMaxWidth().imePadding().navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content
            )
        }
    }
}

@Composable
fun AcademyPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = AcademyBoldIcons.ArrowRight,
    tone: VibrantTone = VibrantTone.BLUE,
    testTag: String? = null
) {
    ColorfulChunkyButton(
        text = text,
        onClick = onClick,
        tone = tone,
        modifier = modifier,
        enabled = enabled,
        loading = loading,
        icon = icon,
        testTag = testTag,
        minHeight = 52.dp
    )
}

@Composable
fun CefrChip(level: CefrLevel, modifier: Modifier = Modifier, showTitle: Boolean = false) {
    val ui = LocalAcademyUi.current
    val label = if (showTitle) "${level.shortLabel} · ${if (ui.isAmharicUi) level.titleAm else level.titleEn}" else level.shortLabel
    val contentTint = level.badgeContentColor()
    Surface(
        modifier = modifier,
        color = contentTint.copy(alpha = if (isDarkSurface()) 0.20f else 0.12f),
        contentColor = contentTint,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, contentTint.copy(alpha = 0.25f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun InfoPill(
    icon: ImageVector,
    text: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    maxLines: Int = 1
) {
    val onDarkHero = tint.luminance() > 0.55f && MaterialTheme.colorScheme.surface.luminance() < 0.9f
    val pillBg = if (onDarkHero) Color.White.copy(alpha = 0.14f) else tint.copy(alpha = if (isDarkSurface()) 0.20f else 0.11f)
    Row(
        modifier = modifier.clip(RoundedCornerShape(20.dp)).background(pillBg)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Text(
            text, style = MaterialTheme.typography.labelMedium,
            color = if (onDarkHero) Color.White else tint,
            fontWeight = FontWeight.SemiBold, maxLines = maxLines, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun BilingualBlock(
    en: String,
    am: String = "",
    modifier: Modifier = Modifier,
    enStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyLarge,
    amStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyMedium,
    enWeight: FontWeight? = null
) {
    val ui = LocalAcademyUi.current
    val amharicFirst = ui.isAmharicUi && am.isNotBlank()
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (amharicFirst) {
            Text(am, style = enStyle, fontWeight = enWeight)
            if (ui.showAmharic || enStyle != amStyle) {
                Text(en, style = amStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Text(en, style = enStyle, fontWeight = enWeight)
            if (ui.showAmharic && am.isNotBlank() && am != en) {
                Text(am, style = amStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun SectionHeader(
    titleEn: String,
    titleAm: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    overlineEn: String? = null,
    overlineAm: String? = null,
    countText: String? = null
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (overlineEn != null && overlineAm != null) {
                OverlineLabel(tr(overlineEn, overlineAm))
            }
            Text(
                tr(titleEn, titleAm),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (countText != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.padding(start = 8.dp)
            ) {
                Text(
                    countText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    maxLines = 1
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                Text(actionLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(15.dp))
            }
        }
    }
}

@Composable
fun <T> ChipSelectorRow(
    items: List<T>,
    selected: T?,
    label: @Composable (T) -> String,
    onSelect: (T?) -> Unit,
    modifier: Modifier = Modifier,
    allLabel: String? = null
) {
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (allLabel != null) {
            FilterChip(
                selected = selected == null,
                onClick = { onSelect(null) },
                shape = RoundedCornerShape(12.dp),
                label = { Text(allLabel, fontWeight = FontWeight.ExtraBold) }
            )
        }
        items.forEach { item ->
            val isSelected = selected == item
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(if (isSelected && allLabel != null) null else item) },
                shape = RoundedCornerShape(12.dp),
                label = { Text(label(item), maxLines = 1, fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold) },
                leadingIcon = if (isSelected && allLabel == null) {
                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                } else null
            )
        }
    }
}

@Composable
fun <T> MultiSelectChipRow(
    items: List<T>,
    selected: Set<T>,
    label: @Composable (T) -> String,
    onToggle: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { item ->
            val isSel = item in selected
            FilterChip(
                selected = isSel,
                onClick = { onToggle(item) },
                shape = RoundedCornerShape(12.dp),
                label = { Text(label(item), maxLines = 1, fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.Bold) },
                leadingIcon = if (isSel) ({ Icon(Icons.Default.Check, null, Modifier.size(16.dp)) }) else null
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Default.AutoStories,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    AcademyCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentPadding = PaddingValues(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconBadge(icon = icon, size = 56.dp, corner = 18.dp)
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(
                body, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(2.dp))
                ColorfulChunkyButton(text = actionLabel, onClick = onAction, tone = VibrantTone.BLUE)
            }
        }
    }
}

@Composable
fun ErrorBanner(message: String, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
            Text(
                message, modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer
            )
            if (onRetry != null) {
                TextButton(
                    onClick = onRetry,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onErrorContainer)
                ) { Text(tr("Retry", "እንደገና")) }
            }
        }
    }
}

@Composable
fun LinearMeter(
    fraction: Float,
    label: String,
    valueText: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    height: Dp = 8.dp
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                label, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(10.dp))
            Text(valueText, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        com.englishmaster.academy.ui.illustrations.AcademyAnimatedProgress(
            fraction = fraction,
            modifier = Modifier.fillMaxWidth(),
            color = color,
            trackColor = color.copy(alpha = if (isDarkSurface()) 0.22f else 0.14f),
            height = height
        )
    }
}

@Composable
fun MetricTile(
    title: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null
) {
    AcademyCard(modifier = modifier, onClick = onClick, contentPadding = PaddingValues(12.dp)) {
        IconBadge(icon = icon, tint = tint, size = 34.dp, iconSize = 18.dp, corner = 11.dp)
        Spacer(Modifier.height(10.dp))
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            title, style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis
        )
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = tint, maxLines = 1)
    }
}

@Composable
fun ContentBlocksList(blocks: List<ContentBlock>, modifier: Modifier = Modifier) {
    val ui = LocalAcademyUi.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        blocks.forEach { block ->
            when (block.kind) {
                BlockKind.HEADING -> BilingualBlock(
                    block.textEn, block.textAm,
                    enStyle = MaterialTheme.typography.titleLarge, enWeight = FontWeight.Bold
                )
                BlockKind.PARAGRAPH -> BilingualBlock(block.textEn, block.textAm)
                BlockKind.TIP, BlockKind.WARNING, BlockKind.AMHARIC_NOTE -> {
                    val isWarn = block.kind == BlockKind.WARNING
                    val tint = if (isWarn) academyBrand.warning else MaterialTheme.colorScheme.secondary
                    Surface(
                        color = tint.copy(alpha = if (isDarkSurface()) 0.18f else 0.09f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, tint.copy(alpha = 0.22f))
                    ) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(
                                if (isWarn) Icons.Default.WarningAmber else Icons.Default.Lightbulb,
                                contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)
                            )
                            val preferAm = block.kind == BlockKind.AMHARIC_NOTE && block.textAm.isNotBlank()
                            if (preferAm && ui.showAmharic) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(block.textAm, style = MaterialTheme.typography.bodyMedium)
                                    Text(block.textEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            } else {
                                BilingualBlock(block.textEn, block.textAm, modifier = Modifier.weight(1f), enStyle = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                BlockKind.FORMULA -> Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDarkSurface()) 0.65f else 0.55f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        block.textEn,
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                    )
                }
                BlockKind.EXAMPLE, BlockKind.DIALOGUE -> Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (block.textEn.isNotBlank()) {
                            BilingualBlock(block.textEn, block.textAm, enStyle = MaterialTheme.typography.titleSmall, enWeight = FontWeight.SemiBold)
                        }
                        block.items.forEach { item ->
                            val parts = item.split(" — ", limit = 2)
                            if (parts.size == 2) {
                                BilingualBlock(parts[0], parts[1], enStyle = MaterialTheme.typography.bodyMedium)
                            } else {
                                Text("• $item", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AcademyTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        modifier = modifier,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) {
                    Text(
                        subtitle, style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back", "ተመለስ"))
                }
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    )
}

/** Shared snackbar host wired to an [AcademyViewModel]'s transient messages (TTS fallback, save confirmations, errors). */
@Composable
fun rememberAcademySnackbar(vm: AcademyViewModel): SnackbarHostState {
    val host = remember(vm) { SnackbarHostState() }
    LaunchedEffect(vm, host) { vm.messages.collect { host.showSnackbar(it) } }
    return host
}
