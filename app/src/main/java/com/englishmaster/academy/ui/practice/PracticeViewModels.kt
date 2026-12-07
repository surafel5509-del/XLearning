package com.englishmaster.academy.ui.practice

import androidx.lifecycle.viewModelScope
import com.englishmaster.academy.core.common.*
import com.englishmaster.academy.di.AppContainer
import com.englishmaster.academy.domain.model.*
import com.englishmaster.academy.ui.util.AcademyViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

// ==================== Practice Hub Overview ====================

data class PracticeHubOverviewState(
    val loading: Boolean = true,
    val level: CefrLevel = CefrLevel.A1,
    val targetLevel: CefrLevel = CefrLevel.B2,
    val totalExams: Int = 0,
    val passedExams: Int = 0,
    val attemptedExams: Int = 0,
    val examAttempts: Int = 0,
    val bestScorePercent: Int? = null,
    val passRatePercent: Int? = null,
    val unresolvedMistakes: Int = 0,
    val gamesPlayed: Int = 0,
    val gamesWon: Int = 0,
    val todayXp: Long = 0L,
    val dailyXpGoal: Int = 60,
    val nextExam: Exam? = null
)

class PracticeHubViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(PracticeHubOverviewState())
    val state: StateFlow<PracticeHubOverviewState> = _state.asStateFlow()

    init { refresh() }

    fun refresh() = launchSafe(onError = { t -> _state.update { it.copy(loading = false) }; notifyUser(t.message ?: "Could not load readiness") }) {
        val profile = container.learnerRepository.getActiveProfile() ?: run {
            _state.update { it.copy(loading = false, totalExams = container.contentRepository.getAllExams().count { e -> e.kind != ExamKind.PLACEMENT }) }
            return@launchSafe
        }
        val pid = profile.id
        val exams = container.contentRepository.getAllExams().filter { it.kind != ExamKind.PLACEMENT }
        val examIds = exams.mapTo(HashSet()) { it.id }
        val attempts = container.learnerRepository.observeExamAttempts(pid).first().filter { it.examId in examIds }
        val passedIds = attempts.filter { it.passed }.mapTo(HashSet()) { it.examId }
        val levelExams = exams.filter { it.level == profile.currentLevel }
        val recommended = levelExams.firstOrNull { it.kind == ExamKind.UNIT_TEST && it.id !in passedIds }
            ?: levelExams.firstOrNull { it.kind == ExamKind.LEVEL_FINAL && it.id !in passedIds }
            ?: levelExams.firstOrNull { it.id !in passedIds }
            ?: levelExams.firstOrNull()
            ?: exams.firstOrNull { it.id !in passedIds }
        val today = container.learnerRepository.observeTodayStats(pid).first()
        _state.update {
            it.copy(
                loading = false,
                level = profile.currentLevel,
                targetLevel = profile.targetLevel,
                totalExams = exams.size,
                passedExams = passedIds.size,
                attemptedExams = attempts.map { a -> a.examId }.distinct().size,
                examAttempts = attempts.size,
                bestScorePercent = attempts.maxOfOrNull { a -> a.scorePercent },
                passRatePercent = if (attempts.isNotEmpty()) ((attempts.count { a -> a.passed } * 100) / attempts.size) else null,
                unresolvedMistakes = container.db.studyDao().getUnresolvedMistakes(pid).size,
                gamesPlayed = container.db.learnerDao().countGamesPlayed(pid),
                gamesWon = container.db.learnerDao().countGamesWon(pid),
                todayXp = today?.totalXp ?: 0L,
                dailyXpGoal = profile.dailyXpGoal,
                nextExam = recommended
            )
        }
    }
}

// ==================== Exam Hub ====================

data class ExamListState(
    val kind: ExamKind? = null,
    val level: CefrLevel? = null,
    val exams: List<Exam> = emptyList(),
    val bestAttempts: Map<String, ExamAttempt> = emptyMap(),
    val placementExamId: String? = null,
    val loading: Boolean = true
)

class ExamListViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(ExamListState())
    val state: StateFlow<ExamListState> = _state.asStateFlow()
    private var job: Job? = null

    init { observe() }

    private fun observe() {
        job?.cancel()
        job = viewModelScope.launch {
            val profile = container.learnerRepository.getActiveProfile()
            val all = container.contentRepository.getAllExams()
            val attempts = if (profile != null) container.learnerRepository.observeExamAttempts(profile.id).first() else emptyList()
            val best = attempts.groupBy { it.examId }.mapValues { (_, list) -> list.maxWithOrNull(compareBy({ it.passed }, { it.scorePercent }, { it.finishedAt }))!! }
            _state.update { st ->
                val filtered = all.filter { e ->
                    (st.kind == null || e.kind == st.kind) && (st.level == null || e.level == st.level)
                }
                st.copy(
                    loading = false, exams = filtered, bestAttempts = best,
                    placementExamId = all.firstOrNull { it.kind == ExamKind.PLACEMENT }?.id
                )
            }
        }
    }

    fun setKind(k: ExamKind?) { _state.update { it.copy(kind = k) }; observe() }
    fun setLevel(l: CefrLevel?) { _state.update { it.copy(level = l) }; observe() }
}

