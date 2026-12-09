package com.englishmaster.academy.ui.skills

import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.ReadingGenre
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.illustrations.CharacterCoachCard
import com.englishmaster.academy.ui.illustrations.CoachTone
import com.englishmaster.academy.ui.illustrations.rememberIllustrationSnapshot
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.lexicon.VocabListRow
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.tr
import com.englishmaster.academy.ui.util.formatClock

@Composable
fun ReadingListScreen(
    vm: ReadingListViewModel,
    onBack: (() -> Unit)? = null,
    onOpen: (String) -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current

    Scaffold(
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = { AcademyTopBar(tr("Reading Library", "የንባብ ቤተ መጽሐፍት"), tr("Stories · fables · articles · classics", "ተረቶች · ምሳሌዎች · ጽሑፎች · ክላሲኮች"), onBack = onBack) }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.query, onValueChange = vm::setQuery, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(tr("Search titles or text…", "ርዕስ ወይም ጽሑፍ ፈልግ…")) },
                    leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true
                )
                ChipSelectorRow(CefrLevel.entries, state.level, { it.shortLabel }, vm::setLevel, allLabel = tr("All", "ሁሉም"))
                ChipSelectorRow(ReadingGenre.entries, state.genre, { if (ui.isAmharicUi) it.titleAm else it.titleEn }, vm::setGenre, allLabel = tr("All genres", "ሁሉም"))
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.items.isEmpty() && !state.loading) {
                    item { EmptyStateCard(tr("No passages here yet", "ጽሑፍ የለም"), tr("Try 'All' levels or another genre.", "«ሁሉም» ደረጃ ወይም ሌላ አይነት ይሞክሩ።"), icon = Icons.Default.MenuBook) }
                }
                items(state.items, key = { it.id }) { r ->
                    val p = state.progress[r.id]
                    ElevatedCard(onClick = { onOpen(r.id) }) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                CefrChip(r.level)
                                Text(r.genre.titleEn, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.weight(1f))
                                if (p?.completed == true) Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                                if (p?.isBookmarked == true) Icon(Icons.Default.Bookmark, null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                            }
                            Text(r.titleEn, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (r.subtitle.isNotBlank()) Text(r.subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                buildString {
                                    append("${r.wordCount} words · ~${r.estimatedMinutes} min · FK grade ${"%.1f".format(r.fleschKincaidGrade)}")
                                    if (p?.bestWpm ?: 0 > 0) append(" · Best ${p?.bestWpm} WPM")
                                },
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReadingDetailScreen(
    vm: ReadingDetailViewModel,
    onBack: () -> Unit,
    onOpenWord: (Long) -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val r = state.passage
    val ui = LocalAcademyUi.current
    val snackbarHost = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    var lastSavedBucket by remember { mutableStateOf(-1) }
    val scrollFraction by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount.coerceAtLeast(1)
            ((listState.firstVisibleItemIndex + 1).toFloat() / total).coerceIn(0f, 1f)
        }
    }
    LaunchedEffect(scrollFraction) {
        val bucket = (scrollFraction * 10).toInt()
        if (bucket != lastSavedBucket && r != null) {
            lastSavedBucket = bucket
            vm.saveScroll(scrollFraction)
        }
    }
    LaunchedEffect(Unit) { vm.messages.collect { snackbarHost.showSnackbar(it) } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            AcademyTopBar(
                title = r?.titleEn ?: tr("Reading", "ንባብ"),
                subtitle = if (r != null) tr("${formatClock(state.elapsedSeconds)} · target ${state.targetWpm} WPM · ${r.wordCount} words", "${formatClock(state.elapsedSeconds)} · ${r.wordCount} ቃላት") else null,
                onBack = onBack,
                actions = {
                    if (r != null) {
                        IconButton(onClick = { if (state.timerRunning) vm.pauseTimer() else vm.resumeTimer() }) {
                            Icon(if (state.timerRunning) Icons.Default.Pause else Icons.Default.PlayArrow, tr("Pause/resume WPM timer", "ሰዓት አቁም/ቀጥል"))
                        }
                        IconButton(onClick = vm::toggleBookmark) {
                            Icon(if (state.progress?.isBookmarked == true) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, tr("Bookmark", "ምልክት"))
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (r != null && state.outcome == null && state.questions.isNotEmpty()) {
                Surface(tonalElevation = 3.dp) {
                    Button(
                        onClick = vm::submit,
                        enabled = state.answers.size == state.questions.size,
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(14.dp)
                    ) { Text(tr("Finish reading & quiz (${state.answers.size}/${state.questions.size})", "ንባቡንና ጥያቄዎችን ጨርስ (${state.answers.size}/${state.questions.size})")) }
                }
            }
        }
    ) { padding ->
        if (r == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        val out = state.outcome
        if (out != null) {
            Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                QuizResultCard(
                    title = tr("Reading complete!", "ንባቡ ተጠናቅቋል!"),
                    correct = state.questions.count { it.isCorrect(state.answers[it.id]) },
                    total = state.questions.size, xpEarned = out.xpEarned,
                    extraLines = listOf(
                        tr("Pace: ${out.wpm} WPM (target ${state.targetWpm}+ · personal best ${out.bestWpm})", "ፍጥነት፦ ${out.wpm} WPM (ግብ ${state.targetWpm}+ · ምርጥ ${out.bestWpm})")
                    ),
                    onPrimary = onBack
                )
            }
            return@Scaffold
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                AnimatedEntrance(key = "ReadingScreens_180") {
                    CefrChip(r.level, showTitle = true)
                    Spacer(Modifier.height(6.dp))
                    Text(r.titleEn, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    if (r.subtitle.isNotBlank()) Text(r.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Text(r.sourceAttribution, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (ui.showAmharic && r.summaryAm.isNotBlank()) {
                        TextButton(onClick = vm::toggleSummaryAm) {
                            Icon(Icons.Default.Translate, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                            Text(if (state.showSummaryAm) tr("Hide Amharic summary", "የአማርኛ ማጠቃለያ ሰውር") else tr("Show Amharic summary", "የአማርኛ ማጠቃለያ አሳይ"))
                        }
                        if (state.showSummaryAm) {
                            Surface(color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f), shape = RoundedCornerShape(10.dp)) {
                                Text(r.summaryAm, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    val readArt = rememberIllustrationSnapshot()
                    Spacer(Modifier.height(6.dp))
                    CharacterCoachCard(
                        mascot = readArt.mascot("reading_${r.id}"),
                        titleEn = "Tap highlighted words",
                        titleAm = "የተመለከቱትን ቃላት ይንኩ",
                        messageEn = "Read for gist first. Tap any blue-highlighted vocabulary word for its Amharic/English meaning and audio.",
                        messageAm = "በመጀመሪያ አጠቃላይ ሀሳቡን ይከተሉ። በሰማያዊ የተመለከተውን ቃል በመንካት ትርጉሙን ይመልከቱ።",
                        tone = CoachTone.TIP,
                        compact = true
                    )
                }
            }

            items(r.paragraphs.size, key = { "para_$it" }) { idx ->
                val para = r.paragraphs[idx]
                ClickableParagraph(
                    text = para,
                    highlightWords = state.vocabWords.map { it.word }.toSet(),
                    onWordClick = vm::lookupSelected
                )
                if (state.selectedWord != null && idx == r.paragraphs.indexOfFirst { it.contains(state.selectedWord!!, true) }.coerceAtLeast(0)) {
                    val lw = state.lookedUp
                    Surface(
                        color = academyBrand.pastelLemon,
                        contentColor = academyBrand.onPastelLemon,
                        shape = RoundedCornerShape(18.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, academyBrand.sunny.copy(alpha = 0.65f))
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(state.selectedWord!!, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = academyBrand.onPastelLemon)
                                if (lw != null) {
                                    if (lw.translationAm.isNotBlank()) Text(lw.translationAm, style = MaterialTheme.typography.bodyLarge, color = academyBrand.onPastelLemon)
                                    Text(lw.definitionEn, style = MaterialTheme.typography.bodySmall, maxLines = 3, color = academyBrand.onPastelLemon)
                                    TextButton(onClick = { onOpenWord(lw.id) }, contentPadding = PaddingValues(0.dp), colors = ButtonDefaults.textButtonColors(contentColor = academyBrand.onPastelLemon)) { Text(tr("Open dictionary entry", "ሙሉ መዝገብ ክፈት"), fontWeight = FontWeight.Bold) }
                                } else Text(tr("Looking up… or not in top headwords.", "በመፈለግ ላይ…"), style = MaterialTheme.typography.bodySmall, color = academyBrand.onPastelLemon)
                            }
                            FilledTonalIconButton(onClick = { vm.playTextOrAsset(lw?.bundledAudioUs, lw?.bundledAudioGb, state.selectedWord!!) }) {
                                Icon(Icons.Default.VolumeUp, contentDescription = tr("Hear word", "ቃሉን አዳምጥ"), tint = academyBrand.tangerine)
                            }
                            IconButton(onClick = vm::clearLookup) { Icon(Icons.Default.Close, tr("Close", "ዝጋ"), tint = academyBrand.onPastelLemon) }
                        }
                    }
                }
            }

            if (state.vocabWords.isNotEmpty()) {
                item { SectionHeader(tr("Key vocabulary", "ቁልፍ ቃላት"), "ቁልፍ ቃላት") }
                items(state.vocabWords, key = { it.id }) { w ->
                    VocabListRow(w, ui.showAmharic, onPlay = { vm.playTextOrAsset(w.bundledAudioUs, w.bundledAudioGb, w.word) }, onClick = { onOpenWord(w.id) })
                }
            }

            if (state.questions.isNotEmpty()) {
                item { SectionHeader(tr("Comprehension check", "የማስተዋል ፍተሻ"), "የማስተዋል ፍተሻ") }
                items(state.questions.size, key = { state.questions[it].id }) { i ->
                    val q = state.questions[i]
                    QuestionCard(
                        question = q, index = i, total = state.questions.size,
                        selectedAnswer = state.answers[q.id],
                        onAnswer = { ans -> vm.answer(q, ans) },
                        revealFeedback = true
                    )
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ClickableParagraph(text: String, highlightWords: Set<String>, onWordClick: (String) -> Unit) {
    val lowerSet = remember(highlightWords) { highlightWords.map { it.lowercase() }.toSet() }
    val primary = MaterialTheme.colorScheme.primary
    val bodyColor = MaterialTheme.colorScheme.onSurface
    val hlBg = academyBrand.pastelBlue
    val hlInk = academyBrand.onPastelBlue
    val style = MaterialTheme.typography.bodyLarge
    val annotated = remember(text, lowerSet, primary, bodyColor, hlBg, hlInk, style) {
        buildAnnotatedString {
            val regex = Regex("[A-Za-z]+(?:'[A-Za-z]+)?|[^A-Za-z]+")
            for (m in regex.findAll(text)) {
                val part = m.value
                val isWord = part.firstOrNull()?.isLetter() == true
                val start = length
                append(part)
                if (isWord) {
                    addStyle(SpanStyle(color = bodyColor, fontSize = style.fontSize), start, length)
                    if (part.lowercase() in lowerSet) {
                        addStyle(
                            SpanStyle(color = hlInk, background = hlBg, textDecoration = TextDecoration.Underline, fontWeight = FontWeight.Bold),
                            start, length
                        )
                    }
                    addStringAnnotation(tag = "word", annotation = part, start = start, end = length)
                } else {
                    addStyle(SpanStyle(color = bodyColor, fontSize = style.fontSize), start, length)
                }
            }
        }
    }
    androidx.compose.foundation.text.ClickableText(
        text = annotated,
        style = style.copy(color = bodyColor),
        onClick = { offset ->
            annotated.getStringAnnotations("word", offset, offset).firstOrNull()?.let { onWordClick(it.item) }
        }
    )
}
