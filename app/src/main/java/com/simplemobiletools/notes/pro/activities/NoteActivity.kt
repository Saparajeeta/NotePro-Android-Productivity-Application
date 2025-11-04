package com.simplemobiletools.notes.pro.activities

import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.ViewModelProvider
import com.simplemobiletools.notes.pro.R
import com.simplemobiletools.notes.pro.database.Note
import com.simplemobiletools.notes.pro.viewmodels.NoteViewModel
import com.simplemobiletools.notes.pro.helpers.PinPatternHelper
import android.view.Menu
import android.view.MenuItem


class NoteActivity : AppCompatActivity() {

    private lateinit var viewModel: NoteViewModel
    private lateinit var titleEditText: EditText
    private lateinit var contentEditText: EditText
    private lateinit var privateCheckbox: CheckBox

    private val pinPatternHelper = PinPatternHelper()
    private lateinit var voiceButton: Button
    private lateinit var saveButton: Button
    private lateinit var deleteButton: Button
    private lateinit var setPinButton: Button
    private lateinit var clearPinButton: Button

    private var currentNoteId: Long = -1L
    private lateinit var currentNote: Note

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_note)

        setupToolbar()
        setupViews()
        setupViewModel()

        currentNoteId = intent.getLongExtra("NOTE_ID", -1L)

        if (currentNoteId != -1L) {
            loadNote(currentNoteId)
        } else {
            deleteButton.isEnabled = false
        }
    }

    private fun setupToolbar() {
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = if (currentNoteId != -1L) "Edit Note" else "New Note"
    }

    private fun setupViews() {
        titleEditText = findViewById(R.id.noteTitle)
        contentEditText = findViewById(R.id.noteContent)
        privateCheckbox = findViewById(R.id.privateCheckbox)
        voiceButton = findViewById(R.id.voiceButton)
        saveButton = findViewById(R.id.saveButton)
        deleteButton = findViewById(R.id.deleteButton)
        setPinButton = findViewById(R.id.setPinButton)
        clearPinButton = findViewById(R.id.clearPinButton)

        voiceButton.isEnabled = false
        voiceButton.text = "🎙 Voice (coming soon)"
        setPinButton.isEnabled = false
        setPinButton.text = "🔐 PIN (coming soon)"
        clearPinButton.isEnabled = false

        voiceButton.setOnClickListener {
            Toast.makeText(this, "Voice feature coming soon", Toast.LENGTH_SHORT).show()
        }
        saveButton.setOnClickListener { saveNote() }
        deleteButton.setOnClickListener { deleteNote() }
    }

    private fun setupViewModel() {
        viewModel = ViewModelProvider(this)[NoteViewModel::class.java]
    }

    private fun loadNote(noteId: Long) {
        viewModel.getNoteById(noteId) { note ->
            note?.let {
                currentNote = it

                // Check if note is locked
                if (it.pinHash.isNotEmpty()) {
                    showUnlockDialog()
                } else {
                    displayNoteContent()
                }
            }
        }
    }


    private fun saveNote() {
        val title = titleEditText.text.toString().trim()
        val content = contentEditText.text.toString().trim()
        val isPrivate = privateCheckbox.isChecked

        if (title.isEmpty() && content.isEmpty()) {
            Toast.makeText(this, "Please add some content", Toast.LENGTH_SHORT).show()
            return
        }

        val note = if (currentNoteId != -1L) {
            Note(
                id = currentNoteId,
                title = title.ifEmpty { "Untitled" },
                value = content,
                isPrivate = isPrivate,
                lastModifiedDate = System.currentTimeMillis(),
                pinHash = if (::currentNote.isInitialized) currentNote.pinHash else "",
                patternHash = if (::currentNote.isInitialized) currentNote.patternHash else ""
            )
        } else {
            Note(
                title = title.ifEmpty { "Untitled" },
                value = content,
                isPrivate = isPrivate
            )
        }

        if (currentNoteId != -1L) {
            viewModel.updateNote(note)
        } else {
            viewModel.insertNote(note){}
        }

        Toast.makeText(this, "Note saved", Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun deleteNote() {
        if (currentNoteId == -1L) return

        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Delete Note")
            .setMessage("Are you sure?")
            .setPositiveButton("Delete") { _, _ ->
                viewModel.getNoteById(currentNoteId) { note ->
                    note?.let {
                        viewModel.deleteNote(it)
                        Toast.makeText(
                            this@NoteActivity,
                            "Note deleted",
                            Toast.LENGTH_SHORT
                        ).show()
                        finish()
                    }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.note_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> {
                onBackPressed()
                true
            }
            R.id.action_set_pin -> {
                showSetPinDialog()
                true
            }

            R.id.action_remove_lock -> {
                removeLock()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showSetPinDialog() {
        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Set PIN Lock")
            .setView(R.layout.pin_dialog)
            .setPositiveButton("Set Lock") { dialogInterface, _ ->
                val alertDialog = dialogInterface as androidx.appcompat.app.AlertDialog
                val pinInput = alertDialog.findViewById<EditText>(R.id.pinInput)
                val confirmPinInput = alertDialog.findViewById<EditText>(R.id.confirmPinInput)

                val pin = pinInput?.text.toString()
                val confirmPin = confirmPinInput?.text.toString()

                when {
                    pin.isEmpty() || confirmPin.isEmpty() -> {
                        Toast.makeText(this, "Please enter PIN in both fields", Toast.LENGTH_SHORT).show()
                    }
                    !pinPatternHelper.isValidPin(pin) -> {
                        Toast.makeText(this, "PIN must be exactly 4 digits", Toast.LENGTH_SHORT).show()
                    }
                    pin != confirmPin -> {
                        Toast.makeText(this, "PINs don't match", Toast.LENGTH_SHORT).show()
                    }
                    else -> {
                        val hashedPin = pinPatternHelper.hashPinPattern(pin)
                        if (::currentNote.isInitialized) {
                            currentNote = currentNote.copy(pinHash = hashedPin, patternHash = "")
                            viewModel.updateNote(currentNote)
                            Toast.makeText(this, "PIN lock set successfully!", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            .setNegativeButton("Cancel", null)
            .create()

        dialog.show()
    }

    private fun removeLock() {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Remove Lock")
            .setMessage("Remove protection from this note?")
            .setPositiveButton("Remove") { _, _ ->
                if (::currentNote.isInitialized) {
                    currentNote = currentNote.copy(pinHash = "", patternHash = "")
                    viewModel.updateNote(currentNote)
                    Toast.makeText(this, "Lock removed!", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showUnlockDialog() {
        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Unlock Note")
            .setView(R.layout.dialog_unlock_note)
            .setCancelable(false)
            .setPositiveButton("Unlock") { dialogInterface, _ ->
                val alertDialog = dialogInterface as androidx.appcompat.app.AlertDialog
                val pinInput = alertDialog.findViewById<EditText>(R.id.unlockPinInput)
                val enteredPin = pinInput?.text.toString()

                if (pinPatternHelper.verifyPinPattern(enteredPin, currentNote.pinHash)) {
                    // Correct PIN
                    Toast.makeText(this, "Unlocked!", Toast.LENGTH_SHORT).show()
                    displayNoteContent()
                } else {
                    // Wrong PIN
                    Toast.makeText(this, "Wrong PIN! Try again.", Toast.LENGTH_SHORT).show()
                    showUnlockDialog()  // Show dialog again
                }
            }
            .setNegativeButton("Cancel") { _, _ ->
                Toast.makeText(this, "Note not unlocked", Toast.LENGTH_SHORT).show()
                finish()  // Close activity
            }
            .create()

        dialog.show()
    }

    private fun displayNoteContent() {
        titleEditText.setText(currentNote.title)
        contentEditText.setText(currentNote.value)
        privateCheckbox.isChecked = currentNote.isPrivate
    }


    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }
}
