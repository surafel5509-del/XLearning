package com.englishmaster.academy.data.repository

import com.englishmaster.academy.core.common.CefrLevel
import com.englishmaster.academy.core.database.AcademyDatabase
import com.englishmaster.academy.data.mapper.toDomain
import com.englishmaster.academy.domain.engine.search.FtsQuerySanitizer
import com.englishmaster.academy.domain.engine.search.GlobalSearchResult
import com.englishmaster.academy.domain.engine.search.SearchRanker
import com.englishmaster.academy.domain.engine.search.SearchResultType
import java.util.Locale

/** Unified offline search across dictionary, grammar, lessons, readings, phrases, and personal notes. */
class SearchRepository(
    private val db: AcademyDatabase,
    private val vocabularyRepository: VocabularyRepository,
    private val studyRepository: StudyRepository
) {
    suspend fun search(
        rawQuery: String,
        userLevel: CefrLevel = CefrLevel.A1,
        profileId: String? = null,
        typeFilter: SearchResultType? = null,
        perTypeLimit: Int = 8
    ): List<GlobalSearchResult> {
        val q = rawQuery.trim()
        if (q.length < 2) return emptyList()
        val lower = q.lowercase(Locale.ROOT)
        val out = mutableListOf<GlobalSearchResult>()
        val fts = FtsQuerySanitizer.toPrefixMatchQuery(q)

        fun include(type: SearchResultType) = typeFilter == null || typeFilter == type

        if (include(SearchResultType.WORD)) {
            vocabularyRepository.searchWords(q, userLevel = userLevel, limit = perTypeLimit).forEach { w ->
                out += GlobalSearchResult(
                    type = SearchResultType.WORD, id = w.id.toString(),
                    title = "${w.word} (${w.partOfSpeech})",
                    subtitle = w.translationAm.ifBlank { w.definitionEn },
                    secondaryText = w.definitionEn.take(140),
                    levelCode = w.level.code,
                    relevance = SearchRanker.score(w.word, w.definitionEn + " " + w.translationAm, lower, w.level.code, userLevel) +
                        if (w.normalizedWord == lower) 200 else 20
                )
            }
        }

        if (include(SearchResultType.GRAMMAR)) {
            vocabularyRepository.lookupGrammar(q, limit = perTypeLimit).forEach { g ->
                out += GlobalSearchResult(
                    type = SearchResultType.GRAMMAR, id = g.id, title = g.titleEn,
                    subtitle = g.titleAm.ifBlank { g.category }, secondaryText = g.summaryEn.take(140),
                    levelCode = g.level.code,
                    relevance = SearchRanker.score(g.titleEn, g.summaryEn + " " + g.summaryAm, lower, g.level.code, userLevel) + 10
                )
            }
        }

        if (include(SearchResultType.PHRASE) && fts != null) {
            runCatching { db.lexiconDao().searchPhrasesFts(fts, null, perTypeLimit) }.getOrDefault(emptyList()).forEach { p ->
                val d = p.toDomain()
                out += GlobalSearchResult(
                    type = SearchResultType.PHRASE, id = d.id, title = d.phrase,
                    subtitle = d.kind.titleEn + (if (d.meaningAm.isNotBlank()) " · ${d.meaningAm}" else ""),
                    secondaryText = d.meaningEn.take(140), levelCode = d.level.code,
                    relevance = SearchRanker.score(d.phrase, d.meaningEn, lower, d.level.code, userLevel) +
                        if (d.phrase.equals(q, true)) 150 else 15
                )
            }
        }

        if (include(SearchResultType.READING) && fts != null) {
            runCatching { db.skillContentDao().searchReadingFts(fts, perTypeLimit) }.getOrDefault(emptyList()).forEach { r ->
                val d = r.toDomain()
                out += GlobalSearchResult(
                    type = SearchResultType.READING, id = d.id, title = d.titleEn,
                    subtitle = "${d.level.shortLabel} · ${d.genre.titleEn} · ${d.wordCount} words",
                    secondaryText = d.subtitle.ifBlank { d.paragraphs.firstOrNull().orEmpty() }.take(140),
                    levelCode = d.level.code,
                    relevance = SearchRanker.score(d.titleEn, d.bodyText, lower, d.level.code, userLevel)
                )
            }
        }

        if (include(SearchResultType.LESSON)) {
            db.contentDao().getAllLessons().asSequence()
                .filter { l ->
                    l.titleEn.contains(q, true) || l.titleAm.contains(q, true) ||
                        l.contentEnJson.contains(q, true)
                }
                .take(perTypeLimit)
                .forEach { l ->
                    val d = l.toDomain()
                    out += GlobalSearchResult(
                        type = SearchResultType.LESSON, id = d.id, title = d.titleEn,
                        subtitle = "${d.level.shortLabel} · ${d.track.titleEn}",
                        secondaryText = d.titleAm.ifBlank { d.objectives.firstOrNull().orEmpty() }.take(140),
                        levelCode = d.level.code,
                        relevance = SearchRanker.score(d.titleEn, l.contentEnJson, lower, d.level.code, userLevel) + 5
                    )
                }
        }

        if (include(SearchResultType.NOTE) && profileId != null) {
            studyRepository.searchNotes(profileId, q).take(perTypeLimit).forEach { n ->
                out += GlobalSearchResult(
                    type = SearchResultType.NOTE, id = n.id.toString(),
                    title = n.title.ifBlank { "Untitled note" }, subtitle = "My Notes",
                    secondaryText = n.body.take(140),
                    relevance = SearchRanker.score(n.title, n.body, lower, null, userLevel)
                )
            }
        }

        return out.sortedWith(compareByDescending<GlobalSearchResult> { it.relevance }.thenBy { it.title })
            .take(if (typeFilter != null) perTypeLimit * 3 else 40)
    }
}
