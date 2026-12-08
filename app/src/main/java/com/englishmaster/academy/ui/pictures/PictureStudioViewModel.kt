package com.englishmaster.academy.ui.pictures

import androidx.lifecycle.viewModelScope
import com.englishmaster.academy.core.common.Skill
import com.englishmaster.academy.data.illustrations.IllustrationCatalogSnapshot
import com.englishmaster.academy.di.AppContainer
import com.englishmaster.academy.domain.engine.illustrations.PictureConceptItem
import com.englishmaster.academy.domain.engine.illustrations.PicturePromptMode
import com.englishmaster.academy.domain.engine.illustrations.PictureQuizPlanner
import com.englishmaster.academy.domain.engine.illustrations.PictureRound
import com.englishmaster.academy.domain.engine.illustrations.PictureSessionScore
import com.englishmaster.academy.domain.model.Achievement
import com.englishmaster.academy.domain.model.LearnerProfile
import com.englishmaster.academy.ui.util.AcademyViewModel
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PictureBrowseState(
    val loading: Boolean = true,
    val catalog: IllustrationCatalogSnapshot = IllustrationCatalogSnapshot(),
    val profile: LearnerProfile? = null,
    val masteryByWordId: Map<Long, Int> = emptyMap()
)

@OptIn(ExperimentalCoroutinesApi::class)
class PictureBrowseViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(PictureBrowseState())
    val state: StateFlow<PictureBrowseState> = _state.asStateFlow()
    private val audioCache = ConcurrentHashMap<Long, String?>()

    init {
        launchSafe {
            val snap = container.illustrationCatalog.load()
            _state.update { it.copy(loading = false, catalog = snap) }
            if (snap.error != null) notifyUser("Illustration catalog could not be loaded: ${snap.error}")
        }
        viewModelScope.launch {
            container.learnerRepository.observeActiveProfile()
                .flatMapLatest { profile ->
                    if (profile == null) flowOf(null to emptyMap<Long, Int>())
                    else container.studyRepository.observeAllVocabProgress(profile.id)
                        .map { rows -> (profile to rows.mapValues { (_, vp) -> vp.masteryLevel }) as Pair<LearnerProfile?, Map<Long, Int>> }
                }
                .collect { (profile, mastery) ->
                    _state.update { it.copy(profile = profile, masteryByWordId = mastery) }
                }
        }
    }

    fun speakItem(item: PictureConceptItem, includeAnchorPhrase: Boolean = false) {
        launchSafe {
            if (item.isLetter) {
                val letter = item.choiceLabel
                val phrase = item.anchorWord?.let { w ->
                    when (item.anchorPosition) {
                        "FINAL" -> "$letter. $letter is the last sound in $w."
                        else -> "$letter. $letter is for $w."
                    }
                }
                if (includeAnchorPhrase && phrase != null) {
                    playTextOrAsset(null, null, phrase)
                } else {
                    playTextOrAsset(null, null, letter)
                }
                return@launchSafe
            }
            val us = if (item.hasBundledAudioUs && item.wordId != null) {
                if (audioCache.containsKey(item.wordId)) audioCache[item.wordId]
                else container.vocabularyRepository.getWord(item.wordId)?.bundledAudioUs?.also { audioCache[item.wordId] = it }
            } else null
            playTextOrAsset(us, null, item.speechText)
        }
    }

    fun speakExample(item: PictureConceptItem) {
        if (item.exampleEn.isNotBlank()) playTextOrAsset(null, null, item.exampleEn)
    }
}

enum class PictureQuizPhase { LOADING, PLAYING, REVEALED, FINISHED, EMPTY }

data class MissedPicture(
    val item: PictureConceptItem,
    val chosenLabel: String
)

data class PictureQuizUiState(
    val phase: PictureQuizPhase = PictureQuizPhase.LOADING,
    val categoryKey: String = "mixed",
    val categoryLabelEn: String = "Mixed pictures",
    val categoryLabelAm: String = "ድብልቅ ስዕሎች",
    val profile: LearnerProfile? = null,
    val catalog: IllustrationCatalogSnapshot = IllustrationCatalogSnapshot(),
    val round: PictureRound? = null,
    val selectedConcept: String? = null,
    val results: List<Boolean> = emptyList(),
    val missed: List<MissedPicture> = emptyList(),
    val summary: PictureSessionScore? = null,
    val newlyUnlocked: List<Achievement> = emptyList(),
    val saving: Boolean = false,
    val sessionNumber: Int = 1,
    val autoPlayAudio: Boolean = false
) {
    val correctCount: Int get() = results.count { it }
    val lastAnswerCorrect: Boolean? get() = results.lastOrNull()
    val isLastRound: Boolean get() = round != null && round.roundIndex + 1 >= round.totalRounds
}

