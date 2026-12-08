package com.englishmaster.academy.ui.games

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.core.common.GameType
import com.englishmaster.academy.domain.engine.games.WordDirection
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.illustrations.CharacterCoachCard
import com.englishmaster.academy.ui.illustrations.CoachTone
import com.englishmaster.academy.ui.illustrations.rememberIllustrationSnapshot
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.tr
import com.englishmaster.academy.ui.util.formatClock

@Composable
fun GamesHubScreen(
    vm: GamesHubViewModel,
    onBack: (() -> Unit)? = null,
    onPlay: (GameType) -> Unit,
    onDaily: () -> Unit,
    onPictures: () -> Unit = {}
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val artSnap = rememberIllustrationSnapshot()
    Scaffold(
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = { AcademyTopBar(tr("Game Arcade (13 modes)", "የጨዋታዎች ማዕከል (13)"), tr("${state.level.shortLabel} · 100% offline · XP & achievements", "${state.level.shortLabel} · 100% ከመስመር ውጭ"), onBack = onBack) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (artSnap.isReady) {
                item(key = "arcade_coach") {
                    CharacterCoachCard(
                        mascot = artSnap.mascot("game_arcade"),
                        titleEn = "Play with purpose",
                        titleAm = "በዒላማ ይጫወቱ",
                        messageEn = "Memory & Word Match sharpen retrieval; Picture Studio adds A–Z, digits and picture rounds when you want a gentler warm-up.",
                        messageAm = "የትውስታና የቃላት ማጣመድ ጨዋታዎች ማስታወስን ያጠናክራሉ፤ የስዕል ስቱዲዮ ለመነሻ ይረዳል።",
                        tone = CoachTone.CELEBRATE,
                        compact = true
                    )
                }
                item(key = "arcade_pictures") {
                    AcademyActionRow(
                        icon = Icons.Default.PhotoLibrary,
                        title = tr("Picture Studio · visual rounds", "የስዕል ስቱዲዮ · የስዕል ዙሮች"),
                        subtitle = tr("205 clear picture concepts with listen & match modes", "205 ግልጽ የስዕል ጽንሰ ሀሳቦች"),
                        onClick = onPictures,
                        tint = academyBrand.tangerine,
                        trailingText = tr("New", "አዲስ")
                    )
                }
            }
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = academyBrand.pastelLemon, contentColor = academyBrand.onPastelLemon)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(tr("Local rivals (simulated, transparent)", "የአካባቢ ተፎካካሪዎች (በስልክ ላይ የሚስሉ)"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            tr("Rivals are on-device probability models with published accuracy & response-time profiles — never real players or network bots.",
                                "ተፎካካሪዎች በስልክዎ ላይ በግልጽ ተዛማጅነት የሚሰሉ ሞዴሎች ናቸው፤ እውነተኛ ተጫዋቾች አይደሉም።"),
                            style = MaterialTheme.typography.bodySmall
                        )
                        state.rivals.forEach { r ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${r.name} · ${r.titleEn}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text("${(r.accuracy * 100).toInt()}% · ~${r.averageResponseSeconds}s · +${r.strongSkill.labelEn}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
            items(GameType.entries, key = { it.name }) { g ->
                val high = state.highScores[g] ?: 0
                ElevatedCard(onClick = { if (g == GameType.DAILY_CHALLENGE) onDaily() else onPlay(g) }) {
                    Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(gameIcon(g), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(if (ui.isAmharicUi) g.titleAm else g.titleEn, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Text("+${g.baseXp} XP", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                            }
                            if (!ui.isAmharicUi && ui.showAmharic) Text(g.titleAm, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(g.descriptionEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (high > 0) Text(tr("High score: $high pts", "ከፍተኛ ነጥብ፦ $high"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

private fun gameIcon(g: GameType) = when (g) {
    GameType.WORD_MATCHING -> Icons.Default.JoinInner
    GameType.WORD_PUZZLE -> Icons.Default.Psychology
    GameType.SPELLING_CHALLENGE -> Icons.Default.Spellcheck
    GameType.GRAMMAR_BATTLE -> Icons.Default.Shield
    GameType.SENTENCE_BUILDING -> Icons.Default.ViewStream
    GameType.MEMORY_CARDS -> Icons.Default.GridView
    GameType.CROSSWORD -> Icons.Default.Grid4x4
    GameType.WORD_SCRAMBLE -> Icons.Default.Shuffle
    GameType.MISSING_WORD -> Icons.Default.SpaceBar
    GameType.LISTENING_CHALLENGE -> Icons.Default.Hearing
    GameType.SPEED_QUIZ -> Icons.Default.Bolt
    GameType.DAILY_CHALLENGE -> Icons.Default.CalendarToday
    GameType.LOCAL_RIVAL -> Icons.Default.EmojiEvents
}

@Composable
fun GamePlayScreen(
    vm: GamePlayViewModel,
    onBack: () -> Unit
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val snackbarHost = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbarHost.showSnackbar(it) } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            AcademyTopBar(
                title = if (ui.isAmharicUi) s.gameType.titleAm else s.gameType.titleEn,
                subtitle = if (s.gameType == GameType.SPEED_QUIZ && !s.finished) {
                    tr("⏱ ${s.speedRemainingSeconds}s · ${s.rawPoints} pts · streak ${s.answerStreak}", "⏱ ${s.speedRemainingSeconds} ሰ · ${s.rawPoints} ነጥብ")
                } else tr("${s.level.shortLabel} · ${formatClock(s.elapsedSeconds)} · ${s.correctCount}/${s.totalCount}", "${s.level.shortLabel} · ${formatClock(s.elapsedSeconds)}"),
                onBack = onBack,
                actions = { IconButton(onClick = { vm.startNew() }) { Icon(Icons.Default.Refresh, tr("Restart", "እንደገና")) } }
            )
        }
    ) { padding ->
        if (s.loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        if (s.finished) {
            LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    QuizResultCard(
                        title = when (s.won) {
                            true -> tr("Victory vs ${s.rival?.name ?: "rival"}!", "አሸንፈዋል!")
                            false -> tr("${s.rival?.name ?: "Rival"} wins this round", "ተፎካካሪው አሸንፏል")
                            null -> if (s.gameType == GameType.CROSSWORD) tr("Crossword solved!", "ክሮስወርዱ ተፈትቷል!") else tr("Round complete!", "ዙሩ ተጠናቅቋል!")
                        },
                        correct = s.correctCount, total = s.totalCount, xpEarned = s.xpEarned,
                        extraLines = buildList {
                            add(tr("Score: ${s.rawPoints} pts · ${"★".repeat(s.stars)}${"☆".repeat(3 - s.stars)} · ${formatClock(s.elapsedSeconds)}", "ነጥብ፦ ${s.rawPoints} · ${formatClock(s.elapsedSeconds)}"))
                            if (s.opponentScore != null) add(tr("${s.rival?.name}: ${s.opponentScore} pts (simulated locally)", "${s.rival?.name}: ${s.opponentScore} ነጥብ"))
                            if (s.moves > 0) add(tr("Moves / misses: ${s.moves}", "እንቅስቃሴዎች፦ ${s.moves}"))
                        },
                        primaryLabel = tr("Play again", "እንደገና ተጫወት"),
                        onPrimary = { vm.startNew() },
                        secondaryLabel = tr("Arcade", "ወደ ጨዋታዎች"),
                        onSecondary = onBack
                    )
                }
                if (s.questions.isNotEmpty()) {
                    items(s.questions.size, key = { s.questions[it].id }) { i ->
                        val q = s.questions[i]
                        QuestionCard(
                            question = q, index = i, total = s.questions.size,
                            selectedAnswer = s.answers[q.id] ?: "",
                            onAnswer = {}, revealFeedback = true, forceLocked = true
                        )
                    }
                }
                if (s.rivalLog.isNotEmpty()) {
                    item { RivalLogCard(s.rivalLog) }
                }
            }
            return@Scaffold
        }

        when (s.gameType) {
            GameType.WORD_MATCHING -> WordMatchingBoard(s, vm, Modifier.padding(padding))
            GameType.MEMORY_CARDS -> MemoryBoard(s, vm, Modifier.padding(padding))
            GameType.WORD_SCRAMBLE, GameType.SPELLING_CHALLENGE, GameType.WORD_PUZZLE -> WordEntryBoard(s, vm, Modifier.padding(padding))
            GameType.SENTENCE_BUILDING -> SentenceBuilderBoard(s, vm, Modifier.padding(padding))
            GameType.CROSSWORD -> CrosswordBoard(s, vm, Modifier.padding(padding))
            GameType.LISTENING_CHALLENGE -> ListeningGameBoard(s, vm, Modifier.padding(padding))
            GameType.GRAMMAR_BATTLE, GameType.LOCAL_RIVAL, GameType.SPEED_QUIZ, GameType.MISSING_WORD -> QuizGameBoard(s, vm, Modifier.padding(padding))
            GameType.DAILY_CHALLENGE -> QuizGameBoard(s, vm, Modifier.padding(padding))
        }
    }
}

@Composable
private fun WordMatchingBoard(s: GamePlayState, vm: GamePlayViewModel, modifier: Modifier) {
    val round = s.matching ?: return
    var amMode by remember { mutableStateOf(s.useAmharicMatch) }
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Tap an English word, then its match", "ቃል ይምረጡ ከዚያ ትርጉሙን"), style = MaterialTheme.typography.labelLarge)
            TextButton(onClick = { amMode = !amMode; vm.startNew(amMode) }) { Text(if (amMode) "EN ↔ AM" else "EN ↔ EN") }
        }
        if (s.message.isNotBlank()) Text(s.message, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(round.pairs, key = { it.first.id }) { (w, _) ->
                    val done = w.id in s.matchedWordIds
                    val sel = s.selectedWordId == w.id
                    val wrong = s.wrongPair?.first == w.id
                    MatchTile(
                        text = w.word, enabled = !done, selected = sel, done = done, error = wrong,
                        onClick = { vm.selectWord(w.id) }
                    )
                }
            }
            LazyColumn(Modifier.weight(1.25f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(s.shuffledGlosses, key = { it }) { gloss ->
                    val done = round.pairs.any { it.second == gloss && it.first.id in s.matchedWordIds }
                    val sel = s.selectedGloss == gloss
                    val wrong = s.wrongPair?.second == gloss
                    MatchTile(
                        text = gloss, enabled = !done, selected = sel, done = done, error = wrong,
                        onClick = { vm.selectGloss(gloss) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MatchTile(text: String, enabled: Boolean, selected: Boolean, done: Boolean, error: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick, enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        color = when {
            done -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
            error -> MaterialTheme.colorScheme.errorContainer
            selected -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        },
        border = if (selected) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
    ) {
        Text(text, modifier = Modifier.fillMaxWidth().padding(10.dp), style = MaterialTheme.typography.bodyMedium, fontWeight = if (selected) FontWeight.Bold else null, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun MemoryBoard(s: GamePlayState, vm: GamePlayViewModel, modifier: Modifier) {
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(tr("Pairs ${s.matchedPairIds.size}/${s.memoryCards.size / 2} · Moves ${s.moves}", "ጥንዶች ${s.matchedPairIds.size}/${s.memoryCards.size / 2} · እንቅስቃሴ ${s.moves}"), style = MaterialTheme.typography.titleSmall)
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(s.memoryCards, key = { it.cardId }) { card ->
                val faceUp = card.cardId in s.revealedCardIds || card.pairId in s.matchedPairIds
                val matched = card.pairId in s.matchedPairIds
                Surface(
                    onClick = { vm.flipCard(card.cardId) },
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        matched -> MaterialTheme.colorScheme.secondaryContainer
                        faceUp -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.height(108.dp)
                ) {
                    Box(Modifier.fillMaxSize().padding(6.dp), contentAlignment = Alignment.Center) {
                        if (faceUp) Text(
                            card.displayText, textAlign = TextAlign.Center, maxLines = 4, overflow = TextOverflow.Ellipsis,
                            style = if (card.isWordSide) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
                            fontWeight = if (card.isWordSide) FontWeight.Bold else null
                        )
                        else Icon(Icons.Default.QuestionMark, null, tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun WordEntryBoard(s: GamePlayState, vm: GamePlayViewModel, modifier: Modifier) {
    val ui = LocalAcademyUi.current
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            LinearProgressIndicator(progress = { (s.itemIndex + 1).toFloat() / s.totalCount.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Text(tr("Item ${s.itemIndex + 1} of ${s.totalCount} · ${s.rawPoints} pts", "${s.itemIndex + 1}/${s.totalCount} · ${s.rawPoints} ነጥብ"), style = MaterialTheme.typography.labelMedium)
        }
        when (s.gameType) {
            GameType.WORD_SCRAMBLE -> {
                val ch = s.scrambles.getOrNull(s.itemIndex) ?: return@LazyColumn
                item {
                    Card {
                        Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(ch.scrambled.uppercase().toCharArray().joinToString("  "), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                            if (ch.translationAm.isNotBlank() && (s.showHint || ui.showAmharic)) Text(ch.translationAm, style = MaterialTheme.typography.bodyLarge)
                            if (s.showHint) Text(ch.hint, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            GameType.SPELLING_CHALLENGE -> {
                val w = s.spellingWords.getOrNull(s.itemIndex) ?: return@LazyColumn
                item {
                    Card {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = vm::playSpellingTarget) {
                                Icon(Icons.Default.VolumeUp, null); Spacer(Modifier.width(6.dp)); Text(tr("Hear the word", "ቃሉን አዳምጥ"))
                            }
                            Text("${w.partOfSpeech} · ${w.word.length} letters", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(w.definitionEn, style = MaterialTheme.typography.bodyMedium)
                            if (s.showHint && w.exampleEn.isNotBlank()) {
                                Text(w.exampleEn.replace(Regex(Regex.escape(w.word), RegexOption.IGNORE_CASE), "_____"), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
            GameType.WORD_PUZZLE -> {
                val p = s.wordPuzzles.getOrNull(s.itemIndex) ?: return@LazyColumn
                item {
                    Card {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(tr("Clues ${s.cluesRevealed}/${p.clues.size} (fewer clues = more points)", "መልእክቶች ${s.cluesRevealed}/${p.clues.size}"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            p.clues.take(s.cluesRevealed).forEachIndexed { i, clue -> Text("${i + 1}. $clue", style = MaterialTheme.typography.bodyMedium) }
                            OutlinedButton(onClick = vm::revealNextClue, enabled = s.cluesRevealed < p.clues.size && !s.itemLocked) {
                                Icon(Icons.Default.Lightbulb, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Reveal next clue", "ሌላ መልእክት"))
                            }
                        }
                    }
                }
            }
            else -> Unit
        }
        if (s.gameType != GameType.WORD_PUZZLE) {
            item {
                TextButton(onClick = vm::toggleHint) { Text(if (s.showHint) tr("Hide hint", "ፍንጭ ሰውር") else tr("Show hint", "ፍንጭ አሳይ")) }
            }
        }
        item {
            OutlinedTextField(
                value = if (s.itemLocked && s.message.startsWith("Answer:")) s.textInput else s.textInput,
                onValueChange = vm::setTextInput, enabled = !s.itemLocked,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(tr("Type the word", "ቃሉን ጻፍ")) }, singleLine = true
            )
        }
        if (s.message.isNotBlank()) {
            item {
                Text(
                    s.message, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                    color = if (s.message.startsWith("Correct")) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (s.itemLocked) {
                    Button(onClick = vm::advanceItem, modifier = Modifier.weight(1f)) {
                        Text(if (s.itemIndex + 1 >= s.totalCount) tr("See results", "ውጤት") else tr("Next word", "ቀጣይ"))
                    }
                } else {
                    OutlinedButton(onClick = vm::giveUpItem) { Text(tr("Reveal", "አሳይ")) }
                    Button(onClick = vm::submitTextItem, enabled = s.textInput.isNotBlank(), modifier = Modifier.weight(1f)) { Text(tr("Check", "ፈትሽ")) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SentenceBuilderBoard(s: GamePlayState, vm: GamePlayViewModel, modifier: Modifier) {
    val ch = s.sentences.getOrNull(s.itemIndex) ?: return
    val ui = LocalAcademyUi.current
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(tr("Sentence ${s.itemIndex + 1}/${s.totalCount}", "አረፍተ ነገር ${s.itemIndex + 1}/${s.totalCount}"), style = MaterialTheme.typography.labelLarge)
            Text(ch.hintEn, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
        }
        item {
            Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f), shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Your sentence", "አረፍተ ነገርህ"), style = MaterialTheme.typography.labelMedium)
                    Text(
                        s.chosenTokenIndices.joinToString(" ") { ch.shuffledTokens[it] }.ifBlank { "…" },
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold
                    )
                    if (s.message.isNotBlank()) Text(s.message, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item {
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ch.shuffledTokens.forEachIndexed { idx, tok ->
                    val used = idx in s.chosenTokenIndices
                    FilledTonalButton(onClick = { vm.tapToken(idx) }, enabled = !used && !s.itemLocked) { Text(tok) }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = vm::undoToken, enabled = s.chosenTokenIndices.isNotEmpty() && !s.itemLocked) { Text(tr("Undo", "መልስ")) }
                OutlinedButton(onClick = vm::resetTokens, enabled = s.chosenTokenIndices.isNotEmpty() && !s.itemLocked) { Text(tr("Clear", "አጽዳ")) }
                if (s.itemLocked) {
                    Button(onClick = vm::advanceItem, modifier = Modifier.weight(1f)) {
                        Text(if (s.itemIndex + 1 >= s.totalCount) tr("Finish", "ጨርስ") else tr("Next sentence", "ቀጣይ"))
                    }
                }
            }
        }
    }
}

@Composable
private fun CrosswordBoard(s: GamePlayState, vm: GamePlayViewModel, modifier: Modifier) {
    val puzzle = s.crossword ?: return
    if (puzzle.placedWords.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyStateCard(tr("No crossword generated", "ክሮስወርድ አልተፈጠረም"), tr("Try again to draw a new word pool.", "እንደገና ይሞክሩ።"), actionLabel = tr("Retry", "እንደገና"), onAction = { vm.startNew() })
        }
        return
    }
    val active = puzzle.placedWords.firstOrNull { it.number == s.activePlacedNumber }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(tr("Solved ${s.solvedNumbers.size}/${puzzle.placedWords.size} · ${s.rawPoints} pts", "ተፈትቷል ${s.solvedNumbers.size}/${puzzle.placedWords.size} · ${s.rawPoints} ነጥብ"), style = MaterialTheme.typography.labelLarge)
                Text(tr("Daily grid", "የዕለቱ"), style = MaterialTheme.typography.labelSmall)
            }
        }
        item {
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val cellSize = ((maxWidth - 16.dp) / puzzle.width).coerceIn(22.dp, 38.dp)
                Column(Modifier.horizontalScroll(rememberScrollState()).padding(4.dp)) {
                    for (r in 0 until puzzle.height) {
                        Row {
                            for (c in 0 until puzzle.width) {
                                val occupied = (r to c) in puzzle.solutionGrid
                                val inActive = active?.let { pw ->
                                    if (pw.direction == WordDirection.ACROSS) r == pw.row && c in pw.col..pw.endCol
                                    else c == pw.col && r in pw.row..pw.endRow
                                } == true
                                val ch = if (occupied) vm.cellLetter(r, c) else ""
                                val num = if (occupied) vm.numberAtCell(r, c) else null
                                val bg = when {
                                    !occupied -> Color.Transparent
                                    inActive -> MaterialTheme.colorScheme.primaryContainer
                                    ch.isNotEmpty() -> MaterialTheme.colorScheme.secondaryContainer
                                    else -> MaterialTheme.colorScheme.surface
                                }
                                Box(
                                    modifier = Modifier
                                        .size(cellSize)
                                        .padding(1.dp)
                                        .then(if (occupied) Modifier.clip(RoundedCornerShape(4.dp)).background(bg).border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(4.dp)).clickable { vm.selectCell(r, c) } else Modifier)
                                ) {
                                    if (occupied) {
                                        if (num != null) Text("$num", fontSize = 8.sp, modifier = Modifier.align(Alignment.TopStart).padding(start = 2.dp, top = 1.dp), lineHeight = 9.sp)
                                        Text(ch, modifier = Modifier.align(Alignment.Center), fontWeight = FontWeight.Bold, fontSize = (cellSize.value * 0.42f).sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (active != null) {
            val solved = active.number in s.solvedNumbers
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${active.number} ${active.direction.name} · ${active.answer.length} letters", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text(active.clue, style = MaterialTheme.typography.bodyMedium)
                        if (s.message.isNotBlank()) Text(s.message, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        if (!solved) {
                            OutlinedTextField(
                                value = s.crosswordInput, onValueChange = vm::setCrosswordInput,
                                modifier = Modifier.fillMaxWidth(), singleLine = true,
                                label = { Text("${active.answer.length} letters") }
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = vm::revealCrosswordCell, enabled = s.crosswordInput.length < active.answer.length) {
                                    Icon(Icons.Default.Lightbulb, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text(tr("Letter (-3)", "ፊደል (-3)"))
                                }
                                Button(onClick = vm::submitCrosswordWord, enabled = s.crosswordInput.length == active.answer.length) { Text(tr("Check word", "ፈትሽ")) }
                            }
                        } else {
                            Text("✓ ${active.answer.uppercase()}", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        item {
            Text(tr("All clues (tap to jump)", "ሁሉም መልእክቶች"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
        items(puzzle.placedWords.sortedWith(compareBy({ it.direction == WordDirection.DOWN }, { it.number })), key = { "${it.direction}_${it.number}" }) { pw ->
            val done = pw.number in s.solvedNumbers
            OutlinedCard(onClick = { vm.selectPlacedWord(pw.number) }) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${pw.number} ${if (pw.direction == WordDirection.ACROSS) "→" else "↓"}", modifier = Modifier.width(44.dp), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                                    Text(pw.clue, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (done) Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun ListeningGameBoard(s: GamePlayState, vm: GamePlayViewModel, modifier: Modifier) {
    val t = s.listeningTrack
    val q = s.questions.getOrNull(s.itemIndex)
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Listen first, then answer (${s.answers.size}/${s.questions.size})", "መጀመሪያ አዳምጡ (${s.answers.size}/${s.questions.size})"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (t != null) {
                        Button(onClick = vm::playListeningGame) {
                            Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text(tr("Play ${t.accent} clip (${t.durationSeconds}s)", "አጫውት (${t.durationSeconds} ሰ)"))
                        }
                    }
                }
            }
        }
        if (q != null) {
            item {
                QuestionCard(
                    question = q, index = s.itemIndex, total = s.questions.size,
                    selectedAnswer = s.answers[q.id],
                    onAnswer = { ans -> vm.answerQuestion(q, ans) },
                    revealFeedback = true
                )
            }
        } else if (t != null && t.dictationText.isNotBlank()) {
            item {
                Text(tr("Transcript (for review after answering)", "ግላጭ"), style = MaterialTheme.typography.labelLarge)
                t.transcript.forEach { Text("${it.speaker}: ${it.text}", style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

@Composable
private fun QuizGameBoard(s: GamePlayState, vm: GamePlayViewModel, modifier: Modifier) {
    val q = s.questions.getOrNull(s.itemIndex)
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (s.rival != null && (s.gameType == GameType.GRAMMAR_BATTLE || s.gameType == GameType.LOCAL_RIVAL)) {
            item {
                Surface(color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f), shape = RoundedCornerShape(12.dp)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (s.gameType == GameType.LOCAL_RIVAL) {
                            Text(tr("Rival Cup · Round ${s.cupRound}/3 (5 questions each)", "የዋንጫ ውድድር · ዙር ${s.cupRound}/3"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(tr("You: ${s.rawPoints} pts", "አንተ፦ ${s.rawPoints}"), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text("${s.rival.name} (${s.rival.titleEn}): ${s.opponentScore ?: 0} pts", fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            tr("Simulated on-device: ${(s.rival.accuracy * 100).toInt()}% base accuracy, ~${s.rival.averageResponseSeconds}s response, strong in ${s.rival.strongSkill.labelEn}.",
                                "በስልክ ላይ የሚስላ፦ ${(s.rival.accuracy * 100).toInt()}% ትክክለኛነት።"),
                            style = MaterialTheme.typography.labelSmall
                        )
                        if (s.message.isNotBlank()) Text(s.message, style = MaterialTheme.typography.bodySmall)
                        if (s.rivalLog.size > 2) TextButton(onClick = {}, enabled = false) { Text(tr("Full turn log appears at the end", "ሙሉው ዝርዝር በመጨረሻ ይታያል"), style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
        }
        if (q != null) {
            item {
                // Non-locking during speed play: advance immediately; reveal quick explanation line for battles.
                val answered = s.answers.containsKey(q.id)
                QuestionCard(
                    question = q, index = s.itemIndex, total = s.questions.size,
                    selectedAnswer = if (answered) s.answers[q.id] else null,
                    onAnswer = { ans -> if (!answered) vm.answerQuestion(q, ans) },
                    revealFeedback = answered && s.gameType != GameType.SPEED_QUIZ,
                    onSpeakContext = { vm.playAssetOrText(null, it) }
                )
            }
        } else {
            item { EmptyStateCard(tr("No questions ready", "ጥያቄ የለም"), tr("Return to the arcade and try another level.", "ተመልሰው ሌላ ደረጃ ይሞክሩ።"), actionLabel = null, onAction = null) }
        }
    }
}

@Composable
private fun RivalLogCard(log: List<RivalLogLine>) {
    Card {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(tr("Rival turn-by-turn log (transparent simulation)", "የተፎካካሪ ዙር በዙር ዝርዝር"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            log.forEach { l ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("R${l.round} · Q${l.questionIndex} · ${l.rivalName}", style = MaterialTheme.typography.bodySmall)
                    Text("${if (l.correct) "✓" else "✗"} ${"%.1f".format(l.ms / 1000f)}s · +${l.points}", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
