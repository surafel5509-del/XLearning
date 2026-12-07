@file:OptIn(kotlinx.coroutines.FlowPreview::class)

package com.englishmaster.academy.ui.lexicon

import androidx.lifecycle.viewModelScope
import com.englishmaster.academy.core.common.*
import com.englishmaster.academy.core.database.entity.LevelEntity
import com.englishmaster.academy.data.seed.BundledKnowledgeCache
import com.englishmaster.academy.data.seed.GrammarGlossaryTermDto
import com.englishmaster.academy.di.AppContainer
import com.englishmaster.academy.domain.model.*
import com.englishmaster.academy.ui.util.AcademyViewModel
import java.io.File
import java.util.Locale
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

// ==================== Dictionary ====================

data class DictionaryState(
    val query: String = "",
    val level: CefrLevel? = null,
    val category: String? = null,
    val pos: String? = null,
    val letter: String = "",
    val results: List<VocabWord> = emptyList(),
    val categories: List<String> = emptyList(),
    val totalWords: Int = 0,
    val loading: Boolean = true,
    val canLoadMore: Boolean = false,
    val loadingMore: Boolean = false
)

@OptIn(FlowPreview::class)
class DictionaryViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(DictionaryState())
    val state: StateFlow<DictionaryState> = _state.asStateFlow()
    private val queryFlow = MutableStateFlow("")
    private var userLevel: CefrLevel = CefrLevel.A1
    private var offset = 0
    private val pageSize = 60

    val posOptions = listOf("noun", "verb", "adjective", "adverb", "preposition", "conjunction", "pronoun", "determiner", "modal", "interjection", "phrasal verb")

    init {
        launchSafe {
            userLevel = container.learnerRepository.getActiveProfile()?.currentLevel ?: CefrLevel.A1
            val total = container.vocabularyRepository.countAll()
            _state.update { it.copy(totalWords = total) }
        }
        viewModelScope.launch {
            container.vocabularyRepository.observeCategories().collect { cats -> _state.update { it.copy(categories = cats) } }
        }
        viewModelScope.launch {
            queryFlow.debounce(180L).distinctUntilChanged().collect { runSearch(reset = true) }
        }
        runSearch(reset = true)
    }



    fun setQuery(q: String) {
        _state.update { it.copy(query = q) }
        queryFlow.value = q
    }
    fun setLevel(lv: CefrLevel?) { _state.update { it.copy(level = lv) }; runSearch(reset = true) }
    fun setCategory(c: String?) { _state.update { it.copy(category = c) }; runSearch(reset = true) }
    fun setPos(p: String?) { _state.update { it.copy(pos = p) }; runSearch(reset = true) }
    fun setLetter(l: String) {
        _state.update { it.copy(letter = if (it.letter == l) "" else l, query = "") }
        queryFlow.value = ""
        runSearch(reset = true)
    }
    fun clearFilters() {
        _state.update { it.copy(query = "", level = null, category = null, pos = null, letter = "") }
        queryFlow.value = ""
        runSearch(reset = true)
    }

    fun loadMore() {
        if (!_state.value.canLoadMore || _state.value.loadingMore || _state.value.query.isNotBlank()) return
        runSearch(reset = false)
    }

    fun runSearch(reset: Boolean) = launchSafe {
        val s = _state.value
        if (reset) {
            offset = 0
            _state.update { it.copy(loading = true) }
        } else {
            _state.update { it.copy(loadingMore = true) }
        }
        val page = if (s.query.isNotBlank()) {
            container.vocabularyRepository.searchWords(s.query, userLevel, s.level, s.category, limit = pageSize)
        } else {
            container.vocabularyRepository.browse(s.level, s.category, s.pos, s.letter, pageSize, if (reset) 0 else offset)
        }
        val merged = if (reset) page else (_state.value.results + page).distinctBy { it.id }
        offset = merged.size
        _state.update {
            it.copy(
                loading = false, loadingMore = false, results = merged,
                canLoadMore = s.query.isBlank() && page.size == pageSize
            )
        }
    }

    fun play(w: VocabWord) = playTextOrAsset(w.bundledAudioUs, w.bundledAudioGb, w.word)
}

data class WordDetailState(
    val loading: Boolean = true,
    val word: VocabWord? = null,
    val progress: VocabProgress? = null,
    val decks: List<FlashcardDeck> = emptyList(),
    val bookmarked: Boolean = false,
    val noteDraft: String = "",
    val error: String? = null
)

