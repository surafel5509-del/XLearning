package com.englishmaster.academy.ui.lexicon

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import com.englishmaster.academy.core.common.Accent
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.PhraseKind
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.tr

@Composable
fun PhrasesScreen(
    vm: PhrasesViewModel,
    onBack: (() -> Unit)? = null
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val snackbarHost = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbarHost.showSnackbar(it) } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            AcademyTopBar(
                title = tr("Phrases & Idioms", "ሐረጎች እና አረፍተ ነገሮች"),
                subtitle = tr("Phrasal verbs · idioms · proverbs · collocations", "ተሳታፊ ግሶች · አረፍተ ነገሮች · ምሳሌዎች"),
                onBack = onBack
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChipSelectorRow(
                    items = PhraseKind.entries, selected = state.kind,
                    label = { k -> "${if (ui.isAmharicUi) k.titleAm else k.titleEn} (${state.counts[k] ?: 0})" },
                    onSelect = { k -> k?.let(vm::setKind) }
                )
                OutlinedTextField(
                    value = state.query, onValueChange = vm::setQuery,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(tr("Filter ${state.kind.titleEn}…", "እዚህ ውስጥ ፈልግ…")) },
                    leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true
                )
                ChipSelectorRow(CefrLevel.entries, state.level, { it.shortLabel }, vm::setLevel, allLabel = tr("All levels", "ሁሉም"))
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                if (!state.loading && state.items.isEmpty()) {
                    item { EmptyStateCard(tr("No entries match", "ውጤት የለም"), tr("Clear the level or search filter.", "የደረጃ ወይም የፍለጋ ማጣሪያውን ያጽዱ።"), icon = Icons.Default.FormatQuote) }
                }
                items(state.items, key = { it.id }) { p ->
                    var expanded by remember(p.id) { mutableStateOf(false) }
                    ElevatedCard(onClick = { expanded = !expanded }) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(p.phrase, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                CefrChip(p.level)
                                IconButton(onClick = { vm.toggleBookmark(p) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.BookmarkAdd, tr("Bookmark", "ምልክት"), modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { vm.play(p) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.VolumeUp, tr("Listen", "አዳምጥ"), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                }
                            }
                            if (p.meaningAm.isNotBlank() && ui.showAmharic) {
                                Text(p.meaningAm, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.secondary)
                            }
                            Text(p.meaningEn, style = MaterialTheme.typography.bodyMedium)
                            if (p.exampleEn.isNotBlank()) {
                                BilingualBlock("“${p.exampleEn}”", p.exampleAm, enStyle = MaterialTheme.typography.bodyMedium, amStyle = MaterialTheme.typography.bodySmall)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("${p.topic} · ${p.register}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                                SourceBadge(p.meaningSource)
                                Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null, modifier = Modifier.size(18.dp))
                            }
                            if (expanded) {
                                HorizontalDivider()
                                if (p.grammarNote.isNotBlank()) Text(p.grammarNote, style = MaterialTheme.typography.bodySmall)
                                if (p.synonyms.isNotEmpty()) Text(tr("Synonyms: ", "ተመሳሳዮች፦ ") + p.synonyms.joinToString(", "), style = MaterialTheme.typography.bodySmall)
                                if (p.similar.isNotEmpty()) Text(tr("Similar: ", "ተመሳሳዮች፦ ") + p.similar.joinToString(", "), style = MaterialTheme.typography.bodySmall)
                                Text(tr("Meaning source: ${p.meaningSource}. US/GB differences and grammar patterns are noted where applicable.", "ምንጭ፦ ${p.meaningSource}"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PronunciationScreen(
    vm: PronunciationViewModel,
    onBack: (() -> Unit)? = null
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val snackbarHost = remember { SnackbarHostState() }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.toggleSelfRecording(hasPermission = true) else vm.clearMicDenied()
    }
    LaunchedEffect(Unit) { vm.messages.collect { snackbarHost.showSnackbar(it) } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = { AcademyTopBar(tr("Pronunciation Lab", "የአጠራር ላብ"), tr("${state.allItems.size} items · US & GB model audio", "${state.allItems.size} ንጥሎች · US እና GB ድምፅ"), onBack = onBack) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                ChipSelectorRow(items = vm.kinds, selected = state.kind, label = { kindLabel(it) }, onSelect = { k -> k?.let(vm::setKind) })
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f))) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("Shadow & compare (self-recording)", "አዳምጥ፣ ተከተል፣ አነጻጽር"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            tr("Listen to a US or GB model above/below, record yourself, then play both side by side. Self-recording never claims an acoustic phoneme score; on-device speech word-match is available in Speaking when Android provides an offline recognizer.",
                                "የUS ወይም GB ናሙናውን አዳምጥ፣ ራስህን ቅረፅ፣ ከዚያ ሁለቱን አነጻጽር።"),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                if (state.recording || vm.hasMicPermission()) vm.toggleSelfRecording(true)
                                else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }) {
                                Icon(if (state.recording) Icons.Default.Stop else Icons.Default.Mic, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (state.recording) tr("Stop recording", "ቅርጻ አቁም") else tr("Record myself", "ራሴን እቅረፅ"))
                            }
                            OutlinedButton(onClick = vm::playRecording, enabled = state.lastRecording != null && !state.recording) {
                                Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Play mine", "የእኔን አሰማ"))
                            }
                        }
                        if (state.recording) LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                }
            }
            items(state.items, key = { it.id }) { item ->
                ElevatedCard {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (item.symbol.isNotBlank()) {
                                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(10.dp)) {
                                    Text(item.symbol, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                            BilingualBlock(item.titleEn, item.titleAm, modifier = Modifier.weight(1f), enStyle = MaterialTheme.typography.titleSmall, enWeight = FontWeight.SemiBold)
                        }
                        if (item.descriptionEn.isNotBlank()) BilingualBlock(item.descriptionEn, item.descriptionAm, enStyle = MaterialTheme.typography.bodyMedium)
                        if (item.exampleWords.isNotEmpty()) {
                            Text(
                                if (item.kind == "MINIMAL_PAIR") item.exampleWords.take(2).joinToString("  ↔  ") + "\n• " + item.exampleWords.drop(2).joinToString("\n• ")
                                else item.exampleWords.joinToString("  ·  "),
                                style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = { vm.play(item, Accent.US) }) { Icon(Icons.Default.VolumeUp, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("US") }
                            FilledTonalButton(onClick = { vm.play(item, Accent.GB) }) { Icon(Icons.Default.VolumeUp, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("GB") }
                        }
                        item.tips.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
    }
}

private fun kindLabel(kind: String): String = when (kind) {
    "ALPHABET" -> "Alphabet A–Z"
    "VOWEL" -> "Vowels (IPA)"
    "CONSONANT" -> "Consonants (IPA)"
    "MINIMAL_PAIR" -> "Minimal Pairs"
    else -> "Stress & Intonation"
}
