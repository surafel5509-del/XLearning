package com.englishmaster.academy.ui.study

import androidx.lifecycle.viewModelScope
import com.englishmaster.academy.core.common.*
import com.englishmaster.academy.di.AppContainer
import com.englishmaster.academy.domain.engine.srs.SpacedRepetitionEngine
import com.englishmaster.academy.domain.model.*
import com.englishmaster.academy.ui.util.AcademyViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

// ==================== SRS Home & Session ====================

data class SrsHomeState(
    val level: CefrLevel = CefrLevel.A1,
    val dueCount: Int = 0,
    val masteredCount: Int = 0,
    val trackedWords: Int = 0,
    val decks: List<FlashcardDeck> = emptyList(),
    val maxNew: Int = 8,
    val loading: Boolean = true
)

class SrsHomeViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(SrsHomeState())
    val state: StateFlow<SrsHomeState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val profile = container.learnerRepository.getActiveProfile() ?: return@launch
            val pid = profile.id
            combine(
                container.studyRepository.observeDueCount(pid),
                container.studyRepository.observeMasteredCount(pid),
                container.studyRepository.observeDecks(pid),
                container.studyRepository.observeAllVocabProgress(pid)
            ) { due, mastered, decks, all ->
                SrsHomeState(profile.currentLevel, due, mastered, all.size, decks, _state.value.maxNew, false)
            }.collect { _state.value = it }
        }
    }

    fun setMaxNew(n: Int) = _state.update { it.copy(maxNew = n) }
}

data class SrsSessionState(
    val loading: Boolean = true,
    val deck: FlashcardDeck? = null,
    val queue: List<FlashcardItem> = emptyList(),
    val index: Int = 0,
    val flipped: Boolean = false,
    val reviewed: Int = 0,
    val againCount: Int = 0,
    val finished: Boolean = false,
    val xpEarned: Int = 0,
    val elapsedSeconds: Int = 0
)

class SrsSessionViewModel(container: AppContainer, private val deckId: String?, private val maxNew: Int = 8) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(SrsSessionState())
    val state: StateFlow<SrsSessionState> = _state.asStateFlow()
    private var profileId: String? = null
    private var startedAt: Long = 0L

    init {
        startedAt = container.clock.nowMillis()
        launchSafe {
            val profile = container.learnerRepository.getActiveProfile()
            profileId = profile?.id
            if (profile == null) { _state.update { it.copy(loading = false) }; return@launchSafe }
            val deck = deckId?.let { id -> container.studyRepository.observeDecks(profile.id).first().firstOrNull { it.id == id } }
            val levels = listOfNotNull(deck?.levelFilter?.let { CefrLevel.fromCode(it) } ?: profile.currentLevel)
            val queue = container.studyRepository.buildStudySession(
                profile.id, levels, maxReviews = if (deckId != null) 40 else 30, maxNew = if (deckId != null) 0 else maxNew, deckId = deckId
            )
            _state.update { it.copy(loading = false, deck = deck, queue = queue) }
        }
    }

    fun flip() = _state.update { it.copy(flipped = true) }

    fun preview(rating: SrsRating): String {
        val card = _state.value.queue.getOrNull(_state.value.index) ?: return ""
        return SpacedRepetitionEngine.previewLabel(card.srs, rating)
    }

    fun playFront() {
        val c = _state.value.queue.getOrNull(_state.value.index) ?: return
        playTextOrAsset(c.audioUs, c.audioGb, c.front)
    }

    private val ratingInFlight = java.util.concurrent.atomic.AtomicBoolean(false)

    fun rate(rating: SrsRating) {
        val s = _state.value
        if (!s.flipped || s.finished) return
        val card = s.queue.getOrNull(s.index) ?: return
        val pid = profileId ?: return
        // Guard against rapid double-taps before reviewCard() advances the queue (prevents double XP/SRS writes).
        if (!ratingInFlight.compareAndSet(false, true)) return
        launchSafe {
            try {
                container.studyRepository.reviewCard(pid, card, rating, sessionElapsedSeconds = 15)
                val nextIndex = s.index + 1
                val done = nextIndex >= s.queue.size
                val reviewedCount = s.reviewed + 1
                val again = s.againCount + if (rating == SrsRating.AGAIN) 1 else 0
                if (done) {
                    val xp = (reviewedCount * 2 - again).coerceIn(2, 50)
                    val totalSecs = ((container.clock.nowMillis() - startedAt) / 1000L).toInt().coerceAtLeast(30)
                    container.learnerRepository.recordActivity(
                        pid, "SRS_REVIEW", Skill.VOCABULARY, s.deck?.id ?: "srs-${container.clock.today()}",
                        s.deck?.let { "SRS · ${it.name}" } ?: "Flashcard Review", xp, totalSecs,
                        reviewedCount - again, reviewedCount
                    )
                    container.learnerRepository.evaluateAchievements(pid)
                    _state.update { it.copy(finished = true, reviewed = reviewedCount, againCount = again, xpEarned = xp, elapsedSeconds = totalSecs) }
                } else {
                    _state.update { it.copy(index = nextIndex, flipped = false, reviewed = reviewedCount, againCount = again) }
                }
            } finally {
                ratingInFlight.set(false)
            }
        }
    }
}

