package com.englishmaster.academy.domain.engine.illustrations

import java.util.Locale
import java.util.Random
import kotlin.math.abs

/**
 * Deterministic picture-vocabulary session planner.
 *
 * - Target sequence follows the user's recorded upload order (`globalOrder`), except ABCD (A→Z) and Numbers
 *   (digit order), and prefers words not yet mastered (mastery < 3) before review words.
 * - Distractors always come from the same category, never duplicate a concept or `wordId`, and exclude
 *   hypernym/member pairs (generic `bird` with toucan/pigeon…, generic `fish` with shark) plus beginner
 *   lookalike groups (two big cats, orange + tangerine, pen/pencil/stationery) in the same grid.
 * - Characters are coaches/word art, never lookalike people MCQ options.
 */
object PictureQuizPlanner {
    const val OPTIONS_PER_ROUND = 4
    const val DEFAULT_ROUNDS = 8

    fun canQuiz(pool: List<PictureConceptItem>): Boolean =
        primaryQuizPool(pool).size >= OPTIONS_PER_ROUND

    /** One primary image per concept in deterministic teaching order. */
    fun primaryQuizPool(pool: List<PictureConceptItem>): List<PictureConceptItem> {
        val byConcept = LinkedHashMap<String, PictureConceptItem>()
        pool.filter { it.quizEligible && it.assetPath.isNotBlank() && it.category != PictureConceptItem.CATEGORY_CHARACTERS }
            .sortedWith(quizOrderComparator())
            .forEach { item ->
                val existing = byConcept[item.concept]
                if (existing == null || (!existing.primaryForConcept && item.primaryForConcept)) {
                    byConcept[item.concept] = item
                }
            }
        return byConcept.values.toList()
    }

    fun quizOrderComparator(): Comparator<PictureConceptItem> = compareBy<PictureConceptItem>(
        { if (it.category == PictureConceptItem.CATEGORY_ABCD || it.category == PictureConceptItem.CATEGORY_NUMBERS) it.conceptOrder ?: Int.MAX_VALUE else it.globalOrder },
        { if (it.primaryForConcept) 0 else 1 },
        { it.globalOrder }
    )

    /** Explore gallery: primary A→Z / digit cards first in concept order, variants/collections after in upload order. */
    fun orderedGallery(items: List<PictureConceptItem>, categoryKey: String): List<PictureConceptItem> {
        val filtered = items.filter { it.category == categoryKey && it.assetPath.isNotBlank() }
        return if (categoryKey == PictureConceptItem.CATEGORY_ABCD || categoryKey == PictureConceptItem.CATEGORY_NUMBERS) {
            filtered.sortedWith(
                compareBy<PictureConceptItem>(
                    { if (it.primaryForConcept && it.conceptOrder != null) 0 else if (it.role == "COLLECTION") 1 else 2 },
                    { it.conceptOrder ?: Int.MAX_VALUE },
                    { it.globalOrder }
                )
            )
        } else {
            filtered.sortedWith(compareBy<PictureConceptItem>({ if (it.primaryForConcept) 0 else if (it.role == "COLLECTION") 1 else 2 }, { it.globalOrder }))
        }
    }

    private val hypernymMemberGroups = setOf("bird_hypernym", "bird_member", "fish_hypernym", "fish_member")

    fun compatible(a: PictureConceptItem, b: PictureConceptItem): Boolean {
        if (a.concept.equals(b.concept, ignoreCase = true)) return false
        if (a.wordId != null && a.wordId == b.wordId) return false
        val ga = a.choiceGroup
        val gb = b.choiceGroup
        val pair = setOfNotNull(ga, gb)
        if ("bird_hypernym" in pair && "bird_member" in pair) return false
        if ("fish_hypernym" in pair && "fish_member" in pair) return false
        // Hypernym tags mark set membership: two distinct specific birds (toucan + pigeon) are valid answers,
        // while lookalike groups (big_cat, orange_citrus, writing_tool) block any same-group pairing.
        if (ga != null && ga == gb && ga !in hypernymMemberGroups) return false
        return true
    }

    fun compatibleDistractors(target: PictureConceptItem, pool: List<PictureConceptItem>): List<PictureConceptItem> =
        primaryQuizPool(pool).filter { it.category == target.category && compatible(target, it) }

    /**
     * Target order: unseen/unmastered concepts first (in recorded teaching order), then mastered review,
     * avoiding immediate repetition across rounds. `seed` only varies tie-breaking across sessions.
     */
    fun selectTarget(
        pool: List<PictureConceptItem>,
        roundIndex: Int,
        seed: Long,
        masteryByWordId: Map<Long, Int> = emptyMap(),
        usedConcepts: Set<String> = emptySet()
    ): PictureConceptItem? {
        val candidates = primaryQuizPool(pool)
        if (candidates.isEmpty()) return null
        val unused = candidates.filter { it.concept !in usedConcepts }.ifEmpty { candidates }
        val unmastered = unused.filter { item -> item.wordId?.let { (masteryByWordId[it] ?: 0) < 3 } ?: true }.ifEmpty { unused }
        val rawOffset = (seed xor (seed ushr 32)).toInt()
        val offset = (if (rawOffset == Int.MIN_VALUE) 0 else abs(rawOffset)) % unmastered.size
        return unmastered[(roundIndex + offset) % unmastered.size]
    }

