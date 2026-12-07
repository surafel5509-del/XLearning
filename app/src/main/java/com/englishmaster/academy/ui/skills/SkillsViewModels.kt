package com.englishmaster.academy.ui.skills

import androidx.lifecycle.viewModelScope
import com.englishmaster.academy.core.audio.SpeechAssessmentResult
import com.englishmaster.academy.core.audio.SpeechCapability
import com.englishmaster.academy.core.common.*
import com.englishmaster.academy.data.repository.ListeningCompletionOutcome
import com.englishmaster.academy.data.repository.ReadingCompletionOutcome
import com.englishmaster.academy.data.mapper.fullDialogueAudio
import com.englishmaster.academy.data.mapper.nodeAudio
import com.englishmaster.academy.data.mapper.toDomain
import com.englishmaster.academy.data.mapper.turnAudio
import com.englishmaster.academy.di.AppContainer
import com.englishmaster.academy.domain.engine.readability.ReadabilityAnalyzer
import com.englishmaster.academy.domain.engine.writing.WritingReport
import com.englishmaster.academy.domain.model.*
import com.englishmaster.academy.ui.util.AcademyViewModel
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

// ==================== Skills Hub ====================

data class SkillsHubState(
    val level: CefrLevel? = null,
    val allLevels: Boolean = false,
    val activeLevel: CefrLevel = CefrLevel.A1,
    val readingCount: Int = 0, val readingDone: Int = 0,
    val listeningCount: Int = 0, val listeningDone: Int = 0,
    val speakingCount: Int = 0, val speakingDone: Int = 0,
    val writingCount: Int = 0,
    val skillSummaries: Map<Skill, com.englishmaster.academy.domain.engine.analytics.SkillSummary> = emptyMap(),
    val nextReading: ReadingPassage? = null,
    val nextListening: ListeningTrack? = null,
    val nextSpeaking: SpeakingScenario? = null,
    val loading: Boolean = true
) {
    val totalItems: Int get() = readingCount + listeningCount + speakingCount
    val totalDone: Int get() = readingDone + listeningDone + speakingDone
    val completionFraction: Float get() = if (totalItems > 0) totalDone.toFloat() / totalItems else 0f
}

class SkillsHubViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(SkillsHubState())
    val state: StateFlow<SkillsHubState> = _state.asStateFlow()

    init { refresh(null) }

    fun refresh(levelFilter: CefrLevel?, allLevels: Boolean = false) = launchSafe {
        val profile = container.learnerRepository.getActiveProfile()
        val lv = levelFilter ?: profile?.currentLevel ?: CefrLevel.A1
        val effective = if (allLevels) null else (levelFilter ?: profile?.currentLevel)
        val readings = container.contentRepository.observeReadings(effective).first()
        val listenings = container.contentRepository.observeListenings(effective).first()
        val speakings = container.contentRepository.observeSpeakings(effective).first()
        val rp = if (profile != null) container.learnerRepository.observeAllReadingProgress(profile.id).first() else emptyMap()
        val lp = if (profile != null) container.learnerRepository.observeAllListeningProgress(profile.id).first() else emptyMap()
        val sp = if (profile != null) container.learnerRepository.observeAllSpeakingProgress(profile.id).first() else emptyMap()
        val wc = if (profile != null) container.db.notebookDao().countWritingSubmissions(profile.id) else 0
        val summaries = if (profile != null) {
            container.learnerRepository.getSkillStats(profile.id).associate { s ->
                Skill.fromName(s.skill) to com.englishmaster.academy.domain.engine.analytics.SkillSummary(
                    Skill.fromName(s.skill), s.correct, s.total, s.sessions
                )
            }
        } else emptyMap()
        _state.update {
            it.copy(
                loading = false, level = levelFilter, allLevels = allLevels, activeLevel = lv,
                readingCount = readings.size, readingDone = readings.count { r -> rp[r.id]?.completed == true },
                listeningCount = listenings.size, listeningDone = listenings.count { l -> lp[l.id]?.completed == true },
                speakingCount = speakings.size, speakingDone = speakings.count { s -> sp[s.id]?.let { p -> p.completedDialogue || p.completedSimulator } == true },
                writingCount = wc,
                skillSummaries = summaries,
                nextReading = readings.firstOrNull { r -> rp[r.id]?.completed != true } ?: readings.firstOrNull(),
                nextListening = listenings.firstOrNull { l -> lp[l.id]?.completed != true } ?: listenings.firstOrNull(),
                nextSpeaking = speakings.firstOrNull { s -> sp[s.id]?.let { p -> p.completedDialogue || p.completedSimulator } != true } ?: speakings.firstOrNull()
            )
        }
    }
}