// ==================== Custom Decks ====================

data class DecksState(
    val decks: List<FlashcardDeck> = emptyList(),
    val selectedDeckId: String? = null,
    val cards: List<FlashcardItem> = emptyList(),
    val wordSearch: String = "",
    val wordResults: List<VocabWord> = emptyList(),
    val loading: Boolean = true
)

class DecksViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(DecksState())
    val state: StateFlow<DecksState> = _state.asStateFlow()
    private var profileId: String? = null
    private var cardsJob: Job? = null
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            val profile = container.learnerRepository.getActiveProfile() ?: return@launch
            profileId = profile.id
            container.studyRepository.observeDecks(profile.id).collect { decks ->
                val selected = _state.value.selectedDeckId?.takeIf { id -> decks.any { it.id == id } } ?: decks.firstOrNull()?.id
                _state.update { it.copy(loading = false, decks = decks, selectedDeckId = selected) }
                observeCards(selected)
            }
        }
    }

    private fun observeCards(deckId: String?) {
        cardsJob?.cancel()
        if (deckId == null) { _state.update { it.copy(cards = emptyList()) }; return }
        val pid = profileId ?: return
        cardsJob = viewModelScope.launch {
            container.studyRepository.observeCustomCards(pid, deckId).collect { cards -> _state.update { it.copy(cards = cards) } }
        }
    }

    fun selectDeck(id: String?) {
        _state.update { it.copy(selectedDeckId = id) }
        observeCards(id)
    }

    fun createDeck(name: String, description: String, level: CefrLevel?) {
        val pid = profileId ?: return
        if (name.isBlank()) return
        launchSafe {
            val d = container.studyRepository.createDeck(pid, name, description, level)
            selectDeck(d.id)
            notifyUser("Deck '${d.name}' created")
        }
    }

    fun deleteDeck(id: String) {
        val pid = profileId ?: return
        launchSafe { container.studyRepository.deleteDeck(pid, id); notifyUser("Deck deleted") }
    }

    fun saveCard(front: String, backEn: String, backAm: String, example: String, id: Long = 0L) {
        val pid = profileId ?: return
        val deckId = _state.value.selectedDeckId ?: return notifyUser("Create or select a deck first.")
        if (front.isBlank() || backEn.isBlank()) { notifyUser("Front and English back are required."); return }
        launchSafe {
            container.studyRepository.saveCustomCard(pid, deckId, front, backEn, backAm, example, id = id)
            notifyUser(if (id == 0L) "Card added to deck" else "Card updated")
        }
    }

    fun deleteCard(id: Long) {
        val pid = profileId ?: return
        launchSafe { container.studyRepository.deleteCustomCard(pid, id) }
    }

    fun setWordSearch(q: String) {
        _state.update { it.copy(wordSearch = q) }
        searchJob?.cancel()
        if (q.trim().length < 2) { _state.update { it.copy(wordResults = emptyList()) }; return }
        searchJob = viewModelScope.launch {
            val res = runCatching { container.vocabularyRepository.searchWords(q, limit = 6) }.getOrDefault(emptyList())
            _state.update { if (it.wordSearch == q) it.copy(wordResults = res) else it }
        }
    }

    fun addWord(word: VocabWord) {
        val pid = profileId ?: return
        val deckId = _state.value.selectedDeckId ?: return
        launchSafe {
            container.studyRepository.addWordToDeck(pid, deckId, word)
            notifyUser("Added '${word.word}'")
        }
    }
}

// ==================== Notebook (Mistakes · Word notes · Personal notes · Bookmarks) ====================

data class NotebookState(
    val tab: Int = 0,
    val mistakes: List<MistakeRecord> = emptyList(),
    val showResolved: Boolean = false,
    val notebookWords: List<Pair<VocabWord, VocabProgress>> = emptyList(),
    val favorites: List<VocabWord> = emptyList(),
    val notes: List<PersonalNote> = emptyList(),
    val bookmarks: List<Bookmark> = emptyList(),
    val bookmarkFilter: BookmarkType? = null,
    val query: String = "",
    val loading: Boolean = true
)

class NotebookViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(NotebookState())
    val state: StateFlow<NotebookState> = _state.asStateFlow()
    private var profileId: String? = null
    private var bookmarkJob: Job? = null

    init {
        viewModelScope.launch {
            val profile = container.learnerRepository.getActiveProfile() ?: return@launch
            profileId = profile.id
            launch {
                combine(
                    container.studyRepository.observeMistakes(profile.id),
                    container.studyRepository.observeNotebookWords(profile.id),
                    container.studyRepository.observeNotes(profile.id),
                    container.studyRepository.observeFavoriteWords(profile.id)
                ) { m, w, n, f ->
                    _state.update { it.copy(loading = false, mistakes = m, notebookWords = w, notes = n, favorites = f) }
                }.collect()
            }
            observeBookmarks(null)
        }
    }

    private fun observeBookmarks(type: BookmarkType?) {
        bookmarkJob?.cancel()
        val pid = profileId ?: return
        bookmarkJob = viewModelScope.launch {
            container.studyRepository.observeBookmarks(pid, type).collect { b -> _state.update { it.copy(bookmarks = b, bookmarkFilter = type) } }
        }
    }

    fun setTab(tab: Int) = _state.update { it.copy(tab = tab.coerceIn(0, 3)) }
    fun setQuery(q: String) = _state.update { it.copy(query = q) }
    fun toggleResolved() = _state.update { it.copy(showResolved = !it.showResolved) }
    fun setBookmarkFilter(t: BookmarkType?) = observeBookmarks(t)

    fun resolveMistake(id: Long) {
        val pid = profileId ?: return
        launchSafe {
            container.studyRepository.markMistakeResolved(pid, id)
            container.learnerRepository.evaluateAchievements(pid)
        }
    }

    fun reopenMistake(id: Long) = launchSafe {
        val dao = container.db.studyDao()
        dao.getMistakeById(id)?.let { if (it.profileId == profileId) dao.updateMistake(it.copy(resolved = false)) }
    }
    fun deleteMistake(id: Long) {
        val pid = profileId ?: return
        launchSafe { container.studyRepository.deleteMistake(pid, id) }
    }

    fun saveWordNote(wordId: Long, note: String) {
        val pid = profileId ?: return
        launchSafe { container.studyRepository.savePersonalWordNote(pid, wordId, note); notifyUser("Word note saved") }
    }

    fun removeNotebookWord(wordId: Long) {
        val pid = profileId ?: return
        launchSafe { container.studyRepository.removeFromNotebook(pid, wordId) }
    }

    fun saveNote(note: PersonalNote) {
        val pid = profileId ?: return
        launchSafe {
            container.studyRepository.saveNote(note.copy(profileId = pid))
            notifyUser("Note saved")
        }
    }

    fun deleteNote(id: Long) {
        val pid = profileId ?: return
        launchSafe { container.studyRepository.deleteNote(pid, id) }
    }

    fun removeBookmark(b: Bookmark) {
        val pid = profileId ?: return
        launchSafe { container.studyRepository.toggleBookmark(pid, b.itemType, b.itemId, b.title, b.subtitle) }
    }
}

// ==================== Global Search ====================

data class GlobalSearchState(
    val query: String = "",
    val type: com.englishmaster.academy.domain.engine.search.SearchResultType? = null,
    val results: List<com.englishmaster.academy.domain.engine.search.GlobalSearchResult> = emptyList(),
    val searching: Boolean = false
)

class GlobalSearchViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(GlobalSearchState())
    val state: StateFlow<GlobalSearchState> = _state.asStateFlow()
    private var searchJob: Job? = null

    fun setQuery(q: String) { _state.update { it.copy(query = q) }; runSearch() }
    fun setType(t: com.englishmaster.academy.domain.engine.search.SearchResultType?) { _state.update { it.copy(type = t) }; runSearch() }

    private fun runSearch() {
        searchJob?.cancel()
        val s = _state.value
        if (s.query.trim().length < 2) { _state.update { it.copy(results = emptyList(), searching = false) }; return }
        _state.update { it.copy(searching = true) }
        searchJob = viewModelScope.launch {
            kotlinx.coroutines.delay(180L)
            val profile = container.learnerRepository.getActiveProfile()
            val cur = _state.value
            val res = runCatching {
                container.searchRepository.search(cur.query, profile?.currentLevel ?: CefrLevel.A1, profile?.id, cur.type)
            }.getOrDefault(emptyList())
            _state.update { it.copy(results = res, searching = false) }
        }
    }
}
