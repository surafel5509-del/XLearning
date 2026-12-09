package com.englishmaster.academy.ui.study

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.SrsRating
import com.englishmaster.academy.domain.model.FlashcardItem
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.illustrations.AcademyAnimatedProgress
import com.englishmaster.academy.ui.illustrations.IllustrationArt
import com.englishmaster.academy.ui.illustrations.SunnyChunkyButton
import com.englishmaster.academy.ui.illustrations.rememberIllustrationSnapshot
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.tr

@Composable
fun SrsHomeScreen(
    vm: SrsHomeViewModel,
    onBack: (() -> Unit)? = null,
    onStartSession: (String?, Int) -> Unit,
    onManageDecks: () -> Unit,
    onOpenNotebook: () -> Unit
) {
    val s by vm.state.collectAsStateWithLifecycle()
    Scaffold(
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = {
            AcademyTopBar(
                tr("Flashcards & SRS", "ፍላሽ ካርዶች እና SRS"),
                tr("SM-2 spaced repetition · ${s.level.shortLabel}", "SM-2 ድግግሞሽ · ${s.level.shortLabel}"),
                onBack = onBack,
                actions = {
                    IconButton(onClick = onManageDecks) { Icon(Icons.Default.LibraryAdd, tr("Custom decks", "ዴኮች")) }
                    IconButton(onClick = onOpenNotebook) { Icon(Icons.Default.MenuBook, tr("Notebook", "ማስታወሻ")) }
                }
            )
        }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                AnimatedEntrance(key = "SrsAndDeckScreens_55") {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(tr("Today's memory workout", "የዛሬ የትውስታ ልምምድ"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(
                                tr("Review cards scheduled by SM-2 first, then learn a small batch of new ${s.level.shortLabel} words.",
                                    "በSM-2 የታቀዱትን ካርዶች ይድገሙ፣ ከዚያ የ${s.level.shortLabel} አዳዲስ ቃላትን ይማሩ።"),
                                style = MaterialTheme.typography.bodySmall
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MetricTile(tr("Due now", "የዛሬ"), "${s.dueCount}", Icons.Default.Schedule, Modifier.weight(1f), MaterialTheme.colorScheme.primary)
                                MetricTile(tr("Mastered", "ተቆጣጥሯል"), "${s.masteredCount}", Icons.Default.WorkspacePremium, Modifier.weight(1f), MaterialTheme.colorScheme.secondary)
                                MetricTile(tr("Tracked", "ተመዝግቧል"), "${s.trackedWords}", Icons.Default.Style, Modifier.weight(1f), MaterialTheme.colorScheme.tertiary)
                            }
                            Text(tr("New words per session: ${s.maxNew}", "በአንድ ክፍለ ጊዜ አዲስ ቃላት፦ ${s.maxNew}"), style = MaterialTheme.typography.labelLarge)
                            ChipSelectorRow(listOf(5, 8, 12, 15), s.maxNew, { "$it" }, { n -> n?.let(vm::setMaxNew) })
                            Button(onClick = { onStartSession(null, s.maxNew) }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(8.dp))
                                Text(tr("Start review & new words", "ድግግሞሽና አዲስ ቃላት ጀምር"))
                            }
                        }
                    }
                }
            }
            item {
                AnimatedEntrance(key = "SrsAndDeckScreens_78") {
                    SectionHeader(tr("My custom decks (${s.decks.size})", "የእኔ ዴኮች (${s.decks.size})"), "የእኔ ዴኮች", actionLabel = tr("Manage", "አስተዳድር"), onAction = onManageDecks)
                }
            }
            if (s.decks.isEmpty()) {
                item {
                    AnimatedEntrance(key = "SrsAndDeckScreens_82") {
                        EmptyStateCard(
                            tr("No custom decks yet", "ዴክ አልፈጠሩም"),
                            tr("Create decks for EHEEE exam prep, work vocabulary, or idioms — add words from any dictionary entry.", "ለፈተና፣ ለስራ ወይም ለአረፍተ ነገሮች ዴኮች ይፍጠሩ።"),
                            icon = Icons.Default.LibraryAdd, actionLabel = tr("Create a deck", "ዴክ ፍጠር"), onAction = onManageDecks
                        )
                    }
                }
            }
            items(s.decks, key = { it.id }) { d ->
                ElevatedCard(onClick = { onStartSession(d.id, 0) }) {
                    ListItem(
                        headlineContent = { Text(d.name, fontWeight = FontWeight.SemiBold) },
                        supportingContent = { Text(listOfNotNull(d.description.takeIf { it.isNotBlank() }, d.levelFilter?.let { "Level $it" }).joinToString(" · ").ifBlank { tr("Tap to study due custom cards", "ለመማር ይንኩ") }) },
                        leadingContent = { Icon(Icons.Default.FolderSpecial, null, tint = MaterialTheme.colorScheme.primary) },
                        trailingContent = { Icon(Icons.Default.PlayCircle, null, tint = MaterialTheme.colorScheme.secondary) }
                    )
                }
            }
        }
    }
}

