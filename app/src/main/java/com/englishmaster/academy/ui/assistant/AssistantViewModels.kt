package com.englishmaster.academy.ui.assistant

import androidx.lifecycle.viewModelScope
import com.englishmaster.academy.core.common.LearningMode
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.di.AppContainer
import com.englishmaster.academy.domain.engine.translator.LocalPhraseTranslator
import com.englishmaster.academy.domain.engine.translator.TranslationDirection
import com.englishmaster.academy.domain.engine.translator.TranslationResult
import com.englishmaster.academy.domain.engine.tutor.MasterTutorEngine
import com.englishmaster.academy.domain.engine.tutor.TutorContext
import com.englishmaster.academy.domain.engine.tutor.TutorIntent
import com.englishmaster.academy.domain.engine.tutor.TutorReply
import com.englishmaster.academy.domain.model.TutorChatMessage
import com.englishmaster.academy.domain.model.TutorRef
import com.englishmaster.academy.ui.util.AcademyViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class TranslatorHistoryEntry(
    val source: String,
    val translated: String,
    val direction: TranslationDirection
)

data class TranslatorState(
    val input: String = "",
    val direction: TranslationDirection = TranslationDirection.EN_TO_AM,
    val autoDetect: Boolean = true,
    val result: TranslationResult? = null,
    val loading: Boolean = false,
    val bankSize: Int = 0,
    val history: List<TranslatorHistoryEntry> = emptyList()
)

class TranslatorViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(TranslatorState())
    val state: StateFlow<TranslatorState> = _state.asStateFlow()
    private var translator: LocalPhraseTranslator? = null

    val sampleInputs = listOf(
        "Could you tell me where the nearest bus stop is?",
        "She has been studying English for two years.",
        "I look forward to hearing from you.",
        "እንግሊዝኛ መናገር እፈልጋለሁ።",
        "እባክዎ ቀስ ብለው ይናገሩ።",
        "I do not drink coffee.",
        "Where is the bus stop?"
    )

    fun setInput(v: String) = _state.update { it.copy(input = v) }

    fun setDirection(dir: TranslationDirection?) {
        if (dir == null) _state.update { it.copy(autoDetect = true) }
        else _state.update { it.copy(autoDetect = false, direction = dir) }
        if (_state.value.input.isNotBlank()) translate()
    }

    fun swap() {
        val s = _state.value
        val out = s.result?.translatedText.orEmpty()
        val nextDir = if (s.direction == TranslationDirection.EN_TO_AM) TranslationDirection.AM_TO_EN else TranslationDirection.EN_TO_AM
        _state.update { it.copy(input = out.ifBlank { s.input }, direction = nextDir, autoDetect = false) }
        if (out.isNotBlank()) translate()
    }

    fun clear() = _state.update { it.copy(input = "", result = null) }

    fun restore(entry: TranslatorHistoryEntry) {
        _state.update {
            it.copy(input = entry.source, direction = entry.direction, autoDetect = false)
        }
        translate()
    }

    fun translate() {
        val text = _state.value.input.trim()
        if (text.isEmpty()) { _state.update { it.copy(result = null) }; return }
        _state.update { it.copy(loading = true) }
        launchSafe(onError = { t -> _state.update { it.copy(loading = false) }; notifyUser(t.message ?: "Translation failed") }) {
            val tr = translator ?: container.vocabularyRepository.translator().also { translator = it }
            val s = _state.value
            val dir = if (s.autoDetect) tr.detectDirection(text) else s.direction
            val res = tr.translate(text, dir)
            _state.update { s ->
                val entry = TranslatorHistoryEntry(text, res.translatedText, res.direction)
                val history = (listOf(entry) + s.history.filterNot { it.source.equals(text, true) }).take(8)
                s.copy(loading = false, result = res, direction = res.direction, history = history)
            }
        }
    }

    fun speakSource() {
        val s = _state.value
        if (s.direction == TranslationDirection.AM_TO_EN) playAssetOrText(null, s.result?.translatedText.orEmpty())
        else playAssetOrText(null, s.input)
    }
}

data class TutorUiMessage(
    val id: Long,
    val role: String,
    val content: String,
    val intent: String,
    val refs: List<TutorRef>,
    val followUps: List<String> = emptyList(),
    val pending: Boolean = false
)

data class TutorState(
    val messages: List<TutorUiMessage> = emptyList(),
    val input: String = "",
    val thinking: Boolean = false,
    val ready: Boolean = false,
    val learnerName: String = "",
    val level: CefrLevel? = null,
    val quizActive: Boolean = false
)

class TutorViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(TutorState())
    val state: StateFlow<TutorState> = _state.asStateFlow()
    private var engine: MasterTutorEngine? = null
    private var context: TutorContext? = null
    private var profileId: String? = null
    private var historyJob: Job? = null

    val quickPrompts = listOf(
        "Quiz me",
        "What can you help me with?",
        "Explain present perfect vs past simple",
        "Correct: She go to school every day.",
        "Difference between say and tell",
        "What should I study today?"
    )

    init {
        viewModelScope.launch {
            val profile = container.learnerRepository.getActiveProfile() ?: return@launch
            profileId = profile.id
            val dash = runCatching { container.analyticsRepository.loadDashboard(profile) }.getOrNull()
            val prefs = container.preferences.preferences.first()
            context = TutorContext(
                profileId = profile.id,
                displayName = profile.displayName,
                level = profile.currentLevel,
                learningMode = prefs.learningMode,
                dueReviewCount = dash?.dueReviewCount ?: 0,
                masteredWords = dash?.masteredWords ?: 0,
                weaknesses = dash?.weaknesses ?: emptyList(),
                nextLesson = dash?.nextLesson
            )
            _state.update { it.copy(ready = true, learnerName = profile.displayName, level = profile.currentLevel) }
            historyJob = viewModelScope.launch {
                container.learnerRepository.observeTutorMessages(profile.id).collect { list ->
                    val followUpMap = _state.value.messages.associate { it.id to it.followUps }
                    _state.update { st ->
                        if (st.thinking) st else st.copy(
                            messages = list.map { m ->
                                TutorUiMessage(m.id, m.role, m.content, m.intent, m.refs, followUpMap[m.id].orEmpty())
                            }
                        )
                    }
                }
            }
            val lastTwo = container.learnerRepository.getRecentTutorMessages(profile.id, 2)
            val lastAssistant = lastTwo.lastOrNull { it.role == "assistant" }
            if (lastAssistant != null) {
                val lastRef = lastAssistant.refs.firstOrNull { it.type == "GRAMMAR" }
                context = context?.copy(
                    lastIntent = runCatching { TutorIntent.valueOf(lastAssistant.intent) }.getOrNull(),
                    lastTopicId = lastRef?.id
                )
            }
            if (lastTwo.isEmpty()) {
                send("What can you help me with?", recordUser = false)
            }
        }
    }

    fun setInput(v: String) = _state.update { it.copy(input = v) }

    fun submit() {
        val text = _state.value.input.trim()
        if (text.isEmpty()) return
        send(text, recordUser = true)
    }

    fun send(text: String, recordUser: Boolean = true) {
        val pid = profileId ?: return
        val ctx = context ?: return
        if (_state.value.thinking) return
        _state.update {
            it.copy(
                input = "", thinking = true,
                messages = if (recordUser) it.messages + TutorUiMessage(-container.clock.nowMillis(), "user", text, "USER", emptyList(), pending = true) else it.messages
            )
        }
        launchSafe(onError = { t ->
            _state.update { it.copy(thinking = false) }
            notifyUser(t.message ?: "Tutor could not answer")
        }) {
            val eng = engine ?: container.createTutorEngine().also { engine = it }
            if (recordUser) container.learnerRepository.saveTutorMessage(pid, "user", text, "USER")
            val reply: TutorReply = eng.respond(text, ctx)
            container.learnerRepository.saveTutorMessage(pid, "assistant", reply.text, reply.intent.name, reply.refs)
            context = ctx.copy(
                lastIntent = reply.intent,
                lastTopicId = reply.topicId ?: ctx.lastTopicId,
                pendingQuiz = reply.quiz,
                quizCount = ctx.quizCount + if (reply.intent == TutorIntent.QUIZ_ME) 1 else 0
            )
            val latest = container.learnerRepository.observeTutorMessages(pid, 120).first()
            val lastId = latest.lastOrNull { it.role == "assistant" }?.id ?: -1L
            _state.update {
                it.copy(
                    thinking = false,
                    quizActive = reply.quiz != null,
                    messages = latest.map { m ->
                        TutorUiMessage(m.id, m.role, m.content, m.intent, m.refs, if (m.id == lastId) reply.suggestedFollowUps else emptyList())
                    }
                )
            }
        }
    }

    fun clearHistory() {
        val pid = profileId ?: return
        launchSafe {
            container.learnerRepository.clearTutorHistory(pid)
            _state.update { it.copy(messages = emptyList()) }
            send("What can you help me with?", recordUser = false)
        }
    }

    fun speak(text: String) {
        val englishOnly = text.lineSequence()
            .map { it.trim().removePrefix("•").removePrefix("-").trim() }
            .filter { line ->
                val letters = line.count { it.isLetter() }
                val latin = line.count { it in 'A'..'Z' || it in 'a'..'z' }
                latin >= 3 && (letters == 0 || latin >= letters * 0.7f)
            }
            .joinToString("\n")
        playAssetOrText(null, englishOnly.ifBlank { text.filter { it.code < 0x2000 }.trim() })
    }
}
