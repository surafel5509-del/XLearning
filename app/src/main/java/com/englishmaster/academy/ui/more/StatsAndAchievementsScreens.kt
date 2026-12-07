package com.englishmaster.academy.ui.more

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.core.common.Skill
import com.englishmaster.academy.domain.model.PlanTask
import com.englishmaster.academy.domain.model.PlanTaskType
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.tr
import com.englishmaster.academy.ui.util.formatMinutes
import java.time.format.DateTimeFormatter

@Composable
fun StatsScreen(
    vm: StatsViewModel,
    onBack: () -> Unit,
    onOpenAchievements: () -> Unit,
    onPlanTask: (PlanTask) -> Unit,
    onWeaknessQuiz: () -> Unit
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val p = s.profile
    val dash = s.dashboard
    val st = s.stats
    val snackbarHost = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbarHost.showSnackbar(it) } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            AcademyTopBar(
                tr("Analytics & Study Plan", "ሪፖርትና የጥናት ዕቅድ"),
                p?.let { "${it.displayName} · ${it.currentLevel.shortLabel} → ${it.targetLevel.shortLabel}" },
                onBack = onBack,
                actions = { IconButton(onClick = onOpenAchievements) { Icon(Icons.Default.EmojiEvents, tr("Achievements", "ስልማቶች")) } }
            )
        }
    ) { padding ->
        if (s.loading || p == null || dash == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        val unlocked = s.achievements.count { it.unlockedAt != null }
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    tr("Rank ${dash.rank.levelNumber} · ${dash.rank.titleEn}", "ደረጃ ${dash.rank.levelNumber} · ${dash.rank.titleAm}"),
                                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold
                                )
                                Text("${p.totalXp} XP · ${dash.rank.xpIntoLevel}/${dash.rank.xpForNextLevel} to next rank", style = MaterialTheme.typography.bodySmall)
                            }
                            InfoPill(Icons.Default.LocalFireDepartment, "${p.currentStreak}d (best ${p.longestStreak}d)", MaterialTheme.colorScheme.tertiary)
                        }
                        LinearMeter(dash.rank.fraction, tr("Rank progress", "የደረጃ እድገት"), "${(dash.rank.fraction * 100).toInt()}%")
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(tr("Study time", "ጊዜ"), formatMinutes(p.totalStudySeconds), Icons.Default.Schedule, Modifier.weight(1f))
                    MetricTile(tr("Active days", "ንቁ ቀናት"), "${st?.totalActiveDays ?: 0}", Icons.Default.EventAvailable, Modifier.weight(1f), MaterialTheme.colorScheme.secondary)
                    MetricTile(tr("Badges", "ስልማቶች"), "$unlocked/${s.achievements.size}", Icons.Default.EmojiEvents, Modifier.weight(1f), MaterialTheme.colorScheme.tertiary)
                }
            }

            // Today's plan
            item {
                SectionHeader(
                    tr("Today's adaptive plan", "የዛሬ የጥናት ዕቅድ"), "የዛሬ ዕቅድ",
                    actionLabel = tr("Refresh", "አድስ"), onAction = vm::regeneratePlan
                )
            }
            val plan = dash.studyPlan
            if (plan != null) {
                item {
                    LinearMeter(
                        if (plan.targetMinutes > 0) plan.completedMinutes.toFloat() / plan.targetMinutes else 0f,
                        tr("${plan.completedMinutes}/${plan.targetMinutes} planned minutes", "${plan.completedMinutes}/${plan.targetMinutes} ደቂቃ"),
                        "${plan.tasks.count { it.completed }}/${plan.tasks.size}"
                    )
                }
                items(plan.tasks, key = { it.id }) { task ->
                    OutlinedCard {
                        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = task.completed, onCheckedChange = { vm.toggleTask(task.id) })
                            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                                Text(if (ui.isAmharicUi) task.titleAm.ifBlank { task.titleEn } else task.titleEn, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text("${task.type.labelEn} · ~${task.estimatedMinutes} min · +${task.xpReward} XP", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (task.refId.isNotBlank()) {
                                IconButton(onClick = { onPlanTask(task) }) { Icon(Icons.Default.PlayCircle, tr("Open task", "ክፈት"), tint = MaterialTheme.colorScheme.primary) }
                            }
                        }
                    }
                }
            }

            // Charts
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("XP activity", "የXP እንቅስቃሴ"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    ChipSelectorRow(listOf(7, 14, 30), s.rangeDays, { "${it}d" }, { d -> d?.let(vm::setRange) })
                }
            }
            if (st != null) {
                item { BarChartCard(st.dailySeries.map { it.date.takeLast(5) to it.totalXp.toFloat() }, p.dailyXpGoal.toFloat()) }
                item {
                    Card {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            IconButton(onClick = { vm.shiftMonth(-1) }) { Icon(Icons.Default.ChevronLeft, tr("Previous month", "ቀዳሚ")) }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(s.month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), fontWeight = FontWeight.Bold)
                                Text("${st.monthXp} XP · ${formatMinutes(st.monthSeconds)}", style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { vm.shiftMonth(1) }) { Icon(Icons.Default.ChevronRight, tr("Next month", "ቀጣይ")) }
                        }
                    }
                }

                item { SectionHeader(tr("Skill accuracy", "የክህሎት ትክክለኛነት"), "የክህሎት ትክክለኛነት") }
                if (st.skillSummaries.isEmpty()) {
                    item { Text(tr("Complete quizzes or lessons to see per-skill accuracy.", "ልምምዶችን ያጠናቅቁ።"), style = MaterialTheme.typography.bodySmall) }
                }
                items(st.skillSummaries, key = { it.skill.name }) { sum ->
                    LinearMeter(
                        sum.accuracyPercent / 100f,
                        if (ui.isAmharicUi) sum.skill.labelAm else sum.skill.labelEn,
                        "${sum.accuracyPercent}% (${sum.correct}/${sum.total} · ${sum.sessions} sessions)",
                        color = if (sum.accuracyPercent >= 75) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                    )
                }

                if (st.weaknesses.isNotEmpty()) {
                    item {
                        SectionHeader(tr("Top focus areas", "ትኩረት የሚፈልጉት"), "ትኩረት", actionLabel = tr("Practice", "ልምምድ"), onAction = onWeaknessQuiz)
                    }
                    items(st.weaknesses.take(5)) { w ->
                        Surface(color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f), shape = RoundedCornerShape(10.dp)) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${w.skill.labelEn} · ${w.displayTopic}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                BilingualBlock(w.recommendationEn, w.recommendationAm, enStyle = MaterialTheme.typography.bodySmall, amStyle = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                if (st.examAttempts.isNotEmpty()) {
                    item { SectionHeader(tr("Recent exam attempts", "የቅርብ ፈተናዎች"), "የቅርብ ፈተናዎች") }
                    items(st.examAttempts.take(6), key = { it.id }) { a ->
                        OutlinedCard {
                            ListItem(
                                headlineContent = { Text(a.examId, maxLines = 1) },
                                supportingContent = { Text("${a.correctCount}/${a.totalQuestions} correct · +${a.xpEarned} XP") },
                                trailingContent = { InfoPill(if (a.passed) Icons.Default.Check else Icons.Default.TrendingUp, "${a.scorePercent}%", if (a.passed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BarChartCard(points: List<Pair<String, Float>>, goal: Float) {
    val maxVal = (points.maxOfOrNull { it.second } ?: 1f).coerceAtLeast(goal).coerceAtLeast(1f)
    val barColor = MaterialTheme.colorScheme.primary
    val goalColor = MaterialTheme.colorScheme.tertiary
    Card {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (points.size <= 14) {
                Row(Modifier.fillMaxWidth().height(130.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                    points.forEach { (label, v) ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (v > 0) Text("${v.toInt()}", style = MaterialTheme.typography.labelSmall)
                            Box(
                                Modifier.fillMaxWidth().fillMaxHeight((v / maxVal).coerceAtLeast(0.04f))
                                    .background(if (goal > 0 && v >= goal) goalColor else barColor, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            )
                            Text(label.takeLast(2), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            } else {
                androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(110.dp)) {
                    val step = size.width / points.size.coerceAtLeast(1)
                    points.forEachIndexed { i, (_, v) ->
                        val h = (v / maxVal) * size.height
                        drawRect(
                            color = if (goal > 0 && v >= goal) goalColor else barColor,
                            topLeft = androidx.compose.ui.geometry.Offset(i * step + 1f, size.height - h),
                            size = androidx.compose.ui.geometry.Size((step - 2f).coerceAtLeast(1f), h)
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(points.firstOrNull()?.first.orEmpty(), style = MaterialTheme.typography.labelSmall)
                    Text(tr("Max ${maxVal.toInt()} XP/day", "ከፍተኛ ${maxVal.toInt()}"), style = MaterialTheme.typography.labelSmall)
                    Text(points.lastOrNull()?.first.orEmpty(), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
fun AchievementsScreen(vm: StatsViewModel, onBack: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val categories = remember(s.achievements) { listOf("ALL", "LOCKED") + s.achievements.map { it.achievement.category }.distinct() }
    val filtered = s.achievements.filter { row ->
        when (s.achievementFilter) {
            "ALL" -> true
            "LOCKED" -> row.unlockedAt == null
            else -> row.achievement.category == s.achievementFilter
        }
    }.sortedWith(compareBy({ it.unlockedAt == null }, { it.achievement.xpReward }))
    val unlockedCount = s.achievements.count { it.unlockedAt != null }

    Scaffold(snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = { AcademyTopBar(tr("Achievements ($unlockedCount/${s.achievements.size})", "ስልማቶች ($unlockedCount/${s.achievements.size})"), tr("Unlocks grant bonus XP once", "እያንዳንዱ ስልማት አንዴ ተጨማሪ XP ይሰጣል"), onBack = onBack) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                ChipSelectorRow(categories, s.achievementFilter, { c -> if (c == "ALL") tr("All", "ሁሉም") else if (c == "LOCKED") tr("In progress", "በሂደት") else c }, { c -> c?.let(vm::setAchievementFilter) })
            }
            items(filtered, key = { it.achievement.id }) { row ->
                val a = row.achievement
                val unlocked = row.unlockedAt != null
                val tint = when (a.tier.uppercase()) {
                    "GOLD" -> MaterialTheme.colorScheme.tertiary
                    "SILVER" -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.secondary
                }
                Card(colors = CardDefaults.cardColors(containerColor = if (unlocked) tint.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(if (unlocked) Icons.Default.EmojiEvents else Icons.Default.LockOutline, null, tint = if (unlocked) tint else MaterialTheme.colorScheme.onSurfaceVariant)
                            Column(Modifier.weight(1f)) {
                                BilingualBlock(a.titleEn, a.titleAm, enStyle = MaterialTheme.typography.titleSmall, enWeight = FontWeight.Bold)
                                Text("${a.category} · ${a.tier} · +${a.xpReward} XP", style = MaterialTheme.typography.labelSmall, color = tint)
                            }
                            Text("${row.progress}/${a.conditionTarget}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        BilingualBlock(a.descriptionEn, a.descriptionAm, enStyle = MaterialTheme.typography.bodySmall, amStyle = MaterialTheme.typography.bodySmall)
                        LinearProgressIndicator(progress = { (row.progress.toFloat() / a.conditionTarget.coerceAtLeast(1)).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}
