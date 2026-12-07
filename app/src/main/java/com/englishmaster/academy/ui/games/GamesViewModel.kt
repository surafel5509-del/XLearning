package com.englishmaster.academy.ui.games

import androidx.lifecycle.viewModelScope
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.GameType
import com.englishmaster.academy.data.repository.MatchingRound
import com.englishmaster.academy.data.repository.GameRepository.WordPuzzle
import com.englishmaster.academy.di.AppContainer
import com.englishmaster.academy.domain.engine.games.*
import com.englishmaster.academy.domain.model.*
import com.englishmaster.academy.ui.util.AcademyViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

// ==================== Arcade Hub ====================

data class GamesHubState(
    val level: CefrLevel = CefrLevel.A1,
    val highScores: Map<GameType, Int> = emptyMap(),
    val recent: List<GameSession> = emptyList(),
    val rivals: List<RivalProfile> = emptyList(),
    val loading: Boolean = true
)

class GamesHubViewModel(container: AppContainer) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(GamesHubState(rivals = container.gameRepository.rivals()))
    val state: StateFlow<GamesHubState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val profile = container.learnerRepository.getActiveProfile() ?: return@launch
            val highs = GameType.entries.associateWith { g -> container.learnerRepository.observeHighScore(profile.id, g).first() ?: 0 }
            container.learnerRepository.observeGameSessions(profile.id, 10).collect { recent ->
                _state.update { it.copy(loading = false, level = profile.currentLevel, highScores = highs, recent = recent) }
            }
        }
    }
}

// ==================== Unified Game Session ====================

data class RivalLogLine(
    val round: Int,
    val rivalName: String,
    val questionIndex: Int,
    val correct: Boolean,
    val points: Int,
    val ms: Long
)

data class GamePlayState(
    val gameType: GameType,
    val loading: Boolean = true,
    val level: CefrLevel = CefrLevel.A1,
    val message: String = "",
    val finished: Boolean = false,
    val scorePercent: Int = 0,
    val rawPoints: Int = 0,
    val correctCount: Int = 0,
    val totalCount: Int = 0,
    val stars: Int = 0,
    val xpEarned: Int = 0,
    val opponentScore: Int? = null,
    val won: Boolean? = null,
    val elapsedSeconds: Int = 0,
    val speedRemainingSeconds: Int = 60,

    // Matching
    val matching: MatchingRound? = null,
    val shuffledGlosses: List<String> = emptyList(),
    val selectedWordId: Long? = null,
    val selectedGloss: String? = null,
    val matchedWordIds: Set<Long> = emptySet(),
    val wrongPair: Pair<Long, String>? = null,

    // Memory
    val memoryCards: List<MemoryCard> = emptyList(),
    val revealedCardIds: Set<Int> = emptySet(),
    val matchedPairIds: Set<Int> = emptySet(),
    val moves: Int = 0,

    // Scramble / Spelling / Word puzzle
    val scrambles: List<ScrambleChallenge> = emptyList(),
    val spellingWords: List<VocabWord> = emptyList(),
    val wordPuzzles: List<WordPuzzle> = emptyList(),
    val itemIndex: Int = 0,
    val textInput: String = "",
    val cluesRevealed: Int = 1,
    val itemCorrect: List<Boolean> = emptyList(),
    val itemWrongAttempts: Int = 0,
    val itemLocked: Boolean = false,
    val showHint: Boolean = false,

    // Sentence building
    val sentences: List<SentenceBuilderChallenge> = emptyList(),
    val chosenTokenIndices: List<Int> = emptyList(),

    // Crossword
    val crossword: CrosswordPuzzle? = null,
    val activePlacedNumber: Int? = null,
    val solvedNumbers: Set<Int> = emptySet(),
    val revealedCells: Set<Pair<Int, Int>> = emptySet(),
    val crosswordInput: String = "",

    // Quiz-based games (grammar battle, speed quiz, missing word, listening, daily, local rival)
    val questions: List<Question> = emptyList(),
    val listeningTrack: ListeningTrack? = null,
    val answers: Map<String, String> = emptyMap(),
    val questionStartedAtMs: Long = 0L,
    val answerStreak: Int = 0,
    val rival: RivalProfile? = null,
    val rivalLog: List<RivalLogLine> = emptyList(),
    val cupRound: Int = 1,
    val useAmharicMatch: Boolean = true
)

