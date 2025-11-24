package com.simplemobiletools.notes.pro.activities

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.simplemobiletools.notes.pro.R
import com.simplemobiletools.notes.pro.adapters.NotesAdapter
import com.simplemobiletools.notes.pro.database.Note
import com.simplemobiletools.notes.pro.databinding.ActivityMainBinding
import com.simplemobiletools.notes.pro.viewmodels.NoteViewModel
import com.simplemobiletools.notes.pro.helpers.ThemeManager
import android.widget.RadioGroup
import com.simplemobiletools.notes.pro.helpers.ExportImportHelper



class MainActivity : AppCompatActivity() {

    private lateinit var themeManager: ThemeManager
    private lateinit var binding: ActivityMainBinding
    private lateinit var viewModel: NoteViewModel
    private lateinit var adapter: NotesAdapter
    private var isGridView = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // Initialize theme manager FIRST
        themeManager = ThemeManager(this)

        // Apply theme BEFORE super.onCreate() - this is the key fix!
        themeManager.applyTheme(themeManager.getThemeMode())

        // NOW call super.onCreate()
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupRecyclerView()
        setupViewModel()
        setupFAB()
    }


    private fun setupToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = "Simple Notes"
    }

    private fun setupRecyclerView() {
        adapter = NotesAdapter(
            onNoteClick = { note ->
                openNoteActivity(note.id)
            },
            onNoteLongClick = { note ->
                showDeleteDialog(note)
            }
        )

        binding.notesRecyclerView.layoutManager = LinearLayoutManager(this)
        binding.notesRecyclerView.adapter = adapter
    }

    private fun setupViewModel() {
        viewModel = ViewModelProvider(this)[NoteViewModel::class.java]

        viewModel.allNotes.observe(this) { notes ->
            adapter.submitList(notes)

            if (notes.isEmpty()) {
                binding.emptyView.visibility = android.view.View.VISIBLE
                binding.notesRecyclerView.visibility = android.view.View.GONE
            } else {
                binding.emptyView.visibility = android.view.View.GONE
                binding.notesRecyclerView.visibility = android.view.View.VISIBLE
            }
        }
    }

    private fun setupFAB() {
        binding.fab.setOnClickListener {
            openNoteActivity()
        }
    }

    private fun openNoteActivity(noteId: Long = -1L) {
        val intent = Intent(this, NoteActivity::class.java)
        if (noteId != -1L) {
            intent.putExtra("NOTE_ID", noteId)
        }
        startActivity(intent)
    }

    private fun showDeleteDialog(note: Note) {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Delete Note")
            .setMessage("Are you sure you want to delete '${note.title}'?")
            .setPositiveButton("Delete") { _, _ ->
                viewModel.deleteNote(note)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)

        val searchItem = menu.findItem(R.id.action_search)
        val searchView = searchItem.actionView as SearchView

        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                return false
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                if (newText.isNullOrEmpty()) {
                    viewModel.allNotes.observe(this@MainActivity) { notes ->
                        adapter.submitList(notes)
                    }
                } else {
                    viewModel.searchNotes(newText).observe(this@MainActivity) { notes ->
                        adapter.submitList(notes)
                    }
                }
                return true
            }
        })

        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_theme -> {
                showThemeDialog()
                true
            }
            R.id.action_export -> {
                exportNotes()
                true
            }
            R.id.action_import -> {
                importNotes()
                true
            }
            R.id.action_export_pdf -> {
                exportNotesPdf()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showThemeDialog() {
        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Select Theme")
            .setView(R.layout.theme_settings_dialog)
            .setPositiveButton("Apply") { dialogInterface, _ ->
                val dialog = dialogInterface as androidx.appcompat.app.AlertDialog
                val radioGroup = dialog.findViewById<RadioGroup>(R.id.themeRadioGroup)

                val selectedId = radioGroup?.checkedRadioButtonId
                val theme = when (selectedId) {
                    R.id.lightTheme -> ThemeManager.LIGHT_MODE
                    R.id.darkTheme -> ThemeManager.DARK_MODE
                    R.id.systemTheme -> ThemeManager.SYSTEM_MODE
                    else -> ThemeManager.SYSTEM_MODE
                }

                themeManager.setThemeMode(theme)
                recreate()
            }
            .setNegativeButton("Cancel", null)
            .create()

        dialog.show()

        // Pre-select current theme
        val radioGroup = dialog.findViewById<RadioGroup>(R.id.themeRadioGroup)
        when (themeManager.getThemeMode()) {
            ThemeManager.LIGHT_MODE -> radioGroup?.check(R.id.lightTheme)
            ThemeManager.DARK_MODE -> radioGroup?.check(R.id.darkTheme)
            ThemeManager.SYSTEM_MODE -> radioGroup?.check(R.id.systemTheme)
        }
    }

    private fun exportNotes() {
        val helper = ExportImportHelper(this)
        val allNotes = adapter.currentList

        if (allNotes.isEmpty()) {
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Export Notes")
                .setMessage("No notes to export!")
                .setPositiveButton("OK", null)
                .show()
            return
        }

        val jsonContent = helper.exportNotesToJson(allNotes)
        val fileName = helper.generateFileName()

        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Export Notes")
            .setMessage("Notes exported as:\n$fileName\n\nJSON content ready to save!")
            .setPositiveButton("Copy to Clipboard") { _, _ ->
                val clipboard = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                val clip = android.content.ClipData.newPlainText("Notes Backup", jsonContent)
                clipboard.setPrimaryClip(clip)
                android.widget.Toast.makeText(this, "Copied to clipboard!", android.widget.Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun importNotes() {
        android.widget.Toast.makeText(this, "Import functionality - paste JSON and we'll import notes", android.widget.Toast.LENGTH_SHORT).show()

        val helper = ExportImportHelper(this)
        val input = android.widget.EditText(this)
        input.hint = "Paste JSON backup here"
        input.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE

        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Import Notes")
            .setMessage("Paste your JSON backup:")
            .setView(input)
            .setPositiveButton("Import") { _, _ ->
                val jsonContent = input.text.toString().trim()
                if (jsonContent.isEmpty()) {
                    android.widget.Toast.makeText(this, "Please paste JSON content", android.widget.Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                try {
                    val importedNotes = helper.parseJsonToNotes(jsonContent)
                    if (importedNotes.isEmpty()) {
                        android.widget.Toast.makeText(this, "No valid notes found in JSON", android.widget.Toast.LENGTH_SHORT).show()
                        return@setPositiveButton
                    }

                    // Insert imported notes
                    for (note in importedNotes) {
                        viewModel.insertNote(note) { }
                    }

                    android.widget.Toast.makeText(this, "Imported ${importedNotes.size} notes!", android.widget.Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    android.widget.Toast.makeText(this, "Error parsing JSON: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun exportNotesPdf() {
        val helper = ExportImportHelper(this)
        val allNotes = adapter.currentList

        if (allNotes.isEmpty()) {
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Export Notes")
                .setMessage("No notes to export!")
                .setPositiveButton("OK", null)
                .show()
            return
        }

        val pdfContent = helper.exportNotesToPdf(allNotes)
        val fileName = helper.generatePdfFileName()

        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Export as PDF/TXT")
            .setMessage("Notes exported as:\n$fileName\n\nContent ready to copy!")
            .setPositiveButton("Copy to Clipboard") { _, _ ->
                val clipboard = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                val clip = android.content.ClipData.newPlainText("Notes PDF", pdfContent)
                clipboard.setPrimaryClip(clip)
                android.widget.Toast.makeText(this, "Copied to clipboard! Paste in any document.", android.widget.Toast.LENGTH_LONG).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
