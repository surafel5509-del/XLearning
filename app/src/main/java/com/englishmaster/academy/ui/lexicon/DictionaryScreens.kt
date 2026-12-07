package com.englishmaster.academy.ui.lexicon

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.core.common.Accent
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.domain.model.VocabWord
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.tr

@Composable
fun DictionaryScreen(
    vm: DictionaryViewModel,
    onBack: (() -> Unit)? = null,
    onOpenWord: (Long) -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val listState = rememberLazyListState()
    val shouldLoadMore by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= state.results.size - 8 && state.results.isNotEmpty()
        }
    }
    LaunchedEffect(shouldLoadMore) { if (shouldLoadMore) vm.loadMore() }

    Scaffold(
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = {
            AcademyTopBar(
                title = tr("Dictionary · ${state.totalWords}+ words", "መዝገበ ቃላት · ${state.totalWords}+ ቃላት"),
                subtitle = tr("CEFR levels · IPA US/GB · Amharic meanings", "የCEFR ደረጃዎች · IPA · የአማርኛ ትርጉሞች"),
                onBack = onBack
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = vm::setQuery,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(tr("Search English or Amharic…", "በእንግሊዝኛ ወይም በአማርኛ ፈልግ…")) },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = {
                        if (state.query.isNotEmpty() || state.level != null || state.category != null || state.pos != null || state.letter.isNotEmpty()) {
                            IconButton(onClick = vm::clearFilters) { Icon(Icons.Default.Clear, tr("Clear filters", "አጽዳ")) }
                        }
                    },
                    singleLine = true
                )
                ChipSelectorRow(
                    items = CefrLevel.entries, selected = state.level,
                    label = { it.shortLabel }, onSelect = vm::setLevel, allLabel = tr("All levels", "ሁሉም")
                )
                ChipSelectorRow(
                    items = vm.posOptions, selected = state.pos,
                    label = { it }, onSelect = vm::setPos,
                    allLabel = if (state.pos != null) tr("Any POS", "ሁሉም") else null
                )
                if (state.query.isBlank()) {
                    ChipSelectorRow(
                        items = ('A'..'Z').map { it.toString() }, selected = state.letter.ifBlank { null },
                        label = { it }, onSelect = { l -> vm.setLetter(l.orEmpty()) }
                    )
                }
                if (state.category != null || state.categories.isNotEmpty()) {
                    var catExpanded by remember { mutableStateOf(false) }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(
                            onClick = { catExpanded = true },
                            label = { Text(state.category ?: tr("Topic category", "የርዕስ ምድብ")) },
                            leadingIcon = { Icon(Icons.Default.Category, null, Modifier.size(16.dp)) },
                            trailingIcon = { Icon(Icons.Default.ArrowDropDown, null, Modifier.size(16.dp)) }
                        )
                        DropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                            DropdownMenuItem(text = { Text(tr("All categories", "ሁሉም ምድቦች")) }, onClick = { vm.setCategory(null); catExpanded = false })
                            state.categories.forEach { c ->
                                DropdownMenuItem(text = { Text(c) }, onClick = { vm.setCategory(c); catExpanded = false })
                            }
                        }
                        Text(
                            tr("${state.results.size} shown", "${state.results.size} ታይቷል"),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (state.loading && state.results.isEmpty()) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!state.loading && state.results.isEmpty()) {
                    item {
                        EmptyStateCard(
                            tr("No words match", "የሚዛመድ ቃል አልተገኘም"),
                            tr("Try a shorter spelling, clear filters, or search a base form (e.g. 'run' instead of 'running').", "አጭር ፊደል ይሞክሩ፣ ማጣሪያዎችን ያጽዱ ወይም መሠረታዊ ቃል ይፈልጉ።"),
                            icon = Icons.Default.ManageSearch
                        )
                    }
                }
                items(state.results, key = { it.id }) { w -> VocabListRow(w, ui.showAmharic, onPlay = { vm.play(w) }, onClick = { onOpenWord(w.id) }) }
                if (state.loadingMore) {
                    item { Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(24.dp)) } }
                }
            }
        }
    }
}

