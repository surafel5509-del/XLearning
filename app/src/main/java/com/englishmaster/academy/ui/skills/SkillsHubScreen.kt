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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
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
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = { AcademyTopBar(tr("Language Skills", "የቋንቋ ክህሎቶች"), tr("Read · Listen · Speak · Write", "አንብብ · አዳምጥ · ተናገር · ጻፍ")) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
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
                    Icons.AutoMirrored.Filled.MenuBook, tr("Reading Library", "የንባብ ቤተ መጽሐፍት"),
                    tr("Graded stories, fables, science, history & public-domain classics with WPM tracking.", "የተደረጁ ተረቶች፣ ሳይንስ፣ ታሪክና ክላሲኮች ከWPM መለኪያ ጋር።"),
                    "${state.readingDone}/${state.readingCount}", onOpenReading
                )
            }
            item {
                SkillHubCard(
                    Icons.Default.Headphones, tr("Listening Studio", "የማዳመጥ ስቱዲዮ"),
                    tr("Conversations, news, announcements & lectures with speed control, A/B loop, transcript & dictation.", "ውይይቶች፣ ዜናና ንግግሮች ከፍጥነት ቁልፍ፣ A/B loop፣ ግላጭና ዲክቴሽን ጋር።"),
                    "${state.listeningDone}/${state.listeningCount}", onOpenListening
                )
            }
            item {
                SkillHubCard(
                    Icons.Default.RecordVoiceOver, tr("Speaking & Role-Play", "ንግግር እና ሚና መጫወት"),
                    tr("Bilingual model dialogues, branching conversation simulator & honest speech checks.", "ድርብ ናሙና ውይይቶች፣ ተሳታፊ ውይይት ማስሊያና የንግግር ልምምድ።"),
                    "${state.speakingDone}/${state.speakingCount}", onOpenSpeaking
                )
            }
            item {
                SkillHubCard(
                    Icons.Default.EditNote, tr("Writing Studio", "የጽሑፍ ስቱዲዮ"),
                    tr("Sentences to essays, formal/informal letters & emails with rubric feedback and model answers.", "ከዓረፍተ ነገር እስከ ጽሑፍ፣ ደብዳቤዎችና ኢሜይሎች ከምዘናና ናሙና መልሶች ጋር።"),
                    tr("${state.writingCount} saved", "${state.writingCount} ተቀምጠዋል"), onOpenWriting
                )
            }
            item {
                SkillHubCard(
                    Icons.Default.GraphicEq, tr("Pronunciation Lab", "የአጠራር ላብ"),
                    tr("Alphabet, IPA vowels & consonants, minimal pairs, stress & intonation in US and GB audio.", "ፊደላት፣ IPA ድምፆች፣ ሚኒማል ፔር እና ማጉላት በUS እና GB ድምፅ።"),
                    "US · GB", onOpenPronunciation
                )
            }
            item { SectionHeader(tr("Natural English Bank", "ተፈጥሯዊ እንግሊዝኛ"), "ተፈጥሯዊ እንግሊዝኛ") }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PhraseKind.entries.forEach { kind ->
                        OutlinedCard(onClick = { onOpenPhrases(kind) }) {
                            ListItem(
                                headlineContent = { Text(if (ui.isAmharicUi) kind.titleAm else kind.titleEn, fontWeight = FontWeight.SemiBold) },
                                supportingContent = if (!ui.isAmharicUi && ui.showAmharic) ({ Text(kind.titleAm) }) else null,
                                leadingContent = {
                                    Icon(
                                        when (kind) {
                                            PhraseKind.PHRASAL_VERB -> Icons.Default.CallSplit
                                            PhraseKind.IDIOM -> Icons.Default.FormatQuote
                                            PhraseKind.PROVERB -> Icons.Default.AutoStories
                                            PhraseKind.EXPRESSION -> Icons.Default.ChatBubbleOutline
                                            PhraseKind.COLLOCATION -> Icons.Default.Link
                                            PhraseKind.CONFUSED_WORDS -> Icons.Default.CompareArrows
                                        }, null, tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                trailingContent = { Icon(Icons.Default.ChevronRight, null) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberLevelToggle(initial: Boolean) = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(initial) }

@Composable
private fun SkillHubCard(icon: ImageVector, title: String, body: String, stat: String, onClick: () -> Unit) {
    ElevatedCard(onClick = onClick) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(stat, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                }
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
