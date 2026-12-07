package com.englishmaster.academy.domain

import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.common.GameType
import com.englishmaster.academy.core.common.Skill
import com.englishmaster.academy.domain.engine.games.GameEngine
import com.englishmaster.academy.domain.engine.games.WordDirection
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.util.Locale
import kotlin.random.Random

class GameEngineTest {

    @Test
    fun `scramble preserves exact letter multiset and is deterministic per seed`() {
        val w = TestFixtures.word(id = 7, text = "market")
        val a = GameEngine.createScramble(w, seed = 99L)
        val b = GameEngine.createScramble(w, seed = 99L)
        assertThat(a).isEqualTo(b)
        assertThat(a.scrambled.lowercase(Locale.ROOT).toList().sorted()).isEqualTo("market".toList().sorted())
        val anyChanged = (1L..20L).any { seed ->
            GameEngine.scrambleWord("market", Random(seed)).lowercase(Locale.ROOT) != "market"
        }
        assertThat(anyChanged).isTrue()
    }

    @Test
    fun `spelling check trims case and punctuation without accepting wrong words`() {
        assertThat(GameEngine.checkSpelling("  Coffee! ", "coffee")).isTrue()
        assertThat(GameEngine.checkSpelling("coffe", "coffee")).isFalse()
        assertThat(GameEngine.checkSpelling("", "coffee")).isFalse()
    }

    @Test
    fun `sentence builder keeps token multiset and checks exact word order`() {
        val target = "She usually drinks coffee before work"
        val c = GameEngine.createSentenceBuilder(target, seed = 5L, hintEn = "Adverb before main verb")
        assertThat(c.correctSentence).isEqualTo(target)
        assertThat(c.shuffledTokens.sorted()).isEqualTo(target.split(" ").sorted())
        assertThat(c.hintEn).isEqualTo("Adverb before main verb")
        assertThat(c.shuffledTokens).isNotEqualTo(target.split(" ")) // engine rotates if shuffle matches
        assertThat(GameEngine.checkSentenceTokens(target.split(" "), target)).isTrue()
        val swapped = target.split(" ").toMutableList().apply { this[1] = this[2].also { this[2] = this[1] } }
        assertThat(GameEngine.checkSentenceTokens(swapped, target)).isFalse()

        val punct = GameEngine.createSentenceBuilder("She likes coffee.", seed = 3L)
        assertThat(punct.shuffledTokens.last()).isEqualTo(".")
        assertThat(punct.shuffledTokens.dropLast(1).sorted()).isEqualTo(listOf("She", "coffee", "likes"))
        assertThat(GameEngine.checkSentenceTokens(listOf("She", "likes", "coffee", "."), "She likes coffee.")).isTrue()
        assertThat(GameEngine.checkSentenceTokens(listOf("She", "likes", "coffee."), "She likes coffee.")).isTrue()
    }

    @Test
    fun `memory grid contains one word card and one gloss card per pair`() {
        val pairs = (1..6).map { "word$it" to "gloss$it" }
        val cards = GameEngine.createMemoryGrid(pairs, seed = 11L)
        assertThat(cards).hasSize(12)
        assertThat(cards.map { it.cardId }.distinct().size).isEqualTo(12)
        for (pairId in 0 until 6) {
            val two = cards.filter { it.pairId == pairId }
            assertThat(two).hasSize(2)
            assertThat(two.count { it.isWordSide }).isEqualTo(1)
            assertThat(two.map { it.displayText }.toSet()).isEqualTo(setOf("word${pairId + 1}", "gloss${pairId + 1}"))
        }
        assertThat(GameEngine.createMemoryGrid(pairs, seed = 11L)).isEqualTo(cards)
        for (moves in listOf(6, 8, 12, 20, 50)) {
            assertThat(GameEngine.memoryStars(moves, 6) in 1..3).isTrue()
        }
        assertThat(GameEngine.memoryStars(6, 6) >= GameEngine.memoryStars(30, 6)).isTrue()
    }

