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
    val notes: List<String>,
    /** Latin reading of the Amharic side (result for EN→AM, source for AM→EN). */
    val transliteration: String = "",
    /** The same words in the source order, before any word-order adjustment. */
    val literalText: String = "",
    /** True when the word order was adjusted (Amharic verb-final / English verb after the subject). */
    val reordered: Boolean = false
)

/**
 * Offline EN <-> AM translator backed by:
 * 1. An exact bilingual sentence/phrase bank (curated dialogues, grammar examples, expressions).
 * 2. Inflection-aware dictionary lookup (contractions expanded, verb lemmas & plurals normalized).
 * 3. Bounded word-order rules: English → Amharic puts the verb last (SOV), drops articles, handles
 *    auxiliaries and the አይ…ም negation; Amharic → English moves a single clause-final verb after the subject.
 *
 * It never pretends to be neural machine translation: dictionary glosses are labelled as such and the
 * verb forms stay in their dictionary shape, so the learner is told to check the ending.
 */
class LocalPhraseTranslator(
    phraseBankEnToAm: Map<String, String>,
    private val enToAmGlosses: Map<String, List<String>>,
    irregularLemmas: Map<String, String> = DEFAULT_IRREGULARS,
    private val enPartsOfSpeech: Map<String, String> = emptyMap()
) {
    private val normalizedPhrasesEn: Map<String, String> =
        phraseBankEnToAm.entries
            .groupBy { normalizeKey(it.key) }
            .mapValues { (_, hits) ->
                hits.maxBy { (if (it.value.contains('/')) 0 else 1) * 1000 + it.value.length }.value
            }

    private val amToEnPhrases: Map<String, String> =
        phraseBankEnToAm.entries.associate { normalizeKey(it.value) to it.key }

    /** Amharic phrases with every punctuation mark removed, so they can be found inside a sentence. */
    private val amToEnPhrasesLoose: Map<String, String> by lazy {
        phraseBankEnToAm.entries.associate { stripAmharicPunctuation(it.value) to it.key }
    }

    private val amToEnLexicon: Map<String, List<String>> by lazy {
        val map = LinkedHashMap<String, MutableList<String>>()
        fun add(am: String, en: String) {
            if (am.length >= 2 && containsEthiopic(am)) {
                val list = map.getOrPut(am) { mutableListOf() }
                if (list.contains(en)) return
                // A verb reading beats a noun reading for the same Amharic word (መሄድ = go, not departure).
                if (en in COMMON_VERBS) list.add(0, en) else list.add(en)
            }
        }
        for ((en, glosses) in enToAmGlosses) {
            for (gloss in glosses.take(2)) {
                splitAmharicGlosses(gloss).forEach { am ->
                    val key = am.trim()
                    add(key, en)
                    // Also index the stem of መ-/ማ- infinitives so inflected verbs can be recognised.
                    if (key.length >= 3 && (key.startsWith("መ") || key.startsWith("ማ"))) {
                        val core = key.substring(1)
                        add(core, en)
                        if (core.length >= 2 && core.endsWith("ት")) add(core.dropLast(1), en)
                    }
                }
            }
        }
        for ((am, en) in CuratedPhrasePairs.amToEnWords) {
            val list = map.getOrPut(am) { mutableListOf() }
            list.remove(en)
            list.add(0, en)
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
                    listOf("Exact match from the bundled bilingual phrase library."),
                    transliteration = EthiopicTransliterator.transliterate(exact)
                )
            }
            return translateEnglishToAmharic(source)
        }
        amToEnPhrases[key]?.let { exact ->
            return TranslationResult(
                source, exact, direction, TranslationConfidence.EXACT_PHRASE, emptyList(),
                listOf("Exact match from the bundled bilingual phrase library."),
                transliteration = EthiopicTransliterator.transliterate(source)
            )
        }
        return translateAmharicToEnglish(source)
    }

    // ------------------------------------------------------------------ English -> Amharic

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
                val mark = when {
                    token.contains('.') -> "።"
                    token.contains(',') -> "፣"
                    else -> token
                }
                outTokens += TokenTranslation(token, token, mark, found = true)
                i++
                continue
            }
            // Try the longest multi-word phrase first (up to six words).
            var matchedPhrase: String? = null
            var matchedLen = 1
            for (len in minOf(MAX_PHRASE_WORDS, rawTokens.size - i) downTo 2) {
                val candidate = rawTokens.subList(i, i + len).joinToString(" ")
                val hit = normalizedPhrasesEn[normalizeKey(candidate)]?.trim('።', '፣', '?', '!', '.', ',')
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

            val lower = token.lowercase(Locale.ROOT)
            val lemma = lemmatizeEnglish(token)
            val circum = CIRCUMPOSITIONS[lower]
            when {
                lower in ARTICLES -> outTokens += TokenTranslation(
                    token, lower, "", found = true, note = "Amharic has no article"
                )
                circum != null && rawTokens.drop(i + 1).firstOrNull { it.isNotBlank() }
                    ?.any { it.isLetterOrDigit() } == true ->
                    outTokens += TokenTranslation(
                        token, lower, circum.first, found = true, note = CIRCUM_NOTE + circum.second
                    )
                FUNCTION_WORDS.containsKey(lower) -> outTokens += TokenTranslation(
                    token, lower, FUNCTION_WORDS.getValue(lower), found = true, note = "Function word"
                )
                else -> {
                    val fallback = closedClassFallback(lower)
                    val glosses = enToAmGlosses[lemma] ?: enToAmGlosses[lower]
                    when {
                        fallback != null -> outTokens += TokenTranslation(
                            token, lower, fallback, found = true, note = "Function word"
                        )
                        glosses != null && glosses.isNotEmpty() -> outTokens += TokenTranslation(
                            sourceToken = token,
                            lookupLemma = lemma,
                            translated = pickGloss(glosses, preferInfinitive = false),
                            found = true,
                            note = if (lemma != lower) "Lemma: $lemma" else ""
                        )
                        else -> outTokens += TokenTranslation(
                            token, lemma, "[$token]", found = false, note = "Not in offline dictionary"
                        )
                    }
                }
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
        val literal = renderTokens(outTokens)
        val (ordered, reordered) = reorderToAmharic(outTokens)
        val rendered = renderTokens(ordered)
        val notes = buildList {
            if (reordered) {
                add("Word order adjusted to Amharic: the verb goes last. Verb forms are dictionary forms — check the ending before you use the sentence.")
            } else {
                add("Offline dictionary gloss (English order kept). Natural Amharic usually places the verb at the end — review full sentences before using them.")
            }
            val missing = words.filter { !it.found }.map { it.sourceToken }
            if (missing.isNotEmpty()) add("Not found in bundled dictionary: ${missing.joinToString(", ")}")
        }
        return TranslationResult(
            sourceText = source,
            translatedText = rendered,
            direction = TranslationDirection.EN_TO_AM,
            confidence = confidence,
            tokens = ordered,
            notes = notes,
            transliteration = EthiopicTransliterator.transliterate(rendered),
            literalText = literal,
            reordered = reordered
        )
    }

    private fun pickGloss(glosses: List<String>, preferInfinitive: Boolean): String {
        val parts = glosses.flatMap { glossAlternatives(it) }
        if (parts.isEmpty()) return glosses.firstOrNull()?.substringBefore(';')?.trim().orEmpty()
        if (preferInfinitive) parts.firstOrNull { it.startsWith("መ") || it.startsWith("ማ") }?.let { return it }
        return parts.first()
    }

    /** Splits a dictionary gloss such as `መማር / ማጥናት` into its single-word alternatives. */
    private fun glossAlternatives(gloss: String): List<String> =
        gloss.split(Regex("[/፣,;]|\\s+ወይም\\s+|\\s+እና\\s+"))
            .map { it.substringBefore('(').trim() }
            .filter { it.isNotBlank() && containsEthiopic(it) }

    private fun isWord(t: TokenTranslation): Boolean = t.sourceToken.any { it.isLetterOrDigit() }

    private fun lower(t: TokenTranslation): String = t.sourceToken.lowercase(Locale.ROOT)

    private fun isVerbToken(t: TokenTranslation): Boolean {
        if (!isWord(t)) return false
        val l = lower(t)
        if (l in BE_FORMS || l in MODALS || l in HAVE_FORMS || l in DO_FORMS) return true
        if (t.lookupLemma in COMMON_VERBS || l in COMMON_VERBS) return true
        return enPartsOfSpeech[t.lookupLemma] == "verb" || enPartsOfSpeech[l] == "verb"
    }

    private fun isQuestionWord(t: TokenTranslation): Boolean {
        val first = lower(t).substringBefore(' ')
        return first in QUESTION_WORDS
    }

    /** Splits at sentence punctuation and at coordinating conjunctions, keeping the conjunction. */
    private fun splitIntoSegments(tokens: List<TokenTranslation>): List<List<TokenTranslation>> {
        val segments = mutableListOf<List<TokenTranslation>>()
        var current = mutableListOf<TokenTranslation>()
        for (t in tokens) {
            val l = lower(t)
            val endsSentence = !isWord(t) && t.sourceToken.any { it in ".!?" }
            if (current.isNotEmpty() && endsSentence) {
                current += t
                segments += current
                current = mutableListOf()
            } else if (current.isNotEmpty() && (l in CLAUSE_BREAKS || isQuestionWord(t))) {
                segments += current
                current = mutableListOf(t)
            } else {
                current += t
            }
        }
        if (current.isNotEmpty()) segments += current
        return segments
    }

    private fun reorderToAmharic(tokens: List<TokenTranslation>): Pair<List<TokenTranslation>, Boolean> {
        if (tokens.size < 2) return tokens to false
        var moved = false
        val out = mutableListOf<TokenTranslation>()
        for (segment in splitIntoSegments(tokens)) {
            val (reordered, changed) = reorderSegment(segment)
            moved = moved || changed
            out += reordered
        }
        return out to moved
    }

    private fun reorderSegment(seg: List<TokenTranslation>): Pair<List<TokenTranslation>, Boolean> {
        val n = seg.size
        val words = (0 until n).filter { isWord(seg[it]) }
        if (words.size < 2) return seg to false
        val verbs = words.filter { isVerbToken(seg[it]) }
        if (verbs.isEmpty()) return seg to false

        val finite = mutableListOf<Int>()
        val infinitives = mutableListOf<Int>()
        val beAux = mutableListOf<Int>()
        val dropped = mutableListOf<Int>()
        for (k in verbs) {
            val l = lower(seg[k])
            val prev = words.lastOrNull { it < k }
            val prevLower = prev?.let { lower(seg[it]) }
            val hasLaterVerb = verbs.any { it > k }
            when {
                prevLower == "to" -> infinitives += k
                hasLaterVerb && l in BE_FORMS -> beAux += k
                hasLaterVerb && (l in HAVE_FORMS || l in DO_FORMS) -> dropped += k
                hasLaterVerb && l in DROPPED_MODALS -> dropped += k
                l in MODALS -> Unit
                else -> finite += k
            }
        }
        val mainVerb = finite.firstOrNull()
        if (mainVerb == null && infinitives.isEmpty()) return seg to false

        val notIdx = words.firstOrNull { lower(seg[it]) == "not" }
        val mainIsCopula = mainVerb != null && lower(seg[mainVerb]) in BE_FORMS
        val negated = notIdx != null && mainVerb != null && (notIdx < mainVerb || mainIsCopula)
        val firstPerson = lower(seg[words.first()]) in setOf("i", "we")
        val whIdx = words.firstOrNull { isQuestionWord(seg[it]) }

        val tail = mutableListOf<TokenTranslation>()
        for (k in infinitives) {
            val toIdx = words.last { it < k }
            val glosses = enToAmGlosses[seg[k].lookupLemma] ?: enToAmGlosses[lower(seg[k])]
            val infinitiveGloss = if (glosses != null) pickGloss(glosses, preferInfinitive = true) else seg[k].translated
            tail += seg[toIdx].copy(translated = "", note = "Infinitive marker")
            tail += seg[k].copy(translated = infinitiveGloss, note = "Infinitive")
        }
        if (whIdx != null && mainVerb != null) tail += seg[whIdx]
        var modalIdx: Int? = null
        if (mainVerb != null) {
            val prev = words.lastOrNull { it < mainVerb }
            if (prev != null && lower(seg[prev]) in MODALS && prev !in dropped) {
                modalIdx = prev
                tail += seg[prev].copy(translated = MODAL_WORDS[lower(seg[prev])] ?: seg[prev].translated)
            }
            var verb = seg[mainVerb]
            when {
                negated -> verb = negateVerb(verb, firstPerson)
                beAux.isNotEmpty() && lower(verb).endsWith("ing") ->
                    verb = verb.copy(translated = "እየ" + verb.translated, note = "Progressive እየ…ነው")
            }
            val circum = seg.firstOrNull { it.note.startsWith(CIRCUM_NOTE) }
            if (circum != null) {
                tail += TokenTranslation("", "", circum.note.removePrefix(CIRCUM_NOTE), found = true, note = "Postposition")
            }
            tail += verb
        }
        if (!negated) {
            for (a in beAux) {
                val l = lower(seg[a])
                val copula = if (l == "was" || l == "were") "ነበር" else "ነው"
                tail += seg[a].copy(translated = copula, note = "Auxiliary")
            }
        }

        val skip = BooleanArray(n)
        for (k in infinitives) {
            skip[words.last { it < k }] = true
            skip[k] = true
        }
        if (whIdx != null && mainVerb != null) skip[whIdx] = true
        if (mainVerb != null) skip[mainVerb] = true
        modalIdx?.let { skip[it] = true }
        for (a in beAux) skip[a] = true
        for (d in dropped) skip[d] = true
        if (negated) skip[notIdx!!] = true

        var trail = n
        while (trail > 0 && !isWord(seg[trail - 1])) trail--
        val body = mutableListOf<TokenTranslation>()
        for (idx in 0 until n) {
            if (idx == trail) body += tail
            if (skip[idx]) {
                val l = lower(seg[idx])
                if (l in DO_FORMS || l in HAVE_FORMS || l in DROPPED_MODALS) {
                    body += seg[idx].copy(translated = "", note = "Auxiliary: Amharic marks tense and mood on the verb")
                } else if (l == "not") {
                    body += seg[idx].copy(translated = "", note = "Negation አይ…ም / አል…ም on the verb")
                }
            } else {
                body += seg[idx]
            }
        }
        if (trail == n) body += tail
        return body to true
    }

    private fun negateVerb(token: TokenTranslation, firstPerson: Boolean): TokenTranslation {
        val l = lower(token)
        if (l in BE_FORMS) {
            val copula = if (l == "was" || l == "were") "አልነበረም" else "አይደለም"
            return token.copy(translated = copula, note = "Negative copula")
        }
        val prefix = if (firstPerson) "አል" else "አይ"
        return token.copy(
            translated = prefix + verbStem(token.translated) + "ም",
            note = "Negated verb (አይ…ም / አል…ም)"
        )
    }

    /** Strips the infinitive shape (መ-/ማ- … -ት) so the negation can wrap the bare stem. */
    private fun verbStem(gloss: String): String {
        val g = gloss.trim()
        if (g.length >= 4 && (g.startsWith("መ") || g.startsWith("ማ"))) {
            val core = g.substring(1)
            return if (core.length >= 3 && core.endsWith("ት")) core.dropLast(1) else core
        }
        return g
    }

    // ------------------------------------------------------------------ Amharic -> English

    private fun translateAmharicToEnglish(source: String): TranslationResult {
        val amTokens = source.split(Regex("\\s+")).filter { it.isNotBlank() }
        val outTokens = mutableListOf<TokenTranslation>()
        var i = 0
        while (i < amTokens.size) {
            val tok = amTokens[i]
            val clean = cleanAmharicToken(tok)
            if (clean.isEmpty()) {
                outTokens += TokenTranslation(tok, tok, amharicPunctuation(tok), found = true)
                i++
                continue
            }
            var matched: String? = null
            var matchedLen = 1
            for (len in minOf(MAX_PHRASE_WORDS, amTokens.size - i) downTo 2) {
                val candidate = (i until i + len).joinToString(" ") { cleanAmharicToken(amTokens[it]) }
                if (candidate.isBlank()) continue
                val hit = amToEnPhrasesLoose[candidate]
                if (hit != null) {
                    matched = hit
                    matchedLen = len
                    break
                }
            }
            if (matched != null) {
                val span = amTokens.subList(i, i + matchedLen)
                val marks = span.joinToString("") { it.filter { ch -> ch in AM_PUNCTUATION } }
                val src = span.joinToString(" ")
                // "እኔ ወደ ገበያ እየሄድኩ ነው" already carries "I" inside the phrase: drop the duplicate pronoun.
                val lead = outTokens.lastOrNull()
                if (lead != null && lead.note != "Phrase match" && containsEthiopic(lead.sourceToken) &&
                    matched.lowercase(Locale.ROOT).split(' ').contains(lead.translated.lowercase(Locale.ROOT))
                ) {
                    outTokens.removeAt(outTokens.size - 1)
                }
                outTokens += TokenTranslation(src, src, matched, found = true, note = "Phrase match")
                if (marks.isNotEmpty()) {
                    outTokens += TokenTranslation(marks, marks, amharicPunctuation(marks), found = true)
                }
                i += matchedLen
                continue
            }
            val hit = lookupAmharic(clean)
            if (hit != null) {
                outTokens += TokenTranslation(tok, clean, hit.first, found = true, note = hit.second)
            } else {
                outTokens += TokenTranslation(tok, clean, "[$clean]", found = false, note = "Amharic form not in lexicon")
            }
            val marks = tok.filter { it in AM_PUNCTUATION }
            if (marks.isNotEmpty()) {
                outTokens += TokenTranslation(marks, marks, amharicPunctuation(marks), found = true)
            }
            i++
        }
        val lexical = outTokens.filter { containsEthiopic(it.sourceToken) }
        val ratio = if (lexical.isEmpty()) 0f else lexical.count { it.found }.toFloat() / lexical.size
        val confidence = when {
            ratio >= 0.9f && lexical.size <= 3 -> TranslationConfidence.HIGH
            ratio >= 0.7f -> TranslationConfidence.PARTIAL
            else -> TranslationConfidence.LOW
        }
        val literal = renderEnglish(outTokens)
        val (ordered, reordered) = reorderToEnglish(outTokens)
        val rendered = renderEnglish(ordered)
        val notes = buildList {
            add("Offline Amharic-to-English dictionary lookup. Amharic verb prefixes and suffixes carry person and tense, so full-sentence translations are approximate glosses — not machine-translation output.")
            if (reordered) add("Word order adjusted to English: the verb follows the subject.")
            val missing = lexical.filter { !it.found }.map { it.sourceToken }
            if (missing.isNotEmpty()) add("Not found in bundled lexicon: ${missing.joinToString(", ")}")
        }
        return TranslationResult(
            sourceText = source,
            translatedText = rendered,
            direction = TranslationDirection.AM_TO_EN,
            confidence = confidence,
            tokens = ordered,
            notes = notes,
            transliteration = EthiopicTransliterator.transliterate(source),
            literalText = literal,
            reordered = reordered
        )
    }

    /** Exact lookup first, then the አይ…ም / አል…ም negation, then a bounded prefix/suffix strip. */
    private fun lookupAmharic(clean: String): Pair<String, String>? {
        amToEnLexicon[clean]?.firstOrNull()?.let { return it to "" }
        if (clean.length >= 5 && (clean.startsWith("አል") || clean.startsWith("አይ")) && clean.endsWith("ም")) {
            val stem = clean.substring(2, clean.length - 1)
            if (stem.length >= 2) {
                val hit = lookupStem(stem)
                if (hit != null) {
                    val english = if (clean.startsWith("አል")) "I do not ${hit.first}" else "do not ${hit.first}"
                    return english to "Negation አይ…ም, stem: $stem"
                }
            }
        }
        val stem = lookupStem(clean) ?: return null
        // እ- marks "I" on a verb: እኖራለን → I live.
        val plainVerb = isEnglishVerb(stem.first.lowercase(Locale.ROOT)) && !stem.first.contains(' ')
        return if (plainVerb && clean.startsWith("እ")) "I ${stem.first}" to stem.second else stem
    }

    private fun lookupStem(word: String): Pair<String, String>? {
        amToEnLexicon[word]?.firstOrNull()?.let { return it to "" }
        if (word.length < 3) return null
        val bodies = mutableListOf(word)
        for (p in AM_PREFIXES) {
            if (word.startsWith(p) && word.length - p.length >= 3) bodies += word.substring(p.length)
        }
        var fallback: Pair<String, String>? = null
        for (body in bodies) {
            amToEnLexicon[body]?.firstOrNull()?.let { return it to "" }
            for (s in AM_SUFFIXES) {
                if (!body.endsWith(s)) continue
                val stem = body.dropLast(s.length)
                if (stem.length < 2) continue
                val candidates = buildList {
                    add(stem)
                    if (stem.length >= 3 && stem.endsWith("ች")) add(stem.dropLast(1))
                    val last = stem.last()
                    // 3rd-person past ends in the 4th vowel order (ኖራ); the stem uses the 6th (ኖር).
                    if (stem.length >= 2 && last.code in 0x1200..0x137F && (last.code - 0x1200) % 8 == 3) {
                        add(stem.dropLast(1) + (last.code + 2).toChar())
                    }
                }
                for (candidate in candidates) {
                    val english = amToEnLexicon[candidate]?.firstOrNull() ?: continue
                    // A verb reading beats a noun reading for the same stem (ኖራ → live, not lime).
                    if (isEnglishVerb(english.lowercase(Locale.ROOT))) return english to "Stem: $candidate"
                    if (fallback == null) fallback = english to "Stem: $candidate"
                }
            }
        }
        return fallback
    }

    private fun isEnglishVerb(en: String): Boolean =
        enPartsOfSpeech[en] == "verb" || en in COMMON_VERBS || en in setOf("is", "are", "am", "was", "were") ||
            en.substringBefore(' ') in setOf("i", "we", "he", "she", "they") && en.contains(' ')

    private fun reorderToEnglish(tokens: List<TokenTranslation>): Pair<List<TokenTranslation>, Boolean> {
        val words = tokens.withIndex().filter { isWord(it.value) }.map { it.index }
        if (words.size < 2 || words.size > 10) return tokens to false
        val punctuation = tokens.filter { !isWord(it) }
        val first = tokens[words[0]]
        val firstEn = first.translated.lowercase(Locale.ROOT)
        val lastWord = words.last()
        val lastToken = tokens[lastWord]
        val lastEn = lastToken.translated.lowercase(Locale.ROOT)

        // "ምግብ መብላት እፈልጋለሁ": the last word already carries its subject, so it leads the sentence.
        val carriesSubject = lastEn.substringBefore(' ') in setOf("i", "we", "he", "she", "they") && lastEn.contains(' ')
        if (carriesSubject && firstEn !in EN_SUBJECT_WORDS && lastWord != words[0]) {
            val lead = lastToken.copy(translated = lastToken.translated.trimEnd('.', '!', '?'))
            val others = tokens.filterIndexed { idx, t -> idx != lastWord && isWord(t) }
            return (listOf(lead) + others + punctuation) to true
        }

        val verbs = words.filter { idx ->
            val t = tokens[idx]
            t.note != "Phrase match" && isEnglishVerb(t.translated.lowercase(Locale.ROOT))
        }
        if (verbs.size != 1) return tokens to false
        val v = verbs.first()
        if (v == words[0] || v == words[1]) return tokens to false

        val hasSubject = tokens.take(v).any { it.translated.lowercase(Locale.ROOT) in EN_SUBJECT_WORDS }
        val implicitI = !hasSubject && tokens[v].sourceToken.startsWith("እ")
        val verbToken = tokens[v]
        val rest = tokens.filterIndexed { idx, t -> idx != v && isWord(t) }
        val out = mutableListOf<TokenTranslation>()
        when {
            implicitI -> {
                out += TokenTranslation("እ", "እ", "I", found = true, note = "Subject from the verb prefix")
                out += verbToken
                out += rest
            }
            firstEn in EN_PREPOSITIONS -> {
                out += verbToken
                out += rest
            }
            else -> {
                val verbSubject = verbToken.translated.substringBefore(' ').lowercase(Locale.ROOT)
                if (verbSubject != firstEn) out += first
                out += verbToken
                out += rest.filterIndexed { idx, _ -> idx != 0 }
            }
        }
        out += punctuation
        return out to true
    }

    private fun renderEnglish(tokens: List<TokenTranslation>): String =
        tokens.filter { it.translated.isNotBlank() }
            .joinToString(" ") { it.translated }
            .replace(Regex("\\s+([.,!?;:])"), "$1")
            .trim()

    // ------------------------------------------------------------------ Shared helpers

    private fun cleanAmharicToken(tok: String): String =
        tok.trim('።', '፣', '፤', '፥', '፦', '፧', ',', '.', '?', '!', ';', ':', '“', '”', '"', '«', '»')

    private fun amharicPunctuation(tok: String): String = when {
        tok.contains('።') -> "."
        tok.contains('፣') || tok.contains(',') -> ","
        tok.contains('፤') || tok.contains(';') -> ";"
        tok.contains('፥') || tok.contains(':') -> ":"
        tok.contains('፧') || tok.contains('?') -> "?"
        tok.contains('!') -> "!"
        else -> tok
    }

    companion object {
        private const val MAX_PHRASE_WORDS = 6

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

        private val ARTICLES = setOf("a", "an", "the")

        private val BE_FORMS = setOf("be", "am", "is", "are", "was", "were", "been", "being")
        private val HAVE_FORMS = setOf("have", "has", "had")
        private val DO_FORMS = setOf("do", "does", "did")
        private val MODALS = setOf("can", "could", "may", "might", "must", "shall", "should", "will", "would", "ought")

        private val MODAL_WORDS: Map<String, String> = mapOf(
            "can" to "ይችላል", "could" to "ይችላል", "must" to "ይገባዋል", "should" to "ይገባዋል", "ought" to "ይገባዋል",
            "will" to "ይሆናል", "would" to "ይሆናል", "shall" to "ይሆናል", "may" to "ይችላል", "might" to "ይችላል"
        )

        /** Modals that Amharic expresses on the verb itself, so they are dropped in a gloss. */
        private val DROPPED_MODALS = setOf("will", "would", "shall", "may", "might")

        private val CLAUSE_BREAKS = setOf("and", "but", "or", "because", "so")

        /** Preposition + postposition pairs: English `on the bus` → Amharic `በአውቶብስ ላይ`. */
        private val CIRCUMPOSITIONS: Map<String, Pair<String, String>> = mapOf(
            "on" to ("በ" to "ላይ"), "in" to ("በ" to "ውስጥ"), "with" to ("ከ" to "ጋር")
        )
        private const val CIRCUM_NOTE = "Circumposition:"

        private val QUESTION_WORDS = setOf("who", "what", "where", "when", "why", "how", "which", "whose")

        /** Closed-class words and a few unambiguous everyday nouns; these win over dictionary glosses. */
        private val FUNCTION_WORDS: Map<String, String> = mapOf(
            "and" to "እና", "but" to "ግን", "or" to "ወይም", "because" to "ምክንያቱም", "so" to "ስለዚህ", "if" to "ከሆነ",
            "in" to "ውስጥ", "on" to "ላይ", "at" to "በ", "to" to "ወደ", "from" to "ከ", "with" to "ጋር", "for" to "ለ",
            "of" to "የ", "by" to "በ", "about" to "ስለ", "without" to "ያለ", "under" to "በታች", "over" to "በላይ",
            "before" to "በፊት", "after" to "በኋላ", "between" to "በመካከል", "near" to "በቅርብ", "until" to "እስከ",
            "during" to "በወቅቱ", "into" to "ወደ", "onto" to "ላይ", "here" to "እዚህ", "there" to "እዚያ",
            "i" to "እኔ", "you" to "አንተ", "he" to "እሱ", "she" to "እሷ", "it" to "እሱ", "we" to "እኛ", "they" to "እነሱ",
            "me" to "እኔን", "him" to "እሱን", "us" to "እኛን", "them" to "እነሱን",
            "my" to "የእኔ", "your" to "የአንተ", "his" to "የእሱ", "her" to "የእሷ", "our" to "የእኛ",
            "their" to "የእነሱ", "its" to "የእሱ",
            "this" to "ይህ", "that" to "ያ", "these" to "እነዚህ", "those" to "እነዚያ",
            "who" to "ማን", "what" to "ምን", "where" to "የት", "when" to "መቼ", "why" to "ለምን",
            "how" to "እንዴት", "which" to "የቱ",
            "very" to "በጣም", "not" to "አይ", "no" to "አይደለም", "yes" to "አዎ", "please" to "እባክዎ",
            "now" to "አሁን", "today" to "ዛሬ", "tomorrow" to "ነገ", "yesterday" to "ትናንት", "always" to "ሁልጊዜ",
            "all" to "ሁሉ", "many" to "ብዙ", "much" to "ብዙ", "more" to "ተጨማሪ", "also" to "ደግሞ", "only" to "ብቻ",
            "again" to "እንደገና",
            "good" to "ጥሩ", "bad" to "መጥፎ", "big" to "ትልቅ", "small" to "ትንሽ", "new" to "አዲስ", "old" to "አሮጌ",
            "water" to "ውሃ", "food" to "ምግብ", "coffee" to "ቡና", "tea" to "ሻይ", "bread" to "ዳቦ",
            "house" to "ቤት", "home" to "ቤት", "book" to "መጽሐፍ", "school" to "ትምህርት ቤት", "time" to "ጊዜ",
            "day" to "ቀን", "night" to "ሌሊት", "year" to "ዓመት", "man" to "ወንድ", "woman" to "ሴት",
            "child" to "ልጅ", "friend" to "ጓደኛ", "family" to "ቤተሰብ", "money" to "ገንዘብ",
            "language" to "ቋንቋ", "english" to "እንግሊዝኛ", "amharic" to "አማርኛ", "ethiopia" to "ኢትዮጵያ",
            "one" to "አንድ", "two" to "ሁለት", "three" to "ሶስት", "four" to "አራት", "five" to "አምስት",
            "six" to "ስድስት", "seven" to "ሰባት", "eight" to "ስምንት", "nine" to "ዘጠኝ", "ten" to "አስር"
        )

        /** Frequent verbs, used when the dictionary has no part-of-speech entry for a word. */
        private val COMMON_VERBS: Set<String> = setOf(
            "go", "eat", "drink", "want", "need", "like", "love", "come", "see", "know", "think", "say", "make",
            "take", "give", "tell", "ask", "work", "call", "try", "use", "find", "feel", "become", "leave", "put",
            "bring", "begin", "keep", "help", "talk", "turn", "show", "hear", "play", "run", "move", "live",
            "believe", "hold", "write", "provide", "sit", "stand", "lose", "pay", "meet", "include", "continue",
            "set", "learn", "change", "lead", "understand", "watch", "follow", "stop", "create", "speak", "read",
            "allow", "add", "spend", "grow", "open", "walk", "win", "offer", "remember", "consider", "appear",
            "buy", "wait", "serve", "die", "send", "expect", "build", "stay", "fall", "cut", "reach", "kill",
            "remain", "suggest", "raise", "pass", "sell", "require", "report", "decide", "pull", "return",
            "explain", "hope", "develop", "carry", "break", "receive", "agree", "support", "hit", "produce",
            "cover", "catch", "draw", "choose", "get", "let", "start", "finish", "check", "visit", "travel",
            "study", "teach", "drive", "fly", "swim", "sleep", "wake", "wear", "cook", "clean", "wash", "close",
            "share", "save", "borrow", "lend", "hurry", "enjoy", "prefer", "mean", "seem", "look", "listen",
            "happen", "arrive", "depart", "land", "cross", "enter", "exit", "push", "touch", "smell", "taste",
            "laugh", "smile", "cry", "worry", "rest", "relax", "exercise", "celebrate", "dance", "sing",
            "promise", "refuse", "accept", "have", "be", "do"
        )

        private val EN_SUBJECT_WORDS = setOf("i", "you", "he", "she", "it", "we", "they", "this", "that", "there")
        private val EN_PREPOSITIONS = setOf("to", "from", "in", "on", "at", "with", "for", "of", "by", "about", "inside")

        private const val AM_PUNCTUATION = "።፣፤፥፦፧,.!?;:\"“”«»"

        private val AM_PREFIXES: List<String> =
            listOf("እየ", "እን", "አል", "አን", "ይት", "ትይ", "አት", "እ", "ት", "ይ", "አ", "ን", "ተ")

        private val AM_SUFFIXES: List<String> = listOf(
            "አላችሁ", "አላቸው", "አለሁ", "አለን", "አለሽ", "አላት", "ላቸው", "ላችሁ", "ያቸውን", "ቶችን", "ታችን", "ታችሁ",
            "ያችን", "ያችሁ", "ያቸው", "ለሁ", "ለን", "ለሽ", "ለው", "ላት", "ናል", "ነች", "ናት", "ናቸው", "ውም", "ትም", "ንም",
            "ወል", "ዋል", "ተል", "ተች", "ደል", "ዳል", "አል", "ውን", "ዋን", "ቶች", "አለ", "ለ", "ል", "ህ", "ሽ", "ው", "ዋ", "ት",
            "ን", "ም", "ች", "አ", "ኤ", "ዬ"
        )

        private fun closedClassFallback(lower: String): String? = when {
            lower in BE_FORMS -> if (lower == "was" || lower == "were") "ነበር" else "ነው"
            lower in MODALS && lower !in DROPPED_MODALS -> MODAL_WORDS[lower]
            lower in HAVE_FORMS -> "አለ"
            lower in DO_FORMS -> "ማድረግ"
            else -> null
        }

        fun containsEthiopic(s: String): Boolean = s.any { it.code in 0x1200..0x137F }

        fun normalizeKey(s: String): String =
            expandContractions(s.trim())
                .lowercase(Locale.ROOT)
                .replace(Regex("[.!?።]+$"), "")
                .replace(Regex("\\s+"), " ")
                .trim()

        fun stripAmharicPunctuation(s: String): String =
            s.replace(Regex("[።፣፤፥፦፧,.!?;:\"“”«»]"), " ")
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

        /** Amharic prepositions that attach to the word after them. */
        private val AM_GLUE_PREFIXES = setOf(
            "ለ", "በ", "ከ", "ወደ", "የ", "ስለ", "በታች", "በላይ", "በመካከል", "በቅርብ", "እስከ", "በወቅቱ", "በፊት", "በኋላ", "ያለ"
        )

        /** Amharic postpositions that attach to the word before them. */
        private val AM_GLUE_SUFFIXES = setOf("ላይ", "ውስጥ", "ጋር")

        private fun renderTokens(tokens: List<TokenTranslation>): String {
            val sb = StringBuilder()
            var glueNext = false
            for (t in tokens) {
                if (t.translated.isBlank()) continue
                val isPunct = t.sourceToken.all { !it.isLetterOrDigit() }
                if (isPunct) {
                    glueNext = false
                    if (t.translated in setOf(",", "፣", "።", "?", "!")) {
                        sb.append(if (t.translated == ",") "፣" else t.translated)
                    } else {
                        if (sb.isNotEmpty() && !sb.endsWith(" ")) sb.append(' ')
                        sb.append(t.translated)
                    }
                } else {
                    val attachToPrevious = glueNext || t.translated in AM_GLUE_SUFFIXES
                    if (sb.isNotEmpty() && !sb.endsWith(" ") && !attachToPrevious) sb.append(' ')
                    sb.append(t.translated)
                    glueNext = t.translated in AM_GLUE_PREFIXES
                }
            }
            return sb.toString().trim()
        }
    }
}
