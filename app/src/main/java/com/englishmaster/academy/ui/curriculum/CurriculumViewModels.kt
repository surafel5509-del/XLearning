package com.englishmaster.academy.ui.curriculum

import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.ContentTrack
import com.englishmaster.academy.core.database.entity.LevelEntity
import com.englishmaster.academy.data.mapper.amharicBlocks
import com.englishmaster.academy.data.repository.LessonCompletionOutcome
import com.englishmaster.academy.di.AppContainer
import com.englishmaster.academy.domain.model.*
import com.englishmaster.academy.ui.util.AcademyViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class LevelSummary(
    val entity: LevelEntity,
    val completed: Int,
    val total: Int
)

data class LearnHubState(
    val loading: Boolean = true,
    val activeLevel: CefrLevel = CefrLevel.A1,
    val targetLevel: CefrLevel = CefrLevel.B2,
    val levels: List<LevelSummary> = emptyList(),
    val trackCounts: Map<ContentTrack, Int> = emptyMap(),
    val trackProgress: Map<ContentTrack, Pair<Int, Int>> = emptyMap(),
    val nextLesson: Lesson? = null,
    val totalCompletedCore: Int = 0,
    val totalCoreLessons: Int = 0,
    val error: String? = null
) {
    val overallCoreFraction: Float get() =
        if (totalCoreLessons > 0) (totalCompletedCore.toFloat() / totalCoreLessons).coerceIn(0f, 1f) else 0f
}

class LearnHubViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(LearnHubState())
    val state: StateFlow<LearnHubState> = _state.asStateFlow()

    init { refresh() }

    fun refresh() = launchSafe(onError = { t -> _state.update { it.copy(loading = false, error = t.message) } }) {
        val profile = container.learnerRepository.getActiveProfile() ?: return@launchSafe
        val levels = container.contentRepository.observeLevels().first()
        val allProgress = container.learnerRepository.observeAllLessonProgress(profile.id).first()
        val summaries = levels.map { lv ->
            LevelSummary(
                entity = lv,
                completed = container.learnerRepository.countCompletedCoreLessons(profile.id, CefrLevel.fromCode(lv.code)),
                total = container.contentRepository.countCoreLessons(CefrLevel.fromCode(lv.code))
            )
        }
        val trackLessons = ContentTrack.entries.filter { it != ContentTrack.CORE }.associateWith { t ->
            container.contentRepository.observeTrackLessons(t).first()
        }
        val tracks = trackLessons.mapValues { (_, ls) -> ls.size }
        val trackProgress = trackLessons.mapValues { (_, ls) ->
            ls.count { allProgress[it.id]?.status == ProgressStatus.COMPLETED } to ls.size
        }
        val next = container.contentRepository.getRecommendedLesson(profile.id, profile.currentLevel)
        _state.update {
            it.copy(
                loading = false,
                activeLevel = profile.currentLevel,
                targetLevel = profile.targetLevel,
                levels = summaries,
                trackCounts = tracks,
                trackProgress = trackProgress,
                nextLesson = next,
                totalCompletedCore = summaries.sumOf { s -> s.completed },
                totalCoreLessons = summaries.sumOf { s -> s.total },
                error = null
            )
        }
    }
}

data class LevelMapState(
    val loading: Boolean = true,
    val level: CefrLevel = CefrLevel.A1,
    val levelEntity: LevelEntity? = null,
    val units: List<CourseUnit> = emptyList(),
    val lessons: List<Lesson> = emptyList(),
    val progress: Map<String, LessonProgress> = emptyMap(),
    val passedUnitExamIds: Set<String> = emptySet(),
    val finalExam: Exam? = null,
    val finalPassed: Boolean = false,
    val totalXp: Long = 0L,
    val currentStreak: Int = 0,
    val dailyXpGoal: Int = 50,
    val error: String? = null
) {
    fun lessonsFor(unit: CourseUnit): List<Lesson> = lessons.filter { it.unitId == unit.id }
    val completedCount: Int get() = lessons.count { progress[it.id]?.status == ProgressStatus.COMPLETED }
    val levelXpEarned: Int get() = progress.values.sumOf { it.xpEarned.coerceAtLeast(0) }
}

