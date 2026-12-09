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
import com.englishmaster.academy.domain.engine.games.GameEngine
import com.englishmaster.academy.domain.engine.games.WordDirection
import com.englishmaster.academy.domain.engine.path.WordMatchPlanner
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.illustrations.AcademyAnimatedProgress
import com.englishmaster.academy.ui.illustrations.CharacterCoachCard
import com.englishmaster.academy.ui.illustrations.CoachTone
import com.englishmaster.academy.ui.illustrations.IllustrationArt
import com.englishmaster.academy.ui.illustrations.rememberIllustrationSnapshot
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.tr
import com.englishmaster.academy.ui.util.formatClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role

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
    val brand = academyBrand
    Scaffold(
        containerColor = brand.pageLavender,
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = { AcademyTopBar(tr("Game Arcade (13 modes)", "የጨዋታዎች ማዕከል (13)"), tr("${state.level.shortLabel} · 100% offline · XP & achievements", "${state.level.shortLabel} · 100% ከመስመር ውጭ"), onBack = onBack) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).testTag("games_hub_root"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "arcade_headline") {
                AnimatedEntrance(key = "arcade_headline") {
                    StepArrowHeader(step = 3, label = tr("13 OFFLINE MODES", "13 ጨዋታዎች"), testTag = "games_step_header")
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MarkerHeadline(
                            lead = tr("Play,", "ተጫውተው"),
                            highlight = tr("level up", "ያድጉ"),
                            tail = tr("& recall more", "ያስታውሱ"),
                            tone = VibrantTone.VIOLET,
                            modifier = Modifier.weight(1f),
                            fontSize = 26.sp,
                            testTag = "games_marker_headline"
                        )
                        artSnap.coach("ill_263_fox", "arcade_headline")?.let { fox ->
                            IllustrationArt(fox, Modifier.size(80.dp), targetPx = 224, showHalo = false, contentDescription = null)
                        }
                    }
                }
            }
            if (artSnap.isReady) {
                item(key = "arcade_coach") {
                    AnimatedEntrance(key = "arcade_coach") {
                        CharacterCoachCard(
                            mascot = artSnap.coach("ill_228_boy", "game_arcade"),
                            titleEn = "Play with purpose",
                            titleAm = "በዒላማ ይጫወቱ",
                            messageEn = "Memory & Word Match sharpen retrieval; Picture Studio adds A–Z, digits and picture rounds when you want a gentler warm-up.",
                            messageAm = "የትውስታና የቃላት ማጣመድ ጨዋታዎች ማስታወስን ያጠናክራሉ፤ የስዕል ስቱዲዮ ለመነሻ ይረዳል።",
                            tone = CoachTone.CELEBRATE,
                            compact = true
                        )
                    }
                }
                item(key = "arcade_pictures") {
                    AnimatedEntrance(key = "arcade_pictures") {
                        AcademyActionRow(
                            icon = AcademyBoldIcons.Cards,
                            title = tr("Picture Studio · visual rounds", "የስዕል ስቱዲዮ · የስዕል ዙሮች"),
                            subtitle = tr("205 clear picture concepts with listen & match modes", "205 ግልጽ የስዕል ጽንሰ ሀሳቦች"),
                            onClick = onPictures,
                            tone = VibrantTone.TANGERINE,
                            trailingText = tr("Play", "ተጫወት")
                        )
                    }
                }
            }
            item {
                AnimatedEntrance(key = "GamesScreens_110") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = academyBrand.pastelLemon, contentColor = academyBrand.onPastelLemon)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                VibrantIconBadge(AcademyBoldIcons.Trophy, VibrantTone.SUNNY, size = 34.dp, filled = true)
                                Text(
                                    tr("Local rivals (simulated, transparent)", "የአካባቢ ተፎካካሪዎች (በስልክ ላይ የሚስሉ)"),
                                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold,
                                    color = academyBrand.onPastelLemon
                                )
                            }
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
            }
            items(GameType.entries, key = { it.name }) { g ->
                val high = state.highScores[g] ?: 0
                val gTone = gameTone(g)
                val gSpec = vibrantSpec(gTone)
                AcademyCard(
                    onClick = { if (g == GameType.DAILY_CHALLENGE) onDaily() else onPlay(g) },
                    contentPadding = PaddingValues(14.dp),
                    borderColor = gSpec.fill.copy(alpha = 0.30f),
                    modifier = Modifier.testTag("game_mode_${g.name}")
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        VibrantIconBadge(gameIcon(g), gTone, size = 48.dp, filled = high > 0)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (ui.isAmharicUi) g.titleAm else g.titleEn,
                                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis
                                )
                                TonePill("+${g.baseXp} XP", VibrantTone.SUNNY, icon = AcademyBoldIcons.Bolt)
                            }
                            if (!ui.isAmharicUi && ui.showAmharic) Text(g.titleAm, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(g.descriptionEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (high > 0) TonePill(tr("Best $high pts", "ከፍተኛ $high"), gTone, icon = AcademyBoldIcons.Trophy)
                        }
                        Icon(AcademyBoldIcons.Play, null, tint = gSpec.strongInk, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

internal fun gameIcon(g: GameType): androidx.compose.ui.graphics.vector.ImageVector = when (g) {
    GameType.WORD_MATCHING -> AcademyBoldIcons.Cards
    GameType.WORD_PUZZLE -> AcademyBoldIcons.Sparkles
    GameType.SPELLING_CHALLENGE -> AcademyBoldIcons.Volume
    GameType.GRAMMAR_BATTLE -> AcademyBoldIcons.ShieldCheck
    GameType.SENTENCE_BUILDING -> AcademyBoldIcons.BookOpen
    GameType.MEMORY_CARDS -> AcademyBoldIcons.Grid
    GameType.CROSSWORD -> Icons.Default.Grid4x4
    GameType.WORD_SCRAMBLE -> Icons.Default.Shuffle
    GameType.MISSING_WORD -> AcademyBoldIcons.Pen
    GameType.LISTENING_CHALLENGE -> AcademyBoldIcons.Headphones
    GameType.SPEED_QUIZ -> AcademyBoldIcons.Bolt
    GameType.DAILY_CHALLENGE -> AcademyBoldIcons.Star
    GameType.LOCAL_RIVAL -> AcademyBoldIcons.Trophy
}

internal fun gameTone(g: GameType): VibrantTone = when (g) {
    GameType.WORD_MATCHING -> VibrantTone.BLUE
    GameType.WORD_PUZZLE -> VibrantTone.VIOLET
    GameType.SPELLING_CHALLENGE -> VibrantTone.SKY
    GameType.GRAMMAR_BATTLE -> VibrantTone.GREEN
    GameType.SENTENCE_BUILDING -> VibrantTone.TANGERINE
    GameType.MEMORY_CARDS -> VibrantTone.VIOLET
    GameType.CROSSWORD -> VibrantTone.SKY
    GameType.WORD_SCRAMBLE -> VibrantTone.CORAL
    GameType.MISSING_WORD -> VibrantTone.TANGERINE
    GameType.LISTENING_CHALLENGE -> VibrantTone.BLUE
    GameType.SPEED_QUIZ -> VibrantTone.SUNNY
    GameType.DAILY_CHALLENGE -> VibrantTone.LIME
    GameType.LOCAL_RIVAL -> VibrantTone.CORAL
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
                    AnimatedEntrance(key = "GamesScreens_232") {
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
                        tone = VibrantTone.BLUE, onClick = { vm.selectWord(w.id) }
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
                        tone = VibrantTone.VIOLET, onClick = { vm.selectGloss(gloss) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MatchTile(
    text: String, enabled: Boolean, selected: Boolean, done: Boolean, error: Boolean,
    tone: VibrantTone, onClick: () -> Unit
) {
    val base = vibrantSpec(tone)
    val good = vibrantSpec(VibrantTone.GREEN)
    val bad = vibrantSpec(VibrantTone.CORAL)
    val spec = when {
        done -> good
        error -> bad
        selected -> base
        else -> base
    }
    val bg = when {
        done -> good.soft
        error -> bad.soft
        selected -> base.fill
        else -> MaterialTheme.colorScheme.surface
    }
    val ink = when {
        done -> good.onSoft
        error -> bad.onSoft
        selected -> base.onFill
        else -> MaterialTheme.colorScheme.onSurface
    }
    val lip = when {
        done -> good.fill.copy(alpha = 0.35f)
        error -> bad.fill.copy(alpha = 0.40f)
        selected -> base.lip
        else -> base.fill.copy(alpha = if (isDarkSurface()) 0.38f else 0.25f)
    }
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(lip).padding(bottom = 3.dp)
    ) {
        Surface(
            onClick = onClick, enabled = enabled,
            shape = RoundedCornerShape(12.dp),
            color = bg,
            contentColor = ink,
            border = androidx.compose.foundation.BorderStroke(
                if (selected) 0.dp else 1.2.dp,
                if (done || error) spec.fill.copy(alpha = 0.35f) else base.fill.copy(alpha = 0.22f)
            )
        ) {
            Text(
                text,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.ExtraBold, color = ink, maxLines = 3, overflow = TextOverflow.Ellipsis
            )
        }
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
                val memSpec = vibrantSpec(
                    when {
                        matched -> VibrantTone.GREEN
                        faceUp -> if (card.isWordSide) VibrantTone.BLUE else VibrantTone.VIOLET
                        else -> VibrantTone.VIOLET
                    }
                )
                Box(
                    Modifier.height(110.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (matched || faceUp) memSpec.fill.copy(alpha = 0.40f) else memSpec.lip)
                        .padding(bottom = 4.dp)
                ) {
                    Surface(
                        onClick = { vm.flipCard(card.cardId) },
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            matched -> memSpec.soft
                            faceUp -> MaterialTheme.colorScheme.surface
                            else -> memSpec.fill
                        },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(Modifier.fillMaxSize().padding(6.dp), contentAlignment = Alignment.Center) {
                            if (faceUp) {
                                Text(
                                    card.displayText, textAlign = TextAlign.Center, maxLines = 4, overflow = TextOverflow.Ellipsis,
                                    style = if (card.isWordSide) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (matched) memSpec.onSoft else memSpec.strongInk
                                )
                            } else {
                                Icon(AcademyBoldIcons.Question, null, tint = memSpec.onFill, modifier = Modifier.size(30.dp))
                            }
                        }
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
            AnimatedEntrance(key = "GamesScreens_431") {
                AcademyAnimatedProgress(
                    fraction = (s.itemIndex + 1).toFloat() / s.totalCount.coerceAtLeast(1),
                    modifier = Modifier.fillMaxWidth(),
                    color = vibrantSpec(gameTone(s.gameType)).fill, height = 8.dp
                )
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        tr("Item ${s.itemIndex + 1} of ${s.totalCount}", "${s.itemIndex + 1}/${s.totalCount}"),
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold
                    )
                    TonePill("${s.rawPoints} pts", VibrantTone.SUNNY, icon = AcademyBoldIcons.Bolt)
                }
            }
        }
        when (s.gameType) {
            GameType.WORD_SCRAMBLE -> {
                val ch = s.scrambles.getOrNull(s.itemIndex) ?: return@LazyColumn
                item {
                    AnimatedEntrance(key = "GamesScreens_449") {
                        Card {
                            Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(ch.scrambled.uppercase().toCharArray().joinToString("  "), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                                if (ch.translationAm.isNotBlank() && (s.showHint || ui.showAmharic)) Text(ch.translationAm, style = MaterialTheme.typography.bodyLarge)
                                if (s.showHint) Text(ch.hint, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }
            GameType.SPELLING_CHALLENGE -> {
                val w = s.spellingWords.getOrNull(s.itemIndex) ?: return@LazyColumn
                item {
                    AnimatedEntrance(key = "GamesScreens_461") {
                        Card {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ColorfulChunkyButton(
                                    text = tr("Hear the word", "ቃሉን አዳምጥ"),
                                    onClick = vm::playSpellingTarget, tone = VibrantTone.SKY,
                                    icon = AcademyBoldIcons.Volume, modifier = Modifier.fillMaxWidth()
                                )
                                Text("${w.partOfSpeech} · ${w.word.length} letters", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Text(w.definitionEn, style = MaterialTheme.typography.bodyMedium)
                                if (s.showHint && w.exampleEn.isNotBlank()) {
                                    Text(w.exampleEn.replace(Regex(Regex.escape(w.word), RegexOption.IGNORE_CASE), "_____"), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
            GameType.WORD_PUZZLE -> {
                val p = s.wordPuzzles.getOrNull(s.itemIndex) ?: return@LazyColumn
                item {
                    AnimatedEntrance(key = "GamesScreens_480") {
                        Card {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(tr("Clues ${s.cluesRevealed}/${p.clues.size} (fewer clues = more points)", "መልእክቶች ${s.cluesRevealed}/${p.clues.size}"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                p.clues.take(s.cluesRevealed).forEachIndexed { i, clue -> Text("${i + 1}. $clue", style = MaterialTheme.typography.bodyMedium) }
                                OutlineChunkyButton(
                                    text = tr("Reveal next clue", "ሌላ መልእክት"),
                                    onClick = vm::revealNextClue,
                                    enabled = s.cluesRevealed < p.clues.size && !s.itemLocked,
                                    tone = VibrantTone.TANGERINE, icon = AcademyBoldIcons.Sparkles,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
            else -> Unit
        }
        if (s.gameType != GameType.WORD_PUZZLE) {
            item {
                AnimatedEntrance(key = "GamesScreens_499") {
                    TextButton(onClick = vm::toggleHint) { Text(if (s.showHint) tr("Hide hint", "ፍንጭ ሰውር") else tr("Show hint", "ፍንጭ አሳይ")) }
                }
            }
        }
        item {
            AnimatedEntrance(key = "GamesScreens_503") {
                OutlinedTextField(
                    value = if (s.itemLocked && s.message.startsWith("Answer:")) s.textInput else s.textInput,
                    onValueChange = vm::setTextInput, enabled = !s.itemLocked,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(tr("Type the word", "ቃሉን ጻፍ")) }, singleLine = true
                )
            }
        }
        if (s.message.isNotBlank()) {
            item {
                AnimatedEntrance(key = "GamesScreens_512") {
                    Text(
                        s.message, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                        color = if (s.message.startsWith("Correct")) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }
        item {
            AnimatedEntrance(key = "GamesScreens_519") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (s.itemLocked) {
                        ColorfulChunkyButton(
                            text = if (s.itemIndex + 1 >= s.totalCount) tr("See results", "ውጤት") else tr("Next word", "ቀጣይ"),
                            onClick = vm::advanceItem, tone = VibrantTone.BLUE, modifier = Modifier.weight(1f)
                        )
                    } else {
                        OutlineChunkyButton(
                            text = tr("Reveal", "አሳይ"), onClick = vm::giveUpItem, tone = VibrantTone.VIOLET
                        )
                        ColorfulChunkyButton(
                            text = tr("Check", "ፈትሽ"), onClick = vm::submitTextItem,
                            enabled = s.textInput.isNotBlank(), tone = VibrantTone.GREEN,
                            icon = AcademyBoldIcons.Check, modifier = Modifier.weight(1f)
                        )
                    }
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
    val art = rememberIllustrationSnapshot()
    val built = s.chosenTokenIndices.map { ch.shuffledTokens[it] }
    val builtOk = s.itemLocked && GameEngine.checkSentenceTokens(built, ch.correctSentence)
    val answerTokens = WordMatchPlanner.tokenize(
        built.joinToString(" "),
        matchedWords = if (builtOk) built else built.dropLast(1),
        missedWords = if (s.itemLocked && !builtOk) built else emptyList()
    )
    val wellSpec = vibrantSpec(if (s.itemLocked && builtOk) VibrantTone.GREEN else if (s.itemLocked) VibrantTone.CORAL else VibrantTone.BLUE)
    val chipTones = listOf(VibrantTone.BLUE, VibrantTone.VIOLET, VibrantTone.SKY, VibrantTone.TANGERINE)
    LazyColumn(
        modifier.fillMaxSize().testTag("sentence_builder_root"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "sb_hint") {
            AnimatedEntrance(key = "sb_hint") {
                AcademyCard(
                    contentPadding = PaddingValues(14.dp),
                    borderColor = vibrantSpec(VibrantTone.TANGERINE).fill.copy(alpha = 0.30f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        art.coach("ill_170_girl", "sentence_${s.itemIndex}")?.let { guide ->
                            IllustrationArt(guide, Modifier.size(74.dp), targetPx = 192, showHalo = false, contentDescription = null)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TonePill(
                                    tr("Sentence ${s.itemIndex + 1}/${s.totalCount}", "አረፍተ ነገር ${s.itemIndex + 1}/${s.totalCount}"),
                                    VibrantTone.TANGERINE, icon = AcademyBoldIcons.BookOpen
                                )
                                TonePill("+20 pts", VibrantTone.SUNNY, icon = AcademyBoldIcons.Star)
                            }
                            Surface(
                                color = vibrantSpec(VibrantTone.TANGERINE).soft,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    tr("Translate this thought:", "ይህን ወደ እንግሊዝኛ ይገልብጡ፦"),
                                    modifier = Modifier.padding(start = 10.dp, top = 8.dp, end = 10.dp),
                                    style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold,
                                    color = vibrantSpec(VibrantTone.TANGERINE).onSoft
                                )
                                Text(
                                    ch.hintEn,
                                    modifier = Modifier.padding(start = 10.dp, bottom = 9.dp, end = 10.dp),
                                    style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.ExtraBold,
                                    color = vibrantSpec(VibrantTone.TANGERINE).onSoft
                                )
                            }
                            if (ui.showAmharic) {
                                Text(
                                    tr("Tap words below in natural English order.", "ቃላቱን በተፈጥሯዊ ቅደም ተከተል ይንኩ።"),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
        item(key = "sb_answer") {
            AnimatedEntrance(key = "sb_answer") {
                Surface(
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 92.dp).testTag("sentence_answer_well"),
                    color = wellSpec.soft.copy(alpha = if (s.itemLocked) 1f else 0.55f),
                    shape = RoundedCornerShape(18.dp),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, wellSpec.fill.copy(alpha = 0.35f))
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            tr("Your English sentence", "የእርስዎ አረፍተ ነገር"),
                            style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold,
                            color = wellSpec.onSoft
                        )
                        if (answerTokens.isEmpty()) {
                            Text("…", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = wellSpec.onSoft)
                        } else {
                            WordMatchHighlight(
                                tokens = answerTokens,
                                activeTone = VibrantTone.BLUE,
                                emphasizeIndex = if (!s.itemLocked) answerTokens.lastIndex else null,
                                fontSize = 18.sp
                            )
                        }
                        if (s.message.isNotBlank()) {
                            Text(
                                s.message,
                                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.ExtraBold,
                                color = wellSpec.strongInk
                            )
                        }
                    }
                }
            }
        }
        item(key = "sb_bank") {
            AnimatedEntrance(key = "sb_bank") {
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ch.shuffledTokens.forEachIndexed { idx, tok ->
                        val used = idx in s.chosenTokenIndices
                        val cSpec = vibrantSpec(chipTones[idx % chipTones.size])
                        val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .testTag("sentence_token_$idx")
                                .clip(RoundedCornerShape(13.dp))
                                .background(if (used) MaterialTheme.colorScheme.outlineVariant else cSpec.fill.copy(alpha = if (isDarkSurface()) 0.45f else 0.30f))
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                    enabled = !used && !s.itemLocked,
                                    role = androidx.compose.ui.semantics.Role.Button
                                ) { vm.tapToken(idx) }
                                .padding(bottom = 3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(if (used) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surface)
                                    .border(
                                        androidx.compose.foundation.BorderStroke(1.4.dp, cSpec.fill.copy(alpha = if (used) 0.18f else 0.40f)),
                                        RoundedCornerShape(11.dp)
                                    )
                                    .padding(horizontal = 13.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    tok,
                                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold,
                                    color = if (used) MaterialTheme.colorScheme.onSurfaceVariant else cSpec.strongInk
                                )
                            }
                        }
                    }
                }
            }
        }
        item(key = "sb_controls") {
            AnimatedEntrance(key = "sb_controls") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlineChunkyButton(
                        text = tr("Undo", "መልስ"), onClick = vm::undoToken,
                        enabled = s.chosenTokenIndices.isNotEmpty() && !s.itemLocked, tone = VibrantTone.VIOLET, minHeight = 46.dp
                    )
                    OutlineChunkyButton(
                        text = tr("Clear", "አጽዳ"), onClick = vm::resetTokens,
                        enabled = s.chosenTokenIndices.isNotEmpty() && !s.itemLocked, tone = VibrantTone.CORAL, minHeight = 46.dp
                    )
                    if (s.itemLocked) {
                        ColorfulChunkyButton(
                            text = if (s.itemIndex + 1 >= s.totalCount) tr("Finish", "ጨርስ") else tr("Continue", "ቀጥል"),
                            onClick = vm::advanceItem,
                            tone = if (builtOk) VibrantTone.LIME else VibrantTone.BLUE,
                            modifier = Modifier.weight(1f),
                            testTag = "sentence_continue"
                        )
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
            AnimatedEntrance(key = "GamesScreens_715") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(tr("Solved ${s.solvedNumbers.size}/${puzzle.placedWords.size} · ${s.rawPoints} pts", "ተፈትቷል ${s.solvedNumbers.size}/${puzzle.placedWords.size} · ${s.rawPoints} ነጥብ"), style = MaterialTheme.typography.labelLarge)
                    Text(tr("Daily grid", "የዕለቱ"), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        item {
            AnimatedEntrance(key = "GamesScreens_721") {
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
        }
        if (active != null) {
            val solved = active.number in s.solvedNumbers
            item {
                AnimatedEntrance(key = "GamesScreens_760") {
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
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlineChunkyButton(
                                        text = tr("Letter (-3)", "ፊደል (-3)"),
                                        onClick = vm::revealCrosswordCell,
                                        enabled = s.crosswordInput.length < active.answer.length,
                                        tone = VibrantTone.TANGERINE, icon = AcademyBoldIcons.Sparkles
                                    )
                                    ColorfulChunkyButton(
                                        text = tr("Check word", "ፈትሽ"),
                                        onClick = vm::submitCrosswordWord,
                                        enabled = s.crosswordInput.length == active.answer.length,
                                        tone = VibrantTone.GREEN, icon = AcademyBoldIcons.Check,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            } else {
                                Text("✓ ${active.answer.uppercase()}", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
        item {
            AnimatedEntrance(key = "GamesScreens_794") {
                Text(tr("All clues (tap to jump)", "ሁሉም መልእክቶች"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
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
            AnimatedEntrance(key = "GamesScreens_815") {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("Listen first, then answer (${s.answers.size}/${s.questions.size})", "መጀመሪያ አዳምጡ (${s.answers.size}/${s.questions.size})"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (t != null) {
                            ColorfulChunkyButton(
                                text = tr("Play ${t.accent} clip (${t.durationSeconds}s)", "አጫውት (${t.durationSeconds} ሰ)"),
                                onClick = vm::playListeningGame,
                                tone = VibrantTone.TANGERINE, icon = AcademyBoldIcons.Headphones,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
        if (q != null) {
            item {
                AnimatedEntrance(key = "GamesScreens_831") {
                    QuestionCard(
                        question = q, index = s.itemIndex, total = s.questions.size,
                        selectedAnswer = s.answers[q.id],
                        onAnswer = { ans -> vm.answerQuestion(q, ans) },
                        revealFeedback = true
                    )
                }
            }
        } else if (t != null && t.dictationText.isNotBlank()) {
            item {
                AnimatedEntrance(key = "GamesScreens_840") {
                    Text(tr("Transcript (for review after answering)", "ግላጭ"), style = MaterialTheme.typography.labelLarge)
                    t.transcript.forEach { Text("${it.speaker}: ${it.text}", style = MaterialTheme.typography.bodySmall) }
                }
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
                AnimatedEntrance(key = "GamesScreens_853") {
                    Surface(color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f), shape = RoundedCornerShape(12.dp)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (s.gameType == GameType.LOCAL_RIVAL) {
                                Text(tr("Rival Cup · Round ${s.cupRound}/3 (5 questions each)", "የዋንጫ ውድድር · ዙር ${s.cupRound}/3"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                TonePill(tr("You · ${s.rawPoints} pts", "አንተ · ${s.rawPoints}"), VibrantTone.BLUE, icon = AcademyBoldIcons.Bolt, filled = true)
                                TonePill("${s.rival.name} · ${s.opponentScore ?: 0} pts", VibrantTone.CORAL, icon = AcademyBoldIcons.Trophy)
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
        }
        if (q != null) {
            item {
                AnimatedEntrance(key = "GamesScreens_875") {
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
