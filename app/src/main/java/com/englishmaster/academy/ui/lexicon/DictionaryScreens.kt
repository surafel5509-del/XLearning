package com.englishmaster.academy.ui.lexicon

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.core.common.Accent
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.domain.model.VocabWord
import com.englishmaster.academy.domain.engine.illustrations.PictureConceptItem
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.illustrations.AcademyAnimatedProgress
import com.englishmaster.academy.ui.illustrations.IllustrationArt
import com.englishmaster.academy.ui.illustrations.rememberIllustrationSnapshot
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.academyBrand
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
    val filtersActive = state.level != null || state.pos != null || state.category != null || state.letter.isNotEmpty()
    val activeTone = state.level?.let { levelTone(it) } ?: VibrantTone.BLUE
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
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.query.isBlank() && !filtersActive) {
                    MarkerHeadline(
                        lead = tr("Find", "ፈልግ"),
                        highlight = tr("any word", "ማንኛውንም ቃል"),
                        tail = tr("instantly", "ወዲያውኑ"),
                        tone = activeTone,
                        fontSize = 24.sp,
                        testTag = "dictionary_headline"
                    )
                }
                val searchSpec = vibrantSpec(activeTone)
                OutlinedTextField(
                    value = state.query,
                    onValueChange = vm::setQuery,
                    modifier = Modifier.fillMaxWidth().testTag("dictionary_search"),
                    placeholder = { Text(tr("Search English or Amharic…", "በእንግሊዝኛ ወይም በአማርኛ ፈልግ…")) },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = searchSpec.fill) },
                    trailingIcon = {
                        if (state.query.isNotEmpty() || filtersActive) {
                            IconButton(onClick = vm::clearFilters) { Icon(Icons.Default.Clear, tr("Clear filters", "አጽዳ")) }
                        }
                    },
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = searchSpec.fill,
                        unfocusedBorderColor = searchSpec.fill.copy(alpha = 0.45f),
                        focusedContainerColor = searchSpec.soft,
                        unfocusedContainerColor = searchSpec.soft.copy(alpha = 0.55f)
                    ),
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
                var catExpanded by remember { mutableStateOf(false) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TonePill(
                        text = state.category ?: tr("Topic category", "የርዕስ ምድብ"),
                        tone = if (state.category != null) VibrantTone.VIOLET else VibrantTone.SKY,
                        icon = Icons.Default.Category,
                        filled = state.category != null,
                        modifier = Modifier.clickable(role = Role.Button) { catExpanded = true },
                        testTag = "dictionary_category"
                    )
                    DropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        DropdownMenuItem(text = { Text(tr("All categories", "ሁሉም ምድቦች")) }, onClick = { vm.setCategory(null); catExpanded = false })
                        state.categories.forEach { c ->
                            DropdownMenuItem(text = { Text(c) }, onClick = { vm.setCategory(c); catExpanded = false })
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (state.results.isNotEmpty()) {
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
                        AnimatedEntrance(key = "DictionaryScreens_124") {
                            EmptyStateCard(
                                tr("No words match", "የሚዛመድ ቃል አልተገኘም"),
                                tr("Try a shorter spelling, clear filters, or search a base form (e.g. 'run' instead of 'running').", "አጭር ፊደል ይሞክሩ፣ ማጣሪያዎችን ያጽዱ ወይም መሠረታዊ ቃል ይፈልጉ።"),
                                icon = Icons.Default.ManageSearch
                            )
                        }
                    }
                }
                items(state.results, key = { it.id }) { w ->
                    AnimatedEntrance(key = w.id) {
                        VocabListRow(w, ui.showAmharic, onPlay = { vm.play(w) }, onClick = { onOpenWord(w.id) })
                    }
                }
                if (state.loadingMore) {
                    item { Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(24.dp)) } }
                }
            }
        }
    }
}

