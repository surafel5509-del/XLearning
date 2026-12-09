@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.englishmaster.academy.ui.home

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.domain.engine.analytics.FocusSessionPlanner
import com.englishmaster.academy.domain.model.PlanTask
import com.englishmaster.academy.domain.engine.illustrations.PictureConceptItem
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.illustrations.AcademyAnimatedProgress
import com.englishmaster.academy.ui.illustrations.CharacterCoachCard
import com.englishmaster.academy.ui.illustrations.CoachTone
import com.englishmaster.academy.ui.illustrations.IllustrationArt
import com.englishmaster.academy.ui.illustrations.SunnyChunkyButton
import com.englishmaster.academy.ui.illustrations.categoryPreviewItem
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.theme.accentColor
import com.englishmaster.academy.ui.theme.tr
import com.englishmaster.academy.ui.util.formatMinutes
import java.time.format.DateTimeFormatter
import java.util.Locale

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
    onOpenSettings: () -> Unit,
    onStartFocus: () -> Unit = {},
    onOpenWeaknessQuiz: () -> Unit = {},
    onOpenReading: () -> Unit = {},
    onOpenListening: () -> Unit = {},
    onOpenSpeaking: () -> Unit = {},
    onOpenGames: () -> Unit = {},
    onOpenPictures: () -> Unit = {}
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val snap = state.snapshot
    val brand = academyBrand

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = {
            val dateLine = snap?.let { s ->
                if (ui.isAmharicUi) "${s.today} · የዕለት እቅድዎ · 100% ከመስመር ውጭ"
                else "${s.today.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH))} · Your offline daily plan"
            } ?: tr("Your offline daily English plan", "የዕለት እቅድዎ · 100% ከመስመር ውጭ")
            AcademyTopBar(
                title = snap?.profile?.let { tr("Hello, ${it.displayName}!", "ሰላም፣ ${it.displayName}!") } ?: "English Master Academy",
                subtitle = dateLine,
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
                val goalFraction = snap.goalFraction
                val levelFraction = snap.levelFraction
                val plan = snap.studyPlan
                val planProgress = FocusSessionPlanner.progressOf(plan)
                val streakAtRisk = FocusSessionPlanner.isStreakAtRisk(
                    p.currentStreak, p.lastActiveDate, snap.today, snap.todayStat.totalXp
                )
                val goalMet = snap.todayStat.totalXp >= p.dailyXpGoal
                val goalPercent = rememberCountUp((goalFraction * 100).toInt())
                val dueCount = rememberCountUp(snap.dueReviewCount)
                val masteredCount = rememberCountUp(snap.masteredWords)
                val lessonCount = rememberCountUp(snap.completedLessons)

                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding).testTag("home_root_list"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (streakAtRisk) {
                        item(key = "streak_risk") {
                            AnimatedEntrance(key = "streak_risk") {
                                StatusBanner(
                                    icon = Icons.Default.LocalFireDepartment,
                                    title = tr("Your ${p.currentStreak}-day streak needs 10 XP today", "የ${p.currentStreak} ቀን ተከታታይዎ ዛሬ 10 XP ይፈልጋል"),
                                    body = tr("Finish one short task or the Daily Challenge before midnight to keep it alive.", "ተከታታይዎን ለመጠበቅ አንድ አጭር ተግባር ወይም የዕለቱን ፈተና ያጠናቅቁ።"),
                                    tint = brand.warning,
                                    containerColor = brand.warningContainer.copy(alpha = if (isDarkSurface()) 0.55f else 0.75f),
                                    actionLabel = tr("Focus", "ትኩረት"),
                                    onAction = onStartFocus
                                )
                            }
                        }
                    } else if (goalMet) {
                        item(key = "goal_met") {
                            AnimatedEntrance(key = "goal_met") {
                                Box(Modifier.fillMaxWidth()) {
                                    StatusBanner(
                                        icon = Icons.Default.Celebration,
                                        title = tr("Daily XP goal reached — ${snap.todayStat.totalXp}/${p.dailyXpGoal} XP", "የዛሬ XP ግብ ተደርሷል — ${snap.todayStat.totalXp}/${p.dailyXpGoal}"),
                                        body = tr("Keep going if you have time, or finish calmly with due flashcards.", "ጊዜ ካለዎት ይቀጥሉ፣ ወይም በተመለሱ ካርዶች በሰላም ይጨርሱ።"),
                                        tint = brand.success,
                                        containerColor = brand.successContainer.copy(alpha = if (isDarkSurface()) 0.55f else 0.75f)
                                    )
                                    ConfettiBurst(trigger = "goal:${snap.today}", modifier = Modifier.matchParentSize())
                                }
                            }
                        }
                    }

                    item(key = "greeting") {
                        AnimatedEntrance(key = "greeting") {
                            MarkerHeadline(
                                lead = tr("Ready to", "ዛሬ"),
                                highlight = tr("learn", "ይማሩ"),
                                tail = tr("today?", "ዝግጁ ናችሁ?"),
                                tone = VibrantTone.BLUE,
                                fontSize = 26.sp,
                                testTag = "home_marker_headline"
                            )
                        }
                    }

                    // Daily focus hero
                    item(key = "hero") {
                        AnimatedEntrance(key = "hero") {
                            AcademyHeroCard {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OverlineLabel(
                                        tr("TODAY'S LEARNING COMMAND", "የዛሬ የትምህርት ማዕከል"),
                                        modifier = Modifier.weight(1f),
                                        color = brand.onHeroMuted
                                    )
                                    HeroPill(
                                        AcademyBoldIcons.Flag,
                                        tr("${p.currentLevel.shortLabel} → ${p.targetLevel.shortLabel}", "ግብ ${p.targetLevel.shortLabel}"),
                                        iconTint = brand.onHero
                                    )
                                    state.illustrations.coach("ill_228_boy", "home_hero_${snap.today}")?.let { heroCoach ->
                                        IllustrationArt(
                                            item = heroCoach, modifier = Modifier.size(46.dp), targetPx = 144,
                                            showHalo = false, contentDescription = null
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            tr("Rank ${snap.rank.levelNumber} · ${if (ui.isAmharicUi) snap.rank.titleAm else snap.rank.titleEn}", snap.rank.titleAm),
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = brand.onHero,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            tr(
                                                "${snap.todayStat.totalXp} / ${p.dailyXpGoal} XP today · ${snap.rank.xpIntoLevel}/${snap.rank.xpForNextLevel} to next rank",
                                                "ዛሬ ${snap.todayStat.totalXp} / ${p.dailyXpGoal} XP · ለቀጣይ ${snap.rank.xpIntoLevel}/${snap.rank.xpForNextLevel}"
                                            ),
                                            color = brand.onHeroMuted,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        AcademyAnimatedProgress(
                                            fraction = snap.rank.fraction,
                                            modifier = Modifier.fillMaxWidth(),
                                            color = brand.heroHighlight,
                                            trackColor = Color.White.copy(alpha = 0.20f),
                                            height = 8.dp
                                        )
                                    }
                                    ProgressRing(
                                        fraction = goalFraction,
                                        centerText = "$goalPercent%",
                                        caption = tr("goal", "ግብ"),
                                        size = 84.dp,
                                        strokeWidth = 8.dp,
                                        color = brand.heroHighlight,
                                        trackColor = Color.White.copy(alpha = 0.18f),
                                        contentColor = brand.onHero,
                                        captionColor = brand.onHeroMuted
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    HeroPill(AcademyBoldIcons.Flame, tr("${p.currentStreak}-day streak", "${p.currentStreak} ቀን ተከታታይ"))
                                    HeroPill(AcademyBoldIcons.Bolt, tr("${p.totalXp} total XP", "ጠቅላላ ${p.totalXp} XP"), iconTint = brand.onHero)
                                    HeroPill(Icons.Default.Schedule, formatMinutes(snap.todayStat.totalSeconds), iconTint = brand.onHero)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HeroButton(
                                        text = if (planProgress.isEmpty) tr("Open study plan", "ዕቅድ ክፈት")
                                            else if (planProgress.allComplete) tr("Review focus plan", "እቅድ ይገምግሙ")
                                            else tr("Start focus session", "ትኩረት ጀምር"),
                                        icon = AcademyBoldIcons.Target,
                                        onClick = onStartFocus,
                                        modifier = Modifier.weight(1.25f).testTag("home_start_focus")
                                    )
                                    val next = snap.nextLesson
                                    HeroButton(
                                        text = tr("Open lesson", "ትምህርት"),
                                        icon = AcademyBoldIcons.BookOpen,
                                        primary = false,
                                        onClick = {
                                            if (next != null) onOpenLesson(next.id) else onOpenLevel(p.currentLevel.code)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // Quick metrics
                    item(key = "metrics") {
                        AnimatedEntrance(key = "metrics") {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MetricTile(
                                    tr("Reviews due", "የድግግሞሽ"), "$dueCount", AcademyBoldIcons.Cards,
                                    Modifier.weight(1f), MaterialTheme.colorScheme.secondary, onClick = onOpenFlashcards
                                )
                                MetricTile(
                                    tr("Mastered", "የተቆጣጠሩ"), "$masteredCount", AcademyBoldIcons.Star,
                                    Modifier.weight(1f), MaterialTheme.colorScheme.tertiary
                                )
                                MetricTile(
                                    tr("Lessons", "ትምህርቶች"), "$lessonCount", AcademyBoldIcons.Check,
                                    Modifier.weight(1f), MaterialTheme.colorScheme.primary,
                                    subtitle = "${snap.levelCoreCompleted}/${snap.levelCoreTotal} ${p.currentLevel.shortLabel}",
                                    onClick = { onOpenLevel(p.currentLevel.code) }
                                )
                            }
                        }
                    }

                    // This week strip
                    item(key = "week") {
                        AnimatedEntrance(key = "week") {
                            AcademyCard(contentPadding = PaddingValues(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        OverlineLabel(tr("CONSISTENCY", "ቀጣይነት"))
                                        Text(tr("This week", "በዚህ ሳምንት"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("${snap.weekXp} XP", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        Text(formatMinutes(snap.weekSeconds), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = onOpenStats) {
                                        Icon(Icons.Default.Insights, contentDescription = tr("Open analytics", "ሪፖርት ክፈት"), tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                WeeklyActivityStrip(days = snap.weekSeries, today = snap.today, dailyXpGoal = p.dailyXpGoal)
                            }
                        }
                    }

                    // Continue learning
                    item(key = "continue_header") {
                        AnimatedEntrance(key = "continue_header", modifier = Modifier.testTag("home_continue_header")) {
                            SectionHeader(
                                tr("Continue learning", "መማርዎን ይቀጥሉ"), "መማርዎን ይቀጥሉ",
                                overlineEn = "CURRICULUM", overlineAm = "ሥርዓተ ትምህርት",
                                actionLabel = tr("${p.currentLevel.shortLabel} map", "${p.currentLevel.shortLabel} ካርታ"),
                                onAction = { onOpenLevel(p.currentLevel.code) }
                            )
                        }
                    }
                    item(key = "continue_card") {
                        AnimatedEntrance(key = "continue_card") {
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
                                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                                    contentPadding = PaddingValues(18.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        ProgressRing(
                                            fraction = levelFraction,
                                            centerText = "${snap.levelCoreCompleted}/${snap.levelCoreTotal}",
                                            size = 56.dp,
                                            strokeWidth = 6.dp,
                                            color = p.currentLevel.accentColor()
                                        )
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            OverlineLabel(tr("UP NEXT · LESSON ${lesson.lessonNumber}", "ቀጣይ · ትምህርት ${lesson.lessonNumber}"))
                                            Text(
                                                tr("${lesson.estimatedMinutes} min · +${lesson.xpReward} XP · ${p.currentLevel.shortLabel} core", "${lesson.estimatedMinutes} ደቂቃ · +${lesson.xpReward} XP · ${p.currentLevel.shortLabel}"),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    BilingualBlock(
                                        lesson.titleEn, lesson.titleAm,
                                        enStyle = MaterialTheme.typography.titleLarge, enWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(
                                            tr("Resume lesson", "ትምህርቱን ቀጥል"),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        WaveformRoundButton(
                                            onClick = { onOpenLesson(lesson.id) },
                                            contentDescription = tr("Open lesson", "ትምህርቱን ክፈት"),
                                            tone = VibrantTone.LIME,
                                            icon = AcademyBoldIcons.Play,
                                            size = 46.dp,
                                            testTag = "home_resume_lesson"
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Picture Studio feature card (verified bundled illustrations)
                    if (state.illustrations.isReady) {
                        item(key = "picture_studio") {
                            AnimatedEntrance(key = "picture_studio") {
                                val art = state.illustrations
                                val previews = listOfNotNull(
                                    categoryPreviewItem(art.items, PictureConceptItem.CATEGORY_ANIMALS),
                                    categoryPreviewItem(art.items, PictureConceptItem.CATEGORY_FRUITS),
                                    categoryPreviewItem(art.items, PictureConceptItem.CATEGORY_ABCD)
                                )
                                AcademyCard(
                                    onClick = onOpenPictures,
                                    modifier = Modifier.fillMaxWidth().testTag("home_picture_studio"),
                                    containerColor = brand.pastelBlue,
                                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(24.dp),
                                    contentPadding = PaddingValues(16.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            OverlineLabel(tr("NEW · PICTURE STUDIO", "አዲስ · የስዕል ስቱዲዮ"), color = brand.onPastelBlue)
                                            Text(
                                                tr("See it, hear it, match it", "ተመልከት፣ አዳምጥ፣ አማካይ"),
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = brand.onPastelBlue
                                            )
                                            Text(
                                                tr("${art.shippedCount} illustrations across A–Z, numbers, animals, food, objects & tools.", "ከA–Z፣ ቁጥሮች፣ እንስሳት፣ ፍሬዎችና እቃዎች ጋር ${art.shippedCount} ስዕሎች።"),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = brand.onPastelBlue.copy(alpha = 0.88f)
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                                            previews.forEachIndexed { idx, item ->
                                                Surface(
                                                    shape = RoundedCornerShape(16.dp),
                                                    color = MaterialTheme.colorScheme.surface,
                                                    border = BorderStroke(1.5.dp, Color.White),
                                                    shadowElevation = 2.dp
                                                ) {
                                                    IllustrationArt(
                                                        item = item,
                                                        modifier = Modifier.size(if (idx == 0) 62.dp else 54.dp),
                                                        targetPx = 192,
                                                        corner = 14.dp,
                                                        showHalo = false
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    SunnyChunkyButton(
                                        text = tr("Play a picture round", "የስዕል ዙር ጫወት"),
                                        onClick = onOpenPictures,
                                        icon = AcademyBoldIcons.Play,
                                        modifier = Modifier.fillMaxWidth().testTag("home_picture_play")
                                    )
                                }
                            }
                        }
                        item(key = "home_coach") {
                            AnimatedEntrance(key = "home_coach") {
                                val (tipEn, tipAm) = if (snap.dueReviewCount > 0) {
                                    "You have ${snap.dueReviewCount} cards due. A short review first makes today's new words stick faster." to
                                        "${snap.dueReviewCount} የመድገም ካርዶች አሉ። አጭር ግምገማ አዲስ ቃላትን ያጠናክራል።"
                                } else {
                                    "Connect each new word to a picture and say it aloud once — seeing + hearing builds stronger memory." to
                                        "እያንዳንዱን አዲስ ቃል ከስዕል ጋር ያያይዙና አንድ ጊዜ በድምፅ ይንገሩት።"
                                }
                                CharacterCoachCard(
                                    mascot = state.illustrations.coach("ill_170_girl", "home_${snap.today}"),
                                    messageEn = tipEn,
                                    messageAm = tipAm,
                                    tone = CoachTone.TIP,
                                    compact = true
                                )
                            }
                        }
                    }

                    // Quick launch studio grid
                    item(key = "quick_header") {
                        AnimatedEntrance(key = "quick_header") {
                            SectionHeader(
                                tr("Quick launch", "ፈጣን መነሻ"), "ፈጣን መነሻ",
                                overlineEn = "STUDY MODES", overlineAm = "የጥናት ዘዴዎች"
                            )
                        }
                    }
                    item(key = "quick_grid") {
                        AnimatedEntrance(key = "quick_grid") {
                            val tiles = listOf(
                                QuickSpec(AcademyBoldIcons.Star, tr("Daily challenge", "የዕለቱ ፈተና"), tr("10 Qs", "10"), VibrantTone.SUNNY, onOpenDaily),
                                QuickSpec(AcademyBoldIcons.Cards, tr("Flashcards", "ካርዶች"), "${snap.dueReviewCount}", VibrantTone.GREEN, onOpenFlashcards),
                                QuickSpec(AcademyBoldIcons.BookOpen, tr("Reading", "ንባብ"), null, VibrantTone.BLUE, onOpenReading),
                                QuickSpec(AcademyBoldIcons.Headphones, tr("Listening", "ማዳመጥ"), null, VibrantTone.VIOLET, onOpenListening),
                                QuickSpec(AcademyBoldIcons.Mic, tr("Speaking", "ንግግር"), null, VibrantTone.TANGERINE, onOpenSpeaking),
                                QuickSpec(AcademyBoldIcons.Gamepad, tr("Game arcade", "ጨዋታዎች"), tr("13", "13"), VibrantTone.CORAL, onOpenGames)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                tiles.chunked(3).forEach { rowItems ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        rowItems.forEach { spec ->
                                            QuickActionTile(
                                                icon = spec.icon,
                                                title = spec.title,
                                                subtitle = spec.badge,
                                                tone = spec.tone,
                                                onClick = spec.onClick,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Word of the day
                    snap.wordOfDay?.let { w ->
                        item(key = "wotd") {
                            AnimatedEntrance(key = "wotd") {
                                AcademyCard(
                                    onClick = { onOpenWord(w.id) },
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = if (isDarkSurface()) 0.42f else 0.38f),
                                    borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f),
                                    contentPadding = PaddingValues(18.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            OverlineLabel(tr("WORD OF THE DAY", "የዕለቱ ቃል"), color = MaterialTheme.colorScheme.tertiary)
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(
                                                    w.word, style = MaterialTheme.typography.headlineSmall,
                                                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f, fill = false),
                                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                                )
                                                CefrChip(w.level)
                                            }
                                            Text(
                                                listOf(w.partOfSpeech, w.ipaUs).filter { it.isNotBlank() }.joinToString(" · "),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2, overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                w.translationAm.ifBlank { w.definitionEn },
                                                style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis
                                            )
                                            if (ui.showAmharic && w.translationAm.isNotBlank()) {
                                                Text(
                                                    w.definitionEn, style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2, overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        val wotdArt = state.illustrations.forWordId(w.id) ?: state.illustrations.forConcept(w.normalizedWord)
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (wotdArt != null) {
                                                IllustrationArt(
                                                    item = wotdArt,
                                                    modifier = Modifier.size(82.dp),
                                                    targetPx = 256,
                                                    corner = 18.dp,
                                                    tintPastel = brand.pastelLemon
                                                )
                                            }
                                            WaveformRoundButton(
                                                onClick = vm::playWordOfDay,
                                                contentDescription = tr("Pronounce ${w.word}", "አሰማ"),
                                                tone = VibrantTone.SUNNY,
                                                icon = AcademyBoldIcons.Volume,
                                                size = 44.dp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Daily plan
                    if (plan != null) {
                        item(key = "plan_header") {
                            AnimatedEntrance(key = "plan_header") {
                                SectionHeader(
                                    tr("Today's adaptive plan", "የዛሬ ተለዋዋጭ እቅድ"), "የዛሬ ተለዋዋጭ እቅድ",
                                    overlineEn = "PERSONALIZED FOR YOU", overlineAm = "ለእርስዎ የተዘጋጀ",
                                    countText = "${planProgress.completedTasks}/${planProgress.totalTasks}",
                                    actionLabel = tr("Daily challenge", "የዕለቱ ፈተና"), onAction = onOpenDaily
                                )
                            }
                        }
                        item(key = "plan_card") {
                            AnimatedEntrance(key = "plan_card") {
                                AcademyCard(contentPadding = PaddingValues(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        ProgressRing(
                                            fraction = planProgress.taskFraction,
                                            centerText = "${(planProgress.taskFraction * 100).toInt()}%",
                                            size = 52.dp, strokeWidth = 5.dp
                                        )
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                tr("${planProgress.completedTasks} of ${planProgress.totalTasks} tasks · ${planProgress.completedMinutes}/${plan.targetMinutes} min", "${planProgress.completedTasks} ከ${planProgress.totalTasks} ተግባራት · ${planProgress.completedMinutes}/${plan.targetMinutes} ደቂቃ"),
                                                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2
                                            )
                                            LinearProgressIndicator(
                                                progress = { planProgress.minuteFraction },
                                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
                                            )
                                        }
                                        ColorfulChunkyButton(
                                            text = tr("Focus", "ትኩረት"),
                                            onClick = onStartFocus,
                                            tone = VibrantTone.TANGERINE,
                                            icon = AcademyBoldIcons.Target,
                                            minHeight = 42.dp
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    plan.tasks.forEachIndexed { idx, task ->
                                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                        val title = if (ui.isAmharicUi) task.titleAm.ifBlank { task.titleEn } else task.titleEn
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Checkbox(checked = task.completed, onCheckedChange = { vm.toggleTask(task) })
                                            IconBadge(
                                                task.type.taskIcon(), size = 32.dp, iconSize = 17.dp, corner = 10.dp,
                                                tint = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                                            )
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    title, style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (task.completed) FontWeight.Normal else FontWeight.SemiBold,
                                                    textDecoration = if (task.completed) TextDecoration.LineThrough else null,
                                                    maxLines = 2, overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    tr("${task.estimatedMinutes} min · +${task.xpReward} XP", "${task.estimatedMinutes} ደቂቃ · +${task.xpReward} XP"),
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
                    }

                    if (snap.weaknesses.isNotEmpty()) {
                        item(key = "weak_header") {
                            AnimatedEntrance(key = "weak_header") {
                                SectionHeader(
                                    tr("Focus areas from your mistakes", "ከስህተቶችዎ የተመሰረቱ ትኩረቶች"), "ከስህተቶችዎ ትኩረቶች",
                                    overlineEn = if (snap.unresolvedMistakeCount > 0) "${snap.unresolvedMistakeCount} OPEN MISTAKES" else "SMART DIAGNOSTICS",
                                    overlineAm = "የድክመት ትንታኔ",
                                    actionLabel = tr("Repair quiz", "ማጠናከሪያ"), onAction = onOpenWeaknessQuiz
                                )
                            }
                        }
                        snap.weaknesses.take(3).forEachIndexed { idx, wk ->
                            item(key = "weak_${wk.skill.name}_${wk.topicTag}_$idx") {
                                AnimatedEntrance(key = "weak_${wk.skill.name}_${wk.topicTag}_$idx") {
                                    val wkSpec = vibrantSpec(VibrantTone.CORAL)
                                    Surface(
                                        color = wkSpec.soft,
                                        shape = RoundedCornerShape(18.dp),
                                        border = BorderStroke(1.2.dp, wkSpec.fill.copy(alpha = 0.28f))
                                    ) {
                                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                VibrantIconBadge(wk.skill.skillIcon(), VibrantTone.CORAL, size = 38.dp, filled = true)
                                                Column(Modifier.weight(1f)) {
                                                    Text(
                                                        tr("${wk.skill.labelEn} · ${wk.displayTopic}", "${wk.skill.labelAm} · ${wk.displayTopic}"),
                                                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold,
                                                        color = wkSpec.onSoft
                                                    )
                                                    Text(
                                                        tr("${wk.occurrences} occurrences · priority ${(wk.severity * 100).toInt()}%", "${wk.occurrences} ጊዜ · ቅድሚያ ${(wk.severity * 100).toInt()}%"),
                                                        style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = wkSpec.onSoft
                                                    )
                                                }
                                            }
                                            BilingualBlock(
                                                wk.recommendationEn, wk.recommendationAm,
                                                enStyle = MaterialTheme.typography.bodySmall, amStyle = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "footer_actions") {
                        AnimatedEntrance(key = "footer_actions") {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlineChunkyButton(
                                    text = tr("Flashcards", "ካርዶች"), onClick = onOpenFlashcards,
                                    tone = VibrantTone.GREEN, icon = AcademyBoldIcons.Cards,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlineChunkyButton(
                                    text = tr("Progress", "እድገት"), onClick = onOpenStats,
                                    tone = VibrantTone.VIOLET, icon = AcademyBoldIcons.Trophy,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class QuickSpec(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val badge: String?,
    val tone: VibrantTone,
    val onClick: () -> Unit
)
