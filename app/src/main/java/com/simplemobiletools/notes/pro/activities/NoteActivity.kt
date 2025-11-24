package com.simplemobiletools.notes.pro.activities

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import com.simplemobiletools.notes.pro.R
import com.simplemobiletools.notes.pro.database.Note
import com.simplemobiletools.notes.pro.database.NoteLink
import com.simplemobiletools.notes.pro.helpers.PinPatternHelper
import com.simplemobiletools.notes.pro.helpers.VoiceRecognitionHelper
import com.simplemobiletools.notes.pro.helpers.VoskSpeechService
import com.simplemobiletools.notes.pro.viewmodels.NoteViewModel
import java.io.File

class NoteActivity : AppCompatActivity() {

    private lateinit var viewModel: NoteViewModel
    private lateinit var titleEditText: EditText
    private lateinit var contentEditText: EditText
    private lateinit var voiceButton: Button
    private lateinit var saveButton: Button
    private lateinit var deleteButton: Button
    private lateinit var linkNoteButton: Button
    private lateinit var viewLinkedNotesButton: Button
    private lateinit var insertImageButton: Button
    private lateinit var noteImage: ImageView
    private lateinit var removeImageButton: ImageButton

    private val pinPatternHelper = PinPatternHelper()
    private var voskService: VoskSpeechService? = null
    private var currentNoteId: Long = -1L
    private lateinit var currentNote: Note
    private var selectedImagePath: String = ""

    companion object {
        private const val PERMISSION_REQUEST_CODE = 101
        private const val PICK_IMAGE_REQUEST = 102
    }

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
        insertImageButton = findViewById(R.id.insertImageButton)
        noteImage = findViewById(R.id.noteImage)
        removeImageButton = findViewById(R.id.removeImageButton)
        voiceButton = findViewById(R.id.voiceButton)
        saveButton = findViewById(R.id.saveButton)
        deleteButton = findViewById(R.id.deleteButton)
        linkNoteButton = findViewById(R.id.linkNoteButton)
        viewLinkedNotesButton = findViewById(R.id.viewLinkedNotesButton)