// ==================== Reading ====================

data class ReadingListState(
    val level: CefrLevel? = null,
    val genre: ReadingGenre? = null,
    val query: String = "",
    val items: List<ReadingPassage> = emptyList(),
    val progress: Map<String, ReadingProgress> = emptyMap(),
    val loading: Boolean = true
)

class ReadingListViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(ReadingListState())
    val state: StateFlow<ReadingListState> = _state.asStateFlow()
    private var job: Job? = null
    private var source: List<ReadingPassage> = emptyList()

    init { observe() }

    private fun observe() {
        job?.cancel()
        job = viewModelScope.launch {
            val profile = container.learnerRepository.getActiveProfile()
            val s = _state.value
            val itemsFlow = container.contentRepository.observeReadings(s.level, s.genre)
            val progFlow = if (profile != null) container.learnerRepository.observeAllReadingProgress(profile.id) else flowOf(emptyMap())
            combine(itemsFlow, progFlow) { list, prog -> list to prog }.collect { (list, prog) ->
                source = list
                _state.update { st ->
                    val q = st.query.trim()
                    st.copy(
                        loading = false, progress = prog,
                        items = if (q.isBlank()) list else list.filter { it.titleEn.contains(q, true) || it.subtitle.contains(q, true) || it.bodyText.contains(q, true) }
                    )
                }
            }
        }
    }

    fun setLevel(lv: CefrLevel?) { _state.update { it.copy(level = lv, loading = true) }; observe() }
    fun setGenre(g: ReadingGenre?) { _state.update { it.copy(genre = g, loading = true) }; observe() }
    fun setQuery(q: String) {
        _state.update { st ->
            st.copy(query = q, items = if (q.isBlank()) source else source.filter {
                it.titleEn.contains(q, true) || it.subtitle.contains(q, true) || it.bodyText.contains(q, true)
            })
        }
    }
}

data class ReadingDetailState(
    val loading: Boolean = true,
    val passage: ReadingPassage? = null,
    val vocabWords: List<VocabWord> = emptyList(),
    val questions: List<Question> = emptyList(),
    val progress: ReadingProgress? = null,
    val answers: Map<String, String> = emptyMap(),
    val elapsedSeconds: Int = 0,
    val timerRunning: Boolean = true,
    val selectedWord: String? = null,
    val lookedUp: VocabWord? = null,
    val showSummaryAm: Boolean = false,
    val outcome: ReadingCompletionOutcome? = null,
    val targetWpm: Int = 100
)

