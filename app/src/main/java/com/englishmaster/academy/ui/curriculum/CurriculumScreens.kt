@file:OptIn(ExperimentalLayoutApi::class)

package com.englishmaster.academy.ui.curriculum

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.englishmaster.academy.domain.engine.path.LearningPathPlanner
import com.englishmaster.academy.domain.engine.path.LearningPathStop
import com.englishmaster.academy.domain.engine.path.PathLessonInput
import com.englishmaster.academy.domain.engine.path.PathStopKind
import com.englishmaster.academy.domain.engine.path.PathStopStatus
import com.englishmaster.academy.ui.illustrations.StreakPill
import com.englishmaster.academy.ui.illustrations.XpPill
import com.englishmaster.academy.ui.illustrations.rememberIllustrationSnapshot
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.accentColor
import com.englishmaster.academy.ui.theme.badgeContentColor
import com.englishmaster.academy.ui.theme.tr
import com.englishmaster.academy.ui.util.formatClock
import androidx.compose.ui.graphics.Color
import com.englishmaster.academy.ui.illustrations.AcademyAnimatedProgress
import com.englishmaster.academy.ui.illustrations.IllustrationArt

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
    val brand = academyBrand
    val learnArt = rememberIllustrationSnapshot()
    val learnCoach = learnArt.coach("ill_228_boy", "learn_hub")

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
                AnimatedEntrance(key = "learn_hero") {
                    AcademyHeroCard {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            OverlineLabel(tr("YOUR CEFR PATHWAY", "የCEFR መንገድዎ"), modifier = Modifier.weight(1f), color = brand.onHeroMuted)
                            if (learnCoach != null) {
                                com.englishmaster.academy.ui.illustrations.IllustrationArt(
                                    item = learnCoach,
                                    modifier = Modifier.size(52.dp),
                                    targetPx = 160,
                                    showHalo = false,
                                    contentDescription = null
                                )
                            }
                        }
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
                            HeroPill(AcademyBoldIcons.GradCap, tr("7 CEFR levels", "7 ደረጃዎች"), iconTint = brand.onHero)
                            HeroPill(AcademyBoldIcons.Trophy, tr("4 career academies", "4 የሙያ አካዳሚዎች"), iconTint = brand.onHero)
                            HeroPill(Icons.Default.CloudOff, tr("100% offline", "100% ከመስመር ውጭ"))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            HeroButton(
                                text = if (next != null) tr("Resume Lesson ${next.lessonNumber}", "ትምህርት ${next.lessonNumber} ቀጥል") else tr("Open level map", "ካርታ ክፈት"),
                                icon = AcademyBoldIcons.Play,
                                onClick = { if (next != null) onOpenLesson(next.id) else onOpenLevel(active.code) },
                                modifier = Modifier.weight(1.2f)
                            )
                            HeroButton(
                                text = tr("${active.shortLabel} map", "${active.shortLabel} ካርታ"),
                                icon = AcademyBoldIcons.Flag,
                                primary = false,
                                onClick = { onOpenLevel(active.code) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item(key = "journey") {
                AnimatedEntrance(key = "journey") {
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
            }

            item {
                AnimatedEntrance(key = "CurriculumScreens_193") {
                    SectionHeader(
                        tr("Core CEFR Curriculum", "ዋና የCEFR ሥርዓተ ትምህርት"), "ዋና የCEFR ሥርዓተ ትምህርት",
                        overlineEn = "STRUCTURED COURSES", overlineAm = "የተዋቀሩ ኮርሶች",
                        countText = "${state.totalCompletedCore}/${state.totalCoreLessons}"
                    )
                }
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
                AnimatedEntrance(key = "CurriculumScreens_269") {
                    SectionHeader(
                        tr("Specialized Career Academies", "ልዩ የሙያ አካዳሚዎች"), "ልዩ የሙያ አካዳሚዎች",
                        overlineEn = "REAL-WORLD TRACKS", overlineAm = "ተግባራዊ መንገዶች"
                    )
                }
            }
            items(ContentTrack.entries.filter { it != ContentTrack.CORE }, key = { it.name }) { track ->
                val (done, total) = state.trackProgress[track] ?: (0 to (state.trackCounts[track] ?: 0))
                val frac = if (total > 0) done.toFloat() / total else 0f
                val (descEn, descAm) = trackDescription(track)
                val trackTone = when (track) {
                    ContentTrack.BUSINESS -> VibrantTone.TANGERINE
                    ContentTrack.ACADEMIC -> VibrantTone.VIOLET
                    ContentTrack.UNIVERSITY -> VibrantTone.SKY
                    ContentTrack.INTERVIEW -> VibrantTone.CORAL
                    ContentTrack.CORE -> VibrantTone.BLUE
                }
                val trackSpec = vibrantSpec(trackTone)
                val tint = trackSpec.strongInk
                AcademyCard(
                    onClick = { onOpenTrack(track) },
                    contentPadding = PaddingValues(16.dp),
                    borderColor = trackSpec.fill.copy(alpha = 0.28f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        VibrantIconBadge(trackIcon(track), tone = trackTone, size = 46.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                if (ui.isAmharicUi) track.titleAm else track.titleEn,
                                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2
                            )
                            if (ui.showAmharic && !ui.isAmharicUi) {
                                Text(track.titleAm, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                        Surface(color = trackSpec.soft, shape = RoundedCornerShape(10.dp)) {
                            Text(
                                "$done/$total", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold,
                                color = trackSpec.onSoft, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
                AnimatedEntrance(key = "CurriculumScreens_322") {
                    SectionHeader(
                        tr("Reference & Readiness Labs", "ማጣቀሻዎች እና ላቦራቶሪዎች"), "ማጣቀሻዎች እና ላቦራቶሪዎች",
                        overlineEn = "TOOLKIT", overlineAm = "መሳሪያዎች"
                    )
                }
            }
            item {
                AnimatedEntrance(key = "CurriculumScreens_328") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            QuickActionTile(AcademyBoldIcons.BookOpen, tr("Dictionary", "መዝገበ ቃላት"), onOpenDictionary, Modifier.weight(1f), "14,615", tone = VibrantTone.BLUE)
                            QuickActionTile(AcademyBoldIcons.Sparkles, tr("Grammar guide", "ሰዋሰው"), onOpenGrammar, Modifier.weight(1f), "55", tone = VibrantTone.VIOLET)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            QuickActionTile(AcademyBoldIcons.Waveform, tr("Pronunciation", "አጠራር"), onOpenPronunciation, Modifier.weight(1f), "US·GB", tone = VibrantTone.GREEN)
                            QuickActionTile(AcademyBoldIcons.ShieldCheck, tr("Exams", "ፈተናዎች"), onOpenExams, Modifier.weight(1f), "CEFR", tone = VibrantTone.TANGERINE)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            QuickActionTile(
                                AcademyBoldIcons.Cards, tr("Picture Studio", "የስዕል ስቱዲዮ"), onOpenPictures,
                                Modifier.weight(1f).testTag("learn_picture_studio"), "A–Z · 269", tone = VibrantTone.SKY
                            )
                            QuickActionTile(
                                AcademyBoldIcons.Star, tr("Letters & digits", "ፊደላትና ቁጥሮች"), onOpenPictures,
                                Modifier.weight(1f), "0–9", tone = VibrantTone.CORAL
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun trackIcon(track: ContentTrack) = when (track) {
    ContentTrack.BUSINESS -> Icons.Default.BusinessCenter
    ContentTrack.ACADEMIC -> AcademyBoldIcons.BookOpen
    ContentTrack.UNIVERSITY -> AcademyBoldIcons.GradCap
    else -> AcademyBoldIcons.Mic
}

private fun trackDescription(track: ContentTrack): Pair<String, String> = when (track) {
    ContentTrack.BUSINESS -> "Meetings, negotiations, professional emails, presentations and workplace vocabulary." to "ስብሰባዎች፣ ድርድሮች፣ የሥራ ኢሜይሎችና አቅርቦቶች።"
    ContentTrack.ACADEMIC -> "Essays, research language, lectures, citations and critical academic discussion." to "የምርምር ጽሑፎች፣ ንግግሮችና የአካዳሚክ ክርክር።"
    ContentTrack.UNIVERSITY -> "Entrance-readiness grammar, academic reading, study skills and campus communication." to "ለዩኒቨርሲቲ ዝግጅት ሰዋሰው፣ ንባብና የካምፓስ ግንኙነት።"
    ContentTrack.INTERVIEW -> "Confident self-introductions, STAR answers, role-specific questions and follow-ups." to "ራስን ማስተዋወቅ፣ የቃለ መጠይቅ መልሶችና ተከታይ ጥያቄዎች።"
    ContentTrack.CORE -> "Structured CEFR lessons from Pre-A1 to C2." to "ከPre-A1 እስከ C2 የተዋቀሩ ትምህርቶች።"
}

internal fun unitTone(unitNumber: Int): VibrantTone {
    val cycle = listOf(
        VibrantTone.GREEN, VibrantTone.BLUE, VibrantTone.VIOLET, VibrantTone.TANGERINE,
        VibrantTone.SKY, VibrantTone.CORAL
    )
    return cycle[Math.floorMod(unitNumber - 1, cycle.size)]
}

private val pathCompanionIds = listOf("ill_228_boy", "ill_170_girl", "ill_263_fox", "ill_232_lion")

@Composable
fun LevelMapScreen(
    vm: LevelMapViewModel,
    onBack: () -> Unit,
    onOpenLesson: (String) -> Unit,
    onOpenExam: (String) -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val brand = academyBrand
    val artSnap = rememberIllustrationSnapshot()
    val e = state.levelEntity
    var selectedStopId by rememberSaveable { mutableStateOf<String?>(null) }
    var openGuides by rememberSaveable { mutableStateOf<List<Int>>(emptyList()) }

    Scaffold(
        containerColor = brand.pageMint,
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = {
            AcademyTopBar(
                title = "${state.level.shortLabel} · ${if (ui.isAmharicUi) state.level.titleAm else state.level.titleEn}",
                subtitle = tr("${state.completedCount}/${state.lessons.size} core lessons · ${state.levelXpEarned} level XP", "${state.completedCount}/${state.lessons.size} ትምህርቶች · ${state.levelXpEarned} XP"),
                onBack = onBack
            )
        }
    ) { padding ->
        if (state.loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        if (state.error != null && state.units.isEmpty()) {
            Column(Modifier.padding(padding).padding(16.dp)) { ErrorBanner(state.error!!, onRetry = vm::observe) }
            return@Scaffold
        }

        // Pure planner mapping: never call composable tr() inside remember; pick EN/AM strings explicitly.
        val unitPlans = remember(state.units, state.lessons, state.progress, state.passedUnitExamIds, ui.isAmharicUi) {
            var step = 0
            state.units.map { unit ->
                val lsns = state.lessonsFor(unit)
                val inputs = lsns.map { lsn ->
                    val pr = state.progress[lsn.id]
                    PathLessonInput(
                        id = lsn.id,
                        title = if (ui.isAmharicUi && lsn.titleAm.isNotBlank()) lsn.titleAm else lsn.titleEn,
                        lessonNumber = lsn.lessonNumber,
                        xpReward = lsn.xpReward,
                        estimatedMinutes = lsn.estimatedMinutes,
                        completed = pr?.status == ProgressStatus.COMPLETED,
                        inProgress = pr?.status == ProgressStatus.IN_PROGRESS,
                        bestScorePercent = pr?.scorePercent
                    )
                }
                val examTitle = if (ui.isAmharicUi) "የክፍል ${unit.unitNumber} ፈተና" else "Unit ${unit.unitNumber} Test"
                val stops = LearningPathPlanner.buildUnitStops(
                    unitId = unit.id,
                    unitTitle = if (ui.isAmharicUi && unit.titleAm.isNotBlank()) unit.titleAm else unit.titleEn,
                    lessons = inputs,
                    startingStep = step,
                    examId = unit.unitTestExamId,
                    examTitle = examTitle,
                    examPassed = unit.unitTestExamId in state.passedUnitExamIds
                )
                step += stops.size
                Triple(unit, lsns, stops)
            }
        }
        val totalSteps = unitPlans.sumOf { it.third.size }
        val finalStop = state.finalExam?.let { final ->
            LearningPathPlanner.finalExamStop(
                examId = final.id,
                title = if (ui.isAmharicUi && final.titleAm.isNotBlank()) final.titleAm else final.titleEn,
                stepIndex = totalSteps,
                passed = state.finalPassed,
                questionCount = final.questionIds.size,
                durationMinutes = final.durationMinutes
            )
        }
        val allStops = unitPlans.flatMap { it.third }
        val defaultCurrentId = allStops.firstOrNull { it.status == PathStopStatus.CURRENT }?.id
            ?: finalStop?.takeIf { it.status == PathStopStatus.CURRENT }?.id
            ?: allStops.firstOrNull()?.id
        val effectiveSelectedId = selectedStopId ?: defaultCurrentId

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).testTag("level_map_root"),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "stat_strip") {
                AnimatedEntrance(key = "stat_strip") {
                    Surface(
                        modifier = Modifier.fillMaxWidth().testTag("level_map_stat_strip"),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TonePill(
                                text = state.level.shortLabel,
                                tone = VibrantTone.VIOLET,
                                icon = AcademyBoldIcons.ShieldCheck,
                                testTag = "level_map_level_pill"
                            )
                            StreakPill(days = state.currentStreak)
                            XpPill(xp = state.totalXp)
                        }
                    }
                }
            }

            if (unitPlans.isEmpty()) {
                item {
                    AnimatedEntrance(key = "CurriculumScreens_493") {
                        EmptyStateCard(
                            tr("No units in this level yet", "በዚህ ደረጃ ክፍሎች የሉም"),
                            tr("Explore another CEFR level from Learn.", "ከተማር ሌላ የCEFR ደረጃ ይምረጡ።"),
                            icon = AcademyBoldIcons.BookOpen
                        )
                    }
                }
            }

            unitPlans.forEachIndexed { unitIdx, (unit, unitLessons, stops) ->
                val tone = unitTone(unit.unitNumber)
                val done = unitLessons.count { state.progress[it.id]?.status == ProgressStatus.COMPLETED }
                val guideOpen = unit.unitNumber in openGuides
                val examPassed = unit.unitTestExamId in state.passedUnitExamIds
                val companion = artSnap.coach(
                    pathCompanionIds[Math.floorMod(unitIdx, pathCompanionIds.size)],
                    "level_path_${state.level.code}_${unit.id}"
                )
                val nextLesson = unitLessons.firstOrNull { state.progress[it.id]?.status != ProgressStatus.COMPLETED }
                    ?: unitLessons.firstOrNull()

                item(key = "banner_${unit.id}") {
                    AnimatedEntrance(key = "banner_${unit.id}") {
                        Spacer(Modifier.height(if (unitIdx == 0) 2.dp else 12.dp))
                        SectionRibbonBanner(
                            overline = tr(
                                "Section ${unit.unitNumber} · ${state.level.shortLabel} · ${unit.theme}",
                                "ክፍል ${unit.unitNumber} · ${state.level.shortLabel}"
                            ),
                            title = if (ui.isAmharicUi && unit.titleAm.isNotBlank()) unit.titleAm else unit.titleEn,
                            subtitle = if (ui.isAmharicUi && unit.summaryAm.isNotBlank()) unit.summaryAm else unit.summaryEn,
                            done = done,
                            total = unitLessons.size,
                            tone = tone,
                            guideExpanded = guideOpen,
                            onToggleGuide = {
                                openGuides = if (guideOpen) openGuides - unit.unitNumber else openGuides + unit.unitNumber
                            },
                            testTag = "section_banner_${unit.unitNumber}"
                        )
                    }
                }

                if (guideOpen) {
                    item(key = "guide_${unit.id}") {
                        AnimatedEntrance(key = "guide_${unit.id}") {
                            AcademyCard(
                                containerColor = MaterialTheme.colorScheme.surface,
                                borderColor = vibrantSpec(tone).fill.copy(alpha = 0.30f),
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    VibrantIconBadge(AcademyBoldIcons.BookOpen, tone, size = 38.dp)
                                    Text(
                                        tr("Unit ${unit.unitNumber} guide", "የክፍል ${unit.unitNumber} መመሪያ"),
                                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (examPassed) TonePill(tr("Test passed", "ፈተና አልፈዋል"), VibrantTone.GREEN, icon = AcademyBoldIcons.Check)
                                }
                                if (e != null && (unitIdx == 0 || openGuides.size == 1)) {
                                    Spacer(Modifier.height(8.dp))
                                    BilingualBlock(e.descriptionEn, e.descriptionAm, enStyle = MaterialTheme.typography.bodySmall)
                                    val objectivesEn = com.englishmaster.academy.data.mapper.SeedCodecs.parseStrings(e.objectivesJson)
                                    val objectivesAm = com.englishmaster.academy.data.mapper.SeedCodecs.parseStrings(e.objectivesAmJson)
                                    if (objectivesEn.isNotEmpty()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            tr("Can-do objectives", "የደረጃ ችሎታዎች"),
                                            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold
                                        )
                                        objectivesEn.take(4).forEachIndexed { i, obj ->
                                            BilingualBlock(
                                                "• $obj", objectivesAm.getOrNull(i).orEmpty(),
                                                enStyle = MaterialTheme.typography.bodySmall, amStyle = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                itemsIndexedCompat(stops) { idx, stop ->
                    val nextSway = stops.getOrNull(idx + 1)?.swayFraction ?: finalStop?.takeIf { unitIdx == unitPlans.lastIndex }?.swayFraction
                    WindingPathStopRow(
                        stop = stop,
                        tone = tone,
                        selected = effectiveSelectedId == stop.id,
                        onClick = {
                            selectedStopId = if (effectiveSelectedId == stop.id) "" else stop.id
                        },
                        companion = companion,
                        nextSway = nextSway,
                        testTag = "path_stop_${stop.id}",
                        popover = {
                            when (stop.kind) {
                                PathStopKind.LESSON -> {
                                    val lsn = unitLessons.firstOrNull { it.id == stop.id }
                                    val label = when {
                                        stop.inProgress -> tr("Continue +${stop.xpReward} XP", "ቀጥል +${stop.xpReward} XP")
                                        stop.status == PathStopStatus.COMPLETED -> tr("Review +${stop.xpReward} XP", "ድግግሞሽ +${stop.xpReward} XP")
                                        else -> tr("Start +${stop.xpReward} XP", "ጀምር +${stop.xpReward} XP")
                                    }
                                    LessonPopoverCard(
                                        stop = stop,
                                        tone = tone,
                                        primaryLabel = label,
                                        onPrimary = { onOpenLesson(stop.id) },
                                        amharicTitle = lsn?.titleAm,
                                        testTag = "lesson_popover",
                                        primaryTestTag = "lesson_popover_start"
                                    )
                                }
                                PathStopKind.REVIEW_CHEST -> {
                                    val unlocked = stop.status == PathStopStatus.COMPLETED
                                    LessonPopoverCard(
                                        stop = stop.copy(
                                            title = if (unlocked) tr("Streak Chest unlocked!", "የመንገድ ሳጥን ተከፍቷል!")
                                            else tr("Streak Chest", "የመንገድ ሳጥን")
                                        ),
                                        tone = VibrantTone.TANGERINE,
                                        primaryLabel = when {
                                            nextLesson != null && !unlocked ->
                                                tr("Next lesson · +${nextLesson.xpReward} XP", "ቀጣይ ትምህርት · +${nextLesson.xpReward} XP")
                                            else -> tr("Open Unit ${unit.unitNumber} Test", "የክፍል ${unit.unitNumber} ፈተና ክፈት")
                                        },
                                        onPrimary = {
                                            if (!unlocked && nextLesson != null) onOpenLesson(nextLesson.id)
                                            else onOpenExam(unit.unitTestExamId)
                                        },
                                        secondaryText = if (unlocked)
                                            tr("Both lessons before this chest are complete — take the unit test to bank your checkpoint.", "ከሳጥኑ በፊት ያሉት ሁለቱም ትምህርቶች ተጠናቅቀዋል።")
                                        else tr("Finish the two lessons before this chest to light it up.", "ሳጥኑ እንዲበራ ከእሱ በፊት ያሉትን ሁለቱ ትምህርቶች ያጠናቅቁ።"),
                                        testTag = "lesson_popover",
                                        primaryTestTag = "lesson_popover_start"
                                    )
                                }
                                PathStopKind.UNIT_EXAM -> {
                                    LessonPopoverCard(
                                        stop = stop,
                                        tone = VibrantTone.VIOLET,
                                        primaryLabel = if (stop.status == PathStopStatus.COMPLETED)
                                            tr("Retake Unit Test", "ፈተናውን እንደገና ውሰድ")
                                        else tr("Start Unit Test", "የክፍል ፈተና ጀምር"),
                                        onPrimary = { onOpenExam(stop.id) },
                                        secondaryText = if (done < unitLessons.size)
                                            tr("$done/${unitLessons.size} lessons done — you can practice now or finish all lessons first.", "$done/${unitLessons.size} ትምህርቶች ተጠናቅቀዋል።")
                                        else tr("All unit lessons complete — ready for your checkpoint!", "ሁሉም ትምህርቶች ተጠናቅቀዋል!"),
                                        testTag = "lesson_popover",
                                        primaryTestTag = "lesson_popover_start"
                                    )
                                }
                                PathStopKind.LEVEL_FINAL -> Unit
                            }
                        }
                    )
                }
            }

            if (finalStop != null) {
                item(key = "final_banner") {
                    AnimatedEntrance(key = "final_banner") {
                        Spacer(Modifier.height(14.dp))
                        SectionRibbonBanner(
                            overline = tr("LEVEL FINALE · ${state.level.shortLabel}", "የደረጃ መጨረሻ · ${state.level.shortLabel}"),
                            title = tr("Level Final Challenge", "የደረጃ መጨረሻ ፈተና"),
                            subtitle = if (state.finalPassed)
                                tr("Passed! You can advance to the next level or replay for mastery.", "ዓልፈዋል! ወደ ቀጣይ ደረጃ መሸጋገር ይችላሉ።")
                            else tr("${state.completedCount}/${state.lessons.size} lessons complete · pass ${state.finalExam?.passingScorePercent}% to advance", "${state.completedCount}/${state.lessons.size} ትምህርቶች · ማለፊያ ${state.finalExam?.passingScorePercent}%"),
                            done = if (state.finalPassed) 1 else 0,
                            total = 1,
                            tone = VibrantTone.SUNNY,
                            guideExpanded = false,
                            onToggleGuide = { selectedStopId = finalStop.id },
                            testTag = "section_banner_final"
                        )
                    }
                }
                item(key = "final_stop") {
                    AnimatedEntrance(key = "final_stop") {
                        WindingPathStopRow(
                            stop = finalStop,
                            tone = VibrantTone.SUNNY,
                            selected = effectiveSelectedId == finalStop.id,
                            onClick = { selectedStopId = if (effectiveSelectedId == finalStop.id) "" else finalStop.id },
                            companion = artSnap.coach("ill_228_boy", "level_final_${state.level.code}"),
                            nextSway = null,
                            testTag = "path_stop_${finalStop.id}",
                            popover = {
                                LessonPopoverCard(
                                    stop = finalStop,
                                    tone = VibrantTone.SUNNY,
                                    primaryLabel = if (state.finalPassed) tr("Retake Final Exam", "መጨረሻ ፈተና እንደገና") else tr("Start Final Exam", "መጨረሻ ፈተና ጀምር"),
                                    onPrimary = { onOpenExam(finalStop.id) },
                                    secondaryText = state.finalExam?.descriptionEn,
                                    amharicTitle = state.finalExam?.titleAm,
                                    testTag = "lesson_popover",
                                    primaryTestTag = "lesson_popover_start"
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

/** Non-composable index wrapper so `items` keys stay stable inside the LazyListScope builder. */
private fun androidx.compose.foundation.lazy.LazyListScope.itemsIndexedCompat(
    stops: List<LearningPathStop>,
    row: @Composable (Int, LearningPathStop) -> Unit
) {
    items(stops.size, key = { idx -> stops[idx].id }) { idx -> row(idx, stops[idx]) }
}

@Composable
private fun LessonRow(lesson: Lesson, progress: com.englishmaster.academy.domain.model.LessonProgress?, onOpen: (String) -> Unit) {
    val ui = LocalAcademyUi.current
    val done = progress?.status == ProgressStatus.COMPLETED
    val started = progress?.status == ProgressStatus.IN_PROGRESS
    val tone = when {
        done -> VibrantTone.GREEN
        started -> VibrantTone.TANGERINE
        else -> VibrantTone.BLUE
    }
    val spec = vibrantSpec(tone)
    AcademyCard(
        onClick = { onOpen(lesson.id) },
        contentPadding = PaddingValues(6.dp),
        borderColor = spec.fill.copy(alpha = 0.25f)
    ) {
        ListItem(
            colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
            headlineContent = { Text(lesson.titleEn, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold) },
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
                VibrantIconBadge(
                    icon = if (done) AcademyBoldIcons.Check else AcademyBoldIcons.Play,
                    tone = tone, size = 40.dp, filled = done || started
                )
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
                AnimatedEntrance(key = "CurriculumScreens_764") {
                    Text(
                        tr("Applied lessons with model emails, essays, interview answers, speaking tasks and rubrics — sorted Pre-A1/A1 → C2.", "ዓመታዊ ትምህርቶች ከናሙና ኢሜይሎች፣ ጽሑፎች፣ የቃለ መጠይቅ መልሶችና ምዘናዎች ጋር።"),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(state.lessons, key = { it.id }) { lsn ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CefrChip(lsn.level, Modifier.padding(end = 8.dp))
                    Box(Modifier.weight(1f)) { LessonRow(lsn, state.progress[lsn.id], onOpenLesson) }
                }
            }
            state.finalExam?.let { ex ->
                item {
                    AnimatedEntrance(key = "CurriculumScreens_777") {
                        ColorfulChunkyButton(
                            text = tr("Track Final Assessment", "የአካዳሚው መጨረሻ ግምገማ"),
                            onClick = { onOpenExam(ex.id) },
                            tone = VibrantTone.VIOLET,
                            icon = AcademyBoldIcons.Trophy,
                            modifier = Modifier.fillMaxWidth()
                        )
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
                AcademyBottomActionBar {
                    if (state.questions.isNotEmpty()) {
                        com.englishmaster.academy.ui.illustrations.AcademyAnimatedProgress(
                            fraction = state.answeredCount.toFloat() / state.questions.size,
                            modifier = Modifier.fillMaxWidth(),
                            color = vibrantSpec(VibrantTone.GREEN).fill,
                            height = 6.dp
                        )
                    }
                    ColorfulChunkyButton(
                        text = if (state.questions.isEmpty()) tr("Mark lesson complete", "ትምህርቱን እንደተጠናቀቀ ምልክት አድርግ")
                            else tr("Finish lesson (${state.answeredCount}/${state.questions.size})", "ትምህርቱን ጨርስ (${state.answeredCount}/${state.questions.size})"),
                        onClick = { vm.submit() },
                        tone = if (state.canSubmit) VibrantTone.GREEN else VibrantTone.BLUE,
                        enabled = state.canSubmit && !state.submitting,
                        loading = state.submitting,
                        icon = AcademyBoldIcons.Check,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "lesson_finish_button"
                    )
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
                item(key = "lesson_intro") {
                    AnimatedEntrance(key = "lesson_intro") {
                        val lessonArt = rememberIllustrationSnapshot()
                        val introTone = unitTone(lesson.lessonNumber)
                        val introSpec = vibrantSpec(introTone)
                        AcademyCard(
                            containerColor = MaterialTheme.colorScheme.surface,
                            borderColor = introSpec.fill.copy(alpha = 0.30f),
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        CefrChip(lesson.level)
                                        TonePill(tr("Lesson ${lesson.lessonNumber}", "ትምህርት ${lesson.lessonNumber}"), introTone)
                                        TonePill("+${lesson.xpReward} XP", VibrantTone.SUNNY, icon = AcademyBoldIcons.Bolt)
                                    }
                                    BilingualBlock(
                                        lesson.titleEn, lesson.titleAm,
                                        enStyle = MaterialTheme.typography.titleLarge, enWeight = FontWeight.ExtraBold
                                    )
                                }
                                val pointer = lessonArt.coach("ill_170_girl", "lesson_${lesson.id}")
                                if (pointer != null) {
                                    com.englishmaster.academy.ui.illustrations.IllustrationArt(
                                        item = pointer, modifier = Modifier.size(76.dp), targetPx = 224, showHalo = false,
                                        contentDescription = null
                                    )
                                }
                            }
                            if (lesson.objectives.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Surface(color = introSpec.soft, shape = RoundedCornerShape(14.dp)) {
                                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            tr("Goals (~${lesson.estimatedMinutes} min)", "ግቦች (~${lesson.estimatedMinutes} ደቂቃ)"),
                                            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = introSpec.onSoft
                                        )
                                        lesson.objectives.forEach {
                                            Text("• $it", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = introSpec.onSoft)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Linked skill hubs
                if (lesson.readingPassageId != null || lesson.listeningTrackId != null || lesson.speakingScenarioId != null || lesson.writingTask != null) {
                    item {
                        AnimatedEntrance(key = "CurriculumScreens_917") {
                            SectionHeader(tr("Integrated skill activities", "አብራሪ የክህሎት ተግባራት"), "አብራሪ የክህሎት ተግባራት")
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                lesson.readingPassageId?.let { id ->
                                    ColorfulChunkyButton(tr("Reading passage", "የንባብ ጽሑፍ"), { onOpenReading(id) }, VibrantTone.BLUE, icon = AcademyBoldIcons.BookOpen, minHeight = 46.dp)
                                }
                                lesson.listeningTrackId?.let { id ->
                                    ColorfulChunkyButton(tr("Listening audio", "የማዳመጥ ድምፅ"), { onOpenListening(id) }, VibrantTone.VIOLET, icon = AcademyBoldIcons.Headphones, minHeight = 46.dp)
                                }
                                lesson.speakingScenarioId?.let { id ->
                                    ColorfulChunkyButton(tr("Speaking scenario", "የንግግር ሁኔታ"), { onOpenSpeaking(id) }, VibrantTone.TANGERINE, icon = AcademyBoldIcons.Mic, minHeight = 46.dp)
                                }
                                lesson.writingTask?.let { wt ->
                                    ColorfulChunkyButton(tr("Writing task", "የጽሑፍ ተግባር"), { onOpenWriting(wt.id) }, VibrantTone.CORAL, icon = AcademyBoldIcons.Pen, minHeight = 46.dp)
                                }
                            }
                        }
                    }
                }

                item { SectionHeader(tr("Lesson guide", "የትምህርቱ መመሪያ"), "የትምህርቱ መመሪያ") }
                item {
                    AnimatedEntrance(key = "CurriculumScreens_938") {
                        val blocks: List<ContentBlock> = if (ui.isAmharicUi && ui.showAmharic && state.amharicBlocks.isNotEmpty()) state.amharicBlocks else lesson.contentBlocks
                        ContentBlocksList(blocks.ifEmpty { lesson.contentBlocks })
                    }
                }

                if (state.vocabWords.isNotEmpty()) {
                    item { SectionHeader(tr("Target vocabulary (${state.vocabWords.size})", "ዒላማ ቃላት (${state.vocabWords.size})"), "ዒላማ ቃላት (${state.vocabWords.size})") }
                    items(state.vocabWords, key = { it.id }) { w ->
                        Surface(
                            onClick = { onOpenWord(w.id) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, vibrantSpec(VibrantTone.SKY).fill.copy(alpha = 0.22f))
                        ) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                                headlineContent = {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(w.word, fontWeight = FontWeight.Bold)
                                        Text(w.partOfSpeech, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                },
                                supportingContent = { Text(w.translationAm.ifBlank { w.definitionEn }, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                trailingContent = {
                                    IconButton(onClick = { vm.playWord(w) }) {
                                        Icon(AcademyBoldIcons.Volume, tr("Play ${w.word}", "አሰማ"), tint = vibrantSpec(VibrantTone.SKY).strongInk)
                                    }
                                }
                            )
                        }
                    }
                }

                if (state.grammarTopics.isNotEmpty()) {
                    item { SectionHeader(tr("Grammar rules & Amharic transfer notes", "የሰዋሰው ህጎች እና ከአማርኛ የሚመጡ ስህተቶች"), "የሰዋሰው ህጎች") }
                    items(state.grammarTopics, key = { it.id }) { g ->
                        AcademyCard(
                            onClick = { onOpenGrammar(g.id) },
                            contentPadding = PaddingValues(6.dp),
                            borderColor = vibrantSpec(VibrantTone.VIOLET).fill.copy(alpha = 0.25f)
                        ) {
                            ListItem(
                                colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                                headlineContent = { Text(g.titleEn, fontWeight = FontWeight.ExtraBold) },
                                supportingContent = { Text(if (ui.showAmharic) g.titleAm else g.summaryEn, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                leadingContent = { VibrantIconBadge(AcademyBoldIcons.Sparkles, VibrantTone.VIOLET, size = 40.dp) },
                                trailingContent = { Icon(Icons.Default.ChevronRight, null) }
                            )
                        }
                    }
                }

                lesson.speakingTask?.let { st ->
                    item {
                        AnimatedEntrance(key = "CurriculumScreens_991") {
                            AcademyCard(
                                containerColor = vibrantSpec(VibrantTone.GREEN).soft,
                                borderColor = vibrantSpec(VibrantTone.GREEN).fill.copy(alpha = 0.30f)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        VibrantIconBadge(AcademyBoldIcons.Mic, VibrantTone.GREEN, size = 36.dp, filled = true)
                                        Text(
                                            tr("Speaking practice", "የንግግር ልምምድ"),
                                            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold,
                                            color = vibrantSpec(VibrantTone.GREEN).onSoft
                                        )
                                    }
                                    BilingualBlock(st.promptEn, st.promptAm)
                                    if (st.keyPhrases.isNotEmpty()) Text(st.keyPhrases.joinToString("\n") { "• $it" }, style = MaterialTheme.typography.bodySmall)
                                    if (st.sampleAnswerEn.isNotBlank()) {
                                        HorizontalDivider()
                                        Text(tr("Model answer", "ናሙና መልስ"), style = MaterialTheme.typography.labelLarge)
                                        Text(st.sampleAnswerEn, style = MaterialTheme.typography.bodyMedium)
                                        OutlineChunkyButton(
                                            text = tr("Listen to model", "ናሙናውን አዳምጥ"),
                                            onClick = { vm.playAssetOrText(null, st.sampleAnswerEn) },
                                            tone = VibrantTone.GREEN,
                                            icon = AcademyBoldIcons.Volume
                                        )
                                    }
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