class WordDetailViewModel(container: AppContainer, private val wordId: Long) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(WordDetailState())
    val state: StateFlow<WordDetailState> = _state.asStateFlow()
    private var profileId: String? = null

    init {
        launchSafe(onError = { t -> _state.update { it.copy(loading = false, error = t.message) } }) {
            val profile = container.learnerRepository.getActiveProfile()
            profileId = profile?.id
            val word = container.vocabularyRepository.getWord(wordId)
            val decks = if (profile != null) container.studyRepository.observeDecks(profile.id).first() else emptyList()
            if (profile != null) {
                combine(
                    container.studyRepository.observeVocabProgress(profile.id, wordId),
                    container.studyRepository.observeIsBookmarked(profile.id, BookmarkType.WORD, wordId.toString())
                ) { prog, marked -> prog to marked }.collect { (prog, marked) ->
                    _state.update { s ->
                        s.copy(
                            loading = false, word = word, progress = prog, decks = decks, bookmarked = marked,
                            noteDraft = if (s.noteDraft.isEmpty()) prog?.personalNote.orEmpty() else s.noteDraft
                        )
                    }
                }
            } else {
                _state.update { it.copy(loading = false, word = word) }
            }
        }
    }

    fun play(accent: Accent? = null) {
        val w = _state.value.word ?: return
        if (accent == null) playTextOrAsset(w.bundledAudioUs, w.bundledAudioGb, w.word)
        else {
            val asset = if (accent == Accent.US) w.bundledAudioUs ?: w.bundledAudioGb else w.bundledAudioGb ?: w.bundledAudioUs
            if (asset != null) speaker.playAsset(asset) else playAssetOrText(null, w.word)
        }
    }
    fun playExample() { _state.value.word?.exampleEn?.takeIf { it.isNotBlank() }?.let { playAssetOrText(null, it) } }

    fun toggleFavorite() {
        val pid = profileId ?: return notifyUser("Create a profile to save favorites.")
        launchSafe {
            val fav = container.studyRepository.toggleFavorite(pid, wordId)
            notifyUser(if (fav) "Added to favorites" else "Removed from favorites")
        }
    }

    fun toggleBookmark() {
        val pid = profileId ?: return
        val w = _state.value.word ?: return
        launchSafe {
            val on = container.studyRepository.toggleBookmark(pid, BookmarkType.WORD, w.id.toString(), w.word, w.translationAm.ifBlank { w.definitionEn })
            notifyUser(if (on) "Bookmarked" else "Bookmark removed")
        }
    }

    fun addToSrs() {
        val pid = profileId ?: return notifyUser("Create a profile to track vocabulary.")
        launchSafe {
            container.studyRepository.addWordToSrs(pid, wordId)
            notifyUser("Added to your flashcard review pool")
        }
    }

    fun setNoteDraft(v: String) = _state.update { it.copy(noteDraft = v) }
    fun saveNote() {
        val pid = profileId ?: return
        val draft = _state.value.noteDraft
        launchSafe {
            container.studyRepository.savePersonalWordNote(pid, wordId, draft)
            notifyUser("Saved to your vocabulary notebook")
        }
    }

    fun addToDeck(deckId: String) {
        val pid = profileId ?: return
        val w = _state.value.word ?: return
        launchSafe {
            container.studyRepository.addWordToDeck(pid, deckId, w)
            notifyUser("Added to deck")
        }
    }
}

// ==================== Grammar ====================

data class GrammarListState(
    val loading: Boolean = true,
    val level: CefrLevel? = null,
    val category: String? = null,
    val query: String = "",
    val topics: List<GrammarTopic> = emptyList(),
    val filtered: List<GrammarTopic> = emptyList(),
    val categories: List<String> = emptyList(),
    val glossary: List<GrammarGlossaryTermDto> = emptyList(),
    val showGlossary: Boolean = false
)

class GrammarViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(GrammarListState())
    val state: StateFlow<GrammarListState> = _state.asStateFlow()
    private var allTopics: List<GrammarTopic> = emptyList()

    init {
        launchSafe {
            BundledKnowledgeCache.ensureLoaded(container.appContext, container.db)
            _state.update { it.copy(glossary = BundledKnowledgeCache.grammarGlossary) }
        }
        launchSafe {
            container.contentRepository.observeGrammarCategories().collect { cats -> _state.update { it.copy(categories = cats) } }
        }
        launchSafe {
            container.contentRepository.observeGrammarTopics(null, null).collect { list ->
                allTopics = list
                applyFilters()
            }
        }
    }

    private fun applyFilters() {
        _state.update { s ->
            val q = s.query.trim().lowercase(Locale.ROOT)
            val filtered = allTopics.filter { t ->
                (s.level == null || t.level == s.level) &&
                    (s.category == null || t.category == s.category) &&
                    (q.isEmpty() || t.titleEn.lowercase(Locale.ROOT).contains(q) || t.titleAm.contains(s.query.trim()) ||
                        t.summaryEn.lowercase(Locale.ROOT).contains(q) || t.category.lowercase(Locale.ROOT).contains(q))
            }
            s.copy(loading = false, topics = allTopics, filtered = filtered)
        }
    }

    fun setLevel(lv: CefrLevel?) { _state.update { it.copy(level = lv) }; applyFilters() }
    fun setCategory(c: String?) { _state.update { it.copy(category = c) }; applyFilters() }
    fun setQuery(q: String) { _state.update { it.copy(query = q) }; applyFilters() }
    fun toggleGlossary() = _state.update { it.copy(showGlossary = !it.showGlossary) }
}

data class GrammarDetailState(
    val loading: Boolean = true,
    val topic: GrammarTopic? = null,
    val questions: List<Question> = emptyList(),
    val answers: Map<String, String> = emptyMap(),
    val bookmarked: Boolean = false,
    val finished: Boolean = false,
    val correct: Int = 0,
    val error: String? = null
)

class GrammarDetailViewModel(container: AppContainer, private val topicId: String) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(GrammarDetailState())
    val state: StateFlow<GrammarDetailState> = _state.asStateFlow()
    private var profileId: String? = null

    init {
        launchSafe(onError = { t -> _state.update { it.copy(loading = false, error = t.message) } }) {
            val profile = container.learnerRepository.getActiveProfile()
            profileId = profile?.id
            val topic = container.contentRepository.getGrammarTopic(topicId)
            val qs = container.contentRepository.getQuestionsForOwner(topicId)
            val marked = if (profile != null) container.studyRepository.observeIsBookmarked(profile.id, BookmarkType.GRAMMAR, topicId).first() else false
            _state.update { it.copy(loading = false, topic = topic, questions = qs, bookmarked = marked) }
        }
    }

    fun answer(q: Question, ans: String) {
        if (_state.value.answers.containsKey(q.id)) return
        _state.update { it.copy(answers = it.answers + (q.id to ans)) }
        val pid = profileId ?: return
        launchSafe {
            if (q.isCorrect(ans)) container.studyRepository.resolveIfCorrect(pid, q, ans)
            else container.studyRepository.recordMistake(pid, q, ans, "GRAMMAR")
        }
    }

    fun finishPractice() {
        val s = _state.value
        val topic = s.topic ?: return
        val pid = profileId ?: return
        val correct = s.questions.count { it.isCorrect(s.answers[it.id]) }
        launchSafe {
            val xp = (correct * 2).coerceAtLeast(2)
            container.learnerRepository.recordActivity(
                pid, "GRAMMAR_PRACTICE", Skill.GRAMMAR, topic.id, topic.titleEn, xp, 90, correct, s.questions.size
            )
            container.learnerRepository.evaluateAchievements(pid)
            _state.update { it.copy(finished = true, correct = correct) }
            notifyUser("+$xp XP · grammar practice logged")
        }
    }

    fun toggleBookmark() {
        val pid = profileId ?: return
        val t = _state.value.topic ?: return
        launchSafe {
            val on = container.studyRepository.toggleBookmark(pid, BookmarkType.GRAMMAR, t.id, t.titleEn, t.titleAm)
            _state.update { it.copy(bookmarked = on) }
        }
    }
}

// ==================== Phrases ====================

data class PhrasesState(
    val kind: PhraseKind = PhraseKind.PHRASAL_VERB,
    val level: CefrLevel? = null,
    val query: String = "",
    val items: List<PhraseEntry> = emptyList(),
    val counts: Map<PhraseKind, Int> = emptyMap(),
    val loading: Boolean = true
)

