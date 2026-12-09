package com.englishmaster.academy.ui.lexicon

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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.illustrations.CharacterCoachCard
import com.englishmaster.academy.ui.illustrations.CoachTone
import com.englishmaster.academy.ui.illustrations.rememberIllustrationSnapshot
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.tr

@Composable
fun GrammarListScreen(
    vm: GrammarViewModel,
    onBack: (() -> Unit)? = null,
    onOpenTopic: (String) -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current

    Scaffold(
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = {
            AcademyTopBar(
                title = tr("Grammar Library (${state.topics.size})", "የሰዋሰው ቤተ መጽሐፍት (${state.topics.size})"),
                subtitle = tr("Rules · formulae · Amharic-transfer mistakes", "ህጎች · ቀመሮች · ከአማርኛ የሚመጡ ስህተቶች"),
                onBack = onBack,
                actions = {
                    IconButton(onClick = vm::toggleGlossary) {
                        Icon(Icons.Default.Translate, tr("Grammar glossary", "የሰዋሰው ቃላት መዝገብ"),
                            tint = if (state.showGlossary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.query, onValueChange = vm::setQuery,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(tr("Search tenses, conditionals, articles…", "ዘመናት፣ conditionals፣ articles… ፈልግ")) },
                    leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true
                )
                ChipSelectorRow(CefrLevel.entries, state.level, { it.shortLabel }, vm::setLevel, allLabel = tr("All", "ሁሉም"))
                ChipSelectorRow(state.categories, state.category, { it }, vm::setCategory, allLabel = tr("All categories", "ሁሉም ምድብ"))
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.showGlossary) {
                    item {
                        AnimatedEntrance(key = "GrammarScreens_71") {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f))) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(tr("Grammar terms glossary (EN ↔ AM)", "የሰዋሰው ቃላት መዝገብ (EN ↔ AM)"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    state.glossary.forEach { g ->
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text("${g.termEn} — ${g.termAm}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            BilingualBlock(g.definitionEn, g.definitionAm, enStyle = MaterialTheme.typography.bodySmall, amStyle = MaterialTheme.typography.bodySmall)
                                            if (g.exampleEn.isNotBlank()) Text("e.g. ${g.exampleEn}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                            HorizontalDivider(Modifier.padding(top = 6.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (!state.loading && state.filtered.isEmpty()) {
                    item { EmptyStateCard(tr("No grammar topics match", "የሚዛመድ ርዕስ የለም"), tr("Clear filters or try a broader keyword like 'past' or 'modal'.", "ማጣሪያውን አጽዳ ወይም 'past' ወይም 'modal' ብለው ፈልጉ።")) }
                }
                items(state.filtered, key = { it.id }) { t ->
                    ElevatedCard(onClick = { onOpenTopic(t.id) }) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                CefrChip(t.level)
                                Text(t.category, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.weight(1f))
                                Text("${t.exerciseQuestionIds.size} ${tr("Qs", "ጥያቄ")}", style = MaterialTheme.typography.labelSmall)
                            }
                            BilingualBlock(t.titleEn, t.titleAm, enStyle = MaterialTheme.typography.titleMedium, enWeight = FontWeight.Bold)
                            Text(t.summaryEn, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GrammarDetailScreen(
    vm: GrammarDetailViewModel,
    onBack: () -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = LocalAcademyUi.current
    val t = state.topic
    val snackbarHost = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbarHost.showSnackbar(it) } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            AcademyTopBar(
                title = t?.titleEn ?: tr("Grammar", "ሰዋሰው"),
                subtitle = t?.let { "${it.level.shortLabel} · ${it.category}" },
                onBack = onBack,
                actions = {
                    if (t != null) IconButton(onClick = vm::toggleBookmark) {
                        Icon(if (state.bookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, tr("Bookmark", "ምልክት"))
                    }
                }
            )
        },
        bottomBar = {
            if (t != null && state.questions.isNotEmpty() && !state.finished) {
                Surface(tonalElevation = 3.dp) {
                    Button(
                        onClick = vm::finishPractice,
                        enabled = state.answers.size == state.questions.size,
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(14.dp)
                    ) { Text(tr("Log practice (${state.answers.size}/${state.questions.size})", "ልምምዱን መዝግብ (${state.answers.size}/${state.questions.size})")) }
                }
            }
        }
    ) { padding ->
        if (t == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                AnimatedEntrance(key = "GrammarScreens_155") {
                    BilingualBlock(t.titleEn, t.titleAm, enStyle = MaterialTheme.typography.headlineSmall, enWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    BilingualBlock(t.summaryEn, t.summaryAm)
                }
            }

            items(t.sections) { sec ->
                Card {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        BilingualBlock(sec.headingEn, sec.headingAm, enStyle = MaterialTheme.typography.titleMedium, enWeight = FontWeight.Bold)
                        BilingualBlock(sec.bodyEn, sec.bodyAm)
                        sec.bulletPoints.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }

            if (t.explanationAm.isNotBlank() && ui.showAmharic) {
                item {
                    AnimatedEntrance(key = "GrammarScreens_172") {
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f), shape = RoundedCornerShape(12.dp)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(tr("Amharic explanation & transfer guide", "በአማርኛ ማብራሪያ እና የስህተት መከላከያ"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(t.explanationAm, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }

            if (t.formulae.isNotEmpty()) {
                item { SectionHeader(tr("Formulae", "ቀመሮች"), "ቀመሮች") }
                items(t.formulae) { f ->
                    Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f), shape = RoundedCornerShape(10.dp)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(f.form, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(f.structureEn, style = MaterialTheme.typography.titleSmall, fontFamily = FontFamily.Monospace)
                            if (f.exampleEn.isNotBlank()) Text("e.g. ${f.exampleEn}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            if (t.examples.isNotEmpty()) {
                item { SectionHeader(tr("Examples", "ምሳሌዎች"), "ምሳሌዎች") }
                items(t.examples) { ex ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                BilingualBlock(ex.en, ex.am)
                                if (ex.noteEn.isNotBlank()) Text(ex.noteEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { vm.playAssetOrText(null, ex.en) }) { Icon(Icons.Default.VolumeUp, "Speak example") }
                        }
                    }
                }
            }

            if (t.commonMistakes.isNotEmpty()) {
                item { SectionHeader(tr("Common mistakes (Amharic transfer)", "ተልሳሳ ስህተቶች"), "ተልሳሳ ስህተቶች") }
                item {
                    AnimatedEntrance(key = "GrammarScreens_212") {
                        val gArt = rememberIllustrationSnapshot()
                        CharacterCoachCard(
                            mascot = gArt.mascot("grammar_${t.id}"),
                            titleEn = "Spot the Amharic-transfer trap",
                            titleAm = "ከአማርኛ የሚመጣ ስህተት",
                            messageEn = "Compare each ✗ pattern with the ✓ natural English sentence before starting the practice below.",
                            messageAm = "ከልምምዱ በፊት የ✗ ስህተቱን ከ✓ ትክክለኛው ዓረፍተ ነገር ጋር ያነጻጽሩ።",
                            tone = CoachTone.THINK,
                            compact = true
                        )
                    }
                }
                items(t.commonMistakes) { m ->
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f))
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(color = academyBrand.dangerContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Close, null, tint = academyBrand.danger, modifier = Modifier.size(18.dp))
                                    Text(m.wrong, style = MaterialTheme.typography.bodyMedium, color = academyBrand.onDangerContainer)
                                }
                            }
                            Surface(color = academyBrand.successContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Check, null, tint = academyBrand.success, modifier = Modifier.size(18.dp))
                                    Text(m.correct, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = academyBrand.onSuccessContainer)
                                }
                            }
                            BilingualBlock(m.explanationEn, m.explanationAm, enStyle = MaterialTheme.typography.bodySmall, amStyle = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            if (state.questions.isNotEmpty()) {
                item { SectionHeader(tr("Practice (${state.questions.size})", "ልምምድ (${state.questions.size})"), "ልምምድ (${state.questions.size})") }
                items(state.questions.size, key = { state.questions[it].id }) { i ->
                    val q = state.questions[i]
                    QuestionCard(
                        question = q, index = i, total = state.questions.size,
                        selectedAnswer = state.answers[q.id],
                        onAnswer = { ans -> vm.answer(q, ans) },
                        revealFeedback = true,
                        onSpeakContext = { vm.playAssetOrText(null, it) }
                    )
                }
            }
            if (state.finished) {
                item {
                    AnimatedEntrance(key = "GrammarScreens_263") {
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp)) {
                            Text(
                                tr("Logged: ${state.correct}/${state.questions.size} correct. Unresolved misses are saved in your Mistake Notebook.", "ተመዝግቧል፦ ${state.correct}/${state.questions.size} ትክክል። የተሳሳቷቸው በስህተት ማስታወሻ ውስጥ ተቀምጠዋል።"),
                                modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