    @Test
    fun `generated crosswords stay inside grid and agree at every intersection`() {
        val pool = listOf(
            "cat", "car", "card", "care", "art", "rate", "late", "table", "able", "book", "look", "cook", "market", "water"
        ).mapIndexed { i, w -> TestFixtures.word(id = i + 1L, text = w) }
        for (seed in listOf(1L, 7L, 42L, 2026L)) {
            val puzzle = GameEngine.generateCrossword(pool, gridSize = 11, maxWords = 8, seed = seed)
            assertThat(puzzle.placedWords).isNotEmpty()
            assertThat(puzzle.placedWords.size <= 8).isTrue()
            assertThat(puzzle.placedWords.map { it.answer }.distinct().size).isEqualTo(puzzle.placedWords.size)

            val cells = mutableMapOf<Pair<Int, Int>, Char>()
            for (p in puzzle.placedWords) {
                assertThat(p.row in 0 until puzzle.height).isTrue()
                assertThat(p.col in 0 until puzzle.width).isTrue()
                assertThat(p.endRow < puzzle.height).isTrue()
                assertThat(p.endCol < puzzle.width).isTrue()
                p.answer.forEachIndexed { idx, ch ->
                    val r = if (p.direction == WordDirection.DOWN) p.row + idx else p.row
                    val c = if (p.direction == WordDirection.ACROSS) p.col + idx else p.col
                    val prev = cells.put(r to c, ch)
                    if (prev != null) assertThat(prev).isEqualTo(ch)
                }
            }
            for ((cell, ch) in puzzle.solutionGrid) {
                if (ch != ' ') assertThat(cells[cell]).isEqualTo(ch)
            }
        }
        val empty = GameEngine.generateCrossword(listOf(TestFixtures.word(text = "ox")), gridSize = 11)
        assertThat(empty.placedWords).isEmpty()
    }

    @Test
    fun `speed scoring rival simulation and game xp are bounded and deterministic`() {
        val fast = GameEngine.speedQuizPoints(1_000L, currentStreak = 0)
        val slow = GameEngine.speedQuizPoints(11_500L, currentStreak = 0)
        val streaked = GameEngine.speedQuizPoints(1_000L, currentStreak = 50)
        assertThat(fast > slow).isTrue()
        assertThat(streaked >= fast).isTrue()
        assertThat(streaked <= 30).isTrue()
        assertThat(GameEngine.speedQuizPoints(99_000L, currentStreak = 0)).isEqualTo(10)

        val rival = GameEngine.rivalForLevel(CefrLevel.B1)
        val t1 = GameEngine.simulateRivalTurn(rival, questionIndex = 3, skill = rival.strongSkill, questionDifficulty = 2, seed = 77L)
        val t2 = GameEngine.simulateRivalTurn(rival, questionIndex = 3, skill = rival.strongSkill, questionDifficulty = 2, seed = 77L)
        assertThat(t1).isEqualTo(t2)
        assertThat(t1.rivalAnswerMs in 1_800L..14_000L).isTrue()
        if (!t1.rivalCorrect) assertThat(t1.rivalPointsEarned).isEqualTo(0)

        for (type in GameType.entries) {
            assertThat(GameEngine.gameXp(type, -10)).isEqualTo(0)
            assertThat(GameEngine.gameXp(type, 100)).isEqualTo(type.baseXp)
            assertThat(GameEngine.gameXp(type, 100, wonAgainstRival = true)).isEqualTo(type.baseXp + 10)
        }
        assertThat(GameEngine.rivals.map { it.id }.distinct().size).isEqualTo(GameEngine.rivals.size)
        for (lv in CefrLevel.entries) assertThat(GameEngine.rivalForLevel(lv) in GameEngine.rivals).isTrue()
        assertThat(Skill.entries).isNotEmpty()
    }
}
