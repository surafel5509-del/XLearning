package com.englishmaster.academy.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.LearningMode
import com.englishmaster.academy.core.common.UiLanguage
import com.englishmaster.academy.domain.model.ContentBlock
import com.englishmaster.academy.domain.model.BlockKind
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.util.AcademyViewModel
import com.englishmaster.academy.ui.theme.accentColor
import com.englishmaster.academy.ui.theme.tr

@Composable
fun CefrChip(level: CefrLevel, modifier: Modifier = Modifier, showTitle: Boolean = false) {
    val ui = LocalAcademyUi.current
    val label = if (showTitle) "${level.shortLabel} · ${if (ui.isAmharicUi) level.titleAm else level.titleEn}" else level.shortLabel
    Surface(
        modifier = modifier,
        color = level.accentColor().copy(alpha = 0.16f),
        contentColor = level.accentColor(),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun InfoPill(
    icon: ImageVector,
    text: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(tint.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = tint, fontWeight = FontWeight.SemiBold)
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
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            tr(titleEn, titleAm),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel)
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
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
            FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text(allLabel) })
        }
        items.forEach { item ->
            FilterChip(
                selected = selected == item,
                onClick = { onSelect(if (selected == item && allLabel != null) null else item) },
                label = { Text(label(item)) }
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
                label = { Text(label(item)) },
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
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (actionLabel != null && onAction != null) {
                Button(onClick = onAction) { Text(actionLabel) }
            }
        }
    }
}

@Composable
fun ErrorBanner(message: String, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
            Text(message, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            if (onRetry != null) TextButton(onClick = onRetry) { Text(tr("Retry", "እንደገና")) }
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
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(valueText, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
        val safeFraction = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
        LinearProgressIndicator(
            progress = { safeFraction },
            modifier = Modifier.fillMaxWidth().height(height).clip(CircleShape),
            color = color,
            trackColor = color.copy(alpha = 0.15f)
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
    subtitle: String? = null
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
            }
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = tint)
        }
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
                    val tint = if (isWarn) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary
                    Surface(color = tint.copy(alpha = 0.10f), shape = RoundedCornerShape(12.dp)) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(
                                if (isWarn) Icons.Default.WarningAmber else Icons.Default.Lightbulb,
                                contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)
                            )
                            val preferAm = block.kind == BlockKind.AMHARIC_NOTE && block.textAm.isNotBlank()
                            if (preferAm && ui.showAmharic) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(block.textAm, style = MaterialTheme.typography.bodyMedium)
                                    Text(block.textEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            } else {
                                BilingualBlock(block.textEn, block.textAm, enStyle = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                BlockKind.FORMULA -> Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        block.textEn,
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                    )
                }
                BlockKind.EXAMPLE, BlockKind.DIALOGUE -> Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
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
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        title = {
            Column {
                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back", "ተመለስ"))
                }
            }
        },
        actions = actions
    )
}

/** Shared snackbar host wired to an [AcademyViewModel]'s transient messages (TTS fallback, save confirmations, errors). */
@Composable
fun rememberAcademySnackbar(vm: AcademyViewModel): SnackbarHostState {
    val host = remember(vm) { SnackbarHostState() }
    LaunchedEffect(vm, host) { vm.messages.collect { host.showSnackbar(it) } }
    return host
}
