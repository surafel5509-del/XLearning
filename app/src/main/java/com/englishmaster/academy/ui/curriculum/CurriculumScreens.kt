@file:OptIn(ExperimentalLayoutApi::class)

package com.englishmaster.academy.ui.curriculum

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.ContentTrack
import com.englishmaster.academy.domain.model.ContentBlock
import com.englishmaster.academy.domain.model.Lesson
import com.englishmaster.academy.domain.model.ProgressStatus
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.accentColor
import com.englishmaster.academy.ui.theme.badgeContentColor
import com.englishmaster.academy.ui.theme.tr
import com.englishmaster.academy.ui.util.formatClock

@Composable
fun LearnHubScreen(
    vm: LearnHubViewModel,
    onOpenLevel: (String) -> Unit,
    onOpenTrack: (ContentTrack) -> Unit,
    onOpenGrammar: () -> Unit,
    onOpenPronunciation: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenDictionary: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenLesson: (String) -> Unit = {},
    onOpenPictures: () -> Unit = {}
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val brand = com.englishmaster.academy.ui.theme.academyBrand

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = {
            AcademyTopBar(
                tr("Learn", "ተማር"),
                tr("CEFR Pre-A1 → C2 & career academies", "CEFR Pre-A1 → C2 እና የሙያ አካዳሚዎች"),
                actions = {
                    IconButton(onClick = onOpenDictionary) { Icon(Icons.Default.Book, tr("Dictionary", "መዝገበ ቃላት")) }
                    IconButton(onClick = onOpenSearch) { Icon(Icons.Default.Search, tr("Search", "ፈልግ")) }
                }
            )
        }
    ) { padding ->
        if (state.loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        val active = state.activeLevel
        val target = state.targetLevel
        val next = state.nextLesson
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (state.error != null) {
                item { ErrorBanner(state.error!!, onRetry = vm::refresh) }
            }
            item(key = "learn_hero") {
                AcademyHeroCard {
                    OverlineLabel(tr("YOUR CEFR PATHWAY", "የCEFR መንገድዎ"), color = brand.onHeroMuted)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                tr(
                                    "${active.shortLabel} ${active.titleEn} → ${target.shortLabel}",
                                    "${active.shortLabel} ${active.titleAm} → ${target.shortLabel}"
                                ),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = brand.onHero,
                                maxLines = 2
                            )
                            Text(
                                tr(
                                    "${state.totalCompletedCore} of ${state.totalCoreLessons} core lessons completed across your path",
                                    "ከ${state.totalCoreLessons} ዋና ትምህርቶች ${state.totalCompletedCore} ተጠናቅቀዋል"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = brand.onHeroMuted
                            )
                        }
                        ProgressRing(
                            fraction = state.overallCoreFraction,
                            centerText = "${(state.overallCoreFraction * 100).toInt()}%",
                            caption = tr("core", "ዋና"),
                            size = 80.dp,
                            color = brand.heroHighlight,
                            trackColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.18f),
                            contentColor = brand.onHero,
                            captionColor = brand.onHeroMuted
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        HeroPill(Icons.Default.School, tr("7 CEFR levels", "7 ደረጃዎች"), iconTint = brand.onHero)
                        HeroPill(Icons.Default.BusinessCenter, tr("4 career academies", "4 የሙያ አካዳሚዎች"), iconTint = brand.onHero)
                        HeroPill(Icons.Default.CloudOff, tr("100% offline", "100% ከመስመር ውጭ"))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HeroButton(
                            text = if (next != null) tr("Resume Lesson ${next.lessonNumber}", "ትምህርት ${next.lessonNumber} ቀጥል") else tr("Open level map", "ካርታ ክፈት"),
                            icon = Icons.Default.PlayArrow,
                            onClick = { if (next != null) onOpenLesson(next.id) else onOpenLevel(active.code) },
                            modifier = Modifier.weight(1.2f)
                        )
                        HeroButton(
                            text = tr("${active.shortLabel} map", "${active.shortLabel} ካርታ"),
                            icon = Icons.Default.Map,
                            primary = false,
                            onClick = { onOpenLevel(active.code) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item(key = "journey") {
                AcademyCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                        Column(Modifier.weight(1f)) {
                            OverlineLabel(tr("PROGRESSION", "እድገት"))
                            Text(tr("Pre-A1 to C2 journey", "ከPre-A1 እስከ C2"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        InfoPill(Icons.Default.Flag, tr("Goal ${target.shortLabel}", "ግብ ${target.shortLabel}"), tint = MaterialTheme.colorScheme.tertiary)
                    }
                    Spacer(Modifier.height(10.dp))
                    CefrJourneyStepper(
                        items = CefrLevel.entries.map { lv ->
                            val sum = state.levels.firstOrNull { it.entity.code == lv.code }
                            LevelJourneyItem(
                                level = lv,
                                completed = sum?.completed ?: 0,
                                total = sum?.total ?: 0,
                                isCurrent = lv == active,
                                isTarget = lv == target
                            )
                        },
                        onOpenLevel = onOpenLevel
                    )
                }
            }

            item {
                SectionHeader(
                    tr("Core CEFR Curriculum", "ዋና የCEFR ሥርዓተ ትምህርት"), "ዋና የCEFR ሥርዓተ ትምህርት",
                    overlineEn = "STRUCTURED COURSES", overlineAm = "የተዋቀሩ ኮርሶች",
                    countText = "${state.totalCompletedCore}/${state.totalCoreLessons}"
                )
            }
            items(state.levels, key = { it.entity.code }) { summary ->
                val lv = com.englishmaster.academy.core.common.CefrLevel.fromCode(summary.entity.code)
                val e = summary.entity
                val isCurrent = lv == active
                val isTarget = lv == target
                val tint = lv.badgeContentColor()
                val fraction = if (summary.total > 0) summary.completed.toFloat() / summary.total else 0f
                AcademyCard(
                    onClick = { onOpenLevel(e.code) },
                    containerColor = if (isCurrent) tint.copy(alpha = if (isDarkSurface()) 0.14f else 0.06f) else MaterialTheme.colorScheme.surface,
                    borderColor = if (isCurrent) tint.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ProgressRing(
                            fraction = fraction,
                            centerText = if (summary.total > 0) "${(fraction * 100).toInt()}%" else "—",
                            size = 56.dp, strokeWidth = 5.dp, color = tint
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CefrChip(lv)
                                if (isCurrent) {
                                    Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            tr("Current", "አሁናዊ"), color = MaterialTheme.colorScheme.onPrimary,
                                            style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (isTarget) {
                                    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            tr("Goal", "ግብ"), color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                if (ui.isAmharicUi) e.titleAm else e.titleEn,
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                tr("${summary.total} lessons · ~${e.targetVocabCount} words · ${e.targetHours}h", "${summary.total} ትምህርቶች · ~${e.targetVocabCount} ቃላት · ${e.targetHours}ሰ"),
                                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (ui.isAmharicUi && e.descriptionAm.isNotBlank()) e.descriptionAm else e.descriptionEn,
                        style = MaterialTheme.typography.bodySmall, maxLines = 2,
                        overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    LinearMeter(
                        fraction,
                        tr("${summary.completed} of ${summary.total} lessons complete", "${summary.completed} ከ${summary.total} ተጠናቅቀዋል"),
                        "${summary.completed}/${summary.total}", color = tint
                    )
                }
            }

            item {
                SectionHeader(
                    tr("Specialized Career Academies", "ልዩ የሙያ አካዳሚዎች"), "ልዩ የሙያ አካዳሚዎች",
                    overlineEn = "REAL-WORLD TRACKS", overlineAm = "ተግባራዊ መንገዶች"
                )
            }
            items(ContentTrack.entries.filter { it != ContentTrack.CORE }, key = { it.name }) { track ->
                val (done, total) = state.trackProgress[track] ?: (0 to (state.trackCounts[track] ?: 0))
                val frac = if (total > 0) done.toFloat() / total else 0f
                val (descEn, descAm) = trackDescription(track)
                val tint = MaterialTheme.colorScheme.secondary
                AcademyCard(onClick = { onOpenTrack(track) }, contentPadding = PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        IconBadge(trackIcon(track), tint = tint, size = 44.dp, corner = 14.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                if (ui.isAmharicUi) track.titleAm else track.titleEn,
                                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2
                            )
                            if (ui.showAmharic && !ui.isAmharicUi) {
                                Text(track.titleAm, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                        Surface(color = tint.copy(alpha = if (isDarkSurface()) 0.22f else 0.10f), shape = RoundedCornerShape(10.dp)) {
                            Text(
                                "$done/$total", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                                color = tint, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(tr(descEn, descAm), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                    Spacer(Modifier.height(10.dp))
                    LinearMeter(
                        frac,
                        tr("Applied lessons + final assessment", "ተግባራዊ ትምህርቶች + መጨረሻ ግምገማ"),
                        "${(frac * 100).toInt()}%", color = tint
                    )
                }
            }

            item {
                SectionHeader(
                    tr("Reference & Readiness Labs", "ማጣቀሻዎች እና ላቦራቶሪዎች"), "ማጣቀሻዎች እና ላቦራቶሪዎች",
                    overlineEn = "TOOLKIT", overlineAm = "መሳሪያዎች"
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickActionTile(Icons.Default.Book, tr("Dictionary", "መዝገበ ቃላት"), onOpenDictionary, Modifier.weight(1f), "14,615", MaterialTheme.colorScheme.primary)
                        QuickActionTile(Icons.Default.AutoFixHigh, tr("Grammar guide", "ሰዋሰው"), onOpenGrammar, Modifier.weight(1f), "55", MaterialTheme.colorScheme.secondary)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickActionTile(Icons.Default.GraphicEq, tr("Pronunciation", "አጠራር"), onOpenPronunciation, Modifier.weight(1f), "US·GB", MaterialTheme.colorScheme.tertiary, containerColor = brand.pastelPeach, contentColor = brand.onPastelPeach)
                        QuickActionTile(Icons.Default.FactCheck, tr("Exams", "ፈተናዎች"), onOpenExams, Modifier.weight(1f), "CEFR", MaterialTheme.colorScheme.primary, containerColor = brand.pastelLavender, contentColor = brand.onPastelLavender)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickActionTile(
                            Icons.Default.PhotoLibrary, tr("Picture Studio", "የስዕል ስቱዲዮ"), onOpenPictures,
                            Modifier.weight(1f).testTag("learn_picture_studio"), "A–Z · 269", MaterialTheme.colorScheme.primary,
                            containerColor = brand.pastelBlue,
                            contentColor = brand.onPastelBlue
                        )
                        QuickActionTile(
                            Icons.Default.Abc, tr("Letters & digits", "ፊደላትና ቁጥሮች"), onOpenPictures,
                            Modifier.weight(1f), "0–9", MaterialTheme.colorScheme.tertiary,
                            containerColor = brand.pastelLemon,
                            contentColor = brand.onPastelLemon
                        )
                    }
                }
            }
        }
    }
}

private fun trackIcon(track: ContentTrack) = when (track) {
    ContentTrack.BUSINESS -> Icons.Default.BusinessCenter
    ContentTrack.ACADEMIC -> Icons.AutoMirrored.Filled.MenuBook
    ContentTrack.UNIVERSITY -> Icons.Default.AccountBalance
    else -> Icons.Default.RecordVoiceOver
}

private fun trackDescription(track: ContentTrack): Pair<String, String> = when (track) {
    ContentTrack.BUSINESS -> "Meetings, negotiations, professional emails, presentations and workplace vocabulary." to "ስብሰባዎች፣ ድርድሮች፣ የሥራ ኢሜይሎችና አቅርቦቶች።"
    ContentTrack.ACADEMIC -> "Essays, research language, lectures, citations and critical academic discussion." to "የምርምር ጽሑፎች፣ ንግግሮችና የአካዳሚክ ክርክር።"
    ContentTrack.UNIVERSITY -> "Entrance-readiness grammar, academic reading, study skills and campus communication." to "ለዩኒቨርሲቲ ዝግጅት ሰዋሰው፣ ንባብና የካምፓስ ግንኙነት።"
    ContentTrack.INTERVIEW -> "Confident self-introductions, STAR answers, role-specific questions and follow-ups." to "ራስን ማስተዋወቅ፣ የቃለ መጠይቅ መልሶችና ተከታይ ጥያቄዎች።"
    ContentTrack.CORE -> "Structured CEFR lessons from Pre-A1 to C2." to "ከPre-A1 እስከ C2 የተዋቀሩ ትምህርቶች።"
}

@Composable
fun LevelMapScreen(
    vm: LevelMapViewModel,
    onBack: () -> Unit,
    onOpenLesson: (String) -> Unit,
    onOpenExam: (String) -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val e = state.levelEntity

    Scaffold(
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = {
            AcademyTopBar(
                title = "${state.level.shortLabel} · ${if (ui.isAmharicUi) state.level.titleAm else state.level.titleEn}",
                subtitle = tr("${state.completedCount}/${state.lessons.size} core lessons completed", "${state.completedCount}/${state.lessons.size} ትምህርቶች ተጠናቅቀዋል"),
                onBack = onBack
            )
        }
    ) { padding ->
        if (state.loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (e != null) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = state.level.accentColor().copy(alpha = 0.12f))) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            BilingualBlock(e.descriptionEn, e.descriptionAm, enStyle = MaterialTheme.typography.bodyMedium)
                            HorizontalDivider()
                            val objectivesEn = com.englishmaster.academy.data.mapper.SeedCodecs.parseStrings(e.objectivesJson)
                            val objectivesAm = com.englishmaster.academy.data.mapper.SeedCodecs.parseStrings(e.objectivesAmJson)
                            Text(tr("Can-do objectives", "በዚህ ደረጃ የሚገኙ ችሎታዎች"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            objectivesEn.forEachIndexed { i, obj ->
                                BilingualBlock("• $obj", objectivesAm.getOrNull(i).orEmpty(), enStyle = MaterialTheme.typography.bodySmall, amStyle = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            state.units.forEach { unit ->
                val unitLessons = state.lessonsFor(unit)
                val done = unitLessons.count { state.progress[it.id]?.status == ProgressStatus.COMPLETED }
                val allDone = unitLessons.isNotEmpty() && done == unitLessons.size
                val examPassed = unit.unitTestExamId in state.passedUnitExamIds
                item(key = unit.id) {
                    SectionHeader(
                        "Unit ${unit.unitNumber}: ${unit.titleEn}", "ክፍል ${unit.unitNumber}: ${unit.titleAm}"
                    )
                    Text(if (ui.isAmharicUi) unit.summaryAm else unit.summaryEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(unitLessons, key = { it.id }) { lsn -> LessonRow(lsn, state.progress[lsn.id], onOpenLesson) }
                item(key = unit.unitTestExamId) {
                    OutlinedCard(
                        onClick = { onOpenExam(unit.unitTestExamId) },
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        ListItem(
                            headlineContent = { Text(tr("Unit ${unit.unitNumber} Test", "የክፍል ${unit.unitNumber} ፈተና"), fontWeight = FontWeight.SemiBold) },
                            supportingContent = {
                                Text(
                                    when {
                                        examPassed -> tr("Passed · retake anytime to practice", "ዓልፈዋል · ለልምምድ እንደገና መውሰድ ይችላሉ")
                                        allDone -> tr("Ready — 14 questions covering this unit", "ዝግጁ — 14 የዚህን ክፍል የሚሸፍኑ ጥያቄዎች")
                                        else -> tr("Recommended after finishing all 3 lessons ($done/${unitLessons.size} done)", "3ቱን ትምህርቶች ከማጠናቀቅ በኋላ ($done/${unitLessons.size})")
                                    }
                                )
                            },
                            leadingContent = {
                                Icon(if (examPassed) Icons.Default.Verified else Icons.Default.Quiz, null,
                                    tint = if (examPassed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary)
                            },
                            trailingContent = { Icon(Icons.Default.ChevronRight, null) }
                        )
                    }
                }
            }

            state.finalExam?.let { final ->
                item {
                    ElevatedCard(
                        onClick = { onOpenExam(final.id) },
                        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f))
                    ) {
                        ListItem(
                            headlineContent = { Text(final.titleEn, fontWeight = FontWeight.Bold) },
                            supportingContent = {
                                Text(if (state.finalPassed) tr("Passed! You can advance to the next level.", "ዓልፈዋል! ወደ ቀጣይ ደረጃ መሸጋገር ይችላሉ።")
                                else tr("${final.questionIds.size} questions · ${final.durationMinutes} min · pass ${final.passingScorePercent}%", "${final.questionIds.size} ጥያቄዎች · ${final.durationMinutes} ደቂቃ · ማለፊያ ${final.passingScorePercent}%"))
                            },
                            leadingContent = { Icon(Icons.Default.WorkspacePremium, null, tint = MaterialTheme.colorScheme.tertiary) },
                            trailingContent = { Icon(Icons.Default.ChevronRight, null) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonRow(lesson: Lesson, progress: com.englishmaster.academy.domain.model.LessonProgress?, onOpen: (String) -> Unit) {
    val ui = LocalAcademyUi.current
    val done = progress?.status == ProgressStatus.COMPLETED
    val started = progress?.status == ProgressStatus.IN_PROGRESS
    Card(onClick = { onOpen(lesson.id) }) {
        ListItem(
            headlineContent = { Text(lesson.titleEn, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold) },
            supportingContent = {
                Column {
                    if (ui.showAmharic && lesson.titleAm.isNotBlank()) Text(lesson.titleAm, style = MaterialTheme.typography.bodySmall)
                    Text(
                        buildString {
                            append("${lesson.estimatedMinutes} min · +${lesson.xpReward} XP")
                            progress?.scorePercent?.let { append(" · Best $it%") }
                            if (started) append(" · In progress")
                        },
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            leadingContent = {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (done) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                        if (done) Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.secondary)
                        else Text("${lesson.lessonNumber}", fontWeight = FontWeight.Bold)
                    }
                }
            },
            trailingContent = { Icon(Icons.Default.ChevronRight, null) }
        )
    }
}

@Composable
fun TrackScreen(
    vm: TrackViewModel,
    onBack: () -> Unit,
    onOpenLesson: (String) -> Unit,
    onOpenExam: (String) -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    Scaffold(
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = { AcademyTopBar(if (ui.isAmharicUi) state.track.titleAm else state.track.titleEn, state.track.titleEn, onBack = onBack) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    tr("Applied lessons with model emails, essays, interview answers, speaking tasks and rubrics — sorted Pre-A1/A1 → C2.", "ዓመታዊ ትምህርቶች ከናሙና ኢሜይሎች፣ ጽሑፎች፣ የቃለ መጠይቅ መልሶችና ምዘናዎች ጋር።"),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(state.lessons, key = { it.id }) { lsn ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CefrChip(lsn.level, Modifier.padding(end = 8.dp))
                    Box(Modifier.weight(1f)) { LessonRow(lsn, state.progress[lsn.id], onOpenLesson) }
                }
            }
            state.finalExam?.let { ex ->
                item {
                    Button(onClick = { onOpenExam(ex.id) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.WorkspacePremium, null); Spacer(Modifier.width(8.dp)); Text(tr("Track Final Assessment", "የአካዳሚው መጨረሻ ግምገማ"))
                    }
                }
            }
        }
    }
}

@Composable
fun LessonDetailScreen(
    vm: LessonDetailViewModel,
    onBack: () -> Unit,
    onOpenGrammar: (String) -> Unit,
    onOpenWord: (Long) -> Unit,
    onOpenReading: (String) -> Unit,
    onOpenListening: (String) -> Unit,
    onOpenSpeaking: (String) -> Unit,
    onOpenWriting: (String?) -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val lesson = state.lesson
    val snackbarHost = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbarHost.showSnackbar(it) } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            AcademyTopBar(
                title = lesson?.titleEn ?: tr("Lesson", "ትምህርት"),
                subtitle = lesson?.let { "${it.level.shortLabel} · ${formatClock(state.elapsedSeconds.toInt())} · ${state.answeredCount}/${state.questions.size} ${tr("answered", "ተመልሷል")}" },
                onBack = onBack
            )
        },
        bottomBar = {
            if (lesson != null && state.outcome == null) {
                Surface(tonalElevation = 3.dp) {
                    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (state.questions.isNotEmpty()) {
                            LinearProgressIndicator(
                                progress = { state.answeredCount.toFloat() / state.questions.size },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Button(
                            onClick = { vm.submit() },
                            enabled = state.canSubmit && !state.submitting,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (state.submitting) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            else Text(if (state.questions.isEmpty()) tr("Mark lesson complete", "ትምህርቱን እንደተጠናቀቀ ምልክት አድርግ") else tr("Finish lesson (${state.answeredCount}/${state.questions.size})", "ትምህርቱን ጨርስ (${state.answeredCount}/${state.questions.size})"))
                        }
                    }
                }
            }
        }
    ) { padding ->
        when {
            state.loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            state.error != null && lesson == null -> Column(Modifier.padding(padding).padding(16.dp)) { ErrorBanner(state.error!!, onRetry = vm::load) }
            lesson == null -> Unit
            state.outcome != null -> {
                val out = state.outcome!!
                Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp)) {
                    QuizResultCard(
                        title = tr("Lesson complete!", "ትምህርቱ ተጠናቅቋል!"),
                        correct = state.questions.count { it.isCorrect(state.answers[it.id]) },
                        total = state.questions.size.coerceAtLeast(1),
                        xpEarned = out.xpEarned,
                        extraLines = listOf(
                            tr("${"★".repeat(out.stars)}${"☆".repeat(3 - out.stars)} · ${state.vocabWords.take(10).size} words queued for spaced review", "${state.vocabWords.take(10).size} ቃላት ለድግግሞሽ ተቀምጠዋል"),
                            if (out.firstCompletion) tr("First completion bonus applied", "የመጀመሪያ ማጠናቀቂያ ሽልማት ተሰጥቷል") else tr("Practice reward (anti-farming rate)", "የድግግሞሽ ልምምድ ሽልማት")
                        ),
                        primaryLabel = tr("Back to course", "ወደ ትምህርት ሰሌዳ"),
                        onPrimary = onBack
                    )
                }
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    BilingualBlock(lesson.titleEn, lesson.titleAm, enStyle = MaterialTheme.typography.headlineSmall, enWeight = FontWeight.Bold)
                    if (lesson.objectives.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        lesson.objectives.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                    }
                }

                // Linked skill hubs
                if (lesson.readingPassageId != null || lesson.listeningTrackId != null || lesson.speakingScenarioId != null || lesson.writingTask != null) {
                    item {
                        SectionHeader(tr("Integrated skill activities", "አብራሪ የክህሎት ተግባራት"), "አብራሪ የክህሎት ተግባራት")
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            lesson.readingPassageId?.let { ElevatedButton(onClick = { onOpenReading(it) }) { Icon(Icons.Default.MenuBook, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Reading passage", "የንባብ ጽሑፍ")) } }
                            lesson.listeningTrackId?.let { ElevatedButton(onClick = { onOpenListening(it) }) { Icon(Icons.Default.Headphones, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Listening audio", "የማዳመጥ ድምፅ")) } }
                            lesson.speakingScenarioId?.let { ElevatedButton(onClick = { onOpenSpeaking(it) }) { Icon(Icons.Default.RecordVoiceOver, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Speaking scenario", "የንግግር ሁኔታ")) } }
                            lesson.writingTask?.let { ElevatedButton(onClick = { onOpenWriting(it.id) }) { Icon(Icons.Default.EditNote, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Writing task", "የጽሑፍ ተግባር")) } }
                        }
                    }
                }

                item { SectionHeader(tr("Lesson guide", "የትምህርቱ መመሪያ"), "የትምህርቱ መመሪያ") }
                item {
                    val blocks: List<ContentBlock> = if (ui.isAmharicUi && ui.showAmharic && state.amharicBlocks.isNotEmpty()) state.amharicBlocks else lesson.contentBlocks
                    ContentBlocksList(blocks.ifEmpty { lesson.contentBlocks })
                }

                if (state.vocabWords.isNotEmpty()) {
                    item { SectionHeader(tr("Target vocabulary (${state.vocabWords.size})", "ዒላማ ቃላት (${state.vocabWords.size})"), "ዒላማ ቃላት (${state.vocabWords.size})") }
                    items(state.vocabWords, key = { it.id }) { w ->
                        Surface(
                            onClick = { onOpenWord(w.id) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        ) {
                            ListItem(
                                headlineContent = {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(w.word, fontWeight = FontWeight.Bold)
                                        Text(w.partOfSpeech, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                },
                                supportingContent = { Text(w.translationAm.ifBlank { w.definitionEn }, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                trailingContent = {
                                    IconButton(onClick = { vm.playWord(w) }) { Icon(Icons.Default.VolumeUp, tr("Play ${w.word}", "አሰማ")) }
                                }
                            )
                        }
                    }
                }

                if (state.grammarTopics.isNotEmpty()) {
                    item { SectionHeader(tr("Grammar rules & Amharic transfer notes", "የሰዋሰው ህጎች እና ከአማርኛ የሚመጡ ስህተቶች"), "የሰዋሰው ህጎች") }
                    items(state.grammarTopics, key = { it.id }) { g ->
                        OutlinedCard(onClick = { onOpenGrammar(g.id) }) {
                            ListItem(
                                headlineContent = { Text(g.titleEn, fontWeight = FontWeight.SemiBold) },
                                supportingContent = { Text(if (ui.showAmharic) g.titleAm else g.summaryEn, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                leadingContent = { Icon(Icons.Default.AutoFixHigh, null, tint = MaterialTheme.colorScheme.primary) },
                                trailingContent = { Icon(Icons.Default.ChevronRight, null) }
                            )
                        }
                    }
                }

                lesson.speakingTask?.let { st ->
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f))) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(tr("Speaking practice", "የንግግር ልምምድ"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                BilingualBlock(st.promptEn, st.promptAm)
                                if (st.keyPhrases.isNotEmpty()) Text(st.keyPhrases.joinToString("\n") { "• $it" }, style = MaterialTheme.typography.bodySmall)
                                if (st.sampleAnswerEn.isNotBlank()) {
                                    HorizontalDivider()
                                    Text(tr("Model answer", "ናሙና መልስ"), style = MaterialTheme.typography.labelLarge)
                                    Text(st.sampleAnswerEn, style = MaterialTheme.typography.bodyMedium)
                                    TextButton(onClick = { vm.playAssetOrText(null, st.sampleAnswerEn) }) { Icon(Icons.Default.VolumeUp, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Listen to model", "ናሙናውን አዳምጥ")) }
                                }
                            }
                        }
                    }
                }

                if (state.questions.isNotEmpty()) {
                    item { SectionHeader(tr("Exercises (${state.questions.size})", "ልምምዶች (${state.questions.size})"), "ልምምዶች (${state.questions.size})") }
                    items(state.questions.size, key = { state.questions[it].id }) { i ->
                        val q = state.questions[i]
                        QuestionCard(
                            question = q, index = i, total = state.questions.size,
                            selectedAnswer = state.answers[q.id],
                            onAnswer = { ans -> vm.answer(q.id, ans) },
                            revealFeedback = true,
                            onSpeakContext = { txt -> vm.playAssetOrText(null, txt) }
                        )
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}