class LevelMapViewModel(container: AppContainer, private val levelCode: String) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(LevelMapState(level = CefrLevel.fromCode(levelCode)))
    val state: StateFlow<LevelMapState> = _state.asStateFlow()

    init { observe() }

    fun observe() = launchSafe(onError = { t -> _state.update { it.copy(loading = false, error = t.message) } }) {
        val profile = container.learnerRepository.getActiveProfile() ?: return@launchSafe
        val lv = CefrLevel.fromCode(levelCode)
        val units = container.contentRepository.observeUnits(lv).first()
        val levelEntity = container.contentRepository.getLevel(lv.code)
        val exams = container.contentRepository.getAllExams()
        val finalExam = exams.firstOrNull { it.level == lv && it.kind.name == "LEVEL_FINAL" && it.id == "exam_final_${lv.code.lowercase()}" }
        val attempts = container.learnerRepository.observeExamAttempts(profile.id).first().filter { it.passed }.map { it.examId }.toSet()
        combine(
            container.contentRepository.observeLessons(lv, ContentTrack.CORE),
            container.learnerRepository.observeAllLessonProgress(profile.id)
        ) { lessons, progress -> lessons to progress }.collect { (lessons, progress) ->
            val freshProfile = container.learnerRepository.getActiveProfile() ?: profile
            _state.update {
                it.copy(
                    loading = false, level = lv, levelEntity = levelEntity, units = units, lessons = lessons,
                    progress = progress, passedUnitExamIds = attempts,
                    finalExam = finalExam, finalPassed = finalExam?.id in attempts,
                    totalXp = freshProfile.totalXp, currentStreak = freshProfile.currentStreak,
                    dailyXpGoal = freshProfile.dailyXpGoal
                )
            }
        }
    }
}

data class TrackState(
    val loading: Boolean = true,
    val track: ContentTrack,
    val lessons: List<Lesson> = emptyList(),
    val progress: Map<String, LessonProgress> = emptyMap(),
    val finalExam: Exam? = null
)

class TrackViewModel(container: AppContainer, trackName: String) : AcademyViewModel(container) {
    private val track = ContentTrack.fromName(trackName)
    private val _state = MutableStateFlow(TrackState(track = track))
    val state: StateFlow<TrackState> = _state.asStateFlow()

    init {
        launchSafe {
            val profile = container.learnerRepository.getActiveProfile()
            val finalExam = container.contentRepository.getAllExams().firstOrNull { it.id == "exam_track_${track.name.lowercase()}_final" }
            val lessonsFlow = container.contentRepository.observeTrackLessons(track)
            val progressFlow = if (profile != null) container.learnerRepository.observeAllLessonProgress(profile.id) else flowOf(emptyMap())
            combine(lessonsFlow, progressFlow) { ls, pr -> ls to pr }.collect { (ls, pr) ->
                _state.update { it.copy(loading = false, lessons = ls, progress = pr, finalExam = finalExam) }
            }
        }
    }
}

data class LessonDetailState(
    val loading: Boolean = true,
    val lesson: Lesson? = null,
    val amharicBlocks: List<ContentBlock> = emptyList(),
    val grammarTopics: List<GrammarTopic> = emptyList(),
    val vocabWords: List<VocabWord> = emptyList(),
    val questions: List<Question> = emptyList(),
    val progress: LessonProgress? = null,
    val answers: Map<String, String> = emptyMap(),
    val elapsedSeconds: Long = 0L,
    val submitting: Boolean = false,
    val outcome: LessonCompletionOutcome? = null,
    val error: String? = null
) {
    val answeredCount: Int get() = answers.size
    val canSubmit: Boolean get() = questions.isEmpty() || answeredCount == questions.size
}

