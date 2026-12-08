package com.englishmaster.academy.ui.more

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.viewModelScope
import com.englishmaster.academy.core.backup.BackupImportMode
import com.englishmaster.academy.core.backup.BackupSummary
import com.englishmaster.academy.core.backup.RestoreOutcome
import com.englishmaster.academy.core.common.*
import com.englishmaster.academy.core.datastore.AppPreferences
import com.englishmaster.academy.core.notifications.ReminderScheduler
import com.englishmaster.academy.data.repository.DashboardSnapshot
import com.englishmaster.academy.data.repository.StatsSnapshot
import com.englishmaster.academy.di.AppContainer
import com.englishmaster.academy.domain.model.*
import com.englishmaster.academy.ui.util.AcademyViewModel
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

// ==================== Stats, Study Plan & Achievements ====================

data class AchievementRow(
    val achievement: Achievement,
    val progress: Int,
    val unlockedAt: Long?
)

data class StatsScreenState(
    val loading: Boolean = true,
    val profile: LearnerProfile? = null,
    val dashboard: DashboardSnapshot? = null,
    val stats: StatsSnapshot? = null,
    val rangeDays: Int = 30,
    val month: YearMonth = YearMonth.now(),
    val achievements: List<AchievementRow> = emptyList(),
    val achievementFilter: String = "ALL",
    val today: LocalDate = LocalDate.of(2000, 1, 1)
)

class StatsViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(StatsScreenState(month = YearMonth.from(container.clock.today()), today = container.clock.today()))
    val state: StateFlow<StatsScreenState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            container.learnerRepository.observeActiveProfile().collect { profile ->
                if (profile != null) {
                    val month = _state.value.month
                    refresh(profile, _state.value.rangeDays, month)
                } else {
                    _state.update { it.copy(loading = false, profile = null, dashboard = null, stats = null) }
                }
            }
        }
    }

    private suspend fun refresh(profile: LearnerProfile, days: Int, month: YearMonth) {
        val dash = runCatching { container.analyticsRepository.loadDashboard(profile) }.getOrNull()
        val stats = runCatching { container.analyticsRepository.loadStats(profile.id, days, month) }.getOrNull()
        val catalog = container.contentRepository.getAchievementCatalog()
        val userRows = container.learnerRepository.observeUserAchievements(profile.id).first().associateBy { it.achievementId }
        val rows = catalog.map { a ->
            val u = userRows[a.id]
            AchievementRow(a, u?.progressValue ?: 0, u?.unlockedAt)
        }
        _state.update { it.copy(loading = false, profile = profile, dashboard = dash, stats = stats, rangeDays = days, month = month, achievements = rows, today = container.clock.today()) }
    }

    fun setRange(days: Int) {
        val p = _state.value.profile ?: return
        _state.update { it.copy(rangeDays = days) }
        launchSafe { refresh(p, days, _state.value.month) }
    }

    fun shiftMonth(delta: Long) {
        val p = _state.value.profile ?: return
        val m = _state.value.month.plusMonths(delta)
        launchSafe { refresh(p, _state.value.rangeDays, m) }
    }

    private var mutatingPlan = false

    fun toggleTask(taskId: String) {
        val p = _state.value.profile ?: return
        if (mutatingPlan) return
        launchSafe {
            mutatingPlan = true
            try {
                container.analyticsRepository.togglePlanTask(p, taskId)
                refresh(p, _state.value.rangeDays, _state.value.month)
            } finally {
                mutatingPlan = false
            }
        }
    }

    fun regeneratePlan() {
        val p = _state.value.profile ?: return
        if (mutatingPlan) return
        launchSafe {
            mutatingPlan = true
            try {
                val todayPlan = container.learnerRepository.getStudyPlan(p.id)
                if (todayPlan != null) container.learnerRepository.saveStudyPlan(todayPlan.copy(generatedBy = "AUTO_REGEN"))
                val dash = container.analyticsRepository.loadDashboard(p)
                container.analyticsRepository.getOrGeneratePlan(p, dash.nextLesson, dash.weaknesses)
                refresh(p, _state.value.rangeDays, _state.value.month)
                notifyUser("Daily study plan refreshed from your current goals & weaknesses")
            } finally {
                mutatingPlan = false
            }
        }
    }

    fun setAchievementFilter(f: String) = _state.update { it.copy(achievementFilter = f) }
}

