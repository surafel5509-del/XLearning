package com.englishmaster.academy.domain.engine.games

import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.GameType
import com.englishmaster.academy.core.common.Skill
import com.englishmaster.academy.domain.model.VocabWord
import java.util.Locale
import kotlin.random.Random

data class ScrambleChallenge(
    val answer: String,
    val scrambled: String,
    val hint: String,
    val translationAm: String
)

data class SentenceBuilderChallenge(
    val correctSentence: String,
    val shuffledTokens: List<String>,
    val hintEn: String = ""
)

data class MemoryCard(
    val cardId: Int,
    val pairId: Int,
    val displayText: String,
    val isWordSide: Boolean
)

enum class WordDirection { ACROSS, DOWN }

data class PlacedCrosswordWord(
    val number: Int,
    val answer: String,
    val clue: String,
    val row: Int,
    val col: Int,
    val direction: WordDirection
) {
    val endRow: Int get() = if (direction == WordDirection.DOWN) row + answer.length - 1 else row
    val endCol: Int get() = if (direction == WordDirection.ACROSS) col + answer.length - 1 else col
}

data class CrosswordPuzzle(
    val width: Int,
    val height: Int,
    val placedWords: List<PlacedCrosswordWord>
) {
    /** Maps (row, col) -> required uppercase letter for every occupied cell. */
    val solutionGrid: Map<Pair<Int, Int>, Char> by lazy {
        val map = mutableMapOf<Pair<Int, Int>, Char>()
        for (pw in placedWords) {
            pw.answer.forEachIndexed { idx, ch ->
                val r = pw.row + if (pw.direction == WordDirection.DOWN) idx else 0
                val c = pw.col + if (pw.direction == WordDirection.ACROSS) idx else 0
                map[r to c] = ch.uppercaseChar()
            }
        }
        map
    }
}

data class RivalProfile(
    val id: String,
    val name: String,
    val titleEn: String,
    val accuracy: Float,
    val averageResponseSeconds: Float,
    val strongSkill: Skill,
    val weakSkill: Skill
)

data class RivalTurnResult(
    val questionIndex: Int,
    val rivalCorrect: Boolean,
    val rivalAnswerMs: Long,
    val rivalPointsEarned: Int
)

object GameEngine {

    val rivals: List<RivalProfile> = listOf(
        RivalProfile("rival_sara", "Sara", "Curious Starter", 0.55f, 7.5f, Skill.VOCABULARY, Skill.GRAMMAR),
        RivalProfile("rival_dawit", "Dawit", "Grammar Challenger", 0.68f, 6.0f, Skill.GRAMMAR, Skill.LISTENING),
        RivalProfile("rival_helen", "Helen", "Vocabulary Sprinter", 0.78f, 4.5f, Skill.VOCABULARY, Skill.PHRASES),
        RivalProfile("rival_abel", "Abel", "Academy Scholar", 0.88f, 3.5f, Skill.READING, Skill.VOCABULARY)
    )

    fun rivalForLevel(level: CefrLevel): RivalProfile =
        rivals[(level.rank / 2).coerceIn(0, rivals.lastIndex)]

    fun scrambleWord(word: String, random: Random): String {
        val clean = word.filter { it.isLetter() }.lowercase(Locale.ROOT)
        if (clean.length <= 1) return clean
        for (attempt in 0 until 12) {
            val chars = clean.toCharArray()
            for (i in chars.indices.reversed()) {
                val j = random.nextInt(i + 1)
                val tmp = chars[i]
                chars[i] = chars[j]
                chars[j] = tmp
            }
            val candidate = String(chars)
            if (candidate != clean) return candidate
        }
        return clean.drop(1) + clean.first()
    }

    fun createScramble(word: VocabWord, seed: Long): ScrambleChallenge =
        ScrambleChallenge(
            answer = word.word.lowercase(Locale.ROOT).trim(),
            scrambled = scrambleWord(word.word, Random(seed)),
            hint = "${word.partOfSpeech}: ${word.definitionEn}",
            translationAm = word.translationAm
        )

    fun normalizeAnswer(input: String): String =
        input.trim().lowercase(Locale.ROOT)
            .replace(Regex("[.!?]+$"), "")
            .replace(Regex("\\s+"), " ")

    fun checkSpelling(input: String, answer: String): Boolean {
        val normInput = normalizeAnswer(input)
        val normAnswer = normalizeAnswer(answer)
        if (normInput.isEmpty() || normAnswer.isEmpty()) return false
        return normInput == normAnswer ||
            (normAnswer.contains(' ') && normInput.replace(" ", "") == normAnswer.replace(" ", ""))
    }

