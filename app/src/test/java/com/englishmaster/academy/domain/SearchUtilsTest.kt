package com.englishmaster.academy.domain

import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.domain.engine.search.DailyChallengeSelector
import com.englishmaster.academy.domain.engine.search.FtsQuerySanitizer
import com.englishmaster.academy.domain.engine.search.SearchRanker
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SearchUtilsTest {

    @Test
    fun `fts sanitizer quotes tokens and strips fts operators and punctuation`() {
        assertThat(FtsQuerySanitizer.toPrefixMatchQuery("  coffee shop ")).isEqualTo("\"coffee\"* \"shop\"*")
        assertThat(FtsQuerySanitizer.toPrefixMatchQuery("cof*fee OR (tea) \"milk\": NEAR NOT")).isEqualTo("\"coffee\"* \"tea\"* \"milk\"*")
        assertThat(FtsQuerySanitizer.toPrefixMatchQuery("one two three", maxTokens = 2)).isEqualTo("\"one\"* \"two\"*")
        assertThat(FtsQuerySanitizer.toPrefixMatchQuery("ቡና")).isEqualTo("\"ቡና\"*")
        assertThat(FtsQuerySanitizer.toPrefixMatchQuery("  *() OR AND NOT NEAR \"\" ")).isNull()
        assertThat(FtsQuerySanitizer.toSingleTermQuery(" don't! ")).isEqualTo("\"don't\"*")
        assertThat(FtsQuerySanitizer.toSingleTermQuery("***")).isNull()
    }

    @Test
    fun `ranker prefers exact then prefix then substring and boosts user level`() {
        val exact = SearchRanker.score("coffee", "a hot drink", "coffee", "A1", CefrLevel.A1)
        val prefix = SearchRanker.score("coffee shop", "phrase", "coffee", "A1", CefrLevel.A1)
        val substring = SearchRanker.score("decaf coffee", "drink", "coffee", "A1", CefrLevel.A1)
        val bodyOnly = SearchRanker.score("espresso", "strong coffee drink", "coffee", "A1", CefrLevel.A1)
        assertThat(exact > prefix).isTrue()
        assertThat(prefix > substring).isTrue()
        assertThat(substring > bodyOnly).isTrue()
        val nearLevel = SearchRanker.score("market", "place", "market", "A2", CefrLevel.A2)
        val farLevel = SearchRanker.score("market", "place", "market", "C2", CefrLevel.A2)
        assertThat(nearLevel > farLevel).isTrue()
    }

    @Test
    fun `daily selection is stable per day bounded and draws distinct items`() {
        val pool = (1..13).toList()
        val day = 20_700L
        val first = DailyChallengeSelector.pickDaily(pool, day, "wotd")
        assertThat(first).isEqualTo(DailyChallengeSelector.pickDaily(pool, day, "wotd"))
        assertThat(first in pool).isTrue()
        assertThat(DailyChallengeSelector.stableIndex(day, "salt", 0)).isEqualTo(0)
        for (d in listOf(-5L, 0L, 19_000L, day)) {
            val idx = DailyChallengeSelector.stableIndex(d, "exam", pool.size)
            assertThat(idx in pool.indices).isTrue()
        }
        val set = DailyChallengeSelector.pickDailySet(pool, day, "quiz", count = 10)
        assertThat(set).hasSize(10)
        assertThat(set.distinct()).hasSize(10)
        assertThat(set).isEqualTo(DailyChallengeSelector.pickDailySet(pool, day, "quiz", count = 10))
        assertThat(DailyChallengeSelector.pickDailySet(pool, day, "quiz", count = 99)).hasSize(pool.size)
        assertThat(DailyChallengeSelector.pickDailySet(pool, day, "quiz", count = 0)).isEmpty()
        assertThat(DailyChallengeSelector.pickDaily(emptyList<Int>(), day, "quiz")).isNull()
    }
}
