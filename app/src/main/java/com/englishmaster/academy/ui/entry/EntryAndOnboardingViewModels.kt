package com.englishmaster.academy.ui.entry

import com.englishmaster.academy.core.common.Accent
import com.englishmaster.academy.core.common.AppResult
import com.englishmaster.academy.core.common.AppThemePalette
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.LearningMode
import com.englishmaster.academy.core.common.ThemeMode
import com.englishmaster.academy.core.common.UiLanguage
import com.englishmaster.academy.core.datastore.AppPreferences
import com.englishmaster.academy.data.repository.LoadedExam
import com.englishmaster.academy.data.repository.resolveActive
import com.englishmaster.academy.data.seed.SeedStatus
import com.englishmaster.academy.di.AppContainer
import com.englishmaster.academy.domain.engine.placement.PlacementResult
import com.englishmaster.academy.domain.model.LearnerProfile
import com.englishmaster.academy.domain.model.Question
import com.englishmaster.academy.ui.util.AcademyViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.lifecycle.viewModelScope

data class AppEntryState(
    val preferences: AppPreferences = AppPreferences(),
    val seed: SeedStatus = SeedStatus(),
    val progressLabel: String = "Preparing offline academy…",
    val profiles: List<LearnerProfile> = emptyList(),
    val activeProfile: LearnerProfile? = null,
    val resolved: Boolean = false
) {
    val needsOnboarding: Boolean get() = resolved && seed.ready && (activeProfile == null || !activeProfile.onboardingCompleted)
}

class AppEntryViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _local = MutableStateFlow(AppEntryState())
    val state: StateFlow<AppEntryState> = combine(
        _local,
        container.preferences.preferences,
        container.learnerRepository.observeProfiles()
    ) { local, prefs, profiles ->
        val active = resolveActive(prefs.activeProfileId, profiles)?.also { resolvedActive ->
            if (prefs.activeProfileId != resolvedActive.id) {
                container.preferences.setActiveProfileId(resolvedActive.id)
            }
        }
        local.copy(preferences = prefs, profiles = profiles, activeProfile = active)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AppEntryState())

    init { startImport() }

    fun startImport() {
        _local.update { it.copy(seed = it.seed.copy(inProgress = true, error = null), resolved = false) }
        launchSafe(onError = { t ->
            _local.update { it.copy(seed = SeedStatus(error = t.message, inProgress = false), resolved = true) }
        }) {
            when (val res = container.seedImporter.ensureImported { label, frac ->
                _local.update { it.copy(progressLabel = label, seed = it.seed.copy(inProgress = true, importedRows = (frac * 100).toInt())) }
            }) {
                is AppResult.Success -> {
                    container.vocabularyRepository.translator() // warm up translator once offline
                    _local.update { it.copy(seed = res.data.copy(inProgress = false), resolved = true) }
                }
                is AppResult.Error -> _local.update {
                    it.copy(seed = SeedStatus(ready = false, inProgress = false, error = res.message), resolved = true)
                }
            }
        }
    }

    fun selectProfile(id: String) = launchSafe { container.learnerRepository.switchProfile(id) }

    fun setTheme(mode: ThemeMode) = launchSafe { container.preferences.setThemeMode(mode) }
    fun setThemePalette(palette: AppThemePalette) = launchSafe { container.preferences.setThemePalette(palette) }
    fun setDynamicColor(enabled: Boolean) = launchSafe { container.preferences.setDynamicColor(enabled) }
    fun setUiLanguage(lang: UiLanguage) = launchSafe { container.preferences.setUiLanguage(lang) }
    fun setLearningMode(mode: LearningMode) = launchSafe { container.preferences.setLearningMode(mode) }
    fun setAccent(accent: Accent) = launchSafe {
        container.preferences.setAccent(accent)
        val p = state.value.activeProfile
        if (p != null) container.learnerRepository.updateProfile(p.copy(preferredAccent = accent))
    }
    fun setTtsRate(rate: Float) = launchSafe { container.preferences.setTtsSpeechRate(rate) }
    fun setTextScale(scale: Float) = launchSafe { container.preferences.setTextScale(scale) }
    fun setAutoPlay(enabled: Boolean) = launchSafe { container.preferences.setAutoPlayAudio(enabled) }
    fun setSoundEffects(enabled: Boolean) = launchSafe { container.preferences.setSoundEffectsEnabled(enabled) }
    fun setReminder(enabled: Boolean, hour: Int, minute: Int, mask: Int) = launchSafe {
        container.preferences.setReminder(enabled, hour, minute, mask)
    }
}