@OptIn(ExperimentalCoroutinesApi::class)
class PictureQuizViewModel(
    container: AppContainer,
    private val requestedCategory: String = "mixed"
) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(PictureQuizUiState(categoryKey = requestedCategory.ifBlank { "mixed" }))
    val state: StateFlow<PictureQuizUiState> = _state.asStateFlow()

    private var pool: List<PictureConceptItem> = emptyList()
    private var mastery: Map<Long, Int> = emptyMap()
    private var usedConcepts = mutableSetOf<String>()
    private var startedAtMillis = 0L
    private var advancing = false
    private var saveJob: Job? = null
    private var replayPending = false
    internal val isAdvancing: Boolean get() = advancing || saveJob?.isActive == true
    private val audioCache = ConcurrentHashMap<Long, String?>()

    init {
        viewModelScope.launch {
            container.preferences.preferences.collect { p ->
                _state.update { it.copy(autoPlayAudio = p.autoPlayAudio) }
            }
        }
        viewModelScope.launch {
            container.learnerRepository.observeActiveProfile()
                .flatMapLatest { profile ->
                    if (profile == null) flowOf(null to emptyMap<Long, Int>())
                    else container.studyRepository.observeAllVocabProgress(profile.id)
                        .map { rows -> (profile to rows.mapValues { (_, vp) -> vp.masteryLevel }) as Pair<LearnerProfile?, Map<Long, Int>> }
                }
                .collect { (profile, rows) ->
                    mastery = rows
                    _state.update { it.copy(profile = profile) }
                }
        }
        launchSafe { bootstrap() }
    }

    private suspend fun bootstrap() {
        val snap = container.illustrationCatalog.load()
        val key = requestedCategory.ifBlank { "mixed" }
        val catInfo = snap.categories.firstOrNull { it.key == key }
        pool = if (key == "mixed") {
            // Characters stay out of MCQ grids; every target draws same-category distractors in the planner.
            PictureQuizPlanner.primaryQuizPool(snap.items)
        } else {
            snap.quizPool(key)
        }
        val (labelEn, labelAm) = if (key == "mixed") {
            "Mixed pictures" to "ድብልቅ ስዕሎች"
        } else {
            (catInfo?.labelEn ?: key.replaceFirstChar { it.uppercase() }) to (catInfo?.labelAm ?: key)
        }
        _state.update {
            it.copy(
                catalog = snap,
                categoryKey = key,
                categoryLabelEn = labelEn,
                categoryLabelAm = labelAm
            )
        }
        val activeId = container.preferences.preferences.first().activeProfileId
        val profile = activeId?.let { container.learnerRepository.getProfile(it) }
        if (profile != null) {
            mastery = runCatching {
                container.studyRepository.observeAllVocabProgress(profile.id).first()
                    .mapValues { (_, vp) -> vp.masteryLevel }
            }.getOrElse { mastery }
        }
        _state.update { it.copy(profile = profile ?: it.profile) }
        if (!PictureQuizPlanner.canQuiz(pool)) {
            _state.update { it.copy(phase = PictureQuizPhase.EMPTY) }
            return
        }
        startNewSession(initial = true)
    }

    fun startNewSession(initial: Boolean = false) {
        if (initial) {
            resetSessionState(initial = true)
            return
        }
        val currentPhase = _state.value.phase
        if (currentPhase != PictureQuizPhase.FINISHED && currentPhase != PictureQuizPhase.EMPTY) return
        val pendingSave = saveJob
        if (advancing || (pendingSave != null && pendingSave.isActive)) {
            // Never silently drop a child's "Play again" tap while XP/achievement persistence finishes:
            // queue exactly one replay behind the in-flight save.
            if (replayPending) return
            replayPending = true
            launchJob {
                try {
                    pendingSave?.join()
                } finally {
                    replayPending = false
                }
                resetSessionState(initial = false)
            }
            return
        }
        resetSessionState(initial = false)
    }

    private fun resetSessionState(initial: Boolean) {
        val sessionNo = if (initial) 1 else _state.value.sessionNumber + 1
        usedConcepts = mutableSetOf()
        startedAtMillis = container.clock.nowMillis()
        val seed = sessionSeed(sessionNo)
        val total = minOf(PictureQuizPlanner.DEFAULT_ROUNDS, pool.size)
        val target = PictureQuizPlanner.selectTarget(pool, 0, seed, mastery, usedConcepts)
        if (target == null) {
            _state.update { it.copy(phase = PictureQuizPhase.EMPTY) }
            return
        }
        usedConcepts += target.concept
        val round = runCatching {
            PictureQuizPlanner.buildRound(target, pool, 0, total, seed = seed)
        }.getOrNull()
        if (round == null) {
            _state.update { it.copy(phase = PictureQuizPhase.EMPTY) }
            return
        }
        advancing = false
        _state.update {
            it.copy(
                phase = PictureQuizPhase.PLAYING,
                round = round,
                selectedConcept = null,
                results = emptyList(),
                missed = emptyList(),
                summary = null,
                newlyUnlocked = emptyList(),
                saving = false,
                sessionNumber = sessionNo
            )
        }
        if (!initial && (_state.value.autoPlayAudio || round.mode == PicturePromptMode.SOUND_TO_PICTURE)) {
            speakTarget(round.target)
        }
    }

    private fun sessionSeed(sessionNo: Int): Long {
        val profilePart = _state.value.profile?.id?.hashCode()?.toLong() ?: 0L
        return profilePart * 31L + requestedCategory.hashCode().toLong() * 7L + sessionNo * 101L
    }

    fun choose(option: PictureConceptItem) {
        val s = _state.value
        val round = s.round ?: return
        if (s.phase != PictureQuizPhase.PLAYING || s.selectedConcept != null) return
        val correct = round.isCorrectConcept(option.concept)
        val missed = if (!correct) {
            s.missed + MissedPicture(round.target, round.optionLabel(option))
        } else s.missed
        _state.update {
            it.copy(
                phase = PictureQuizPhase.REVEALED,
                selectedConcept = option.concept,
                results = it.results + correct,
                missed = missed
            )
        }
        // Sense-checked dictionary bindings ONLY: unbound concepts (watermelon, panda, X, digits…) never guess a wordId.
        val pid = s.profile?.id
        val wid = round.target.wordId
        if (pid != null && wid != null) {
            launchSafe { container.studyRepository.recordQuickWordAnswer(pid, wid, correct) }
        }
        speakTarget(round.target)
    }

    fun continueRound() {
        val s = _state.value
        if (s.phase != PictureQuizPhase.REVEALED || advancing) return
        if (s.isLastRound) {
            finishSession()
            return
        }
        advancing = true
        val nextIndex = s.results.size
        val seed = sessionSeed(s.sessionNumber)
        val total = s.round?.totalRounds ?: PictureQuizPlanner.DEFAULT_ROUNDS
        val target = PictureQuizPlanner.selectTarget(pool, nextIndex, seed, mastery, usedConcepts)
        val round = target?.let { t ->
            runCatching { PictureQuizPlanner.buildRound(t, pool, nextIndex, total, seed = seed) }.getOrNull()
        }
        advancing = false
        if (round == null) {
            finishSession()
            return
        }
        usedConcepts += round.target.concept
        _state.update { it.copy(phase = PictureQuizPhase.PLAYING, round = round, selectedConcept = null) }
        if (_state.value.autoPlayAudio || round.mode == PicturePromptMode.SOUND_TO_PICTURE) {
            speakTarget(round.target)
        }
    }

    private fun finishSession() {
        val s = _state.value
        if (s.saving || s.phase == PictureQuizPhase.FINISHED) return
        advancing = true
        _state.update { it.copy(saving = true) }
        saveJob = launchJob {
            try {
                val score = PictureQuizPlanner.scoreSession(s.results)
                val pid = s.profile?.id
                var unlocked: List<Achievement> = emptyList()
                if (pid != null && score.total > 0) {
                    val elapsed = (((container.clock.nowMillis() - startedAtMillis).coerceAtLeast(0L)) / 1000L)
                        .toInt().coerceIn(15, 1_800)
                    container.learnerRepository.recordActivity(
                        profileId = pid,
                        activityType = "PICTURE_QUIZ",
                        skill = Skill.VOCABULARY,
                        refId = "picture:${s.categoryKey}:s${s.sessionNumber}",
                        title = "Picture Studio · ${s.categoryLabelEn}",
                        xpEarned = score.xpEarned,
                        durationSeconds = elapsed,
                        correctCount = score.correct,
                        totalCount = score.total,
                        metadata = mapOf("category" to s.categoryKey, "session" to s.sessionNumber.toString())
                    )
                    unlocked = container.learnerRepository.evaluateAchievements(pid)
                }
                _state.update {
                    it.copy(
                        phase = PictureQuizPhase.FINISHED,
                        summary = score,
                        newlyUnlocked = unlocked,
                        saving = false
                    )
                }
            } finally {
                advancing = false
                _state.update { it.copy(saving = false) }
            }
        }
    }

    fun speakTarget(item: PictureConceptItem) {
        launchSafe {
            if (item.isLetter) {
                playTextOrAsset(null, null, item.choiceLabel)
                return@launchSafe
            }
            val us = if (item.hasBundledAudioUs && item.wordId != null) {
                if (audioCache.containsKey(item.wordId)) audioCache[item.wordId]
                else container.vocabularyRepository.getWord(item.wordId)?.bundledAudioUs?.also { audioCache[item.wordId] = it }
            } else null
            playTextOrAsset(us, null, item.speechText)
        }
    }
}
