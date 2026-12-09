package com.englishmaster.academy.ui.practice

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.core.common.*
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.illustrations.AnswerFeedbackPanel
import com.englishmaster.academy.ui.illustrations.AnswerOutcome
import com.englishmaster.academy.ui.illustrations.IllustrationArt
import com.englishmaster.academy.ui.illustrations.rememberIllustrationSnapshot
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.tr
import com.englishmaster.academy.ui.util.formatClock
import androidx.compose.ui.platform.testTag

@Composable
fun ExamListScreen(
    vm: ExamListViewModel,
    onBack: (() -> Unit)? = null,
    onOpenExam: (String) -> Unit,
    onPlacement: () -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    Scaffold(
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = { AcademyTopBar(tr("Exams & Assessments", "ፈተናዎችና ግምገማዎች"), tr("Unit tests · level finals · IELTS/TOEFL style", "የክፍል ፈተናዎች · የደረጃ መጨረሻ · IELTS/TOEFL"), onBack = onBack) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                AnimatedEntrance(key = "PracticeScreens_49") {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f))) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Default.Speed, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(32.dp))
                            Column(Modifier.weight(1f)) {
                                Text(tr("Not sure of your CEFR level?", "ደረጃዎን አያውቁም?"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(tr("Take or retake the adaptive-band placement test.", "የደረጃ መለየት ፈተናውን ይውሰዱ።"), style = MaterialTheme.typography.bodySmall)
                            }
                            ColorfulChunkyButton(
                                text = tr("Start", "ጀምር"), onClick = onPlacement,
                                tone = VibrantTone.TANGERINE, icon = AcademyBoldIcons.Play, minHeight = 44.dp
                            )
                        }
                    }
                }
            }
            item {
                AnimatedEntrance(key = "PracticeScreens_64") {
                    ChipSelectorRow(
                        items = ExamKind.entries.filter { it != ExamKind.PLACEMENT }, selected = state.kind,
                        label = { if (ui.isAmharicUi) it.titleAm else it.titleEn }, onSelect = vm::setKind, allLabel = tr("All exams", "ሁሉም")
                    )
                    ChipSelectorRow(CefrLevel.entries, state.level, { it.shortLabel }, vm::setLevel, allLabel = tr("All levels", "ሁሉም"))
                }
            }
            items(state.exams.size, key = { state.exams[it].id }) { examIdx ->
                val exam = state.exams[examIdx]
                val best = state.bestAttempts[exam.id]
                val examTone = listOf(VibrantTone.BLUE, VibrantTone.VIOLET, VibrantTone.GREEN, VibrantTone.TANGERINE)[examIdx % 4]
                AcademyCard(
                    onClick = { onOpenExam(exam.id) },
                    contentPadding = PaddingValues(14.dp),
                    borderColor = vibrantSpec(examTone).fill.copy(alpha = 0.28f)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            VibrantIconBadge(
                                if (best?.passed == true) AcademyBoldIcons.Check else AcademyBoldIcons.Trophy,
                                examTone, size = 40.dp, filled = best?.passed == true
                            )
                            CefrChip(exam.level)
                            Text(
                                if (ui.isAmharicUi) exam.kind.titleAm else exam.kind.titleEn,
                                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold,
                                color = vibrantSpec(examTone).strongInk, modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.weight(1f))
                            if (best != null) {
                                InfoPill(
                                    if (best.passed) Icons.Default.CheckCircle else Icons.Default.History,
                                    "${best.scorePercent}%",
                                    if (best.passed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                        BilingualBlock(exam.titleEn, exam.titleAm, enStyle = MaterialTheme.typography.titleMedium, enWeight = FontWeight.Bold)
                        Text(
                            tr("${exam.questionIds.size} questions · ${exam.durationMinutes} min · Pass ≥ ${exam.passingScorePercent}%",
                                "${exam.questionIds.size} ጥያቄዎች · ${exam.durationMinutes} ደቂቃ · ማለፊያ ≥ ${exam.passingScorePercent}%"),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ExamRunnerScreen(
    vm: ExamRunnerViewModel,
    onBack: () -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val exam = state.exam
    val ui = LocalAcademyUi.current
    val snackbarHost = remember { SnackbarHostState() }
    var confirmSubmit by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }
    var showPalette by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.messages.collect { snackbarHost.showSnackbar(it) } }

    if (confirmSubmit) {
        val unanswered = state.questions.size - state.answers.size
        AlertDialog(
            onDismissRequest = { confirmSubmit = false },
            title = { Text(tr("Submit exam?", "ፈተናውን አስረክብ?")) },
            text = { Text(if (unanswered > 0) tr("$unanswered question(s) are unanswered and will score 0.", "$unanswered ጥያቄዎች አልተመለሱም።") else tr("All questions answered. Ready to grade?", "ሁሉም ተመልሰዋል። ለምዘና ዝግጁ ነዎት?")) },
            confirmButton = { Button(onClick = { confirmSubmit = false; vm.submit() }) { Text(tr("Submit", "አስረክብ")) } },
            dismissButton = { TextButton(onClick = { confirmSubmit = false }) { Text(tr("Keep working", "ቀጥል")) } }
        )
    }
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text(tr("Leave timed exam?", "ፈተናውን ትተህ ውጣ?")) },
            text = { Text(tr("Your in-progress answers will be discarded and the attempt won't count.", "መልሶችህ አይቀመጡም።")) },
            confirmButton = { TextButton(onClick = { confirmExit = false; onBack() }) { Text(tr("Leave", "ውጣ")) } },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text(tr("Stay", "ቀጥል")) } }
        )
    }
    if (showPalette && exam != null) {
        ModalBottomSheet(onDismissRequest = { showPalette = false }) {
            Column(Modifier.padding(16.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("Question palette", "የጥያቄ ካርታ"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(tr("Green = answered · Amber = flagged", "አረንጓዴ = ተመልሷል · ቢጫ = ምልክት ተደርጎበታል"), style = MaterialTheme.typography.labelSmall)
                LazyVerticalGrid(columns = GridCells.Adaptive(48.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.heightIn(max = 360.dp)) {
                    itemsIndexed(state.questions) { i, q ->
                        val answered = state.answers.containsKey(q.id)
                        val flagged = q.id in state.flagged
                        FilledTonalButton(
                            onClick = { vm.jumpTo(i); showPalette = false },
                            contentPadding = PaddingValues(0.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = when {
                                    flagged -> MaterialTheme.colorScheme.tertiaryContainer
                                    answered -> MaterialTheme.colorScheme.secondaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }
                            )
                        ) { Text("${i + 1}") }
                    }
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            AcademyTopBar(
                title = exam?.titleEn ?: tr("Exam", "ፈተና"),
                subtitle = if (state.started && !state.submitted) {
                    tr("Time left ${formatClock(state.remainingSeconds)} · ${state.answers.size}/${state.questions.size} answered",
                        "ቀሪ ጊዜ ${formatClock(state.remainingSeconds)} · ${state.answers.size}/${state.questions.size}")
                } else exam?.let { "${it.kind.titleEn} · ${it.level.shortLabel}" },
                onBack = { if (state.started && !state.submitted) confirmExit = true else onBack() },
                actions = {
                    if (state.started && !state.submitted) {
                        IconButton(onClick = vm::toggleFlag) {
                            Icon(Icons.Default.Flag, tr("Flag question", "ምልክት"),
                                tint = if (state.questions.getOrNull(state.index)?.id in state.flagged) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { showPalette = true }) { Text("${state.index + 1}/${state.questions.size}") }
                    }
                }
            )
        },
        bottomBar = {
            if (exam != null && state.started && !state.submitted) {
                AcademyBottomActionBar {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlineChunkyButton(
                            text = tr("Back", "ወደኋላ"), onClick = vm::previous,
                            enabled = state.index > 0, tone = VibrantTone.VIOLET
                        )
                        Spacer(Modifier.weight(1f))
                        if (state.index < state.questions.lastIndex) {
                            ColorfulChunkyButton(
                                text = tr("Next", "ቀጣይ"), onClick = vm::next,
                                tone = questionToneFor(state.index + 1), modifier = Modifier.weight(1f)
                            )
                        } else {
                            ColorfulChunkyButton(
                                text = tr("Finish", "ጨርስ"), onClick = { confirmSubmit = true },
                                tone = VibrantTone.GREEN, icon = AcademyBoldIcons.Check, modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (state.loading || exam == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        if (!state.started) {
            LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    AnimatedEntrance(key = "PracticeScreens_225") {
                        val examArt = rememberIllustrationSnapshot()
                        StepArrowHeader(step = exam.level.rank + 1, label = tr("TIMED EXAM", "የሰዓት ፈተና"))
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                CefrChip(exam.level, showTitle = true)
                                BilingualBlock(exam.titleEn, exam.titleAm, enStyle = MaterialTheme.typography.headlineSmall, enWeight = FontWeight.ExtraBold)
                            }
                            examArt.coach("ill_263_fox", "exam_${exam.id}")?.let { coach ->
                                IllustrationArt(coach, Modifier.size(84.dp), targetPx = 224, showHalo = false, contentDescription = null)
                            }
                        }
                        FlowRowCompatExam(exam)
                    }
                }
                item { BilingualBlock(exam.descriptionEn, exam.descriptionAm) }
                item {
                    AnimatedEntrance(key = "PracticeScreens_241") {
                        Card {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(tr("Before you begin", "ከመጀመርዎ በፊት"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("• ${exam.questionIds.size} questions · ${exam.durationMinutes} minutes")
                                Text("• Passing score: ${exam.passingScorePercent}%")
                                Text("• Timer runs while you are in the exam; at 00:00 answers submit automatically.")
                                Text("• Wrong answers are added to your Mistake Notebook for remediation.")
                                if (exam.disclaimer.isNotBlank()) Text(exam.disclaimer, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                item {
                    AnimatedEntrance(key = "PracticeScreens_253") {
                        ColorfulChunkyButton(
                            text = tr("Start timed exam", "ፈተናውን ጀምር"),
                            onClick = vm::start, tone = VibrantTone.TANGERINE,
                            icon = AcademyBoldIcons.Bolt, modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            return@Scaffold
        }

        val attempt = state.attempt
        if (state.submitted) {
            LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    AnimatedEntrance(key = "PracticeScreens_267") {
                        if (attempt != null) {
                            if (state.autoSubmitted) ErrorBanner(tr("Time expired — your answers were submitted automatically.", "ጊዜው አልፏል — መልሶችዎ በራስ-ሰር ተረክበዋል።"))
                            QuizResultCard(
                                title = if (attempt.passed) tr("Passed · ${attempt.scorePercent}%", "አልፈዋል · ${attempt.scorePercent}%") else tr("Keep practicing · ${attempt.scorePercent}%", "ቀጥሉ በመማር · ${attempt.scorePercent}%"),
                                correct = attempt.correctCount, total = attempt.totalQuestions, xpEarned = attempt.xpEarned,
                                passingPercent = exam.passingScorePercent,
                                primaryLabel = if (state.showReview) tr("Hide review", "ግምገማ ሰውር") else tr("Review answers & explanations", "መልሶችንና ማብራሪያዎችን ይመልከቱ"),
                                onPrimary = { vm.setReview(!state.showReview) },
                                secondaryLabel = tr("Back to exams", "ወደ ፈተናዎች"),
                                onSecondary = onBack
                            )
                        } else LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                }
                if (state.showReview) {
                    items(state.questions.size, key = { state.questions[it].id }) { i ->
                        val q = state.questions[i]
                        QuestionCard(
                            question = q, index = i, total = state.questions.size,
                            selectedAnswer = state.answers[q.id] ?: "",
                            onAnswer = {}, revealFeedback = true, forceLocked = true,
                            onSpeakContext = { vm.playAssetOrText(null, it) }
                        )
                    }
                }
            }
            return@Scaffold
        }

        val q = state.questions.getOrNull(state.index) ?: return@Scaffold
        if (state.remainingSeconds <= 60) {
            LinearProgressIndicator(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.error)
        } else {
            LinearProgressIndicator(
                progress = { (state.index + 1).toFloat() / state.questions.size },
                modifier = Modifier.fillMaxWidth(),
                color = vibrantSpec(questionToneFor(state.index)).fill
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().questionStage(questionToneFor(state.index)).padding(padding),
            contentPadding = PaddingValues(16.dp)
        ) {
            item {
                AnimatedEntrance(key = "PracticeScreens_310") {
                    QuestionCard(
                        question = q, index = state.index, total = state.questions.size,
                        selectedAnswer = state.answers[q.id],
                        onAnswer = { ans -> vm.answer(q.id, ans) },
                        revealFeedback = false,
                        onSpeakContext = if (q.skill == Skill.LISTENING) ({ vm.playAssetOrText(null, it) }) else null
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlineChunkyButton(
                        text = tr("Submit exam early", "ፈተናውን አሁን አስረክብ"),
                        onClick = { confirmSubmit = true },
                        tone = VibrantTone.CORAL, modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun PracticeQuizScreen(
    vm: PracticeQuizViewModel,
    onBack: () -> Unit
) {
    val builder by vm.builder.collectAsStateWithLifecycle()
    val s by vm.session.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val snackbarHost = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbarHost.showSnackbar(it) } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            AcademyTopBar(
                title = when (s.kind) {
                    QuizSessionKind.CUSTOM -> tr("Custom Quiz", "ብጁ ፈተና")
                    QuizSessionKind.DAILY -> tr("Daily Challenge", "የዕለቱ ፈተና")
                    QuizSessionKind.WEAKNESS -> tr("Weakness Repair", "የድክመት ማጠናከሪያ")
                },
                subtitle = if (s.questions.isNotEmpty()) "${s.questions.size} questions · ${formatClock(s.elapsedSeconds)}" else null,
                onBack = onBack
            )
        },
        bottomBar = {
            if (s.questions.isNotEmpty() && !s.finished) {
                val currentQ = s.questions.getOrNull(s.index)
                val currentAns = currentQ?.let { s.answers[it.id] }
                val allAnswered = s.answers.size == s.questions.size
                if (currentQ != null && currentAns != null && (s.index < s.questions.lastIndex || allAnswered)) {
                    val correct = currentQ.isCorrect(currentAns)
                    val last = s.index >= s.questions.lastIndex
                    AnswerFeedbackPanel(
                        outcome = if (correct) AnswerOutcome.CORRECT else AnswerOutcome.TRY_AGAIN,
                        correctAnswerEn = currentQ.correctAnswer,
                        explanationEn = currentQ.explanationEn,
                        explanationAm = currentQ.explanationAm,
                        primaryLabelEn = if (last) "See results" else "Continue",
                        primaryLabelAm = if (last) "ውጤት ይመልከቱ" else "ቀጥል",
                        primaryTestTag = "quiz_feedback_continue",
                        onPrimary = { if (last) vm.finish() else vm.next() },
                        secondaryLabelEn = if (s.index > 0) "Back" else null,
                        secondaryLabelAm = "ተመለስ",
                        onSecondary = if (s.index > 0) vm::previous else null,
                        onHearAnswer = { vm.playAssetOrText(null, currentQ.correctAnswer) }
                    )
                } else {
                    AcademyBottomActionBar {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlineChunkyButton(
                                text = tr("Back", "ተመለስ"), onClick = vm::previous,
                                enabled = s.index > 0, tone = VibrantTone.VIOLET
                            )
                            Spacer(Modifier.weight(1f))
                            if (s.index < s.questions.lastIndex) {
                                ColorfulChunkyButton(
                                    text = tr("Next (${s.answers.size}/${s.questions.size})", "ቀጣይ (${s.answers.size}/${s.questions.size})"),
                                    onClick = vm::next, tone = questionToneFor(s.index + 1), modifier = Modifier.weight(1.3f)
                                )
                            } else {
                                ColorfulChunkyButton(
                                    text = tr("Finish", "ጨርስ"), onClick = vm::finish,
                                    enabled = allAnswered, tone = VibrantTone.LIME,
                                    icon = AcademyBoldIcons.Check, modifier = Modifier.weight(1.2f),
                                    testTag = "quiz_finish_button"
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (s.loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        if (s.questions.isEmpty()) {
            LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    AnimatedEntrance(key = "PracticeScreens_408") {
                        val builderArt = rememberIllustrationSnapshot()
                        StepArrowHeader(step = 1, label = tr("QUIZ BUILDER", "ፈተና ማዘጋጃ"))
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MarkerHeadline(
                                lead = tr("Build your", "የራስዎን"),
                                highlight = tr("quiz", "ፈተና"),
                                tail = tr("for weak spots", "ለድክመት ይስሩ"),
                                tone = VibrantTone.BLUE,
                                modifier = Modifier.weight(1f),
                                fontSize = 25.sp,
                                testTag = "quiz_builder_headline"
                            )
                            builderArt.coach("ill_170_girl", "quiz_builder")?.let { c ->
                                IllustrationArt(c, Modifier.size(76.dp), targetPx = 192, showHalo = false, contentDescription = null)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            tr("Exam items are protected from practice pools so real exams stay unspoiled.", "የፈተና ጥያቄዎች በልምምድ ውስጥ አይጠቀሙም።"),
                            style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                item { SectionHeader(tr("Skills", "ክህሎቶች"), "ክህሎቶች") }
                item {
                    AnimatedEntrance(key = "PracticeScreens_434") {
                        val skills = listOf(Skill.GRAMMAR, Skill.VOCABULARY, Skill.PHRASES, Skill.READING, Skill.LISTENING, Skill.MIXED)
                        MultiSelectChipRow(items = skills, selected = builder.selectedSkills, label = { if (ui.isAmharicUi) it.labelAm else it.labelEn }, onToggle = vm::toggleSkill)
                    }
                }
                item { SectionHeader(tr("CEFR levels", "የCEFR ደረጃዎች"), "የCEFR ደረጃዎች") }
                item { MultiSelectChipRow(items = CefrLevel.entries, selected = builder.selectedLevels, label = { it.shortLabel }, onToggle = vm::toggleLevel) }
                item { SectionHeader(tr("Length: ${builder.questionCount} questions", "ብዛት፦ ${builder.questionCount} ጥያቄ"), "ብዛት") }
                item {
                    AnimatedEntrance(key = "PracticeScreens_441") {
                        ChipSelectorRow(items = listOf(5, 10, 15, 20), selected = builder.questionCount, label = { "$it" }, onSelect = { n -> n?.let(vm::setCount) })
                    }
                }
                item {
                    AnimatedEntrance(key = "PracticeScreens_444") {
                        ColorfulChunkyButton(
                            text = tr("Start custom quiz", "ጀምር"),
                            onClick = vm::startCustom,
                            tone = VibrantTone.GREEN,
                            icon = AcademyBoldIcons.Play,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "quiz_start_custom"
                        )
                    }
                }
            }
            return@Scaffold
        }
        if (s.finished) {
            LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    AnimatedEntrance(key = "PracticeScreens_459") {
                        QuizResultCard(
                            title = s.title, correct = s.correctCount, total = s.questions.size, xpEarned = s.xpEarned,
                            onPrimary = onBack,
                            secondaryLabel = if (s.kind == QuizSessionKind.CUSTOM) tr("New custom quiz", "አዲስ ብጁ ፈተና") else tr("Play again", "እንደገና"),
                            onSecondary = {
                                when (s.kind) {
                                    QuizSessionKind.CUSTOM -> vm.resetToBuilder()
                                    QuizSessionKind.DAILY -> vm.startDaily()
                                    QuizSessionKind.WEAKNESS -> vm.startWeakness()
                                }
                            }
                        )
                    }
                }
                items(s.questions.size, key = { s.questions[it].id }) { i ->
                    val q = s.questions[i]
                    QuestionCard(
                        question = q, index = i, total = s.questions.size,
                        selectedAnswer = s.answers[q.id] ?: "", onAnswer = {}, revealFeedback = true, forceLocked = true
                    )
                }
            }
            return@Scaffold
        }
        val q = s.questions[s.index]
        LazyColumn(
            modifier = Modifier.fillMaxSize().questionStage(questionToneFor(s.index)).padding(padding),
            contentPadding = PaddingValues(16.dp)
        ) {
            item {
                AnimatedEntrance(key = "PracticeScreens_488") {
                    QuestionCard(
                        question = q, index = s.index, total = s.questions.size,
                        selectedAnswer = s.answers[q.id],
                        onAnswer = { ans -> vm.answer(q, ans) },
                        revealFeedback = true,
                        onSpeakContext = { vm.playAssetOrText(null, it) }
                    )
                }
            }
        }
    }
}


@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun FlowRowCompatExam(exam: com.englishmaster.academy.domain.model.Exam) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TonePill("${exam.questionIds.size} Qs", VibrantTone.BLUE, icon = AcademyBoldIcons.BookOpen)
        TonePill("${exam.durationMinutes} min", VibrantTone.TANGERINE, icon = AcademyBoldIcons.Bolt)
        TonePill(tr("Pass ${exam.passingScorePercent}%", "ማለፊያ ${exam.passingScorePercent}%"), VibrantTone.GREEN, icon = AcademyBoldIcons.Target)
    }
}