class PhrasesViewModel(container: AppContainer, initialKind: String?) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(PhrasesState(kind = PhraseKind.fromName(initialKind)))
    val state: StateFlow<PhrasesState> = _state.asStateFlow()
    private var observeJob: kotlinx.coroutines.Job? = null
    private var source: List<PhraseEntry> = emptyList()

    init {
        launchSafe {
            val counts = PhraseKind.entries.associateWith { container.contentRepository.countPhrases(it) }
            _state.update { it.copy(counts = counts) }
        }
        observe()
    }

    private fun observe() {
        observeJob?.cancel()
        val kind = _state.value.kind
        val lv = _state.value.level
        observeJob = viewModelScope.launch {
            container.contentRepository.observePhrases(kind, lv).collect { list ->
                source = list
                filter()
            }
        }
    }



    private fun filter() {
        val q = _state.value.query.trim().lowercase(Locale.ROOT)
        val filtered = if (q.isEmpty()) source else source.filter {
            it.phrase.lowercase(Locale.ROOT).contains(q) || it.meaningEn.lowercase(Locale.ROOT).contains(q) ||
                it.meaningAm.contains(_state.value.query.trim())
        }
        _state.update { it.copy(items = filtered, loading = false) }
    }

    fun setKind(k: PhraseKind) { _state.update { it.copy(kind = k, query = "", loading = true) }; observe() }
    fun setLevel(lv: CefrLevel?) { _state.update { it.copy(level = lv, loading = true) }; observe() }
    fun setQuery(q: String) { _state.update { it.copy(query = q) }; filter() }
    fun play(p: PhraseEntry) = playAssetOrText(null, p.exampleEn.ifBlank { p.phrase })

    fun toggleBookmark(p: PhraseEntry) = launchSafe {
        val profile = container.learnerRepository.getActiveProfile() ?: return@launchSafe
        val on = container.studyRepository.toggleBookmark(profile.id, BookmarkType.PHRASE, p.id, p.phrase, p.kind.titleEn)
        notifyUser(if (on) "Bookmarked '${p.phrase}'" else "Bookmark removed")
    }
}

// ==================== Pronunciation ====================

data class PronunciationState(
    val kind: String = "ALPHABET",
    val items: List<PronunciationItem> = emptyList(),
    val allItems: List<PronunciationItem> = emptyList(),
    val recording: Boolean = false,
    val lastRecording: File? = null,
    val playingRecording: Boolean = false,
    val micDenied: Boolean = false
)

class PronunciationViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(PronunciationState())
    val state: StateFlow<PronunciationState> = _state.asStateFlow()
    val kinds = listOf("ALPHABET", "VOWEL", "CONSONANT", "MINIMAL_PAIR", "PROSODY")

    init {
        launchSafe {
            container.contentRepository.observePronunciation(null).collect { all ->
                val k = _state.value.kind
                _state.update { it.copy(allItems = all, items = all.filter { item -> item.kind == k }) }
            }
        }
    }

    fun setKind(k: String) {
        val all = _state.value.allItems
        _state.update { it.copy(kind = k, items = all.filter { item -> item.kind == k }) }
    }

    fun play(item: PronunciationItem, accent: Accent) {
        val asset = if (accent == Accent.US) item.audioUs ?: item.audioGb else item.audioGb ?: item.audioUs
        if (asset != null) speaker.playAsset(asset)
        else playAssetOrText(null, item.exampleWords.joinToString(", "))
    }

    fun hasMicPermission(): Boolean = container.speechPracticeManager.hasMicPermission()

    fun toggleSelfRecording(hasPermission: Boolean) {
        if (!hasPermission) { _state.update { it.copy(micDenied = true) }; return }
        val mgr = container.speechPracticeManager
        if (_state.value.recording) {
            val f = runCatching { mgr.stopSelfRecording() }.getOrNull()
            _state.update { it.copy(recording = false, lastRecording = f) }
        } else {
            speaker.stop()
            runCatching { mgr.startSelfRecording() }.onSuccess {
                _state.update { s -> s.copy(recording = true, micDenied = false) }
            }.onFailure { t -> notifyUser(t.message ?: "Could not start microphone") }
        }
    }

    fun playRecording() {
        val f = _state.value.lastRecording ?: return
        speaker.playFile(f)
        _state.update { it.copy(playingRecording = true) }
    }

    fun clearMicDenied() = _state.update { it.copy(micDenied = false) }
}