// ==================== Timed Exam Runner ====================

data class ExamRunnerState(
    val loading: Boolean = true,
    val exam: Exam? = null,
    val questions: List<Question> = emptyList(),
    val index: Int = 0,
    val answers: Map<String, String> = emptyMap(),
    val flagged: Set<String> = emptySet(),
    val remainingSeconds: Int = 0,
    val started: Boolean = false,
    val submitted: Boolean = false,
    val autoSubmitted: Boolean = false,
    val attempt: ExamAttempt? = null,
    val showReview: Boolean = false
)

class ExamRunnerViewModel(container: AppContainer, private val examId: String) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(ExamRunnerState())
    val state: StateFlow<ExamRunnerState> = _state.asStateFlow()
    private var profileId: String? = null
    private var startedAt: Long = 0L
    private var timerJob: Job? = null

    init {
        launchSafe {
            val loaded = container.assessmentRepository.loadExam(examId) ?: return@launchSafe
            profileId = container.learnerRepository.getActiveProfile()?.id
            _state.update {
                it.copy(
                    loading = false, exam = loaded.exam, questions = loaded.questions,
                    remainingSeconds = loaded.exam.durationMinutes * 60
                )
            }
        }
    }

    fun start() {
        if (_state.value.started) return
        startedAt = container.clock.nowMillis()
        _state.update { it.copy(started = true) }
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                val left = _state.value.remainingSeconds - 1
                if (left <= 0) {
                    _state.update { it.copy(remainingSeconds = 0) }
                    submit(auto = true)
                    break
                } else _state.update { it.copy(remainingSeconds = left) }
            }
        }
    }

    fun answer(questionId: String, ans: String) {
        if (_state.value.submitted) return
        _state.update { it.copy(answers = it.answers + (questionId to ans)) }
    }

    fun toggleFlag() {
        val q = _state.value.questions.getOrNull(_state.value.index) ?: return
        _state.update { s -> s.copy(flagged = if (q.id in s.flagged) s.flagged - q.id else s.flagged + q.id) }
    }

    fun jumpTo(i: Int) = _state.update { s -> s.copy(index = i.coerceIn(0, (s.questions.size - 1).coerceAtLeast(0))) }
    fun next() = jumpTo(_state.value.index + 1)
    fun previous() = jumpTo(_state.value.index - 1)
    fun setReview(show: Boolean) = _state.update { it.copy(showReview = show) }

    fun submit(auto: Boolean = false) {
        val s = _state.value
        val exam = s.exam ?: return
        if (s.submitted) return
        val pid = profileId ?: return notifyUser("Create a profile to record exam attempts.")
        timerJob?.cancel()
        _state.update { it.copy(submitted = true, autoSubmitted = auto) }
        launchSafe {
            val attempt = container.learnerRepository.submitExamAttempt(
                pid, exam, startedAt.takeIf { it > 0 } ?: container.clock.nowMillis(), s.answers, s.questions
            )
            container.studyRepository.recordMistakes(pid, s.questions, s.answers, "EXAM")
            if (exam.kind == ExamKind.PLACEMENT) {
                val res = container.assessmentRepository.scorePlacement(s.questions, s.answers)
                container.learnerRepository.applyPlacement(pid, res.recommendedLevel, res.overallPercent)
                notifyUser("Placement saved: recommended ${res.recommendedLevel.shortLabel}")
            }
            _state.update { it.copy(attempt = attempt) }
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        super.onCleared()
    }
}

// ==================== Custom & Daily Quizzes ====================

enum class QuizSessionKind { CUSTOM, DAILY, WEAKNESS }

data class CustomQuizBuilderState(
    val selectedSkills: Set<Skill> = setOf(Skill.GRAMMAR, Skill.VOCABULARY),
    val selectedLevels: Set<CefrLevel> = emptySet(),
    val questionCount: Int = 10,
    val activeLevel: CefrLevel = CefrLevel.A1
)

data class QuizSessionState(
    val loading: Boolean = true,
    val kind: QuizSessionKind = QuizSessionKind.CUSTOM,
    val title: String = "",
    val questions: List<Question> = emptyList(),
    val index: Int = 0,
    val answers: Map<String, String> = emptyMap(),
    val finished: Boolean = false,
    val correctCount: Int = 0,
    val xpEarned: Int = 0,
    val elapsedSeconds: Int = 0
)

