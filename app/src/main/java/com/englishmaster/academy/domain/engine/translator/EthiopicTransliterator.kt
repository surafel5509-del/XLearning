package com.englishmaster.academy.domain.engine.translator

/**
 * Latin (SERA-style) transliteration of Ethiopic text.
 *
 * Learners who cannot yet read the script can still sound out a translation. The mapping is
 * purely orthographic — it never changes the translation itself.
 *
 * Vowel orders: 1st ግዕዝ `e`, 2nd ካዕብ `u`, 3rd ሣልስ `i`, 4th ራብዕ `a`, 5th ኃምስ `ee`, 6th ሳድስ (no vowel),
 * 7th ሳብዕ `o`.
 */
object EthiopicTransliterator {

    /** Base consonant rows: first code point of each row (8 syllables per row) and its Latin consonant. */
    private val ROW_STARTS = intArrayOf(
        0x1200, 0x1208, 0x1210, 0x1218, 0x1220, 0x1228, 0x1230, 0x1238, 0x1240, 0x1260, 0x1268, 0x1270,
        0x1278, 0x1280, 0x1290, 0x1298, 0x12A0, 0x12A8, 0x12B0, 0x12C8, 0x12D0, 0x12D8, 0x12E0, 0x12E8,
        0x12F0, 0x1300, 0x1308, 0x1318, 0x1320, 0x1328, 0x1330, 0x1338, 0x1340, 0x1348
    )

    private val BASE_CONSONANTS = arrayOf(
        "h", "l", "h", "m", "s", "r", "s", "sh", "q", "b", "v", "t", "ch", "h", "n", "ny", "",
        "k", "kh", "w", "", "z", "zh", "y", "d", "j", "g", "t", "ch", "p", "ts", "ts", "f", "p"
    )

    private val VOWELS = arrayOf("e", "u", "i", "a", "ee", "", "o")

    /** አ and ዐ carry the vowel themselves: አ a, ኡ u, ኢ i, ኣ a, ኤ ee, እ e, ኦ o. */
    private val GLOTTAL_VOWELS = arrayOf("a", "u", "i", "a", "ee", "e", "o")
    private const val GLOTTAL_ROW = 16

    private val LABIOVELARS: Map<Int, String> = mapOf(
        0x1248 to "qwe", 0x1249 to "qwi", 0x124A to "qwa", 0x124B to "qwee", 0x124C to "qw",
        0x1288 to "kwe", 0x1289 to "kwi", 0x128A to "kwa", 0x128B to "kwee", 0x128C to "kw",
        0x1310 to "gwe", 0x1312 to "gwi", 0x1313 to "gwa", 0x1314 to "gwee", 0x1315 to "gw",
        0x12B8 to "hwe", 0x12B9 to "hwi", 0x12BA to "hwa", 0x12BB to "hwee", 0x12BC to "hw"
    )

    private val PUNCTUATION: Map<Int, String> = mapOf(
        0x1362 to ".", 0x1363 to ",", 0x1364 to ";", 0x1365 to ":", 0x1366 to "::", 0x1367 to "?",
        0x1368 to ".", 0x200B to ""
    )

    private val NUMERALS: Map<Int, String> = mapOf(
        0x1369 to "1", 0x136A to "2", 0x136B to "3", 0x136C to "4", 0x136D to "5", 0x136E to "6",
        0x136F to "7", 0x1370 to "8", 0x1371 to "9", 0x1372 to "10", 0x1373 to "20", 0x1374 to "30",
        0x1375 to "40", 0x1376 to "50", 0x1377 to "60", 0x1378 to "70", 0x1379 to "80", 0x137A to "90",
        0x137B to "100", 0x137C to "10000"
    )

    /** Returns the Latin reading of [text]; non-Ethiopic characters are kept as they are. */
    fun transliterate(text: String): String {
        if (text.isBlank()) return ""
        val sb = StringBuilder(text.length * 2)
        for (ch in text) {
            val code = ch.code
            when {
                PUNCTUATION.containsKey(code) -> sb.append(PUNCTUATION.getValue(code))
                NUMERALS.containsKey(code) -> sb.append(NUMERALS.getValue(code))
                LABIOVELARS.containsKey(code) -> sb.append(LABIOVELARS.getValue(code))
                code in 0x1200..0x137F -> {
                    val row = ROW_STARTS.indexOfLast { it <= code }
                    val order = code - ROW_STARTS[row]
                    if (order < VOWELS.size) {
                        val vowels = if (row == GLOTTAL_ROW || row == GLOTTAL_ROW + 4) GLOTTAL_VOWELS else VOWELS
                        sb.append(BASE_CONSONANTS[row]).append(vowels[order])
                    } else {
                        sb.append(ch)
                    }
                }
                else -> sb.append(ch)
            }
        }
        val raw = sb.toString().replace(Regex("\\s+"), " ").trim()
        return raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }

    /** True when [text] contains at least one Ethiopic syllable. */
    fun hasEthiopic(text: String): Boolean = text.any { it.code in 0x1200..0x137F }
}
