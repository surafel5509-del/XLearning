package com.englishmaster.academy.ui.skills

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.tr

@Composable
fun SkillsHubScreen(
    vm: SkillsHubViewModel,
    onOpenReading: () -> Unit,
    onOpenListening: () -> Unit,
    onOpenSpeaking: () -> Unit,
    onOpenWriting: () -> Unit,
    onOpenPhrases: (PhraseKind) -> Unit,
    onOpenPronunciation: () -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    var showAll by rememberLevelToggle(state.level != null)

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
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ChipSelectorRow(
                    items = CefrLevel.entries,
                    selected = if (showAll) null else state.activeLevel,
                    label = { it.shortLabel },
                    onSelect = { lv ->
                        showAll = lv == null
                        vm.refresh(lv ?: state.activeLevel)
                    },
                    allLabel = tr("All levels", "ሁሉም")
                )
            }
            item {
                SkillHubCard(
                    Icons.AutoMirrored.Filled.MenuBook, MaterialTheme.colorScheme.primary,
                    tr("Reading Library", "የንባብ ቤተ መጽሐፍት"),
                    tr("Graded stories, science, history & classics with WPM tracking.", "የተደረጁ ተረቶች፣ ሳይንስ፣ ታሪክና ክላሲኮች ከWPM መለኪያ ጋር።"),
                    done = state.readingDone, total = state.readingCount,
                    statFallback = null, onClick = onOpenReading
                )
            }
            item {
                SkillHubCard(
                    Icons.Default.Headphones, MaterialTheme.colorScheme.secondary,
                    tr("Listening Studio", "የማዳመጥ ስቱዲዮ"),
                    tr("Conversations, news & lectures with speed control, A/B loop & dictation.", "ውይይቶች፣ ዜናና ንግግሮች ከፍጥነት ቁልፍ፣ A/B loop እና ዲክቴሽን ጋር።"),
                    done = state.listeningDone, total = state.listeningCount,
                    statFallback = null, onClick = onOpenListening
                )
            }
            item {
                SkillHubCard(
                    Icons.Default.RecordVoiceOver, MaterialTheme.colorScheme.tertiary,
                    tr("Speaking & Role-Play", "ንግግር እና ሚና መጫወት"),
                    tr("Bilingual model dialogues, branching simulator & honest speech checks.", "ድርብ ናሙና ውይይቶች፣ ተሳታፊ ውይይት ማስሊያና የንግግር ልምምድ።"),
                    done = state.speakingDone, total = state.speakingCount,
                    statFallback = null, onClick = onOpenSpeaking
                )
            }
            item {
                SkillHubCard(
                    Icons.Default.EditNote, MaterialTheme.colorScheme.primary,
                    tr("Writing Studio", "የጽሑፍ ስቱዲዮ"),
                    tr("Sentences to essays, letters & emails with rubric feedback and models.", "ከዓረፍተ ነገር እስከ ጽሑፍ፣ ደብዳቤዎችና ኢሜይሎች ከምዘናና ናሙና መልሶች ጋር።"),
                    done = 0, total = 0,
                    statFallback = tr("${state.writingCount} saved", "${state.writingCount} ተቀምጠዋል"), onClick = onOpenWriting
                )
            }
            item {
                SkillHubCard(
                    Icons.Default.GraphicEq, MaterialTheme.colorScheme.secondary,
                    tr("Pronunciation Lab", "የአጠራር ላብ"),
                    tr("Alphabet, IPA vowels & consonants, minimal pairs, stress & intonation.", "ፊደላት፣ IPA ድምፆች፣ ሚኒማል ፔር እና ማጉላት።"),
                    done = 0, total = 0,
                    statFallback = "US · GB", onClick = onOpenPronunciation
                )
            }
            item {
                Spacer(Modifier.height(4.dp))
                SectionHeader(tr("Natural English Bank", "ተፈጥሯዊ እንግሊዝኛ"), "ተፈጥሯዊ እንግሊዝኛ")
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PhraseKind.entries.forEach { kind ->
                        AcademyActionRow(
                            icon = when (kind) {
                                PhraseKind.PHRASAL_VERB -> Icons.Default.CallSplit
                                PhraseKind.IDIOM -> Icons.Default.FormatQuote
                                PhraseKind.PROVERB -> Icons.Default.AutoStories
                                PhraseKind.EXPRESSION -> Icons.Default.ChatBubbleOutline
                                PhraseKind.COLLOCATION -> Icons.Default.Link
                                PhraseKind.CONFUSED_WORDS -> Icons.Default.CompareArrows
                            },
                            title = if (ui.isAmharicUi) kind.titleAm else kind.titleEn,
                            subtitle = if (!ui.isAmharicUi && ui.showAmharic) kind.titleAm else null,
                            onClick = { onOpenPhrases(kind) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberLevelToggle(initial: Boolean) =
    androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(initial) }

@Composable
private fun SkillHubCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    body: String,
    done: Int,
    total: Int,
    statFallback: String?,
    onClick: () -> Unit
) {
    AcademyCard(onClick = onClick, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBadge(icon = icon, tint = tint, size = 44.dp, corner = 14.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    if (total > 0) tr("$done of $total completed", "$done ከ$total ተጠናቅቀዋል") else statFallback.orEmpty(),
                    style = MaterialTheme.typography.labelMedium, color = tint, fontWeight = FontWeight.SemiBold
                )
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(10.dp))
        Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (total > 0) {
            Spacer(Modifier.height(10.dp))
            val fraction = done.toFloat() / total
            LinearProgressIndicator(
                progress = { if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = tint, trackColor = tint.copy(alpha = 0.15f)
            )
        }
    }
}
