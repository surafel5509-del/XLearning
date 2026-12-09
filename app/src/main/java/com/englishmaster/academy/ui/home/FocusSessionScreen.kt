@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.englishmaster.academy.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.domain.model.PlanTask
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.theme.tr
import com.englishmaster.academy.ui.util.formatClock

@Composable
fun FocusSessionScreen(
    vm: FocusSessionViewModel,
    onBack: () -> Unit,
    onOpenTask: (PlanTask) -> Unit,
    onOpenDaily: () -> Unit,
    onOpenStats: () -> Unit
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val task = s.currentTask
    val prog = s.progress
    val brand = academyBrand

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = {
            AcademyTopBar(
                title = tr("Focus Session", "የትኩረት ክፍለ ጊዜ"),
                subtitle = s.profile?.let {
                    "${it.currentLevel.shortLabel} · ${formatClock(s.elapsedSeconds)} · ${prog.completedTasks}/${prog.totalTasks} ${tr("done", "ተጠናቅቀዋል")}"
                } ?: tr("Guided daily plan", "የተመራ የዕለት እቅድ"),
                onBack = onBack,
                actions = {
                    if (!s.finished && task != null) {
                        IconButton(
                            onClick = vm::togglePause,
                            modifier = Modifier.testTag("focus_pause_toggle")
                        ) {
                            Icon(
                                if (s.running && s.started) AcademyBoldIcons.Pause else AcademyBoldIcons.Play,
                                contentDescription = if (s.running && s.started) tr("Pause timer", "አቁም") else tr("Resume timer", "ቀጥል")
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (!s.loading && task != null) {
                if (s.finished) {
                    AcademyBottomActionBar {
                        AcademyPrimaryButton(
                            text = tr("Back to dashboard", "ወደ ዋና ገጽ ተመለስ"),
                            icon = AcademyBoldIcons.Home,
                            tone = VibrantTone.BLUE,
                            onClick = onBack,
                            modifier = Modifier.fillMaxWidth().testTag("focus_finish_back")
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (!prog.allComplete && s.remainingCount > 0) {
                                OutlineChunkyButton(
                                    text = tr("Resume (${s.remainingCount})", "ቀጥል (${s.remainingCount})"),
                                    onClick = vm::resumeRemaining,
                                    tone = VibrantTone.VIOLET,
                                    minHeight = 44.dp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            ColorfulChunkyButton(
                                text = tr("Daily challenge", "የዕለቱ ፈተና"),
                                onClick = onOpenDaily,
                                tone = VibrantTone.SUNNY,
                                icon = AcademyBoldIcons.Bolt,
                                minHeight = 44.dp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    val isLastOpen = s.remainingCount <= 1 && !task.completed
                    AcademyBottomActionBar {
                        AcademyPrimaryButton(
                            text = when {
                                task.completed -> tr("Next task", "ቀጣይ ተግባር")
                                isLastOpen -> tr("Complete & finish", "ጨርስና አጠናቅቅ")
                                else -> tr("Mark done & next", "ተጠናቅቋል · ቀጣይ")
                            },
                            icon = AcademyBoldIcons.Check,
                            tone = if (task.completed) VibrantTone.BLUE else VibrantTone.LIME,
                            onClick = vm::completeCurrentAndAdvance,
                            loading = s.updatingTask,
                            modifier = Modifier.fillMaxWidth().testTag("focus_complete_next")
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlineChunkyButton(
                                text = tr("Open activity", "ተግባሩን ክፈት"),
                                onClick = { onOpenTask(task) },
                                tone = VibrantTone.BLUE,
                                icon = AcademyBoldIcons.Play,
                                minHeight = 44.dp,
                                testTag = "focus_open_activity",
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = vm::skipCurrent, enabled = !s.updatingTask, modifier = Modifier.testTag("focus_skip")) {
                                Text(tr("Skip", "ዝለል"), maxLines = 1)
                            }
                            TextButton(onClick = vm::showSummary, enabled = !s.updatingTask) {
                                Text(tr("Summary", "ማጠቃለያ"), maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        when {
            s.loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            s.profile == null -> Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                EmptyStateCard(
                    tr("No active learner profile", "ንቁ መገለጫ የለም"),
                    tr("Create or select a learner profile to build your guided focus plan.", "የተመራ እቅድ ለማውጣት መገለጫ ይፍጠሩ ወይም ይምረጡ።"),
                    actionLabel = tr("Back", "ተመለስ"), onAction = onBack
                )
            }
            s.error != null && task == null -> Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                ErrorBanner(s.error!!, onRetry = { vm.refresh(initial = true) })
            }
            task == null -> Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                EmptyStateCard(
                    tr("Your focus plan is empty", "የትኩረት እቅድዎ ባዶ ነው"),
                    tr("Open Progress & Study Plan to generate a fresh plan from your goals and weaknesses.", "ከግብዎና ድክመትዎ አዲስ እቅድ ለማውጣት ሪፖርትና ዕቅድ ይክፈቱ።"),
                    icon = Icons.Default.Checklist,
                    actionLabel = tr("Open study plan", "ዕቅድ ክፈት"), onAction = onOpenStats
                )
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).testTag("focus_session_root"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (s.finished) {
                    item {
                        AnimatedEntrance(key = "FocusSessionScreen_172") {
                            AcademyHeroCard {
                                OverlineLabel(
                                    tr("SESSION SUMMARY", "የክፍለ ጊዜ ማጠቃለያ"),
                                    color = brand.onHeroMuted
                                )
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            if (prog.allComplete) tr("Today's plan complete!", "የዛሬው እቅድ ተጠናቅቋል!")
                                            else tr("Great focus block!", "ጥሩ የትኩረት ጊዜ!"),
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = brand.onHero
                                        )
                                        Text(
                                            tr(
                                                "${s.completedThisSession.size} tasks checked this session · ${formatClock(s.elapsedSeconds)} focused",
                                                "በዚህ ክፍለ ጊዜ ${s.completedThisSession.size} ተግባራት · ${formatClock(s.elapsedSeconds)} ትኩረት"
                                            ),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = brand.onHeroMuted
                                        )
                                    }
                                    ProgressRing(
                                        fraction = prog.taskFraction,
                                        centerText = "${(prog.taskFraction * 100).toInt()}%",
                                        caption = tr("plan", "እቅድ"),
                                        size = 78.dp,
                                        color = brand.heroHighlight,
                                        trackColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.18f),
                                        contentColor = brand.onHero,
                                        captionColor = brand.onHeroMuted
                                    )
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    HeroPill(AcademyBoldIcons.Check, "${prog.completedTasks}/${prog.totalTasks} ${tr("tasks", "ተግባራት")}")
                                    HeroPill(AcademyBoldIcons.Clock, "${prog.completedMinutes}/${prog.targetMinutes}m", iconTint = brand.onHero)
                                    HeroPill(AcademyBoldIcons.Bolt, tr("${s.todayXp}/${s.dailyXpGoal} XP today", "ዛሬ ${s.todayXp}/${s.dailyXpGoal} XP"))
                                }
                            }
                        }
                    }
                    if (s.todayXp < s.dailyXpGoal && prog.allComplete) {
                        item {
                            AnimatedEntrance(key = "FocusSessionScreen_215") {
                                StatusBanner(
                                    icon = Icons.Default.TrackChanges,
                                    title = tr("Keep your daily XP goal moving", "የዕለት XP ግብዎን ይቀጥሉ"),
                                    body = tr(
                                        "Plan check-offs organize study; XP comes from finished lessons, reviews, quizzes and games. Try the 10-question Daily Challenge next.",
                                        "የእቅድ ምልክቶች ጥናትን ያደራጃሉ፤ XP ከተጠናቀቁ ትምህርቶች፣ ድግግሞሾችና ፈተናዎች ይገኛል። የዕለቱን ፈተና ይሞክሩ።"
                                    ),
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    actionLabel = tr("Play", "ጫወት"),
                                    onAction = onOpenDaily
                                )
                            }
                        }
                    }
                    item {
                        AnimatedEntrance(key = "FocusSessionScreen_229") {
                            SectionHeader(
                                tr("Plan breakdown", "የእቅድ ዝርዝር"), "የእቅድ ዝርዝር",
                                countText = "${prog.completedTasks}/${prog.totalTasks}"
                            )
                        }
                    }
                    itemsIndexed(s.tasks, key = { _, t -> t.id }) { idx, t ->
                        FocusQueueRow(
                            task = t,
                            isCurrent = idx == s.currentIndex,
                            enabled = !s.updatingTask,
                            onSelect = { vm.selectTask(idx) },
                            onToggle = { vm.toggleTask(t) }
                        )
                    }
                } else {
                    item {
                        AnimatedEntrance(key = "FocusSessionScreen_245") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SegmentedSteps(
                                    total = s.tasks.size,
                                    activeIndex = s.currentIndex,
                                    completedIndices = s.tasks.mapIndexedNotNull { i, t -> if (t.completed) i else null }.toSet()
                                )
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        tr("Step ${s.currentIndex + 1} of ${s.tasks.size}", "ደረጃ ${s.currentIndex + 1} ከ${s.tasks.size}"),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!s.started || !s.running) {
                                        InfoPill(
                                            if (!s.started) Icons.Default.PlayArrow else Icons.Default.Pause,
                                            if (!s.started) tr("Ready", "ዝግጁ") else tr("Paused", "ተቆምቷል"),
                                            tint = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                    InfoPill(
                                        Icons.Default.Timer,
                                        formatClock(s.elapsedSeconds),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    item {
                        AnimatedEntrance(key = "FocusSessionScreen_275") {
                            AcademyCard(
                                containerColor = MaterialTheme.colorScheme.surface,
                                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                contentPadding = PaddingValues(18.dp)
                            ) {
                                val activeTone = focusQueueTones[Math.floorMod(s.currentIndex, focusQueueTones.size)]
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    VibrantIconBadge(task.type.taskIcon(), activeTone, size = 50.dp, filled = task.completed)
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        OverlineLabel(tr(task.type.labelEn, task.type.labelAm))
                                        Text(
                                            tr("~${task.estimatedMinutes} min · +${task.xpReward} XP planned", "~${task.estimatedMinutes} ደቂቃ · +${task.xpReward} XP"),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (task.completed) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = tr("Completed", "ተጠናቅቋል"), tint = brand.success)
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    if (ui.isAmharicUi) task.titleAm.ifBlank { task.titleEn } else task.titleEn,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (ui.showAmharic && !ui.isAmharicUi && task.titleAm.isNotBlank() && task.titleAm != task.titleEn) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        task.titleAm,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                                val (hintEn, hintAm) = planTaskFocusHint(task.type)
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(
                                            Icons.Default.Lightbulb, contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            tr(hintEn, hintAm),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        AnimatedEntrance(key = "FocusSessionScreen_332") {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MetricTile(
                                    title = tr("Plan left", "የቀረ"),
                                    value = "${s.remainingCount}",
                                    icon = Icons.Default.Checklist,
                                    modifier = Modifier.weight(1f),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                MetricTile(
                                    title = tr("Today's XP", "የዛሬ XP"),
                                    value = "${s.todayXp}/${s.dailyXpGoal}",
                                    icon = Icons.Default.Bolt,
                                    modifier = Modifier.weight(1f),
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                    }

                    item {
                        AnimatedEntrance(key = "FocusSessionScreen_351") {
                            SectionHeader(
                                tr("Up next in your plan", "በእቅድዎ የሚቀጥሉ"), "በእቅድዎ የሚቀጥሉ",
                                overlineEn = "QUEUE", overlineAm = "ተራ",
                                countText = "${prog.completedTasks}/${prog.totalTasks}"
                            )
                        }
                    }
                    itemsIndexed(s.tasks, key = { _, t -> t.id }) { idx, t ->
                        FocusQueueRow(
                            task = t,
                            isCurrent = idx == s.currentIndex,
                            enabled = !s.updatingTask,
                            onSelect = { vm.selectTask(idx) },
                            onToggle = { vm.toggleTask(t) }
                        )
                    }
                }
            }
        }
    }
}

private val focusQueueTones = listOf(VibrantTone.BLUE, VibrantTone.GREEN, VibrantTone.TANGERINE, VibrantTone.VIOLET)

@Composable
private fun FocusQueueRow(
    task: PlanTask,
    isCurrent: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
    onToggle: () -> Unit
) {
    val ui = LocalAcademyUi.current
    Surface(
        onClick = onSelect,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDarkSurface()) 0.35f else 0.38f)
            else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Checkbox(
                checked = task.completed,
                onCheckedChange = { onToggle() },
                enabled = enabled
            )
            VibrantIconBadge(
                icon = task.type.taskIcon(),
                tone = if (task.completed) VibrantTone.GREEN
                    else focusQueueTones[Math.floorMod(task.id.hashCode(), focusQueueTones.size)],
                size = 36.dp,
                filled = task.completed
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (ui.isAmharicUi) task.titleAm.ifBlank { task.titleEn } else task.titleEn,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isCurrent && !task.completed) FontWeight.Bold else FontWeight.Medium,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${task.estimatedMinutes}m · +${task.xpReward} XP",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            if (isCurrent) {
                TonePill(tr("Now", "አሁን"), VibrantTone.TANGERINE, filled = true)
            } else {
                Icon(
                    if (task.completed) Icons.Default.CheckCircle else Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = if (task.completed) academyBrand.success else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
