package com.englishmaster.academy.ui.assistant

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.domain.engine.translator.TranslationConfidence
import com.englishmaster.academy.domain.engine.translator.TranslationDirection
import com.englishmaster.academy.domain.model.TutorRef
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.tr

@Composable
fun TranslatorScreen(
    vm: TranslatorViewModel,
    onBack: (() -> Unit)? = null
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val snackbarHost = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbarHost.showSnackbar(it) } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = { AcademyTopBar(tr("Offline Translator", "ከመስመር ውጭ ተርጓሚ"), tr("English ↔ Amharic · phrase bank + dictionary", "እንግሊዝኛ ↔ አማርኛ · የሐረግ ባንክ + መዝገበ ቃላት"), onBack = onBack) }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(selected = state.autoDetect, onClick = { vm.setDirection(null) }, shape = SegmentedButtonDefaults.itemShape(0, 3)) { Text(tr("Auto", "በራስ")) }
                SegmentedButton(selected = !state.autoDetect && state.direction == TranslationDirection.EN_TO_AM, onClick = { vm.setDirection(TranslationDirection.EN_TO_AM) }, shape = SegmentedButtonDefaults.itemShape(1, 3)) { Text("EN → AM") }
                SegmentedButton(selected = !state.autoDetect && state.direction == TranslationDirection.AM_TO_EN, onClick = { vm.setDirection(TranslationDirection.AM_TO_EN) }, shape = SegmentedButtonDefaults.itemShape(2, 3)) { Text("AM → EN") }
            }

            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.input, onValueChange = vm::setInput, modifier = Modifier.fillMaxWidth(),
                        label = { Text(tr("Enter English or Amharic", "በእንግሊዝኛ ወይም በአማርኛ ይጻፉ")) },
                        minLines = 3
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = vm::translate, enabled = state.input.isNotBlank() && !state.loading) {
                            Icon(Icons.Default.Translate, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Translate", "ተርጉም"))
                        }
                        OutlinedButton(onClick = vm::swap, enabled = state.result != null) {
                            Icon(Icons.Default.SwapVert, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Swap", "ቀያይር"))
                        }
                        IconButton(onClick = vm::clear) { Icon(Icons.Default.Clear, tr("Clear", "አጽዳ")) }
                    }
                }
            }

            val res = state.result
            if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (res != null) {
                ElevatedCard(colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (res.direction == TranslationDirection.EN_TO_AM) "English → አማርኛ" else "አማርኛ → English",
                                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
                            )
                            val (confLabel, tint) = when (res.confidence) {
                                TranslationConfidence.EXACT_PHRASE -> tr("Exact phrase", "ትክክለኛ ሐረግ") to MaterialTheme.colorScheme.secondary
                                TranslationConfidence.HIGH -> tr("High", "ከፍተኛ") to MaterialTheme.colorScheme.secondary
                                TranslationConfidence.PARTIAL -> tr("Partial gloss", "ከፊል ትርጉም") to MaterialTheme.colorScheme.tertiary
                                TranslationConfidence.LOW -> tr("Low coverage", "ዝቅተኛ") to MaterialTheme.colorScheme.error
                            }
                            InfoPill(Icons.Default.Verified, confLabel, tint)
                        }
                        Text(res.translatedText, style = MaterialTheme.typography.titleLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (res.direction == TranslationDirection.AM_TO_EN) {
                                OutlinedButton(onClick = vm::speakSource) {
                                    Icon(Icons.Default.VolumeUp, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Listen", "አዳምጥ"))
                                }
                            }
                            OutlinedButton(onClick = { clipboard.setText(AnnotatedString(res.translatedText)) }) {
                                Icon(Icons.Default.ContentCopy, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Copy", "ቅዳ"))
                            }
                        }
                        if (res.notes.isNotEmpty()) {
                            HorizontalDivider()
                            res.notes.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
                if (res.tokens.isNotEmpty()) {
                    Text(tr("Word-by-word breakdown", "ቃል በቃል ማብራሪያ"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    res.tokens.forEach { tok ->
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = RoundedCornerShape(8.dp)) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(tok.sourceToken + if (tok.lookupLemma != tok.sourceToken.lowercase()) " (${tok.lookupLemma})" else "", fontWeight = FontWeight.SemiBold)
                                Text(tok.translated, color = if (tok.found) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            } else if (state.input.isBlank()) {
                Text(tr("Try an example:", "ምሳሌ ይሞክሩ፦"), style = MaterialTheme.typography.labelLarge)
                vm.sampleInputs.forEach { sample ->
                    OutlinedCard(onClick = { vm.setInput(sample); vm.translate() }) {
                        Text(sample, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun TutorScreen(
    vm: TutorViewModel,
    onBack: (() -> Unit)? = null,
    onOpenRef: (TutorRef) -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var confirmClear by remember { mutableStateOf(false) }
    LaunchedEffect(state.messages.size, state.thinking) {
        if (state.messages.isNotEmpty()) listState.animateScrollToItem(state.messages.lastIndex)
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(tr("Clear tutor history?", "የአማካሪውን ታሪክ አጽዳ?")) },
            text = { Text(tr("This deletes saved chat messages for this profile only.", "የዚህን መገለጫ የውይይት ታሪክ ብቻ ይሰርዛል።")) },
            confirmButton = { TextButton(onClick = { confirmClear = false; vm.clearHistory() }) { Text(tr("Clear", "አጽዳ")) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(tr("Cancel", "ሰርዝ")) } }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = {
            AcademyTopBar(
                title = "MASTER Tutor",
                subtitle = tr("Offline rule-based English coach", "ከመስመር ውጭ የሚሰራ የእንግሊዝኛ አማካሪ"),
                onBack = onBack,
                actions = { IconButton(onClick = { confirmClear = true }) { Icon(Icons.Default.DeleteSweep, tr("Clear chat", "ውይይት አጽዳ")) } }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChipSelectorRow(
                        items = vm.quickPrompts, selected = null,
                        label = { it.take(32) + if (it.length > 32) "…" else "" },
                        onSelect = { p -> p?.let { vm.send(it) } }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = state.input, onValueChange = vm::setInput,
                            modifier = Modifier.weight(1f),
                            placeholder = { Text(tr("Ask grammar, vocab, correction, study plan…", "ሰዋሰው፣ ቃላት፣ ማሻሻያ… ጠይቅ")) },
                            maxLines = 4, enabled = state.ready
                        )
                        FilledIconButton(onClick = vm::submit, enabled = state.input.isNotBlank() && !state.thinking && state.ready) {
                            if (state.thinking) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            else Icon(Icons.AutoMirrored.Filled.Send, tr("Send", "ላክ"))
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (!state.ready && state.messages.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(state.messages, key = { it.id }) { msg ->
                val isUser = msg.role == "user"
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start) {
                    Surface(
                        color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(0.92f)
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SelectionContainer { Text(msg.content, style = MaterialTheme.typography.bodyMedium) }
                            if (!isUser) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = { vm.speak(msg.content) }, contentPadding = PaddingValues(0.dp)) {
                                        Icon(Icons.Default.VolumeUp, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text(tr("Read English parts", "አንብብ"), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                if (msg.refs.isNotEmpty()) {
                                    ChipSelectorRow(
                                        items = msg.refs, selected = null,
                                        label = { "${it.type.lowercase()}: ${it.title}" },
                                        onSelect = { r -> r?.let(onOpenRef) }
                                    )
                                }
                                if (msg.followUps.isNotEmpty()) {
                                    ChipSelectorRow(items = msg.followUps, selected = null, label = { it }, onSelect = { f -> f?.let { vm.send(it) } })
                                }
                            }
                        }
                    }
                }
            }
            if (state.thinking) item { Text(tr("Checking local dictionary & grammar rules…", "የአካባቢ መዝገበ ቃላትና ህጎችን በማረጋገጥ ላይ…"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