    fun createSentenceBuilder(sentence: String, seed: Long, hintEn: String = ""): SentenceBuilderChallenge {
        val trimmed = sentence.trim()
        val endPunct = trimmed.takeLastWhile { it in ".!?," }
        val body = trimmed.dropLast(endPunct.length)
        val tokens = body.split(Regex("\\s+")).filter { it.isNotBlank() }
        val random = Random(seed)
        var shuffled = tokens.shuffled(random)
        if (shuffled == tokens && tokens.size > 2) {
            shuffled = tokens.drop(1) + tokens.first()
        }
        val displayTokens = if (endPunct.isNotEmpty()) shuffled + endPunct else shuffled
        return SentenceBuilderChallenge(trimmed, displayTokens, hintEn)
    }

    fun checkSentenceTokens(selectedTokens: List<String>, targetSentence: String): Boolean {
        val joined = selectedTokens.joinToString(" ")
        return normalizeAnswer(joined.replace(Regex("\\s+([,.!?])"), "$1")) == normalizeAnswer(targetSentence)
    }

    fun createMemoryGrid(pairs: List<Pair<String, String>>, seed: Long): List<MemoryCard> {
        val cards = pairs.flatMapIndexed { pairId, (word, meaning) ->
            listOf(
                MemoryCard(pairId * 2, pairId, word, isWordSide = true),
                MemoryCard(pairId * 2 + 1, pairId, meaning, isWordSide = false)
            )
        }
        return cards.shuffled(Random(seed))
    }

    fun memoryStars(moves: Int, pairCount: Int): Int {
        if (pairCount <= 0) return 0
        return when {
            moves <= (pairCount * 1.4f).toInt() -> 3
            moves <= (pairCount * 2.0f).toInt() -> 2
            else -> 1
        }
    }

    /**
     * Builds a real intersecting crossword on a square grid.
     * Enforces standard crossword rules: crossing letters must match, no side-by-side touching of
     * parallel words unless crossing, and empty cells immediately before/after each word.
     */
    fun generateCrossword(
        candidates: List<VocabWord>,
        gridSize: Int = 11,
        maxWords: Int = 8,
        seed: Long = 42L
    ): CrosswordPuzzle {
        val words = candidates
            .map { it.copy(word = it.word.filter { ch -> ch.isLetter() }.uppercase(Locale.ROOT)) }
            .filter { it.word.length in 3..minOf(gridSize, 9) }
            .distinctBy { it.word }
            .shuffled(Random(seed))
            .sortedByDescending { it.word.length }
        if (words.isEmpty()) return CrosswordPuzzle(gridSize, gridSize, emptyList())

        val grid = Array(gridSize) { CharArray(gridSize) { ' ' } }
        val placed = mutableListOf<PlacedCrosswordWord>()

        fun canPlace(answer: String, row: Int, col: Int, dir: WordDirection): Boolean {
            val len = answer.length
            if (dir == WordDirection.ACROSS) {
                if (row !in 0 until gridSize || col < 0 || col + len > gridSize) return false
                if (col > 0 && grid[row][col - 1] != ' ') return false
                if (col + len < gridSize && grid[row][col + len] != ' ') return false
                var intersections = 0
                for (i in 0 until len) {
                    val cell = grid[row][col + i]
                    if (cell != ' ') {
                        if (cell != answer[i]) return false
                        intersections++
                    } else {
                        if (row > 0 && grid[row - 1][col + i] != ' ') return false
                        if (row + 1 < gridSize && grid[row + 1][col + i] != ' ') return false
                    }
                }
                return if (placed.isEmpty()) true else intersections >= 1
            } else {
                if (col !in 0 until gridSize || row < 0 || row + len > gridSize) return false
                if (row > 0 && grid[row - 1][col] != ' ') return false
                if (row + len < gridSize && grid[row + len][col] != ' ') return false
                var intersections = 0
                for (i in 0 until len) {
                    val cell = grid[row + i][col]
                    if (cell != ' ') {
                        if (cell != answer[i]) return false
                        intersections++
                    } else {
                        if (col > 0 && grid[row + i][col - 1] != ' ') return false
                        if (col + 1 < gridSize && grid[row + i][col + 1] != ' ') return false
                    }
                }
                return if (placed.isEmpty()) true else intersections >= 1
            }
        }

        fun write(answer: String, row: Int, col: Int, dir: WordDirection) {
            for (i in answer.indices) {
                val r = row + if (dir == WordDirection.DOWN) i else 0
                val c = col + if (dir == WordDirection.ACROSS) i else 0
                grid[r][c] = answer[i]
            }
        }

        // Place first word across near the center.
        val first = words.first()
        val startCol = ((gridSize - first.word.length) / 2).coerceAtLeast(0)
        val startRow = gridSize / 2
        write(first.word, startRow, startCol, WordDirection.ACROSS)
        placed += PlacedCrosswordWord(1, first.word, first.definitionEn, startRow, startCol, WordDirection.ACROSS)

        for (candidate in words.drop(1)) {
            if (placed.size >= maxWords) break
            val answer = candidate.word
            var bestPlacement: Triple<Int, Int, WordDirection>? = null
            var bestIntersections = 0
            val occupiedCells = mutableListOf<Pair<Int, Int>>()
            for (r in 0 until gridSize) {
                for (c in 0 until gridSize) {
                    if (grid[r][c] != ' ') occupiedCells.add(r to c)
                }
            }
            for ((r, c) in occupiedCells) {
                val letter = grid[r][c]
                for ((idx, ch) in answer.withIndex()) {
                    if (ch != letter) continue
                    // Try vertical word crossing this cell, and horizontal word crossing this cell.
                    val tryDown = Triple(r - idx, c, WordDirection.DOWN)
                    val tryAcross = Triple(r, c - idx, WordDirection.ACROSS)
                    for ((nr, nc, dir) in listOf(tryDown, tryAcross)) {
                        if (canPlace(answer, nr, nc, dir)) {
                            var crosses = 0
                            for (k in answer.indices) {
                                val rr = nr + if (dir == WordDirection.DOWN) k else 0
                                val cc = nc + if (dir == WordDirection.ACROSS) k else 0
                                if (grid[rr][cc] != ' ') crosses++
                            }
                            if (crosses > bestIntersections) {
                                bestIntersections = crosses
                                bestPlacement = Triple(nr, nc, dir)
                            }
                        }
                    }
                }
            }
            val (br, bc, bdir) = bestPlacement ?: continue
            write(answer, br, bc, bdir)
            placed += PlacedCrosswordWord(0, answer, candidate.definitionEn, br, bc, bdir)
        }

        // Assign crossword clue numbers in reading order (top-to-bottom, left-to-right).
        val numbered = mutableListOf<PlacedCrosswordWord>()
        var number = 1
        for (r in 0 until gridSize) {
            for (c in 0 until gridSize) {
                val atCell = placed.filter { it.row == r && it.col == c }
                if (atCell.isNotEmpty()) {
                    atCell.sortedBy { it.direction.ordinal }.forEach { pw ->
                        numbered += pw.copy(number = number)
                    }
                    number++
                }
            }
        }
        return CrosswordPuzzle(gridSize, gridSize, numbered)
    }