class ReadingDetailViewModel(container: AppContainer, private val passageId: String) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(ReadingDetailState())
    val state: StateFlow<ReadingDetailState> = _state.asStateFlow()
    private var profileId: String? = null
    private var timerJob: Job? = null

    init { load() }

    fun load() = launchSafe {
        val p = container.contentRepository.getReading(passageId) ?: return@launchSafe
        val profile = container.learnerRepository.getActiveProfile()
        profileId = profile?.id
        val vocab = container.vocabularyRepository.getWords(p.vocabWordIds)
        val qs = container.contentRepository.getQuestionsForOwner(p.id).ifEmpty { container.contentRepository.getQuestions(p.questionIds) }
        val prog = if (profile != null) container.learnerRepository.getReadingProgress(profile.id, p.id) else null
        _state.update {
            it.copy(loading = false, passage = p, vocabWords = vocab, questions = qs, progress = prog, targetWpm = ReadabilityAnalyzer.targetWpm(p.level))
        }
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                if (_state.value.timerRunning && _state.value.outcome == null) {
                    _state.update { s -> s.copy(elapsedSeconds = s.elapsedSeconds + 1) }
                }
            }
        }
    }

    fun pauseTimer() = _state.update { it.copy(timerRunning = false) }
    fun resumeTimer() = _state.update { it.copy(timerRunning = true) }
    fun toggleSummaryAm() = _state.update { it.copy(showSummaryAm = !it.showSummaryAm) }

    fun saveScroll(fraction: Float) {
        val pid = profileId ?: return
        launchSafe { container.learnerRepository.saveReadingPosition(pid, passageId, fraction, null) }
    }

    fun toggleBookmark() {
        val pid = profileId ?: return
        val cur = _state.value.progress
        val next = !(cur?.isBookmarked ?: false)
        launchSafe {
            container.learnerRepository.saveReadingPosition(pid, passageId, cur?.scrollFraction ?: 0f, next)
            _state.update { it.copy(progress = (cur ?: ReadingProgress(pid, passageId, isBookmarked = next, scrollFraction = cur?.scrollFraction ?: 0f, completed = false, bestWpm = 0, lastQuizScore = null, lastReadAt = container.clock.nowMillis()))) }
        }
    }

    fun lookupSelected(token: String) {
        val clean = token.replace(Regex("[^A-Za-z'-]"), "").lowercase()
        if (clean.length < 2) return
        _state.update { it.copy(selectedWord = clean, lookedUp = null) }
        launchSafe {
            val exact = container.vocabularyRepository.searchWords(clean, limit = 1).firstOrNull()
            _state.update { it.copy(lookedUp = exact) }
        }
    }

    fun clearLookup() = _state.update { it.copy(selectedWord = null, lookedUp = null) }

    fun answer(q: Question, ans: String) {
        if (_state.value.answers.containsKey(q.id)) return
        _state.update { it.copy(answers = it.answers + (q.id to ans), timerRunning = false) }
        val pid = profileId ?: return
        launchSafe {
            if (q.isCorrect(ans)) container.studyRepository.resolveIfCorrect(pid, q, ans)
            else container.studyRepository.recordMistake(pid, q, ans, "READING")
        }
    }

    fun submit() {
        val s = _state.value
        val p = s.passage ?: return
        val pid = profileId ?: return notifyUser("Create a profile to save reading progress.")
        if (s.answers.size < s.questions.size) { notifyUser("Answer all comprehension questions first."); return }
        launchSafe {
            val correct = s.questions.count { it.isCorrect(s.answers[it.id]) }
            val out = container.learnerRepository.completeReading(
                pid, p, (s.elapsedSeconds.coerceAtLeast(15) * 1000L), correct, s.questions.size
            )
            container.studyRepository.addLessonWordsToSrs(pid, s.vocabWords.map { it.id }, limit = 5)
            _state.update { it.copy(outcome = out, timerRunning = false) }
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        super.onCleared()
    }
}

// ==================== Listening ====================

data class ListeningListState(
    val level: CefrLevel? = null,
    val genre: ListeningGenre? = null,
    val accent: String? = null,
    val items: List<ListeningTrack> = emptyList(),
    val progress: Map<String, ListeningProgress> = emptyMap(),
    val loading: Boolean = true
)

class ListeningListViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(ListeningListState())
    val state: StateFlow<ListeningListState> = _state.asStateFlow()
    private var job: Job? = null
    
    init { observe() }

    private fun observe() {
        job?.cancel()
        job = viewModelScope.launch {
            val profile = container.learnerRepository.getActiveProfile()
            val s = _state.value
            val itemsFlow = container.contentRepository.observeListenings(s.level, s.genre?.name, s.accent)
            val progFlow = if (profile != null) container.learnerRepository.observeAllListeningProgress(profile.id) else flowOf(emptyMap())
            combine(itemsFlow, progFlow) { list, prog -> list to prog }.collect { (list, prog) ->
                _state.update { it.copy(loading = false, items = list, progress = prog) }
            }
        }
    }

    fun setLevel(lv: CefrLevel?) { _state.update { it.copy(level = lv, loading = true) }; observe() }
    fun setGenre(g: ListeningGenre?) { _state.update { it.copy(genre = g, loading = true) }; observe() }
    fun setAccent(a: String?) { _state.update { it.copy(accent = a, loading = true) }; observe() }
}

data class ListeningDetailState(
    val loading: Boolean = true,
    val track: ListeningTrack? = null,
    val questions: List<Question> = emptyList(),
    val progress: ListeningProgress? = null,
    val showTranscript: Boolean = false,
    val activeLineIndex: Int = -1,
    val answers: Map<String, String> = emptyMap(),
    val dictationInput: String = "",
    val dictationChecked: Boolean = false,
    val loopPointA: Int? = null,
    val loopPointB: Int? = null,
    val outcome: ListeningCompletionOutcome? = null
)