@Composable
fun VocabListRow(w: VocabWord, showAmharic: Boolean, onPlay: () -> Unit, onClick: () -> Unit) {
    Card(onClick = onClick) {
        ListItem(
            headlineContent = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(w.word, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    CefrChip(w.level)
                    if (w.translationSource == "CURATED") {
                        Icon(Icons.Default.Verified, contentDescription = tr("Curated Amharic", "የተገመገመ አማርኛ"), tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                    }
                }
            },
            supportingContent = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        buildString {
                            append(w.partOfSpeech)
                            if (w.ipaUs.isNotBlank()) append(" · ${w.ipaUs}")
                        },
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary
                    )
                    if (showAmharic && w.translationAm.isNotBlank()) {
                        Text(w.translationAm, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(w.definitionEn, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            trailingContent = {
                IconButton(onClick = onPlay) { Icon(Icons.Default.VolumeUp, contentDescription = "Play ${w.word}", tint = MaterialTheme.colorScheme.primary) }
            }
        )
    }
}

@Composable
fun WordDetailScreen(
    vm: WordDetailViewModel,
    onBack: () -> Unit,
    onLookupWord: (String) -> Unit,
    onOpenDecks: () -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val w = state.word
    val snackbarHost = remember { SnackbarHostState() }
    var deckMenu by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.messages.collect { snackbarHost.showSnackbar(it) } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            AcademyTopBar(
                title = w?.word ?: tr("Word", "ቃል"),
                subtitle = w?.let { "${it.level.shortLabel} · ${it.partOfSpeech} · ${it.category}" },
                onBack = onBack,
                actions = {
                    IconButton(onClick = vm::toggleFavorite) {
                        Icon(if (state.progress?.isFavorite == true) Icons.Default.Favorite else Icons.Default.FavoriteBorder, tr("Favorite", "ተወዳጅ"), tint = MaterialTheme.colorScheme.error)
                    }
                    IconButton(onClick = vm::toggleBookmark) {
                        Icon(if (state.bookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, tr("Bookmark", "ምልክት"))
                    }
                    Box {
                        IconButton(onClick = { deckMenu = true }) { Icon(Icons.Default.PlaylistAdd, tr("Add to deck", "ወደ ዴክ ጨምር")) }
                        DropdownMenu(expanded = deckMenu, onDismissRequest = { deckMenu = false }) {
                            if (state.decks.isEmpty()) {
                                DropdownMenuItem(text = { Text(tr("Manage decks…", "ዴኮችን አስተዳድር…")) }, onClick = { deckMenu = false; onOpenDecks() })
                            }
                            state.decks.forEach { d ->
                                DropdownMenuItem(text = { Text(d.name) }, onClick = { vm.addToDeck(d.id); deckMenu = false })
                            }
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (state.loading || w == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                if (state.error != null) ErrorBanner(state.error!!) else CircularProgressIndicator()
            }
            return@Scaffold
        }
        val prog = state.progress
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(w.word, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        CefrChip(w.level)
                    }
                    Text("${w.partOfSpeech} · ${w.category}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { vm.play(Accent.US) }) {
                            Icon(Icons.Default.VolumeUp, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                            Text("US ${w.ipaUs.ifBlank { "" }}")
                        }
                        OutlinedButton(onClick = { vm.play(Accent.GB) }) {
                            Icon(Icons.Default.VolumeUp, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                            Text("GB ${w.ipaGb.ifBlank { "" }}")
                        }
                    }
                    if (w.bundledAudioUs == null && w.bundledAudioGb == null) {
                        Text(tr("Pronunciation uses your device offline TTS voice (top-frequency words include bundled studio audio).", "ድምፁ በስልክዎ ከመስመር ውጭ TTS ይነበባል (ተደጋጋሚ ቃላት የተዘጋጀ ድምፅ አላቸው)።"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (w.translationAm.isNotBlank()) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f))) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("Amharic meaning", "የአማርኛ ትርጉም"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            SourceBadge(w.translationSource)
                        }
                        Text(w.translationAm, style = MaterialTheme.typography.titleLarge)
                        if (w.translationSource == "PENDING") {
                            Text(tr("Amharic gloss not yet reviewed — rely on the English definition and example.", "የአማርኛ ትርጉሙ ገና አልተገመገመም — የእንግሊዝኛውን ትርጉምና ምሳሌ ይጠቀሙ።"), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("English definition", "የእንግሊዝኛ ትርጉም"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(w.definitionEn, style = MaterialTheme.typography.bodyLarge)
                    if (w.exampleEn.isNotBlank()) {
                        HorizontalDivider()
                        Row(verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(tr("Example", "ምሳሌ"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                BilingualBlock(w.exampleEn, w.exampleAm)
                            }
                            IconButton(onClick = vm::playExample) { Icon(Icons.Default.VolumeUp, tr("Play example", "ምሳሌውን አሰማ")) }
                        }
                    }
                }
            }

            if (w.synonyms.isNotEmpty() || w.antonyms.isNotEmpty()) {
                Card {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (w.synonyms.isNotEmpty()) {
                            Text(tr("Synonyms & variants", "ተመሳሳይ ቃላት"), style = MaterialTheme.typography.labelLarge)
                            ChipSelectorRow(items = w.synonyms, selected = null, label = { it }, onSelect = { s -> s?.let(onLookupWord) })
                        }
                        if (w.antonyms.isNotEmpty()) {
                            Text(tr("Antonyms", "ተቃራኒ ቃላት"), style = MaterialTheme.typography.labelLarge)
                            ChipSelectorRow(items = w.antonyms, selected = null, label = { it }, onSelect = { s -> s?.let(onLookupWord) })
                        }
                    }
                }
            }

            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("My learning", "የእኔ እድገት"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Button(onClick = vm::addToSrs) {
                            Icon(Icons.Default.Style, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Study in SRS", "በSRS አጥና"))
                        }
                    }
                    if (prog != null) {
                        Text(
                            tr("Mastery ${prog.masteryLevel}/5 · Seen ${prog.timesSeen} · ✓${prog.timesCorrect} ✗${prog.timesWrong} · ${prog.srs.state.name.lowercase().replaceFirstChar { it.uppercase() }}",
                                "ቁልጭነት ${prog.masteryLevel}/5 · ታይቷል ${prog.timesSeen} · ✓${prog.timesCorrect} ✗${prog.timesWrong}"),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(
                        value = state.noteDraft,
                        onValueChange = vm::setNoteDraft,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(tr("Personal note / my own example", "የግል ማስታወሻ / የራሴ ምሳሌ")) },
                        minLines = 2
                    )
                    OutlinedButton(onClick = vm::saveNote, modifier = Modifier.align(Alignment.End)) {
                        Icon(Icons.Default.Save, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Save to word notebook", "በቃላት ማስታወሻ አስቀምጥ"))
                    }
                }
            }
        }
    }
}

@Composable
fun SourceBadge(source: String) {
    val (label, tint) = when (source) {
        "CURATED" -> tr("Curated", "የተገመገመ") to MaterialTheme.colorScheme.secondary
        "AHUN" -> "Ahun lexicon" to MaterialTheme.colorScheme.primary
        "WORDNET_MAGPIE" -> "WordNet + MAGPIE" to MaterialTheme.colorScheme.tertiary
        "WORDNET" -> "Princeton WordNet" to MaterialTheme.colorScheme.tertiary
        else -> tr("English-only (pending AM)", "እንግሊዝኛ ብቻ") to MaterialTheme.colorScheme.onSurfaceVariant
    }
    InfoPill(Icons.Default.Source, label, tint = tint)
}