data class OnboardingState(
    val step: Int = 0,
    val displayName: String = "",
    val selectedLevel: CefrLevel = CefrLevel.A1,
    val targetLevel: CefrLevel = CefrLevel.B2,
    val dailyGoalMinutes: Int = 20,
    val accent: Accent = Accent.US,
    val interests: Set<String> = emptySet(),
    val saving: Boolean = false,
    val createdProfile: LearnerProfile? = null,
    val error: String? = null
)

class OnboardingViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(OnboardingState())
    val state: StateFlow<OnboardingState> = _state.asStateFlow()

    val interestOptions = listOf(
        "Everyday conversation", "Work & career", "University & exams", "Travel", "Reading & stories", "Technology & science"
    )

    init {
        launchSafe {
            val prefs = container.preferences.preferences.first()
            _state.update { it.copy(accent = prefs.accent) }
        }
    }

    fun update(block: (OnboardingState) -> OnboardingState) = _state.update(block)
    fun next() = _state.update { it.copy(step = (it.step + 1).coerceAtMost(3), error = null) }
    fun back() = _state.update { it.copy(step = (it.step - 1).coerceAtLeast(0), error = null) }
    fun toggleInterest(item: String) = _state.update { s ->
        s.copy(interests = if (item in s.interests) s.interests - item else s.interests + item)
    }

    fun finishDirect(onDone: (LearnerProfile) -> Unit) {
        val s = _state.value
        if (s.saving) return
        if (s.displayName.trim().isBlank()) {
            _state.update { it.copy(step = 0, error = "Please enter your name (or a nickname) to continue.") }
            return
        }
        _state.update { it.copy(saving = true) }
        launchSafe(onError = { t -> _state.update { st -> st.copy(saving = false, error = t.message) } }) {
            val profile = container.learnerRepository.createProfile(
                displayName = s.displayName, level = s.selectedLevel, targetLevel = s.targetLevel,
                dailyGoalMinutes = s.dailyGoalMinutes, dailyXpGoal = s.dailyGoalMinutes * 3,
                accent = s.accent, interests = s.interests.toList()
            )
            container.preferences.setAccent(s.accent)
            container.learnerRepository.evaluateAchievements(profile.id)
            _state.update { it.copy(saving = false, createdProfile = profile) }
            onDone(profile)
        }
    }

    fun finishWithPlacement(result: PlacementResult, placement: PlacementUiState, onDone: (LearnerProfile) -> Unit) {
        val s = _state.value
        if (s.saving) return
        _state.update { it.copy(saving = true, error = null) }
        launchSafe(onError = { t ->
            _state.update { st -> st.copy(saving = false, error = t.message ?: "Could not save placement") }
            notifyUser(t.message ?: "Could not save placement")
        }) {
            val profile = container.learnerRepository.createProfile(
                displayName = s.displayName.ifBlank { "Learner" },
                level = result.recommendedLevel,
                targetLevel = if (s.targetLevel.rank >= result.recommendedLevel.rank) s.targetLevel else result.recommendedLevel.next ?: result.recommendedLevel,
                dailyGoalMinutes = s.dailyGoalMinutes, dailyXpGoal = s.dailyGoalMinutes * 3,
                accent = s.accent, interests = s.interests.toList(),
                placementScore = result.overallPercent
            )
            container.preferences.setAccent(s.accent)
            val exam = placement.loaded?.exam
            if (exam != null) {
                container.learnerRepository.submitExamAttempt(
                    profile.id, exam, placement.startedAt, placement.answers,
                    placement.loaded.questions, baseXp = 50
                )
                container.studyRepository.recordMistakes(profile.id, placement.loaded.questions, placement.answers, "PLACEMENT")
            }
            container.learnerRepository.evaluateAchievements(profile.id)
            _state.update { it.copy(saving = false, createdProfile = profile) }
            onDone(profile)
        }
    }
}