class LessonDetailViewModel(container: AppContainer, private val lessonId: String) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(LessonDetailState())
    val state: StateFlow<LessonDetailState> = _state.asStateFlow()
    private var profileId: String? = null
    private var timerJob: Job? = null

    init { load() }

    fun load() = launchSafe(onError = { t -> _state.update { it.copy(loading = false, error = t.message) } }) {
        val lesson = container.contentRepository.getLesson(lessonId)
        if (lesson == null) {
            _state.update { it.copy(loading = false, error = "Lesson not found.") }
            return@launchSafe
        }
        val profile = container.learnerRepository.getActiveProfile()
        profileId = profile?.id
        val entity = container.contentRepository.getLessonEntity(lessonId)
        val grammar = container.contentRepository.getGrammarTopics(lesson.grammarTopicIds)
        val vocab = container.vocabularyRepository.getWords(lesson.vocabWordIds)
        val questions = container.contentRepository.getQuestionsForOwner(lessonId).let { owned ->
            if (owned.isNotEmpty()) owned else container.contentRepository.getQuestions(lesson.exerciseQuestionIds)
        }
        val progress = if (profile != null) container.learnerRepository.getLessonProgress(profile.id, lessonId) else null
        if (profile != null) container.learnerRepository.markLessonOpened(profile.id, lesson)

        _state.update {
            it.copy(
                loading = false, lesson = lesson, amharicBlocks = entity?.amharicBlocks().orEmpty(),
                grammarTopics = grammar, vocabWords = vocab, questions = questions, progress = progress
            )
        }
        startTimer()
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                val s = _state.value
                if (s.outcome != null) break
                val nextElapsed = s.elapsedSeconds + 1
                _state.update { it.copy(elapsedSeconds = nextElapsed) }
                val pid = profileId
                if (pid != null && nextElapsed % 30L == 0L) {
                    val total = s.questions.size
                    val fraction = if (total > 0) 0.4f + 0.55f * (s.answeredCount.toFloat() / total) else 0.75f
                    runCatching { container.learnerRepository.saveLessonDraftTime(pid, lessonId, 30L, fraction) }
                }
            }
        }
    }

    fun answer(questionId: String, ans: String) {
        _state.update { it.copy(answers = it.answers + (questionId to ans)) }
        val pid = profileId ?: return
        val q = _state.value.questions.firstOrNull { it.id == questionId } ?: return
        if (!q.isCorrect(ans)) {
            launchSafe { container.studyRepository.recordMistake(pid, q, ans, "LESSON") }
        } else {
            launchSafe { container.studyRepository.resolveIfCorrect(pid, q, ans) }
        }
    }

    fun playWord(w: VocabWord) = playTextOrAsset(w.bundledAudioUs, w.bundledAudioGb, w.word)

    fun submit(onCompleted: () -> Unit = {}) {
        val s = _state.value
        val lesson = s.lesson ?: return
        val pid = profileId
        if (pid == null) { notifyUser("Create a learner profile first."); return }
        if (!s.canSubmit) { notifyUser("Answer all ${s.questions.size} exercises before finishing."); return }
        _state.update { it.copy(submitting = true) }
        launchSafe(onError = { t -> _state.update { st -> st.copy(submitting = false, error = t.message) } }) {
            val correct = s.questions.count { q -> q.isCorrect(s.answers[q.id]) }
            val outcome = container.learnerRepository.completeLesson(
                pid, lesson, correct, s.questions.size, s.elapsedSeconds.coerceAtLeast(60L)
            )
            container.studyRepository.addLessonWordsToSrs(pid, s.vocabWords.map { it.id }, limit = 10)
            val refreshed = container.learnerRepository.getLessonProgress(pid, lessonId)
            _state.update { it.copy(submitting = false, outcome = outcome, progress = refreshed) }
            onCompleted()
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        super.onCleared()
    }
}
