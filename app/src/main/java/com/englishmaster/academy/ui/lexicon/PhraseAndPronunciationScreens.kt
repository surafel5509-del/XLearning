package com.englishmaster.academy.ui.lexicon

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.core.common.Accent
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.PhraseKind
import com.englishmaster.academy.domain.engine.path.WordMatchPlanner
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.illustrations.IllustrationArt
import com.englishmaster.academy.ui.illustrations.rememberIllustrationSnapshot
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.theme.tr
import androidx.compose.ui.platform.testTag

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
                val phraseTones = listOf(VibrantTone.VIOLET, VibrantTone.BLUE, VibrantTone.TANGERINE, VibrantTone.GREEN)
                items(state.items.size, key = { state.items[it].id }) { pIdx ->
                    val p = state.items[pIdx]
                    val pTone = phraseTones[pIdx % phraseTones.size]
                    var expanded by remember(p.id) { mutableStateOf(false) }
                    AcademyCard(
                        onClick = { expanded = !expanded },
                        contentPadding = PaddingValues(14.dp),
                        borderColor = vibrantSpec(pTone).fill.copy(alpha = 0.28f)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                VibrantIconBadge(Icons.Default.FormatQuote, pTone, size = 36.dp)
                                Text(p.phrase, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                                CefrChip(p.level)
                                IconButton(onClick = { vm.toggleBookmark(p) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.BookmarkAdd, tr("Bookmark", "ምልክት"), modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { vm.play(p) }, modifier = Modifier.size(32.dp)) {
                                    Icon(AcademyBoldIcons.Volume, tr("Listen", "አዳምጥ"), tint = vibrantSpec(pTone).strongInk, modifier = Modifier.size(20.dp))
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
    val pronArt = rememberIllustrationSnapshot()
    val brand = academyBrand
    val snackbarHost = remember { SnackbarHostState() }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.toggleSelfRecording(hasPermission = true) else vm.clearMicDenied()
    }
    LaunchedEffect(Unit) { vm.messages.collect { snackbarHost.showSnackbar(it) } }

    Scaffold(
        containerColor = brand.pageMint,
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = { AcademyTopBar(tr("Pronunciation Lab", "የአጠራር ላብ"), tr("${state.allItems.size} items · US & GB model audio", "${state.allItems.size} ንጥሎች · US እና GB ድምፅ"), onBack = onBack) }
    ) { padding ->
        val sampleLine = state.items.firstOrNull()?.exampleWords?.take(6)?.joinToString(" ")
            ?: state.items.firstOrNull()?.titleEn?.takeIf { it.isNotBlank() }
            ?: "Listen · shadow · compare"
        val sampleTokens = WordMatchPlanner.tokenize(sampleLine, emptyList(), emptyList())
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).background(vibrantPageBrush(VibrantTone.GREEN)).testTag("pronunciation_root"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "pron_step") {
                AnimatedEntrance(key = "pron_step") {
                    StepArrowHeader(step = 2, label = tr("PRONUNCIATION LAB", "የአጠራር ላብ"), testTag = "pronunciation_step_header")
                }
            }
            item(key = "pron_headline") {
                AnimatedEntrance(key = "pron_headline") {
                    MarkerHeadline(
                        lead = tr("Improve your", "አጠራርዎን"),
                        highlight = tr("pronunciation", "ያሻሽሉ"),
                        tail = tr("by shadowing", "በመከተል"),
                        tone = VibrantTone.GREEN,
                        testTag = "pronunciation_marker_headline"
                    )
                }
            }
            item(key = "pron_showcase") {
                AnimatedEntrance(key = "pron_showcase") {
                    CharacterShowcaseCard(
                        tone = VibrantTone.GREEN,
                        character = pronArt.coach("ill_232_lion", "pronunciation_lab"),
                        tokens = sampleTokens,
                        progressFraction = when {
                            state.recording -> 0.55f
                            state.lastRecording != null -> 1f
                            else -> 0.2f
                        },
                        emphasizeIndex = if (sampleTokens.isNotEmpty()) 0 else null,
                        caption = tr("Shadow & compare: hear a US or GB model, record yourself, then play both. Self-recording never claims an acoustic phoneme score; on-device word-match lives in Speaking when Android provides an offline recognizer.",
                            "አዳምጥ፣ ተከተል፣ አነጻጽር፦ የUS ወይም GB ናሙናውን ያዳምጡ፣ ራስዎን ይቅረጹ፣ ከዚያ ሁለቱን ያነጻጽሩ። በራስ-ቅርጻ የድምፅ ነጥብ አይሰጥም።"),
                        characterSize = 148.dp,
                        testTag = "pronunciation_showcase_card",
                        actionContent = {
                            Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                                state.items.firstOrNull()?.let { first ->
                                    WaveformRoundButton(
                                        onClick = { vm.play(first, Accent.US) },
                                        contentDescription = tr("Play US model", "የUS ናሙና አሰማ"),
                                        tone = VibrantTone.SKY,
                                        icon = AcademyBoldIcons.Volume,
                                        size = 50.dp,
                                        testTag = "pronunciation_play_model"
                                    )
                                }
                                WaveformRoundButton(
                                    onClick = {
                                        if (state.recording || vm.hasMicPermission()) vm.toggleSelfRecording(true)
                                        else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    },
                                    contentDescription = if (state.recording) tr("Stop recording", "ቅርጻ አቁም") else tr("Record myself", "ራሴን እቅረፅ"),
                                    tone = if (state.recording) VibrantTone.CORAL else VibrantTone.GREEN,
                                    icon = if (state.recording) AcademyBoldIcons.Stop else AcademyBoldIcons.Waveform,
                                    size = 72.dp,
                                    testTag = "pronunciation_record_toggle"
                                )
                                WaveformRoundButton(
                                    onClick = vm::playRecording,
                                    contentDescription = tr("Play mine", "የእኔን አሰማ"),
                                    tone = VibrantTone.VIOLET,
                                    icon = AcademyBoldIcons.Play,
                                    size = 50.dp,
                                    enabled = state.lastRecording != null && !state.recording,
                                    testTag = "pronunciation_play_mine"
                                )
                            }
                        }
                    )
                }
            }
            item(key = "pron_record_status") {
                AnimatedEntrance(key = "pron_record_status") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TonePill(
                            if (state.recording) tr("● Recording… tap to stop", "● በመቅረጽ ላይ…")
                            else if (state.lastRecording != null) tr("Recording ready to compare", "ቅርጻ ለማነጻጸር ዝግጁ")
                            else tr("Self-record & compare", "ራስህን ቅረፅና አነጻጽር"),
                            if (state.recording) VibrantTone.CORAL else VibrantTone.GREEN,
                            icon = if (state.lastRecording != null && !state.recording) AcademyBoldIcons.Check else AcademyBoldIcons.Mic
                        )
                        if (state.lastRecording != null && !state.recording) {
                            OutlineChunkyButton(
                                text = tr("Play mine", "የእኔን አሰማ"),
                                onClick = vm::playRecording,
                                tone = VibrantTone.VIOLET,
                                icon = AcademyBoldIcons.Play,
                                minHeight = 40.dp,
                                testTag = "pronunciation_play_mine_text"
                            )
                        }
                    }
                }
            }
            item {
                AnimatedEntrance(key = "PhraseAndPronunciationScreens_243") {
                    ChipSelectorRow(items = vm.kinds, selected = state.kind, label = { kindLabel(it) }, onSelect = { k -> k?.let(vm::setKind) })
                }
            }
            val itemTones = listOf(VibrantTone.GREEN, VibrantTone.VIOLET, VibrantTone.SKY, VibrantTone.TANGERINE)
            items(state.items.size, key = { state.items[it].id }) { itemIdx ->
                val item = state.items[itemIdx]
                val itemTone = itemTones[itemIdx % itemTones.size]
                AcademyCard(
                    contentPadding = PaddingValues(14.dp),
                    borderColor = vibrantSpec(itemTone).fill.copy(alpha = 0.28f)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (item.symbol.isNotBlank()) {
                                Surface(color = vibrantSpec(itemTone).fill, shape = RoundedCornerShape(12.dp)) {
                                    Text(
                                        item.symbol,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold,
                                        color = vibrantSpec(itemTone).onFill
                                    )
                                }
                            } else {
                                VibrantIconBadge(AcademyBoldIcons.Waveform, itemTone, size = 38.dp)
                            }
                            BilingualBlock(item.titleEn, item.titleAm, modifier = Modifier.weight(1f), enStyle = MaterialTheme.typography.titleSmall, enWeight = FontWeight.ExtraBold)
                        }
                        if (item.descriptionEn.isNotBlank()) BilingualBlock(item.descriptionEn, item.descriptionAm, enStyle = MaterialTheme.typography.bodyMedium)
                        if (item.exampleWords.isNotEmpty()) {
                            Text(
                                if (item.kind == "MINIMAL_PAIR") item.exampleWords.take(2).joinToString("  ↔  ") + "\n• " + item.exampleWords.drop(2).joinToString("\n• ")
                                else item.exampleWords.joinToString("  ·  "),
                                style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ColorfulChunkyButton(
                                text = "🇺🇸 US model", onClick = { vm.play(item, Accent.US) },
                                tone = VibrantTone.SKY, icon = AcademyBoldIcons.Volume,
                                minHeight = 44.dp, modifier = Modifier.weight(1f)
                            )
                            OutlineChunkyButton(
                                text = "🇬🇧 GB model", onClick = { vm.play(item, Accent.GB) },
                                tone = VibrantTone.VIOLET, icon = AcademyBoldIcons.Volume,
                                minHeight = 44.dp, modifier = Modifier.weight(1f)
                            )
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
