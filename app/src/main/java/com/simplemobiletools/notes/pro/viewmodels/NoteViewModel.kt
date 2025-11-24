package com.simplemobiletools.notes.pro.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.viewModelScope
import com.simplemobiletools.notes.pro.database.Note
import com.simplemobiletools.notes.pro.database.NoteLink
import com.simplemobiletools.notes.pro.database.NoteRepository
import com.simplemobiletools.notes.pro.database.NotesDatabase
import kotlinx.coroutines.launch

class NoteViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: NoteRepository
    val allNotes: LiveData<List<Note>>

    init {
        val database = NotesDatabase.getDatabase(application)
        repository = NoteRepository(database.noteDao(), database.noteLinkDao())
        allNotes = repository.allNotes
    }

    fun insertNote(note: Note, callback: (Long) -> Unit) = viewModelScope.launch {
        val id = repository.insertNote(note)
        callback(id)
    }

    fun updateNote(note: Note) = viewModelScope.launch {
        repository.updateNote(note)
    }

    fun deleteNote(note: Note) = viewModelScope.launch {
        repository.deleteNote(note)
    }

    fun getNoteById(noteId: Long, callback: (Note?) -> Unit) = viewModelScope.launch {
        val note = repository.getNoteById(noteId)
        callback(note)
    }

    fun searchNotes(query: String): LiveData<List<Note>> {
        return repository.searchNotes(query)
    }

    // Link operations
    fun getOutgoingLinks(noteId: Long, callback: (List<NoteLink>) -> Unit) = viewModelScope.launch {
        val links = repository.getOutgoingLinks(noteId)
        callback(links)
    }

    fun getIncomingLinks(noteId: Long, callback: (List<NoteLink>) -> Unit) = viewModelScope.launch {
        val links = repository.getIncomingLinks(noteId)
        callback(links)
    }

    fun insertLinks(links: List<NoteLink>) = viewModelScope.launch {
        repository.insertLinks(links)
    }

    fun deleteLink(link: NoteLink, callback: () -> Unit) = viewModelScope.launch {
        repository.deleteLink(link)
        callback()
    }


    fun getAllNotesSync(callback: (List<Note>) -> Unit) {
        allNotes.observeForever { notes ->
            callback(notes ?: emptyList())
        }
    }
}
