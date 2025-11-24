package com.simplemobiletools.notes.pro.database

import androidx.lifecycle.LiveData

class NoteRepository(private val noteDao: NoteDao, private val noteLinkDao: NoteLinkDao) {

    val allNotes: LiveData<List<Note>> = noteDao.getAllNotes()

    suspend fun insertNote(note: Note): Long {
        return noteDao.insertNote(note)
    }

    suspend fun updateNote(note: Note) {
        noteDao.updateNote(note)
    }

    suspend fun deleteNote(note: Note) {
        noteDao.deleteNote(note)
    }

    suspend fun getNoteById(noteId: Long): Note? {
        return noteDao.getNoteById(noteId)
    }

    fun searchNotes(query: String): LiveData<List<Note>> {
        return noteDao.searchNotes("%$query%")
    }

    // Link operations
    suspend fun getOutgoingLinks(noteId: Long): List<NoteLink> {
        return noteLinkDao.getOutgoingLinks(noteId)
    }

    suspend fun getIncomingLinks(noteId: Long): List<NoteLink> {
        return noteLinkDao.getIncomingLinks(noteId)
    }

    suspend fun insertLinks(links: List<NoteLink>) {
        noteLinkDao.insertLinks(links)
    }

    suspend fun deleteLinksForNote(noteId: Long) {
        noteLinkDao.deleteLinksForNote(noteId)
    }

    suspend fun deleteLink(link: NoteLink) {
        noteLinkDao.deleteLink(link)
    }

}