class ListeningDetailViewModel(container: AppContainer, private val trackId: String) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(ListeningDetailState())
    val state: StateFlow<ListeningDetailState> = _state.asStateFlow()
    val playback = speaker.playbackState
    private var profileId: String? = null
    private var saveJob: Job? = null

    init {
        launchSafe {
            val t = container.contentRepository.getListening(trackId) ?: return@launchSafe
            val profile = container.learnerRepository.getActiveProfile()
            profileId = profile?.id
            val qs = container.contentRepository.getQuestionsForOwner(t.id).ifEmpty { container.contentRepository.getQuestions(t.questionIds) }
            val prog = if (profile != null) container.learnerRepository.getListeningProgress(profile.id, t.id) else null
            _state.update { it.copy(loading = false, track = t, questions = qs, progress = prog) }
        }
        viewModelScope.launch {
            playback.collect { pb ->
                val lines = _state.value.track?.transcript.orEmpty()
                val sec = pb.positionMs / 1000
                val idx = lines.indexOfLast { it.startSeconds <= sec }
                if (idx != _state.value.activeLineIndex) _state.update { it.copy(activeLineIndex = idx) }
            }
        }
        saveJob = viewModelScope.launch {
            while (isActive) {
                delay(5000L)
                persistPosition(incrementPlay = false)
            }
        }
    }

    fun playPause() {
        val t = _state.value.track ?: return
        val pb = playback.value
        if (pb.sourceKey == "asset:${t.audioPath}" && (pb.isPlaying || (pb.positionMs > 0 && pb.durationMs > 0 && pb.positionMs < pb.durationMs - 400))) {
            speaker.togglePlayPause()
            if (pb.isPlaying) persistPosition(incrementPlay = false) else persistPosition(incrementPlay = true)
        } else {
            val resumeMs = _state.value.progress?.lastPositionMs?.toInt()?.takeIf { it > 1000 && it < t.durationSeconds * 1000 - 3000 } ?: 0
            speaker.playAsset(t.audioPath, startMs = resumeMs)
            persistPosition(incrementPlay = true)
        }
    }

    fun cycleSpeed(): Float = speaker.cycleSpeed()
    fun skipBy(deltaMs: Int) = speaker.skipBy(deltaMs)

    fun seekToLine(line: TranscriptLine) {
        val t = _state.value.track ?: return
        val a = _state.value.loopPointA; val b = _state.value.loopPointB
        speaker.playAsset(t.audioPath, startMs = line.startSeconds * 1000)
        if (a != null && b != null) speaker.setLoopRange(a to b)
    }

    fun seek(ms: Int) {
        val pb = playback.value
        val t = _state.value.track ?: return
        if (pb.sourceKey == "asset:${t.audioPath}" && pb.durationMs > 0) {
            speaker.seekTo(ms)
            if (!pb.isPlaying) speaker.togglePlayPause()
        } else {
            speaker.playAsset(t.audioPath, startMs = ms)
        }
    }

    fun toggleTranscript() = _state.update { it.copy(showTranscript = !it.showTranscript) }

    fun setLoopA() {
        val pos = playback.value.positionMs
        _state.update { it.copy(loopPointA = pos, loopPointB = null) }
        notifyUser("Loop start A set at ${pos / 1000}s — play further and tap B")
    }

    fun setLoopB() {
        val a = _state.value.loopPointA ?: return notifyUser("Set point A first.")
        val b = playback.value.positionMs
        if (b <= a + 500) { notifyUser("Point B must be after point A."); return }
        _state.update { it.copy(loopPointB = b) }
        applyLoop(a, b)
    }

    fun clearLoop() {
        _state.update { it.copy(loopPointA = null, loopPointB = null) }
        applyLoop(null, null)
    }

    private fun applyLoop(a: Int?, b: Int?) {
        if (a != null && b != null) {
            val t = _state.value.track ?: return
            speaker.playAsset(t.audioPath, startMs = a)
            speaker.setLoopRange(a to b)
        } else {
            speaker.setLoopRange(null)
        }
    }

    fun answer(q: Question, ans: String) {
        if (_state.value.answers.containsKey(q.id)) return
        _state.update { it.copy(answers = it.answers + (q.id to ans)) }
        val pid = profileId ?: return
        launchSafe {
            if (q.isCorrect(ans)) container.studyRepository.resolveIfCorrect(pid, q, ans)
            else container.studyRepository.recordMistake(pid, q, ans, "LISTENING")
        }
    }

    fun setDictation(v: String) = _state.update { it.copy(dictationInput = v, dictationChecked = false) }

    fun dictationMatches(input: String = _state.value.dictationInput): Boolean {
        val target = _state.value.track?.dictationText.orEmpty()
        fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9' ]"), " ").replace(Regex("\\s+"), " ").trim()
        return target.isNotBlank() && norm(input) == norm(target)
    }

    fun checkDictation() {
        val ok = dictationMatches()
        _state.update { it.copy(dictationChecked = true) }
        notifyUser(if (ok) "Dictation exact match! +5 bonus XP on completion" else "Not exact yet — compare spelling and word order, then try again.")
    }

    fun playDictation() {
        val t = _state.value.track ?: return
        val lineIdx = t.transcript.indexOfFirst { it.text.contains(t.dictationText.take(20), ignoreCase = true) }
        if (lineIdx >= 0) seekToLine(t.transcript[lineIdx]) else speaker.playAsset(t.audioPath)
    }

    fun submit() {
        val s = _state.value
        val t = s.track ?: return
        val pid = profileId ?: return notifyUser("Create a profile to save listening progress.")
        if (s.answers.size < s.questions.size) { notifyUser("Answer all comprehension questions first."); return }
        launchSafe {
            val correct = s.questions.count { it.isCorrect(s.answers[it.id]) }
            val out = container.learnerRepository.completeListening(pid, t, correct, s.questions.size, s.dictationChecked && dictationMatches())
            _state.update { it.copy(outcome = out) }
        }
    }

    private fun persistPosition(incrementPlay: Boolean) {
        val pid = profileId ?: return
        val pos = playback.value.positionMs
        if (pos <= 0 && !incrementPlay) return
        viewModelScope.launch {
            runCatching { container.learnerRepository.saveListeningPosition(pid, trackId, pos.toLong(), incrementPlay) }
        }
    }

    override fun onCleared() {
        saveJob?.cancel()
        super.onCleared()
    }
}