    /** Speed quiz points: base 10 + speed bonus (up to 10) + streak multiplier bonus (up to +10). */
    fun speedQuizPoints(elapsedMs: Long, timeLimitMs: Long = 12_000L, currentStreak: Int = 0): Int {
        val speedRatio = (1.0 - elapsedMs.toDouble() / timeLimitMs.coerceAtLeast(1L)).coerceIn(0.0, 1.0)
        val speedBonus = (speedRatio * 10).toInt()
        val streakBonus = (currentStreak / 2).coerceIn(0, 10)
        return 10 + speedBonus + streakBonus
    }

    /** Simulates a local rule-based rival turn (transparent probability model, not cloud AI). */
    fun simulateRivalTurn(
        rival: RivalProfile,
        questionIndex: Int,
        skill: Skill,
        questionDifficulty: Int = 2,
        seed: Long
    ): RivalTurnResult {
        val random = Random(seed)
        var p = rival.accuracy
        if (skill == rival.strongSkill) p += 0.10f
        if (skill == rival.weakSkill) p -= 0.12f
        p -= (questionDifficulty - 2) * 0.06f
        val correct = random.nextFloat() < p.coerceIn(0.15f, 0.96f)
        val jitter = (random.nextFloat() - 0.5f) * 0.5f
        val seconds = (rival.averageResponseSeconds * (1f + jitter)).coerceIn(1.8f, 14f)
        val points = if (correct) speedQuizPoints((seconds * 1000).toLong(), 14_000L) else 0
        return RivalTurnResult(questionIndex, correct, (seconds * 1000).toLong(), points)
    }

    fun gameXp(gameType: GameType, scorePercent: Int, wonAgainstRival: Boolean = false): Int {
        val base = (gameType.baseXp * (scorePercent.coerceIn(0, 100) / 100f)).toInt()
        return base + if (wonAgainstRival) 10 else 0
    }
}