        insertImageButton.setOnClickListener { pickImageFromGallery() }
        removeImageButton.setOnClickListener { removeImage() }
        voiceButton.setOnClickListener { showLanguageSelection() }
        saveButton.setOnClickListener { saveNote() }
        deleteButton.setOnClickListener { deleteNote() }
        linkNoteButton.setOnClickListener { showLinkToNoteDialog() }
        viewLinkedNotesButton.setOnClickListener { showLinkedNotes() }
    }

    private fun setupViewModel() {
        viewModel = ViewModelProvider(this)[NoteViewModel::class.java]
    }

    private fun loadNote(noteId: Long) {
        viewModel.getNoteById(noteId) { note ->
            note?.let {
                currentNote = it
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

        if (title.isEmpty() && content.isEmpty()) {
            Toast.makeText(this, "Please add some content", Toast.LENGTH_SHORT).show()
            return
        }

        val note = if (currentNoteId != -1L) {
            Note(
                id = currentNoteId,
                title = title.ifEmpty { "Untitled" },
                value = content,
                isPrivate = false,
                lastModifiedDate = System.currentTimeMillis(),
                pinHash = if (::currentNote.isInitialized) currentNote.pinHash else "",
                patternHash = if (::currentNote.isInitialized) currentNote.patternHash else "",
                imagePath = selectedImagePath
            )
        } else {
            Note(
                title = title.ifEmpty { "Untitled" },
                value = content,
                isPrivate = false,
                imagePath = selectedImagePath
            )
        }

        if (currentNoteId != -1L) {
            viewModel.updateNote(note)
        } else {
            viewModel.insertNote(note) {}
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
                        Toast.makeText(this@NoteActivity, "Note deleted", Toast.LENGTH_SHORT).show()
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
                    Toast.makeText(this, "Unlocked!", Toast.LENGTH_SHORT).show()
                    displayNoteContent()
                } else {
                    Toast.makeText(this, "Wrong PIN! Try again.", Toast.LENGTH_SHORT).show()
                    showUnlockDialog()
                }
            }
            .setNegativeButton("Cancel") { _, _ ->
                Toast.makeText(this, "Note not unlocked", Toast.LENGTH_SHORT).show()
                finish()
            }
            .create()

        dialog.show()
    }

    private fun displayNoteContent() {
        titleEditText.setText(currentNote.title)
        contentEditText.setText(currentNote.value)
        selectedImagePath = currentNote.imagePath
        displayImage(selectedImagePath)
    }

    // ========== OFFLINE VOICE-TO-TEXT WITH VOSK ==========

    private fun showLanguageSelection() {
        val languages = VoiceRecognitionHelper.supportedLanguages.keys.toTypedArray()

        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Select Language (Offline)")
            .setItems(languages) { _, which ->
                val languageModel = VoiceRecognitionHelper.supportedLanguages.values.toList()[which]
                startVoskVoiceInput(languageModel)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun startVoskVoiceInput(languageModel: String) {
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(android.Manifest.permission.RECORD_AUDIO),
                PERMISSION_REQUEST_CODE
            )
            return
        }

        voiceButton.text = "🎙 Loading model..."
        voiceButton.isEnabled = false

        voskService = VoskSpeechService(
            context = this,
            languageModelPath = languageModel,
            onResult = { recognizedText ->
                runOnUiThread {
                    val currentText = contentEditText.text.toString()
                    val newText = if (currentText.isEmpty()) recognizedText
                    else "$currentText\n$recognizedText"
                    contentEditText.setText(newText)
                    contentEditText.setSelection(newText.length)
                    Toast.makeText(this, "✓ Text added!", Toast.LENGTH_SHORT).show()
                    resetVoiceButton()
                }
            },
            onError = { error ->
                runOnUiThread {
                    Toast.makeText(this, "❌ $error", Toast.LENGTH_SHORT).show()
                    resetVoiceButton()
                }
            }
        )

        voskService?.initModel()

        voiceButton.postDelayed({
            voiceButton.text = "🎙 Listening..."
            voskService?.startListening()
        }, 3000)
    }

    private fun resetVoiceButton() {
        voiceButton.text = "🎙 Voice"
        voiceButton.isEnabled = true
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Permission granted! Tap voice button again", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Microphone permission required for offline voice", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // ========== NOTE LINKING FUNCTIONS ==========

    private fun showLinkToNoteDialog() {
        if (currentNoteId == -1L) {
            Toast.makeText(this, "Please save the note first", Toast.LENGTH_SHORT).show()
            return
        }

        viewModel.getAllNotesSync { allNotes ->
            val otherNotes = allNotes.filter { it.id != currentNoteId }

            if (otherNotes.isEmpty()) {
                Toast.makeText(this, "No other notes available to link", Toast.LENGTH_SHORT).show()
                return@getAllNotesSync
            }

            val noteTitles = otherNotes.map { it.title }.toTypedArray()

            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Select Note to Link")
                .setItems(noteTitles) { _, which ->
                    val selectedNote = otherNotes[which]
                    showLinkConfirmation(selectedNote)
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }

    private fun showLinkConfirmation(selectedNote: Note) {
        val currentTitle = if (::currentNote.isInitialized) currentNote.title else "this note"

        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Create Link?")
            .setMessage("Create a link from '$currentTitle' to '${selectedNote.title}'?")
            .setPositiveButton("Create Link") { _, _ ->
                createLink(selectedNote)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun createLink(targetNote: Note) {
        val link = NoteLink(
            sourceNoteId = currentNoteId,
            targetNoteId = targetNote.id,
            linkText = targetNote.title,
            position = 0
        )

        viewModel.insertLinks(listOf(link))
        Toast.makeText(this, "Link created to '${targetNote.title}'!", Toast.LENGTH_SHORT).show()
    }

    private fun showLinkedNotes() {
        if (currentNoteId == -1L) {
            Toast.makeText(this, "Please save the note first", Toast.LENGTH_SHORT).show()
            return
        }

        viewModel.getOutgoingLinks(currentNoteId) { outgoingLinks ->
            viewModel.getIncomingLinks(currentNoteId) { incomingLinks ->

                if (outgoingLinks.isEmpty() && incomingLinks.isEmpty()) {
                    Toast.makeText(this, "No linked notes", Toast.LENGTH_SHORT).show()
                    return@getIncomingLinks
                }

                viewModel.getAllNotesSync { allNotes ->
                    val linkedItems = mutableListOf<Pair<Note, String>>()

                    outgoingLinks.forEach { link ->
                        allNotes.find { it.id == link.targetNoteId }?.let { note ->
                            linkedItems.add(note to "→ ${note.title}")
                        }
                    }

                    incomingLinks.forEach { link ->
                        allNotes.find { it.id == link.sourceNoteId }?.let { note ->
                            linkedItems.add(note to "← ${note.title}")
                        }
                    }

                    if (linkedItems.isEmpty()) {
                        Toast.makeText(this, "Linked notes not found", Toast.LENGTH_SHORT).show()
                        return@getAllNotesSync
                    }

                    val displayTitles = linkedItems.map { it.second }.toTypedArray()

                    androidx.appcompat.app.AlertDialog.Builder(this)
                        .setTitle("Linked Notes")
                        .setItems(displayTitles) { _, which ->
                            val selectedItem = linkedItems[which]

                            androidx.appcompat.app.AlertDialog.Builder(this)
                                .setTitle(selectedItem.first.title)
                                .setItems(arrayOf("Open", "Delete Link")) { _, option ->
                                    when (option) {
                                        0 -> {
                                            val intent = Intent(this, NoteActivity::class.java)
                                            intent.putExtra("NOTE_ID", selectedItem.first.id)
                                            startActivity(intent)
                                        }
                                        1 -> {
                                            val linkToDelete = outgoingLinks.find {
                                                it.targetNoteId == selectedItem.first.id
                                            } ?: incomingLinks.find {
                                                it.sourceNoteId == selectedItem.first.id
                                            }

                                            linkToDelete?.let {
                                                showDeleteLinkConfirmation(it, selectedItem.first.title)
                                            }
                                        }
                                    }
                                }
                                .show()
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                }
            }
        }
    }

    private fun showDeleteLinkConfirmation(link: NoteLink, linkedNoteTitle: String) {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Delete Link?")
            .setMessage("Delete link to '$linkedNoteTitle'?")
            .setPositiveButton("Delete") { _, _ ->
                viewModel.deleteLink(link) {
                    Toast.makeText(this, "Link deleted!", Toast.LENGTH_SHORT).show()
                    showLinkedNotes()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ========== IMAGE FUNCTIONS ==========

    private fun pickImageFromGallery() {
        val intent = Intent(Intent.ACTION_PICK)
        intent.type = "image/*"
        startActivityForResult(intent, PICK_IMAGE_REQUEST)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == PICK_IMAGE_REQUEST && resultCode == RESULT_OK && data != null) {
            val imageUri = data.data
            imageUri?.let {
                selectedImagePath = saveImageToInternalStorage(it)
                displayImage(selectedImagePath)
            }
        }
    }

    private fun saveImageToInternalStorage(uri: Uri): String {
        val inputStream = contentResolver.openInputStream(uri)
        val fileName = "note_image_${System.currentTimeMillis()}.jpg"
        val file = File(filesDir, fileName)

        inputStream?.use { input ->
            file.outputStream().use { output ->
                input.copyTo(output)
            }
        }

        return fileName
    }

    private fun displayImage(imagePath: String) {
        if (imagePath.isNotEmpty()) {
            val file = File(filesDir, imagePath)
            if (file.exists()) {
                noteImage.setImageURI(Uri.fromFile(file))
                noteImage.visibility = android.view.View.VISIBLE
                removeImageButton.visibility = android.view.View.VISIBLE
            }
        }
    }

    private fun removeImage() {
        selectedImagePath = ""
        noteImage.setImageDrawable(null)
        noteImage.visibility = android.view.View.GONE
        removeImageButton.visibility = android.view.View.GONE
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }

    override fun onDestroy() {
        super.onDestroy()
        voskService?.release()
    }
}