// ==================== Speaking ====================

data class SpeakingListState(
    val level: CefrLevel? = null,
    val category: SpeakingCategory? = null,
    val items: List<SpeakingScenario> = emptyList(),
    val progress: Map<String, SpeakingProgress> = emptyMap(),
    val loading: Boolean = true
)

class SpeakingListViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(SpeakingListState())
    val state: StateFlow<SpeakingListState> = _state.asStateFlow()
    private var job: Job? = null

    init { observe() }

    private fun observe() {
        job?.cancel()
        job = viewModelScope.launch {
            val profile = container.learnerRepository.getActiveProfile()
            val s = _state.value
            val itemsFlow = container.contentRepository.observeSpeakings(s.level, s.category)
            val progFlow = if (profile != null) container.learnerRepository.observeAllSpeakingProgress(profile.id) else flowOf(emptyMap())
            combine(itemsFlow, progFlow) { list, prog -> list to prog }.collect { (list, prog) ->
                _state.update { it.copy(loading = false, items = list, progress = prog) }
            }
        }
    }

    fun setLevel(lv: CefrLevel?) { _state.update { it.copy(level = lv, loading = true) }; observe() }
    fun setCategory(c: SpeakingCategory?) { _state.update { it.copy(category = c, loading = true) }; observe() }
}

data class SimulatorStep(
    val nodeId: String,
    val npcLineEn: String,
    val npcLineAm: String,
    val chosenText: String,
    val quality: ChoiceQuality,
    val feedbackEn: String,
    val feedbackAm: String
)

data class SpeakingDetailState(
    val loading: Boolean = true,
    val scenario: SpeakingScenario? = null,
    val progress: SpeakingProgress? = null,
    val tab: Int = 0, // 0 = model dialogue, 1 = simulator, 2 = record & check
    val currentNodeId: String? = null,
    val history: List<SimulatorStep> = emptyList(),
    val earnedPoints: Int = 0,
    val maxPoints: Int = 0,
    val simulatorFinished: Boolean = false,
    val recording: Boolean = false,
    val lastRecording: File? = null,
    val recognizing: Boolean = false,
    val assessment: SpeechAssessmentResult? = null,
    val capability: SpeechCapability = SpeechCapability.SELF_RECORDING_ONLY
)