@Composable
fun SrsSessionScreen(
    vm: SrsSessionViewModel,
    onBack: () -> Unit
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val artSnap = rememberIllustrationSnapshot()
    Scaffold(
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = {
            AcademyTopBar(
                s.deck?.name ?: tr("SRS Review", "የSRS ድግግሞሽ"),
                if (s.queue.isNotEmpty()) "${s.index.coerceAtMost(s.queue.lastIndex) + 1}/${s.queue.size} · reviewed ${s.reviewed}" else null,
                onBack = onBack
            )
        }
    ) { padding ->
        if (s.loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        if (s.queue.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(16.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    tr("All caught up!", "ሁሉንም አጠናቅቀዋል!"),
                    if (s.deck != null) tr("Add cards to this deck from Dictionary → Word → Add to deck, or create custom cards.", "ከመዝገበ ቃላት ወደዚህ ዴክ ካርዶች ይጨምሩ።")
                    else tr("No due cards right now. Complete a lesson to queue its vocabulary, or increase new words per session.", "የዛሬ ካርዶች ተጠናቀዋል። ትምህርት ያጠናቅቁ ወይም የአዲስ ቃላት ብዛት ይጨምሩ።"),
                    icon = Icons.Default.TaskAlt, actionLabel = tr("Done", "ተመለስ"), onAction = onBack
                )
            }
            return@Scaffold
        }
        if (s.finished) {
            Column(Modifier.fillMaxSize().padding(padding).padding(18.dp), verticalArrangement = Arrangement.Center) {
                QuizResultCard(
                    title = tr("Session complete!", "ክፍለ ጊዜው ተጠናቅቋል!"),
                    correct = s.reviewed - s.againCount, total = s.reviewed, xpEarned = s.xpEarned,
                    extraLines = listOf(tr("${s.againCount} card(s) rated Again are rescheduled in learning steps.", "${s.againCount} ካርዶች እንደገና ታቅደዋል።")),
                    primaryLabel = tr("Back to flashcards", "ተመለስ"), onPrimary = onBack
                )
            }
            return@Scaffold
        }
        val card = s.queue[s.index]
        val cardArt = card.wordId?.let { artSnap.forWordId(it) }
            ?: if (card.customCardId != null) artSnap.forConcept(card.front.trim().lowercase().replace(' ', '_')) else null
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            AcademyAnimatedProgress(fraction = (s.index + 1).toFloat() / s.queue.size, color = academyBrand.success)
            AnimatedContent(targetState = card.key to s.flipped, label = "flashcard", modifier = Modifier.weight(1f)) { (key, flipped) ->
                Card(
                    onClick = { if (!flipped) vm.flip() },
                    modifier = Modifier.fillMaxSize(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (flipped) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                    )
                ) {
                    Box(Modifier.fillMaxSize().padding(22.dp), contentAlignment = Alignment.Center) {
                        if (!flipped) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                InfoPill(Icons.Default.Bolt, card.srs.state.name)
                                Text(card.front, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                if (card.ipa.isNotBlank()) Text(card.ipa, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                FilledTonalIconButton(onClick = vm::playFront) { Icon(Icons.Default.VolumeUp, tr("Listen", "አዳምጥ")) }
                                Text(tr("Tap card to reveal meaning", "ትርጉሙን ለማየት ካርዱን ይንኩ"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            LazyColumn(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (cardArt != null) {
                                    item {
                                        AnimatedEntrance(key = "SrsAndDeckScreens_173") {
                                            IllustrationArt(
                                                item = cardArt,
                                                modifier = Modifier.size(108.dp),
                                                targetPx = 320,
                                                corner = 20.dp,
                                                tintPastel = academyBrand.pastelMint
                                            )
                                        }
                                    }
                                }
                                item { Text(card.front, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
                                if (card.backAm.isNotBlank() && ui.showAmharic) item { Text(card.backAm, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.secondary, textAlign = TextAlign.Center) }
                                item { Text(card.backEn, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center) }
                                if (card.example.isNotBlank()) {
                                    item {
                                        AnimatedEntrance(key = "SrsAndDeckScreens_187") {
                                            HorizontalDivider()
                                            Text("“${card.example}”", style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                                        }
                                    }
                                }
                                item {
                                    AnimatedEntrance(key = "SrsAndDeckScreens_192") {
                                        OutlinedButton(onClick = vm::playFront) {
                                            Icon(Icons.Default.VolumeUp, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Hear again", "እንደገና አዳምጥ"))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (!s.flipped) {
                SunnyChunkyButton(
                    text = tr("Show answer", "መልስ አሳይ"),
                    onClick = vm::flip,
                    icon = Icons.Default.Style,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Text(tr("How well did you recall it?", "ምን ያህል አስታውሰውታል?"), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SrsRating.entries.forEach { rating ->
                        val tint = when (rating) {
                            SrsRating.AGAIN -> academyBrand.danger
                            SrsRating.HARD -> MaterialTheme.colorScheme.tertiary
                            SrsRating.GOOD -> MaterialTheme.colorScheme.primary
                            SrsRating.EASY -> academyBrand.success
                        }
                        OutlinedButton(
                            onClick = { vm.rate(rating) },
                            modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.4.dp, tint.copy(alpha = 0.55f)),
                            contentPadding = PaddingValues(vertical = 10.dp, horizontal = 4.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = tint)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if (ui.isAmharicUi) rating.labelAm else rating.labelEn, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                Text(vm.preview(rating), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DecksScreen(
    vm: DecksViewModel,
    onBack: () -> Unit,
    onStudyDeck: (String) -> Unit
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    var showCreateDeck by remember { mutableStateOf(false) }
    var editingCard by remember { mutableStateOf<FlashcardItem?>(null) }
    var showAddCard by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.messages.collect { snackbarHost.showSnackbar(it) } }

    if (showCreateDeck) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var lv by remember { mutableStateOf<CefrLevel?>(null) }
        AlertDialog(
            onDismissRequest = { showCreateDeck = false },
            title = { Text(tr("New flashcard deck", "አዲስ ዴክ")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text(tr("Deck name", "የዴክ ስም")) }, singleLine = true)
                    OutlinedTextField(desc, { desc = it }, label = { Text(tr("Description (optional)", "መግለጫ")) })
                    ChipSelectorRow(CefrLevel.entries, lv, { it.shortLabel }, { lv = it }, allLabel = tr("Any level", "ሁሉም"))
                }
            },
            confirmButton = {
                Button(onClick = { vm.createDeck(name, desc, lv); showCreateDeck = false }, enabled = name.isNotBlank()) { Text(tr("Create", "ፍጠር")) }
            },
            dismissButton = { TextButton(onClick = { showCreateDeck = false }) { Text(tr("Cancel", "ሰርዝ")) } }
        )
    }

    if (showAddCard || editingCard != null) {
        val existing = editingCard
        var front by remember(existing?.key) { mutableStateOf(existing?.front.orEmpty()) }
        var backEn by remember(existing?.key) { mutableStateOf(existing?.backEn.orEmpty()) }
        var backAm by remember(existing?.key) { mutableStateOf(existing?.backAm.orEmpty()) }
        var example by remember(existing?.key) { mutableStateOf(existing?.example.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showAddCard = false; editingCard = null },
            title = { Text(if (existing != null) tr("Edit card", "ካርድ አርትዕ") else tr("Add custom card", "ካርድ ጨምር")) },
            text = {
                Column(Modifier.heightIn(max = 440.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(front, { front = it }, label = { Text("Front (word / prompt)") }, singleLine = true)
                    OutlinedTextField(backEn, { backEn = it }, label = { Text("Back · English definition / answer") }, minLines = 2)
                    OutlinedTextField(backAm, { backAm = it }, label = { Text("Back · Amharic (optional)") }, minLines = 1)
                    OutlinedTextField(example, { example = it }, label = { Text("Example sentence (optional)") }, minLines = 2)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.saveCard(front, backEn, backAm, example, existing?.customCardId ?: 0L)
                        showAddCard = false; editingCard = null
                    }, enabled = front.isNotBlank() && backEn.isNotBlank()
                ) { Text(tr("Save", "አስቀምጥ")) }
            },
            dismissButton = { TextButton(onClick = { showAddCard = false; editingCard = null }) { Text(tr("Cancel", "ሰርዝ")) } }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            AcademyTopBar(
                tr("Custom Decks", "የግል ዴኮች"), tr("${s.decks.size} decks · ${s.cards.size} cards here", "${s.decks.size} ዴኮች · ${s.cards.size} ካርዶች"),
                onBack = onBack,
                actions = { IconButton(onClick = { showCreateDeck = true }) { Icon(Icons.Default.CreateNewFolder, tr("New deck", "አዲስ ዴክ")) } }
            )
        },
        floatingActionButton = {
            if (s.selectedDeckId != null) {
                ExtendedFloatingActionButton(onClick = { showAddCard = true }, icon = { Icon(Icons.Default.Add, null) }, text = { Text(tr("Add card", "ካርድ")) })
            }
        }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                AnimatedEntrance(key = "SrsAndDeckScreens_318") {
                    ChipSelectorRow(items = s.decks, selected = s.decks.firstOrNull { it.id == s.selectedDeckId }, label = { it.name }, onSelect = { d -> vm.selectDeck(d?.id) })
                }
            }
            val deck = s.decks.firstOrNull { it.id == s.selectedDeckId }
            if (deck == null) {
                item {
                    AnimatedEntrance(key = "SrsAndDeckScreens_323") {
                        EmptyStateCard(tr("Create your first deck", "የመጀመሪያ ዴክዎን ይፍጠሩ"), tr("Group words by exam topic, job field, or grammar pattern.", "ቃላትን በርዕስ ይራረጉ።"), icon = Icons.Default.CreateNewFolder, actionLabel = tr("New deck", "አዲስ ዴክ"), onAction = { showCreateDeck = true })
                    }
                }
            } else {
                item {
                    AnimatedEntrance(key = "SrsAndDeckScreens_327") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onStudyDeck(deck.id) }, enabled = s.cards.isNotEmpty(), modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Study '${deck.name}'", "ዴኩን አጥና"))
                            }
                            OutlinedButton(onClick = { vm.deleteDeck(deck.id) }) { Icon(Icons.Default.DeleteOutline, tr("Delete deck", "ሰርዝ")) }
                        }
                    }
                }
                item {
                    AnimatedEntrance(key = "SrsAndDeckScreens_335") {
                        Card {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(tr("Add from dictionary", "ከመዝገበ ቃላት ጨምር"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = s.wordSearch, onValueChange = vm::setWordSearch, modifier = Modifier.fillMaxWidth(),
                                    placeholder = { Text(tr("Search a word to add…", "ቃል ፈልግ…")) }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true
                                )
                                s.wordResults.forEach { w ->
                                    ListItem(
                                        headlineContent = { Text("${w.word} · ${w.level.shortLabel}") },
                                        supportingContent = { Text(w.translationAm.ifBlank { w.definitionEn }, maxLines = 1) },
                                        trailingContent = { IconButton(onClick = { vm.addWord(w) }) { Icon(Icons.Default.AddCircle, tr("Add", "ጨምር"), tint = MaterialTheme.colorScheme.primary) } }
                                    )
                                }
                            }
                        }
                    }
                }
                items(s.cards, key = { it.key }) { c ->
                    OutlinedCard {
                        ListItem(
                            headlineContent = { Text(c.front, fontWeight = FontWeight.SemiBold) },
                            supportingContent = { Text(listOf(c.backAm, c.backEn).filter { it.isNotBlank() }.joinToString(" · "), maxLines = 2) },
                            trailingContent = {
                                Row {
                                    IconButton(onClick = { vm.playTextOrAsset(c.audioUs, c.audioGb, c.front) }) { Icon(Icons.Default.VolumeUp, null) }
                                    if (c.customCardId != null) {
                                        IconButton(onClick = { editingCard = c }) { Icon(Icons.Default.Edit, tr("Edit", "አርትዕ")) }
                                        IconButton(onClick = { vm.deleteCard(c.customCardId) }) { Icon(Icons.Default.DeleteOutline, tr("Delete", "ሰርዝ")) }
                                    }
                                }
                            }
                        )
                    }
                }
                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }
}