    fun buildRound(
        target: PictureConceptItem,
        pool: List<PictureConceptItem>,
        roundIndex: Int,
        totalRounds: Int = DEFAULT_ROUNDS,
        mode: PicturePromptMode = modeFor(roundIndex, target),
        seed: Long = 0L
    ): PictureRound {
        val distractors = compatibleDistractors(target, pool)
        require(distractors.size >= OPTIONS_PER_ROUND - 1) {
            "Need >=${OPTIONS_PER_ROUND - 1} compatible distractors for ${target.concept} in ${target.category}, got ${distractors.size}"
        }
        val rng = Random(target.id.hashCode().toLong() * 31L + roundIndex * 1009L + seed)
        val shuffled = distractors.shuffled(rng)
        val picked = mutableListOf<PictureConceptItem>()
        // Pass 1: avoid same subcategory when possible so a grid mixes e.g. pets + wild + sea + insects.
        shuffled.filter { it.subcategory != target.subcategory }.forEach { cand ->
            if (picked.size < OPTIONS_PER_ROUND - 1 && picked.all { compatible(it, cand) }) picked += cand
        }
        // Pass 2: fill remaining slots from any same-category compatible item.
        shuffled.forEach { cand ->
            if (picked.size < OPTIONS_PER_ROUND - 1 && cand !in picked && picked.all { compatible(it, cand) }) picked += cand
        }
        require(picked.size == OPTIONS_PER_ROUND - 1) {
            "Could not assemble mutually compatible options for ${target.concept}"
        }
        val options = (picked + target).shuffled(Random(seed * 17L + roundIndex * 131L + target.globalOrder))
        val name = if (target.isLetter || target.isDigit) target.choiceLabel else target.labelEn
        val (promptEn, promptAm) = when (mode) {
            PicturePromptMode.NAME_TO_PICTURE -> when {
                target.isLetter -> "Which one is the letter $name?" to "የትኛው ፊደል $name ነው?"
                target.isDigit -> "Which number is $name?" to "የትኛው ቁጥር $name ነው?"
                else -> "Which picture shows “$name”?" to "የትኛው ስዕል “$name” (${target.labelAm}) ነው?"
            }
            PicturePromptMode.SOUND_TO_PICTURE ->
                "Listen and tap the matching picture" to "ይዳምጡ እና የሚዛመደውን ስዕል ይንኩ"
            PicturePromptMode.PICTURE_TO_NAME -> when {
                target.isLetter -> "Name this letter" to "ይህንን ፊደል ይጥሩ"
                target.isDigit -> "What number is this?" to "ይህ ምን ቁጥር ነው?"
                else -> "What is this in English?" to "ይህ በእንግሊዝኛ ምን ይባላል?"
            }
        }
        return PictureRound(
            roundIndex = roundIndex,
            totalRounds = totalRounds.coerceAtLeast(1),
            mode = mode,
            target = target,
            options = options,
            promptEn = promptEn,
            promptAm = promptAm
        )
    }

    fun modeFor(roundIndex: Int, target: PictureConceptItem): PicturePromptMode = when (roundIndex % 3) {
        0 -> PicturePromptMode.NAME_TO_PICTURE
        1 -> if (target.isLetter) PicturePromptMode.PICTURE_TO_NAME else PicturePromptMode.SOUND_TO_PICTURE
        else -> PicturePromptMode.PICTURE_TO_NAME
    }

    /** 4 XP participation + 2 XP per correct answer + 4 XP perfect-round bonus (max 24 XP for 8/8). */
    fun scoreSession(results: List<Boolean>): PictureSessionScore {
        val total = results.size
        val correct = results.count { it }
        val perfectBonus = if (total > 0 && correct == total) 4 else 0
        val xp = if (total == 0) 0 else 4 + correct * 2 + perfectBonus
        return PictureSessionScore(correct = correct, total = total, xpEarned = xp)
    }

    /** Deterministic coach/reward pick in recorded upload order. */
    fun pickMascot(items: List<PictureConceptItem>, contextKey: String): PictureConceptItem? {
        val pool = items.filter { it.mascotEligible && it.assetPath.isNotBlank() }.sortedBy { it.globalOrder }
        if (pool.isEmpty()) return null
        val idx = abs(stableHash(contextKey)) % pool.size
        return pool[idx]
    }

    fun pickReward(items: List<PictureConceptItem>, percent: Int): PictureConceptItem? {
        val rewards = items.filter { it.rewardEligible && it.assetPath.isNotBlank() }.sortedBy { it.globalOrder }
        if (rewards.isEmpty()) return null
        val preferred = if (percent >= 80) {
            rewards.firstOrNull { it.concept == "star" } ?: rewards.first()
        } else {
            rewards.firstOrNull { it.concept == "boy" } ?: rewards.first()
        }
        return preferred
    }

    fun normalizeToken(raw: String): String =
        raw.trim().lowercase(Locale.ROOT).replace(Regex("^[^a-z0-9]+|[^a-z0-9]+$"), "")

    private fun stableHash(text: String): Int {
        var h = 17
        text.forEach { ch -> h = 31 * h + ch.code }
        return if (h == Int.MIN_VALUE) 0 else h
    }
}
