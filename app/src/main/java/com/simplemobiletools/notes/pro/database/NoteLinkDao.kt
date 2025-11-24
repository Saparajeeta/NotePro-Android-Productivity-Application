package com.simplemobiletools.notes.pro.database

import androidx.room.*

@Dao
interface   NoteLinkDao {
    @Query("SELECT * FROM note_links WHERE sourceNoteId = :noteId")
    suspend fun getOutgoingLinks(noteId: Long): List<NoteLink>

    @Query("SELECT * FROM note_links WHERE targetNoteId = :noteId")
    suspend fun getIncomingLinks(noteId: Long): List<NoteLink>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLinks(links: List<NoteLink>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLink(link: NoteLink): Long

    @Query("DELETE FROM note_links WHERE sourceNoteId = :noteId")
    suspend fun deleteLinksForNote(noteId: Long)

    @Query("DELETE FROM note_links")
    suspend fun deleteAllLinks()

    @Delete
    suspend fun deleteLink(link: NoteLink)

}
