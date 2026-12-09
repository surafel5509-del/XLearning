package com.englishmaster.academy.ui.skills

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.PhraseKind
import com.englishmaster.academy.core.common.Skill
import com.englishmaster.academy.domain.engine.analytics.SkillSummary
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.illustrations.AcademyAnimatedProgress
import com.englishmaster.academy.ui.illustrations.IllustrationArt
import com.englishmaster.academy.ui.illustrations.rememberIllustrationSnapshot
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.theme.tr

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkillsHubScreen(
    vm: SkillsHubViewModel,
    onOpenReading: () -> Unit,
    onOpenListening: () -> Unit,
    onOpenSpeaking: () -> Unit,
    onOpenWriting: () -> Unit,
    onOpenPhrases: (PhraseKind) -> Unit,
    onOpenPronunciation: () -> Unit,
    onOpenReadingItem: (String) -> Unit = {},
    onOpenListeningItem: (String) -> Unit = {},
    onOpenSpeakingItem: (String) -> Unit = {}
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val brand = academyBrand
    val skillsArt = rememberIllustrationSnapshot()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = {
            AcademyTopBar(
                tr("Language Skills", "የቋንቋ ክህሎቶች"),
                tr("Read · Listen · Speak · Write", "አንብብ · አዳምጥ · ተናገር · ጻፍ")
            )
        }
    ) { padding ->
        val scopeLabel = if (state.allLevels) tr("All CEFR levels", "ሁሉም ደረጃዎች") else state.activeLevel.shortLabel
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "skills_hero") {
                AnimatedEntrance(key = "skills_hero") {
                    AcademyHeroCard {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            OverlineLabel(tr("SKILL STUDIO", "የክህሎት ስቱዲዮ"), modifier = Modifier.weight(1f), color = brand.onHeroMuted)
                            skillsArt.coach("ill_170_girl", "skills_hero")?.let { c ->
                                IllustrationArt(c, Modifier.size(48.dp), targetPx = 144, showHalo = false, contentDescription = null)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    tr("Train all four skills in balance", "አራቱንም ክህሎቶች በሚዛናዊ ሁኔታ ያለማዱ"),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = brand.onHero
                                )
                                Text(
                                    tr(
                                        "$scopeLabel · ${state.totalDone}/${state.totalItems} graded activities complete · ${state.writingCount} writings saved",
                                        "$scopeLabel · ${state.totalDone}/${state.totalItems} ተግባራት ተጠናቅቀዋል · ${state.writingCount} ጽሑፎች"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = brand.onHeroMuted
                                )
                            }
                            ProgressRing(
                                fraction = state.completionFraction,
                                centerText = "${(state.completionFraction * 100).toInt()}%",
                                caption = tr("done", "ተጠናቅቋል"),
                                size = 80.dp,
                                color = brand.heroHighlight,
                                trackColor = Color.White.copy(alpha = 0.18f),
                                contentColor = brand.onHero,
                                captionColor = brand.onHeroMuted
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            HeroPill(AcademyBoldIcons.BookOpen, "${state.readingDone}/${state.readingCount}", iconTint = brand.onHero)
                            HeroPill(AcademyBoldIcons.Headphones, "${state.listeningDone}/${state.listeningCount}", iconTint = brand.onHero)
                            HeroPill(AcademyBoldIcons.Mic, "${state.speakingDone}/${state.speakingCount}", iconTint = brand.onHero)
                            HeroPill(AcademyBoldIcons.Pen, tr("${state.writingCount} saved", "${state.writingCount} ጽሑፍ"))
                        }
                    }
                }
            }

            item(key = "level_filter") {
                AnimatedEntrance(key = "level_filter") {
                    ChipSelectorRow(
                        items = CefrLevel.entries,
                        selected = if (state.allLevels) null else state.activeLevel,
                        label = { it.shortLabel },
                        onSelect = { lv -> vm.refresh(lv ?: state.activeLevel, allLevels = lv == null) },
                        allLabel = tr("All levels", "ሁሉም")
                    )
                }
            }

            item {
                AnimatedEntrance(key = "SkillsHubScreen_124") {
                    SectionHeader(
                        tr("Core skill studios", "ዋና የክህሎት ስቱዲዮዎች"), "ዋና የክህሎት ስቱዲዮዎች",
                        overlineEn = "PRACTICE WITH FEEDBACK", overlineAm = "ከግብረ መልስ ጋር"
                    )
                }
            }

            item(key = "reading") {
                AnimatedEntrance(key = "reading") {
                    val next = state.nextReading
                    SkillStudioCard(
                        icon = AcademyBoldIcons.BookOpen,
                        tone = VibrantTone.BLUE,
                        title = tr("Reading Library", "የንባብ ቤተ መጽሐፍት"),
                        body = tr("Graded stories, science, history & classics with WPM tracking.", "የተደረጁ ተረቶች፣ ሳይንስና ታሪክ ከWPM መለኪያ ጋር።"),
                        done = state.readingDone, total = state.readingCount,
                        summary = state.skillSummaries[Skill.READING],
                        nextTitle = next?.titleEn,
                        nextMeta = next?.let { tr("${it.level.shortLabel} · ${it.wordCount} words · ~${it.estimatedMinutes} min", "${it.level.shortLabel} · ${it.wordCount} ቃላት · ~${it.estimatedMinutes} ደቂቃ") },
                        onResume = next?.let { r -> { onOpenReadingItem(r.id) } },
                        onBrowse = onOpenReading
                    )
                }
            }
            item(key = "listening") {
                AnimatedEntrance(key = "listening") {
                    val next = state.nextListening
                    SkillStudioCard(
                        icon = AcademyBoldIcons.Headphones,
                        tone = VibrantTone.VIOLET,
                        title = tr("Listening Studio", "የማዳመጥ ስቱዲዮ"),
                        body = tr("Conversations, news & lectures with speed control, A/B loop & dictation.", "ውይይቶች፣ ዜናና ንግግሮች ከፍጥነት ቁልፍ፣ A/B loop እና ዲክቴሽን ጋር።"),
                        done = state.listeningDone, total = state.listeningCount,
                        summary = state.skillSummaries[Skill.LISTENING],
                        nextTitle = next?.let { if (ui.isAmharicUi) it.titleAm.ifBlank { it.titleEn } else it.titleEn },
                        nextMeta = next?.let { "${it.level.shortLabel} · ${it.accent.uppercase()} · ${it.durationSeconds / 60}:${"%02d".format(it.durationSeconds % 60)}" },
                        onResume = next?.let { l -> { onOpenListeningItem(l.id) } },
                        onBrowse = onOpenListening
                    )
                }
            }
            item(key = "speaking") {
                AnimatedEntrance(key = "speaking") {
                    val next = state.nextSpeaking
                    SkillStudioCard(
                        icon = AcademyBoldIcons.Mic,
                        tone = VibrantTone.TANGERINE,
                        title = tr("Speaking & Role-Play", "ንግግር እና ሚና መጫወት"),
                        body = tr("Bilingual model dialogues, branching simulator & honest speech checks.", "ድርብ ናሙና ውይይቶች፣ ተሳታፊ ውይይትና የንግግር ልምምድ።"),
                        done = state.speakingDone, total = state.speakingCount,
                        summary = state.skillSummaries[Skill.SPEAKING],
                        nextTitle = next?.let { if (ui.isAmharicUi) it.titleAm.ifBlank { it.titleEn } else it.titleEn },
                        nextMeta = next?.let { tr("${it.level.shortLabel} · ${it.category.titleEn}", "${it.level.shortLabel} · ${it.category.titleAm}") },
                        onResume = next?.let { sc -> { onOpenSpeakingItem(sc.id) } },
                        onBrowse = onOpenSpeaking
                    )
                }
            }
            item(key = "writing") {
                AnimatedEntrance(key = "writing") {
                    SkillStudioCard(
                        icon = AcademyBoldIcons.Pen,
                        tone = VibrantTone.CORAL,
                        title = tr("Writing Studio", "የጽሑፍ ስቱዲዮ"),
                        body = tr("Sentences to essays, letters & emails with transparent rubric feedback and models.", "ከዓረፍተ ነገር እስከ ጽሑፍ፣ ደብዳቤዎችና ኢሜይሎች ከምዘናና ናሙናዎች ጋር።"),
                        done = 0, total = 0,
                        summary = state.skillSummaries[Skill.WRITING],
                        statFallback = tr("${state.writingCount} saved drafts & submissions", "${state.writingCount} የተቀመጡ ጽሑፎች"),
                        nextTitle = tr("Open prompts, rubric & model answers", "ርዕሶች፣ ምዘናና ናሙና መልሶችን ክፈት"),
                        nextMeta = tr("5 weighted criteria · offline", "5 መምዘኛዎች · ከመስመር ውጭ"),
                        onResume = onOpenWriting,
                        onBrowse = onOpenWriting,
                        resumeLabel = tr("Write now", "አሁን ጻፍ")
                    )
                }
            }
            item(key = "pronunciation") {
                AnimatedEntrance(key = "pronunciation") {
                    SkillStudioCard(
                        icon = AcademyBoldIcons.Waveform,
                        tone = VibrantTone.GREEN,
                        title = tr("Pronunciation Lab", "የአጠራር ላብ"),
                        body = tr("Alphabet, IPA vowels & consonants, minimal pairs, stress & intonation.", "ፊደላት፣ IPA ድምፆች፣ ሚኒማል ፔር እና ማጉላት።"),
                        done = 0, total = 0,
                        summary = state.skillSummaries[Skill.PRONUNCIATION],
                        statFallback = tr("119 US & GB items", "119 US እና GB ክሊፖች"),
                        nextTitle = null, nextMeta = null,
                        onResume = onOpenPronunciation, onBrowse = onOpenPronunciation,
                        resumeLabel = tr("Open lab", "ላብ ክፈት")
                    )
                }
            }

            item {
                AnimatedEntrance(key = "SkillsHubScreen_207") {
                    SectionHeader(
                        tr("Natural English Bank", "ተፈጥሯዊ እንግሊዝኛ"), "ተፈጥሯዊ እንግሊዝኛ",
                        overlineEn = "3,775 REAL EXPRESSIONS", overlineAm = "3,775 ሐረጎች",
                        countText = "6"
                    )
                }
            }
            item(key = "phrase_bank") {
                AnimatedEntrance(key = "phrase_bank") {
                    AcademyCard(contentPadding = PaddingValues(vertical = 6.dp, horizontal = 6.dp)) {
                        PhraseKind.entries.forEachIndexed { idx, kind ->
                            Surface(onClick = { onOpenPhrases(kind) }, color = Color.Transparent, shape = RoundedCornerShape(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    val phraseTones = listOf(VibrantTone.BLUE, VibrantTone.VIOLET, VibrantTone.TANGERINE, VibrantTone.GREEN, VibrantTone.SKY, VibrantTone.CORAL)
                                    VibrantIconBadge(
                                        tone = phraseTones[idx % phraseTones.size],
                                        icon = when (kind) {
                                            PhraseKind.PHRASAL_VERB -> Icons.Default.CallSplit
                                            PhraseKind.IDIOM -> Icons.Default.FormatQuote
                                            PhraseKind.PROVERB -> Icons.Default.AutoStories
                                            PhraseKind.EXPRESSION -> Icons.Default.ChatBubbleOutline
                                            PhraseKind.COLLOCATION -> Icons.Default.Link
                                            PhraseKind.CONFUSED_WORDS -> Icons.Default.CompareArrows
                                        },
                                        size = 38.dp, iconSize = 19.dp
                                    )
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            if (ui.isAmharicUi) kind.titleAm else kind.titleEn,
                                            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.ExtraBold, maxLines = 2
                                        )
                                        if (!ui.isAmharicUi && ui.showAmharic) {
                                            Text(kind.titleAm, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (idx < PhraseKind.entries.lastIndex) {
                                HorizontalDivider(Modifier.padding(start = 58.dp, end = 12.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SkillStudioCard(
    icon: ImageVector,
    tone: VibrantTone,
    title: String,
    body: String,
    done: Int,
    total: Int,
    summary: SkillSummary?,
    nextTitle: String?,
    nextMeta: String?,
    onResume: (() -> Unit)?,
    onBrowse: () -> Unit,
    statFallback: String? = null,
    resumeLabel: String? = null
) {
    val spec = vibrantSpec(tone)
    val tint = spec.strongInk
    AcademyCard(
        onClick = onBrowse,
        contentPadding = PaddingValues(16.dp),
        borderColor = spec.fill.copy(alpha = 0.28f)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            VibrantIconBadge(icon = icon, tone = tone, size = 48.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    if (total > 0) tr("$done of $total completed", "$done ከ$total ተጠናቅቀዋል") else statFallback.orEmpty(),
                    style = MaterialTheme.typography.labelMedium, color = tint, fontWeight = FontWeight.SemiBold
                )
            }
            if (summary != null && summary.total > 0) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "${summary.accuracyPercent}%", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold,
                        color = if (summary.accuracyPercent >= 75) vibrantSpec(VibrantTone.GREEN).strongInk else tint
                    )
                    Text(tr("accuracy", "ትክክል"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (total > 0) {
            Spacer(Modifier.height(10.dp))
            val fraction = done.toFloat() / total
            AcademyAnimatedProgress(
                fraction = fraction,
                modifier = Modifier.fillMaxWidth(),
                color = spec.fill, trackColor = spec.soft, height = 7.dp
            )
        }
        if (nextTitle != null && onResume != null) {
            Spacer(Modifier.height(12.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        OverlineLabel(tr("UP NEXT", "ቀጣይ"), color = tint)
                        Text(nextTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (nextMeta != null) {
                            Text(nextMeta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    ColorfulChunkyButton(
                        text = resumeLabel ?: tr("Resume", "ቀጥል"),
                        onClick = onResume,
                        tone = tone,
                        icon = AcademyBoldIcons.Play,
                        minHeight = 42.dp
                    )
                }
            }
        }
    }
}
