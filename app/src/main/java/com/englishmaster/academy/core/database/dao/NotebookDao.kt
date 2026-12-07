package com.englishmaster.academy.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.englishmaster.academy.core.database.entity.BookmarkEntity
import com.englishmaster.academy.core.database.entity.NoteEntity
import com.englishmaster.academy.core.database.entity.WritingEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NotebookDao {
    // ---- Writing notebook ----
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWritingEntry(entry: WritingEntryEntity): Long

    @Query("SELECT * FROM writing_entries WHERE id = :id LIMIT 1")
    suspend fun getWritingEntry(id: Long): WritingEntryEntity?

    @Query("SELECT * FROM writing_entries WHERE id = :id LIMIT 1")
    fun observeWritingEntry(id: Long): Flow<WritingEntryEntity?>

    @Query("SELECT * FROM writing_entries WHERE profileId = :profileId ORDER BY updatedAt DESC")
    fun observeWritingEntries(profileId: String): Flow<List<WritingEntryEntity>>

    @Query("SELECT * FROM writing_entries WHERE profileId = :profileId ORDER BY updatedAt DESC")
    suspend fun getWritingEntries(profileId: String): List<WritingEntryEntity>

    @Query("SELECT COUNT(*) FROM writing_entries WHERE profileId = :profileId AND wordCount >= 20")
    suspend fun countWritingSubmissions(profileId: String): Int

    @Query("DELETE FROM writing_entries WHERE id = :id AND profileId = :profileId")
    suspend fun deleteWritingEntry(id: Long, profileId: String)

    // ---- Personal notes ----
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: NoteEntity): Long

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getNote(id: Long): NoteEntity?

    @Query("SELECT * FROM notes WHERE profileId = :profileId ORDER BY isPinned DESC, updatedAt DESC")
    fun observeNotes(profileId: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE profileId = :profileId AND (title LIKE '%' || :query || '%' OR body LIKE '%' || :query || '%') ORDER BY isPinned DESC, updatedAt DESC")
    suspend fun searchNotes(profileId: String, query: String): List<NoteEntity>

    @Query("DELETE FROM notes WHERE id = :id AND profileId = :profileId")
    suspend fun deleteNote(id: Long, profileId: String)

    // ---- Universal bookmarks ----
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmark(bookmark: BookmarkEntity)

    @Query("SELECT * FROM bookmarks WHERE profileId = :profileId ORDER BY createdAt DESC")
    fun observeBookmarks(profileId: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE profileId = :profileId AND itemType = :itemType ORDER BY createdAt DESC")
    fun observeBookmarksByType(profileId: String, itemType: String): Flow<List<BookmarkEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE profileId = :profileId AND itemType = :itemType AND itemId = :itemId)")
    fun observeIsBookmarked(profileId: String, itemType: String, itemId: String): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE profileId = :profileId AND itemType = :itemType AND itemId = :itemId)")
    suspend fun isBookmarked(profileId: String, itemType: String, itemId: String): Boolean

    @Query("DELETE FROM bookmarks WHERE profileId = :profileId AND itemType = :itemType AND itemId = :itemId")
    suspend fun deleteBookmark(profileId: String, itemType: String, itemId: String)

    // ---- Per-profile cleanup ----
    @Query("DELETE FROM writing_entries WHERE profileId = :profileId")
    suspend fun deleteWritingEntriesFor(profileId: String)

    @Query("DELETE FROM notes WHERE profileId = :profileId")
    suspend fun deleteNotesFor(profileId: String)

    @Query("DELETE FROM bookmarks WHERE profileId = :profileId")
    suspend fun deleteBookmarksFor(profileId: String)
}