class GamePlayViewModel(
    container: AppContainer,
    val gameType: GameType
) : AcademyViewModel(container) {
    private val _state = MutableStateFlow(GamePlayState(gameType = gameType))
    val state: StateFlow<GamePlayState> = _state.asStateFlow()
    private var profileId: String? = null
    private var timerJob: Job? = null
    private var mismatchJob: Job? = null
    private var memoryJob: Job? = null
    private var saved = false

    init { startNew() }

    fun startNew(amharicMatch: Boolean = _state.value.useAmharicMatch) {
        timerJob?.cancel()
        mismatchJob?.cancel()
        memoryJob?.cancel()
        saved = false
        _state.value = GamePlayState(gameType = gameType, useAmharicMatch = amharicMatch)
        launchSafe(onError = { t -> _state.update { it.copy(loading = false) }; notifyUser(t.message ?: "Could not load game") }) {
            val profile = container.learnerRepository.getActiveProfile()
            profileId = profile?.id
            val lv = profile?.currentLevel ?: CefrLevel.A1
            val now = container.clock.nowMillis()
            val repo = container.gameRepository
            _state.update { it.copy(level = lv, questionStartedAtMs = now) }
            when (gameType) {
                GameType.WORD_MATCHING -> {
                    val round = repo.buildMatching(lv, pairs = 6, useAmharic = amharicMatch)
                    _state.update {
                        it.copy(loading = false, matching = round, shuffledGlosses = round.pairs.map { p -> p.second }.shuffled(), totalCount = round.pairs.size)
                    }
                }
                GameType.MEMORY_CARDS -> {
                    val (cards, round) = repo.buildMemory(lv, pairs = 6)
                    _state.update { it.copy(loading = false, memoryCards = cards, totalCount = round.pairs.size) }
                }
                GameType.WORD_SCRAMBLE -> {
                    val list = repo.buildScramble(lv, count = 8, seed = now)
                    _state.update { it.copy(loading = false, scrambles = list, totalCount = list.size, itemCorrect = List(list.size) { false }) }
                }
                GameType.SPELLING_CHALLENGE -> {
                    val list = repo.buildSpelling(lv, count = 8)
                    _state.update { it.copy(loading = false, spellingWords = list, totalCount = list.size, itemCorrect = List(list.size) { false }) }
                }
                GameType.WORD_PUZZLE -> {
                    val list = repo.buildWordPuzzles(lv, count = 5)
                    _state.update { it.copy(loading = false, wordPuzzles = list, totalCount = list.size, itemCorrect = List(list.size) { false }) }
                }
                GameType.SENTENCE_BUILDING -> {
                    val list = repo.buildSentenceChallenges(lv, count = 5, seed = now)
                    _state.update { it.copy(loading = false, sentences = list, totalCount = list.size, itemCorrect = List(list.size) { false }) }
                }
                GameType.CROSSWORD -> {
                    val puzzle = repo.buildCrossword(lv, seed = container.clock.currentEpochDay())
                    val first = puzzle.placedWords.firstOrNull()?.number
                    _state.update {
                        it.copy(loading = false, crossword = puzzle, activePlacedNumber = first, totalCount = puzzle.placedWords.size)
                    }
                }
                GameType.LISTENING_CHALLENGE -> {
                    val track = repo.buildListeningChallenge(lv)
                    val qs = track?.let { t ->
                        container.contentRepository.getQuestionsForOwner(t.id).ifEmpty { container.contentRepository.getQuestions(t.questionIds) }
                    }.orEmpty()
                    _state.update { it.copy(loading = false, listeningTrack = track, questions = qs, totalCount = qs.size) }
                }
                GameType.GRAMMAR_BATTLE, GameType.LOCAL_RIVAL -> {
                    val count = if (gameType == GameType.LOCAL_RIVAL) 15 else 10
                    val qs = repo.buildQuizGame(gameType, lv, count)
                    val rival = repo.rivalFor(lv)
                    _state.update {
                        it.copy(loading = false, questions = qs, totalCount = qs.size, rival = rival)
                    }
                }
                GameType.SPEED_QUIZ, GameType.MISSING_WORD, GameType.DAILY_CHALLENGE -> {
                    val qs = repo.buildQuizGame(gameType, lv, 12)
                    _state.update { it.copy(loading = false, questions = qs, totalCount = qs.size) }
                }
            }
            timerJob = viewModelScope.launch {
                while (isActive) {
                    delay(1000L)
                    if (!_state.value.finished && !_state.value.loading) {
                        _state.update { s ->
                            val remain = if (gameType == GameType.SPEED_QUIZ) (s.speedRemainingSeconds - 1).coerceAtLeast(0) else s.speedRemainingSeconds
                            s.copy(elapsedSeconds = s.elapsedSeconds + 1, speedRemainingSeconds = remain)
                        }
                        if (gameType == GameType.SPEED_QUIZ && _state.value.speedRemainingSeconds <= 0) {
                            val answeredCount = _state.value.answers.size
                            finishGame(totalOverride = answeredCount.coerceAtLeast(1))
                            break
                        }
                    }
                }
            }
        }
    }

    // ---- Word matching ----
    fun selectWord(id: Long) {
        if (id in _state.value.matchedWordIds) return
        _state.update { it.copy(selectedWordId = id) }
        tryResolveMatch()
    }

    fun selectGloss(gloss: String) {
        _state.update { it.copy(selectedGloss = gloss) }
        tryResolveMatch()
    }

    private fun tryResolveMatch() {
        val s = _state.value
        val wId = s.selectedWordId ?: return
        val gloss = s.selectedGloss ?: return
        val pair = s.matching?.pairs?.firstOrNull { it.first.id == wId } ?: return
        if (pair.second == gloss) {
            val matched = s.matchedWordIds + wId
            _state.update {
                it.copy(matchedWordIds = matched, selectedWordId = null, selectedGloss = null, correctCount = matched.size, message = "✓ ${pair.first.word}")
            }
            playWordById(wId)
            if (s.matching != null && matched.size == s.matching.pairs.size) {
                finishGame(correctOverride = matched.size, totalOverride = s.matching.pairs.size)
            }
        } else {
            _state.update { it.copy(moves = it.moves + 1, wrongPair = wId to gloss, message = "Not a pair — try again") }
            mismatchJob?.cancel()
            mismatchJob = viewModelScope.launch {
                delay(650L)
                _state.update { it.copy(selectedWordId = null, selectedGloss = null, wrongPair = null) }
            }
        }
    }

    private fun playWordById(id: Long) {
        val w = _state.value.matching?.pairs?.firstOrNull { it.first.id == id }?.first ?: return
        playTextOrAsset(w.bundledAudioUs, w.bundledAudioGb, w.word)
    }

    // ---- Memory cards ----
    fun flipCard(cardId: Int) {
        val s = _state.value
        if (memoryJob?.isActive == true || cardId in s.revealedCardIds) return
        val card = s.memoryCards.firstOrNull { it.cardId == cardId } ?: return
        if (card.pairId in s.matchedPairIds) return
        val open = s.revealedCardIds + cardId
        _state.update { it.copy(revealedCardIds = open) }
        val openCards = s.memoryCards.filter { it.cardId in open }
        if (openCards.size == 2) {
            val (a, b) = openCards
            val isMatch = a.pairId == b.pairId && a.isWordSide != b.isWordSide
            val newMoves = s.moves + 1
            if (isMatch) {
                val matched = s.matchedPairIds + a.pairId
                _state.update {
                    it.copy(matchedPairIds = matched, revealedCardIds = emptySet(), moves = newMoves, correctCount = matched.size, message = "Pair found!")
                }
                val pairCount = s.memoryCards.size / 2
                if (matched.size == pairCount) {
                    finishGame(correctOverride = matched.size, totalOverride = pairCount, starsOverride = GameEngine.memoryStars(newMoves, pairCount))
                }
            } else {
                _state.update { it.copy(moves = newMoves) }
                memoryJob = viewModelScope.launch {
                    delay(900L)
                    _state.update { it.copy(revealedCardIds = emptySet()) }
                }
            }
        }
    }

    // ---- Text-entry word games ----
    fun setTextInput(v: String) = _state.update { it.copy(textInput = v) }
    fun toggleHint() = _state.update { it.copy(showHint = !it.showHint) }

    fun revealNextClue() {
        val s = _state.value
        val puzzle = s.wordPuzzles.getOrNull(s.itemIndex) ?: return
        _state.update { it.copy(cluesRevealed = (it.cluesRevealed + 1).coerceAtMost(puzzle.clues.size)) }
    }

    fun playSpellingTarget() {
        val w = _state.value.spellingWords.getOrNull(_state.value.itemIndex) ?: return
        playTextOrAsset(w.bundledAudioUs, w.bundledAudioGb, w.word)
    }

    fun submitTextItem() {
        val s = _state.value
        if (s.itemLocked) { advanceItem(); return }
        val input = s.textInput.trim()
        if (input.isEmpty()) return
        val (answer, ok) = when (gameType) {
            GameType.WORD_SCRAMBLE -> s.scrambles.getOrNull(s.itemIndex)?.answer.orEmpty() to
                GameEngine.checkSpelling(input, s.scrambles.getOrNull(s.itemIndex)?.answer.orEmpty())
            GameType.SPELLING_CHALLENGE -> s.spellingWords.getOrNull(s.itemIndex)?.word.orEmpty() to
                GameEngine.checkSpelling(input, s.spellingWords.getOrNull(s.itemIndex)?.word.orEmpty())
            GameType.WORD_PUZZLE -> s.wordPuzzles.getOrNull(s.itemIndex)?.word?.word.orEmpty() to
                GameEngine.checkSpelling(input, s.wordPuzzles.getOrNull(s.itemIndex)?.word?.word.orEmpty())
            else -> "" to false
        }
        if (answer.isBlank()) return
        val newCorrect = s.correctCount + if (ok) 1 else 0
        val pts = when {
            !ok -> 0
            gameType == GameType.WORD_PUZZLE -> (25 - (s.cluesRevealed - 1) * 5 - s.itemWrongAttempts * 4).coerceAtLeast(5)
            else -> (15 - s.itemWrongAttempts * 3).coerceAtLeast(5)
        }
        _state.update {
            val updated = it.itemCorrect.toMutableList().apply { if (it.itemIndex in indices) set(it.itemIndex, ok) }
            it.copy(
                itemLocked = true, correctCount = newCorrect, rawPoints = it.rawPoints + pts,
                itemCorrect = updated,
                message = if (ok) "Correct! +$pts pts" else "Answer: $answer"
            )
        }
        if (!ok && gameType == GameType.SPELLING_CHALLENGE) {
            s.spellingWords.getOrNull(s.itemIndex)?.let { w ->
                val pid = profileId
                if (pid != null) launchSafe { container.studyRepository.recordQuickWordAnswer(pid, w.id, false) }
            }
        } else if (ok && gameType == GameType.SPELLING_CHALLENGE) {
            s.spellingWords.getOrNull(s.itemIndex)?.let { w ->
                val pid = profileId
                if (pid != null) launchSafe { container.studyRepository.recordQuickWordAnswer(pid, w.id, true) }
            }
        }
    }

    fun advanceItem() {
        val s = _state.value
        if (s.itemIndex + 1 >= s.totalCount) {
            finishGame(correctOverride = s.correctCount, totalOverride = s.totalCount)
        } else {
            _state.update {
                it.copy(itemIndex = it.itemIndex + 1, textInput = "", cluesRevealed = 1, itemWrongAttempts = 0, itemLocked = false, showHint = false, message = "")
            }
        }
    }

    fun giveUpItem() {
        val s = _state.value
        if (s.itemLocked) return
        _state.update { it.copy(itemWrongAttempts = it.itemWrongAttempts + 1, message = "Check your spelling or reveal another clue.") }
        if (s.itemWrongAttempts >= 1) submitTextItemForceReveal()
    }

    private fun submitTextItemForceReveal() {
        val s = _state.value
        val answer = when (gameType) {
            GameType.WORD_SCRAMBLE -> s.scrambles.getOrNull(s.itemIndex)?.answer
            GameType.SPELLING_CHALLENGE -> s.spellingWords.getOrNull(s.itemIndex)?.word
            GameType.WORD_PUZZLE -> s.wordPuzzles.getOrNull(s.itemIndex)?.word?.word
            else -> null
        } ?: return
        _state.update { it.copy(itemLocked = true, message = "Answer: $answer") }
    }

    // ---- Sentence builder ----
    fun tapToken(tokenIdx: Int) {
        val s = _state.value
        if (s.itemLocked || tokenIdx in s.chosenTokenIndices) return
        val next = s.chosenTokenIndices + tokenIdx
        _state.update { it.copy(chosenTokenIndices = next) }
        val ch = s.sentences.getOrNull(s.itemIndex) ?: return
        if (next.size == ch.shuffledTokens.size) {
            val tokens = next.map { ch.shuffledTokens[it] }
            val ok = GameEngine.checkSentenceTokens(tokens, ch.correctSentence)
            _state.update {
                it.copy(
                    itemLocked = true,
                    correctCount = it.correctCount + if (ok) 1 else 0,
                    rawPoints = it.rawPoints + if (ok) 20 else 0,
                    message = if (ok) "✓ Natural sentence! +20 pts" else "Correct order: ${ch.correctSentence}"
                )
            }
        }
    }

    fun undoToken() = _state.update { if (!it.itemLocked) it.copy(chosenTokenIndices = it.chosenTokenIndices.dropLast(1)) else it }
    fun resetTokens() = _state.update { if (!it.itemLocked) it.copy(chosenTokenIndices = emptyList()) else it }

    // ---- Crossword ----
    fun selectPlacedWord(number: Int) {
        _state.update { it.copy(activePlacedNumber = number, crosswordInput = "", message = "") }
    }

    fun setCrosswordInput(v: String) {
        val s = _state.value
        val pw = s.crossword?.placedWords?.firstOrNull { it.number == s.activePlacedNumber } ?: return
        if (pw.number in s.solvedNumbers) return
        _state.update { it.copy(crosswordInput = v.uppercase().filter { ch -> ch.isLetter() }.take(pw.answer.length)) }
    }

    fun revealCrosswordCell() {
        val s = _state.value
        val pw = s.crossword?.placedWords?.firstOrNull { it.number == s.activePlacedNumber } ?: return
        if (pw.number in s.solvedNumbers) return
        val target = pw.answer.uppercase()
        val cur = s.crosswordInput
        val nextLen = (cur.length + 1).coerceAtMost(target.length)
        val cell = pw.row to pw.col
        val revealedCell = (pw.row + if (pw.direction == WordDirection.DOWN) nextLen - 1 else 0) to
            (pw.col + if (pw.direction == WordDirection.ACROSS) nextLen - 1 else 0)
        _state.update {
            it.copy(
                crosswordInput = target.take(nextLen),
                revealedCells = it.revealedCells + revealedCell + cell,
                rawPoints = (it.rawPoints - 3).coerceAtLeast(0)
            )
        }
    }

    fun submitCrosswordWord() {
        val s = _state.value
        val puzzle = s.crossword ?: return
        val pw = puzzle.placedWords.firstOrNull { it.number == s.activePlacedNumber } ?: return
        if (pw.number in s.solvedNumbers) return
        if (s.crosswordInput.length < pw.answer.length) {
            _state.update { it.copy(message = "Fill all ${pw.answer.length} letters first.") }
            return
        }
        if (s.crosswordInput.equals(pw.answer, ignoreCase = true)) {
            val solved = s.solvedNumbers + pw.number
            val nextOpen = puzzle.placedWords.firstOrNull { it.number !in solved }?.number
            val assisted = pw.answer.indices.any { idx ->
                val cell = (pw.row + if (pw.direction == WordDirection.DOWN) idx else 0) to
                    (pw.col + if (pw.direction == WordDirection.ACROSS) idx else 0)
                cell in s.revealedCells
            }
            _state.update {
                it.copy(
                    solvedNumbers = solved, correctCount = solved.size,
                    rawPoints = it.rawPoints + if (assisted) 8 else 15,
                    activePlacedNumber = nextOpen ?: pw.number, crosswordInput = "",
                    message = "✓ ${pw.answer.uppercase()} solved!"
                )
            }
            if (solved.size == puzzle.placedWords.size) {
                finishGame(correctOverride = solved.size, totalOverride = puzzle.placedWords.size, wonOverride = true)
            }
        } else {
            _state.update { it.copy(message = "Not correct yet — check crossing letters or reveal a letter (-3 pts).") }
        }
    }

    fun cellLetter(row: Int, col: Int): String {
        val s = _state.value
        val puzzle = s.crossword ?: return ""
        for (pw in puzzle.placedWords) {
            val idx = if (pw.direction == WordDirection.ACROSS) col - pw.col else row - pw.row
            val inWord = if (pw.direction == WordDirection.ACROSS) {
                row == pw.row && col in pw.col..pw.endCol
            } else {
                col == pw.col && row in pw.row..pw.endRow
            }
            if (!inWord || idx !in pw.answer.indices) continue
            if (pw.number in s.solvedNumbers) return pw.answer[idx].uppercase()
            if ((row to col) in s.revealedCells) return pw.answer[idx].uppercase()
            if (pw.number == s.activePlacedNumber) return s.crosswordInput.getOrNull(idx)?.toString().orEmpty()
        }
        return ""
    }

    fun numberAtCell(row: Int, col: Int): Int? =
        _state.value.crossword?.placedWords?.firstOrNull { it.row == row && it.col == col }?.number

    fun selectCell(row: Int, col: Int) {
        val puzzle = _state.value.crossword ?: return
        val candidates = puzzle.placedWords.filter { pw ->
            if (pw.direction == WordDirection.ACROSS) row == pw.row && col in pw.col..pw.endCol
            else col == pw.col && row in pw.row..pw.endRow
        }
        val pick = if (candidates.any { it.number == _state.value.activePlacedNumber }) _state.value.activePlacedNumber
        else candidates.firstOrNull { it.number !in _state.value.solvedNumbers }?.number ?: candidates.firstOrNull()?.number
        if (pick != null && pick != _state.value.activePlacedNumber) selectPlacedWord(pick)
    }

    // ---- Quiz-based games ----
    fun answerQuestion(q: Question, ans: String) {
        val s = _state.value
        if (s.finished || s.answers.containsKey(q.id)) return
        val now = container.clock.nowMillis()
        val elapsedMs = (now - s.questionStartedAtMs).coerceIn(200L, 60_000L)
        val ok = q.isCorrect(ans)
        val newStreak = if (ok) s.answerStreak + 1 else 0
        val earned = if (ok) GameEngine.speedQuizPoints(elapsedMs, 14_000L, s.answerStreak) else 0
        val newAnswers = s.answers + (q.id to ans)
        val newCorrect = s.correctCount + if (ok) 1 else 0
        var rivalScore = s.opponentScore ?: 0
        var log = s.rivalLog

        if ((gameType == GameType.GRAMMAR_BATTLE || gameType == GameType.LOCAL_RIVAL) && s.rival != null) {
            val turn = GameEngine.simulateRivalTurn(
                rival = s.rival, questionIndex = s.answers.size, skill = q.skill,
                questionDifficulty = q.difficulty, seed = now xor q.id.hashCode().toLong()
            )
            rivalScore += turn.rivalPointsEarned
            log = log + RivalLogLine(s.cupRound, s.rival.name, s.answers.size + 1, turn.rivalCorrect, turn.rivalPointsEarned, turn.rivalAnswerMs)
        }

        val pid = profileId
        if (pid != null) {
            launchSafe {
                if (ok) container.studyRepository.resolveIfCorrect(pid, q, ans)
                else container.studyRepository.recordMistake(pid, q, ans, "GAME_${gameType.name}")
            }
        }

        val nextIndex = s.answers.size + 1
        val done = when (gameType) {
            GameType.SPEED_QUIZ -> nextIndex >= s.questions.size
            GameType.LOCAL_RIVAL -> nextIndex >= s.questions.size
            else -> nextIndex >= s.questions.size
        }
        val nextRival = if (gameType == GameType.LOCAL_RIVAL && !done) {
            val round = nextIndex / 5 // 0,1,2 across 15 questions
            container.gameRepository.rivals().getOrElse((round + s.level.rank / 2).coerceAtMost(container.gameRepository.rivals().lastIndex)) { s.rival!! }
        } else s.rival

        _state.update {
            it.copy(
                answers = newAnswers, itemIndex = nextIndex.coerceAtMost((s.questions.size - 1).coerceAtLeast(0)),
                correctCount = newCorrect, rawPoints = it.rawPoints + earned, answerStreak = newStreak,
                questionStartedAtMs = now, opponentScore = if (s.rival != null) rivalScore else null,
                rivalLog = log, rival = nextRival,
                cupRound = if (gameType == GameType.LOCAL_RIVAL) (nextIndex / 5 + 1).coerceAtMost(3) else 1,
                message = if (earned > 0) "+$earned pts (streak $newStreak)" else "Correct: ${q.correctAnswer}"
            )
        }
        if (done) {
            val pts = _state.value.rawPoints
            val rivalPts = if (_state.value.rival != null) rivalScore else null
            finishGame(
                correctOverride = newCorrect, totalOverride = s.questions.size,
                opponentOverride = rivalPts,
                wonOverride = rivalPts?.let { pts > it },
                rawPointsOverride = pts
            )
        }
    }

    fun playListeningGame() {
        val t = _state.value.listeningTrack ?: return
        speaker.playAsset(t.audioPath)
    }

    // ---- Completion & anti-farming ----
    fun finishGame(
        correctOverride: Int? = null,
        totalOverride: Int? = null,
        starsOverride: Int? = null,
        opponentOverride: Int? = null,
        wonOverride: Boolean? = null,
        rawPointsOverride: Int? = null
    ) {
        val s = _state.value
        if (s.finished || saved) return
        timerJob?.cancel()
        val correct = correctOverride ?: s.correctCount
        val total = (totalOverride ?: s.totalCount).coerceAtLeast(1)
        val pct = ((correct * 100) / total).coerceIn(0, 100)
        val stars = starsOverride ?: when { pct >= 90 -> 3; pct >= 70 -> 2; pct >= 40 -> 1; else -> 0 }
        val pts = rawPointsOverride ?: when {
            s.rawPoints > 0 -> s.rawPoints
            gameType == GameType.WORD_MATCHING -> (100 - s.moves * 8).coerceAtLeast(20)
            gameType == GameType.MEMORY_CARDS -> (120 - s.moves * 4).coerceAtLeast(20)
            else -> pct
        }
        val won = wonOverride
        val xp = GameEngine.gameXp(gameType, pct, wonAgainstRival = won == true)
        saved = true
        _state.update {
            it.copy(
                finished = true, correctCount = correct, totalCount = total, scorePercent = pct,
                rawPoints = pts, stars = stars, xpEarned = xp, opponentScore = opponentOverride ?: it.opponentScore, won = won
            )
        }
        val pid = profileId ?: return
        launchSafe {
            container.learnerRepository.recordGameSession(
                profileId = pid, gameType = gameType, score = pts, stars = stars,
                opponentScore = opponentOverride ?: s.opponentScore, won = won, xpEarned = xp,
                correctCount = correct, totalCount = total, durationSeconds = s.elapsedSeconds.coerceAtLeast(15),
                metadata = mapOf("level" to s.level.code, "percent" to pct.toString())
            )
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        super.onCleared()
    }
}