class PracticeQuizViewModel(
    container: AppContainer,
    private val kind: QuizSessionKind = QuizSessionKind.CUSTOM
) : AcademyViewModel(container) {
    private val _builder = MutableStateFlow(CustomQuizBuilderState())
    val builder: StateFlow<CustomQuizBuilderState> = _builder.asStateFlow()
    private val _session = MutableStateFlow(QuizSessionState(kind = kind))
    val session: StateFlow<QuizSessionState> = _session.asStateFlow()
    private var profileId: String? = null
    private var activeLevel: CefrLevel = CefrLevel.A1
    private var timerJob: Job? = null

    init {
        launchSafe {
            val profile = container.learnerRepository.getActiveProfile()
            profileId = profile?.id
            activeLevel = profile?.currentLevel ?: CefrLevel.A1
            _builder.update { it.copy(activeLevel = activeLevel, selectedLevels = setOf(activeLevel)) }
            when (kind) {
                QuizSessionKind.CUSTOM -> _session.update { it.copy(loading = false) }
                QuizSessionKind.DAILY -> startDaily()
                QuizSessionKind.WEAKNESS -> startWeakness()
            }
        }
    }

    fun toggleSkill(skill: Skill) = _builder.update { b ->
        val next = if (skill in b.selectedSkills) b.selectedSkills - skill else b.selectedSkills + skill
        b.copy(selectedSkills = if (next.isEmpty()) setOf(skill) else next)
    }
    fun toggleLevel(level: CefrLevel) = _builder.update { b ->
        val next = if (level in b.selectedLevels) b.selectedLevels - level else b.selectedLevels + level
        b.copy(selectedLevels = if (next.isEmpty()) setOf(level) else next)
    }
    fun setCount(n: Int) = _builder.update { it.copy(questionCount = n.coerceIn(5, 20)) }

    fun startCustom() {
        val b = _builder.value
        launchQuiz("Custom Practice", QuizSessionKind.CUSTOM) {
            container.assessmentRepository.buildCustomQuiz(b.selectedSkills.toList(), b.selectedLevels.toList(), b.questionCount)
        }
    }

    fun startDaily() = launchQuiz("Daily Challenge · ${container.clock.today()}", QuizSessionKind.DAILY) {
        container.assessmentRepository.buildDailyChallenge(activeLevel, 10)
    }

    fun startWeakness() {
        val pid = profileId ?: return notifyUser("Create a profile first.")
        launchQuiz("Weakness Repair Quiz", QuizSessionKind.WEAKNESS) {
            container.assessmentRepository.buildWeaknessQuiz(pid, activeLevel, 8)
        }
    }

    private fun launchQuiz(title: String, k: QuizSessionKind, loader: suspend () -> List<Question>) {
        _session.update { it.copy(loading = true, kind = k, title = title) }
        launchSafe(onError = { t -> _session.update { it.copy(loading = false) }; notifyUser(t.message ?: "Could not build quiz") }) {
            val qs = loader()
            if (qs.isEmpty()) {
                notifyUser("No practice questions available for this filter yet — try more skills/levels.")
                _session.update { it.copy(loading = false, questions = emptyList()) }
                return@launchSafe
            }
            timerJob?.cancel()
            _session.value = QuizSessionState(loading = false, kind = k, title = title, questions = qs)
            timerJob = viewModelScope.launch {
                while (isActive) {
                    delay(1000L)
                    if (!_session.value.finished) _session.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
                }
            }
        }
    }

    fun answer(q: Question, ans: String) {
        val s = _session.value
        if (s.finished || s.answers.containsKey(q.id)) return
        _session.update { it.copy(answers = it.answers + (q.id to ans)) }
        val pid = profileId ?: return
        launchSafe {
            if (q.isCorrect(ans)) container.studyRepository.resolveIfCorrect(pid, q, ans)
            else container.studyRepository.recordMistake(pid, q, ans, if (s.kind == QuizSessionKind.DAILY) "DAILY" else "CUSTOM_QUIZ")
        }
    }

    fun resetToBuilder() {
        timerJob?.cancel()
        _session.value = QuizSessionState(loading = false, kind = QuizSessionKind.CUSTOM)
    }

    fun next() = _session.update { it.copy(index = (it.index + 1).coerceAtMost((it.questions.size - 1).coerceAtLeast(0))) }
    fun previous() = _session.update { it.copy(index = (it.index - 1).coerceAtLeast(0)) }

    fun finish() {
        val s = _session.value
        if (s.finished || s.questions.isEmpty()) return
        timerJob?.cancel()
        val correct = s.questions.count { it.isCorrect(s.answers[it.id]) }
        val pct = (correct * 100) / s.questions.size
        val xp = if (s.kind == QuizSessionKind.DAILY) (10 + correct * 3) else (5 + correct * 2)
        _session.update { it.copy(finished = true, correctCount = correct, xpEarned = xp) }
        val pid = profileId ?: return
        launchSafe {
            container.learnerRepository.recordActivity(
                pid,
                activityType = if (s.kind == QuizSessionKind.DAILY) "DAILY_CHALLENGE" else "CUSTOM_QUIZ",
                skill = if (s.questions.map { it.skill }.distinct().size == 1) s.questions.first().skill else Skill.MIXED,
                refId = if (s.kind == QuizSessionKind.DAILY) "daily-${activeLevel.code}-${container.clock.today()}" else "custom-${container.clock.nowMillis()}",
                title = s.title, xpEarned = xp, durationSeconds = s.elapsedSeconds.coerceAtLeast(30),
                correctCount = correct, totalCount = s.questions.size,
                metadata = mapOf("percent" to pct.toString())
            )
            container.learnerRepository.evaluateAchievements(pid)
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        super.onCleared()
    }
}
