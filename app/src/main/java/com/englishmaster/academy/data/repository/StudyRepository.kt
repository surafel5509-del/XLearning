package com.englishmaster.academy.data.repository

import androidx.room.withTransaction
import com.englishmaster.academy.core.common.BookmarkType
import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.ClockProvider
import com.englishmaster.academy.core.common.Skill
import com.englishmaster.academy.core.common.SrsCardState
import com.englishmaster.academy.core.common.SrsRating
import com.englishmaster.academy.core.database.AcademyDatabase
import com.englishmaster.academy.core.database.entity.*
import com.englishmaster.academy.data.mapper.SeedCodecs
import com.englishmaster.academy.data.mapper.toDomain
import com.englishmaster.academy.domain.engine.srs.SpacedRepetitionEngine
import com.englishmaster.academy.domain.model.*
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class StudyRepository(
    private val db: AcademyDatabase,
    private val clock: ClockProvider
) {
    private val studyDao get() = db.studyDao()
    private val notebookDao get() = db.notebookDao()
    private val lexiconDao get() = db.lexiconDao()

    // ---------------- Vocab progress / favorites / personal notebook ----------------
    fun observeAllVocabProgress(profileId: String): Flow<Map<Long, VocabProgress>> =
        studyDao.observeAllVocabProgress(profileId).map { list -> list.associate { it.wordId to it.toDomain() } }
    fun observeVocabProgress(profileId: String, wordId: Long): Flow<VocabProgress?> =
        studyDao.observeVocabProgress(profileId, wordId).map { it?.toDomain() }
    suspend fun getVocabProgress(profileId: String, wordId: Long): VocabProgress? =
        studyDao.getVocabProgress(profileId, wordId)?.toDomain()

    fun observeFavoriteWords(profileId: String): Flow<List<VocabWord>> =
        studyDao.observeFavoriteWords(profileId).map { rows ->
            val byId = lexiconDao.getWordsByIds(rows.map { it.wordId }).associateBy { it.id }
            rows.mapNotNull { byId[it.wordId]?.toDomain() }
        }

    fun observeNotebookWords(profileId: String): Flow<List<Pair<VocabWord, VocabProgress>>> =
        studyDao.observeNotebookWords(profileId).map { rows ->
            val byId = lexiconDao.getWordsByIds(rows.map { it.wordId }).associateBy { it.id }
            rows.mapNotNull { r -> byId[r.wordId]?.let { w -> w.toDomain() to r.toDomain() } }
        }

    fun observeMasteredCount(profileId: String): Flow<Int> = studyDao.observeMasteredWordCount(profileId)
    fun observeDueCount(profileId: String): Flow<Int> = studyDao.observeDueReviewCount(profileId, clock.nowMillis())

    suspend fun toggleFavorite(profileId: String, wordId: Long): Boolean {
        val prev = studyDao.getVocabProgress(profileId, wordId)
        val next = !(prev?.isFavorite ?: false)
        studyDao.upsertVocabProgress(baseProgress(profileId, wordId, prev).copy(isFavorite = next))
        return next
    }

    suspend fun savePersonalWordNote(profileId: String, wordId: Long, note: String, inNotebook: Boolean = true) {
        val prev = studyDao.getVocabProgress(profileId, wordId)
        studyDao.upsertVocabProgress(
            baseProgress(profileId, wordId, prev).copy(
                personalNote = note.trim(),
                isInNotebook = inNotebook || note.isNotBlank()
            )
        )
    }

    suspend fun removeFromNotebook(profileId: String, wordId: Long) {
        val prev = studyDao.getVocabProgress(profileId, wordId) ?: return
        studyDao.upsertVocabProgress(prev.copy(isInNotebook = false))
    }

    // ---------------- Spaced Repetition ----------------
    suspend fun buildStudySession(
        profileId: String,
        levels: List<CefrLevel>,
        maxReviews: Int = 30,
        maxNew: Int = 8,
        deckId: String? = null
    ): List<FlashcardItem> {
        val now = clock.nowMillis()
        if (deckId != null) {
            // Named-deck sessions study only that deck's cards; dictionary words added to a deck live as custom cards.
            val deckCards = studyDao.getDueCustomCardsForDeck(profileId, deckId, now, maxReviews).map { it.toFlashcard() }
            return SpacedRepetitionEngine.buildQueue(deckCards, emptyList(), maxReviews, maxNew = 0)
        }

        val dueProgress = studyDao.getDueReviews(profileId, now, maxReviews)
        val dueWords = if (dueProgress.isEmpty()) emptyMap() else
            lexiconDao.getWordsByIds(dueProgress.map { it.wordId }).associateBy { it.id }

        val dueVocab = dueProgress.mapNotNull { p ->
            dueWords[p.wordId]?.toDomain()?.let { w -> wordToFlashcard(w, p.toDomain()) }
        }

        val newWords = studyDao.getNewWordsForSrs(profileId, levels.map { it.code }, maxNew)
            .filter { it.translationAm.isNotBlank() || it.definitionEn.isNotBlank() }
            .map { w -> wordToFlashcard(w.toDomain(), null) }

        val customDue = studyDao.getDueCustomCards(profileId, now, maxReviews).map { it.toFlashcard() }

        return SpacedRepetitionEngine.buildQueue(dueVocab + customDue, newWords, maxReviews, maxNew)
    }

    suspend fun addWordToSrs(profileId: String, wordId: Long) {
        val prev = studyDao.getVocabProgress(profileId, wordId)
        if (prev == null || (prev.srsState == "NEW" && !prev.srsEnrolled)) {
            studyDao.upsertVocabProgress(baseProgress(profileId, wordId, prev).copy(srsEnrolled = true))
        }
    }

    suspend fun addLessonWordsToSrs(profileId: String, wordIds: List<Long>, limit: Int = 10) {
        val now = clock.nowMillis()
        val items = wordIds.take(limit).map { wid ->
            val prev = studyDao.getVocabProgress(profileId, wid)
            baseProgress(profileId, wid, prev).copy(
                timesSeen = (prev?.timesSeen ?: 0) + 1,
                srsEnrolled = true,
                lastReviewedAt = prev?.lastReviewedAt ?: now
            )
        }
        if (items.isNotEmpty()) studyDao.upsertVocabProgressBatch(items)
    }

    suspend fun reviewCard(profileId: String, card: FlashcardItem, rating: SrsRating, sessionElapsedSeconds: Int = 15): SrsFields =
        db.withTransaction {
            val now = clock.nowMillis()
            val next = SpacedRepetitionEngine.review(
                card.srs, rating, now,
                cardSeed = card.customCardId?.let { -it } ?: card.wordId ?: 0L
            )
            val correct = rating != SrsRating.AGAIN
            if (card.customCardId != null) {
                val prev = studyDao.getCustomCard(card.customCardId)
                if (prev != null && prev.profileId == profileId) {
                    studyDao.upsertCustomCard(
                        prev.copy(
                            srsEaseFactor = next.easeFactor, srsIntervalDays = next.intervalDays,
                            srsRepetitions = next.repetitions, srsLapses = next.lapses,
                            srsDueAt = next.dueAtMillis, srsState = next.state.name, lastReviewedAt = now
                        )
                    )
                }
            }
            // Mirror dictionary-linked deck study onto vocab_progress as well (mastery & stats stay consistent).
            if (card.wordId != null) {
                val prev = studyDao.getVocabProgress(profileId, card.wordId)
                val base = baseProgress(profileId, card.wordId, prev)
                studyDao.upsertVocabProgress(
                    base.copy(
                        masteryLevel = SpacedRepetitionEngine.masteryLevel(next),
                        timesSeen = base.timesSeen + 1,
                        timesCorrect = base.timesCorrect + if (correct) 1 else 0,
                        timesWrong = base.timesWrong + if (!correct) 1 else 0,
                        srsEaseFactor = next.easeFactor, srsIntervalDays = next.intervalDays,
                        srsRepetitions = next.repetitions, srsLapses = next.lapses,
                        srsDueAt = next.dueAtMillis, srsState = next.state.name,
                        srsEnrolled = true, lastReviewedAt = now
                    )
                )
            }
            next
        }

    suspend fun recordQuickWordAnswer(profileId: String, wordId: Long, correct: Boolean) {
        val prev = studyDao.getVocabProgress(profileId, wordId)
        val base = baseProgress(profileId, wordId, prev)
        val next = SpacedRepetitionEngine.review(
            base.toDomain().srs, if (correct) SrsRating.GOOD else SrsRating.AGAIN, clock.nowMillis(), wordId
        )
        studyDao.upsertVocabProgress(
            base.copy(
                masteryLevel = SpacedRepetitionEngine.masteryLevel(next),
                timesSeen = base.timesSeen + 1,
                timesCorrect = base.timesCorrect + if (correct) 1 else 0,
                timesWrong = base.timesWrong + if (!correct) 1 else 0,
                srsEaseFactor = next.easeFactor, srsIntervalDays = next.intervalDays,
                srsRepetitions = next.repetitions, srsLapses = next.lapses,
                srsDueAt = next.dueAtMillis, srsState = next.state.name,
                srsEnrolled = true, lastReviewedAt = clock.nowMillis()
            )
        )
    }

    // ---------------- Custom flashcard decks ----------------
    fun observeDecks(profileId: String): Flow<List<FlashcardDeck>> =
        studyDao.observeDecks(profileId).map { list -> list.map { it.toDomain() } }
    fun observeCustomCards(profileId: String, deckId: String): Flow<List<FlashcardItem>> =
        studyDao.observeCustomCards(profileId, deckId).map { list -> list.map { it.toFlashcard() } }

    suspend fun createDeck(
        profileId: String, name: String, description: String = "",
        levelFilter: CefrLevel? = null, categoryFilter: String? = null
    ): FlashcardDeck {
        val deck = FlashcardDeckEntity(
            id = "deck_${UUID.randomUUID().toString().take(8)}", profileId = profileId,
            name = name.trim().ifBlank { "My Deck" }.take(60), description = description.trim(),
            levelFilter = levelFilter?.code, categoryFilter = categoryFilter, createdAt = clock.nowMillis()
        )
        studyDao.upsertDeck(deck)
        return deck.toDomain()
    }

    suspend fun deleteDeck(profileId: String, deckId: String) = db.withTransaction {
        if (studyDao.getOwnedDeck(deckId, profileId) == null) return@withTransaction
        studyDao.deleteCardsInDeck(deckId, profileId)
        studyDao.deleteDeck(deckId, profileId)
    }

    suspend fun saveCustomCard(
        profileId: String, deckId: String, front: String, backEn: String, backAm: String = "",
        example: String = "", wordId: Long? = null, id: Long = 0
    ): Long {
        val ownedById = if (id > 0) studyDao.getCustomCard(id)?.takeIf { it.profileId == profileId } else null
        val existingWordCard = if (ownedById == null && wordId != null) {
            studyDao.getAllCustomCards(profileId).firstOrNull { it.deckId == deckId && it.wordId == wordId }
        } else null
        val prev = ownedById ?: existingWordCard
        val deck = studyDao.getOwnedDeck(deckId, profileId) ?: return 0L
        return studyDao.upsertCustomCard(
            CustomFlashcardEntity(
                id = prev?.id ?: 0L, profileId = profileId, deckId = deck.id, wordId = wordId,
                frontText = front.trim(), backText = backEn.trim(), backAm = backAm.trim(), example = example.trim(),
                srsEaseFactor = prev?.srsEaseFactor ?: 2.5f, srsIntervalDays = prev?.srsIntervalDays ?: 0,
                srsRepetitions = prev?.srsRepetitions ?: 0, srsLapses = prev?.srsLapses ?: 0,
                srsDueAt = prev?.srsDueAt ?: 0L, srsState = prev?.srsState ?: "NEW",
                lastReviewedAt = prev?.lastReviewedAt
            )
        )
    }

    suspend fun addWordToDeck(profileId: String, deckId: String, word: VocabWord): Long =
        saveCustomCard(profileId, deckId, word.word, word.definitionEn, word.translationAm, word.exampleEn, word.id)

    suspend fun deleteCustomCard(profileId: String, id: Long) = studyDao.deleteCustomCard(id, profileId)

    // ---------------- Mistake Detection Notebook ----------------
    fun observeMistakes(profileId: String): Flow<List<MistakeRecord>> =
        studyDao.observeMistakes(profileId).map { list -> list.map { it.toDomain() } }
    suspend fun getUnresolvedMistakes(profileId: String): List<MistakeRecord> =
        studyDao.getUnresolvedMistakes(profileId).map { it.toDomain() }

    /** Deduplicates unresolved mistakes per question by incrementing `occurrences`. */
    suspend fun recordMistake(
        profileId: String, question: Question, userAnswer: String, sourceType: String = "QUIZ"
    ) {
        val now = clock.nowMillis()
        val open = studyDao.findOpenMistakeByQuestion(profileId, question.id)
        if (open != null) {
            studyDao.updateMistake(
                open.copy(occurrences = open.occurrences + 1, userAnswer = userAnswer, lastOccurredAt = now)
            )
        } else {
            studyDao.insertMistake(
                MistakeEntity(
                    profileId = profileId, questionId = question.id, sourceType = sourceType,
                    skill = question.skill.name, topicTag = question.topicTag,
                    promptText = question.promptEn.ifBlank { question.contextText },
                    userAnswer = userAnswer.take(300), correctAnswer = question.correctAnswer,
                    explanationEn = question.explanationEn, explanationAm = question.explanationAm,
                    resolved = false, occurrences = 1, lastOccurredAt = now
                )
            )
        }
    }

    suspend fun recordMistakes(profileId: String, questions: List<Question>, answers: Map<String, String?>, sourceType: String) {
        for (q in questions) {
            val ans = answers[q.id]
            if (!q.isCorrect(ans)) recordMistake(profileId, q, ans ?: "(no answer)", sourceType)
        }
    }

    suspend fun markMistakeResolved(profileId: String, mistakeId: Long) {
        studyDao.markMistakeResolved(mistakeId, profileId)
    }

    /** When a learner answers a previously missed question correctly, resolve its open mistake entry. */
    suspend fun resolveIfCorrect(profileId: String, question: Question, answer: String?): Boolean {
        if (!question.isCorrect(answer)) return false
        val open = studyDao.findOpenMistakeByQuestion(profileId, question.id) ?: return false
        studyDao.markMistakeResolved(open.id, profileId)
        return true
    }

    suspend fun deleteMistake(profileId: String, mistakeId: Long) = studyDao.deleteMistake(mistakeId, profileId)

    // ---------------- Personal notes ----------------
    fun observeNotes(profileId: String): Flow<List<PersonalNote>> =
        notebookDao.observeNotes(profileId).map { list -> list.map { it.toDomain() } }
    suspend fun searchNotes(profileId: String, query: String): List<PersonalNote> =
        notebookDao.searchNotes(profileId, query.trim()).map { it.toDomain() }
    suspend fun getNote(id: Long): PersonalNote? = notebookDao.getNote(id)?.toDomain()

    suspend fun saveNote(note: PersonalNote): Long {
        val now = clock.nowMillis()
        return notebookDao.upsertNote(
            NoteEntity(
                id = note.id, profileId = note.profileId, title = note.title.trim(), body = note.body,
                linkedType = note.linkedType?.name, linkedId = note.linkedId,
                tagsJson = SeedCodecs.strings(note.tags), colorKey = note.colorKey, isPinned = note.isPinned,
                createdAt = if (note.createdAt > 0) note.createdAt else now, updatedAt = now
            )
        )
    }

    suspend fun deleteNote(profileId: String, noteId: Long) = notebookDao.deleteNote(noteId, profileId)

    // ---------------- Universal bookmarks ----------------
    fun observeBookmarks(profileId: String, type: BookmarkType? = null): Flow<List<Bookmark>> {
        val src = if (type == null) notebookDao.observeBookmarks(profileId) else notebookDao.observeBookmarksByType(profileId, type.name)
        return src.map { list -> list.mapNotNull { it.toDomain() } }
    }
    fun observeIsBookmarked(profileId: String, type: BookmarkType, itemId: String): Flow<Boolean> =
        notebookDao.observeIsBookmarked(profileId, type.name, itemId)

    suspend fun toggleBookmark(profileId: String, type: BookmarkType, itemId: String, title: String, subtitle: String = ""): Boolean {
        val exists = notebookDao.isBookmarked(profileId, type.name, itemId)
        if (exists) {
            notebookDao.deleteBookmark(profileId, type.name, itemId)
            return false
        }
        notebookDao.upsertBookmark(
            BookmarkEntity(profileId, type.name, itemId, title.take(120), subtitle.take(160), clock.nowMillis())
        )
        return true
    }

    // ---------------- Converters ----------------
    private fun baseProgress(profileId: String, wordId: Long, prev: VocabProgressEntity?): VocabProgressEntity =
        prev ?: VocabProgressEntity(profileId = profileId, wordId = wordId)

    private fun wordToFlashcard(w: VocabWord, p: VocabProgress?): FlashcardItem = FlashcardItem(
        key = "w_${w.id}", wordId = w.id, customCardId = null, deckId = null,
        front = w.word, backEn = w.definitionEn, backAm = w.translationAm, example = w.exampleEn,
        ipa = w.ipaUs.ifBlank { w.ipaGb }, audioUs = w.bundledAudioUs, audioGb = w.bundledAudioGb,
        masteryLevel = p?.masteryLevel ?: 0, srs = p?.srs ?: SrsFields()
    )

    fun VocabProgressEntity.toDomain() = VocabProgress(
        profileId = profileId, wordId = wordId, isFavorite = isFavorite, isInNotebook = isInNotebook,
        personalNote = personalNote, masteryLevel = masteryLevel, timesSeen = timesSeen,
        timesCorrect = timesCorrect, timesWrong = timesWrong, srs = toSrs()
    )

    fun VocabProgressEntity.toSrs() = SrsFields(
        easeFactor = srsEaseFactor, intervalDays = srsIntervalDays, repetitions = srsRepetitions,
        lapses = srsLapses, dueAtMillis = srsDueAt,
        state = runCatching { SrsCardState.valueOf(srsState) }.getOrDefault(SrsCardState.NEW),
        lastReviewedAt = lastReviewedAt
    )

    fun FlashcardDeckEntity.toDomain() = FlashcardDeck(id, profileId, name, description, levelFilter, categoryFilter, createdAt)

    fun CustomFlashcardEntity.toFlashcard() = FlashcardItem(
        key = "c_$id", wordId = wordId, customCardId = id, deckId = deckId,
        front = frontText, backEn = backText, backAm = backAm, example = example, ipa = "",
        audioUs = null, audioGb = null,
        masteryLevel = SpacedRepetitionEngine.masteryLevel(toSrs()), srs = toSrs()
    )

    fun CustomFlashcardEntity.toSrs() = SrsFields(
        easeFactor = srsEaseFactor, intervalDays = srsIntervalDays, repetitions = srsRepetitions,
        lapses = srsLapses, dueAtMillis = srsDueAt,
        state = runCatching { SrsCardState.valueOf(srsState) }.getOrDefault(SrsCardState.NEW),
        lastReviewedAt = lastReviewedAt
    )

    fun MistakeEntity.toDomain() = MistakeRecord(
        id = id, profileId = profileId, questionId = questionId, sourceType = sourceType,
        skill = Skill.fromName(skill), topicTag = topicTag, promptText = promptText,
        userAnswer = userAnswer, correctAnswer = correctAnswer, explanationEn = explanationEn,
        explanationAm = explanationAm, resolved = resolved, occurrences = occurrences, lastOccurredAt = lastOccurredAt
    )

    fun NoteEntity.toDomain() = PersonalNote(
        id = id, profileId = profileId, title = title, body = body,
        linkedType = linkedType?.let { runCatching { BookmarkType.valueOf(it) }.getOrNull() },
        linkedId = linkedId, tags = SeedCodecs.parseStrings(tagsJson), colorKey = colorKey,
        isPinned = isPinned, createdAt = createdAt, updatedAt = updatedAt
    )

    fun BookmarkEntity.toDomain(): Bookmark? {
        val type = runCatching { BookmarkType.valueOf(itemType) }.getOrNull() ?: return null
        return Bookmark(profileId, type, itemId, title, subtitle, createdAt)
    }
}