class SpeakingDetailViewModel(container: AppContainer, private val scenarioId: String) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(SpeakingDetailState(capability = container.speechPracticeManager.detectCapability()))
    val state: StateFlow<SpeakingDetailState> = _state.asStateFlow()
    private var profileId: String? = null

    init {
        launchSafe {
            val sc = container.contentRepository.getSpeaking(scenarioId) ?: return@launchSafe
            val profile = container.learnerRepository.getActiveProfile()
            profileId = profile?.id
            val prog = if (profile != null) container.learnerRepository.getSpeakingProgress(profile.id, sc.id) else null
            _state.update { it.copy(loading = false, scenario = sc, progress = prog, currentNodeId = sc.startNodeId) }
        }
    }

    fun setTab(tab: Int) = _state.update { it.copy(tab = tab.coerceIn(0, 2)) }
    fun hasMicPermission(): Boolean = container.speechPracticeManager.hasMicPermission()

    private var cachedEntity: com.englishmaster.academy.core.database.entity.SpeakingScenarioEntity? = null

    fun playTurn(index: Int, text: String, accent: Accent) {
        launchSafe {
            val ent = cachedEntity ?: container.contentRepository.getSpeakingEntity(scenarioId)?.also { cachedEntity = it }
            val asset = ent?.turnAudio(index, accent.name)
            playAssetOrText(asset, text)
        }
    }

    fun playFullDialogue(accent: Accent) {
        launchSafe {
            val ent = cachedEntity ?: container.contentRepository.getSpeakingEntity(scenarioId)?.also { cachedEntity = it }
            speaker.playAsset(ent?.fullDialogueAudio(accent.name) ?: "audio/speaking/${scenarioId}_${accent.name.lowercase()}.mp3")
            val pid = profileId
            val sc = _state.value.scenario
            if (pid != null && sc != null) {
                container.learnerRepository.recordSpeakingMilestone(pid, sc, completedDialogue = true)
                _state.update { it.copy(progress = container.learnerRepository.getSpeakingProgress(pid, sc.id)) }
            }
        }
    }

    fun playNpc(node: DialogueNode, accent: Accent) {
        launchSafe {
            val ent = cachedEntity ?: container.contentRepository.getSpeakingEntity(scenarioId)?.also { cachedEntity = it }
            playAssetOrText(ent?.nodeAudio(node.id, accent.name) ?: node.npcAudioPath, node.npcLineEn)
        }
    }

    fun currentNode(): DialogueNode? {
        val s = _state.value
        return s.scenario?.simulatorNodes?.firstOrNull { it.id == s.currentNodeId }
    }

    fun choose(choice: DialogueChoice) {
        val s = _state.value
        val sc = s.scenario ?: return
        val node = currentNode() ?: return
        if (s.simulatorFinished || s.history.any { it.nodeId == node.id && it.chosenText == choice.textEn }) return
        val step = SimulatorStep(
            nodeId = node.id, npcLineEn = node.npcLineEn, npcLineAm = node.npcLineAm,
            chosenText = choice.textEn, quality = choice.quality, feedbackEn = choice.feedbackEn, feedbackAm = choice.feedbackAm
        )
        val nextId = choice.nextNodeId
        val nextNode = sc.simulatorNodes.firstOrNull { it.id == nextId }
        val ended = nextId == null || nextNode?.isEnding == true
        val earned = s.earnedPoints + choice.quality.points
        val maxPts = s.maxPoints + ChoiceQuality.BEST.points
        _state.update {
            it.copy(
                history = it.history + step,
                currentNodeId = nextId,
                earnedPoints = earned, maxPoints = maxPts,
                simulatorFinished = ended
            )
        }
        if (ended) {
            val percent = if (maxPts > 0) (earned * 100) / maxPts else 0
            val pid = profileId ?: return
            launchSafe {
                container.learnerRepository.recordSpeakingMilestone(pid, sc, simulatorScorePercent = percent)
                _state.update { it.copy(progress = container.learnerRepository.getSpeakingProgress(pid, sc.id)) }
                notifyUser("Role-play complete: $percent% · saved to your profile")
            }
        }
    }

    fun restartSimulator() {
        val sc = _state.value.scenario ?: return
        _state.update {
            it.copy(currentNodeId = sc.startNodeId, history = emptyList(), earnedPoints = 0, maxPoints = 0, simulatorFinished = false)
        }
    }

    fun toggleRecording(targetText: String, accent: Accent) {
        val mgr = container.speechPracticeManager
        if (!mgr.hasMicPermission()) { notifyUser("Microphone permission is required to record or check speech."); return }
        if (_state.value.recording) {
            val f = runCatching { mgr.stopSelfRecording() }.getOrNull()
            _state.update { it.copy(recording = false, lastRecording = f) }
            return
        }
        speaker.stop()
        runCatching { mgr.startSelfRecording() }
            .onSuccess { _state.update { it.copy(recording = true) } }
            .onFailure { notifyUser(it.message ?: "Could not start recording") }
    }

    fun playRecording() { _state.value.lastRecording?.let { speaker.playFile(it) } }

    fun recognize(targetText: String, accent: Accent) {
        if (!hasMicPermission()) { notifyUser("Grant microphone permission first."); return }
        if (_state.value.capability == SpeechCapability.SELF_RECORDING_ONLY) {
            notifyUser("No speech recognizer on this device — use self-recording + model comparison instead.")
            return
        }
        _state.update { it.copy(recognizing = true) }
        launchSafe(onError = { t -> _state.update { it.copy(recognizing = false) }; notifyUser(t.message ?: "Recognition failed") }) {
            val started = container.clock.nowMillis()
            val res = container.speechPracticeManager.recognizeOnce(targetText, accent)
            _state.update { it.copy(recognizing = false, assessment = res) }
            val pid = profileId; val sc = _state.value.scenario
            if (res != null && pid != null && sc != null) {
                val secs = ((container.clock.nowMillis() - started) / 1000L).toInt().coerceIn(5, 120)
                container.learnerRepository.recordSpeakingMilestone(pid, sc, selfPracticeSeconds = secs)
            }
            if (res == null) notifyUser("Recognizer did not return an offline transcript. Your recording comparison still works.")
        }
    }
}

