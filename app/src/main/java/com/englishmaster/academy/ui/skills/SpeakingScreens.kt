package com.englishmaster.academy.ui.skills

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.core.audio.SpeechCapability
import com.englishmaster.academy.core.common.Accent
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.domain.model.ChoiceQuality
import com.englishmaster.academy.domain.engine.path.WordMatchPlanner
import com.englishmaster.academy.core.common.SpeakingCategory
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.illustrations.CharacterCoachCard
import com.englishmaster.academy.ui.illustrations.CoachTone
import com.englishmaster.academy.ui.illustrations.MicPracticeButton
import com.englishmaster.academy.ui.illustrations.MicUiState
import com.englishmaster.academy.ui.illustrations.rememberIllustrationSnapshot
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.tr
import androidx.compose.ui.platform.testTag
import com.englishmaster.academy.ui.illustrations.IllustrationArt

@Composable
fun SpeakingListScreen(
    vm: SpeakingListViewModel,
    onBack: (() -> Unit)? = null,
    onOpen: (String) -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val listArt = rememberIllustrationSnapshot()

    Scaffold(
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = { AcademyTopBar(tr("Speaking & Role-Play", "ንግግር እና ሚና መጫወት"), tr("Model dialogues · branching simulator · mic practice", "ናሙና ውይይት · ተሳታፊ ውይይት · ማይክሮፎን"), onBack = onBack) }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChipSelectorRow(CefrLevel.entries, state.level, { it.shortLabel }, vm::setLevel, allLabel = tr("All levels", "ሁሉም"))
                ChipSelectorRow(SpeakingCategory.entries, state.category, { if (ui.isAmharicUi) it.titleAm else it.titleEn }, vm::setCategory, allLabel = tr("All topics", "ሁሉም"))
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "speaking_list_intro") {
                    AnimatedEntrance(key = "speaking_list_intro") {
                        CharacterCoachCard(
                            mascot = listArt.coach("ill_228_boy", "speaking_list_intro"),
                            titleEn = "Speak every day",
                            titleAm = "በየቀኑ ይናገሩ",
                            messageEn = "Pick a scene: hear the model, role-play choices, then shadow & check words in Mic practice.",
                            messageAm = "ሁኔታ ይምረጡ፦ ናሙናውን ያዳምጡ፣ ሚና ይጫወቱ፣ ከዚያ በማይክ ልምምድ ቃላትን ይፈትሹ።",
                            tone = CoachTone.ENCOURAGE,
                            compact = true
                        )
                    }
                }
                val listTones = listOf(VibrantTone.BLUE, VibrantTone.TANGERINE, VibrantTone.VIOLET, VibrantTone.GREEN)
                items(state.items.size, key = { state.items[it].id }) { scIdx ->
                    val sc = state.items[scIdx]
                    val p = state.progress[sc.id]
                    val scTone = listTones[scIdx % listTones.size]
                    AcademyCard(
                        onClick = { onOpen(sc.id) },
                        contentPadding = PaddingValues(14.dp),
                        borderColor = vibrantSpec(scTone).fill.copy(alpha = 0.30f)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                VibrantIconBadge(
                                    if (p?.completedSimulator == true) AcademyBoldIcons.Trophy else AcademyBoldIcons.Mic,
                                    scTone, size = 40.dp, filled = p?.completedDialogue == true
                                )
                                CefrChip(sc.level)
                                TonePill(
                                    if (ui.isAmharicUi) sc.category.titleAm else sc.category.titleEn,
                                    scTone
                                )
                                Spacer(Modifier.weight(1f))
                                if (p?.completedDialogue == true) InfoPill(Icons.Default.Check, tr("Dialogue", "ውይይት"), MaterialTheme.colorScheme.secondary)
                                if (p?.completedSimulator == true) Text("${p.bestSimulatorScore}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                            BilingualBlock(sc.titleEn, sc.titleAm, enStyle = MaterialTheme.typography.titleMedium, enWeight = FontWeight.ExtraBold)
                            BilingualBlock(sc.descriptionEn, sc.descriptionAm, enStyle = MaterialTheme.typography.bodySmall)
                            Text(
                                "${sc.dialogue.map { it.speaker }.distinct().joinToString(" & ")} · ${sc.dialogue.size} turns · ${sc.simulatorNodes.size} sim nodes",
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
fun SpeakingDetailScreen(
    vm: SpeakingDetailViewModel,
    onBack: () -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val sc = state.scenario
    val ui = LocalAcademyUi.current
    val speakArt = rememberIllustrationSnapshot()
    val snackbarHost = remember { SnackbarHostState() }
    var accent by remember { mutableStateOf(Accent.US) }
    var pendingMicAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) pendingMicAction?.invoke()
        pendingMicAction = null
    }
    LaunchedEffect(Unit) { vm.messages.collect { snackbarHost.showSnackbar(it) } }

    fun withMic(action: () -> Unit) {
        if (vm.hasMicPermission()) action() else {
            pendingMicAction = action
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val brand = academyBrand
    Scaffold(
        containerColor = if (state.tab == 2) brand.pageBlue else MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            AcademyTopBar(
                title = sc?.titleEn ?: tr("Speaking", "ንግግር"),
                subtitle = sc?.let { "${it.level.shortLabel} · ${it.category.titleEn}" },
                onBack = onBack,
                actions = {
                    FilterChip(selected = accent == Accent.US, onClick = { accent = Accent.US }, label = { Text("US") })
                    Spacer(Modifier.width(6.dp))
                    FilterChip(selected = accent == Accent.GB, onClick = { accent = Accent.GB }, label = { Text("GB") })
                }
            )
        }
    ) { padding ->
        if (sc == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        Column(Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = state.tab) {
                Tab(state.tab == 0, { vm.setTab(0) }, text = { Text(tr("Model dialogue", "ናሙና ውይይት")) })
                Tab(state.tab == 1, { vm.setTab(1) }, text = { Text(tr("Role-play", "ሚና መጫወት")) })
                Tab(state.tab == 2, { vm.setTab(2) }, text = { Text(tr("Mic practice", "ማይክ ልምምድ")) })
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (state.tab == 2) Modifier.background(vibrantPageBrush(VibrantTone.BLUE)) else Modifier)
                    .testTag("speaking_detail_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (state.tab) {
                    0 -> {
                        item {
                            AnimatedEntrance(key = "SpeakingScreens_177") {
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        BilingualBlock(sc.titleEn, sc.titleAm, enStyle = MaterialTheme.typography.titleMedium, enWeight = FontWeight.ExtraBold)
                                        BilingualBlock(sc.descriptionEn, sc.descriptionAm, enStyle = MaterialTheme.typography.bodySmall)
                                        Button(onClick = { vm.playFullDialogue(accent) }) {
                                            Icon(Icons.Default.PlayCircle, null); Spacer(Modifier.width(6.dp))
                                            Text(tr("Play full ${accent.name} dialogue (+XP once)", "ሙሉ ${accent.name} ውይይት አሰማ"))
                                        }
                                    }
                                }
                            }
                        }
                        itemsIndexed(sc.dialogue, key = { i, _ -> "turn_$i" }) { i, turn ->
                            val isUser = turn.speaker.equals("You", true)
                            val turnSpec = vibrantSpec(if (isUser) VibrantTone.GREEN else VibrantTone.SKY)
                            Surface(
                                color = turnSpec.soft,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, turnSpec.fill.copy(alpha = 0.18f))
                            ) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(turn.speaker, style = MaterialTheme.typography.labelMedium, color = turnSpec.onSoft, fontWeight = FontWeight.ExtraBold)
                                        BilingualBlock(turn.textEn, turn.textAm)
                                        if (turn.noteEn.isNotBlank()) Text(turn.noteEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { vm.playTurn(i, turn.textEn, accent) }) {
                                        Icon(AcademyBoldIcons.Volume, tr("Play turn", "አሰማ"), tint = turnSpec.strongInk)
                                    }
                                }
                            }
                        }
                        if (sc.usefulPhrases.isNotEmpty()) {
                            item { SectionHeader(tr("Useful expressions", "ጠቃሚ ሐረጎች"), "ጠቃሚ ሐረጎች") }
                            items(sc.usefulPhrases) { kp ->
                                Card {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(kp.en, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                            IconButton(onClick = { vm.playAssetOrText(null, kp.en) }, modifier = Modifier.size(32.dp)) { Icon(Icons.Default.VolumeUp, null, modifier = Modifier.size(18.dp)) }
                                        }
                                        if (ui.showAmharic && kp.am.isNotBlank()) Text(kp.am, style = MaterialTheme.typography.bodyMedium)
                                        if (kp.noteEn.isNotBlank()) Text(kp.noteEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        if (sc.pronunciationFocus.isNotEmpty()) {
                            item {
                                AnimatedEntrance(key = "SpeakingScreens_225") {
                                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f))) {
                                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(tr("Pronunciation focus", "የአጠራር ትኩረት"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                            sc.pronunciationFocus.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        item {
                            AnimatedEntrance(key = "SpeakingScreens_237") {
                                BilingualBlock(sc.descriptionEn, sc.descriptionAm, enStyle = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { if (state.maxPoints > 0) state.earnedPoints.toFloat() / state.maxPoints else 0f },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    tr("Choice quality: ${state.earnedPoints}/${state.maxPoints} pts", "የምርጫ ጥራት፦ ${state.earnedPoints}/${state.maxPoints} ነጥብ"),
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        items(state.history) { step ->
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = RoundedCornerShape(10.dp)) {
                                Column(Modifier.padding(10.dp)) { BilingualBlock(step.npcLineEn, step.npcLineAm, enStyle = MaterialTheme.typography.bodySmall) }
                            }
                            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(10.dp)) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(tr("You: ${step.chosenText}", "አንተ፦ ${step.chosenText}"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    QualityBadge(step.quality)
                                    BilingualBlock(step.feedbackEn, step.feedbackAm, enStyle = MaterialTheme.typography.bodySmall, amStyle = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        val node = vm.currentNode()
                        if (node != null && (!state.simulatorFinished || node.choices.isNotEmpty())) {
                            item {
                                AnimatedEntrance(key = "SpeakingScreens_263") {
                                    ElevatedCard {
                                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(tr("Partner says:", "ተጫዋች ይላል፦"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                                    BilingualBlock(node.npcLineEn, node.npcLineAm)
                                                }
                                                IconButton(onClick = { vm.playNpc(node, accent) }) { Icon(Icons.Default.VolumeUp, tr("Play partner", "አሰማ")) }
                                            }
                                            HorizontalDivider()
                                            Text(tr("Choose the most natural, polite response:", "ተፈጥሯዊ እና ትሑት መልስ ይምረጡ፦"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                            val answered = state.history.any { it.nodeId == node.id }
                                            node.choices.forEachIndexed { choiceIdx, choice ->
                                                val cTone = listOf(VibrantTone.BLUE, VibrantTone.VIOLET, VibrantTone.GREEN)[choiceIdx % 3]
                                                OutlineChunkyButton(
                                                    text = choice.textEn,
                                                    onClick = { if (!answered) vm.choose(choice) },
                                                    enabled = !answered,
                                                    tone = cTone,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (state.simulatorFinished) {
                            item {
                                AnimatedEntrance(key = "SpeakingScreens_290") {
                                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(tr("Role-play complete!", "ሚና መጫወቱ ተጠናቅቋል!"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            val pct = if (state.maxPoints > 0) state.earnedPoints * 100 / state.maxPoints else 0
                                            Text(tr("Score: $pct% · Best saved: ${state.progress?.bestSimulatorScore ?: pct}%", "ውጤት፦ $pct% · ምርጥ፦ ${state.progress?.bestSimulatorScore ?: pct}%"))
                                            ColorfulChunkyButton(
                                                text = tr("Try another path", "ሌላ መንገድ ሞክር"),
                                                onClick = vm::restartSimulator,
                                                tone = VibrantTone.VIOLET,
                                                icon = AcademyBoldIcons.Refresh,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        val target = sc.dialogue.firstOrNull { it.speaker.equals("You", true) }?.textEn
                            ?: sc.dialogue.firstOrNull()?.textEn.orEmpty()
                        val assessment = state.assessment
                        val wordTokens = if (assessment != null) {
                            WordMatchPlanner.tokenize(
                                assessment.targetText.ifBlank { target },
                                assessment.matchedWords,
                                assessment.missedWords
                            )
                        } else {
                            WordMatchPlanner.tokenize(target, emptyList(), emptyList())
                        }
                        val showcaseProgress = when {
                            state.recording -> 0.5f
                            assessment != null -> (assessment.wordMatchPercent / 100f).coerceIn(0f, 1f)
                            state.lastRecording != null -> 0.35f
                            else -> 0.15f
                        }
                        val matchPositive = (assessment?.wordMatchPercent ?: 0) >= 70

                        item(key = "speak_step1") {
                            AnimatedEntrance(key = "speak_step1") {
                                StepArrowHeader(
                                    step = 1,
                                    label = tr("SPEAKING", "ንግግር"),
                                    testTag = "speaking_step1_header"
                                )
                            }
                        }
                        item(key = "speak_headline") {
                            AnimatedEntrance(key = "speak_headline") {
                                MarkerHeadline(
                                    lead = tr("Master your", "ንግግርዎን"),
                                    highlight = tr("speaking", "ያሳጡ"),
                                    tail = tr("aloud", "በድምፅ"),
                                    tone = VibrantTone.BLUE,
                                    testTag = "speaking_marker_headline"
                                )
                            }
                        }
                        item(key = "speak_showcase") {
                            AnimatedEntrance(key = "speak_showcase") {
                                CharacterShowcaseCard(
                                    tone = VibrantTone.BLUE,
                                    character = speakArt.coach("ill_228_boy", "speaking_showcase_${sc.id}"),
                                    tokens = wordTokens,
                                    progressFraction = showcaseProgress,
                                    emphasizeIndex = if (assessment == null && wordTokens.isNotEmpty()) 0 else null,
                                    caption = when {
                                        state.recording -> tr("Recording on this device — tap the red square when you finish.", "በመቅረጽ ላይ — ሲጨርሱ ቀይ አራት ማዕዘኑን ይንኩ።")
                                        assessment != null -> tr("Heard: ${assessment.recognizedTranscript.ifBlank { "—" }}", "የተሰማው፦ ${assessment.recognizedTranscript.ifBlank { "—" }}")
                                        else -> tr("Listen to the model, tap the mic, then shadow the highlighted line.", "ናሙናውን ያዳምጡ፣ ማይኩን ይንኩ፣ ከዚያ መስመሩን ይከተሉ።")
                                    },
                                    characterSize = 152.dp,
                                    testTag = "speaking_showcase_card",
                                    actionContent = {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            WaveformRoundButton(
                                                onClick = { vm.playAssetOrText(null, target) },
                                                contentDescription = tr("Hear model", "ናሙና አዳምጥ"),
                                                tone = VibrantTone.SKY,
                                                icon = AcademyBoldIcons.Volume,
                                                size = 50.dp,
                                                testTag = "speaking_hear_model"
                                            )
                                            WaveformRoundButton(
                                                onClick = { withMic { vm.toggleRecording(target, accent) } },
                                                contentDescription = if (state.recording) tr("Stop recording", "ቅርጻ አቁም") else tr("Record myself", "ራሴን እቅረፅ"),
                                                tone = if (state.recording) VibrantTone.CORAL else VibrantTone.BLUE,
                                                icon = if (state.recording) AcademyBoldIcons.Stop else AcademyBoldIcons.Waveform,
                                                size = 72.dp,
                                                testTag = "speaking_record_toggle"
                                            )
                                            WaveformRoundButton(
                                                onClick = vm::playRecording,
                                                contentDescription = tr("Play mine", "የእኔን አሰማ"),
                                                tone = VibrantTone.VIOLET,
                                                icon = AcademyBoldIcons.Play,
                                                size = 50.dp,
                                                enabled = state.lastRecording != null && !state.recording,
                                                testTag = "speaking_play_mine"
                                            )
                                        }
                                    }
                                )
                            }
                        }
                        item(key = "speak_actions_labels") {
                            AnimatedEntrance(key = "speak_actions_labels") {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TonePill(tr("Model · ${accent.name}", "ናሙና · ${accent.name}"), VibrantTone.SKY, icon = AcademyBoldIcons.Volume)
                                    TonePill(
                                        if (state.recording) tr("Tap to stop", "ለማቆም ይንኩ") else tr("Record & compare", "ቅርጸው ያነጻጽሩ"),
                                        if (state.recording) VibrantTone.CORAL else VibrantTone.BLUE
                                    )
                                    TonePill(
                                        if (state.lastRecording != null) tr("Take saved", "ቅርጻ ዝግጁ") else tr("No take yet", "ቅርጻ የለም"),
                                        VibrantTone.VIOLET,
                                        icon = if (state.lastRecording != null) AcademyBoldIcons.Check else AcademyBoldIcons.Mic
                                    )
                                }
                            }
                        }

                        item(key = "speak_step2") {
                            AnimatedEntrance(key = "speak_step2") {
                                Spacer(Modifier.height(6.dp))
                                StepArrowHeader(
                                    step = 2,
                                    label = tr("PRONUNCIATION", "አጠራር"),
                                    testTag = "speaking_step2_header"
                                )
                            }
                        }
                        item(key = "speak_pron_headline") {
                            AnimatedEntrance(key = "speak_pron_headline") {
                                MarkerHeadline(
                                    lead = tr("Improve your", "አጠራርዎን"),
                                    highlight = tr("pronunciation", "ያሻሽሉ"),
                                    tail = tr("word by word", "ቃል በቃል"),
                                    tone = VibrantTone.GREEN,
                                    testTag = "speaking_pronunciation_headline"
                                )
                            }
                        }
                        item(key = "speak_word_check") {
                            AnimatedEntrance(key = "speak_word_check") {
                                AcademyCard(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    borderColor = vibrantSpec(VibrantTone.GREEN).fill.copy(alpha = 0.30f),
                                    shape = RoundedCornerShape(24.dp),
                                    contentPadding = PaddingValues(16.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                tr("On-device word-match check", "የስልክ የቃል ማዛመጃ ፍተሻ"),
                                                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold
                                            )
                                            Text(
                                                when (state.capability) {
                                                    SpeechCapability.ON_DEVICE_RECOGNITION -> tr("Offline recognizer detected — speak the target line to compare recognized words (not an acoustic phoneme score).", "ከመስመር ውጭ ተለይቶ የሚያነብ አገልግሎት ተገኝቷል።")
                                                    SpeechCapability.RECOGNIZER_UNVERIFIED_OFFLINE -> tr("Recognizer needs network speech service; while offline use self-recording above. No score will be invented.", "የድምፅ መለያው በይነመረብ ላይ ይመካል፤ ከመስመር ውጭ ራስህን መቅረፅን ተጠቀም።")
                                                    SpeechCapability.SELF_RECORDING_ONLY -> tr("No speech recognizer available on this device — self-recording & model comparison remain fully offline.", "በዚህ ስልክ የድምፅ መለያ የለም — ራስህን መቅረፅና ማነጻጸር ይሰራል።")
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        speakArt.coach("ill_232_lion", "pron_coach_${sc.id}")?.let { lion ->
                                            com.englishmaster.academy.ui.illustrations.IllustrationArt(
                                                lion, Modifier.size(68.dp), targetPx = 192, showHalo = false, contentDescription = null
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    ColorfulChunkyButton(
                                        text = if (state.recognizing) tr("Listening…", "እያዳመጥኩ ነው…") else tr("Check my words", "ቃላቴን ፈትሽ"),
                                        onClick = { withMic { vm.recognize(target, accent) } },
                                        enabled = !state.recognizing && state.capability != SpeechCapability.SELF_RECORDING_ONLY,
                                        loading = state.recognizing,
                                        tone = VibrantTone.GREEN,
                                        icon = AcademyBoldIcons.Waveform,
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "speaking_check_words"
                                    )
                                    if (assessment != null) {
                                        Spacer(Modifier.height(12.dp))
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                        Spacer(Modifier.height(10.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            ScoreFeedbackPill(
                                                percentLabel = WordMatchPlanner.formatPercent(assessment.wordMatchPercent),
                                                positive = matchPositive,
                                                testTag = "speaking_score_pill"
                                            )
                                            Text(
                                                tr("Word match: ${assessment.wordMatchPercent}%", "የቃል ግምገማ፦ ${assessment.wordMatchPercent}%"),
                                                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        WordMatchHighlight(tokens = wordTokens, activeTone = VibrantTone.GREEN)
                                        Spacer(Modifier.height(8.dp))
                                        if (assessment.matchedWords.isNotEmpty()) {
                                            Text(
                                                "✓ ${assessment.matchedWords.joinToString(", ")}",
                                                style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold,
                                                color = vibrantSpec(VibrantTone.GREEN).strongInk
                                            )
                                        }
                                        if (assessment.missedWords.isNotEmpty()) {
                                            Text(
                                                tr("Not heard: ", "ያልተሰሙ፦ ") + assessment.missedWords.joinToString(", "),
                                                style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold,
                                                color = vibrantSpec(VibrantTone.CORAL).strongInk
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            assessment.notice,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        Spacer(Modifier.height(10.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            TonePill(tr("Heard word", "የተሰማ"), VibrantTone.GREEN)
                                            TonePill(tr("Retry word", "ድገም"), VibrantTone.CORAL)
                                            TonePill(tr("Not checked", "አልተፈተሸም"), VibrantTone.BLUE)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun QualityBadge(q: ChoiceQuality) {
    val (tint, icon) = when (q) {
        ChoiceQuality.BEST -> MaterialTheme.colorScheme.secondary to Icons.Default.CheckCircle
        ChoiceQuality.ACCEPTABLE -> MaterialTheme.colorScheme.primary to Icons.Default.ThumbUp
        ChoiceQuality.POOR -> MaterialTheme.colorScheme.error to Icons.Default.Warning
    }
    InfoPill(icon, q.name.lowercase().replaceFirstChar { it.uppercase() }, tint)
}
