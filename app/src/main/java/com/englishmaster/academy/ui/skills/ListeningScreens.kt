package com.englishmaster.academy.ui.skills

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.ListeningGenre
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.illustrations.MiniAudioTransport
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
    val filtersActive = state.level != null || state.genre != null || state.accent != null
    val activeTone = state.level?.let { levelTone(it) } ?: VibrantTone.TANGERINE

    Scaffold(
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = { AcademyTopBar(tr("Listening Studio", "የማዳመጥ ስቱዲዮ"), tr("Bundled US & GB audio · fully offline", "US እና GB ድምፆች · ሙሉ በሙሉ ከመስመር ውጭ"), onBack = onBack) }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!filtersActive) {
                    MarkerHeadline(
                        lead = tr("Listen", "አዳምጥ"),
                        highlight = tr("real accents", "ትክክለኛ አነጋገር"),
                        tail = tr("fully offline", "ከመስመር ውጭ"),
                        tone = activeTone,
                        fontSize = 24.sp,
                        testTag = "listening_headline"
                    )
                }
                ChipSelectorRow(CefrLevel.entries, state.level, { it.shortLabel }, vm::setLevel, allLabel = tr("All levels", "ሁሉም"))
                ChipSelectorRow(ListeningGenre.entries, state.genre, { it.titleEn }, vm::setGenre, allLabel = tr("All genres", "ሁሉም"))
                ChipSelectorRow(listOf("US", "GB"), state.accent, { it }, vm::setAccent, allLabel = tr("Both accents", "ሁለቱም"))
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.items.isEmpty() && !state.loading) {
                    item {
                        AnimatedEntrance(key = "listening_empty") {
                            EmptyStateCard(tr("No tracks match", "ድምፅ አልተገኘም"), tr("Clear genre/accent filters to see all tracks.", "ማጣሪያዎችን ያጽዱ።"), icon = Icons.Default.Headphones)
                        }
                    }
                }
                items(state.items, key = { it.id }) { l ->
                    val p = state.progress[l.id]
                    val tone = levelTone(l.level)
                    val spec = vibrantSpec(tone)
                    AnimatedEntrance(key = l.id) {
                        Card(
                            onClick = { onOpen(l.id) },
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.5.dp, spec.fill.copy(alpha = 0.35f))
                        ) {
                            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                VibrantIconBadge(icon = listeningGenreIcon(l.genre), tone = tone, size = 48.dp)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        TonePill(text = l.level.shortLabel, tone = tone, filled = true)
                                        Text(
                                            "${l.accent} · ${l.genre.titleEn}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = spec.strongInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(l.titleEn, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                    Text(
                                        buildString {
                                            append("${formatClock(l.durationSeconds)} · ${l.questionIds.size} Qs · ${l.transcript.map { it.speaker }.distinct().size} speaker(s)")
                                            if (p != null && p.playCount > 0) append(" · Played ${p.playCount}×")
                                        },
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (p?.completed == true) Icon(Icons.Default.CheckCircle, null, tint = vibrantSpec(VibrantTone.GREEN).fill)
                                else Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Genre glyph for a listening track. */
private fun listeningGenreIcon(genre: ListeningGenre): ImageVector = when (genre) {
    ListeningGenre.SHORT_CONVERSATION, ListeningGenre.LONG_CONVERSATION -> Icons.Default.People
    ListeningGenre.STORY -> Icons.Default.AutoStories
    ListeningGenre.NEWS -> Icons.Default.Source
    ListeningGenre.ANNOUNCEMENT -> Icons.Default.RecordVoiceOver
    ListeningGenre.LECTURE -> Icons.Default.School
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
                    ColorfulChunkyButton(
                        text = tr("Complete listening (${state.answers.size}/${state.questions.size})", "ማዳመጡን ጨርስ (${state.answers.size}/${state.questions.size})"),
                        onClick = vm::submit,
                        tone = VibrantTone.TANGERINE,
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(14.dp),
                        enabled = state.answers.size == state.questions.size,
                        icon = Icons.Default.Check,
                        testTag = "listening_finish"
                    )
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
                AnimatedEntrance(key = "listening_hero_${l.id}") {
                    val heroTone = levelTone(l.level)
                    val heroSpec = vibrantSpec(heroTone)
                    Card(
                        shape = RoundedCornerShape(26.dp),
                        colors = CardDefaults.cardColors(containerColor = heroSpec.soft, contentColor = heroSpec.onSoft),
                        border = BorderStroke(2.dp, heroSpec.fill.copy(alpha = 0.40f))
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                VibrantIconBadge(icon = Icons.Default.GraphicEq, tone = heroTone, size = 44.dp, filled = true)
                                Text(l.titleEn, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                                TonePill(text = "${l.accent} · ${l.level.shortLabel}", tone = heroTone, filled = true)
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
                    val lineSpec = vibrantSpec(VibrantTone.BLUE)
                    Surface(
                        color = if (active) lineSpec.soft else MaterialTheme.colorScheme.surface,
                        contentColor = if (active) lineSpec.onSoft else MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = if (active) BorderStroke(1.5.dp, lineSpec.fill.copy(alpha = 0.5f)) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        onClick = { vm.seekToLine(line) }
                    ) {
                        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(formatClock(line.startSeconds), style = MaterialTheme.typography.labelSmall, color = lineSpec.strongInk, fontWeight = FontWeight.Bold)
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
                    AnimatedEntrance(key = "listening_dictation_${l.id}") {
                        val dictSpec = vibrantSpec(VibrantTone.VIOLET)
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.5.dp, dictSpec.fill.copy(alpha = 0.30f))
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(tr("Listen to the target line and type exactly what you hear.", "ዒላማውን መስመር አዳምጥ እና የሰማኸውን ልክ ጻፍ።"), style = MaterialTheme.typography.bodySmall)
                                OutlineChunkyButton(
                                    text = tr("Play dictation line", "የዲክቴሽኑን መስመር አሰማ"),
                                    onClick = vm::playDictation,
                                    tone = VibrantTone.VIOLET,
                                    modifier = Modifier.fillMaxWidth(),
                                    icon = Icons.Default.PlayCircle
                                )
                                OutlinedTextField(
                                    value = state.dictationInput, onValueChange = vm::setDictation,
                                    modifier = Modifier.fillMaxWidth(), minLines = 2,
                                    label = { Text(tr("Type what you hear…", "የሰማኸውን ጻፍ…")) },
                                    shape = RoundedCornerShape(16.dp),
                                    isError = state.dictationChecked && !vm.dictationMatches()
                                )
                                ColorfulChunkyButton(
                                    text = tr("Check dictation", "ፈትሽ"),
                                    onClick = vm::checkDictation,
                                    tone = VibrantTone.VIOLET,
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = state.dictationInput.isNotBlank(),
                                    icon = Icons.Default.Check
                                )
                                if (state.dictationChecked) {
                                    val ok = vm.dictationMatches()
                                    val fbSpec = vibrantSpec(if (ok) VibrantTone.GREEN else VibrantTone.CORAL)
                                    Surface(
                                        color = fbSpec.soft,
                                        contentColor = fbSpec.onSoft,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            if (ok) "✓ Exact match!" else tr("Compare with: ${l.dictationText}", "ከዚህ ጋር አነጻጽር፦ ${l.dictationText}"),
                                            modifier = Modifier.padding(10.dp),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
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
