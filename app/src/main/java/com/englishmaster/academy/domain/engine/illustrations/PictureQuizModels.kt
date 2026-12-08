package com.englishmaster.academy.domain.engine.illustrations

/**
 * Pure-Kotlin view of one visually verified upload from `assets/illustrations/manifest.json`.
 * No Android or serialization dependency so ordering, distractor rules and scoring run in plain JVM tests.
 */
data class PictureConceptItem(
    val id: String,
    val globalOrder: Int,
    val batch: String,
    val batchIndex: Int,
    val category: String,
    val subcategory: String,
    val assetPath: String,
    val concept: String,
    val conceptOrder: Int?,
    val digit: Int?,
    val labelEn: String,
    val labelAm: String,
    val definitionEn: String,
    val exampleEn: String,
    val exampleAm: String,
    val wordId: Long?,
    val headword: String?,
    val levelCode: String?,
    val hasBundledAudioUs: Boolean,
    val role: String,
    val style: String,
    val choiceGroup: String?,
    val quizEligible: Boolean,
    val mascotEligible: Boolean,
    val rewardEligible: Boolean,
    val bannerEligible: Boolean,
    val primaryForConcept: Boolean,
    val width: Int,
    val height: Int,
    val hasAlpha: Boolean,
    val framed: Boolean,
    val anchorWord: String? = null,
    val anchorWordId: Long? = null,
    val anchorLabelAm: String? = null,
    val anchorPosition: String? = null,
    val anchorHasAudio: Boolean = false
) {
    val isLetter: Boolean get() = category == CATEGORY_ABCD && conceptOrder != null
    val isDigit: Boolean get() = category == CATEGORY_NUMBERS && digit != null

    /** Short display name (e.g. `A`, `5`, `apple`) used on picture-to-name choices and letter/number tiles. */
    val choiceLabel: String
        get() = when {
            isLetter -> concept.removePrefix("letter_").uppercase()
            isDigit -> digit.toString()
            else -> labelEn
        }

    /** Exact text sent to bundled MP3 lookup / offline TTS. */
    val speechText: String
        get() = when {
            isLetter -> concept.removePrefix("letter_").uppercase()
            isDigit -> labelEn.substringBefore(" ").ifBlank { digit.toString() }
            else -> (headword ?: labelEn).lowercase()
        }

    companion object {
        const val CATEGORY_CHARACTERS = "characters"
        const val CATEGORY_OBJECTS = "objects"
        const val CATEGORY_ANIMALS = "animals"
        const val CATEGORY_TOOLS = "tools"
        const val CATEGORY_VEGETABLES = "vegetables"
        const val CATEGORY_FRUITS = "fruits"
        const val CATEGORY_ABCD = "abcd"
        const val CATEGORY_NUMBERS = "numbers"
    }
}

data class PictureCategoryInfo(
    val key: String,
    val labelEn: String,
    val labelAm: String
)

enum class PicturePromptMode {
    /** "Which picture shows **apple**?" + listen button → 2×2 picture grid. */
    NAME_TO_PICTURE,

    /** Big listen button ("Tap what you hear") → 2×2 picture grid. */
    SOUND_TO_PICTURE,

    /** Large target illustration → tap its English name / letter / digit. */
    PICTURE_TO_NAME
}

data class PictureRound(
    val roundIndex: Int,
    val totalRounds: Int,
    val mode: PicturePromptMode,
    val target: PictureConceptItem,
    val options: List<PictureConceptItem>,
    val promptEn: String,
    val promptAm: String
) {
    val usesPictureOptions: Boolean get() = mode != PicturePromptMode.PICTURE_TO_NAME

    fun isCorrectConcept(concept: String?): Boolean =
        concept != null && concept.equals(target.concept, ignoreCase = true)

    fun optionLabel(item: PictureConceptItem): String =
        if (usesPictureOptions) item.labelEn else item.choiceLabel
}

data class PictureSessionScore(
    val correct: Int,
    val total: Int,
    val xpEarned: Int
) {
    val percent: Int get() = if (total <= 0) 0 else (correct * 100) / total
}
