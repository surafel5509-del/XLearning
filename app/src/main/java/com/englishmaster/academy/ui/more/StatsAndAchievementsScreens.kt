package com.englishmaster.academy.ui.more

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.domain.engine.analytics.FocusSessionPlanner
import com.englishmaster.academy.domain.model.PlanTask
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.illustrations.IllustrationArt
import com.englishmaster.academy.ui.illustrations.rememberIllustrationSnapshot
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.theme.tr
import com.englishmaster.academy.ui.util.formatMinutes
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatsScreen(
    vm: StatsViewModel,
    onBack: () -> Unit,
    onOpenAchievements: () -> Unit,
    onPlanTask: (PlanTask) -> Unit,
    onWeaknessQuiz: () -> Unit,
    onStartFocus: () -> Unit = {}
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val brand = academyBrand
    val p = s.profile
    val dash = s.dashboard
    val st = s.stats
    val isMaxRank = (dash?.rank?.levelNumber ?: 1) >= 100
    val snackbarHost = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbarHost.showSnackbar(it) } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            AcademyTopBar(
                tr("Progress & Analytics", "እድገትና ትንታኔ"),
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
        val plan = dash.studyPlan
        val planProgress = FocusSessionPlanner.progressOf(plan)

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "rank_hero") {
                AnimatedEntrance(key = "rank_hero") {
                    AcademyHeroCard {
                        OverlineLabel(tr("LEARNER RANK", "የተማሪ ደረጃ"), color = brand.onHeroMuted)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    tr("Level ${dash.rank.levelNumber} · ${dash.rank.titleEn}", "ደረጃ ${dash.rank.levelNumber} · ${dash.rank.titleAm}"),
                                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                                    color = brand.onHero, maxLines = 2
                                )
                                Text(
                                    if (isMaxRank) tr("${p.totalXp} lifetime XP · top rank reached", "${p.totalXp} XP · ከፍተኛ ደረጃ")
                                    else tr("${p.totalXp} XP · ${dash.rank.xpIntoLevel}/${dash.rank.xpForNextLevel} to next rank", "${p.totalXp} XP · ${dash.rank.xpIntoLevel}/${dash.rank.xpForNextLevel}"),
                                    style = MaterialTheme.typography.bodySmall, color = brand.onHeroMuted
                                )
                            }
                            ProgressRing(
                                fraction = dash.rank.fraction,
                                centerText = if (isMaxRank) "MAX" else "${(dash.rank.fraction * 100).toInt()}%",
                                caption = tr("rank", "ደረጃ"),
                                size = 80.dp, color = brand.heroHighlight,
                                trackColor = Color.White.copy(alpha = 0.18f),
                                contentColor = brand.onHero, captionColor = brand.onHeroMuted
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            HeroPill(Icons.Default.LocalFireDepartment, tr("${p.currentStreak}d streak · best ${p.longestStreak}d", "${p.currentStreak} ቀን · ከፍተኛ ${p.longestStreak}"), iconTint = brand.heroHighlight)
                            HeroPill(Icons.Default.Bolt, tr("Today ${dash.todayStat.totalXp}/${p.dailyXpGoal} XP", "ዛሬ ${dash.todayStat.totalXp}/${p.dailyXpGoal} XP"))
                        }
                        HeroButton(
                            text = tr("Open Badge Hall ($unlocked/${s.achievements.size})", "ስልማቶች ($unlocked/${s.achievements.size})"),
                            icon = Icons.Default.WorkspacePremium,
                            primary = false, onClick = onOpenAchievements, modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item(key = "lifetime_metrics") {
                AnimatedEntrance(key = "lifetime_metrics") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile(tr("Study time", "ጊዜ"), formatMinutes(p.totalStudySeconds), Icons.Default.Schedule, Modifier.weight(1f))
                        MetricTile(tr("Active days", "ንቁ ቀናት"), "${st?.totalActiveDays ?: 0}", Icons.Default.EventAvailable, Modifier.weight(1f), MaterialTheme.colorScheme.secondary)
                        MetricTile(tr("Badges", "ስልማቶች"), "$unlocked/${s.achievements.size}", Icons.Default.EmojiEvents, Modifier.weight(1f), MaterialTheme.colorScheme.tertiary, onClick = onOpenAchievements)
                    }
                }
            }

            // This week summary
            item(key = "week_summary") {
                AnimatedEntrance(key = "week_summary") {
                    val goalDays = dash.weekSeries.count { it.totalXp >= p.dailyXpGoal }
                    val activeDays = dash.weekSeries.count { it.totalXp > 0 || it.totalSeconds > 0 }
                    AcademyCard(contentPadding = PaddingValues(16.dp)) {
                        SectionHeader(
                            tr("This week", "በዚህ ሳምንት"), "በዚህ ሳምንት",
                            overlineEn = "WEEKLY SNAPSHOT", overlineAm = "የሳምንት ማጠቃለያ",
                            countText = tr("$goalDays/7 goal days", "$goalDays/7 ግብ ቀናት")
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            SummaryStat(tr("Week XP", "የሳምንት XP"), "${dash.weekXp}", MaterialTheme.colorScheme.primary)
                            SummaryStat(tr("Time", "ጊዜ"), formatMinutes(dash.weekSeconds), MaterialTheme.colorScheme.secondary)
                            SummaryStat(tr("Active", "ንቁ"), "$activeDays/7", MaterialTheme.colorScheme.tertiary)
                        }
                        Spacer(Modifier.height(14.dp))
                        WeeklyActivityStrip(days = dash.weekSeries, today = s.today, dailyXpGoal = p.dailyXpGoal, modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            // Adaptive plan
            item(key = "plan_header") {
                AnimatedEntrance(key = "plan_header") {
                    SectionHeader(
                        tr("Today's adaptive plan", "የዛሬ የጥናት ዕቅድ"), "የዛሬ የጥናት ዕቅድ",
                        overlineEn = "DAILY ROUTINE", overlineAm = "የዕለት መርሃግብር",
                        actionLabel = tr("Regenerate", "እንደገና"), onAction = vm::regeneratePlan
                    )
                }
            }
            if (plan != null) {
                item(key = "plan_summary") {
                    AnimatedEntrance(key = "plan_summary") {
                        AcademyCard(contentPadding = PaddingValues(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                ProgressRing(
                                    fraction = planProgress.taskFraction,
                                    centerText = "${(planProgress.taskFraction * 100).toInt()}%",
                                    size = 60.dp, strokeWidth = 6.dp, color = MaterialTheme.colorScheme.primary
                                )
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        tr("${planProgress.completedTasks}/${planProgress.totalTasks} steps · ${planProgress.completedMinutes}/${planProgress.targetMinutes} min", "${planProgress.completedTasks}/${planProgress.totalTasks} ደረጃዎች · ${planProgress.completedMinutes}/${planProgress.targetMinutes} ደቂቃ"),
                                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2
                                    )
                                    Text(
                                        tr("+${planProgress.completedTaskXp}/${planProgress.plannedXp} planned XP · ${plan.generatedBy}", "+${planProgress.completedTaskXp}/${planProgress.plannedXp} XP"),
                                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2
                                    )
                                }
                                if (!planProgress.isEmpty) {
                                    FilledTonalButton(
                                        onClick = onStartFocus, shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.defaultMinSize(minHeight = 42.dp)
                                    ) {
                                        Icon(Icons.Default.CenterFocusStrong, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(tr("Focus", "ትኩረት"), maxLines = 1)
                                    }
                                }
                            }
                            if (plan.tasks.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                SegmentedSteps(
                                    total = planProgress.totalTasks,
                                    activeIndex = FocusSessionPlanner.safeIndex(plan.tasks, FocusSessionPlanner.initialIndex(plan.tasks)),
                                    completedIndices = plan.tasks.mapIndexedNotNull { i, t -> if (t.completed) i else null }.toSet()
                                )
                            }
                        }
                    }
                }
                items(plan.tasks, key = { it.id }) { task ->
                    val tint = if (task.completed) brand.success else MaterialTheme.colorScheme.primary
                    AcademyCard(
                        onClick = { if (task.refId.isNotBlank()) onPlanTask(task) else vm.toggleTask(task.id) },
                        containerColor = if (task.completed) tint.copy(alpha = if (isDarkSurface()) 0.10f else 0.04f) else MaterialTheme.colorScheme.surface,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = task.completed, onCheckedChange = { vm.toggleTask(task.id) })
                            IconBadge(
                                task.type.taskIcon(), tint = tint, size = 34.dp, iconSize = 18.dp, corner = 10.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                                Text(
                                    if (ui.isAmharicUi) task.titleAm.ifBlank { task.titleEn } else task.titleEn,
                                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    tr("${task.type.labelEn} · ~${task.estimatedMinutes} min · +${task.xpReward} XP", "~${task.estimatedMinutes} ደቂቃ · +${task.xpReward} XP"),
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (task.refId.isNotBlank()) {
                                IconButton(onClick = { onPlanTask(task) }) { Icon(Icons.Default.PlayCircle, tr("Open task", "ክፈት"), tint = MaterialTheme.colorScheme.primary) }
                            }
                        }
                    }
                }
            }

            // Activity charts
            item(key = "range_header") {
                AnimatedEntrance(key = "range_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(
                            tr("XP activity", "የXP እንቅስቃሴ"), "የXP እንቅስቃሴ",
                            overlineEn = "CONSISTENCY TREND", overlineAm = "የቀጣይነት አዝማሚያ"
                        )
                        ChipSelectorRow(listOf(7, 14, 30, 90), s.rangeDays, { tr("${it} days", "${it} ቀናት") }, { d -> d?.let(vm::setRange) })
                    }
                }
            }
            if (st != null) {
                val rangeXp = st.dailySeries.sumOf { it.totalXp }
                val rangeSecs = st.dailySeries.sumOf { it.totalSeconds }
                val rangeActive = st.dailySeries.count { it.totalXp > 0 || it.totalSeconds > 0 }
                val avgXp = if (rangeActive > 0) rangeXp / rangeActive else 0L
                item(key = "range_totals") {
                    AnimatedEntrance(key = "range_totals") {
                        AcademyCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, contentPadding = PaddingValues(14.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                SummaryStat(tr("Range XP", "የ${s.rangeDays} ቀን XP"), "$rangeXp", MaterialTheme.colorScheme.primary)
                                SummaryStat(tr("Time", "ጊዜ"), formatMinutes(rangeSecs), MaterialTheme.colorScheme.secondary)
                                SummaryStat(tr("Active", "ንቁ"), "$rangeActive/${s.rangeDays}d", MaterialTheme.colorScheme.tertiary)
                                SummaryStat(tr("Avg/active", "አማካይ"), "$avgXp XP", MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                item(key = "bar_chart") { BarChartCard(st.dailySeries.map { it.date.takeLast(5) to it.totalXp.toFloat() }, p.dailyXpGoal.toFloat()) }
                item(key = "month_card") {
                    AnimatedEntrance(key = "month_card") {
                        AcademyCard(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                IconButton(onClick = { vm.shiftMonth(-1) }) { Icon(Icons.Default.ChevronLeft, tr("Previous month", "የቀድሞ ወር")) }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    OverlineLabel(tr("MONTHLY TOTAL", "የወር ድምር"))
                                    Text(s.month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), fontWeight = FontWeight.Bold)
                                    Text(
                                        tr("${st.monthXp} XP · ${formatMinutes(st.monthSeconds)} · ${st.gamesWon}/${st.gamesPlayed} games won", "${st.monthXp} XP · ${formatMinutes(st.monthSeconds)} · ${st.gamesWon}/${st.gamesPlayed} ጨዋታ"),
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                                    )
                                }
                                IconButton(onClick = { vm.shiftMonth(1) }) { Icon(Icons.Default.ChevronRight, tr("Next month", "ቀጣይ ወር")) }
                            }
                        }
                    }
                }

                item { SectionHeader(tr("Skill mastery", "የክህሎት ብቃት"), "የክህሎት ብቃት", overlineEn = "9 SKILLS", overlineAm = "9 ክህሎቶች") }
                if (st.skillSummaries.isEmpty()) {
                    item {
                        AnimatedEntrance(key = "StatsAndAchievementsScreens_266") {
                            StatusBanner(
                                icon = Icons.Default.QueryStats,
                                title = tr("No scored answers yet", "እስካሁን የተመዘኑ መልሶች የሉም"),
                                body = tr("Finish a quiz, reading or listening check to unlock per-skill accuracy.", "ፈተና፣ ንባብ ወይም ማዳመጥ ያጠናቅቁ።"),
                                tint = brand.info
                            )
                        }
                    }
                } else {
                    item(key = "skills_grid") {
                        AnimatedEntrance(key = "skills_grid") {
                            AcademyCard(contentPadding = PaddingValues(16.dp)) {
                                val ordered = st.skillSummaries.sortedByDescending { it.accuracyPercent }
                                ordered.forEachIndexed { idx, sum ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        IconBadge(sum.skill.skillIcon(), size = 30.dp, iconSize = 16.dp, corner = 9.dp, tint = MaterialTheme.colorScheme.primary)
                                        LinearMeter(
                                            sum.accuracyPercent / 100f,
                                            if (ui.isAmharicUi) sum.skill.labelAm else sum.skill.labelEn,
                                            "${sum.accuracyPercent}% · ${sum.correct}/${sum.total} · ${sum.sessions}",
                                            color = if (sum.accuracyPercent >= 75) brand.success else if (sum.accuracyPercent >= 50) MaterialTheme.colorScheme.primary else brand.warning,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (idx < ordered.lastIndex) Spacer(Modifier.height(12.dp))
                                }
                            }
                        }
                    }
                }

                if (st.weaknesses.isNotEmpty()) {
                    item {
                        AnimatedEntrance(key = "StatsAndAchievementsScreens_296") {
                            SectionHeader(tr("Top focus areas", "ትኩረት የሚፈልጉት"), "ትኩረት የሚፈልጉት", overlineEn = "ADAPTIVE COACHING", overlineAm = "ምክር", actionLabel = tr("Repair quiz", "ልምምድ"), onAction = onWeaknessQuiz)
                        }
                    }
                    items(st.weaknesses.take(5), key = { it.topicTag + it.skill.name }) { w ->
                        Surface(
                            color = brand.warningContainer.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, brand.warning.copy(alpha = 0.25f)),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(w.skill.skillIcon(), null, tint = brand.onWarningContainer, modifier = Modifier.size(18.dp))
                                    Text(
                                        "${if (ui.isAmharicUi) w.skill.labelAm else w.skill.labelEn} · ${w.displayTopic}",
                                        fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium,
                                        color = brand.onWarningContainer, modifier = Modifier.weight(1f)
                                    )
                                    Text("${(w.errorRate * 100).toInt()}% · ${w.occurrences}×", style = MaterialTheme.typography.labelMedium, color = brand.onWarningContainer, maxLines = 1)
                                }
                                BilingualBlock(w.recommendationEn, w.recommendationAm, enStyle = MaterialTheme.typography.bodySmall, amStyle = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                if (st.examAttempts.isNotEmpty()) {
                    val best = st.examAttempts.maxOf { it.scorePercent }
                    val passes = st.examAttempts.count { it.passed }
                    item {
                        AnimatedEntrance(key = "StatsAndAchievementsScreens_324") {
                            SectionHeader(
                                tr("Exam record", "የፈተና ውጤት"), "የፈተና ውጤት",
                                overlineEn = "BEST $best% · $passes PASSES", overlineAm = "ከፍተኛ $best%"
                            )
                        }
                    }
                    items(st.examAttempts.take(6), key = { it.id }) { a ->
                        AcademyCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                leadingContent = {
                                    IconBadge(
                                        if (a.passed) Icons.Default.Verified else Icons.Default.FactCheck,
                                        tint = if (a.passed) brand.success else MaterialTheme.colorScheme.primary,
                                        size = 36.dp, iconSize = 20.dp, corner = 11.dp
                                    )
                                },
                                headlineContent = { Text(a.examId, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold) },
                                supportingContent = { Text("${a.correctCount}/${a.totalQuestions} · +${a.xpEarned} XP", maxLines = 1) },
                                trailingContent = { InfoPill(if (a.passed) Icons.Default.Check else Icons.Default.TrendingUp, "${a.scorePercent}%", if (a.passed) brand.success else MaterialTheme.colorScheme.tertiary) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryStat(label: String, value: String, tint: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = tint, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
fun BarChartCard(points: List<Pair<String, Float>>, goal: Float) {
    val maxVal = (points.maxOfOrNull { it.second } ?: 1f).coerceAtLeast(goal).coerceAtLeast(1f)
    val barColor = MaterialTheme.colorScheme.primary
    val goalColor = MaterialTheme.colorScheme.tertiary
    val goalLine = academyBrand.warning
    val axisColor = MaterialTheme.colorScheme.onSurfaceVariant
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    AcademyCard(contentPadding = PaddingValues(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Peak ${maxVal.toInt()} XP", "ከፍተኛ ${maxVal.toInt()} XP"), style = MaterialTheme.typography.labelMedium, color = axisColor)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(width = 12.dp, height = 2.dp).background(goalLine))
                Text(tr("Goal ${goal.toInt()}", "ግብ ${goal.toInt()}"), style = MaterialTheme.typography.labelSmall, color = axisColor)
            }
        }
        Spacer(Modifier.height(10.dp))
        if (points.size <= 14) {
            Box {
                if (goal > 0) {
                    val topOffset = 132.dp * (1f - (goal / maxVal).coerceIn(0f, 1f))
                    Box(
                        Modifier.fillMaxWidth().padding(top = topOffset).height(1.dp)
                            .background(goalLine.copy(alpha = 0.65f))
                    )
                }
                Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                    points.forEach { (label, v) ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.height(132.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                                if (v > 0) {
                                    Text(
                                        "${v.toInt()}", style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1, modifier = Modifier.align(Alignment.TopCenter)
                                    )
                                }
                                val h = (v / maxVal).coerceIn(0f, 0.92f)
                                Box(
                                    Modifier.fillMaxWidth().align(Alignment.BottomCenter)
                                        .fillMaxHeight(if (v > 0) h.coerceAtLeast(0.05f) else 0.03f)
                                        .background(
                                            if (v <= 0f) track else if (goal > 0 && v >= goal) goalColor else barColor,
                                            RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp, bottomStart = 2.dp, bottomEnd = 2.dp)
                                        )
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(label.takeLast(2), style = MaterialTheme.typography.labelSmall, color = axisColor, maxLines = 1)
                        }
                    }
                }
            }
        } else {
            androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(126.dp)) {
                val step = size.width / points.size.coerceAtLeast(1)
                if (goal > 0) {
                    val gy = size.height - (goal / maxVal).coerceIn(0f, 1f) * size.height
                    val dashW = 6.dp.toPx()
                    var x = 0f
                    while (x < size.width) {
                        drawLine(goalLine.copy(alpha = 0.7f), androidx.compose.ui.geometry.Offset(x, gy), androidx.compose.ui.geometry.Offset((x + dashW).coerceAtMost(size.width), gy), strokeWidth = 1.5.dp.toPx())
                        x += dashW * 2f
                    }
                }
                points.forEachIndexed { i, (_, v) ->
                    val h = ((v / maxVal).coerceIn(0f, 1f) * size.height).coerceAtLeast(if (v > 0) 3.dp.toPx() else 2.dp.toPx())
                    drawRoundRect(
                        color = if (v <= 0f) track else if (goal > 0 && v >= goal) goalColor else barColor,
                        topLeft = androidx.compose.ui.geometry.Offset(i * step + 1f, size.height - h),
                        size = androidx.compose.ui.geometry.Size((step - 2f).coerceAtLeast(1f), h),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx())
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(points.firstOrNull()?.first.orEmpty(), style = MaterialTheme.typography.labelSmall, color = axisColor)
                Text("${points.size} ${tr("days", "ቀናት")}", style = MaterialTheme.typography.labelSmall, color = axisColor)
                Text(points.lastOrNull()?.first.orEmpty(), style = MaterialTheme.typography.labelSmall, color = axisColor)
            }
        }
    }
}

private data class TierStyle(val labelEn: String, val labelAm: String, val color: Color)

@Composable
private fun tierStyle(tier: String): TierStyle {
    val dark = isDarkSurface()
    return when (tier.uppercase()) {
        "PLATINUM" -> TierStyle("Platinum", "ፕላቲነም", if (dark) Color(0xFF67E8F9) else Color(0xFF0E7490))
        "GOLD" -> TierStyle("Gold", "ወርቅ", if (dark) Color(0xFFFCD34D) else Color(0xFFB45309))
        "SILVER" -> TierStyle("Silver", "ብር", if (dark) Color(0xFFE2E8F0) else Color(0xFF475569))
        else -> TierStyle("Bronze", "ነሐስ", if (dark) Color(0xFFFDBA74) else Color(0xFF9A3412))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AchievementsScreen(vm: StatsViewModel, onBack: () -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val brand = academyBrand
    val categories = remember(s.achievements) { listOf("ALL", "UNLOCKED", "LOCKED") + s.achievements.map { it.achievement.category }.distinct().sorted() }
    val filtered = remember(s.achievements, s.achievementFilter) {
        s.achievements.filter { row ->
            when (s.achievementFilter) {
                "ALL" -> true
                "UNLOCKED" -> row.unlockedAt != null
                "LOCKED" -> row.unlockedAt == null
                else -> row.achievement.category == s.achievementFilter
            }
        }.sortedWith(compareBy({ it.unlockedAt == null }, { tierOrder(it.achievement.tier) }, { it.progress.toFloat() / it.achievement.conditionTarget.coerceAtLeast(1) * -1f }))
    }
    val unlockedCount = s.achievements.count { it.unlockedAt != null }
    val fraction = if (s.achievements.isNotEmpty()) unlockedCount.toFloat() / s.achievements.size else 0f
    val earnedXp = s.achievements.filter { it.unlockedAt != null }.sumOf { it.achievement.xpReward }
    val totalXp = s.achievements.sumOf { it.achievement.xpReward }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = {
            AcademyTopBar(
                tr("Badge Hall", "የስልማት አዳራሽ"),
                tr("$unlockedCount of ${s.achievements.size} unlocked", "$unlockedCount ከ${s.achievements.size} ተከፍተዋል"),
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "ach_hero") {
                AnimatedEntrance(key = "ach_hero") {
                    val achArt = rememberIllustrationSnapshot()
                    AcademyHeroCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            OverlineLabel(tr("MILESTONES & MASTERY", "ምልክቶች እና ብቃት"), color = brand.onHeroMuted)
                            achArt.reward(100)?.let { star ->
                                IllustrationArt(
                                    item = star,
                                    modifier = Modifier.size(44.dp),
                                    targetPx = 160,
                                    corner = 14.dp,
                                    showHalo = false
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    tr("$unlockedCount badges earned", "$unlockedCount ስልማቶች ተገኝተዋል"),
                                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = brand.onHero
                                )
                                Text(
                                    tr("+$earnedXp of $totalXp bonus XP claimed · each badge awards once", "+$earnedXp ከ$totalXp ተጨማሪ XP · እያንዳንዱ አንድ ጊዜ"),
                                    style = MaterialTheme.typography.bodySmall, color = brand.onHeroMuted
                                )
                            }
                            ProgressRing(
                                fraction = fraction,
                                centerText = "$unlockedCount",
                                caption = "/${s.achievements.size}",
                                size = 78.dp, color = brand.heroHighlight,
                                trackColor = Color.White.copy(alpha = 0.18f),
                                contentColor = brand.onHero, captionColor = brand.onHeroMuted
                            )
                        }
                    }
                }
            }
            item(key = "tier_strip") {
                AnimatedEntrance(key = "tier_strip") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("BRONZE", "SILVER", "GOLD", "PLATINUM").forEach { tier ->
                            val rows = s.achievements.filter { it.achievement.tier.equals(tier, ignoreCase = true) }
                            val done = rows.count { it.unlockedAt != null }
                            val ts = tierStyle(tier)
                            Surface(
                                modifier = Modifier.weight(1f),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, ts.color.copy(alpha = 0.35f)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(Modifier.padding(vertical = 10.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("$done/${rows.size}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ts.color)
                                    Text(if (ui.isAmharicUi) ts.labelAm else ts.labelEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
            item(key = "ach_filters") {
                AnimatedEntrance(key = "ach_filters") {
                    ChipSelectorRow(
                        categories, s.achievementFilter,
                        label = { c ->
                            when (c) {
                                "ALL" -> tr("All (${s.achievements.size})", "ሁሉም (${s.achievements.size})")
                                "UNLOCKED" -> tr("Earned ($unlockedCount)", "የተገኙ ($unlockedCount)")
                                "LOCKED" -> tr("In progress (${s.achievements.size - unlockedCount})", "በሂደት (${s.achievements.size - unlockedCount})")
                                else -> c.lowercase().replaceFirstChar { it.uppercase() }
                            }
                        },
                        onSelect = { c -> c?.let(vm::setAchievementFilter) }
                    )
                }
            }
            if (filtered.isEmpty()) {
                item { EmptyStateCard(title = tr("No badges in this filter yet", "በዚህ ምድብ ገና ስልማት የለም"), body = tr("Keep studying to unlock your next milestone.", "ለማግኘት መማርዎን ይቀጥሉ።"), icon = Icons.Default.EmojiEvents) }
            }
            items(filtered, key = { it.achievement.id }) { row ->
                val a = row.achievement
                val unlocked = row.unlockedAt != null
                val ts = tierStyle(a.tier)
                val target = a.conditionTarget.coerceAtLeast(1)
                val frac = (row.progress.toFloat() / target).coerceIn(0f, 1f)
                AcademyCard(
                    containerColor = if (unlocked) ts.color.copy(alpha = if (isDarkSurface()) 0.14f else 0.07f) else MaterialTheme.colorScheme.surface,
                    borderColor = if (unlocked) ts.color.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        IconBadge(
                            icon = if (unlocked) Icons.Default.EmojiEvents else Icons.Default.Lock,
                            tint = if (unlocked) ts.color else MaterialTheme.colorScheme.onSurfaceVariant,
                            containerColor = if (unlocked) ts.color.copy(alpha = if (isDarkSurface()) 0.20f else 0.12f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                            size = 44.dp, iconSize = 24.dp, corner = 14.dp
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                if (ui.isAmharicUi) a.titleAm.ifBlank { a.titleEn } else a.titleEn,
                                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2
                            )
                            if (!ui.isAmharicUi && ui.showAmharic && a.titleAm.isNotBlank()) {
                                Text(a.titleAm, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Surface(color = ts.color.copy(alpha = if (isDarkSurface()) 0.20f else 0.12f), shape = RoundedCornerShape(8.dp)) {
                            Text(
                                "+${a.xpReward} XP", color = ts.color, style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (ui.isAmharicUi) a.descriptionAm.ifBlank { a.descriptionEn } else a.descriptionEn,
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    LinearMeter(
                        fraction = frac,
                        label = tr("${if (ui.isAmharicUi) ts.labelAm else ts.labelEn} · ${a.category.lowercase().replaceFirstChar { it.uppercase() }}", if (ui.isAmharicUi) ts.labelAm else ts.labelEn),
                        valueText = if (unlocked) tr("Unlocked", "ተከፍቷል") else "${row.progress.coerceAtMost(target)}/$target",
                        color = if (unlocked) ts.color else MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

private fun tierOrder(tier: String) = when (tier.uppercase()) {
    "PLATINUM" -> 0
    "GOLD" -> 1
    "SILVER" -> 2
    else -> 3
}
