package com.englishmaster.academy.ui.skills

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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

@Composable
fun SpeakingListScreen(
    vm: SpeakingListViewModel,
    onBack: (() -> Unit)? = null,
    onOpen: (String) -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current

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
                items(state.items, key = { it.id }) { sc ->
                    val p = state.progress[sc.id]
                    ElevatedCard(onClick = { onOpen(sc.id) }) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                CefrChip(sc.level)
                                Text(if (ui.isAmharicUi) sc.category.titleAm else sc.category.titleEn, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.weight(1f))
                                if (p?.completedDialogue == true) InfoPill(Icons.Default.Check, tr("Dialogue", "ውይይት"), MaterialTheme.colorScheme.secondary)
                                if (p?.completedSimulator == true) Text("${p.bestSimulatorScore}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                            BilingualBlock(sc.titleEn, sc.titleAm, enStyle = MaterialTheme.typography.titleMedium, enWeight = FontWeight.Bold)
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

    Scaffold(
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
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (state.tab) {
                    0 -> {
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    BilingualBlock(sc.titleEn, sc.titleAm, enStyle = MaterialTheme.typography.titleMedium, enWeight = FontWeight.Bold)
                                    BilingualBlock(sc.descriptionEn, sc.descriptionAm, enStyle = MaterialTheme.typography.bodySmall)
                                    Button(onClick = { vm.playFullDialogue(accent) }) {
                                        Icon(Icons.Default.PlayCircle, null); Spacer(Modifier.width(6.dp))
                                        Text(tr("Play full ${accent.name} dialogue (+XP once)", "ሙሉ ${accent.name} ውይይት አሰማ"))
                                    }
                                }
                            }
                        }
                        itemsIndexed(sc.dialogue, key = { i, _ -> "turn_$i" }) { i, turn ->
                            val isUser = turn.speaker.equals("You", true)
                            Surface(
                                color = if (isUser) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(turn.speaker, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                        BilingualBlock(turn.textEn, turn.textAm)
                                        if (turn.noteEn.isNotBlank()) Text(turn.noteEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { vm.playTurn(i, turn.textEn, accent) }) {
                                        Icon(Icons.Default.VolumeUp, tr("Play turn", "አሰማ"), tint = MaterialTheme.colorScheme.primary)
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
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f))) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(tr("Pronunciation focus", "የአጠራር ትኩረት"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        sc.pronunciationFocus.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        item {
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
                                        node.choices.forEach { choice ->
                                            OutlinedCard(
                                                onClick = { if (!answered) vm.choose(choice) },
                                                enabled = !answered
                                            ) {
                                                Text(choice.textEn, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (state.simulatorFinished) {
                            item {
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(tr("Role-play complete!", "ሚና መጫወቱ ተጠናቅቋል!"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        val pct = if (state.maxPoints > 0) state.earnedPoints * 100 / state.maxPoints else 0
                                        Text(tr("Score: $pct% · Best saved: ${state.progress?.bestSimulatorScore ?: pct}%", "ውጤት፦ $pct% · ምርጥ፦ ${state.progress?.bestSimulatorScore ?: pct}%"))
                                        Button(onClick = vm::restartSimulator) {
                                            Icon(Icons.Default.Refresh, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Try another path", "ሌላ መንገድ ሞክር"))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        val target = sc.dialogue.firstOrNull { it.speaker.equals("You", true) }?.textEn ?: sc.dialogue.firstOrNull()?.textEn.orEmpty()
                        item {
                            CharacterCoachCard(
                                mascot = speakArt.mascot("speaking_${sc.id}"),
                                titleEn = "Shadow, record, compare",
                                titleAm = "ከተለው፣ ቅረፅ፣ አነጻጽር",
                                messageEn = "Listen once, speak along with the model, then record yourself. Word-match uses only your device's recognizer — never a guessed score.",
                                messageAm = "ናሙናውን ያዳምጡ፣ አብረው ይንገሩ፣ ከዚያ ራስዎን ይቅረጹ። የቃል ግምገማው በስልክዎ መለያ ብቻ ይሠራል።",
                                tone = CoachTone.ENCOURAGE,
                                compact = true
                            )
                        }
                        item {
                            Text(tr("Shadow line", "የመከተል ዓረፍተ ነገር"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text(target, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            FilledTonalButton(onClick = { vm.playAssetOrText(null, target) }) {
                                Icon(Icons.Default.VolumeUp, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Hear model", "ናሙና አዳምጥ"))
                            }
                        }
                        item {
                            Card {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(tr("Self-record & compare", "ራስህን ቅረፅና አነጻጽር"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    MicPracticeButton(
                                        state = if (state.recording) MicUiState.RECORDING else MicUiState.SELF_RECORD_ONLY,
                                        onClick = { withMic { vm.toggleRecording(target, accent) } },
                                        labelEn = if (state.recording) "Stop" else "Record",
                                        labelAm = if (state.recording) "አቁም" else "ቅረፅ",
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "speaking_record_toggle"
                                    )
                                    OutlinedButton(
                                        onClick = vm::playRecording,
                                        enabled = state.lastRecording != null && !state.recording,
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Play mine", "የእኔን አሰማ"))
                                    }
                                    if (state.recording) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = academyBrand.dangerContainer,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                tr("● Recording on this device — tap Stop when you finish the line.", "● በመቅረጽ ላይ — መስመሩን ሲጨርሱ Stop ይንኩ።"),
                                                modifier = Modifier.padding(10.dp),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = academyBrand.onDangerContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            Card {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(tr("On-device word-match check", "የስልክ የቃል ማዛመጃ ፍተሻ"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        when (state.capability) {
                                            SpeechCapability.ON_DEVICE_RECOGNITION -> tr("Offline recognizer detected — speak the target line to compare recognized words (not an acoustic phoneme score).", "ከመስመር ውጭ ተለይቶ የሚያነብ አገልግሎት ተገኝቷል።")
                                            SpeechCapability.RECOGNIZER_UNVERIFIED_OFFLINE -> tr("Recognizer needs network speech service; while offline use self-recording above. No score will be invented.", "የድምፅ መለያው በይነመረብ ላይ ይመካል፤ ከመስመር ውጭ ራስህን መቅረፅን ተጠቀም።")
                                            SpeechCapability.SELF_RECORDING_ONLY -> tr("No speech recognizer available on this device — self-recording & model comparison remain fully offline.", "በዚህ ስልክ የድምፅ መለያ የለም — ራስህን መቅረፅና ማነጻጸር ይሰራል።")
                                        },
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = { withMic { vm.recognize(target, accent) } },
                                        enabled = !state.recognizing && state.capability != SpeechCapability.SELF_RECORDING_ONLY
                                    ) {
                                        Icon(Icons.Default.Hearing, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                                        Text(if (state.recognizing) tr("Listening…", "እያዳመጥኩ ነው…") else tr("Check my words", "ቃላቴን ፈትሽ"))
                                    }
                                    state.assessment?.let { a ->
                                        HorizontalDivider()
                                        Text(tr("Word match: ${a.wordMatchPercent}%", "የቃል ግምገማ፦ ${a.wordMatchPercent}%"), fontWeight = FontWeight.Bold)
                                        Text(tr("Heard: ${a.recognizedTranscript}", "የተሰማው፦ ${a.recognizedTranscript}"), style = MaterialTheme.typography.bodySmall)
                                        if (a.matchedWords.isNotEmpty()) Text("✓ ${a.matchedWords.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = academyBrand.success)
                                        if (a.missedWords.isNotEmpty()) Text(tr("Not heard: ", "ያልተሰሙ፦ ") + a.missedWords.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = academyBrand.danger)
                                        Text(a.notice, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
