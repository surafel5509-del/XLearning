package com.englishmaster.academy.domain.engine.translator

import com.englishmaster.academy.domain.engine.writing.WritingFeedbackEngine
import java.util.Locale

enum class TranslationDirection { EN_TO_AM, AM_TO_EN }
enum class TranslationConfidence { EXACT_PHRASE, HIGH, PARTIAL, LOW }

data class TokenTranslation(
    val sourceToken: String,
    val lookupLemma: String,
    val translated: String,
    val found: Boolean,
    val note: String = ""
)

data class TranslationResult(
    val sourceText: String,
    val translatedText: String,
    val direction: TranslationDirection,
    val confidence: TranslationConfidence,
    val tokens: List<TokenTranslation>,
    val notes: List<String>
)

/**
 * Offline EN <-> AM translator backed by:
 * 1. An exact bilingual sentence/phrase bank (curated dialogues, grammar examples, expressions).
 * 2. Inflection-aware dictionary lookup (contractions expanded, verb lemmas & plurals normalized).
 *
 * It never pretends to be neural machine translation: when only word glosses are available it
 * labels the output as a word-by-word gloss and warns that Amharic SOV word order needs review.
 */
class LocalPhraseTranslator(
    private val phraseBankEnToAm: Map<String, String>,
    private val enToAmGlosses: Map<String, List<String>>,
    private val irregularLemmas: Map<String, String> = DEFAULT_IRREGULARS
) {
    private val normalizedPhrasesEn: Map<String, String> =
        phraseBankEnToAm.entries.associate { normalizeKey(it.key) to it.value }

    private val amToEnPhrases: Map<String, String> =
        phraseBankEnToAm.entries.associate { normalizeKey(it.value) to it.key }

    private val amToEnLexicon: Map<String, MutableList<String>> by lazy {
        val map = LinkedHashMap<String, MutableList<String>>()
        for ((en, glosses) in enToAmGlosses) {
            for (gloss in glosses.take(2)) {
                splitAmharicGlosses(gloss).forEach { am ->
                    val key = am.trim()
                    if (key.length >= 2 && containsEthiopic(key)) {
                        map.getOrPut(key) { mutableListOf() }.apply {
                            if (!contains(en)) add(en)
                        }
                    }
                }
            }
        }
        map
    }

    fun detectDirection(text: String): TranslationDirection =
        if (text.any { it.code in 0x1200..0x137F }) TranslationDirection.AM_TO_EN else TranslationDirection.EN_TO_AM

    fun translate(text: String, direction: TranslationDirection = detectDirection(text)): TranslationResult {
        val source = text.trim()
        if (source.isEmpty()) {
            return TranslationResult(
                source, "", direction, TranslationConfidence.LOW, emptyList(),
                listOf("Enter an English or Amharic word, phrase, or sentence to translate offline.")
            )
        }
        val key = normalizeKey(source)
        if (direction == TranslationDirection.EN_TO_AM) {
            normalizedPhrasesEn[key]?.let { exact ->
                return TranslationResult(
                    source, exact, direction, TranslationConfidence.EXACT_PHRASE, emptyList(),
                    listOf("Exact match from the bundled bilingual phrase library.")
                )
            }
            return translateEnglishToAmharic(source)
        }
        amToEnPhrases[key]?.let { exact ->
            return TranslationResult(
                source, exact, direction, TranslationConfidence.EXACT_PHRASE, emptyList(),
                listOf("Exact match from the bundled bilingual phrase library.")
            )
        }
        return translateAmharicToEnglish(source)
    }

    private fun translateEnglishToAmharic(source: String): TranslationResult {
        val expanded = expandContractions(source)
        val rawTokens = TOKEN_RE.findAll(expanded).map { it.value }.toList()
        val outTokens = mutableListOf<TokenTranslation>()
        var i = 0
        while (i < rawTokens.size) {
            val token = rawTokens[i]
            if (token.isBlank()) {
                i++
                continue
            }
            if (token.all { !it.isLetter() }) {
                outTokens += TokenTranslation(token, token, if (token in ".!?") "።" else token, found = true)
                i++
                continue
            }
            // Try longest multi-word phrase match up to 4 words first.
            var matchedPhrase: String? = null
            var matchedLen = 1
            for (len in minOf(4, rawTokens.size - i) downTo 2) {
                val candidate = rawTokens.subList(i, i + len).joinToString(" ")
                val hit = normalizedPhrasesEn[normalizeKey(candidate)]
                if (hit != null) {
                    matchedPhrase = hit
                    matchedLen = len
                    break
                }
            }
            if (matchedPhrase != null) {
                val src = rawTokens.subList(i, i + matchedLen).joinToString(" ")
                outTokens += TokenTranslation(src, src.lowercase(Locale.ROOT), matchedPhrase, found = true, note = "Phrase match")
                i += matchedLen
                continue
            }

            val lemma = lemmatizeEnglish(token)
            val glosses = enToAmGlosses[lemma] ?: enToAmGlosses[token.lowercase(Locale.ROOT)]
            if (glosses != null && glosses.isNotEmpty()) {
                val chosen = glosses.first().substringBefore(';').trim()
                outTokens += TokenTranslation(
                    sourceToken = token,
                    lookupLemma = lemma,
                    translated = chosen,
                    found = true,
                    note = if (lemma != token.lowercase(Locale.ROOT)) "Lemma: $lemma" else ""
                )
            } else {
                outTokens += TokenTranslation(token, lemma, "[$token]", found = false, note = "Not in offline dictionary")
            }
            i++
        }

        val words = outTokens.filter { it.sourceToken.any { ch -> ch.isLetter() } }
        val foundCount = words.count { it.found }
        val ratio = if (words.isEmpty()) 0f else foundCount.toFloat() / words.size
        val confidence = when {
            words.isEmpty() -> TranslationConfidence.LOW
            ratio >= 0.95f && words.size <= 3 -> TranslationConfidence.HIGH
            ratio >= 0.75f -> TranslationConfidence.PARTIAL
            else -> TranslationConfidence.LOW
        }
        val rendered = renderTokens(outTokens)
        val notes = buildList {
            add("Offline dictionary gloss (English order preserved). Natural Amharic usually places the verb at the end (SOV word order) — review full sentences before using them.")
            val missing = words.filter { !it.found }.map { it.sourceToken }
            if (missing.isNotEmpty()) add("Not found in bundled dictionary: ${missing.joinToString(", ")}")
        }
        return TranslationResult(source, rendered, TranslationDirection.EN_TO_AM, confidence, outTokens, notes)
    }

    private fun translateAmharicToEnglish(source: String): TranslationResult {
        val amTokens = source.split(Regex("\\s+")).filter { it.isNotBlank() }
        val outTokens = mutableListOf<TokenTranslation>()
        for (tok in amTokens) {
            val clean = tok.trim('።', ',', '፣', '፤', '?', '!', '.', '“', '”', '"')
            if (clean.isEmpty()) {
                outTokens += TokenTranslation(tok, tok, if (tok.contains('።')) "." else tok, true)
                continue
            }
            val candidates = amToEnLexicon[clean] ?: amToEnLexicon.entries
                .firstOrNull { (k, _) -> k.length >= 3 && (clean.startsWith(k) || k.startsWith(clean)) }
                ?.value
            if (candidates != null && candidates.isNotEmpty()) {
                outTokens += TokenTranslation(tok, clean, candidates.first(), true)
            } else {
                outTokens += TokenTranslation(tok, clean, "[$clean]", false, "Amharic inflection not in lexicon")
            }
        }
        val lexical = outTokens.filter { containsEthiopic(it.sourceToken) }
        val ratio = if (lexical.isEmpty()) 0f else lexical.count { it.found }.toFloat() / lexical.size
        val confidence = when {
            ratio >= 0.9f && lexical.size <= 3 -> TranslationConfidence.HIGH
            ratio >= 0.7f -> TranslationConfidence.PARTIAL
            else -> TranslationConfidence.LOW
        }
        return TranslationResult(
            sourceText = source,
            translatedText = outTokens.joinToString(" ") { it.translated }.replace(Regex("\\s+([.,!?])"), "$1"),
            direction = TranslationDirection.AM_TO_EN,
            confidence = confidence,
            tokens = outTokens,
            notes = listOf(
                "Offline Amharic-to-English dictionary lookup. Amharic verb prefixes/suffixes encode person and tense, so full-sentence translations are approximate glosses — not machine-translation output."
            )
        )
    }

    companion object {
        private val TOKEN_RE = Regex("[A-Za-z]+(?:'[A-Za-z]+)?|[^A-Za-z]+")

        private val CONTRACTIONS = mapOf(
            "i'm" to "I am", "you're" to "you are", "he's" to "he is", "she's" to "she is",
            "it's" to "it is", "we're" to "we are", "they're" to "they are",
            "don't" to "do not", "doesn't" to "does not", "didn't" to "did not",
            "can't" to "cannot", "won't" to "will not", "isn't" to "is not", "aren't" to "are not",
            "i've" to "I have", "we've" to "we have", "i'll" to "I will", "let's" to "let us",
            "that's" to "that is", "what's" to "what is", "there's" to "there is"
        )

        private val DEFAULT_IRREGULARS: Map<String, String> = mapOf(
            "children" to "child", "people" to "person", "men" to "man", "women" to "woman",
            "mice" to "mouse", "feet" to "foot", "teeth" to "tooth",
            "went" to "go", "gone" to "go", "saw" to "see", "seen" to "see",
            "ate" to "eat", "eaten" to "eat", "took" to "take", "taken" to "take",
            "wrote" to "write", "written" to "write", "spoke" to "speak", "spoken" to "speak",
            "made" to "make", "said" to "say", "told" to "tell", "bought" to "buy",
            "brought" to "bring", "taught" to "teach", "thought" to "think",
            "came" to "come", "gave" to "give", "given" to "give", "knew" to "know", "known" to "know",
            "found" to "find", "left" to "leave", "felt" to "feel", "met" to "meet",
            "ran" to "run", "slept" to "sleep", "was" to "be", "were" to "be", "been" to "be",
            "better" to "good", "best" to "good", "worse" to "bad", "worst" to "bad"
        )

        fun containsEthiopic(s: String): Boolean = s.any { it.code in 0x1200..0x137F }

        fun normalizeKey(s: String): String =
            expandContractions(s.trim())
                .lowercase(Locale.ROOT)
                .replace(Regex("[.!?።]+$"), "")
                .replace(Regex("\\s+"), " ")
                .trim()

        fun expandContractions(text: String): String =
            TOKEN_RE.findAll(text).joinToString("") { m ->
                CONTRACTIONS[m.value.lowercase(Locale.ROOT)] ?: m.value
            }

        fun splitAmharicGlosses(gloss: String): List<String> =
            gloss.split(Regex("[/،,፣;]|\\s+ወይም\\s+|\\s+እና\\s+"))
                .map { it.replace(Regex("^\\d+[.)]\\s*"), "").trim() }
                .filter { it.isNotBlank() && containsEthiopic(it) }

        fun lemmatizeEnglish(token: String): String {
            val lower = token.lowercase(Locale.ROOT)
            if (lower in setOf("is", "are", "am")) return "be"
            DEFAULT_IRREGULARS[lower]?.let { return it }
            WritingFeedbackEngine.baseFormOf(lower)?.let { return it }
            if (lower.endsWith("ies") && lower.length > 4) return lower.dropLast(3) + "y"
            if (lower.endsWith("s") && !lower.endsWith("ss") && !lower.endsWith("us") && !lower.endsWith("is") && lower.length > 3) {
                return lower.dropLast(1)
            }
            return lower
        }

        private fun renderTokens(tokens: List<TokenTranslation>): String {
            val sb = StringBuilder()
            for (t in tokens) {
                val isPunct = t.sourceToken.all { !it.isLetterOrDigit() }
                if (isPunct) {
                    if (t.translated == "," || t.translated == "።" || t.translated == "?" || t.translated == "!") {
                        if (t.translated == "," && tokens.size > 4) sb.append("፣") else sb.append(t.translated)
                    } else {
                        if (sb.isNotEmpty() && !sb.endsWith(" ")) sb.append(' ')
                        sb.append(t.translated)
                    }
                } else {
                    if (sb.isNotEmpty() && !sb.endsWith(" ")) sb.append(' ')
                    sb.append(t.translated)
                }
            }
            return sb.toString().trim()
        }
    }
}
