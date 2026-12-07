package com.englishmaster.academy.data.repository

import com.englishmaster.academy.domain.model.PlanTask
import com.englishmaster.academy.domain.model.PlanTaskType
import com.englishmaster.academy.domain.model.TutorRef
import kotlinx.serialization.Serializable

/**
 * Room JSON-column DTOs for domain value objects stored in `study_plans.tasksJson` and
 * `tutor_messages.refsJson`.
 *
 * Keeping serialization DTOs in `data.repository` keeps `domain/` free of kotlinx.serialization
 * (pure-JVM compilable without the serialization plugin) and covered by the existing R8
 * `data.repository.**` serializer keep rules. Enum values are stored by stable `name` so R8
 * enum renaming cannot corrupt persisted plans; unknown future names fall back safely.
 */
@Serializable
data class PlanTaskDto(
    val id: String,
    val type: String,
    val titleEn: String,
    val titleAm: String,
    val refId: String,
    val estimatedMinutes: Int,
    val xpReward: Int,
    val completed: Boolean = false
)

fun PlanTask.toDto() = PlanTaskDto(
    id = id, type = type.name, titleEn = titleEn, titleAm = titleAm, refId = refId,
    estimatedMinutes = estimatedMinutes, xpReward = xpReward, completed = completed
)

fun PlanTaskDto.toDomain() = PlanTask(
    id = id,
    type = PlanTaskType.entries.firstOrNull { it.name == type } ?: PlanTaskType.LESSON,
    titleEn = titleEn, titleAm = titleAm, refId = refId,
    estimatedMinutes = estimatedMinutes, xpReward = xpReward, completed = completed
)

@Serializable
data class TutorRefDto(
    val type: String,
    val id: String,
    val title: String
)

fun TutorRef.toDto() = TutorRefDto(type = type, id = id, title = title)
fun TutorRefDto.toDomain() = TutorRef(type = type, id = id, title = title)
