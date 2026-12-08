package com.englishmaster.academy.domain

import com.englishmaster.academy.domain.engine.illustrations.PictureConceptItem
import com.englishmaster.academy.domain.engine.illustrations.PicturePromptMode
import com.englishmaster.academy.domain.engine.illustrations.PictureQuizPlanner
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PictureQuizPlannerTest {

    private fun conceptItem(
        id: String,
        order: Int,
        concept: String,
        category: String = "animals",
        subcategory: String = "wild",
        wordId: Long? = null,
        choiceGroup: String? = null,
        quiz: Boolean = true,
        primary: Boolean = true,
        conceptOrder: Int? = null,
        digit: Int? = null,
        role: String = "VOCAB",
        mascot: Boolean = false,
        reward: Boolean = false,
        anchorWord: String? = null,
        anchorPos: String? = null
    ) = PictureConceptItem(
        id = id, globalOrder = order, batch = "b", batchIndex = order,
        category = category, subcategory = subcategory, assetPath = "illustrations/$category/$id.png",
        concept = concept, conceptOrder = conceptOrder, digit = digit,
        labelEn = if (concept.startsWith("letter_")) "Letter ${concept.last().uppercase()}" else concept.replace('_', ' '),
        labelAm = "አማ", definitionEn = "def", exampleEn = "ex", exampleAm = "ምሳ",
        wordId = wordId, headword = wordId?.let { concept }, levelCode = "A1",
        hasBundledAudioUs = wordId != null, role = role, style = "flat",
        choiceGroup = choiceGroup, quizEligible = quiz, mascotEligible = mascot,
        rewardEligible = reward, bannerEligible = false, primaryForConcept = primary,
        width = 600, height = 600, hasAlpha = true, framed = false,
        anchorWord = anchorWord, anchorWordId = if (anchorWord != null) 239L else null,
        anchorLabelAm = if (anchorWord == "box") "ሳጥን" else null, anchorPosition = anchorPos
    )

    private val animalPool = listOf(
        conceptItem("lion", 10, "lion", subcategory = "wild", wordId = 1L, choiceGroup = "big_cat"),
        conceptItem("tiger", 11, "tiger", subcategory = "wild", wordId = 2L, choiceGroup = "big_cat"),
        conceptItem("leopard", 12, "leopard", subcategory = "wild", wordId = 3L, choiceGroup = "big_cat"),
        conceptItem("bird", 13, "bird", subcategory = "birds", wordId = 4L, choiceGroup = "bird_hypernym"),
        conceptItem("toucan", 14, "toucan", subcategory = "birds", choiceGroup = "bird_member"),
        conceptItem("pigeon", 15, "pigeon", subcategory = "birds", wordId = 5L, choiceGroup = "bird_member"),
        conceptItem("flamingo", 16, "flamingo", subcategory = "birds", choiceGroup = "bird_member"),
        conceptItem("fish", 17, "fish", subcategory = "sea", wordId = 6L, choiceGroup = "fish_hypernym"),
        conceptItem("shark", 18, "shark", subcategory = "sea", wordId = 7L, choiceGroup = "fish_member"),
        conceptItem("dog", 19, "dog", subcategory = "pets", wordId = 8L),
        conceptItem("cat", 20, "cat", subcategory = "pets", wordId = 9L),
        conceptItem("panda", 21, "panda", subcategory = "wild"),
        conceptItem("koala", 22, "koala", subcategory = "wild"),
        conceptItem("zebra", 23, "zebra", subcategory = "wild", wordId = 10L),
        conceptItem("elephant", 24, "elephant", subcategory = "wild", wordId = 11L)
    )

    @Test
    fun hypernymAndLookalikeRulesBlockAmbiguousPairsOnly() {
        val by = animalPool.associateBy { it.concept }
        assertThat(PictureQuizPlanner.compatible(by.getValue("bird"), by.getValue("toucan"))).isFalse()
        assertThat(PictureQuizPlanner.compatible(by.getValue("toucan"), by.getValue("bird"))).isFalse()
        assertThat(PictureQuizPlanner.compatible(by.getValue("fish"), by.getValue("shark"))).isFalse()
        assertThat(PictureQuizPlanner.compatible(by.getValue("lion"), by.getValue("tiger"))).isFalse()
        assertThat(PictureQuizPlanner.compatible(by.getValue("lion"), by.getValue("leopard"))).isFalse()
        // Two distinct specific birds / a big cat and a house cat remain valid, distinct answers.
        assertThat(PictureQuizPlanner.compatible(by.getValue("toucan"), by.getValue("pigeon"))).isTrue()
        assertThat(PictureQuizPlanner.compatible(by.getValue("lion"), by.getValue("cat"))).isTrue()
        assertThat(PictureQuizPlanner.compatible(by.getValue("shark"), by.getValue("toucan"))).isTrue()
        // Same underlying dictionary row can never appear twice under two slugs.
        val alias = conceptItem("dog_variant_concept", 25, "hound", subcategory = "pets", wordId = 8L)
        assertThat(PictureQuizPlanner.compatible(by.getValue("dog"), alias)).isFalse()
    }

    @Test
    fun everyTargetBuildsFourUniqueSameCategoryMutuallyCompatibleChoicesDeterministically() {
        val mixed = animalPool + listOf(
            conceptItem("apple", 30, "apple", category = "fruits", subcategory = "fruit", wordId = 50L),
            conceptItem("orange", 31, "orange", category = "fruits", subcategory = "citrus", wordId = 51L, choiceGroup = "orange_citrus"),
            conceptItem("tangerine", 32, "tangerine", category = "fruits", subcategory = "citrus", wordId = 52L, choiceGroup = "orange_citrus"),
            conceptItem("banana", 33, "banana", category = "fruits", subcategory = "fruit", wordId = 53L),
            conceptItem("grape", 34, "grape", category = "fruits", subcategory = "fruit", wordId = 54L),
            conceptItem("coach_boy", 35, "boy", category = "characters", subcategory = "people", wordId = 60L)
        )
        val pool = PictureQuizPlanner.primaryQuizPool(mixed)
        assertThat(pool.none { it.category == "characters" }).isTrue()
        assertThat(pool.map { it.globalOrder }).isEqualTo(pool.map { it.globalOrder }.sorted())

        for (target in pool) {
            for (mode in PicturePromptMode.entries) {
                val r1 = PictureQuizPlanner.buildRound(target, mixed, roundIndex = 2, totalRounds = 8, mode = mode, seed = 77L)
                val r2 = PictureQuizPlanner.buildRound(target, mixed, roundIndex = 2, totalRounds = 8, mode = mode, seed = 77L)
                assertThat(r1.options.map { it.id }).isEqualTo(r2.options.map { it.id })
                assertThat(r1.options).hasSize(4)
                assertThat(r1.options.map { it.concept }.distinct()).hasSize(4)
                assertThat(r1.options.any { it.concept == target.concept }).isTrue()
                assertThat(r1.options.all { it.category == target.category }).isTrue()
                for (a in r1.options) for (b in r1.options) {
                    if (a !== b) assertThat(PictureQuizPlanner.compatible(a, b)).isTrue()
                }
            }
        }
        val orange = mixed.first { it.concept == "orange" }
        val citrusRound = PictureQuizPlanner.buildRound(orange, mixed, 0, 8, seed = 5L)
        assertThat(citrusRound.options.map { it.concept }).doesNotContain("tangerine")
    }

    @Test
    fun primarySelectionPrefersPrimaryVariantAndExcludesUnshippedOrNonQuizRoles() {
        val primary = conceptItem("apple_flat", 40, "apple", category = "fruits", primary = true)
        val variant = conceptItem("apple_3d", 41, "apple", category = "fruits", primary = false, role = "VARIANT")
        val banner = conceptItem("fruit_sheet", 42, "fruit_set", category = "fruits", quiz = false, primary = false, role = "COLLECTION")
        val pool = PictureQuizPlanner.primaryQuizPool(listOf(variant, banner, primary))
        assertThat(pool).hasSize(1)
        assertThat(pool.single().id).isEqualTo("apple_flat")
        val gallery = PictureQuizPlanner.orderedGallery(listOf(variant, banner, primary), "fruits")
        assertThat(gallery.map { it.id }).isEqualTo(listOf("apple_flat", "fruit_sheet", "apple_3d"))
    }

    @Test
    fun alphabetAndVerifiedDigitsUseConceptOrderAndXKeepsFinalPosition() {
        val letters = ('z' downTo 'a').mapIndexed { idx, ch ->
            val pos = idx + 1
            conceptItem(
                id = "letter_$ch", order = 100 + idx, concept = "letter_$ch", category = "abcd",
                subcategory = "letters", conceptOrder = ch - 'a' + 1,
                anchorWord = if (ch == 'x') "box" else "apple",
                anchorPos = if (ch == 'x') "FINAL" else "INITIAL"
            )
        }
        val ordered = PictureQuizPlanner.primaryQuizPool(letters)
        assertThat(ordered.map { it.choiceLabel }).isEqualTo(('A'..'Z').map { it.toString() })
        assertThat(ordered).hasSize(26)
        val x = ordered.single { it.choiceLabel == "X" }
        assertThat(ordered.indexOf(x)).isEqualTo(23) // X stays 24th in strict A–Z teaching order
        assertThat(x.anchorWord).isEqualTo("box")
        assertThat(x.anchorPosition).isEqualTo("FINAL")
        val xRound = PictureQuizPlanner.buildRound(x, letters, 0, 8, mode = PicturePromptMode.NAME_TO_PICTURE)
        assertThat(xRound.promptEn).contains("letter X")
        assertThat(xRound.options.all { it.isLetter }).isTrue()

        val digits = listOf(9, 0, 7, 2, 8, 4, 6, 5).mapIndexed { i, d ->
            conceptItem("digit_$d", 200 + i, listOf("zero","one","two","three","four","five","six","seven","eight","nine")[d],
                category = "numbers", subcategory = "digits", conceptOrder = d + 1, digit = d)
        }
        val orderedDigits = PictureQuizPlanner.primaryQuizPool(digits)
        assertThat(orderedDigits.map { it.digit }).isEqualTo(listOf(0, 2, 4, 5, 6, 7, 8, 9))
        assertThat(orderedDigits.none { it.digit == 1 || it.digit == 3 }).isTrue()
    }

    @Test
    fun targetSelectionPrefersUnmasteredAvoidsUsedConceptsAndSurvivesMinValueSeeds() {
        val mastery = animalPool.mapNotNull { it.wordId }.associateWith { 5 }
        val unmasteredConcepts = animalPool.filter { it.wordId == null }.map { it.concept }.toSet()
        assertThat(unmasteredConcepts).isNotEmpty()
        val picked = PictureQuizPlanner.selectTarget(animalPool, roundIndex = 0, seed = Int.MIN_VALUE.toLong(), masteryByWordId = mastery)
        assertThat(picked).isNotNull()
        assertThat(picked!!.wordId == null || (mastery[picked.wordId] ?: 0) < 3).isTrue()

        val used = animalPool.filter { it.concept !in unmasteredConcepts }.map { it.concept }.toSet()
        val onlyUnused = PictureQuizPlanner.selectTarget(animalPool, 3, 42L, mastery, used)
        assertThat(onlyUnused).isNotNull()
        assertThat(unmasteredConcepts.contains(onlyUnused!!.concept)).isTrue()

        val fallbackWhenAllUsed = PictureQuizPlanner.selectTarget(animalPool, 1, Int.MIN_VALUE.toLong(), emptyMap(), used + unmasteredConcepts)
        assertThat(fallbackWhenAllUsed).isNotNull()
        assertThat(PictureQuizPlanner.selectTarget(emptyList(), 0, 1L)).isNull()
    }

    @Test
    fun scoringMascotsAndRewardsAreDeterministicAndBounded() {
        assertThat(PictureQuizPlanner.scoreSession(emptyList()).xpEarned).isEqualTo(0)
        val perfect = PictureQuizPlanner.scoreSession(List(8) { true })
        assertThat(perfect.correct).isEqualTo(8)
        assertThat(perfect.percent).isEqualTo(100)
        assertThat(perfect.xpEarned).isEqualTo(24) // 4 + 16 + 4
        val six = PictureQuizPlanner.scoreSession(listOf(true, false, true, true, false, true, true, true))
        assertThat(six.correct).isEqualTo(6)
        assertThat(six.percent).isEqualTo(75)
        assertThat(six.xpEarned).isEqualTo(16) // 4 + 12

        val mascots = listOf(
            conceptItem("m2", 2, "thinker", category = "characters", quiz = false, role = "MASCOT", mascot = true),
            conceptItem("m1", 1, "astro_bunny", category = "characters", quiz = false, role = "MASCOT", mascot = true),
            conceptItem("not_mascot", 0, "dog", category = "animals")
        )
        val m1 = PictureQuizPlanner.pickMascot(mascots, "home")
        assertThat(m1).isNotNull()
        assertThat(m1!!.mascotEligible).isTrue()
        assertThat(PictureQuizPlanner.pickMascot(mascots, "home")?.id).isEqualTo(m1.id)
        assertThat(PictureQuizPlanner.pickMascot(emptyList(), "x")).isNull()

        val rewards = listOf(
            conceptItem("cheer", 228, "boy", category = "characters", quiz = false, role = "DECOR", reward = true),
            conceptItem("star", 235, "star", category = "objects", quiz = false, role = "DECOR", reward = true)
        )
        assertThat(PictureQuizPlanner.pickReward(rewards, 100)?.concept).isEqualTo("star")
        assertThat(PictureQuizPlanner.pickReward(rewards, 40)?.concept).isEqualTo("boy")
    }
}
