package com.englishmaster.academy.ui.more

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishmaster.academy.core.common.*
import com.englishmaster.academy.core.notifications.ReminderScheduler
import com.englishmaster.academy.domain.model.LearnerProfile
import com.englishmaster.academy.ui.components.*
import com.englishmaster.academy.ui.theme.academyBrand
import com.englishmaster.academy.ui.theme.LocalAcademyUi
import com.englishmaster.academy.ui.theme.paletteSwatches
import com.englishmaster.academy.ui.theme.tr
import java.time.DayOfWeek

@Composable
fun SettingsScreen(
    vm: SettingsViewModel,
    onBack: () -> Unit,
    onPlacement: () -> Unit,
    onProfiles: () -> Unit,
    onBackup: () -> Unit
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val p = s.prefs
    val prof = s.profile
    val ctx = LocalContext.current
    val snackbarHost = remember { SnackbarHostState() }
    var showTimePicker by remember { mutableStateOf(false) }
    var goalMinutes by remember(prof?.dailyGoalMinutes) { mutableStateOf((prof?.dailyGoalMinutes ?: 20).toFloat()) }
    LaunchedEffect(Unit) { vm.messages.collect { snackbarHost.showSnackbar(it) } }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.setReminders(granted)
        if (!granted) vm.notifyUser("Notification permission denied — enable it in Android app settings to receive reminders.")
    }
    fun toggleReminders(enable: Boolean) {
        if (enable && Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        else vm.setReminders(enable)
    }

    if (showTimePicker) {
        val tpState = rememberTimePickerState(initialHour = p.reminderHour, initialMinute = p.reminderMinute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(tr("Reminder time", "የማሳሰቢያ ሰዓት")) },
            text = { TimePicker(state = tpState) },
            confirmButton = {
                Button(onClick = {
                    vm.setReminders(true, tpState.hour, tpState.minute, p.studyDaysMask)
                    showTimePicker = false
                }) { Text(tr("Save", "አስቀምጥ")) }
            },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text(tr("Cancel", "ሰርዝ")) } }
        )
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHost) }, topBar = { AcademyTopBar(tr("Settings", "ቅንብሮች"), tr("Appearance · language · audio · reminders", "መልክ · ቋንቋ · ድምፅ · ማሳሰቢያ"), onBack = onBack) }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).testTag("settings_root_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { SectionHeader(tr("Appearance & language", "መልክ እና ቋንቋ"), "መልክ እና ቋንቋ") }
            item {
                AnimatedEntrance(key = "SettingsAndProfilesScreens_86") {
                    SettingsGroup {
                        Text(tr("Appearance mode", "የመልክ ሁነታ"), style = MaterialTheme.typography.labelLarge)
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            ThemeMode.entries.forEachIndexed { index, mode ->
                                val label = when (mode) {
                                    ThemeMode.SYSTEM -> tr("System", "ስርዓት")
                                    ThemeMode.LIGHT -> tr("Light", "ብርሃን")
                                    ThemeMode.DARK -> tr("Dark", "ጨለማ")
                                }
                                SegmentedButton(
                                    selected = p.themeMode == mode,
                                    onClick = { vm.setTheme(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(index = index, count = ThemeMode.entries.size),
                                    modifier = Modifier.testTag("theme_mode_${mode.name}"),
                                    icon = {
                                        Icon(
                                            when (mode) {
                                                ThemeMode.SYSTEM -> Icons.Default.BrightnessAuto
                                                ThemeMode.LIGHT -> Icons.Default.LightMode
                                                ThemeMode.DARK -> Icons.Default.DarkMode
                                            },
                                            contentDescription = null, modifier = Modifier.size(16.dp)
                                        )
                                    }
                                ) { Text(label, maxLines = 1) }
                            }
                        }
                        val dynamicAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                        if (dynamicAvailable) {
                            SettingSwitch(
                                tr("Material You dynamic colors", "የAndroid ተለዋዋጭ ቀለሞች"),
                                p.dynamicColor, vm::setDynamicColor,
                                modifier = Modifier.testTag("dynamic_color_switch")
                            )
                        }
                        SettingSwitch(
                            tr("Reduce motion & celebrations", "እንቅስቃሴ እና ምስጋና ቀንስ"),
                            p.reduceMotion, vm::setReduceMotion,
                            modifier = Modifier.testTag("reduce_motion_switch")
                        )
                        val paletteEnabled = !dynamicAvailable || !p.dynamicColor
                        Text(
                            tr("Color theme", "የቀለም ገጽታ"),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (paletteEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        AppThemePalette.entries.forEach { palette ->
                            val selected = p.themePalette == palette && paletteEnabled
                            Surface(
                                onClick = { if (paletteEnabled) vm.setThemePalette(palette) },
                                modifier = Modifier.fillMaxWidth().testTag("palette_${palette.name}"),
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = androidx.compose.foundation.BorderStroke(
                                    if (selected) 1.6.dp else 1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        paletteSwatches(palette).forEach { swatch ->
                                            Box(
                                                Modifier.size(16.dp).clip(CircleShape).background(swatch)
                                            )
                                        }
                                    }
                                    Text(
                                        if (LocalAcademyUi.current.isAmharicUi) palette.labelAm else palette.labelEn,
                                        style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                        color = if (paletteEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (selected) {
                                        Icon(
                                            Icons.Default.CheckCircle, contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Text(tr("UI language", "የቅንብሮች ቋንቋ"), style = MaterialTheme.typography.labelLarge)
                        ChipSelectorRow(UiLanguage.entries, p.uiLanguage, { it.nativeLabel }, { l -> l?.let(vm::setLanguage) })
                        Text(tr("Explanations mode", "የማብራሪያ ዘዴ"), style = MaterialTheme.typography.labelLarge)
                        ChipSelectorRow(LearningMode.entries, p.learningMode, { it.labelEn }, { m -> m?.let(vm::setLearningMode) })
                        Text(tr("Text size: ${(p.textScale * 100).toInt()}%", "የፊደል መጠን፦ ${(p.textScale * 100).toInt()}%"), style = MaterialTheme.typography.labelLarge)
                        Slider(value = p.textScale, onValueChange = vm::setTextScale, valueRange = 0.85f..1.4f, steps = 10)
                    }
                }
            }

            item { SectionHeader(tr("Audio & pronunciation", "ድምፅ እና አጠራር"), "ድምፅ") }
            item {
                AnimatedEntrance(key = "SettingsAndProfilesScreens_183") {
                    SettingsGroup {
                        Text(tr("Preferred accent", "የተመረጠ አጠራር"), style = MaterialTheme.typography.labelLarge)
                        ChipSelectorRow(Accent.entries, p.accent, { it.labelEn }, { a -> a?.let(vm::setAccent) })
                        Text(tr("Fallback TTS speed: ${"%.2f".format(p.ttsSpeechRate)}×", "የTTS ፍጥነት፦ ${"%.2f".format(p.ttsSpeechRate)}×"), style = MaterialTheme.typography.labelLarge)
                        Slider(value = p.ttsSpeechRate, onValueChange = vm::setTtsRate, valueRange = 0.6f..1.3f, steps = 6)
                        Text(tr("Applies to device TTS for words/text without a bundled Piper MP3. Listening player speed is controlled in the player.", "ለPiper MP3 የሌላቸው ቃላት በስልክ TTS ላይ ይሠራል።"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = vm::testVoice) { Icon(Icons.Default.VolumeUp, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Test voice", "ድምፅ ፈትሽ")) }
                            OutlinedButton(onClick = { runCatching { ctx.startActivity(vm.ttsSettingsIntent()) }.onFailure { vm.notifyUser("Open Android Settings → Accessibility → Text-to-speech output") } }) {
                                Text(tr("Offline TTS voices", "የTTS ድምፆች"))
                            }
                        }
                        SettingSwitch(tr("Auto-play word audio", "የቃላት ድምፅ በራስ-ሰር"), p.autoPlayAudio, vm::setAutoPlay)
                        SettingSwitch(tr("Interface sound effects", "የቅንብሮች ድምፆች"), p.soundEffectsEnabled, vm::setSoundEffects)
                    }
                }
            }

            if (prof != null) {
                item { SectionHeader(tr("Learning goals (${prof.displayName})", "የትምህርት ግቦች"), "ግቦች") }
                item {
                    AnimatedEntrance(key = "SettingsAndProfilesScreens_203") {
                        SettingsGroup {
                            Text(tr("Current CEFR level", "የአሁን CEFR ደረጃ"), style = MaterialTheme.typography.labelLarge)
                            ChipSelectorRow(CefrLevel.entries, prof.currentLevel, { it.shortLabel }, { l -> l?.let(vm::updateLevel) })
                            OutlinedButton(onClick = onPlacement) { Icon(Icons.Default.Speed, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Retake placement test", "የደረጃ ፈተና ድጋሜ")) }
                            Text(tr("Target level", "ዒላማ ደረጃ"), style = MaterialTheme.typography.labelLarge)
                            ChipSelectorRow(CefrLevel.entries.filter { it != CefrLevel.PRE_A1 }, prof.targetLevel, { it.shortLabel }, { l -> l?.let(vm::updateTargetLevel) })
                            Text(tr("Daily study goal: ${goalMinutes.toInt()} min (~${goalMinutes.toInt() * 3} XP)", "ዕለታዊ ግብ፦ ${goalMinutes.toInt()} ደቂቃ"), style = MaterialTheme.typography.labelLarge)
                            Slider(value = goalMinutes, onValueChange = { goalMinutes = it }, onValueChangeFinished = { vm.updateGoals(goalMinutes.toInt(), goalMinutes.toInt() * 3) }, valueRange = 5f..90f, steps = 16)
                        }
                    }
                }
            }

            item { SectionHeader(tr("Offline study reminders", "የጥናት ማሳሰቢያዎች"), "ማሳሰቢያዎች") }
            item {
                AnimatedEntrance(key = "SettingsAndProfilesScreens_217") {
                    SettingsGroup {
                        SettingSwitch(
                            tr("Daily study reminder (${String.format("%02d:%02d", p.reminderHour, p.reminderMinute)})", "የጥናት ማሳሰቢያ (${String.format("%02d:%02d", p.reminderHour, p.reminderMinute)})"),
                            p.remindersEnabled, ::toggleReminders
                        )
                        OutlinedButton(onClick = { showTimePicker = true }) {
                            Icon(Icons.Default.Schedule, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Change time", "ሰዓት ቀይር"))
                        }
                        Text(tr("Study days", "የጥናት ቀናት"), style = MaterialTheme.typography.labelLarge)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            DayOfWeek.values().forEach { day ->
                                val bit = ReminderScheduler.bitFor(day)
                                val on = (p.studyDaysMask and bit) != 0
                                FilterChip(
                                    selected = on,
                                    onClick = { vm.setReminders(p.remindersEnabled, p.reminderHour, p.reminderMinute, p.studyDaysMask xor bit) },
                                    label = { Text(day.name.take(2)) }
                                )
                            }
                        }
                        Text(tr("Scheduled locally with AlarmManager; survives reboot. Tapping a reminder opens your daily plan.", "በስልኩ ላይ ታቅዷል፤ ስልኩ ከተዘጋ ተከፍቶም ይቀጥላል።"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item { SectionHeader(tr("Data & profiles", "መረጃና መገለጫዎች"), "መረጃ") }
            item {
                AnimatedEntrance(key = "SettingsAndProfilesScreens_243") {
                    SettingsGroup {
                        OutlinedButton(onClick = onProfiles, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.People, null); Spacer(Modifier.width(8.dp)); Text(tr("Manage learner profiles", "መገለጫዎችን አስተዳድር")) }
                        OutlinedButton(onClick = onBackup, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Backup, null); Spacer(Modifier.width(8.dp)); Text(tr("Backup & restore progress", "ምትኬ እና መመለስ")) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    AcademyCard(contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    // Full-row switch target (label + indicator act as one control); Switch defers clicks to the row so
    // taps anywhere on the setting toggle it exactly once and accessibility exposes a single Role.Switch node.
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
fun ProfilesScreen(
    vm: ProfilesViewModel,
    onBack: () -> Unit,
    onNoProfiles: () -> Unit
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    var showCreate by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<LearnerProfile?>(null) }
    var deleteTarget by remember { mutableStateOf<LearnerProfile?>(null) }
    LaunchedEffect(Unit) { vm.messages.collect { snackbarHost.showSnackbar(it) } }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        var level by remember { mutableStateOf(CefrLevel.A1) }
        var target by remember { mutableStateOf(CefrLevel.B2) }
        var minutes by remember { mutableStateOf(20f) }
        var accent by remember { mutableStateOf(Accent.US) }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text(tr("Add learner profile", "አዲስ መገለጫ")) },
            text = {
                Column(Modifier.heightIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text(tr("Name", "ስም")) }, singleLine = true)
                    Text(tr("Starting level", "መነሻ ደረጃ"), style = MaterialTheme.typography.labelMedium)
                    ChipSelectorRow(CefrLevel.entries, level, { it.shortLabel }, { l -> l?.let { level = it } })
                    Text(tr("Target level", "ዒላማ"), style = MaterialTheme.typography.labelMedium)
                    ChipSelectorRow(CefrLevel.entries.filter { it != CefrLevel.PRE_A1 }, target, { it.shortLabel }, { l -> l?.let { target = it } })
                    Text(tr("Accent", "አጠራር"), style = MaterialTheme.typography.labelMedium)
                    ChipSelectorRow(Accent.entries, accent, { it.name }, { a -> a?.let { accent = it } })
                    Text("${minutes.toInt()} min/day", style = MaterialTheme.typography.labelMedium)
                    Slider(minutes, { minutes = it }, valueRange = 5f..90f)
                }
            },
            confirmButton = {
                Button(onClick = { vm.create(name, level, target, minutes.toInt(), accent); showCreate = false }, enabled = name.isNotBlank()) { Text(tr("Create & switch", "ፍጠር")) }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text(tr("Cancel", "ሰርዝ")) } }
        )
    }

    renameTarget?.let { target ->
        var name by remember(target.id) { mutableStateOf(target.displayName) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(tr("Rename profile", "ስም ቀይር")) },
            text = { OutlinedTextField(name, { name = it }, singleLine = true) },
            confirmButton = { Button(onClick = { vm.rename(target, name); renameTarget = null }, enabled = name.isNotBlank()) { Text(tr("Save", "አስቀምጥ")) } },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text(tr("Cancel", "ሰርዝ")) } }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            icon = { Icon(Icons.Default.WarningAmber, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(tr("Delete ${target.displayName}?", "${target.displayName}ን ሰርዝ?")) },
            text = { Text(tr("This permanently deletes this profile's XP, streaks, SRS cards, notes, bookmarks & exam history on this device. Export a backup first if needed.", "የዚህን መገለጫ XP፣ ካርዶችና ማስታወሻዎች ሙሉ በሙሉ ይሰርዛል።")) },
            confirmButton = {
                Button(
                    onClick = { vm.delete(target, onNoProfiles); deleteTarget = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(tr("Delete permanently", "ሰርዝ")) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text(tr("Cancel", "ሰርዝ")) } }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
        topBar = {
            AcademyTopBar(tr("Learner Profiles", "የተማሪዎች መገለጫ"), tr("Independent XP, streaks, SRS & notes", "የተለየ XP፣ SRS እና ማስታወሻ"), onBack = onBack,
                actions = { IconButton(onClick = { showCreate = true }) { Icon(Icons.Default.PersonAdd, tr("Add profile", "አዲስ")) } })
        }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(s.profiles, key = { it.id }) { prof ->
                val active = prof.id == s.activeId
                val scheme = MaterialTheme.colorScheme
                val cardBg = if (active) academyBrand.pastelBlue else scheme.surface
                val cardInk = if (active) academyBrand.onPastelBlue else scheme.onSurface
                val subInk = if (active) academyBrand.onPastelBlue else scheme.onSurfaceVariant
                val leadInk = if (active) academyBrand.onPastelBlue else scheme.primary
                val deleteInk = if (active) academyBrand.onPastelBlue else scheme.error
                val borderColor = if (active) scheme.primary.copy(alpha = 0.45f) else scheme.outlineVariant.copy(alpha = 0.7f)
                Card(
                    onClick = { if (!active) vm.switchTo(prof.id) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    border = androidx.compose.foundation.BorderStroke(if (active) 1.6.dp else 1.dp, borderColor),
                    colors = CardDefaults.cardColors(containerColor = cardBg, contentColor = cardInk),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (active) 2.dp else 1.dp)
                ) {
                    ListItem(
                        colors = ListItemDefaults.colors(
                            containerColor = androidx.compose.ui.graphics.Color.Transparent,
                            headlineColor = cardInk,
                            supportingColor = subInk,
                            leadingIconColor = leadInk,
                            trailingIconColor = subInk
                        ),
                        headlineContent = {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(prof.displayName, fontWeight = FontWeight.Bold)
                                if (active) InfoPill(Icons.Default.CheckCircle, tr("Active", "ንቁ"))
                            }
                        },
                        supportingContent = {
                            Text("${prof.currentLevel.shortLabel} → ${prof.targetLevel.shortLabel} · ${prof.totalXp} XP · 🔥${prof.currentStreak}d · ${prof.dailyGoalMinutes} min/day · ${prof.preferredAccent.name}")
                        },
                        leadingContent = { Icon(Icons.Default.AccountCircle, null, modifier = Modifier.size(40.dp), tint = leadInk) },
                        trailingContent = {
                            Row {
                                if (!active) TextButton(onClick = { vm.switchTo(prof.id) }) { Text(tr("Switch", "ቀይር")) }
                                IconButton(onClick = { renameTarget = prof }) { Icon(Icons.Default.Edit, tr("Rename", "አርትዕ")) }
                                IconButton(onClick = { deleteTarget = prof }) { Icon(Icons.Default.DeleteOutline, tr("Delete", "ሰርዝ"), tint = deleteInk) }
                            }
                        }
                    )
                }
            }
        }
    }
}
