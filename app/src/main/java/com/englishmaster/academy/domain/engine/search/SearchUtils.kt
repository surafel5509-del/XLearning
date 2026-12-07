package com.englishmaster.academy.domain.engine.search

import com.englishmaster.academy.core.common.CefrLevel
import java.security.MessageDigest

enum class SearchResultType(val labelEn: String) {
    WORD("Dictionary"),
    GRAMMAR("Grammar"),
    LESSON("Lesson"),
    READING("Reading"),
    PHRASE("Phrase / Idiom"),
    NOTE("My Notes")
}

data class GlobalSearchResult(
    val type: SearchResultType,
    val id: String,
    val title: String,
    val subtitle: String,
    val secondaryText: String,
    val levelCode: String? = null,
    val relevance: Int = 0
)

object FtsQuerySanitizer {
    /**
     * Converts arbitrary user input into a safe SQLite FTS4 prefix query: each token becomes a
     * double-quoted prefix term ("token"*) joined by AND. Quotes and FTS operators inside user input
     * are stripped so malformed input never throws an SQLite MATCH syntax error.
     */
    fun toPrefixMatchQuery(raw: String, maxTokens: Int = 6): String? {
        val tokens = raw.trim()
            .split(Regex("\\s+"))
            .map { it.replace("\"", "").replace(Regex("[*():^\\-+{}\\[\\]]"), "").trim() }
            .filter { token ->
                token.isNotEmpty() &&
                    !token.equals("AND", true) &&
                    !token.equals("OR", true) &&
                    !token.equals("NOT", true) &&
                    !token.equals("NEAR", true) &&
                    token.any { it.isLetterOrDigit() || it.code in 0x1200..0x137F }
            }
            .take(maxTokens)
        if (tokens.isEmpty()) return null
        return tokens.joinToString(" ") { token -> "\"$token\"*" }
    }

    fun toSingleTermQuery(raw: String): String? {
        val clean = raw.trim().replace("\"", "").replace(Regex("[^\\p{L}\\p{N}']"), "")
        if (clean.isEmpty()) return null
        return "\"$clean\"*"
    }
}

object SearchRanker {
    fun score(title: String, body: String, rawQuery: String, levelCode: String?, userLevel: CefrLevel): Int {
        val q = rawQuery.trim().lowercase()
        val t = title.lowercase()
        var score = 0
        if (t == q) score += 100
        if (t.startsWith(q)) score += 55
        if (t.contains(q)) score += 30
        if (body.lowercase().contains(q)) score += 12
        if (levelCode != null) {
            val diff = kotlin.math.abs(CefrLevel.fromCode(levelCode).rank - userLevel.rank)
            score += (6 - diff).coerceAtLeast(0) * 2
        }
        return score
    }
}

/** Deterministic daily selections that remain identical offline across restarts on the same calendar day. */
object DailyChallengeSelector {
    fun stableIndex(epochDay: Long, salt: String, poolSize: Int): Int {
        if (poolSize <= 0) return 0
        val bytes = MessageDigest.getInstance("SHA-256").digest("$epochDay:$salt".toByteArray(Charsets.UTF_8))
        val value = ((bytes[0].toLong() and 0xFF) shl 24) or
            ((bytes[1].toLong() and 0xFF) shl 16) or
            ((bytes[2].toLong() and 0xFF) shl 8) or
            (bytes[3].toLong() and 0xFF)
        return (value % poolSize).toInt()
    }

    fun <T> pickDaily(pool: List<T>, epochDay: Long, salt: String): T? =
        if (pool.isEmpty()) null else pool[stableIndex(epochDay, salt, pool.size)]

    fun <T> pickDailySet(pool: List<T>, epochDay: Long, salt: String, count: Int): List<T> {
        if (pool.isEmpty() || count <= 0) return emptyList()
        val start = stableIndex(epochDay, salt, pool.size)
        val step = pickCoprimeStep(pool.size, stableIndex(epochDay, "$salt-step", pool.size))
        return (0 until minOf(count, pool.size)).map { i -> pool[(start + i * step) % pool.size] }
    }

    private fun pickCoprimeStep(n: Int, start: Int): Int {
        if (n <= 1) return 1
        var candidate = (start % n).coerceAtLeast(1)
        while (gcd(candidate, n) != 1) {
            candidate++
            if (candidate >= n) candidate = 1
        }
        return candidate
    }

    private fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
}
