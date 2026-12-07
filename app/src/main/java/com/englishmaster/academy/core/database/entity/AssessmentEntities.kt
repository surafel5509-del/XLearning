package com.englishmaster.academy.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "questions",
    indices = [
        Index(value = ["ownerId"]),
        Index(value = ["skill"]),
        Index(value = ["levelCode"]),
        Index(value = ["topicTag"]),
        Index(value = ["skill", "levelCode"])
    ]
)
data class QuestionEntity(
    @PrimaryKey val id: String,
    val skill: String,
    val type: String,
    val levelCode: String,
    val ownerId: String,
    val promptEn: String,
    val promptAm: String,
    val contextText: String,
    val optionsJson: String,
    val correctAnswer: String,
    val explanationEn: String,
    val explanationAm: String,
    val topicTag: String,
    val difficulty: Int,
    val timeLimitSeconds: Int
)
