package com.englishmaster.academy.ui.skills

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.ListeningGenre
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.illustrations.MiniAudioTransport
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.tr
import com.englishmaster.academy.ui.util.formatClock

@Composable
fun ListeningListScreen(
    vm: ListeningListViewModel,
    onBack: (() -> Unit)? = null,
    onOpen: (String) -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current

    Scaffold(
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = { AcademyTopBar(tr("Listening Studio", "የማዳመጥ ስቱዲዮ"), tr("Bundled US & GB audio · fully offline", "US እና GB ድምፆች · ሙሉ በሙሉ ከመስመር ውጭ"), onBack = onBack) }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChipSelectorRow(CefrLevel.entries, state.level, { it.shortLabel }, vm::setLevel, allLabel = tr("All levels", "ሁሉም"))
                ChipSelectorRow(ListeningGenre.entries, state.genre, { it.titleEn }, vm::setGenre, allLabel = tr("All genres", "ሁሉም"))
                ChipSelectorRow(listOf("US", "GB"), state.accent, { it }, vm::setAccent, allLabel = tr("Both accents", "ሁለቱም"))
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.items.isEmpty() && !state.loading) {
                    item { EmptyStateCard(tr("No tracks match", "ድምፅ አልተገኘም"), tr("Clear genre/accent filters to see all tracks.", "ማጣሪያዎችን ያጽዱ።"), icon = Icons.Default.Headphones) }
                }
                items(state.items, key = { it.id }) { l ->
                    val p = state.progress[l.id]
                    ElevatedCard(onClick = { onOpen(l.id) }) {
                        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.GraphicEq, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    CefrChip(l.level)
                                    Text("${l.accent} · ${l.genre.titleEn}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Text(l.titleEn, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    buildString {
                                        append("${formatClock(l.durationSeconds)} · ${l.questionIds.size} Qs · ${l.transcript.map { it.speaker }.distinct().size} speaker(s)")
                                        if (p != null && p.playCount > 0) append(" · Played ${p.playCount}×")
                                    },
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (p?.completed == true) Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.secondary)
                            else Icon(Icons.Default.ChevronRight, null)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ListeningDetailScreen(
    vm: ListeningDetailViewModel,
    onBack: () -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val pb by vm.playback.collectAsStateWithLifecycle()
    val l = state.track
    val ui = LocalAcademyUi.current
    val snackbarHost = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbarHost.showSnackbar(it) } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            AcademyTopBar(
                title = l?.titleEn ?: tr("Listening", "ማዳመጥ"),
                subtitle = l?.let { "${it.level.shortLabel} · ${it.accent} accent · ${formatClock(it.durationSeconds)}" },
                onBack = onBack
            )
        },
        bottomBar = {
            if (l != null && state.outcome == null && state.questions.isNotEmpty()) {
                Surface(tonalElevation = 3.dp) {
                    Button(
                        onClick = vm::submit,
                        enabled = state.answers.size == state.questions.size,
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(14.dp)
                    ) { Text(tr("Complete listening (${state.answers.size}/${state.questions.size})", "ማዳመጡን ጨርስ (${state.answers.size}/${state.questions.size})")) }
                }
            }
        }
    ) { padding ->
        if (l == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        val out = state.outcome
        if (out != null) {
            Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp)) {
                QuizResultCard(
                    title = tr("Listening complete!", "ማዳመጡ ተጠናቅቋል!"),
                    correct = state.questions.count { it.isCorrect(state.answers[it.id]) },
                    total = state.questions.size, xpEarned = out.xpEarned,
                    extraLines = listOf(tr("Score ${out.scorePercent}% · Dictation: ${if (state.dictationChecked && vm.dictationMatches()) "completed ✓ (+5 XP)" else "optional"}", "ውጤት ${out.scorePercent}%")),
                    onPrimary = onBack
                )
            }
            return@Scaffold
        }

        val isThisTrack = pb.sourceKey == "asset:${l.audioPath}"
        val duration = if (isThisTrack && pb.durationMs > 0) pb.durationMs else l.durationSeconds * 1000
        val pos = if (isThisTrack) pb.positionMs.coerceAtMost(duration) else (state.progress?.lastPositionMs?.toInt() ?: 0).coerceAtMost(duration)

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                AnimatedEntrance(key = "ListeningScreens_154") {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(l.titleEn, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                InfoPill(Icons.Default.RecordVoiceOver, "${l.accent}", tint = MaterialTheme.colorScheme.primary)
                            }
                            val transportState = if (isThisTrack) pb else pb.copy(
                                sourceKey = "asset:${l.audioPath}", isPlaying = false,
                                positionMs = pos, durationMs = duration, speed = 1.0f
                            )
                            MiniAudioTransport(
                                playback = transportState,
                                onPlayPause = vm::playPause,
                                onSeek = vm::seek,
                                onSkipBy = vm::skipBy,
                                onCycleSpeed = { vm.cycleSpeed() },
                                speedLabel = "${if (isThisTrack) pb.speed else 1.0f}× speed"
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                FilterChip(
                                    selected = state.loopPointA != null,
                                    onClick = {
                                        when {
                                            state.loopPointA == null -> vm.setLoopA()
                                            state.loopPointB == null -> vm.setLoopB()
                                            else -> vm.clearLoop()
                                        }
                                    },
                                    label = {
                                        Text(
                                            when {
                                                state.loopPointA == null -> "A–B Loop"
                                                state.loopPointB == null -> "Set B (${state.loopPointA!! / 1000}s)"
                                                else -> "Looping ${state.loopPointA!! / 1000}–${state.loopPointB!! / 1000}s ✕"
                                            }
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Default.Repeat, null, Modifier.size(16.dp)) }
                                )
                                TextButton(onClick = vm::toggleTranscript) {
                                    Text(if (state.showTranscript) tr("Hide transcript", "ግላጭ ሰውር") else tr("Transcript", "ግላጭ"))
                                }
                            }
                        }
                    }
                }
            }

            if (state.showTranscript) {
                item { SectionHeader(tr("Synced transcript (tap a line to jump)", "ግላጭ (ለመዝለል ይንኩ)"), "ግላጭ") }
                itemsIndexed(l.transcript, key = { i, _ -> "line_$i" }) { i, line ->
                    val active = i == state.activeLineIndex && isThisTrack
                    Surface(
                        color = if (active) academyBrand.pastelBlue else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        contentColor = if (active) academyBrand.onPastelBlue else MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = if (active) androidx.compose.foundation.BorderStroke(1.2.dp, academyBrand.onPastelBlue.copy(alpha = 0.4f)) else null,
                        onClick = { vm.seekToLine(line) }
                    ) {
                        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(formatClock(line.startSeconds), style = MaterialTheme.typography.labelSmall, color = if (active) academyBrand.onPastelBlue else MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${line.speaker}: ${line.text}", style = MaterialTheme.typography.bodyMedium, fontWeight = if (active) FontWeight.SemiBold else null)
                            }
                        }
                    }
                }
            }

            if (l.glossary.isNotEmpty()) {
                item { SectionHeader(tr("Listening glossary", "የማዳመጥ ቃላት"), "የማዳመጥ ቃላት") }
                item {
                    AnimatedEntrance(key = "ListeningScreens_225") {
                        Card {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                l.glossary.forEach { g ->
                                    BilingualBlock(g.en, g.am, enStyle = MaterialTheme.typography.bodyMedium, enWeight = FontWeight.SemiBold)
                                    if (g.noteEn.isNotBlank()) Text(g.noteEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            if (l.dictationText.isNotBlank()) {
                item { SectionHeader(tr("Dictation challenge (+5 bonus XP)", "ዲክቴሽን ተፈታኝ (+5 ተጨማሪ XP)"), "ዲክቴሽን") }
                item {
                    AnimatedEntrance(key = "ListeningScreens_239") {
                        Card {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(tr("Listen to the target line and type exactly what you hear.", "ዒላማውን መስመር አዳምጥ እና የሰማኸውን ልክ ጻፍ።"), style = MaterialTheme.typography.bodySmall)
                                OutlinedButton(onClick = vm::playDictation) {
                                    Icon(Icons.Default.PlayCircle, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Play dictation line", "የዲክቴሽኑን መስመር አሰማ"))
                                }
                                OutlinedTextField(
                                    value = state.dictationInput, onValueChange = vm::setDictation,
                                    modifier = Modifier.fillMaxWidth(), minLines = 2,
                                    label = { Text(tr("Type what you hear…", "የሰማኸውን ጻፍ…")) },
                                    isError = state.dictationChecked && !vm.dictationMatches()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = vm::checkDictation, enabled = state.dictationInput.isNotBlank()) { Text(tr("Check dictation", "ፈትሽ")) }
                                }
                                if (state.dictationChecked) {
                                    val ok = vm.dictationMatches()
                                    Text(
                                        if (ok) "✓ Exact match!" else tr("Compare with: ${l.dictationText}", "ከዚህ ጋር አነጻጽር፦ ${l.dictationText}"),
                                        color = if (ok) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { SectionHeader(tr("Comprehension questions", "የማስተዋል ጥያቄዎች"), "የማስተዋል ጥያቄዎች") }
            items(state.questions.size, key = { state.questions[it].id }) { i ->
                val q = state.questions[i]
                QuestionCard(
                    question = q, index = i, total = state.questions.size,
                    selectedAnswer = state.answers[q.id],
                    onAnswer = { ans -> vm.answer(q, ans) },
                    revealFeedback = true
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
