package com.englishmaster.academy.domain.engine.readability

import com.englishmaster.academy.core.common.CefrLevel
import java.util.Locale
import kotlin.math.roundToInt

data class ReadabilityMetrics(
    val wordCount: Int,
    val sentenceCount: Int,
    val syllableCount: Int,
    val averageWordsPerSentence: Float,
    val fleschReadingEase: Float,
    val fleschKincaidGrade: Float,
    val suggestedLevel: CefrLevel
)

object ReadabilityAnalyzer {
    private val wordRegex = Regex("[A-Za-z]+(?:'[A-Za-z]+)?")
    private val sentenceRegex = Regex("[^.!?]+[.!?]+|[^.!?]+$")

    fun analyze(text: String): ReadabilityMetrics {
        val words = wordRegex.findAll(text).map { it.value.lowercase(Locale.ROOT) }.toList()
        val wordCount = words.size
        if (wordCount == 0) {
            return ReadabilityMetrics(0, 0, 0, 0f, 100f, 0f, CefrLevel.PRE_A1)
        }
        val sentences = sentenceRegex.findAll(text)
            .count { m -> wordRegex.containsMatchIn(m.value) }
            .coerceAtLeast(1)
        val syllables = words.sumOf { countSyllables(it) }.coerceAtLeast(1)

        val wps = wordCount.toFloat() / sentences
        val spw = syllables.toFloat() / wordCount
        val ease = (206.835f - 1.015f * wps - 84.6f * spw).coerceIn(0f, 120f)
        val grade = (0.39f * wps + 11.8f * spw - 15.59f).coerceAtLeast(0f)
        val level = levelForMetrics(grade, wps, words)

        return ReadabilityMetrics(
            wordCount = wordCount,
            sentenceCount = sentences,
            syllableCount = syllables,
            averageWordsPerSentence = wps,
            fleschReadingEase = ease,
            fleschKincaidGrade = grade,
            suggestedLevel = level
        )
    }

    private fun levelForMetrics(grade: Float, wps: Float, words: List<String>): CefrLevel {
        val uniqueLongWords = words.toSet().count { it.length >= 9 }.toFloat() / words.toSet().size.coerceAtLeast(1)
        return when {
            grade < 1.8f && wps <= 6.5f -> CefrLevel.PRE_A1
            grade < 3.2f && wps <= 9.5f -> CefrLevel.A1
            grade < 5.0f -> CefrLevel.A2
            grade < 7.5f -> CefrLevel.B1
            grade < 10.5f || uniqueLongWords > 0.16f -> CefrLevel.B2
            grade < 13.0f -> CefrLevel.C1
            else -> CefrLevel.C2
        }
    }

    /** Heuristic English syllable counter (vowel groups minus silent terminal 'e', with common exceptions). */
    fun countSyllables(rawWord: String): Int {
        var w = rawWord.lowercase(Locale.ROOT).replace(Regex("[^a-z]"), "")
        if (w.isEmpty()) return 0
        if (w.length <= 3) return 1
        if (w.endsWith("es") && !w.endsWith("aes") && !w.endsWith("ees") && !w.endsWith("oes") &&
            !w.endsWith("ses") && !w.endsWith("xes") && !w.endsWith("zes") && !w.endsWith("ches") && !w.endsWith("shes")
        ) {
            w = w.dropLast(1)
        }
        if (w.endsWith("e") && !w.endsWith("le") && !w.endsWith("ee") && !w.endsWith("ye")) {
            w = w.dropLast(1)
        } else if (w.endsWith("le") && w.length > 2 && w[w.length - 3] !in "aeiouy") {
            // consonant + le forms a syllable (ta-ble, lit-tle)
        }
        val lower = rawWord.lowercase(Locale.ROOT)
        if (lower.endsWith("ed") && !lower.endsWith("ted") && !lower.endsWith("ded") && lower.length > 4 && w.endsWith("ed")) {
            w = w.dropLast(2) + "d" // walked -> walkd (1), played -> playd (1); wanted stays 2
        }
        var count = 0
        var prevVowel = false
        for (ch in w) {
            val isVowel = ch in "aeiouy"
            if (isVowel && !prevVowel) count++
            prevVowel = isVowel
        }
        return count.coerceAtLeast(1)
    }

    fun targetWpm(level: CefrLevel): Int = when (level) {
        CefrLevel.PRE_A1 -> 60
        CefrLevel.A1 -> 80
        CefrLevel.A2 -> 100
        CefrLevel.B1 -> 125
        CefrLevel.B2 -> 150
        CefrLevel.C1 -> 180
        CefrLevel.C2 -> 200
    }

    fun estimateMinutes(wordCount: Int, level: CefrLevel): Int =
        (wordCount.toFloat() / targetWpm(level)).roundToInt().coerceAtLeast(1)

    fun calculateWpm(wordCount: Int, elapsedMillis: Long): Int {
        if (elapsedMillis < 3_000L || wordCount <= 0) return 0
        return ((wordCount.toDouble() * 60_000.0) / elapsedMillis).roundToInt().coerceAtMost(600)
    }
}
