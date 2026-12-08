package com.englishmaster.academy.ui.home

import com.englishmaster.academy.data.illustrations.IllustrationCatalogSnapshot
import com.englishmaster.academy.data.repository.DashboardSnapshot
import com.englishmaster.academy.di.AppContainer
import com.englishmaster.academy.domain.model.PlanTask
import com.englishmaster.academy.ui.util.AcademyViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class HomeUiState(
    val loading: Boolean = true,
    val snapshot: DashboardSnapshot? = null,
    val illustrations: IllustrationCatalogSnapshot = IllustrationCatalogSnapshot(),
    val error: String? = null
)

class HomeViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        launchSafe {
            val art = container.illustrationCatalog.load()
            _state.update { it.copy(illustrations = art) }
        }
        refresh()
    }

    fun refresh() = launchSafe(onError = { t -> _state.update { it.copy(loading = false, error = t.message) } }) {
        val profile = container.learnerRepository.getActiveProfile() ?: return@launchSafe
        val snap = container.analyticsRepository.loadDashboard(profile)
        val art = _state.value.illustrations.takeIf { it.isReady } ?: container.illustrationCatalog.load()
        _state.update { it.copy(loading = false, snapshot = snap, illustrations = art, error = null) }
    }

    fun playWordOfDay() {
        val w = _state.value.snapshot?.wordOfDay ?: return
        playTextOrAsset(w.bundledAudioUs, w.bundledAudioGb, w.word)
    }

    private var updatingTask = false

    fun toggleTask(task: PlanTask) {
        val profile = _state.value.snapshot?.profile ?: return
        if (updatingTask) return
        launchSafe {
            updatingTask = true
            try {
                container.analyticsRepository.togglePlanTask(profile, task.id)
                val snap = container.analyticsRepository.loadDashboard(profile)
                _state.update { it.copy(loading = false, snapshot = snap, error = null) }
            } finally {
                updatingTask = false
            }
        }
    }
}
