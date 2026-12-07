package com.englishmaster.academy.ui.home

import androidx.lifecycle.viewModelScope
import com.englishmaster.academy.di.AppContainer
import com.englishmaster.academy.domain.engine.analytics.FocusSessionPlanner
import com.englishmaster.academy.domain.model.DailyActivityStat
import com.englishmaster.academy.domain.model.LearnerProfile
import com.englishmaster.academy.domain.model.PlanTask
import com.englishmaster.academy.domain.model.StudyPlan
import com.englishmaster.academy.ui.util.AcademyViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class FocusSessionUiState(
    val loading: Boolean = true,
    val profile: LearnerProfile? = null,
    val plan: StudyPlan? = null,
    val currentIndex: Int = 0,
    val elapsedSeconds: Int = 0,
    val running: Boolean = true,
    val started: Boolean = false,
    val finished: Boolean = false,
    val updatingTask: Boolean = false,
    val completedThisSession: Set<String> = emptySet(),
    val todayXp: Long = 0L,
    val dailyXpGoal: Int = 60,
    val error: String? = null
) {
    val tasks: List<PlanTask> get() = plan?.tasks.orEmpty()
    val currentTask: PlanTask? get() = tasks.getOrNull(currentIndex)
    val progress: FocusSessionPlanner.Progress get() = FocusSessionPlanner.progressOf(plan)
    val remainingCount: Int get() = tasks.count { !it.completed }
}

/**
 * Guided runner over today's real [StudyPlan]. Task toggles persist through `AnalyticsRepository`
 * (shared with Home/Stats; guarded so completed tasks are never double-toggled), while in-flight guards prevent double-tap double-writes.
 */
class FocusSessionViewModel(container: AppContainer) : AcademyViewModel(container) {

    private val _state = MutableStateFlow(FocusSessionUiState())
    val state: StateFlow<FocusSessionUiState> = _state.asStateFlow()
    private var ticker: Job? = null
    private var refreshJob: Job? = null