data class PlacementUiState(
    val loading: Boolean = true,
    val loaded: LoadedExam? = null,
    val index: Int = 0,
    val answers: Map<String, String> = emptyMap(),
    val startedAt: Long = 0L,
    val submitting: Boolean = false,
    val result: PlacementResult? = null,
    val saved: Boolean = false,
    val error: String? = null
) {
    val currentQuestion: Question? get() = loaded?.questions?.getOrNull(index)
    val total: Int get() = loaded?.questions?.size ?: 0
}

class PlacementViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(PlacementUiState())
    val state: StateFlow<PlacementUiState> = _state.asStateFlow()

    init { load() }

    fun load() = launchSafe(onError = { t -> _state.update { it.copy(loading = false, error = t.message) } }) {
        val loaded = container.assessmentRepository.loadPlacement()
        _state.update {
            it.copy(
                loading = false, loaded = loaded, startedAt = container.clock.nowMillis(),
                error = if (loaded == null) "Placement test pack is not available." else null
            )
        }
    }

    fun answer(questionId: String, option: String) = _state.update { s ->
        s.copy(answers = s.answers + (questionId to option))
    }
    fun goTo(index: Int) = _state.update { s ->
        s.copy(index = index.coerceIn(0, (s.total - 1).coerceAtLeast(0)))
    }
    fun next() = goTo(_state.value.index + 1)
    fun prev() = goTo(_state.value.index - 1)

    fun submit(profileId: String?, onSaved: () -> Unit) {
        val s = _state.value
        if (s.submitting) return
        val loaded = s.loaded ?: return
        _state.update { it.copy(submitting = true) }
        launchSafe(onError = { t -> _state.update { st -> st.copy(submitting = false, error = t.message) } }) {
            val result = container.assessmentRepository.scorePlacement(loaded.questions, s.answers)
            if (profileId != null) {
                container.learnerRepository.applyPlacement(profileId, result.recommendedLevel, result.overallPercent)
                container.assessmentRepository.loadExam(loaded.exam.id)?.let { le ->
                    container.learnerRepository.submitExamAttempt(
                        profileId, le.exam, s.startedAt, s.answers, le.questions, baseXp = 50
                    )
                }
                container.studyRepository.recordMistakes(profileId, loaded.questions, s.answers, "PLACEMENT")
                container.learnerRepository.evaluateAchievements(profileId)
            }
            _state.update { it.copy(submitting = false, result = result, saved = profileId != null) }
            if (profileId != null) onSaved()
        }
    }

    fun applyResultToProfile(onDone: () -> Unit) {
        val s = _state.value
        val res = s.result ?: return
        if (s.saved) { onDone(); return }
        if (s.submitting) return
        _state.update { it.copy(submitting = true, error = null) }
        launchSafe(onError = { t -> _state.update { st -> st.copy(submitting = false, error = t.message) } }) {
            val profile = container.learnerRepository.getActiveProfile()
                ?: container.learnerRepository.createProfile(
                    displayName = "Learner", level = res.recommendedLevel, placementScore = res.overallPercent
                )
            container.learnerRepository.applyPlacement(profile.id, res.recommendedLevel, res.overallPercent)
            container.assessmentRepository.loadExam(s.loaded?.exam?.id.orEmpty())?.let { le ->
                container.learnerRepository.submitExamAttempt(
                    profile.id, le.exam, s.startedAt, s.answers, le.questions, baseXp = 50
                )
            }
            container.studyRepository.recordMistakes(profile.id, s.loaded?.questions.orEmpty(), s.answers, "PLACEMENT")
            container.learnerRepository.evaluateAchievements(profile.id)
            _state.update { it.copy(submitting = false, saved = true) }
            onDone()
        }
    }
}
