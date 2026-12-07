package com.englishmaster.academy.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.domain.model.PlanTask
import com.englishmaster.academy.domain.model.PlanTaskType
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.theme.Indigo900
import com.englishmaster.academy.ui.theme.LocalAcademyUi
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

    Scaffold(
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = {
            AcademyTopBar(
                title = snap?.profile?.let { tr("Hello, ${it.displayName}!", "ሰላም፣ ${it.displayName}!") } ?: "English Master Academy",
                subtitle = tr("100% offline · Your daily English plan", "100% ከመስመር ውጭ · የዕለት እቅድዎ"),
                actions = {
                    IconButton(onClick = onOpenSearch) { Icon(Icons.Default.Search, tr("Search", "ፈልግ")) }
                    IconButton(onClick = onOpenTutor) { Icon(Icons.Default.AutoAwesome, tr("Master Tutor", "አስተማሪ")) }
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Default.AccountCircle, tr("Profile", "መገለጫ")) }
                }
            )
        }
    ) { padding ->
        when {
            state.loading && snap == null -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            state.error != null && snap == null -> Column(Modifier.padding(padding).padding(16.dp)) { ErrorBanner(state.error!!, onRetry = vm::refresh) }
            snap == null -> Column(Modifier.padding(padding).padding(16.dp)) {
                EmptyStateCard(tr("No active learner profile", "ንቁ መገለጫ የለም"), tr("Create or select a profile from Settings.", "ከSettings መገለጫ ይፍጠሩ ወይም ይምረጡ።"), actionLabel = tr("Open Settings", "ቅንብሮች ክፈት"), onAction = onOpenSettings)
            }
            else -> {
                val p = snap.profile
                val levelFraction = if (snap.levelCoreTotal > 0) snap.levelCoreCompleted.toFloat() / snap.levelCoreTotal else 0f
                val goalFraction = (snap.todayStat.totalXp.toFloat() / p.dailyXpGoal.coerceAtLeast(1)).coerceAtMost(1f)
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Hero card
                    item {
                        Card(shape = RoundedCornerShape(22.dp)) {
                            Box(
                                modifier = Modifier.fillMaxWidth().background(
                                    Brush.linearGradient(listOf(Indigo900, MaterialTheme.colorScheme.primary))
                                ).padding(20.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CefrChip(p.currentLevel, showTitle = true)
                                        Surface(color = Color.White.copy(alpha = 0.16f), shape = RoundedCornerShape(20.dp)) {
                                            Text(
                                                tr("Goal ${p.targetLevel.shortLabel}", "ግብ ${p.targetLevel.shortLabel}"),
                                                color = Color.White, style = MaterialTheme.typography.labelMedium,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        tr("Rank ${snap.rank.levelNumber} · ${if (ui.isAmharicUi) snap.rank.titleAm else snap.rank.titleEn}", "${snap.rank.titleAm}"),
                                        style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Bold
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(tr("Today's XP", "የዛሬ XP"), color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium)
                                            Text("${snap.todayStat.totalXp} / ${p.dailyXpGoal} XP", color = Color.White, style = MaterialTheme.typography.labelLarge)
                                        }
                                        LinearProgressIndicator(
                                            progress = { goalFraction },
                                            modifier = Modifier.fillMaxWidth().height(8.dp),
                                            color = Color(0xFFFFD166), trackColor = Color.White.copy(alpha = 0.2f)
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        InfoPill(Icons.Default.LocalFireDepartment, tr("${p.currentStreak}-day streak", "${p.currentStreak} ቀን ተከታታይ"), tint = Color(0xFFFFD166))
                                        InfoPill(Icons.Default.Bolt, "${p.totalXp} XP", tint = Color(0xFFCABEFF))
                                        InfoPill(Icons.Default.Schedule, formatMinutes(snap.todayStat.totalSeconds), tint = Color(0xFF9BE7DC))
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
                                tr("Words mastered", "የተቆጣጠሩ ቃላት"), "${snap.masteredWords}", Icons.Default.Psychology,
                                Modifier.weight(1f), MaterialTheme.colorScheme.tertiary
                            )
                            MetricTile(
                                tr("Lessons done", "የተጠናቀቁ ትምህርቶች"), "${snap.completedLessons}", Icons.Default.TaskAlt,
                                Modifier.weight(1f), MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Continue lesson
                    item {
                        SectionHeader(tr("Continue learning", "መማርዎን ይቀጥሉ"), "መማርዎን ይቀጥሉ",
                            actionLabel = tr("${p.currentLevel.shortLabel} map", "${p.currentLevel.shortLabel} ካርታ"),
                            onAction = { onOpenLevel(p.currentLevel.code) })
                    }
                    item {
                        val lesson = snap.nextLesson
                        if (lesson == null) {
                            EmptyStateCard(tr("Level complete!", "ደረጃውን አጠናቅቀዋል!"), tr("Open your level map to review or take the final exam.", "የደረጃ ካርታውን ከፍተው ይገምግሙ ወይም የመጨረሻ ፈተና ይውሰዱ።"), actionLabel = tr("Open level", "ደረጃ ክፈት"), onAction = { onOpenLevel(p.currentLevel.code) })
                        } else {
                            ElevatedCard(onClick = { onOpenLesson(lesson.id) }) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.AutoMirrored.Filled.MenuBook, null, tint = MaterialTheme.colorScheme.primary)
                                        Text(tr("Lesson ${lesson.lessonNumber} · ${lesson.estimatedMinutes} min · +${lesson.xpReward} XP", "ትምህርት ${lesson.lessonNumber} · ${lesson.estimatedMinutes} ደቂቃ · +${lesson.xpReward} XP"),
                                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    }
                                    BilingualBlock(lesson.titleEn, lesson.titleAm, enStyle = MaterialTheme.typography.titleLarge, enWeight = FontWeight.Bold)
                                    LinearMeter(
                                        levelFraction,
                                        tr("${p.currentLevel.shortLabel} core curriculum", "${p.currentLevel.shortLabel} ዋና ሥርዓተ ትምህርት"),
                                        "${snap.levelCoreCompleted}/${snap.levelCoreTotal}",
                                        color = p.currentLevel.accentColor()
                                    )
                                    Button(onClick = { onOpenLesson(lesson.id) }, modifier = Modifier.align(Alignment.End)) {
                                        Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(tr("Open lesson", "ትምህርቱን ክፈት"))
                                    }
                                }
                            }
                        }
                    }

                    // Word of the day
                    snap.wordOfDay?.let { w ->
                        item {
                            Card(
                                onClick = { onOpenWord(w.id) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f))
                            ) {
                                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(tr("WORD OF THE DAY", "የዕለቱ ቃል"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(w.word, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                            CefrChip(w.level)
                                        }
                                        if (w.ipaUs.isNotBlank()) Text(w.ipaUs, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(w.translationAm.ifBlank { w.definitionEn }, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        if (ui.showAmharic && w.translationAm.isNotBlank()) Text(w.definitionEn, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    FilledTonalIconButton(onClick = vm::playWordOfDay) {
                                        Icon(Icons.Default.VolumeUp, tr("Pronounce ${w.word}", "አሰማ"))
                                    }
                                }
                            }
                        }
                    }

                    // Daily plan
                    snap.studyPlan?.let { plan ->
                        item {
                            SectionHeader(tr("Today's adaptive plan", "የዛሬ ተለዋዋጭ እቅድ"), "የዛሬ ተለዋዋጭ እቅድ",
                                actionLabel = tr("Daily challenge", "የዕለቱ ፈተና"), onAction = onOpenDaily)
                        }
                        item {
                            Card {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    plan.tasks.forEach { task ->
                                        val title = if (ui.isAmharicUi) task.titleAm else task.titleEn
                                        ListItem(
                                            headlineContent = { Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = if (task.completed) FontWeight.Normal else FontWeight.SemiBold) },
                                            supportingContent = { Text("${task.estimatedMinutes} min · ${task.xpReward} XP") },
                                            leadingContent = {
                                                Checkbox(checked = task.completed, onCheckedChange = { vm.toggleTask(task) })
                                            },
                                            trailingContent = {
                                                IconButton(onClick = { onOpenPlanTask(task) }) {
                                                    Icon(Icons.Default.ChevronRight, tr("Open task", "ክፈት"))
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Weakness repair / quick actions
                    if (snap.weaknesses.isNotEmpty()) {
                        item { SectionHeader(tr("Focus areas from your mistakes", "ከስህተቶችዎ የተመሰረቱ ትኩረቶች"), "ከስህተቶችዎ የተመሰረቱ ትኩረቶች") }
                        items(snap.weaknesses.take(3).size) { idx ->
                            val wk = snap.weaknesses[idx]
                            Surface(color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f), shape = RoundedCornerShape(12.dp)) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${wk.skill.labelEn} · ${wk.displayTopic}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    BilingualBlock(wk.recommendationEn, wk.recommendationAm, enStyle = MaterialTheme.typography.bodySmall, amStyle = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = onOpenFlashcards, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Style, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Flashcards", "ካርዶች"))
                            }
                            OutlinedButton(onClick = onOpenStats, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Insights, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Progress", "እድገት"))
                            }
                        }
                    }
                    item { Spacer(Modifier.height(12.dp)) }
                }
            }
        }
    }
}
