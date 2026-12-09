package com.englishmaster.academy.ui.skills

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    val filtersActive = state.level != null || state.genre != null
    val activeTone = state.level?.let { levelTone(it) } ?: VibrantTone.SKY

    Scaffold(
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = { AcademyTopBar(tr("Reading Library", "የንባብ ቤተ መጽሐፍት"), tr("Stories · fables · articles · classics", "ተረቶች · ምሳሌዎች · ጽሑፎች · ክላሲኮች"), onBack = onBack) }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.query.isBlank() && !filtersActive) {
                    MarkerHeadline(
                        lead = tr("Read", "አንብብ"),
                        highlight = tr("stories", "ተረቶችን"),
                        tail = tr("that fit your level", "ለደረጃዎ የሚመቹ"),
                        tone = activeTone,
                        fontSize = 24.sp,
                        testTag = "reading_headline"
                    )
                }
                val searchSpec = vibrantSpec(activeTone)
                OutlinedTextField(
                    value = state.query, onValueChange = vm::setQuery,
                    modifier = Modifier.fillMaxWidth().testTag("reading_search"),
                    placeholder = { Text(tr("Search titles or text…", "ርዕስ ወይም ጽሑፍ ፈልግ…")) },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = searchSpec.fill) },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            IconButton(onClick = { vm.setQuery("") }) {
                                Icon(Icons.Default.Clear, tr("Clear search", "ፍለጋውን አጽዳ"))
                            }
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
                ChipSelectorRow(CefrLevel.entries, state.level, { it.shortLabel }, vm::setLevel, allLabel = tr("All", "ሁሉም"))
                ChipSelectorRow(ReadingGenre.entries, state.genre, { if (ui.isAmharicUi) it.titleAm else it.titleEn }, vm::setGenre, allLabel = tr("All genres", "ሁሉም"))
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.items.isEmpty() && !state.loading) {
                    item {
                        AnimatedEntrance(key = "reading_empty") {
                            EmptyStateCard(tr("No passages here yet", "ጽሑፍ የለም"), tr("Try 'All' levels or another genre.", "«ሁሉም» ደረጃ ወይም ሌላ አይነት ይሞክሩ።"), icon = Icons.Default.MenuBook)
                        }
                    }
                }
                items(state.items, key = { it.id }) { r ->
                    val p = state.progress[r.id]
                    val tone = levelTone(r.level)
                    val spec = vibrantSpec(tone)
                    AnimatedEntrance(key = r.id) {
                        Card(
                            onClick = { onOpen(r.id) },
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.5.dp, spec.fill.copy(alpha = 0.35f))
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                VibrantIconBadge(icon = readingGenreIcon(r.genre), tone = tone, size = 48.dp)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        TonePill(text = r.level.shortLabel, tone = tone, filled = true)
                                        Text(
                                            if (ui.isAmharicUi) r.genre.titleAm else r.genre.titleEn,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = spec.strongInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Spacer(Modifier.weight(1f))
                                        if (p?.completed == true) Icon(Icons.Default.CheckCircle, null, tint = vibrantSpec(VibrantTone.GREEN).fill, modifier = Modifier.size(18.dp))
                                        if (p?.isBookmarked == true) Icon(Icons.Default.Bookmark, null, tint = vibrantSpec(VibrantTone.SUNNY).fill, modifier = Modifier.size(18.dp))
                                    }
                                    Text(r.titleEn, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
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
    }
}

/** Genre glyph for a reading passage. */
private fun readingGenreIcon(genre: ReadingGenre): ImageVector = when (genre) {
    ReadingGenre.SHORT_STORY, ReadingGenre.LONG_STORY -> Icons.Default.AutoStories
    ReadingGenre.FABLE -> Icons.Default.FormatQuote
    ReadingGenre.EDUCATIONAL -> Icons.Default.School
    ReadingGenre.EVERYDAY -> Icons.Default.People
    ReadingGenre.SCIENCE -> Icons.Default.Lightbulb
    ReadingGenre.HISTORY -> Icons.Default.History
    ReadingGenre.BUSINESS -> Icons.Default.BusinessCenter
    ReadingGenre.ACADEMIC -> Icons.Default.MenuBook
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
                    ColorfulChunkyButton(
                        text = tr("Finish reading & quiz (${state.answers.size}/${state.questions.size})", "ንባቡንና ጥያቄዎችን ጨርስ (${state.answers.size}/${state.questions.size})"),
                        onClick = vm::submit,
                        tone = VibrantTone.BLUE,
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(14.dp),
                        enabled = state.answers.size == state.questions.size,
                        icon = Icons.Default.Check,
                        testTag = "reading_finish"
                    )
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
                AnimatedEntrance(key = "reading_hero_${r.id}") {
                    val heroTone = levelTone(r.level)
                    val heroSpec = vibrantSpec(heroTone)
                    Card(
                        shape = RoundedCornerShape(26.dp),
                        colors = CardDefaults.cardColors(containerColor = heroSpec.soft, contentColor = heroSpec.onSoft),
                        border = BorderStroke(2.dp, heroSpec.fill.copy(alpha = 0.40f))
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TonePill(text = r.level.shortLabel, tone = heroTone, filled = true)
                                Text(
                                    if (ui.isAmharicUi) r.genre.titleAm else r.genre.titleEn,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = heroSpec.onSoft
                                )
                            }
                            Text(r.titleEn, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                            if (r.subtitle.isNotBlank()) Text(r.subtitle, style = MaterialTheme.typography.bodyMedium)
                            Text(r.sourceAttribution, style = MaterialTheme.typography.labelSmall)
                            if (ui.showAmharic && r.summaryAm.isNotBlank()) {
                                TextButton(onClick = vm::toggleSummaryAm, colors = ButtonDefaults.textButtonColors(contentColor = heroSpec.onSoft)) {
                                    Icon(Icons.Default.Translate, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                                    Text(if (state.showSummaryAm) tr("Hide Amharic summary", "የአማርኛ ማጠቃለያ ሰውር") else tr("Show Amharic summary", "የአማርኛ ማጠቃለያ አሳይ"), fontWeight = FontWeight.Bold)
                                }
                                if (state.showSummaryAm) {
                                    val amSpec = vibrantSpec(VibrantTone.SKY)
                                    Surface(color = amSpec.soft, contentColor = amSpec.onSoft, shape = RoundedCornerShape(14.dp)) {
                                        Text(r.summaryAm, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    val readArt = rememberIllustrationSnapshot()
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
                    val lookSpec = vibrantSpec(VibrantTone.SUNNY)
                    Surface(
                        color = lookSpec.soft,
                        contentColor = lookSpec.onSoft,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.5.dp, lookSpec.fill.copy(alpha = 0.5f))
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(state.selectedWord!!, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                if (lw != null) {
                                    if (lw.translationAm.isNotBlank()) Text(lw.translationAm, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                                    Text(lw.definitionEn, style = MaterialTheme.typography.bodySmall, maxLines = 3)
                                    TextButton(onClick = { onOpenWord(lw.id) }, contentPadding = PaddingValues(0.dp), colors = ButtonDefaults.textButtonColors(contentColor = lookSpec.strongInk)) { Text(tr("Open dictionary entry", "ሙሉ መዝገብ ክፈት"), fontWeight = FontWeight.Bold) }
                                } else Text(tr("Looking up… or not in top headwords.", "በመፈለግ ላይ…"), style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { vm.playTextOrAsset(lw?.bundledAudioUs, lw?.bundledAudioGb, state.selectedWord!!) }) {
                                Box(
                                    Modifier.size(40.dp).clip(CircleShape).background(lookSpec.fill),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.VolumeUp, contentDescription = tr("Hear word", "ቃሉን አዳምጥ"), tint = lookSpec.onFill, modifier = Modifier.size(20.dp))
                                }
                            }
                            IconButton(onClick = vm::clearLookup) { Icon(Icons.Default.Close, tr("Close", "ዝጋ"), tint = lookSpec.onSoft) }
                        }
                    }
                }
            }

            if (state.vocabWords.isNotEmpty()) {
                item { SectionHeader(tr("Key vocabulary", "ቁልፍ ቃላት"), "ቁልፍ ቃላት") }
                items(state.vocabWords, key = { it.id }) { w ->
                    AnimatedEntrance(key = w.id) {
                        VocabListRow(w, ui.showAmharic, onPlay = { vm.playTextOrAsset(w.bundledAudioUs, w.bundledAudioGb, w.word) }, onClick = { onOpenWord(w.id) })
                    }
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
