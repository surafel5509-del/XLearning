package com.englishmaster.academy.ui.entry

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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.core.common.Accent
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.data.seed.SeedStatus
import com.englishmaster.academy.domain.model.LearnerProfile
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.Indigo900
import com.englishmaster.academy.ui.theme.accentColor
import com.englishmaster.academy.ui.theme.tr
import com.englishmaster.academy.domain.engine.placement.PlacementResult

@Composable
fun SeedLoadingScreen(
    seed: SeedStatus,
    progressLabel: String,
    onRetry: () -> Unit
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(color = Indigo900, shape = RoundedCornerShape(24.dp)) {
                Icon(
                    Icons.Default.School, contentDescription = null,
                    tint = androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier.padding(20.dp).size(44.dp)
                )
            }
            Spacer(Modifier.height(20.dp))
            Text("English Master Academy", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(tr("100% Offline · English + አማርኛ", "100% ከመስመር ውጭ · English + አማርኛ"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(28.dp))
            if (seed.error != null) {
                ErrorBanner(seed.error, onRetry = onRetry)
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(0.8f))
                Spacer(Modifier.height(12.dp))
                Text(progressLabel, style = MaterialTheme.typography.bodyMedium)
                Text(
                    tr("First launch unpacks 14,600+ words, lessons and exams into your private on-device database.", "በመጀመሪያ መክፈት 14,600+ ቃላት፣ ትምህርቶችና ፈተናዎች በስልክዎ ውስጥ ብቻ ይዘጋጃሉ።"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun OnboardingScreen(
    vm: OnboardingViewModel,
    onFinished: (LearnerProfile) -> Unit,
    onTakePlacement: () -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current

    Scaffold(
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.step > 0) OutlinedButton(onClick = vm::back) { Text(tr("Back", "ተመለስ")) }
                    if (state.step < 3) {
                        Button(
                            onClick = {
                                if (state.step == 0 && state.displayName.isBlank()) {
                                    vm.update { it.copy(error = ui.t("Enter your name or nickname first.", "መጀመሪያ ስምዎን ወይም ልዝብ ስም ያስገቡ።")) }
                                } else vm.next()
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(tr("Continue", "ቀጥል")) }
                    } else {
                        OutlinedButton(
                            onClick = onTakePlacement,
                            modifier = Modifier.weight(1f)
                        ) { Text(tr("Take placement test", "የደረጃ ፈተና ውሰድ")) }
                        Button(
                            onClick = { vm.finishDirect(onFinished) },
                            enabled = !state.saving,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (state.saving) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            else Text(tr("Start learning", "መማር ጀምር"))
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            LinearProgressIndicator(progress = { (state.step + 1) / 4f }, modifier = Modifier.fillMaxWidth())
            state.error?.let { ErrorBanner(it) }

            when (state.step) {
                0 -> {
                    Spacer(Modifier.height(12.dp))
                    Text(tr("Welcome! ሰላም!", "እንኳን ደህና መጡ! Welcome!"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        tr("Build real English skills from absolute beginner (Pre-A1) to C2 — with Amharic explanations, offline audio, and honest local tools.", "ከፍጹም ጀማሪ (Pre-A1) እስከ C2 በአማርኛ ማብራሪያ፣ ከመስመር ውጭ ድምፆችና በስልክዎ ላይ በሚሰሩ መሣሪያዎች ይማሩ።"),
                        style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = state.displayName,
                        onValueChange = { v -> vm.update { it.copy(displayName = v.take(40), error = null) } },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(tr("Your name or nickname", "ስምዎ ወይም ልዝብ ስም")) },
                        leadingIcon = { Icon(Icons.Default.Person, null) },
                        singleLine = true
                    )
                    Text(tr("Interface language", "የመተግበሪያ ቋንቋ"), style = MaterialTheme.typography.titleSmall)
                    Text(
                        tr("You can switch between English and አማርኛ UI, and bilingual or English-only lessons, anytime in Settings.", "የመተግበሪያ ቋንቋን እና ትምህርቶችን በSettings ላይ በማንኛውም ጊዜ መቀየር ይችላሉ።"),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        InfoPill(Icons.Default.CloudOff, tr("No internet needed", "ኢንተርኔት አያስፈልግም"), tint = MaterialTheme.colorScheme.secondary)
                        InfoPill(Icons.Default.Lock, tr("Private on device", "በስልክዎ ላይ የተጠበቀ"), tint = MaterialTheme.colorScheme.primary)
                    }
                }
                1 -> {
                    Text(tr("Choose your starting level", "የመነሻ ደረጃዎን ይምረጡ"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        tr("Not sure? Pick your best estimate now — you can take the 35-question placement test on the next step.", "እርግጠኛ አይደሉም? ግምታዊ ደረጃ ይምረጡ — በቀጣዩ ደረጃ 35 ጥያቄዎችን ያለው የደረጃ ፈተና መውሰድ ይችላሉ።"),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    CefrLevel.entries.forEach { lv ->
                        val selected = lv == state.selectedLevel
                        Card(
                            onClick = { vm.update { it.copy(selectedLevel = lv) } },
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                            ),
                            border = if (selected) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                RadioButton(selected = selected, onClick = null)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        CefrChip(lv)
                                        Text(if (ui.isAmharicUi) lv.titleAm else lv.titleEn, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    }
                                    if (ui.showAmharic && !ui.isAmharicUi) Text(lv.titleAm, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(tr("~${lv.targetVocab} words · ~${lv.targetHours}h guided study", "ወደ ${lv.targetVocab} ቃላት · ~${lv.targetHours} ሰዓት ጥናት"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                2 -> {
                    Text(tr("Set your daily rhythm", "የዕለት ጥናት እቅድዎን ያዘጋጁ"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(tr("Goal: ${state.targetLevel.shortLabel} (${if (ui.isAmharicUi) state.targetLevel.titleAm else state.targetLevel.titleEn})", "ግብ፦ ${state.targetLevel.shortLabel}"), style = MaterialTheme.typography.titleMedium)
                    ChipSelectorRow(
                        items = CefrLevel.entries.filter { it.rank >= state.selectedLevel.rank },
                        selected = state.targetLevel,
                        label = { it.shortLabel },
                        onSelect = { lv -> if (lv != null) vm.update { it.copy(targetLevel = lv) } }
                    )
                    HorizontalDivider()
                    Text(tr("Daily study goal: ${state.dailyGoalMinutes} minutes", "የዕለት ግብ፦ ${state.dailyGoalMinutes} ደቂቃ"), style = MaterialTheme.typography.titleMedium)
                    Slider(
                        value = state.dailyGoalMinutes.toFloat(),
                        onValueChange = { v -> vm.update { it.copy(dailyGoalMinutes = (v / 5f).toInt() * 5) } },
                        valueRange = 10f..60f
                    )
                    Text(tr("Model audio accent", "የድምፅ ተናጋሪ"), style = MaterialTheme.typography.titleMedium)
                    ChipSelectorRow(
                        items = Accent.entries, selected = state.accent, label = { it.labelEn },
                        onSelect = { acc -> if (acc != null) vm.update { it.copy(accent = acc) } }
                    )
                    Text(tr("What would you like to focus on?", "በምን ላይ ማተኮር ይፈልጋሉ?"), style = MaterialTheme.typography.titleMedium)
                    FlowRowCompat(vm.interestOptions, state.interests, vm::toggleInterest)
                }
                3 -> {
                    Text(tr("You're ready, ${state.displayName.trim()}!", "ዝግጁ ነዎት፣ ${state.displayName.trim()}!"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            BilingualBlock(
                                "Start at ${state.selectedLevel.shortLabel}, aim for ${state.targetLevel.shortLabel}",
                                "ከ${state.selectedLevel.shortLabel} ይጀምሩ፣ እስከ ${state.targetLevel.shortLabel} ይብቁ",
                                enStyle = MaterialTheme.typography.titleMedium, enWeight = FontWeight.Bold
                            )
                            Text(tr("• ${state.dailyGoalMinutes} min/day adaptive plan\n• ${state.accent.labelEn} model audio\n• Full offline dictionary, skills, games & exams\n• Optional 35-question CEFR placement test", "• ${state.dailyGoalMinutes} ደቂቃ/ቀን ተለዋዋጭ እቅድ\n• የ${state.accent.labelEn} ድምፅ\n• ሙሉ መዝገበ ቃላት፣ ክህሎቶች፣ ጨዋታዎችና ፈተናዎች\n• 35 ጥያቄዎችን ያለው የCEFR ደረጃ ፈተና"), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Text(
                        tr("Placement test finds the highest level where you consistently score at least 60% while keeping strong foundations below it.", "የደረጃ ፈተናው በቀጣይነት ቢያንስ 60% የሚያስገኙበትን ከፍተኛ ደረጃ ከዝቅተኛ መሠረት ጋር ይለይልዎታል።"),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun FlowRowCompat(options: List<String>, selected: Set<String>, onToggle: (String) -> Unit) {
    @OptIn(ExperimentalLayoutApi::class)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { opt ->
            FilterChip(selected = opt in selected, onClick = { onToggle(opt) }, label = { Text(opt) })
        }
    }
}

@Composable
fun PlacementScreen(
    vm: PlacementViewModel,
    activeProfileId: String?,
    fromSettings: Boolean,
    onFinished: () -> Unit,
    onBack: () -> Unit,
    onApplyOnboarding: ((PlacementResult) -> Unit)? = null
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val q = state.currentQuestion
    var textDraft by remember(q?.id) { mutableStateOf(q?.let { state.answers[it.id] }.orEmpty()) }

    Scaffold(
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = {
            AcademyTopBar(
                title = tr("CEFR Placement Test", "የCEFR ደረጃ መለየት ፈተና"),
                subtitle = if (state.total > 0) tr("${state.answers.size}/${state.total} answered · untimed", "${state.answers.size}/${state.total} ተመልሷል · ሰዓት አልተገደበም") else null,
                onBack = onBack
            )
        },
        bottomBar = {
            if (state.result == null && state.total > 0) {
                Surface(tonalElevation = 3.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(onClick = vm::prev, enabled = state.index > 0) { Text(tr("Previous", "ቀዳሚ")) }
                        if (state.index < state.total - 1) {
                            Button(onClick = {
                                if (q != null && q.type == com.englishmaster.academy.core.common.QuestionType.FILL_BLANK && textDraft.isNotBlank()) {
                                    vm.answer(q.id, textDraft.trim())
                                }
                                vm.next()
                            }, modifier = Modifier.weight(1f)) { Text(tr("Next", "ቀጣይ")) }
                        } else {
                            Button(
                                onClick = {
                                if (onApplyOnboarding == null && fromSettings && activeProfileId != null) vm.submit(activeProfileId) {}
                                else vm.submit(null) {}
                                },
                                enabled = !state.submitting && state.answers.size >= (state.total / 2).coerceAtLeast(5),
                                modifier = Modifier.weight(1f)
                            ) { Text(tr("See my level", "ደረጃዬን አሳየኝ")) }
                        }
                    }
                }
            }
        }
    ) { padding ->
        when {
            state.loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            state.error != null -> Column(Modifier.padding(padding).padding(20.dp)) { ErrorBanner(state.error!!, onRetry = vm::load) }
            state.result != null -> {
                val r = state.result!!
                Column(
                    modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.WorkspacePremium, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                            Text(tr("Your recommended starting level", "የሚመከር የመነሻ ደረጃዎ"), style = MaterialTheme.typography.titleMedium)
                            Text(r.recommendedLevel.shortLabel, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold)
                            Text(r.recommendedLevel.titleEn + " · " + r.recommendedLevel.titleAm, style = MaterialTheme.typography.titleMedium)
                            InfoPill(Icons.Default.Verified, tr("${r.confidencePercent}% diagnostic confidence", "${r.confidencePercent}% የምንጣራ እርግጠኝነት"))
                        }
                    }
                    BilingualBlock(r.rationaleEn, r.rationaleAm)
                    Card {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(tr("Accuracy by level", "በደረጃ ትክክለኛነት"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            CefrLevel.entries.forEach { lv ->
                                val (c, t) = r.correctByLevel[lv] ?: (0 to 0)
                                if (t > 0) LinearMeter(c.toFloat() / t, "${lv.shortLabel} · ${lv.titleEn}", "$c/$t", color = lv.accentColor())
                            }
                        }
                    }
                    Button(
                        onClick = {
                            if (onApplyOnboarding != null) onApplyOnboarding(r) else vm.applyResultToProfile(onFinished)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(tr("Start at ${r.recommendedLevel.shortLabel}", "በ${r.recommendedLevel.shortLabel} ጀምር")) }
                    if (!state.saved && onApplyOnboarding == null) {
                        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text(tr("Back to onboarding", "ወደ ምዝገባ ተመለስ")) }
                    }
                }
            }
            q != null -> Column(
                modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LinearMeter((state.index + 1).toFloat() / state.total, tr("Question ${state.index + 1} of ${state.total}", "ጥያቄ ${state.index + 1} ከ${state.total}"), q.level.shortLabel)
                if (q.type == com.englishmaster.academy.core.common.QuestionType.FILL_BLANK) {
                    QuestionCard(
                        question = q, index = state.index, total = state.total,
                        selectedAnswer = state.answers[q.id],
                        onAnswer = { ans -> vm.answer(q.id, ans); if (state.index < state.total - 1) vm.next() },
                        revealFeedback = false
                    )
                } else {
                    QuestionCard(
                        question = q, index = state.index, total = state.total,
                        selectedAnswer = state.answers[q.id],
                        onAnswer = { ans -> vm.answer(q.id, ans) },
                        revealFeedback = false
                    )
                }
                // Jump chips so learners can revisit any item before scoring
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.loaded!!.questions.forEachIndexed { i, item ->
                        val done = state.answers.containsKey(item.id)
                        FilterChip(
                            selected = i == state.index,
                            onClick = { vm.goTo(i) },
                            label = { Text("${i + 1}") },
                            leadingIcon = if (done) {{ Icon(Icons.Default.Check, null, Modifier.size(14.dp)) }} else null
                        )
                    }
                }
            }
        }
    }
}
