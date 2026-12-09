package com.englishmaster.academy.ui.skills

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.domain.engine.writing.IssueCategory
import com.englishmaster.academy.domain.engine.writing.IssueSeverity
import com.englishmaster.academy.domain.engine.writing.WritingReport
import com.englishmaster.academy.domain.model.WritingGenre
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.tr
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun WritingStudioScreen(
    vm: WritingViewModel,
    onBack: (() -> Unit)? = null,
    onOpenEntry: (Long) -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val snackbarHost = remember { SnackbarHostState() }
    var taskPicker by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.messages.collect { snackbarHost.showSnackbar(it) } }

    if (taskPicker) {
        ModalBottomSheet(onDismissRequest = { taskPicker = false }) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
                Text(tr("Choose a writing task", "የጽሑፍ ተግባር ይምረጡ"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp))
                Spacer(Modifier.height(8.dp))
                ChipSelectorRow(WritingGenre.entries, state.genre, { if (ui.isAmharicUi) it.titleAm else it.titleEn }, { g -> g?.let(vm::setGenre) })
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 480.dp), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        AnimatedEntrance(key = "WritingScreens_50") {
                            OutlinedCard(onClick = { vm.selectTask(null); taskPicker = false }) {
                                ListItem(
                                    headlineContent = { Text(tr("Free writing (${state.genre.titleEn})", "ነፃ ጽሑፍ (${state.genre.titleAm})"), fontWeight = FontWeight.SemiBold) },
                                    supportingContent = { Text(tr("Choose your own topic and get the same rubric feedback.", "የራስዎን ርዕስ ጻፉ።")) },
                                    leadingContent = { Icon(Icons.Default.Create, null) }
                                )
                            }
                        }
                    }
                    items(state.tasks.filter { it.genre == state.genre || state.selectedTask == null }, key = { it.id }) { t ->
                        ElevatedCard(onClick = { vm.selectTask(t); taskPicker = false }) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CefrChip(t.level); Text(t.genre.titleEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                BilingualBlock(t.titleEn, t.titleAm, enStyle = MaterialTheme.typography.titleSmall, enWeight = FontWeight.SemiBold)
                                Text("${t.minWords}–${t.targetWords} words", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            AcademyTopBar(
                title = tr("Writing Studio", "የጽሑፍ ስቱዲዮ"),
                subtitle = tr("Deterministic rubric · saved drafts", "ግልጽ የምዘና መስፈርት · የተቀመጡ ረቂቆች"),
                onBack = onBack,
                actions = {
                    IconButton(onClick = { showHistory = !showHistory }) { Icon(Icons.Default.History, tr("My entries", "የእኔ ጽሑፎች")) }
                    IconButton(onClick = vm::newDraft) { Icon(Icons.Default.NoteAdd, tr("New draft", "አዲስ")) }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = vm::save, enabled = state.report != null && state.text.isNotBlank(), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Save, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Save", "አስቀምጥ"))
                    }
                    Button(onClick = vm::analyze, enabled = !state.analyzing && state.text.isNotBlank(), modifier = Modifier.weight(1.4f)) {
                        if (state.analyzing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Default.AutoFixHigh, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp)); Text(tr("Analyze writing", "ጽሑፉን ተንትን"))
                    }
                }
            }
        }
    ) { padding ->
        val task = state.selectedTask
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AnimatedEntrance(key = "WritingScreens_109") {
                    OutlinedCard(onClick = { taskPicker = true }) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(tr("Task", "ተግባር"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.weight(1f))
                                Text(tr("Change", "ቀይር"), style = MaterialTheme.typography.labelMedium)
                                Icon(Icons.Default.ArrowDropDown, null)
                            }
                            if (task != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { CefrChip(task.level); Text(task.genre.titleEn, style = MaterialTheme.typography.labelMedium) }
                                BilingualBlock(task.titleEn, task.titleAm, enStyle = MaterialTheme.typography.titleSmall, enWeight = FontWeight.Bold)
                                BilingualBlock(task.promptEn, task.promptAm, enStyle = MaterialTheme.typography.bodyMedium)
                                Text(tr("Target: ${task.minWords}–${task.targetWords} words", "ግብ፦ ${task.minWords}–${task.targetWords} ቃላት"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            } else {
                                OutlinedTextField(value = state.freeTitle, onValueChange = vm::setFreeTitle, label = { Text(tr("Title", "ርዕስ")) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                OutlinedTextField(value = state.freePrompt, onValueChange = vm::setFreePrompt, label = { Text(tr("Your prompt / topic (optional)", "ርዕስዎ (አማራጭ)")) }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                            }
                        }
                    }
                }
            }

            if (task != null && (task.structureHints.isNotEmpty() || task.usefulPhrases.isNotEmpty())) {
                item {
                    AnimatedEntrance(key = "WritingScreens_132") {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(tr("Structure hints", "የአወቃቀር ምክሮች"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                task.structureHints.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                                if (task.usefulPhrases.isNotEmpty()) {
                                    Text(tr("Tap to insert useful phrases:", "ጠቃሚ ሐረጎች (ለመጨመር ይንኩ)፦"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    ChipSelectorRow(items = task.usefulPhrases, selected = null, label = { it }, onSelect = { ph -> ph?.let(vm::insertPhrase) })
                                }
                            }
                        }
                    }
                }
            }

            item {
                AnimatedEntrance(key = "WritingScreens_146") {
                    Card {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(tr("Your draft", "ረቂቅዎ"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    "${state.wordCount} ${tr("words", "ቃላት")}" + (task?.let { " / ${it.targetWords}" } ?: ""),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (task != null && state.wordCount >= task.minWords) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedTextField(
                                value = state.text, onValueChange = vm::setText,
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text(tr("Write in English here…\n\nUse paragraphs (blank line between) for essays.", "በእንግሊዝኛ እዚህ ይጻፉ…")) },
                                minLines = 10, textStyle = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            }

            state.report?.let { report ->
                item { WritingReportCard(report, onSpeak = { vm.playAssetOrText(null, it) }) }
                if (task != null && task.modelAnswerEn.isNotBlank()) {
                    item {
                        AnimatedEntrance(key = "WritingScreens_170") {
                            OutlinedButton(onClick = vm::toggleModel, modifier = Modifier.fillMaxWidth()) {
                                Icon(if (state.showModelAnswer) Icons.Default.VisibilityOff else Icons.Default.MenuBook, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (state.showModelAnswer) tr("Hide model answer", "ናሙና መልስ ሰውር") else tr("Compare with model answer", "ከናሙና መልስ ጋር አነጻጽር"))
                            }
                        }
                    }
                    if (state.showModelAnswer) {
                        item {
                            AnimatedEntrance(key = "WritingScreens_178") {
                                Surface(color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f), shape = RoundedCornerShape(12.dp)) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(tr("Model answer", "ናሙና መልስ"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                            IconButton(onClick = { vm.playAssetOrText(null, task.modelAnswerEn) }) { Icon(Icons.Default.VolumeUp, null) }
                                        }
                                        Text(task.modelAnswerEn, style = MaterialTheme.typography.bodyMedium)
                                        task.modelAnswerNotes.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showHistory || state.entries.isNotEmpty()) {
                item { SectionHeader(tr("Saved entries (${state.entries.size})", "የተቀመጡ ጽሑፎች (${state.entries.size})"), "የተቀመጡ ጽሑፎች") }
                items(state.entries, key = { it.id }) { e ->
                    val fmt = remember(e.updatedAt) {
                        DateTimeFormatter.ofPattern("MMM d, yyyy").format(Instant.ofEpochMilli(e.updatedAt).atZone(ZoneId.systemDefault()))
                    }
                    OutlinedCard(onClick = { onOpenEntry(e.id) }) {
                        ListItem(
                            headlineContent = { Text(e.title, fontWeight = FontWeight.SemiBold) },
                            supportingContent = { Text("${e.genre.titleEn} · ${e.wordCount} words · $fmt") },
                            leadingContent = {
                                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(10.dp)) {
                                    Text("${e.overallScore}", modifier = Modifier.padding(10.dp), fontWeight = FontWeight.Bold)
                                }
                            },
                            trailingContent = {
                                Row {
                                    IconButton(onClick = { vm.loadEntry(e) }) { Icon(Icons.Default.Edit, tr("Load into editor", "በአርታኢው ክፈት")) }
                                    IconButton(onClick = { vm.deleteEntry(e.id) }) { Icon(Icons.Default.DeleteOutline, tr("Delete", "ሰርዝ")) }
                                }
                            }
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
fun WritingReportCard(report: WritingReport, onSpeak: (String) -> Unit) {
    val ui = LocalAcademyUi.current
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f))) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressWithLabel(report.scores.overall)
                Column(Modifier.weight(1f)) {
                    Text(tr("Rubric feedback · est. ${report.estimatedCefrLevel.shortLabel}", "የምዘና ግብረ መልስ · ግምት ${report.estimatedCefrLevel.shortLabel}"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "${report.wordCount} words · ${report.sentenceCount} sentences · ${report.paragraphCount} paragraph(s) · ${report.errorCount} errors",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            RubricBar(tr("Grammar accuracy (30%)", "የሰዋሰው ትክክለኛነት (30%)"), report.scores.grammarAccuracy)
            RubricBar(tr("Mechanics & spelling (15%)", "ነጥብና ፊደል (15%)"), report.scores.mechanicsAndSpelling)
            RubricBar(tr("Vocabulary range (20%)", "የቃላት ስፋት (20%)"), report.scores.vocabularyRange)
            RubricBar(tr("Coherence & cohesion (20%)", "ተያያዥነት (20%)"), report.scores.coherenceAndCohesion)
            RubricBar(tr("Task completion (15%)", "ተግባር ማሟላት (15%)"), report.scores.taskCompletion)

            if (report.strengths.isNotEmpty()) {
                Text(tr("Strengths", "ጠንካራ ጎኖች"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                report.strengths.forEach { Text("✓ $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary) }
            }
            if (report.linkingWordsFound.isNotEmpty()) {
                Text(tr("Linking words found: ", "የተገኙ አያያዥ ቃላት፦ ") + report.linkingWordsFound.joinToString(", "), style = MaterialTheme.typography.bodySmall)
            }
            if (report.correctedText != report.originalText && report.correctedText.isNotBlank()) {
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Suggested revision", "የተጠቆመ ማሻሻያ"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = { onSpeak(report.correctedText) }) { Icon(Icons.Default.VolumeUp, null) }
                }
                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(8.dp)) {
                    Text(report.correctedText, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodyMedium)
                }
            }

            if (report.issues.isNotEmpty()) {
                HorizontalDivider()
                Text(tr("Issues (${report.issues.size})", "አስተያየቶች (${report.issues.size})"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                report.issues.forEach { issue ->
                    val tint = when (issue.severity) {
                        IssueSeverity.ERROR -> MaterialTheme.colorScheme.error
                        IssueSeverity.WARNING -> MaterialTheme.colorScheme.tertiary
                        IssueSeverity.STYLE -> MaterialTheme.colorScheme.primary
                        IssueSeverity.PRAISE -> MaterialTheme.colorScheme.secondary
                    }
                    Surface(color = tint.copy(alpha = 0.08f), shape = RoundedCornerShape(8.dp)) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${issue.category.name.lowercase().replace('_', ' ')} · ${issue.severity.name.lowercase()}", style = MaterialTheme.typography.labelSmall, color = tint, fontWeight = FontWeight.Bold)
                            Text("“${issue.original}” → “${issue.suggestion}”", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            BilingualBlock(issue.explanationEn, issue.explanationAm, enStyle = MaterialTheme.typography.bodySmall, amStyle = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (report.limitations.isNotEmpty()) {
                Text(report.limitations.joinToString("\n"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CircularProgressWithLabel(score: Int) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(64.dp)) {
        CircularProgressIndicator(progress = { score / 100f }, modifier = Modifier.fillMaxSize(), strokeWidth = 6.dp)
        Text("$score", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun RubricBar(label: String, value: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text("$value/100", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(progress = { value / 100f }, modifier = Modifier.fillMaxWidth().height(6.dp))
    }
}

@Composable
fun WritingEntryDetailScreen(vm: WritingEntryViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    Scaffold(snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = { AcademyTopBar(state.entry?.title ?: tr("Saved writing", "የተቀመጠ ጽሑፍ"), state.entry?.genre?.titleEn, onBack = onBack) }) { padding ->
        val e = state.entry
        if (state.loading || e == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (e.promptText.isNotBlank()) Text(e.promptText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Card { Text(e.contentText, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyLarge) }
            state.report?.let { WritingReportCard(it, onSpeak = { vm.playAssetOrText(null, it) }) }
        }
    }
}