// ==================== Settings ====================

data class SettingsState(
    val prefs: AppPreferences = AppPreferences(),
    val profile: LearnerProfile? = null,
    val hasNotificationsPermission: Boolean = true,
    val ttsReady: Boolean? = null
)

class SettingsViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(SettingsState())
    val state: StateFlow<SettingsState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                container.preferences.preferences,
                container.learnerRepository.observeActiveProfile()
            ) { prefs, profile -> SettingsState(prefs, profile) }.collect { s -> _state.value = s }
        }
    }

    fun setTheme(mode: ThemeMode) = launchSafe { container.preferences.setThemeMode(mode) }
    fun setThemePalette(palette: AppThemePalette) = launchSafe { container.preferences.setThemePalette(palette) }
    fun setDynamicColor(enabled: Boolean) = launchSafe { container.preferences.setDynamicColor(enabled) }
    fun setReduceMotion(enabled: Boolean) = launchSafe { container.preferences.setReduceMotion(enabled) }
    fun setLanguage(lang: UiLanguage) = launchSafe { container.preferences.setUiLanguage(lang) }
    fun setLearningMode(mode: LearningMode) = launchSafe { container.preferences.setLearningMode(mode) }

    fun setAccent(accent: Accent) = launchSafe {
        container.preferences.setAccent(accent)
        _state.value.profile?.let { container.learnerRepository.updateProfile(it.copy(preferredAccent = accent)) }
    }

    fun setTextScale(scale: Float) = launchSafe { container.preferences.setTextScale(scale) }
    fun setTtsRate(rate: Float) = launchSafe { container.preferences.setTtsSpeechRate(rate) }
    fun setSoundEffects(on: Boolean) = launchSafe { container.preferences.setSoundEffectsEnabled(on) }
    fun setAutoPlay(on: Boolean) = launchSafe { container.preferences.setAutoPlayAudio(on) }

    fun updateLevel(level: CefrLevel) = launchSafe {
        _state.value.profile?.let { p ->
            container.learnerRepository.updateProfile(p.copy(currentLevel = level, targetLevel = if (p.targetLevel.rank < level.rank) level else p.targetLevel))
        }
    }

    fun updateTargetLevel(level: CefrLevel) = launchSafe {
        _state.value.profile?.let { p -> container.learnerRepository.updateProfile(p.copy(targetLevel = level)) }
    }

    fun updateGoals(minutes: Int, xp: Int) = launchSafe {
        _state.value.profile?.let { p -> container.learnerRepository.updateProfile(p.copy(dailyGoalMinutes = minutes, dailyXpGoal = xp)) }
    }

    fun setReminders(enabled: Boolean, hour: Int = _state.value.prefs.reminderHour, minute: Int = _state.value.prefs.reminderMinute, mask: Int = _state.value.prefs.studyDaysMask) {
        launchSafe {
            val effectiveEnabled = enabled && mask != 0
            container.preferences.setReminder(effectiveEnabled, hour, minute, mask)
            if (enabled && mask == 0) {
                notifyUser("Select at least one study day — reminders paused")
                return@launchSafe
            }
            val updated = container.preferences.preferences.first()
            if (effectiveEnabled) ReminderScheduler.reschedule(container.appContext, updated) else ReminderScheduler.cancel(container.appContext)
            notifyUser(if (effectiveEnabled) "Study reminder scheduled (${String.format("%02d:%02d", hour, minute)})" else "Study reminders turned off")
        }
    }

    fun testVoice() {
        playAssetOrText(null, "Welcome to English Master Academy. This is how your offline voice sounds.")
    }

    fun ttsSettingsIntent(): Intent = Intent("com.android.settings.TTS_SETTINGS").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}

// ==================== Multi-Profile Manager ====================

data class ProfilesState(
    val profiles: List<LearnerProfile> = emptyList(),
    val activeId: String? = null,
    val loading: Boolean = true
)

class ProfilesViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(ProfilesState())
    val state: StateFlow<ProfilesState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                container.learnerRepository.observeProfiles(),
                container.preferences.preferences
            ) { list, prefs -> ProfilesState(list, prefs.activeProfileId, false) }.collect { _state.value = it }
        }
    }

    fun switchTo(id: String) = launchSafe {
        container.learnerRepository.switchProfile(id)
        val p = container.learnerRepository.getProfile(id)
        if (p != null) container.preferences.setAccent(p.preferredAccent)
        notifyUser("Switched to ${p?.displayName ?: "profile"}")
    }

    fun create(name: String, level: CefrLevel, target: CefrLevel, minutes: Int, accent: Accent) = launchSafe {
        val p = container.learnerRepository.createProfile(name, level, target, minutes, minutes * 3, accent)
        notifyUser("Profile '${p.displayName}' created and activated")
    }

    fun rename(profile: LearnerProfile, name: String) = launchSafe {
        if (name.isNotBlank()) container.learnerRepository.updateProfile(profile.copy(displayName = name.trim().take(40)))
    }

    fun delete(profile: LearnerProfile, onBecameEmpty: () -> Unit) = launchSafe {
        val count = _state.value.profiles.size
        container.learnerRepository.deleteProfile(profile.id)
        if (count <= 1) onBecameEmpty() else notifyUser("Deleted ${profile.displayName} and their local progress")
    }
}

// ==================== Backup & Restore ====================

data class BackupUiState(
    val busy: Boolean = false,
    val lastSummary: BackupSummary? = null,
    val inspected: BackupSummary? = null,
    val inspectedUri: Uri? = null,
    val lastRestore: RestoreOutcome? = null,
    val error: String? = null,
    val profileCount: Int = 0,
    val recordCount: Int = 0
)

class BackupViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(BackupUiState())
    val state: StateFlow<BackupUiState> = _state.asStateFlow()
    private val mgr = container.backupManager

    init { refreshCounts() }

    fun refreshCounts() = launchSafe {
        val payload = mgr.collectPayload()
        _state.update { it.copy(profileCount = payload.profiles.size, recordCount = payload.totalRecords) }
    }

    fun exportTo(uri: Uri) {
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            when (val r = mgr.exportToUri(uri)) {
                is AppResult.Success -> {
                    _state.update { it.copy(busy = false, lastSummary = r.data) }
                    notifyUser("Backup exported (${r.data.profileCount} profiles, ${r.data.totalRecords} records)")
                }
                is AppResult.Error -> _state.update { it.copy(busy = false, error = r.message) }
            }
        }
    }

    fun buildShareIntent(onReady: (Intent) -> Unit) {
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            when (val r = mgr.createShareIntent()) {
                is AppResult.Success -> {
                    _state.update { it.copy(busy = false) }
                    onReady(r.data)
                }
                is AppResult.Error -> _state.update { it.copy(busy = false, error = r.message) }
            }
        }
    }

    fun inspect(uri: Uri) {
        _state.update { it.copy(busy = true, error = null, inspected = null, inspectedUri = null) }
        viewModelScope.launch {
            when (val r = mgr.inspectUri(uri)) {
                is AppResult.Success -> _state.update { it.copy(busy = false, inspected = r.data, inspectedUri = uri) }
                is AppResult.Error -> _state.update { it.copy(busy = false, error = r.message) }
            }
        }
    }

    fun clearInspected() = _state.update { it.copy(inspected = null, inspectedUri = null) }

    fun restore(mode: BackupImportMode, onDone: () -> Unit) {
        val uri = _state.value.inspectedUri ?: return
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            when (val r = mgr.importFromUri(uri, mode)) {
                is AppResult.Success -> {
                    r.data.activeProfileId?.takeIf { it.isNotBlank() }?.let { container.learnerRepository.switchProfile(it) }
                    val prefs = container.preferences.preferences.first()
                    if (prefs.remindersEnabled) ReminderScheduler.reschedule(container.appContext, prefs)
                    _state.update { it.copy(busy = false, lastRestore = r.data, inspected = null, inspectedUri = null) }
                    refreshCounts()
                    notifyUser("Restored ${r.data.profileCount} profile(s) (${mode.name})")
                    onDone()
                }
                is AppResult.Error -> _state.update { it.copy(busy = false, error = r.message) }
            }
        }
    }
}
