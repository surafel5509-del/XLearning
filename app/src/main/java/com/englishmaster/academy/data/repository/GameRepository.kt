package com.englishmaster.academy.data.repository

import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.ClockProvider
import com.englishmaster.academy.core.common.GameType
import com.englishmaster.academy.core.common.Skill
import com.englishmaster.academy.domain.engine.games.CrosswordPuzzle
import com.englishmaster.academy.domain.engine.games.GameEngine
import com.englishmaster.academy.domain.engine.games.MemoryCard
import com.englishmaster.academy.domain.engine.games.RivalProfile
import com.englishmaster.academy.domain.engine.games.ScrambleChallenge
import com.englishmaster.academy.domain.engine.games.SentenceBuilderChallenge
import com.englishmaster.academy.domain.model.ListeningTrack
import com.englishmaster.academy.domain.model.Question
import com.englishmaster.academy.domain.model.VocabWord
import kotlinx.coroutines.flow.first

data class MatchingRound(val pairs: List<Pair<VocabWord, String>>)

class GameRepository(
    private val contentRepository: ContentRepository,
    private val vocabularyRepository: VocabularyRepository,
    private val assessmentRepository: AssessmentRepository,
    private val clock: ClockProvider
) {
    private fun levelBand(level: CefrLevel): List<CefrLevel> =
        listOfNotNull(level.previous, level, level.next).distinct()

    suspend fun wordPool(level: CefrLevel, limit: Int = 40, requireAmharic: Boolean = false): List<VocabWord> {
        val raw = vocabularyRepository.getRandomWords(listOf(level) + levelBand(level), limit * 3)
        val filtered = raw.filter { w ->
            w.word.length in 3..10 && w.word.all { it.isLetter() } &&
                (!requireAmharic || w.translationAm.isNotBlank())
        }
        if (filtered.size >= limit) return filtered.take(limit)
        return (filtered + raw).distinctBy { it.id }.take(limit)
    }

    suspend fun buildMatching(level: CefrLevel, pairs: Int = 6, useAmharic: Boolean = true): MatchingRound {
        val pool = if (useAmharic) {
            val curated = vocabularyRepository.getRandomWords(listOf(level), pairs * 6)
                .filter { it.translationAm.isNotBlank() && it.translationSource == "CURATED" }
            val backfill = wordPool(level, pairs * 3, requireAmharic = true)
            (curated + backfill).distinctBy { it.id }
        } else wordPool(level, pairs * 3)

        val chosen = mutableListOf<Pair<VocabWord, String>>()
        val usedGlosses = mutableSetOf<String>()
        for (w in pool) {
            val gloss = if (useAmharic) primaryGloss(w.translationAm) else w.definitionEn
            val key = gloss.lowercase().take(12)
            if (gloss.isBlank() || key in usedGlosses) continue
            usedGlosses += key
            chosen += w to gloss
            if (chosen.size == pairs) break
        }
        return MatchingRound(chosen)
    }

    suspend fun buildMemory(level: CefrLevel, pairs: Int = 6, seed: Long = clock.nowMillis()): Pair<List<MemoryCard>, MatchingRound> {
        val round = buildMatching(level, pairs, useAmharic = true)
        val cards = GameEngine.createMemoryGrid(round.pairs.map { it.first.word to it.second }, seed)
        return cards to round
    }

    suspend fun buildScramble(level: CefrLevel, count: Int = 8, seed: Long = clock.nowMillis()): List<ScrambleChallenge> =
        wordPool(level, count, requireAmharic = false).mapIndexed { i, w ->
            GameEngine.createScramble(w, seed + i * 31L)
        }

    suspend fun buildSpelling(level: CefrLevel, count: Int = 8): List<VocabWord> =
        wordPool(level, count).sortedBy { it.bundledAudioUs == null }

    data class WordPuzzle(
        val word: VocabWord,
        val clues: List<String>
    )

    suspend fun buildWordPuzzles(level: CefrLevel, count: Int = 5): List<WordPuzzle> =
        wordPool(level, count).map { w ->
            val maskedExample = if (w.exampleEn.isNotBlank()) {
                w.exampleEn.replace(Regex(Regex.escape(w.word), RegexOption.IGNORE_CASE), "_____")
            } else ""
            buildList {
                add("It is a ${w.partOfSpeech} with ${w.word.length} letters (${w.level.shortLabel}).")
                add("Starts with '${w.word.first().uppercase()}' and ends with '${w.word.last().uppercase()}'.")
                if (w.translationAm.isNotBlank()) add("Amharic meaning: ${w.translationAm}")
                add("Definition: ${w.definitionEn}")
                if (maskedExample.isNotBlank() && maskedExample != w.exampleEn) add("Example: $maskedExample")
            }.let { WordPuzzle(w, it) }
        }

    suspend fun buildCrossword(level: CefrLevel, seed: Long = clock.currentEpochDay()): CrosswordPuzzle {
        val pool = wordPool(level, limit = 45).map { w ->
            val clue = if (w.translationSource == "CURATED" && w.translationAm.isNotBlank()) {
                "${w.translationAm.split('/').first().trim()} — ${w.definitionEn.take(70)}"
            } else w.definitionEn
            w.copy(definitionEn = clue)
        }
        return GameEngine.generateCrossword(pool, gridSize = 11, maxWords = 8, seed = seed)
    }

    suspend fun buildSentenceChallenges(level: CefrLevel, count: Int = 5, seed: Long = clock.nowMillis()): List<SentenceBuilderChallenge> {
        val topics = contentRepository.observeGrammarTopics(level).first()
        val examples = topics.flatMap { t -> t.examples.map { it.en to it.am } }
            .map { it.first.replace(Regex("[.!?]+$"), "") to it.second }
            .filter { (en, _) -> en.split(Regex("\\s+")).size in 4..10 && en.all { it.code < 0x2000 } }
            .distinctBy { it.first.lowercase() }
        if (examples.isEmpty()) {
            return listOf(
                GameEngine.createSentenceBuilder("I drink coffee every morning", seed, "SVO word order"),
                GameEngine.createSentenceBuilder("She is reading a book", seed + 1, "Present continuous"),
                GameEngine.createSentenceBuilder("We have lived here for two years", seed + 2, "Present perfect")
            )
        }
        val shuffled = examples.shuffled(kotlin.random.Random(seed))
        return shuffled.take(count).mapIndexed { i, (en, am) ->
            GameEngine.createSentenceBuilder(en, seed + i, am.ifBlank { "Put the words in natural English order." })
        }
    }

    suspend fun buildQuizGame(type: GameType, level: CefrLevel, count: Int = 10): List<Question> = when (type) {
        GameType.DAILY_CHALLENGE -> assessmentRepository.buildDailyChallenge(level, count)
        GameType.GRAMMAR_BATTLE, GameType.MISSING_WORD ->
            assessmentRepository.buildCustomQuiz(listOf(Skill.GRAMMAR), listOf(level), count)
        GameType.LOCAL_RIVAL ->
            assessmentRepository.buildCustomQuiz(listOf(Skill.GRAMMAR, Skill.VOCABULARY, Skill.MIXED), listOf(level), count)
        else -> assessmentRepository.buildCustomQuiz(
            listOf(Skill.GRAMMAR, Skill.VOCABULARY, Skill.MIXED, Skill.READING), listOf(level), count * 2
        ).filter { it.type.name == "MCQ" || it.type.name == "TRUE_FALSE" }.take(count)
    }

    suspend fun buildListeningChallenge(level: CefrLevel): ListeningTrack? {
        val tracks = contentRepository.observeListenings(level).first()
        return tracks.randomOrNull() ?: contentRepository.observeListenings(null).first().randomOrNull()
    }

    fun rivalFor(level: CefrLevel): RivalProfile = GameEngine.rivalForLevel(level)
    fun rivals(): List<RivalProfile> = GameEngine.rivals

    fun primaryGloss(am: String): String =
        am.split('/', '፣', ',', ';', '(').firstOrNull()?.trim().orEmpty().ifBlank { am.trim() }
}
