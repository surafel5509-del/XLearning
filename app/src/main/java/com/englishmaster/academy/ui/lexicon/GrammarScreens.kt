package com.englishmaster.academy.ui.lexicon

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.domain.model.GrammarTopic
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.illustrations.CharacterCoachCard
import com.englishmaster.academy.ui.illustrations.CoachTone
import com.englishmaster.academy.ui.illustrations.rememberIllustrationSnapshot
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.tr

@Composable
fun GrammarListScreen(
    vm: GrammarViewModel,
    onBack: (() -> Unit)? = null,
    onOpenTopic: (String) -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val filtersActive = state.level != null || state.category != null
    val activeTone = state.level?.let { levelTone(it) } ?: VibrantTone.VIOLET

    Scaffold(
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        topBar = {
            AcademyTopBar(
                title = tr("Grammar Library (${state.topics.size})", "የሰዋሰው ቤተ መጽሐፍት (${state.topics.size})"),
                subtitle = tr("Rules · formulae · Amharic-transfer mistakes", "ህጎች · ቀመሮች · ከአማርኛ የሚመጡ ስህተቶች"),
                onBack = onBack,
                actions = {
                    val glossSpec = vibrantSpec(VibrantTone.VIOLET)
                    IconButton(onClick = vm::toggleGlossary) {
                        Icon(
                            Icons.Default.Translate,
                            tr("Grammar glossary", "የሰዋሰው ቃላት መዝገብ"),
                            tint = if (state.showGlossary) glossSpec.fill else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.query.isBlank() && !filtersActive) {
                    MarkerHeadline(
                        lead = tr("Master", "ያውቁ"),
                        highlight = tr("grammar", "ሰዋሰውን"),
                        tail = tr("one rule at a time", "አንድ ህግ በአንድ ጊዜ"),
                        tone = activeTone,
                        fontSize = 24.sp,
                        testTag = "grammar_headline"
                    )
                }
                val searchSpec = vibrantSpec(activeTone)
                OutlinedTextField(
                    value = state.query,
                    onValueChange = vm::setQuery,
                    modifier = Modifier.fillMaxWidth().testTag("grammar_search"),
                    placeholder = { Text(tr("Search tenses, conditionals, articles…", "ዘመናት፣ conditionals፣ articles… ፈልግ")) },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = searchSpec.fill) },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            IconButton(onClick = { vm.setQuery("") }) {
                                Icon(Icons.Default.Clear, tr("Clear search", "ፍለጋውን አጽዳ"))
                            }
                        }
                    },
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = searchSpec.fill,
                        unfocusedBorderColor = searchSpec.fill.copy(alpha = 0.45f),
                        focusedContainerColor = searchSpec.soft,
                        unfocusedContainerColor = searchSpec.soft.copy(alpha = 0.55f)
                    ),
                    singleLine = true
                )
                ChipSelectorRow(CefrLevel.entries, state.level, { it.shortLabel }, vm::setLevel, allLabel = tr("All", "ሁሉም"))
                ChipSelectorRow(state.categories, state.category, { it }, vm::setCategory, allLabel = tr("All categories", "ሁሉም ምድብ"))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TonePill(
                        text = tr("${state.filtered.size} topics", "${state.filtered.size} ርዕሶች"),
                        tone = activeTone,
                        icon = Icons.Default.School,
                        testTag = "grammar_count"
                    )
                    Spacer(Modifier.weight(1f))
                    if (state.showGlossary) {
                        Text(
                            tr("Glossary open", "ቃላት መዝገብ ክፍት ነው"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.showGlossary) {
                    item {
                        AnimatedEntrance(key = "grammar_glossary") {
                            val glossSpec = vibrantSpec(VibrantTone.VIOLET)
                            Card(
                                shape = RoundedCornerShape(22.dp),
                                colors = CardDefaults.cardColors(containerColor = glossSpec.soft),
                                border = BorderStroke(1.5.dp, glossSpec.fill.copy(alpha = 0.35f))
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        VibrantIconBadge(icon = Icons.Default.Translate, tone = VibrantTone.VIOLET, size = 40.dp)
                                        Text(
                                            tr("Grammar terms glossary (EN ↔ AM)", "የሰዋሰው ቃላት መዝገብ (EN ↔ AM)"),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                    state.glossary.forEach { g ->
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text("${g.termEn} — ${g.termAm}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            BilingualBlock(g.definitionEn, g.definitionAm, enStyle = MaterialTheme.typography.bodySmall, amStyle = MaterialTheme.typography.bodySmall)
                                            if (g.exampleEn.isNotBlank()) Text("e.g. ${g.exampleEn}", style = MaterialTheme.typography.labelMedium, color = glossSpec.strongInk)
                                            HorizontalDivider(Modifier.padding(top = 6.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (!state.loading && state.filtered.isEmpty()) {
                    item {
                        AnimatedEntrance(key = "grammar_empty") {
                            EmptyStateCard(
                                tr("No grammar topics match", "የሚዛመድ ርዕስ የለም"),
                                tr("Clear filters or try a broader keyword like 'past' or 'modal'.", "ማጣሪያውን አጽዳ ወይም 'past' ወይም 'modal' ብለው ፈልጉ።"),
                                icon = Icons.Default.ManageSearch
                            )
                        }
                    }
                }
                items(state.filtered, key = { it.id }) { t ->
                    AnimatedEntrance(key = t.id) {
                        GrammarTopicCard(t, onOpen = { onOpenTopic(t.id) })
                    }
                }
            }
        }
    }
}

/** Category glyph for a grammar topic; unknown categories fall back to the generic school badge. */
private fun grammarCategoryIcon(category: String): ImageVector {
    val c = category.lowercase()
    return when {
        c.contains("tense") || c.contains("aspect") || c.contains("time") -> Icons.Default.Schedule
        c.contains("conditional") -> Icons.Default.CallSplit
        c.contains("modal") || c.contains("auxiliar") -> Icons.Default.Bolt
        c.contains("preposition") -> Icons.Default.MergeType
        c.contains("pronoun") || c.contains("possess") || c.contains("determiner") -> Icons.Default.People
        c.contains("article") -> Icons.Default.FormatQuote
        c.contains("passive") || c.contains("voice") -> Icons.Default.SwapHoriz
        c.contains("reported") || c.contains("speech") || c.contains("quot") -> Icons.Default.RecordVoiceOver
        c.contains("question") || c.contains("interrog") -> Icons.Default.TipsAndUpdates
        c.contains("punctuat") || c.contains("spelling") || c.contains("mechanic") -> Icons.Default.EditNote
        c.contains("clause") || c.contains("relative") || c.contains("conjunction") -> Icons.Default.Link
        c.contains("compar") || c.contains("degree") -> Icons.Default.CompareArrows
        c.contains("gerund") || c.contains("infinitive") || c.contains("participle") || c.contains("verb") -> Icons.Default.Repeat
        c.contains("agreement") || c.contains("subject") -> Icons.Default.Rule
        else -> Icons.Default.School
    }
}

@Composable
private fun GrammarTopicCard(t: GrammarTopic, onOpen: () -> Unit) {
    val tone = levelTone(t.level)
    val spec = vibrantSpec(tone)
    Card(
        onClick = onOpen,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, spec.fill.copy(alpha = 0.35f))
    ) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            VibrantIconBadge(icon = grammarCategoryIcon(t.category), tone = tone, size = 48.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TonePill(text = t.level.shortLabel, tone = tone, filled = true)
                    Text(
                        t.category,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = spec.strongInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${t.exerciseQuestionIds.size} ${tr("Qs", "ጥያቄ")}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BilingualBlock(t.titleEn, t.titleAm, enStyle = MaterialTheme.typography.titleMedium, enWeight = FontWeight.ExtraBold)
                Text(
                    t.summaryEn,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                        Icon(
                            if (state.bookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            tr("Bookmark", "ምልክት"),
                            tint = if (state.bookmarked) vibrantSpec(VibrantTone.SUNNY).fill else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        bottomBar = {
            if (t != null && state.questions.isNotEmpty() && !state.finished) {
                Surface(tonalElevation = 3.dp) {
                    ColorfulChunkyButton(
                        text = tr(
                            "Log practice (${state.answers.size}/${state.questions.size})",
                            "ልምምዱን መዝግብ (${state.answers.size}/${state.questions.size})"
                        ),
                        onClick = vm::finishPractice,
                        tone = VibrantTone.GREEN,
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(14.dp),
                        enabled = state.answers.size == state.questions.size,
                        icon = Icons.Default.Check,
                        testTag = "grammar_finish"
                    )
                }
            }
        }
    ) { padding ->
        if (t == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        val tone = levelTone(t.level)
        val heroSpec = vibrantSpec(tone)
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                AnimatedEntrance(key = "grammar_hero_${t.id}") {
                    Card(
                        shape = RoundedCornerShape(26.dp),
                        colors = CardDefaults.cardColors(containerColor = heroSpec.soft, contentColor = heroSpec.onSoft),
                        border = BorderStroke(2.dp, heroSpec.fill.copy(alpha = 0.40f))
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TonePill(text = t.level.shortLabel, tone = tone, filled = true)
                                Text(t.category, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = heroSpec.onSoft)
                            }
                            BilingualBlock(t.titleEn, t.titleAm, enStyle = MaterialTheme.typography.headlineSmall, enWeight = FontWeight.ExtraBold)
                            BilingualBlock(t.summaryEn, t.summaryAm)
                        }
                    }
                }
            }

            itemsIndexed(t.sections) { index, sec ->
                val secTone = questionToneFor(index + 1)
                val secSpec = vibrantSpec(secTone)
                AnimatedEntrance(key = "grammar_section_${t.id}_$index") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.5.dp, secSpec.fill.copy(alpha = 0.30f))
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    Modifier.size(30.dp).clip(CircleShape).background(secSpec.fill),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "${index + 1}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = secSpec.onFill
                                    )
                                }
                                BilingualBlock(
                                    sec.headingEn,
                                    sec.headingAm,
                                    modifier = Modifier.weight(1f),
                                    enStyle = MaterialTheme.typography.titleMedium,
                                    enWeight = FontWeight.ExtraBold
                                )
                            }
                            BilingualBlock(sec.bodyEn, sec.bodyAm)
                            sec.bulletPoints.forEach { bp ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                                    Box(Modifier.padding(top = 7.dp)) {
                                        Box(Modifier.size(7.dp).clip(CircleShape).background(secSpec.fill))
                                    }
                                    Text(bp, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            if (t.explanationAm.isNotBlank() && ui.showAmharic) {
                item {
                    AnimatedEntrance(key = "grammar_amharic_${t.id}") {
                        val amSpec = vibrantSpec(VibrantTone.SKY)
                        Surface(
                            color = amSpec.soft,
                            contentColor = amSpec.onSoft,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.5.dp, amSpec.fill.copy(alpha = 0.35f))
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    VibrantIconBadge(icon = Icons.Default.Translate, tone = VibrantTone.SKY, size = 40.dp)
                                    Text(
                                        tr("Amharic explanation & transfer guide", "በአማርኛ ማብራሪያ እና የስህተት መከላከያ"),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                Text(t.explanationAm, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }

            if (t.formulae.isNotEmpty()) {
                item { SectionHeader(tr("Formulae", "ቀመሮች"), "ቀመሮች") }
                items(t.formulae) { f ->
                    Surface(
                        color = heroSpec.soft.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, heroSpec.fill.copy(alpha = 0.30f))
                    ) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(f.form, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = heroSpec.strongInk)
                            Text(f.structureEn, style = MaterialTheme.typography.titleSmall, fontFamily = FontFamily.Monospace)
                            if (f.exampleEn.isNotBlank()) Text("e.g. ${f.exampleEn}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            if (t.examples.isNotEmpty()) {
                item { SectionHeader(tr("Examples", "ምሳሌዎች"), "ምሳሌዎች") }
                items(t.examples) { ex ->
                    val exSpec = vibrantSpec(VibrantTone.GREEN)
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.5.dp, exSpec.fill.copy(alpha = 0.30f))
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                BilingualBlock(ex.en, ex.am)
                                if (ex.noteEn.isNotBlank()) Text(ex.noteEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { vm.playAssetOrText(null, ex.en) }) {
                                Box(
                                    Modifier.size(40.dp).clip(CircleShape).background(exSpec.soft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.VolumeUp, "Speak example", tint = exSpec.onSoft, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }

            if (t.commonMistakes.isNotEmpty()) {
                item { SectionHeader(tr("Common mistakes (Amharic transfer)", "ተልሳሳ ስህተቶች"), "ተልሳሳ ስህተቶች") }
                item {
                    AnimatedEntrance(key = "grammar_coach_${t.id}") {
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
                    val badSpec = vibrantSpec(VibrantTone.CORAL)
                    val goodSpec = vibrantSpec(VibrantTone.GREEN)
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f))
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(color = badSpec.soft, contentColor = badSpec.onSoft, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Close, null, tint = badSpec.strongInk, modifier = Modifier.size(18.dp))
                                    Text(m.wrong, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            Surface(color = goodSpec.soft, contentColor = goodSpec.onSoft, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Check, null, tint = goodSpec.strongInk, modifier = Modifier.size(18.dp))
                                    Text(m.correct, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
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
                    AnimatedEntrance(key = "grammar_done_${t.id}") {
                        val doneSpec = vibrantSpec(VibrantTone.GREEN)
                        Surface(
                            color = doneSpec.soft,
                            contentColor = doneSpec.onSoft,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.5.dp, doneSpec.fill.copy(alpha = 0.35f))
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                VibrantIconBadge(icon = Icons.Default.EmojiEvents, tone = VibrantTone.GREEN, size = 44.dp, filled = true)
                                Text(
                                    tr(
                                        "Logged: ${state.correct}/${state.questions.size} correct. Unresolved misses are saved in your Mistake Notebook.",
                                        "ተመዝግቧል፦ ${state.correct}/${state.questions.size} ትክክል። የተሳሳቷቸው በስህተት ማስታወሻ ውስጥ ተቀምጠዋል።"
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
