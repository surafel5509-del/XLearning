package com.englishmaster.academy.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "vocabulary",
    indices = [
        Index(value = ["word"]),
        Index(value = ["normalizedWord"]),
        Index(value = ["levelCode"]),
        Index(value = ["category"]),
        Index(value = ["levelCode", "category"]),
        Index(value = ["frequencyRank"])
    ]
)
data class VocabWordEntity(
    @PrimaryKey val id: Long,
    val word: String,
    val normalizedWord: String,
    val partOfSpeech: String,
    val levelCode: String,
    val category: String,
    val definitionEn: String,
    val translationAm: String,
    val exampleEn: String,
    val exampleAm: String,
    val ipaUs: String,
    val ipaGb: String,
    val synonymsJson: String,
    val antonymsJson: String,
    val bundledAudioUs: String?,
    val bundledAudioGb: String?,
    val frequencyRank: Int,
    val translationSource: String
)

@Fts4
@Entity(tableName = "vocabulary_fts")
data class VocabFtsEntity(
    @PrimaryKey @ColumnInfo(name = "rowid") val rowId: Int,
    val contentId: String,
    val word: String,
    val definitionEn: String,
    val translationAm: String,
    val synonymsJson: String
)

@Entity(
    tableName = "phrases",
    indices = [
        Index(value = ["kind"]),
        Index(value = ["phrase"]),
        Index(value = ["levelCode"]),
        Index(value = ["kind", "levelCode"]),
        Index(value = ["topic"])
    ]
)
data class PhraseEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val phrase: String,
    val levelCode: String,
    val topic: String,
    val register: String,
    val meaningEn: String,
    val meaningAm: String,
    val exampleEn: String,
    val exampleAm: String,
    val extraJson: String,
    val meaningSource: String
)

@Fts4
@Entity(tableName = "phrases_fts")
data class PhraseFtsEntity(
    @PrimaryKey @ColumnInfo(name = "rowid") val rowId: Int,
    val contentId: String,
    val phrase: String,
    val meaningEn: String,
    val meaningAm: String
)
