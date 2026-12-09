package com.englishmaster.academy.ui.assistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.domain.engine.translator.TranslationConfidence
import com.englishmaster.academy.domain.engine.translator.TranslationDirection
import com.englishmaster.academy.domain.engine.tutor.MasterTutorEngine
import com.englishmaster.academy.domain.model.TutorRef
import com.englishmaster.academy.ui.components.*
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
        delay(350)
        vm.translate()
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
                        text = tr("Clear", "አጽዳ"),
                        onClick = vm::clear,
                        tone = VibrantTone.VIOLET,
                        modifier = Modifier.weight(1f),
                        enabled = state.input.isNotBlank(),
                        icon = Icons.Default.Clear,
                        testTag = "translator_clear"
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

private val TUTOR_PROMPT_TONES = listOf(
    VibrantTone.VIOLET, VibrantTone.BLUE, VibrantTone.TANGERINE, VibrantTone.CORAL, VibrantTone.SKY, VibrantTone.GREEN
)
private val TUTOR_PROMPT_ICONS = listOf(
    Icons.Default.FactCheck, Icons.Default.Lightbulb, Icons.Default.School,
    Icons.Default.EditNote, Icons.Default.CompareArrows, Icons.Default.Insights
)
private val TUTOR_NUMBERED_RE = Regex("^\\d+\\.\\s+")
private val TUTOR_DIRECTION_RE = Regex("^(English|Amharic) → (Amharic|English)$")

@Composable
private fun tutorToneFor(intent: String): VibrantTone = when (intent) {
    "GREETING" -> VibrantTone.GREEN
    "CAPABILITIES_HELP" -> VibrantTone.BLUE
    "DEFINE_WORD" -> VibrantTone.SKY
    "TRANSLATE" -> VibrantTone.VIOLET
    "GRAMMAR_QUESTION" -> VibrantTone.TANGERINE
    "CORRECT_SENTENCE" -> VibrantTone.CORAL
    "EXAMPLE_SENTENCES" -> VibrantTone.SUNNY
    "COMPARE_WORDS_OR_TOPICS" -> VibrantTone.VIOLET
    "COMMON_MISTAKE" -> VibrantTone.CORAL
    "STUDY_RECOMMENDATION" -> VibrantTone.GREEN
    "GUIDED_CONVERSATION" -> VibrantTone.SKY
    "QUIZ_ME", "QUIZ_ANSWER" -> VibrantTone.VIOLET
    "OUT_OF_SCOPE_GENERATIVE" -> VibrantTone.SUNNY
    else -> VibrantTone.BLUE
}

@Composable
private fun tutorLabelFor(intent: String): String = when (intent) {
    "GREETING" -> tr("Greeting", "ሰላምታ")
    "CAPABILITIES_HELP" -> tr("What I can do", "ምን ማድረግ እችላለሁ")
    "DEFINE_WORD" -> tr("Dictionary", "መዝገበ ቃላት")
    "TRANSLATE" -> tr("Translation", "ትርጉም")
    "GRAMMAR_QUESTION" -> tr("Grammar", "ሰዋሰው")
    "CORRECT_SENTENCE" -> tr("Writing check", "የጽሑፍ ማረጋገጫ")
    "EXAMPLE_SENTENCES" -> tr("Examples", "ምሳሌዎች")
    "COMPARE_WORDS_OR_TOPICS" -> tr("Compare", "ንጽጽር")
    "COMMON_MISTAKE" -> tr("Common mistakes", "የተለመዱ ስህተቶች")
    "STUDY_RECOMMENDATION" -> tr("Study plan", "የትምህርት እቅድ")
    "GUIDED_CONVERSATION" -> tr("Conversation", "ውይይት")
    "QUIZ_ME" -> tr("Quiz", "ጥያቄ")
    "QUIZ_ANSWER" -> tr("Quiz answer", "የጥያቄ መልስ")
    "OUT_OF_SCOPE_GENERATIVE" -> tr("Offline limits", "የኦፍላይን ገደብ")
    else -> tr("Search", "ፍለጋ")
}

