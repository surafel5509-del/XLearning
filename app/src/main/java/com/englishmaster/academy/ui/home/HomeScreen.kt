@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.englishmaster.academy.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.domain.model.PlanTask
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.theme.accentColor
import com.englishmaster.academy.ui.theme.tr
import com.englishmaster.academy.ui.util.formatMinutes

@Composable
fun HomeScreen(
    vm: HomeViewModel,
    onOpenLesson: (String) -> Unit,
    onOpenWord: (Long) -> Unit,
    onOpenFlashcards: () -> Unit,
    onOpenDaily: () -> Unit,
    onOpenPlanTask: (PlanTask) -> Unit,
    onOpenLevel: (String) -> Unit,
    onOpenStats: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenTutor: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val snap = state.snapshot
    val brand = academyBrand

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = {
            AcademyTopBar(
                title = snap?.profile?.let { tr("Hello, ${it.displayName}!", "ሰላም፣ ${it.displayName}!") } ?: "English Master Academy",
                subtitle = tr("Your offline daily English plan", "የዕለት እቅድዎ · 100% ከመስመር ውጭ"),
                actions = {
                    IconButton(onClick = onOpenSearch) { Icon(Icons.Default.Search, tr("Search", "ፈልግ")) }
                    IconButton(onClick = onOpenTutor) { Icon(Icons.Default.AutoAwesome, tr("Master Tutor", "አስተማሪ")) }
                    IconButton(onClick = onOpenSettings) {
                        if (snap != null) AvatarInitials(snap.profile.displayName, size = 32.dp)
                        else Icon(Icons.Default.AccountCircle, tr("Profile", "መገለጫ"))
                    }
                }
            )
        }
    ) { padding ->
        when {
            state.loading && snap == null -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            state.error != null && snap == null -> Column(Modifier.padding(padding).padding(16.dp)) {
                ErrorBanner(state.error!!, onRetry = vm::refresh)
            }
            snap == null -> Column(Modifier.padding(padding).padding(16.dp)) {
                EmptyStateCard(
                    tr("No active learner profile", "ንቁ መገለጫ የለም"),
                    tr("Create or select a profile to load your daily plan.", "የዕለት እቅድዎን ለማየት መገለጫ ይፍጠሩ ወይም ይምረጡ።"),
                    actionLabel = tr("Open Settings", "ቅንብሮች ክፈት"), onAction = onOpenSettings
                )
            }
            else -> {
                val p = snap.profile
                val levelFraction = if (snap.levelCoreTotal > 0) snap.levelCoreCompleted.toFloat() / snap.levelCoreTotal else 0f
                val goalFraction = (snap.todayStat.totalXp.toFloat() / p.dailyXpGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding).testTag("home_root_list"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Daily focus hero
                    item {
                        Surface(shape = RoundedCornerShape(24.dp), color = Color.Transparent, shadowElevation = 2.dp) {
                            Box(
                                modifier = Modifier.fillMaxWidth()
                                    .background(Brush.linearGradient(listOf(brand.heroStart, brand.heroEnd)))
                                    .padding(20.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CefrChip(p.currentLevel, showTitle = true, modifier = Modifier.weight(1f, fill = false))
                                        Spacer(Modifier.weight(1f))
                                        Surface(color = Color.White.copy(alpha = 0.15f), shape = RoundedCornerShape(20.dp)) {
                                            Text(
                                                tr("Goal ${p.targetLevel.shortLabel}", "ግብ ${p.targetLevel.shortLabel}"),
                                                color = brand.onHero, style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        tr(
                                            "Rank ${snap.rank.levelNumber} · ${if (ui.isAmharicUi) snap.rank.titleAm else snap.rank.titleEn}",
                                            snap.rank.titleAm
                                        ),
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = brand.onHero, fontWeight = FontWeight.Bold
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(
                                                tr("Today's XP goal", "የዛሬ የXP ግብ"),
                                                color = brand.onHeroMuted, style = MaterialTheme.typography.labelLarge
                                            )
                                            Text(
                                                "${snap.todayStat.totalXp} / ${p.dailyXpGoal} XP",
                                                color = brand.onHero, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { goalFraction },
                                            modifier = Modifier.fillMaxWidth().height(9.dp).clip(CircleShape),
                                            color = brand.heroHighlight, trackColor = Color.White.copy(alpha = 0.2f)
                                        )
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        HeroStat(Icons.Default.LocalFireDepartment, tr("${p.currentStreak}-day streak", "${p.currentStreak} ቀን ተከታታይ"), brand.heroHighlight)
                                        HeroStat(Icons.Default.Bolt, tr("${p.totalXp} total XP", "ጠቅላላ ${p.totalXp} XP"), brand.onHero)
                                        HeroStat(Icons.Default.Schedule, formatMinutes(snap.todayStat.totalSeconds), brand.onHero)
                                    }
                                }
                            }
                        }
                    }

                    // Quick metrics
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricTile(
                                tr("Reviews due", "የድግግሞሽ"), "${snap.dueReviewCount}", Icons.Default.Style,
                                Modifier.weight(1f), MaterialTheme.colorScheme.secondary
                            )
                            MetricTile(
                                tr("Words mastered", "የተቆጣጠሩ"), "${snap.masteredWords}", Icons.Default.Psychology,
                                Modifier.weight(1f), MaterialTheme.colorScheme.tertiary
                            )
                            MetricTile(
                                tr("Lessons done", "ትምህርቶች"), "${snap.completedLessons}", Icons.Default.TaskAlt,
                                Modifier.weight(1f), MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Continue learning
                    item {
                        SectionHeader(
                            tr("Continue learning", "መማርዎን ይቀጥሉ"), "መማርዎን ይቀጥሉ",
                            actionLabel = tr("${p.currentLevel.shortLabel} map", "${p.currentLevel.shortLabel} ካርታ"),
                            onAction = { onOpenLevel(p.currentLevel.code) }
                        )
                    }
                    item {
                        val lesson = snap.nextLesson
                        if (lesson == null) {
                            EmptyStateCard(
                                tr("Level complete!", "ደረጃውን አጠናቅቀዋል!"),
                                tr("Open your level map to review or take the final exam.", "የደረጃ ካርታውን ከፍተው ይገምግሙ ወይም የመጨረሻ ፈተና ይውሰዱ።"),
                                actionLabel = tr("Open level", "ደረጃ ክፈት"), onAction = { onOpenLevel(p.currentLevel.code) }
                            )
                        } else {
                            AcademyCard(
                                onClick = { onOpenLesson(lesson.id) },
                                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                                contentPadding = PaddingValues(18.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    IconBadge(Icons.AutoMirrored.Filled.MenuBook, size = 44.dp, corner = 14.dp)
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            tr("Up next · Lesson ${lesson.lessonNumber}", "ቀጣይ · ትምህርት ${lesson.lessonNumber}"),
                                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            tr("${lesson.estimatedMinutes} min · +${lesson.xpReward} XP", "${lesson.estimatedMinutes} ደቂቃ · +${lesson.xpReward} XP"),
                                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                BilingualBlock(
                                    lesson.titleEn, lesson.titleAm,
                                    enStyle = MaterialTheme.typography.titleLarge, enWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(12.dp))
                                LinearMeter(
                                    levelFraction,
                                    tr("${p.currentLevel.shortLabel} core curriculum", "${p.currentLevel.shortLabel} ዋና ሥርዓተ ትምህርት"),
                                    "${snap.levelCoreCompleted}/${snap.levelCoreTotal}",
                                    color = p.currentLevel.accentColor()
                                )
                                Spacer(Modifier.height(12.dp))
                                AcademyPrimaryButton(
                                    text = tr("Open lesson", "ትምህርቱን ክፈት"),
                                    icon = Icons.Default.PlayArrow,
                                    onClick = { onOpenLesson(lesson.id) },
                                    modifier = Modifier.align(Alignment.End)
                                )
                            }
                        }
                    }

                    // Word of the day
                    snap.wordOfDay?.let { w ->
                        item {
                            AcademyCard(
                                onClick = { onOpenWord(w.id) },
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = if (isDarkSurface()) 0.45f else 0.42f),
                                borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f),
                                contentPadding = PaddingValues(18.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            tr("WORD OF THE DAY", "የዕለቱ ቃል"),
                                            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                w.word, style = MaterialTheme.typography.headlineSmall,
                                                fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f, fill = false),
                                                maxLines = 1, overflow = TextOverflow.Ellipsis
                                            )
                                            CefrChip(w.level)
                                        }
                                        if (w.ipaUs.isNotBlank()) {
                                            Text(w.ipaUs, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Text(
                                            w.translationAm.ifBlank { w.definitionEn },
                                            style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis
                                        )
                                        if (ui.showAmharic && w.translationAm.isNotBlank()) {
                                            Text(
                                                w.definitionEn, style = MaterialTheme.typography.bodySmall,
                                                maxLines = 2, overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    FilledTonalIconButton(onClick = vm::playWordOfDay, modifier = Modifier.size(44.dp)) {
                                        Icon(Icons.Default.VolumeUp, tr("Pronounce ${w.word}", "አሰማ"))
                                    }
                                }
                            }
                        }
                    }

                    // Daily plan
                    snap.studyPlan?.let { plan ->
                        val doneTasks = plan.tasks.count { it.completed }
                        val planFraction = if (plan.targetMinutes > 0) plan.completedMinutes.toFloat() / plan.targetMinutes else 0f
                        item {
                            SectionHeader(
                                tr("Today's adaptive plan", "የዛሬ ተለዋዋጭ እቅድ"), "የዛሬ ተለዋዋጭ እቅድ",
                                actionLabel = tr("Daily challenge", "የዕለቱ ፈተና"), onAction = onOpenDaily
                            )
                        }
                        item {
                            AcademyCard(contentPadding = PaddingValues(14.dp)) {
                                LinearMeter(
                                    planFraction,
                                    tr("$doneTasks of ${plan.tasks.size} tasks completed", "$doneTasks ከ${plan.tasks.size} ተጠናቅቀዋል"),
                                    "${plan.completedMinutes}/${plan.targetMinutes}m"
                                )
                                Spacer(Modifier.height(10.dp))
                                plan.tasks.forEachIndexed { idx, task ->
                                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                    val title = if (ui.isAmharicUi) task.titleAm else task.titleEn
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Checkbox(checked = task.completed, onCheckedChange = { vm.toggleTask(task) })
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                title, style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (task.completed) FontWeight.Normal else FontWeight.SemiBold,
                                                maxLines = 2, overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                tr("${task.estimatedMinutes} min · ${task.xpReward} XP", "${task.estimatedMinutes} ደቂቃ · ${task.xpReward} XP"),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { onOpenPlanTask(task) }) {
                                            Icon(Icons.Default.ChevronRight, tr("Open task", "ክፈት"))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (snap.weaknesses.isNotEmpty()) {
                        item { SectionHeader(tr("Focus areas from your mistakes", "ከስህተቶችዎ የተመሰረቱ ትኩረቶች"), "ከስህተቶችዎ የተመሰረቱ ትኩረቶች") }
                        items(snap.weaknesses.take(3).size) { idx ->
                            val wk = snap.weaknesses[idx]
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = if (isDarkSurface()) 0.45f else 0.4f),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.2f))
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        "${wk.skill.labelEn} · ${wk.displayTopic}",
                                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    BilingualBlock(
                                        wk.recommendationEn, wk.recommendationAm,
                                        enStyle = MaterialTheme.typography.bodySmall, amStyle = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = onOpenFlashcards, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.Style, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(tr("Flashcards", "ካርዶች"))
                            }
                            OutlinedButton(
                                onClick = onOpenStats, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.Insights, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(tr("Progress", "እድገት"))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStat(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    iconTint: Color
) {
    Surface(color = Color.White.copy(alpha = 0.14f), shape = RoundedCornerShape(20.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(15.dp))
            Text(text, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}