// ==================== Writing ====================

data class WritingStudioState(
    val tasks: List<WritingTask> = emptyList(),
    val selectedTask: WritingTask? = null,
    val genre: WritingGenre = WritingGenre.PARAGRAPH,
    val freeTitle: String = "Free Writing",
    val freePrompt: String = "",
    val text: String = "",
    val report: WritingReport? = null,
    val analyzing: Boolean = false,
    val savedEntryId: Long = 0L,
    val entries: List<WritingEntry> = emptyList(),
    val showModelAnswer: Boolean = false
) {
    val wordCount: Int get() = text.trim().split(Regex("\\s+")).count { it.any { ch -> ch.isLetterOrDigit() } }
}

class WritingViewModel(container: AppContainer, private val taskId: String?) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(WritingStudioState())
    val state: StateFlow<WritingStudioState> = _state.asStateFlow()
    private var profileId: String? = null
    private var startedAt: Long = 0L

    init {
        startedAt = container.clock.nowMillis()
        launchSafe {
            val profile = container.learnerRepository.getActiveProfile()
            profileId = profile?.id
            val allLessons = container.db.contentDao().getAllLessons().map { it.toDomain() }
            val tasks = allLessons.mapNotNull { it.writingTask }.distinctBy { it.id }
                .sortedWith(compareBy({ it.level.rank }, { it.titleEn }))
            val selected = tasks.firstOrNull { it.id == taskId } ?: tasks.firstOrNull()
            if (profile != null) {
                container.writingRepository.observeEntries(profile.id).collect { entries ->
                    _state.update { s ->
                        s.copy(
                            tasks = tasks,
                            selectedTask = s.selectedTask ?: selected,
                            genre = (s.selectedTask ?: selected)?.genre ?: s.genre,
                            entries = entries
                        )
                    }
                }
            } else {
                _state.update { it.copy(tasks = tasks, selectedTask = selected, genre = selected?.genre ?: it.genre) }
            }
        }
    }

    fun selectTask(task: WritingTask?) {
        _state.update {
            it.copy(
                selectedTask = task, genre = task?.genre ?: it.genre, report = null,
                showModelAnswer = false, savedEntryId = 0L
            )
        }
    }
    fun setGenre(g: WritingGenre) = _state.update { it.copy(genre = g, selectedTask = null, report = null) }
    fun setFreeTitle(v: String) = _state.update { it.copy(freeTitle = v) }
    fun setFreePrompt(v: String) = _state.update { it.copy(freePrompt = v) }
    fun setText(v: String) = _state.update { it.copy(text = v) }
    fun toggleModel() = _state.update { it.copy(showModelAnswer = !it.showModelAnswer) }
    fun insertPhrase(phrase: String) = _state.update { it.copy(text = (it.text.trimEnd() + " " + phrase).trimStart() + " ") }

    fun analyze() {
        val s = _state.value
        if (s.text.trim().isEmpty()) { notifyUser("Write at least a few sentences before requesting feedback."); return }
        _state.update { it.copy(analyzing = true) }
        launchSafe(onError = { t -> _state.update { it.copy(analyzing = false) }; notifyUser(t.message ?: "Analysis failed") }) {
            val task = s.selectedTask ?: WritingTask(
                id = "free_${s.genre.name.lowercase()}", level = CefrLevel.B1, genre = s.genre,
                titleEn = s.freeTitle, titleAm = "", promptEn = s.freePrompt, promptAm = "",
                minWords = when (s.genre) { WritingGenre.SENTENCE -> 6; WritingGenre.PARAGRAPH -> 40; WritingGenre.ESSAY, WritingGenre.ARGUMENTATIVE -> 150; else -> 60 },
                targetWords = when (s.genre) { WritingGenre.SENTENCE -> 12; WritingGenre.PARAGRAPH -> 90; WritingGenre.ESSAY, WritingGenre.ARGUMENTATIVE -> 220; else -> 100 },
                structureHints = emptyList(), usefulPhrases = emptyList(), modelAnswerEn = "", modelAnswerNotes = emptyList()
            )
            val report = container.writingRepository.analyze(s.text, task)
            _state.update { it.copy(analyzing = false, report = report) }
        }
    }

    fun save() {
        val s = _state.value
        val pid = profileId ?: return notifyUser("Create a profile to save writing.")
        val report = s.report
        if (report == null) { notifyUser("Tap 'Analyze writing' first so rubric feedback is saved with your draft."); return }
        launchSafe {
            val task = s.selectedTask
            val elapsed = ((container.clock.nowMillis() - startedAt) / 1000L).toInt().coerceIn(30, 3600)
            val entry = container.writingRepository.saveSubmission(
                pid, task, task?.titleEn ?: s.freeTitle, task?.genre ?: s.genre,
                task?.promptEn ?: s.freePrompt, s.text, report, entryId = s.savedEntryId, elapsedSeconds = elapsed
            )
            _state.update { it.copy(savedEntryId = entry.id) }
            notifyUser("Saved to your Writing Notebook (score ${entry.overallScore}/100)")
        }
    }

    fun loadEntry(entry: WritingEntry) {
        launchSafe {
            val report = container.writingRepository.getReport(entry)
            val task = entry.assignmentId?.let { id -> _state.value.tasks.firstOrNull { it.id == id } }
            _state.update {
                it.copy(
                    selectedTask = task, genre = entry.genre, freeTitle = entry.title, freePrompt = entry.promptText,
                    text = entry.contentText, report = report, savedEntryId = entry.id
                )
            }
        }
    }

    fun deleteEntry(id: Long) {
        val pid = profileId ?: return
        launchSafe {
            container.writingRepository.deleteEntry(pid, id)
            if (_state.value.savedEntryId == id) _state.update { it.copy(savedEntryId = 0L) }
        }
    }

    fun newDraft() = _state.update { it.copy(text = "", report = null, savedEntryId = 0L, showModelAnswer = false) }
}

data class WritingEntryState(val entry: WritingEntry? = null, val report: WritingReport? = null, val loading: Boolean = true)

class WritingEntryViewModel(container: AppContainer, entryId: Long) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(WritingEntryState())
    val state: StateFlow<WritingEntryState> = _state.asStateFlow()
    init {
        launchSafe {
            val entry = container.writingRepository.getEntry(entryId)
            val report = if (entry != null) container.writingRepository.getReport(entry) else null
            _state.update { it.copy(entry = entry, report = report, loading = false) }
        }
    }
}
