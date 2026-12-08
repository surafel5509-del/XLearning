package com.englishmaster.academy.ui.entry

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.core.common.Accent
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.data.seed.SeedStatus
import com.englishmaster.academy.domain.engine.placement.PlacementResult
import com.englishmaster.academy.domain.model.LearnerProfile
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.illustrations.IllustrationArt
import com.englishmaster.academy.ui.illustrations.rememberIllustrationSnapshot
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.theme.accentColor
import com.englishmaster.academy.ui.theme.badgeContentColor
import com.englishmaster.academy.ui.theme.tr

@Composable
fun SeedLoadingScreen(
    seed: SeedStatus,
    progressLabel: String,
    onRetry: () -> Unit
) {
    val brand = academyBrand
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = Color.Transparent,
                shadowElevation = 6.dp
            ) {
                Box(
                    modifier = Modifier.size(88.dp)
                        .background(Brush.linearGradient(listOf(brand.heroStart, brand.heroEnd))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.School, contentDescription = null, tint = Color.White, modifier = Modifier.size(44.dp))
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(
                "English Master Academy",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                tr("100% Offline · English + አማርኛ", "100% ከመስመር ውጭ · English + አማርኛ"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(28.dp))
            AcademyCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                if (seed.error != null) {
                    ErrorBanner(seed.error, onRetry = onRetry)
                } else {
                    val fraction = (seed.importedRows / 100f).coerceIn(0f, 1f)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            progressLabel, style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                        if (seed.importedRows > 0) {
                            Text(
                                "${seed.importedRows.coerceIn(0, 100)}%",
                                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (seed.importedRows > 0) {
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape))
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        tr(
                            "First launch unpacks 14,600+ words, lessons, audio references and exams into your private on-device database.",
                            "በመጀመሪያ መክፈት 14,600+ ቃላት፣ ትምህርቶችና ፈተናዎች በስልክዎ ውስጥ ብቻ ይዘጋጃሉ።"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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
    val brand = academyBrand
    val stepTitles = listOf(
        tr("Profile", "መገለጫ"),
        tr("Starting level", "የመነሻ ደረጃ"),
        tr("Daily rhythm", "የዕለት እቅድ"),
        tr("Ready", "ዝግጁ")
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(rememberAcademySnackbar(vm)) },
        bottomBar = {
            AcademyBottomActionBar {
                if (state.step < 3) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (state.step > 0) {
                            OutlinedButton(
                                onClick = vm::back,
                                modifier = Modifier.heightIn(min = 50.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) { Text(tr("Back", "ተመለስ")) }
                        }
                        AcademyPrimaryButton(
                            text = tr("Continue", "ቀጥል"),
                            icon = Icons.Default.ArrowForward,
                            onClick = {
                                if (state.step == 0 && state.displayName.isBlank()) {
                                    vm.update { it.copy(error = ui.t("Enter your name or nickname first.", "መጀመሪያ ስምዎን ወይም ልዝብ ስም ያስገቡ።")) }
                                } else vm.next()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = vm::back,
                            enabled = !state.saving,
                            modifier = Modifier.heightIn(min = 50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text(tr("Back", "ተመለስ")) }
                        AcademyPrimaryButton(
                            text = tr("Start learning", "መማር ጀምር"),
                            loading = state.saving,
                            icon = Icons.Default.RocketLaunch,
                            onClick = { vm.finishDirect(onFinished) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedButton(
                        onClick = onTakePlacement,
                        enabled = !state.saving,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Take placement test", "የደረጃ ፈተና ውሰድ"))
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Stepper
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(4) { i ->
                    val active = i <= state.step
                    Box(
                        modifier = Modifier.weight(1f).height(6.dp).clip(CircleShape)
                            .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                    )
                }
            }
            Text(
                tr("Step ${state.step + 1} of 4 · ${stepTitles[state.step]}", "ደረጃ ${state.step + 1} ከ4 · ${stepTitles[state.step]}"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            state.error?.let { ErrorBanner(it) }

            when (state.step) {
                0 -> {
                    Surface(shape = RoundedCornerShape(24.dp), color = Color.Transparent) {
                        Box(
                            Modifier.fillMaxWidth()
                                .background(Brush.linearGradient(listOf(brand.heroStart, brand.heroEnd)))
                                .padding(22.dp)
                        ) {
                            val welcomeArt = rememberIllustrationSnapshot()
                            val welcomeMascot = welcomeArt.mascot("onboarding_welcome")
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    IconBadge(
                                        Icons.Default.School, tint = brand.heroHighlight,
                                        containerColor = Color.White.copy(alpha = 0.15f), size = 46.dp, corner = 14.dp
                                    )
                                    if (welcomeMascot != null) {
                                        IllustrationArt(
                                            item = welcomeMascot,
                                            modifier = Modifier.size(68.dp),
                                            targetPx = 192,
                                            corner = 18.dp,
                                            showHalo = false
                                        )
                                    }
                                }
                                Text(
                                    tr("Welcome! ሰላም!", "እንኳን ደህና መጡ!"),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = brand.onHero, fontWeight = FontWeight.Bold
                                )
                                Text(
                                    tr(
                                        "Build real English from Pre-A1 to C2 with Amharic explanations, offline audio, and honest local tools.",
                                        "ከPre-A1 እስከ C2 በአማርኛ ማብራሪያ፣ ከመስመር ውጭ ድምፆችና በስልክዎ ላይ በሚሰሩ መሣሪያዎች ይማሩ።"
                                    ),
                                    style = MaterialTheme.typography.bodyMedium, color = brand.onHeroMuted
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = state.displayName,
                        onValueChange = { v -> vm.update { it.copy(displayName = v.take(40), error = null) } },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(tr("Your name or nickname", "ስምዎ ወይም ልዝብ ስም")) },
                        leadingIcon = { Icon(Icons.Default.Person, null) },
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OnboardingFeatureRow(
                            Icons.Default.CloudOff, MaterialTheme.colorScheme.secondary,
                            tr("Works 100% offline", "100% ከመስመር ውጭ ይሠራል"),
                            tr("Lessons, dictionary, audio, games and exams need no internet.", "ትምህርቶች፣ መዝገበ ቃላት፣ ድምፅና ፈተናዎች ኢንተርኔት አይፈልጉም።")
                        )
                        OnboardingFeatureRow(
                            Icons.Default.Lock, MaterialTheme.colorScheme.primary,
                            tr("Private on your device", "በስልክዎ ላይ የተጠበቀ"),
                            tr("Your progress stays on this phone with checksum-verified backups.", "እድገትዎ በስልክዎ ላይ ይቆያል፤ በSHA-256 የተረጋገጠ ምትኬ።")
                        )
                        OnboardingFeatureRow(
                            Icons.Default.Translate, MaterialTheme.colorScheme.tertiary,
                            tr("English + አማርኛ", "English + አማርኛ"),
                            tr(
                                "Switch UI language and bilingual or immersive lessons anytime in Settings.",
                                "የመተግበሪያ ቋንቋን እና የትምህርት ዘዴን በSettings ላይ በማንኛውም ጊዜ ይቀይሩ።"
                            )
                        )
                    }
                }
                1 -> {
                    Text(tr("Choose your starting level", "የመነሻ ደረጃዎን ይምረጡ"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        tr(
                            "Pick your best estimate now — you can confirm it with the 35-question placement test on the next step.",
                            "ግምታዊ ደረጃ ይምረጡ — በቀጣዩ ደረጃ በ35 ጥያቄዎች የደረጃ ፈተና ማረጋገጥ ይችላሉ።"
                        ),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    CefrLevel.entries.forEach { lv ->
                        val selected = lv == state.selectedLevel
                        val tint = lv.badgeContentColor()
                        Surface(
                            onClick = { vm.update { it.copy(selectedLevel = lv) } },
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) tint.copy(alpha = if (isDarkSurface()) 0.20f else 0.08f) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                if (selected) 1.8.dp else 1.dp,
                                if (selected) tint else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CefrChip(lv)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        if (ui.isAmharicUi) lv.titleAm else lv.titleEn,
                                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold
                                    )
                                    if (ui.showAmharic && !ui.isAmharicUi) {
                                        Text(lv.titleAm, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        tr("~${lv.targetVocab} words · ~${lv.targetHours}h", "ወደ ${lv.targetVocab} ቃላት · ~${lv.targetHours} ሰዓት"),
                                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    if (selected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }
                }
                2 -> {
                    Text(tr("Set your daily rhythm", "የዕለት ጥናት እቅድዎን ያዘጋጁ"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    AcademyCard {
                        Text(tr("Target level", "የግብ ደረጃ"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        ChipSelectorRow(
                            items = CefrLevel.entries.filter { it.rank >= state.selectedLevel.rank },
                            selected = state.targetLevel,
                            label = { it.shortLabel },
                            onSelect = { lv -> if (lv != null) vm.update { it.copy(targetLevel = lv) } }
                        )
                    }
                    AcademyCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("Daily study goal", "የዕለት ግብ"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(10.dp)) {
                                Text(
                                    tr("${state.dailyGoalMinutes} min/day", "${state.dailyGoalMinutes} ደቂቃ/ቀን"),
                                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                        Slider(
                            value = state.dailyGoalMinutes.toFloat(),
                            onValueChange = { v -> vm.update { it.copy(dailyGoalMinutes = (v / 5f).toInt() * 5) } },
                            valueRange = 10f..60f
                        )
                        ChipSelectorRow(
                            items = listOf(10, 15, 20, 30, 45),
                            selected = state.dailyGoalMinutes,
                            label = { "${it}m" },
                            onSelect = { m -> if (m != null) vm.update { it.copy(dailyGoalMinutes = m) } }
                        )
                    }
                    AcademyCard {
                        Text(tr("Model audio accent", "የድምፅ ተናጋሪ"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Accent.entries.forEach { acc ->
                                val selected = state.accent == acc
                                val flag = if (acc == Accent.US) "🇺🇸" else "🇬🇧"
                                Surface(
                                    onClick = { vm.update { it.copy(accent = acc) } },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(
                                        if (selected) 1.6.dp else 1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    )
                                ) {
                                    Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(flag, style = MaterialTheme.typography.headlineSmall)
                                        Text(acc.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Text(
                                            if (acc == Accent.US) tr("American", "አሜሪካዊ") else tr("British", "ብሪታኒያዊ"),
                                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Text(tr("What would you like to focus on? (optional)", "በምን ላይ ማተኮር ይፈልጋሉ? (አማራጭ)"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    FlowRowCompat(vm.interestOptions, state.interests, vm::toggleInterest)
                }
                3 -> {
                    Text(
                        tr("You're ready, ${state.displayName.trim()}!", "ዝግጁ ነዎት፣ ${state.displayName.trim()}!"),
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold
                    )
                    Text(
                        tr("Your personal dashboard and adaptive daily plan will be created right away.", "የግል ዳሽቦርድዎና የዕለት እቅድዎ ወዲያውኑ ይዘጋጃሉ።"),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AcademyCard(contentPadding = PaddingValues(18.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            SummaryRow(
                                Icons.Default.School, MaterialTheme.colorScheme.primary,
                                tr("Learning path", "የትምህርት መስመር"),
                                "${state.selectedLevel.shortLabel} → ${state.targetLevel.shortLabel}"
                            )
                            SummaryRow(
                                Icons.Default.Schedule, MaterialTheme.colorScheme.secondary,
                                tr("Daily goal", "የዕለት ግብ"),
                                tr("${state.dailyGoalMinutes} min · ${state.dailyGoalMinutes * 3} XP/day", "${state.dailyGoalMinutes} ደቂቃ · ${state.dailyGoalMinutes * 3} XP/ቀን")
                            )
                            SummaryRow(
                                Icons.Default.RecordVoiceOver, MaterialTheme.colorScheme.tertiary,
                                tr("Model voice", "የድምፅ ተናጋሪ"),
                                state.accent.labelEn
                            )
                            if (state.interests.isNotEmpty()) {
                                SummaryRow(
                                    Icons.Default.Interests, MaterialTheme.colorScheme.primary,
                                    tr("Focus topics", "ትኩረቶች"),
                                    state.interests.joinToString(", ")
                                )
                            }
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (isDarkSurface()) 0.55f else 0.6f),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.TipsAndUpdates, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text(
                                tr(
                                    "Not sure about your level? The optional untimed placement test recommends the highest level where you score at least 60% with solid foundations below it.",
                                    "ስለ ደረጃዎ እርግጠኛ አይደሉም? አማራጩ የደረጃ ፈተና ከዝቅተኛ ደረጃዎች ጠንካራ መሠረት ጋር ቢያንስ 60% የሚያስገኙበትን ደረጃ ይመክራል።"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun OnboardingFeatureRow(icon: ImageVector, tint: Color, title: String, body: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon = icon, tint = tint, size = 40.dp, iconSize = 20.dp, corner = 13.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SummaryRow(icon: ImageVector, tint: Color, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        IconBadge(icon = icon, tint = tint, size = 38.dp, iconSize = 19.dp, corner = 12.dp)
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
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
    onApplyOnboarding: ((PlacementResult) -> Unit)? = null,
    onboardingApplying: Boolean = false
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
                    AcademyCard(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                    ) {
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
                    AcademyPrimaryButton(
                        text = tr("Start at ${r.recommendedLevel.shortLabel}", "በ${r.recommendedLevel.shortLabel} ጀምር"),
                        icon = Icons.Default.ArrowForward,
                        onClick = {
                            if (onApplyOnboarding != null) onApplyOnboarding(r) else vm.applyResultToProfile(onFinished)
                        },
                        enabled = !onboardingApplying && !(state.submitting && onApplyOnboarding == null),
                        loading = onboardingApplying || (state.submitting && onApplyOnboarding == null),
                        modifier = Modifier.fillMaxWidth()
                    )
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
