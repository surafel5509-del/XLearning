package com.englishmaster.academy.ui.practice

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.core.common.GameType
import com.englishmaster.academy.domain.engine.illustrations.PictureConceptItem
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.illustrations.CharacterCoachCard
import com.englishmaster.academy.ui.illustrations.CoachTone
import com.englishmaster.academy.ui.illustrations.IllustrationArt
import com.englishmaster.academy.ui.illustrations.SunnyChunkyButton
import com.englishmaster.academy.ui.illustrations.categoryPreviewItem
import com.englishmaster.academy.ui.illustrations.rememberIllustrationSnapshot
import com.englishmaster.academy.ui.study.SrsHomeViewModel
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.theme.tr

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PracticeHubScreen(
    srsVm: SrsHomeViewModel,
    onDaily: () -> Unit,
    onCustom: () -> Unit,
    onWeakness: () -> Unit,
    onFlashcards: () -> Unit,
    onGames: () -> Unit,
    onExams: () -> Unit,
    onPlacement: () -> Unit,
    onSearch: () -> Unit,
    overview: PracticeHubOverviewState = PracticeHubOverviewState(loading = false),
    onOpenExam: (String) -> Unit = {},
    onPlayGame: (GameType) -> Unit = {},
    onPictures: () -> Unit = {}
) {
    val s by srsVm.state.collectAsStateWithLifecycle()
    val artSnap = rememberIllustrationSnapshot()
    val brand = academyBrand
    val ui = LocalAcademyUi.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(srsVm)) },
        topBar = {
            AcademyTopBar(
                tr("Practice & Test", "ልምምድና ፈተና"),
                tr("${s.level.shortLabel} → ${overview.targetLevel.shortLabel} · ${s.dueCount} flashcards due", "${s.level.shortLabel} · ${s.dueCount} ካርዶች"),
                actions = { IconButton(onClick = onSearch) { Icon(Icons.Default.Search, tr("Search", "ፈልግ")) } }
            )
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "daily_hero") {
                AnimatedEntrance(key = "daily_hero") {
                    AcademyHeroCard {
                        OverlineLabel(tr("DAILY RETENTION WORKOUT", "የዕለት ማስታወሻ ልምምድ"), color = brand.onHeroMuted)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            IconBadge(
                                AcademyBoldIcons.Bolt, tint = brand.heroHighlight,
                                containerColor = Color.White.copy(alpha = 0.15f), size = 52.dp, iconSize = 28.dp, corner = 16.dp
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    tr("Today's Daily Challenge", "የዛሬው የዕለት ፈተና"),
                                    style = MaterialTheme.typography.headlineSmall, color = brand.onHero, fontWeight = FontWeight.Bold
                                )
                                Text(
                                    tr("10 fresh questions · up to +40 XP · protects your streak", "10 አዲስ ጥያቄዎች · እስከ +40 XP · ተከታታይዎን ይጠብቃል"),
                                    style = MaterialTheme.typography.bodySmall, color = brand.onHeroMuted
                                )
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            HeroPill(AcademyBoldIcons.Bolt, tr("${overview.todayXp}/${overview.dailyXpGoal} XP today", "ዛሬ ${overview.todayXp}/${overview.dailyXpGoal} XP"))
                            HeroPill(AcademyBoldIcons.Cards, tr("${s.dueCount} cards due", "${s.dueCount} ካርዶች"), iconTint = brand.onHero)
                            HeroPill(AcademyBoldIcons.ShieldCheck, tr("${overview.unresolvedMistakes} open mistakes", "${overview.unresolvedMistakes} ስህተቶች"), iconTint = brand.onHero)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            HeroButton(
                                text = tr("Start challenge", "ፈተና ጀምር"),
                                icon = AcademyBoldIcons.Play,
                                onClick = onDaily,
                                modifier = Modifier.weight(1.2f)
                            )
                            HeroButton(
                                text = tr("Custom quiz", "ብጁ ፈተና"),
                                icon = Icons.Default.Tune,
                                primary = false,
                                onClick = onCustom,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (artSnap.isReady) {
                item(key = "picture_studio") {
                    AnimatedEntrance(key = "picture_studio") {
                        AcademyCard(
                            onClick = onPictures,
                            modifier = Modifier.fillMaxWidth().testTag("practice_picture_studio"),
                            containerColor = brand.pastelMint,
                            borderColor = brand.success.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(24.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                IllustrationArt(
                                    item = categoryPreviewItem(artSnap.items, PictureConceptItem.CATEGORY_ANIMALS),
                                    modifier = Modifier.size(76.dp),
                                    targetPx = 256,
                                    corner = 18.dp,
                                    showHalo = false
                                )
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    OverlineLabel(tr("VISUAL VOCABULARY", "የስዕል ቃላት"), color = brand.onPastelMint)
                                    Text(
                                        tr("Picture Studio", "የስዕል ስቱዲዮ"),
                                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = brand.onPastelMint
                                    )
                                    Text(
                                        tr("8 tactile rounds · A–Z, digits & 205 clear picture concepts", "8 ዙሮች · A–Z፣ ቁጥሮችና 205 ግልጽ ስዕሎች"),
                                        style = MaterialTheme.typography.bodySmall, color = brand.onPastelMint.copy(alpha = 0.9f)
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            SunnyChunkyButton(
                                text = tr("Play picture round", "የስዕል ዙር ጫወት"),
                                onClick = onPictures,
                                icon = AcademyBoldIcons.Play,
                                modifier = Modifier.fillMaxWidth().testTag("practice_picture_play")
                            )
                        }
                    }
                }
                item(key = "practice_coach") {
                    AnimatedEntrance(key = "practice_coach") {
                        CharacterCoachCard(
                            mascot = artSnap.coach("ill_263_fox", "practice_hub"),
                            messageEn = if (overview.unresolvedMistakes > 0)
                                "Mix one repair quiz with one picture round: fix tricky rules, then reward your memory with clear visuals."
                            else
                                "Short, varied practice beats cramming: pair flashcards with a picture round to strengthen recall.",
                            messageAm = "ካርዶችንና የስዕል ዙርን አዋህደው ይለማመዱ — ማየትና መስማት ትውስታን ያጠናክራል።",
                            tone = CoachTone.ENCOURAGE,
                            compact = true
                        )
                    }
                }
            }

            // Exam readiness center
            item(key = "readiness_header") {
                AnimatedEntrance(key = "readiness_header") {
                    SectionHeader(
                        tr("Exam readiness", "የፈተና ዝግጅት"), "የፈተና ዝግጅት",
                        overlineEn = "ASSESSMENT CENTER", overlineAm = "የግምገማ ማዕከል",
                        countText = "${overview.passedExams}/${overview.totalExams}",
                        actionLabel = tr("All exams", "ሁሉም ፈተና"), onAction = onExams
                    )
                }
            }
            item(key = "readiness_card") {
                AnimatedEntrance(key = "readiness_card") {
                    AcademyCard(contentPadding = PaddingValues(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            ProgressRing(
                                fraction = if (overview.totalExams > 0) overview.passedExams.toFloat() / overview.totalExams else 0f,
                                centerText = overview.bestScorePercent?.let { "$it%" } ?: "—",
                                caption = if (overview.bestScorePercent != null) tr("best", "ከፍተኛ") else tr("exams", "ፈተና"),
                                size = 78.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    if (overview.examAttempts == 0) tr("Build your baseline", "መነሻ ደረጃዎን ይለዩ")
                                    else tr("${overview.passedExams} exams passed · ${overview.examAttempts} attempts", "${overview.passedExams} ፈተናዎች አልፈዋል · ${overview.examAttempts} ሙከራዎች"),
                                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    InfoPill(
                                        Icons.Default.Verified,
                                        overview.passRatePercent?.let { tr("$it% pass rate", "$it% ማለፊያ") } ?: tr("No attempts yet", "ምንም ሙከራ የለም"),
                                        tint = MaterialTheme.colorScheme.secondary,
                                        maxLines = 2
                                    )
                                }
                                Text(
                                    tr("Unit, level final, grammar & IELTS/TOEFL-style packs", "የክፍል፣ የመጨረሻ፣ ሰዋሰው እና IELTS/TOEFL አይነት"),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2
                                )
                            }
                        }
                        val rec = overview.nextExam
                        if (rec != null) {
                            Spacer(Modifier.height(12.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    OverlineLabel(tr("RECOMMENDED NEXT · ${rec.level.shortLabel}", "የሚመከር · ${rec.level.shortLabel}"))
                                    Text(
                                        if (ui.isAmharicUi) rec.titleAm.ifBlank { rec.titleEn } else rec.titleEn,
                                        style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        tr("${rec.questionIds.size} questions · ${rec.durationMinutes} min · pass ${rec.passingScorePercent}%", "${rec.questionIds.size} ጥያቄዎች · ${rec.durationMinutes} ደቂቃ · ${rec.passingScorePercent}%"),
                                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                                    )
                                }
                                ColorfulChunkyButton(
                                    text = tr("Open", "ክፈት"),
                                    onClick = { onOpenExam(rec.id) },
                                    tone = VibrantTone.VIOLET, icon = AcademyBoldIcons.Play, minHeight = 42.dp
                                )
                            }
                        }
                    }
                }
            }

            // Memory & repair cards
            item(key = "review_pair") {
                AnimatedEntrance(key = "review_pair") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AcademyCard(
                            onClick = onFlashcards, modifier = Modifier.weight(1f),
                            borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                VibrantIconBadge(AcademyBoldIcons.Cards, VibrantTone.GREEN, size = 38.dp)
                                Text("${s.decks.size} ${tr("decks", "ዴኮች")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.height(10.dp))
                            Text("${s.dueCount}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            Text(tr("SRS cards due", "የSRS ካርዶች"), style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            Text(
                                tr("${s.masteredCount} mastered · ${s.trackedWords} tracked", "${s.masteredCount} የተቆጣጠሩ · ${s.trackedWords} ተከታታይ"),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2
                            )
                        }
                        AcademyCard(
                            onClick = onWeakness, modifier = Modifier.weight(1f),
                            borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.25f)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                VibrantIconBadge(AcademyBoldIcons.Target, VibrantTone.CORAL, size = 38.dp)
                                Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.height(10.dp))
                            Text("${overview.unresolvedMistakes}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            Text(tr("Open mistakes", "ያልተፈቱ ስህተቶች"), style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            Text(
                                tr("Auto-targeted repair quiz", "በራስ-ሰር የተመረጠ ማጠናከሪያ"),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2
                            )
                        }
                    }
                }
            }

            item(key = "targeted") {
                AnimatedEntrance(key = "targeted") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AcademyActionRow(
                            Icons.Default.Tune, tr("Custom Quiz Builder", "ብጁ ፈተና ማዘጋጃ"),
                            tr("Choose skills, CEFR levels and session length.", "ክህሎቶችን፣ የCEFR ደረጃዎችንና ጊዜ ይምረጡ።"),
                            onCustom, tone = VibrantTone.BLUE
                        )
                        AcademyActionRow(
                            Icons.Default.Assignment, tr("Full Exam Library · ${overview.totalExams} exams", "ሙሉ የፈተና ቤተ መጽሐፍት · ${overview.totalExams}"),
                            tr("Timed runner, question palette, flags & answer review.", "ሰዓት የተገደበ፣ ምልክት ማድረጊያና የመልስ ግምገማ።"),
                            onExams, tone = VibrantTone.VIOLET,
                            trailingText = overview.bestScorePercent?.let { tr("Best $it%", "ከፍተኛ $it%") }
                        )
                        AcademyActionRow(
                            Icons.Default.Speed, tr("CEFR Placement Test", "የCEFR ደረጃ መለየት"),
                            tr("Find or re-check your recommended starting level.", "የሚመከርዎትን የመነሻ ደረጃ ይወስኑ።"),
                            onPlacement, tone = VibrantTone.TANGERINE
                        )
                    }
                }
            }

            item(key = "games_header") {
                AnimatedEntrance(key = "games_header") {
                    SectionHeader(
                        tr("Quick game arcade", "ፈጣን ጨዋታዎች"), "ፈጣን ጨዋታዎች",
                        overlineEn = if (overview.gamesPlayed > 0) "${overview.gamesWon} WINS / ${overview.gamesPlayed} PLAYED" else "13 OFFLINE MODES",
                        overlineAm = "13 ከመስመር ውጭ ጨዋታዎች",
                        actionLabel = tr("All games", "ሁሉም"), onAction = onGames
                    )
                }
            }
            item(key = "games_row") {
                AnimatedEntrance(key = "games_row") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickActionTile(
                            AcademyBoldIcons.Cards, tr("Word Match", "ማጣመድ"),
                            onClick = { onPlayGame(GameType.WORD_MATCHING) }, modifier = Modifier.weight(1f),
                            tone = VibrantTone.BLUE
                        )
                        QuickActionTile(
                            AcademyBoldIcons.Grid, tr("Memory", "ትውስታ"),
                            onClick = { onPlayGame(GameType.MEMORY_CARDS) }, modifier = Modifier.weight(1f),
                            tone = VibrantTone.VIOLET
                        )
                        QuickActionTile(
                            AcademyBoldIcons.Bolt, tr("Speed Quiz", "ፍጥነት"),
                            onClick = { onPlayGame(GameType.SPEED_QUIZ) }, modifier = Modifier.weight(1f),
                            tone = VibrantTone.SUNNY
                        )
                    }
                }
            }
        }
    }
}