private fun tutorRefIcon(type: String): ImageVector = when (type) {
    "WORD" -> Icons.Default.MenuBook
    "GRAMMAR" -> Icons.Default.School
    "TRANSLATOR" -> Icons.Default.Translate
    "WRITING" -> Icons.Default.EditNote
    "SRS" -> Icons.Default.Style
    "PRACTICE" -> Icons.Default.FactCheck
    "LESSON" -> Icons.Default.AutoStories
    "PLANNER" -> Icons.Default.Schedule
    "SPEAKING" -> Icons.Default.RecordVoiceOver
    "PHRASE" -> Icons.Default.ChatBubbleOutline
    else -> Icons.Default.OpenInNew
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TutorScreen(
    vm: TutorViewModel,
    onBack: (() -> Unit)? = null,
    onOpenRef: (TutorRef) -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var confirmClear by remember { mutableStateOf(false) }
    val blue = vibrantSpec(VibrantTone.BLUE)
    LaunchedEffect(state.messages.size, state.thinking) {
        val total = listState.layoutInfo.totalItemsCount
        if (state.messages.isNotEmpty() && total > 0) listState.animateScrollToItem(total - 1)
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
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = {
            AcademyTopBar(
                title = "MASTER Tutor",
                subtitle = tr("Offline rule-based English coach", "ከመስመር ውጭ የሚሰራ የእንግሊዝኛ አማካሪ"),
                onBack = onBack,
                actions = {
                    IconButton(onClick = { confirmClear = true }) {
                        Icon(Icons.Default.DeleteSweep, tr("Clear chat", "ውይይት አጽዳ"))
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp, color = MaterialTheme.colorScheme.surface) {
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = state.input,
                        onValueChange = vm::setInput,
                        modifier = Modifier.weight(1f).testTag("tutor_input"),
                        placeholder = {
                            Text(tr("Ask grammar, vocab, correction, study plan…", "ሰዋሰው፣ ቃላት፣ ማሻሻያ… ጠይቅ"))
                        },
                        maxLines = 4,
                        enabled = state.ready,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = blue.fill,
                            unfocusedBorderColor = blue.fill.copy(alpha = 0.45f),
                            focusedContainerColor = blue.soft.copy(alpha = 0.5f),
                            unfocusedContainerColor = blue.soft.copy(alpha = 0.3f)
                        )
                    )
                    val canSend = state.ready && state.input.isNotBlank() && !state.thinking
                    Box(
                        modifier = Modifier.size(54.dp).clip(CircleShape)
                            .background(if (canSend) blue.fill else MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable(enabled = canSend, role = Role.Button, onClick = vm::submit)
                            .testTag("tutor_send"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.thinking) {
                            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = blue.fill)
                        } else {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                tr("Send", "ላክ"),
                                tint = if (canSend) blue.onFill else MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
        val lastQuizId = state.messages.lastOrNull { it.intent == "QUIZ_ME" }?.id
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding).testTag("tutor_root"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "coach_header") {
                AnimatedEntrance(key = "coach_header") {
                    TutorCoachHeader(name = state.learnerName, level = state.level)
                }
            }
            items(state.messages, key = { it.id }) { msg ->
                AnimatedEntrance(key = msg.id) {
                    if (msg.role == "user") {
                        TutorUserBubble(msg.content)
                    } else {
                        TutorReplyCard(
                            msg = msg,
                            quizLive = state.quizActive && msg.id == lastQuizId,
                            onSend = { vm.send(it) },
                            onOpenRef = onOpenRef
                        )
                    }
                }
            }
            if (state.thinking) {
                item(key = "thinking") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VibrantIconBadge(icon = Icons.Default.School, tone = VibrantTone.BLUE, size = 30.dp, filled = true)
                        Text(
                            tr(
                                "MASTER Tutor is checking the offline dictionary & grammar rules…",
                                "የአካባቢ መዝገበ ቃላትና ህጎችን በማረጋገጥ ላይ…"
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (state.messages.none { it.role == "user" }) {
                item(key = "start_prompts") {
                    AnimatedEntrance(key = "start_prompts") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                tr("Start here", "ከዚህ ይጀምሩ"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            vm.quickPrompts.forEachIndexed { i, prompt ->
                                val tone = TUTOR_PROMPT_TONES[i % TUTOR_PROMPT_TONES.size]
                                val spec = vibrantSpec(tone)
                                Surface(
                                    color = spec.soft,
                                    contentColor = spec.onSoft,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth().clickable(enabled = !state.thinking, role = Role.Button) {
                                        vm.send(prompt)
                                    }
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        VibrantIconBadge(
                                            icon = TUTOR_PROMPT_ICONS[i % TUTOR_PROMPT_ICONS.size],
                                            tone = tone,
                                            size = 34.dp,
                                            filled = true
                                        )
                                        Text(
                                            prompt,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(AcademyBoldIcons.ArrowRight, null, Modifier.size(18.dp))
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
private fun TutorCoachHeader(name: String, level: CefrLevel?) {
    val spec = vibrantSpec(VibrantTone.BLUE)
    Surface(
        color = spec.soft,
        contentColor = spec.onSoft,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.5.dp, spec.fill.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            VibrantIconBadge(icon = Icons.Default.School, tone = VibrantTone.BLUE, size = 52.dp, filled = true)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("MASTER AI Tutor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                Text(MasterTutorEngine.DISCLAIMER_SHORT, style = MaterialTheme.typography.bodySmall)
                if (name.isNotBlank()) {
                    Text(
                        tr("Coaching $name", "${name}ን ያማክራል") + (level?.let { " · ${it.shortLabel}" } ?: ""),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun TutorUserBubble(text: String) {
    val spec = vibrantSpec(VibrantTone.BLUE)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(
            color = spec.fill,
            contentColor = spec.onFill,
            shape = RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp),
            modifier = Modifier.fillMaxWidth(0.86f)
        ) {
            Text(
                text,
                Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TutorReplyCard(
    msg: TutorUiMessage,
    quizLive: Boolean,
    onSend: (String) -> Unit,
    onOpenRef: (TutorRef) -> Unit
) {
    val tone = tutorToneFor(msg.intent)
    val spec = vibrantSpec(tone)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VibrantIconBadge(icon = Icons.Default.School, tone = tone, size = 30.dp, filled = true)
            Text("MASTER Tutor", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
            TonePill(text = tutorLabelFor(msg.intent), tone = tone)
        }
        AcademyCard(borderColor = spec.fill.copy(alpha = 0.4f)) {
            SelectionContainer {
                TutorRichText(msg.content, tone, quizLive, onSend)
            }
        }
        if (msg.refs.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                msg.refs.forEach { ref -> TutorRefChip(ref, onOpenRef) }
            }
        }
        if (msg.followUps.isNotEmpty()) {
            val followSpec = vibrantSpec(VibrantTone.VIOLET)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    tr("Try next", "ቀጥሎ ይሞክሩ"),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                msg.followUps.forEach { follow ->
                    Surface(
                        color = followSpec.soft,
                        contentColor = followSpec.onSoft,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) { onSend(follow) }
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                follow,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(AcademyBoldIcons.ArrowRight, null, Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TutorRefChip(ref: TutorRef, onOpen: (TutorRef) -> Unit) {
    val tone = when (ref.type) {
        "WORD" -> VibrantTone.SKY
        "GRAMMAR" -> VibrantTone.TANGERINE
        "TRANSLATOR" -> VibrantTone.VIOLET
        "WRITING" -> VibrantTone.CORAL
        "SRS" -> VibrantTone.GREEN
        "LESSON" -> VibrantTone.SUNNY
        else -> VibrantTone.BLUE
    }
    val spec = vibrantSpec(tone)
    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, spec.fill.copy(alpha = 0.5f)),
        modifier = Modifier.clickable(role = Role.Button) { onOpen(ref) }
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(tutorRefIcon(ref.type), null, tint = spec.fill, modifier = Modifier.size(18.dp))
            Text(
                ref.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 220.dp)
            )
        }
    }
}

/**
 * Renders the tutor's plain-text answer as structured blocks: headings, bullets, numbered steps, wrong → right
 * pairs, clickable quiz options and a highlighted revision / translation line.
 */
@Composable
private fun TutorRichText(
    text: String,
    tone: VibrantTone,
    quizLive: Boolean,
    onSend: (String) -> Unit
) {
    val spec = vibrantSpec(tone)
    val good = vibrantSpec(VibrantTone.GREEN)
    val bad = vibrantSpec(VibrantTone.CORAL)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        var bigNext = false
        text.lines().forEach { raw ->
            val line = raw.trim()
            when {
                line.isEmpty() -> Spacer(Modifier.height(6.dp))
                line.all { it == '—' } -> HorizontalDivider(
                    Modifier.padding(vertical = 4.dp),
                    color = spec.fill.copy(alpha = 0.3f)
                )
                line.startsWith("•") || line.startsWith("- ") -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier.padding(top = 7.dp).size(6.dp).clip(CircleShape).background(spec.fill)
                    )
                    Text(
                        line.removePrefix("•").removePrefix("- ").trim(),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                }
                TUTOR_NUMBERED_RE.containsMatchIn(line) -> Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        Modifier.size(22.dp).clip(CircleShape).background(spec.soft),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            line.substringBefore('.'),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = spec.onSoft
                        )
                    }
                    Text(
                        line.substringAfter('.').trim(),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                }
                line.length > 2 && line[1] == ')' && line[0] in 'A'..'C' -> {
                    val letter = line.take(1)
                    val body = line.drop(2).trim()
                    Surface(
                        color = if (quizLive) spec.soft else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        contentColor = if (quizLive) spec.onSoft else MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().then(
                            if (quizLive) Modifier.clickable(role = Role.Button) { onSend(letter) } else Modifier
                        )
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                Modifier.size(26.dp).clip(CircleShape).background(
                                    if (quizLive) spec.fill else MaterialTheme.colorScheme.outlineVariant
                                ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    letter,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (quizLive) spec.onFill else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                body,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                line.startsWith("✓") -> Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(24.dp).clip(CircleShape).background(good.fill), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Check, null, tint = good.onFill, modifier = Modifier.size(16.dp))
                    }
                    Text(
                        line.removePrefix("✓").trim(),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = good.strongInk,
                        modifier = Modifier.weight(1f)
                    )
                }
                line.contains("✗") && line.contains("→") -> {
                    val before = line.substringBefore("✗").trim()
                    val rest = line.substringAfter("✗")
                    val wrong = rest.substringBefore("→").trim()
                    val right = rest.substringAfter("→").trim().removePrefix("✓").trim()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (before.isNotEmpty()) {
                            Text(
                                before,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = spec.strongInk
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                            Text("✗", color = bad.fill, fontWeight = FontWeight.ExtraBold)
                            Text(
                                wrong,
                                style = MaterialTheme.typography.bodyMedium,
                                color = bad.strongInk,
                                textDecoration = TextDecoration.LineThrough,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                            Text("✓", color = good.fill, fontWeight = FontWeight.ExtraBold)
                            Text(
                                right,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = good.strongInk,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                line.contains("→") && line.startsWith("'") -> Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        line.substringBefore("→").trim(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = bad.strongInk,
                        textDecoration = TextDecoration.LineThrough,
                        modifier = Modifier.weight(1f)
                    )
                    Text("→", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        line.substringAfter("→").trim(),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = good.strongInk,
                        modifier = Modifier.weight(1f)
                    )
                }
                bigNext -> {
                    Text(
                        line,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = spec.strongInk
                    )
                    bigNext = false
                }
                line.endsWith(":") && line.length <= 60 -> Text(
                    line,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = spec.strongInk
                )
                line.contains(" • ") && line.length <= 70 && !line.endsWith(".") -> Text(
                    line,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                else -> Text(line, style = MaterialTheme.typography.bodyMedium)
            }
            if (line == "Suggested revision:" || TUTOR_DIRECTION_RE.matches(line)) bigNext = true
        }
    }
}
