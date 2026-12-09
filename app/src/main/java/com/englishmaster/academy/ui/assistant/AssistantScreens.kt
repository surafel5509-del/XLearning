package com.englishmaster.academy.ui.assistant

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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.domain.engine.translator.TranslationConfidence
import com.englishmaster.academy.domain.engine.translator.TranslationDirection
import com.englishmaster.academy.domain.model.TutorRef
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TranslatorScreen(
    vm: TranslatorViewModel,
    onBack: (() -> Unit)? = null
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { vm.messages.collect { snackbarHost.showSnackbar(it) } }
    LaunchedEffect(state.input, state.direction, state.autoDetect) {
        if (state.input.isNotBlank()) {
            delay(350)
            vm.translate()
        }
    }

    val res = state.result
    val direction = res?.direction ?: state.direction
    val toAmharic = direction == TranslationDirection.EN_TO_AM
    val sourceTone = if (toAmharic) VibrantTone.BLUE else VibrantTone.GREEN
    val targetTone = if (toAmharic) VibrantTone.GREEN else VibrantTone.BLUE
    val sourceSpec = vibrantSpec(sourceTone)
    val targetSpec = vibrantSpec(targetTone)
    val englishLabel = tr("English", "እንግሊዝኛ")
    val amharicLabel = tr("Amharic", "አማርኛ")
    val copiedMessage = tr("Copied", "ተቀድቷል")
    val sampleTones = listOf(
        VibrantTone.BLUE, VibrantTone.GREEN, VibrantTone.VIOLET, VibrantTone.TANGERINE,
        VibrantTone.SKY, VibrantTone.CORAL, VibrantTone.SUNNY
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            AcademyTopBar(
                tr("Offline Translator", "ከመስመር ውጭ ተርጓሚ"),
                tr("English ↔ Amharic · 100% offline", "እንግሊዝኛ ↔ አማርኛ · 100% ከመስመር ውጭ"),
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).testTag("translator_root"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "headline") {
                AnimatedEntrance(key = "headline") {
                    MarkerHeadline(
                        lead = tr("Translate", "ተርጉም"),
                        highlight = tr("offline", "ከመስመር ውጭ"),
                        tail = tr("in seconds", "በሰከንዶች"),
                        tone = sourceTone,
                        fontSize = 24.sp,
                        testTag = "translator_headline"
                    )
                }
            }

            item(key = "languages") {
                AnimatedEntrance(key = "languages") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LanguagePill(
                                label = englishLabel,
                                selected = !state.autoDetect && toAmharic,
                                tone = VibrantTone.BLUE,
                                onClick = { vm.setDirection(TranslationDirection.EN_TO_AM) },
                                modifier = Modifier.weight(1f),
                                testTag = "translator_lang_en"
                            )
                            SwapRoundButton(
                                onClick = vm::swap,
                                enabled = state.input.isNotBlank(),
                                tone = VibrantTone.VIOLET,
                                testTag = "translator_swap_langs"
                            )
                            LanguagePill(
                                label = amharicLabel,
                                selected = !state.autoDetect && !toAmharic,
                                tone = VibrantTone.GREEN,
                                onClick = { vm.setDirection(TranslationDirection.AM_TO_EN) },
                                modifier = Modifier.weight(1f),
                                testTag = "translator_lang_am"
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TonePill(
                                text = tr("Auto-detect", "በራስ መለያ"),
                                tone = VibrantTone.VIOLET,
                                icon = Icons.Default.AutoAwesome,
                                filled = state.autoDetect,
                                modifier = Modifier.clickable(role = Role.Button) { vm.setDirection(null) },
                                testTag = "translator_auto"
                            )
                            Text(
                                if (toAmharic) "$englishLabel → $amharicLabel" else "$amharicLabel → $englishLabel",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item(key = "source") {
                AnimatedEntrance(key = "source") {
                    AcademyCard(
                        containerColor = sourceSpec.soft,
                        borderColor = sourceSpec.fill.copy(alpha = 0.45f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TonePill(
                                text = if (toAmharic) englishLabel else amharicLabel,
                                tone = sourceTone,
                                filled = true
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                "${state.input.length}/500",
                                style = MaterialTheme.typography.labelSmall,
                                color = sourceSpec.onSoft.copy(alpha = 0.75f)
                            )
                            IconButton(onClick = vm::clear, enabled = state.input.isNotEmpty()) {
                                Icon(Icons.Default.Clear, tr("Clear", "አጽዳ"), tint = sourceSpec.onSoft)
                            }
                        }
                        TextField(
                            value = state.input,
                            onValueChange = { if (it.length <= 500) vm.setInput(it) },
                            modifier = Modifier.fillMaxWidth().testTag("translator_input"),
                            placeholder = {
                                Text(
                                    tr("Type English or Amharic…", "በእንግሊዝኛ ወይም በአማርኛ ይጻፉ…"),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = sourceSpec.onSoft.copy(alpha = 0.7f)
                                )
                            },
                            textStyle = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = sourceSpec.onSoft
                            ),
                            minLines = 4,
                            maxLines = 8,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                disabledContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                cursorColor = sourceSpec.fill
                            )
                        )
                    }
                }
            }

            item(key = "actions") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ColorfulChunkyButton(
                        text = tr("Translate", "ተርጉም"),
                        onClick = vm::translate,
                        tone = sourceTone,
                        modifier = Modifier.weight(1.4f),
                        enabled = state.input.isNotBlank() && !state.loading,
                        loading = state.loading,
                        icon = Icons.Default.Translate,
                        testTag = "translator_translate"
                    )
                    OutlineChunkyButton(
                        text = tr("Swap", "ቀያይር"),
                        onClick = vm::swap,
                        tone = VibrantTone.VIOLET,
                        modifier = Modifier.weight(1f),
                        enabled = state.input.isNotBlank(),
                        icon = Icons.Default.SwapVert,
                        testTag = "translator_swap"
                    )
                }
            }

            if (res != null) {
                item(key = "result_${res.sourceText}_${res.direction}") {
                    AnimatedEntrance(key = "result_${res.sourceText}") {
                        AcademyCard(borderColor = targetSpec.fill) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TonePill(
                                    text = if (toAmharic) amharicLabel else englishLabel,
                                    tone = targetTone,
                                    filled = true
                                )
                                Spacer(Modifier.weight(1f))
                                val (confLabel, confTone) = when {
                                    res.confidence == TranslationConfidence.EXACT_PHRASE ->
                                        tr("Exact phrase", "ትክክለኛ ሐረግ") to VibrantTone.GREEN
                                    res.reordered ->
                                        tr("Reordered gloss", "ቃል በቃል ትርጉም") to VibrantTone.SUNNY
                                    res.confidence == TranslationConfidence.HIGH ->
                                        tr("High", "ከፍተኛ") to VibrantTone.GREEN
                                    res.confidence == TranslationConfidence.PARTIAL ->
                                        tr("Partial gloss", "ከፊል ትርጉም") to VibrantTone.SUNNY
                                    else -> tr("Low coverage", "ዝቅተኛ") to VibrantTone.CORAL
                                }
                                TonePill(
                                    text = confLabel,
                                    tone = confTone,
                                    icon = Icons.Default.Verified,
                                    testTag = "translator_confidence"
                                )
                            }
                            SelectionContainer {
                                Text(
                                    res.translatedText,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = targetSpec.strongInk,
                                    modifier = Modifier.testTag("translator_result_text")
                                )
                            }
                            if (res.transliteration.isNotBlank()) {
                                Text(
                                    res.transliteration,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontStyle = FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("translator_transliteration")
                                )
                            }
                            if (res.literalText.isNotBlank() && res.literalText != res.translatedText) {
                                Text(
                                    tr("Literal word order", "ቀጥታ የቃል ቅደም ተከተል") + ": " + res.literalText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlineChunkyButton(
                                    text = tr("Listen", "አዳምጥ"),
                                    onClick = vm::speakSource,
                                    tone = targetTone,
                                    modifier = Modifier.weight(1f),
                                    icon = Icons.Default.VolumeUp,
                                    testTag = "translator_listen"
                                )
                                OutlineChunkyButton(
                                    text = tr("Copy", "ቅዳ"),
                                    onClick = {
                                        clipboard.setText(AnnotatedString(res.translatedText))
                                        scope.launch { snackbarHost.showSnackbar(copiedMessage) }
                                    },
                                    tone = VibrantTone.SUNNY,
                                    modifier = Modifier.weight(1f),
                                    icon = Icons.Default.ContentCopy,
                                    testTag = "translator_copy"
                                )
                            }
                            if (res.notes.isNotEmpty()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Column(
                                        Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            tr("How this translation was built", "ይህ ትርጉም እንዴት ተሰራ"),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        res.notes.forEach { note ->
                                            Text(
                                                "• $note",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "tokens_${res.sourceText}") {
                    AnimatedEntrance(key = "tokens") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                tr("Word by word", "ቃል በቃል"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                res.tokens
                                    .filter { tok ->
                                        tok.sourceToken.isNotBlank() && tok.translated.isNotBlank() &&
                                            tok.sourceToken.any { ch -> ch.isLetterOrDigit() }
                                    }
                                    .forEach { tok ->
                                        val spec = vibrantSpec(if (tok.found) targetTone else VibrantTone.CORAL)
                                        Surface(
                                            color = spec.soft,
                                            contentColor = spec.onSoft,
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Row(
                                                Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    tok.sourceToken,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Icon(AcademyBoldIcons.ArrowRight, null, Modifier.size(14.dp))
                                                Text(
                                                    tok.translated,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            }
                                        }
                                    }
                            }
                        }
                    }
                }
            } else if (state.input.isBlank()) {
                item(key = "samples") {
                    AnimatedEntrance(key = "samples") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                tr("Try an example", "ምሳሌ ይሞክሩ"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            vm.sampleInputs.forEachIndexed { idx, sample ->
                                val tone = sampleTones[idx % sampleTones.size]
                                val spec = vibrantSpec(tone)
                                Surface(
                                    color = spec.soft,
                                    contentColor = spec.onSoft,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) {
                                        vm.setInput(sample)
                                        vm.translate()
                                    }
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        VibrantIconBadge(
                                            icon = Icons.Default.Translate,
                                            tone = tone,
                                            size = 34.dp,
                                            filled = true
                                        )
                                        Text(
                                            sample,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (state.history.isNotEmpty()) {
                item(key = "history") {
                    AnimatedEntrance(key = "history") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                tr("Recent translations", "የቅርብ ጊዜ ትርጉሞች"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            state.history.take(6).forEach { entry ->
                                val tone = if (entry.direction == TranslationDirection.EN_TO_AM) {
                                    VibrantTone.BLUE
                                } else {
                                    VibrantTone.GREEN
                                }
                                val spec = vibrantSpec(tone)
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, spec.fill.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) {
                                        vm.restore(entry)
                                    }
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                entry.source,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                entry.translated,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = spec.strongInk,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(Icons.Default.History, null, tint = spec.fill)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguagePill(
    label: String,
    selected: Boolean,
    tone: VibrantTone,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val spec = vibrantSpec(tone)
    Surface(
        modifier = modifier
            .heightIn(min = 52.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) spec.fill else spec.soft,
        contentColor = if (selected) spec.onFill else spec.onSoft,
        border = BorderStroke(2.dp, if (selected) spec.lip else spec.fill.copy(alpha = 0.35f))
    ) {
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SwapRoundButton(
    onClick: () -> Unit,
    enabled: Boolean,
    tone: VibrantTone,
    testTag: String
) {
    val spec = vibrantSpec(tone)
    Box(
        modifier = Modifier.size(54.dp).clip(CircleShape)
            .background(if (enabled) spec.fill else MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Default.SwapHoriz,
            tr("Swap languages", "ቋንቋዎችን ቀያይር"),
            tint = if (enabled) spec.onFill else MaterialTheme.colorScheme.onSurfaceVariant
        )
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
