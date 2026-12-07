package com.englishmaster.academy.domain.model

data class DailyActivityStat(
    val date: String,
    val totalXp: Long,
    val totalSeconds: Long,
    val activities: Int
)

data class SkillAccuracyStat(
    val skill: String,
    val correct: Long,
    val total: Long,
    val sessions: Int
)

data class TopicWeaknessStat(
    val topicTag: String,
    val skill: String,
    val wrongCount: Int,
    val totalOccurrences: Int,
    val unresolvedCount: Int
)