@Composable
fun VocabListRow(
    w: VocabWord,
    showAmharic: Boolean,
    onPlay: () -> Unit,
    onClick: () -> Unit,
    art: PictureConceptItem? = null
) {
    val snapshot = rememberIllustrationSnapshot()
    val thumb = art ?: snapshot.forWordId(w.id)
    val spec = vibrantSpec(levelTone(w.level))
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, spec.fill.copy(alpha = 0.35f))
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, top = 10.dp, end = 6.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                if (thumb != null) {
                    IllustrationArt(
                        item = thumb,
                        modifier = Modifier.size(56.dp),
                        targetPx = 192,
                        corner = 16.dp
                    )
                } else {
                    Box(
                        Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(spec.soft),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            w.word.take(1).uppercase(),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = spec.onSoft
                        )
                    }
                }
                Box(
                    Modifier.clip(RoundedCornerShape(8.dp)).background(spec.fill).padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        w.level.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = spec.onFill
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        w.word,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (w.translationSource == "CURATED") {
                        Icon(
                            Icons.Default.Verified,
                            contentDescription = tr("Curated Amharic", "የተገመገመ አማርኛ"),
                            tint = vibrantSpec(VibrantTone.GREEN).fill,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    buildString {
                        append(w.partOfSpeech)
                        if (w.ipaUs.isNotBlank()) append(" · ${w.ipaUs}")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = spec.strongInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (showAmharic && w.translationAm.isNotBlank()) {
                    Text(
                        w.translationAm,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    w.definitionEn,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onPlay) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(spec.soft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.VolumeUp,
                        contentDescription = "Play ${w.word}",
                        tint = spec.onSoft,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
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
        val artSnap = rememberIllustrationSnapshot()
        val wordArt = artSnap.forWordId(w.id)
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val heroSpec = vibrantSpec(levelTone(w.level))
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = heroSpec.soft, contentColor = heroSpec.onSoft),
                border = BorderStroke(2.dp, heroSpec.fill.copy(alpha = 0.40f))
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            TonePill(text = w.level.shortLabel, tone = levelTone(w.level), filled = true)
                            Text(w.word, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold, color = heroSpec.onSoft)
                            Text("${w.partOfSpeech} · ${w.category}", style = MaterialTheme.typography.titleSmall, color = heroSpec.onSoft)
                        }
                        if (wordArt != null) {
                            IllustrationArt(
                                item = wordArt,
                                modifier = Modifier.size(112.dp),
                                targetPx = 384,
                                corner = 20.dp
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlineChunkyButton(
                            text = "US ${w.ipaUs.ifBlank { "" }}".trim(),
                            onClick = { vm.play(Accent.US) },
                            tone = levelTone(w.level),
                            modifier = Modifier.weight(1f),
                            icon = Icons.Default.VolumeUp
                        )
                        OutlineChunkyButton(
                            text = "GB ${w.ipaGb.ifBlank { "" }}".trim(),
                            onClick = { vm.play(Accent.GB) },
                            tone = levelTone(w.level),
                            modifier = Modifier.weight(1f),
                            icon = Icons.Default.VolumeUp
                        )
                    }
                    if (w.bundledAudioUs == null && w.bundledAudioGb == null) {
                        Text(tr("Pronunciation uses your device offline TTS voice (top-frequency words include bundled studio audio).", "ድምፁ በስልክዎ ከመስመር ውጭ TTS ይነበባል (ተደጋጋሚ ቃላት የተዘጋጀ ድምፅ አላቸው)።"), style = MaterialTheme.typography.bodySmall, color = heroSpec.onSoft)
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
                        com.englishmaster.academy.ui.illustrations.ChunkyButton(
                            text = tr("Study in SRS", "በSRS አጥና"),
                            onClick = vm::addToSrs,
                            icon = Icons.Default.Style,
                            containerColor = academyBrand.sunny,
                            contentColor = academyBrand.onSunny,
                            lipColor = androidx.compose.ui.graphics.Color(0xFFD97706),
                            minHeight = 44.dp,
                            corner = 14.dp
                        )
                    }
                    if (prog != null) {
                        AcademyAnimatedProgress(
                            fraction = prog.masteryLevel.coerceIn(0, 5) / 5f,
                            color = academyBrand.success,
                            height = 8.dp
                        )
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
