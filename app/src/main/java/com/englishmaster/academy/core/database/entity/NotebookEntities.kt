package com.englishmaster.academy.core.database.entity

import kotlinx.serialization.Serializable

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "writing_entries",
    indices = [Index(value = ["profileId"]), Index(value = ["profileId", "updatedAt"]), Index(value = ["assignmentId"])]
)
@Serializable
data class WritingEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: String,
    val assignmentId: String?,
    val title: String,
    val genre: String,
    val promptText: String,
    val contentText: String,
    val wordCount: Int,
    val feedbackJson: String,
    val overallScore: Int,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "notes",
    indices = [Index(value = ["profileId"]), Index(value = ["profileId", "updatedAt"])]
)
@Serializable
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: String,
    val title: String,
    val body: String,
    val linkedType: String?,
    val linkedId: String?,
    val tagsJson: String,
    val colorKey: String,
    val isPinned: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "bookmarks",
    primaryKeys = ["profileId", "itemType", "itemId"],
    indices = [Index(value = ["profileId"]), Index(value = ["itemId"])]
)
@Serializable
data class BookmarkEntity(
    val profileId: String,
    val itemType: String,
    val itemId: String,
    val title: String,
    val subtitle: String,
    val createdAt: Long
)