    init {
        refresh(initial = true)
        startTicker()
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                val s = _state.value
                if (s.started && s.running && !s.finished && s.currentTask != null) {
                    _state.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
                }
            }
        }
    }

    /** Reloads plan + today XP (also called on ON_RESUME after returning from a linked activity). */
    fun refresh(initial: Boolean = false) {
        if (_state.value.updatingTask) return
        refreshJob?.cancel()
        refreshJob = launchJob(onError = { t ->
            _state.update { it.copy(loading = false, error = t.message) }
        }) {
            val profile = container.learnerRepository.getActiveProfile()
            if (profile == null) {
                _state.update { it.copy(loading = false, profile = null, plan = null, error = null) }
                return@launchJob
            }
            val dash = container.analyticsRepository.loadDashboard(profile)
            val plan = dash.studyPlan
            val tasks = plan?.tasks.orEmpty()
            _state.update { prev ->
                val progress = FocusSessionPlanner.progressOf(plan)
                val nextIndex = when {
                    initial || !prev.started -> FocusSessionPlanner.initialIndex(tasks)
                    else -> {
                        val currentId = prev.currentTask?.id
                        val retained = tasks.indexOfFirst { it.id == currentId }
                        if (retained >= 0) retained else FocusSessionPlanner.safeIndex(tasks, prev.currentIndex)
                    }
                }
                prev.copy(
                    loading = false,
                    profile = profile,
                    plan = plan,
                    currentIndex = if (nextIndex < 0) 0 else nextIndex,
                    started = if (initial) prev.started else prev.started || !progress.allComplete,
                    finished = tasks.isNotEmpty() && (progress.allComplete || (prev.finished && !initial)),
                    running = if (progress.allComplete) false else prev.running,
                    todayXp = dash.todayStat.totalXp,
                    dailyXpGoal = profile.dailyXpGoal,
                    error = null
                )
            }
        }
    }

    fun togglePause() {
        _state.update { s ->
            if (s.finished || s.currentTask == null) s
            else s.copy(started = true, running = !s.running)
        }
    }

    fun selectTask(index: Int) {
        val s = _state.value
        val safe = FocusSessionPlanner.safeIndex(s.tasks, index)
        if (safe < 0) return
        _state.update {
            it.copy(
                started = true,
                currentIndex = safe,
                finished = if (it.progress.allComplete) it.finished else false
            )
        }
    }

    fun skipCurrent() {
        val s = _state.value
        if (s.updatingTask || s.tasks.isEmpty()) return
        val next = FocusSessionPlanner.skipIndex(s.tasks, s.currentIndex)
        if (next < 0) return
        _state.update { it.copy(started = true, currentIndex = next, finished = false) }
    }

    /** Marks the current task done (if not already) and advances; finishes when no incomplete tasks remain. */
    fun completeCurrentAndAdvance() {
        val s = _state.value
        if (s.updatingTask || s.loading) return
        val profile = s.profile ?: return
        val task = s.currentTask ?: return
        _state.update { it.copy(updatingTask = true, started = true, error = null) }
        launchSafe(onError = { t ->
            _state.update { it.copy(updatingTask = false, error = t.message) }
            notifyUser(t.message ?: "Could not update task")
        }) {
            val fromIndex = s.tasks.indexOfFirst { it.id == task.id }.coerceAtLeast(0)
            val updated = if (!task.completed) container.analyticsRepository.togglePlanTask(profile, task.id) else s.plan
            val tasks = updated?.tasks.orEmpty()
            val prog = FocusSessionPlanner.progressOf(updated)
            val next = FocusSessionPlanner.nextIncompleteIndex(tasks, fromIndex)
            val done = tasks.isNotEmpty() && (prog.allComplete || next < 0)
            val todayStat = container.learnerRepository.observeTodayStats(profile.id).first()
                ?: DailyActivityStat(container.clock.today().toString(), s.todayXp, 0L, 0)
            _state.update { prev ->
                prev.copy(
                    plan = updated ?: prev.plan,
                    currentIndex = if (done || next < 0) prev.currentIndex else next,
                    finished = done,
                    running = !done && prev.running,
                    updatingTask = false,
                    completedThisSession = prev.completedThisSession + task.id,
                    todayXp = todayStat.totalXp
                )
            }
        }
    }

    /** Toggles any queue row (supports undoing an accidental completion) with the same in-flight guard. */
    fun toggleTask(task: PlanTask) {
        val s = _state.value
        if (s.updatingTask || s.loading) return
        val profile = s.profile ?: return
        if (s.tasks.none { it.id == task.id }) return
        _state.update { it.copy(updatingTask = true, started = true) }
        launchSafe(onError = { t ->
            _state.update { it.copy(updatingTask = false, error = t.message) }
            notifyUser(t.message ?: "Could not update task")
        }) {
            val updated = container.analyticsRepository.togglePlanTask(profile, task.id)
            val tasks = updated?.tasks.orEmpty()
            val prog = FocusSessionPlanner.progressOf(updated)
            val wasCompleted = s.tasks.first { it.id == task.id }.completed
            val doneSet = if (!wasCompleted) s.completedThisSession + task.id else s.completedThisSession - task.id
            val currentId = s.currentTask?.id
            val retained = tasks.indexOfFirst { it.id == currentId }
            val nextIdx = when {
                prog.allComplete -> if (retained >= 0) retained else 0
                !wasCompleted && task.id == currentId -> FocusSessionPlanner.nextIncompleteIndex(tasks, s.currentIndex)
                    .takeIf { it >= 0 } ?: (if (retained >= 0) retained else FocusSessionPlanner.initialIndex(tasks))
                retained >= 0 -> retained
                else -> FocusSessionPlanner.initialIndex(tasks)
            }
            _state.update { prev ->
                prev.copy(
                    plan = updated ?: prev.plan,
                    currentIndex = nextIdx.coerceAtLeast(0),
                    finished = tasks.isNotEmpty() && prog.allComplete,
                    running = if (prog.allComplete) false else prev.running,
                    updatingTask = false,
                    completedThisSession = doneSet
                )
            }
        }
    }

    fun resumeRemaining() {
        val s = _state.value
        if (s.updatingTask || s.tasks.isEmpty() || s.progress.allComplete) return
        val idx = FocusSessionPlanner.nextIncompleteIndex(s.tasks, -1)
        if (idx < 0) return
        _state.update {
            it.copy(currentIndex = idx, started = true, finished = false, running = true)
        }
    }

    fun showSummary() {
        val s = _state.value
        if (s.currentTask == null) return
        _state.update { it.copy(finished = true, running = false) }
    }

    override fun onCleared() {
        ticker?.cancel()
        refreshJob?.cancel()
        super.onCleared()
    }
}
