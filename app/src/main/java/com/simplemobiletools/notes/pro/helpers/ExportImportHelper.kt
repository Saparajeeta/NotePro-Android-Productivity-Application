package com.simplemobiletools.notes.pro.helpers

import android.content.Context
import android.net.Uri
import com.simplemobiletools.notes.pro.database.Note
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.*

class ExportImportHelper(private val context: Context) {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

    /**
     * Export notes to JSON string
     */
    fun exportNotesToJson(notes: List<Note>): String {
        val jsonArray = JSONArray()

        for (note in notes) {
            val jsonObject = JSONObject()
            jsonObject.put("id", note.id)
            jsonObject.put("title", note.title)
            jsonObject.put("content", note.value)
            jsonObject.put("isPrivate", note.isPrivate)
            jsonObject.put("createdDate", note.creationDate)
            jsonObject.put("lastModified", note.lastModifiedDate)

            jsonArray.put(jsonObject)
        }

        return jsonArray.toString(2) // Pretty print with 2 spaces
    }

    /**
     * Write JSON to file
     */
    fun writeJsonToFile(uri: Uri, jsonContent: String): Boolean {
        return try {
            val outputStream = context.contentResolver.openOutputStream(uri)
            val writer = BufferedWriter(OutputStreamWriter(outputStream))
            writer.write(jsonContent)
            writer.close()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /**
     * Read JSON from file
     */
    fun readJsonFromFile(uri: Uri): String? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
            val reader = BufferedReader(InputStreamReader(inputStream))
            val content = reader.readText()
            reader.close()
            content
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Parse JSON and convert to Note list
     */
    fun parseJsonToNotes(jsonContent: String): List<Note> {
        val notes = mutableListOf<Note>()

        try {
            val jsonArray = JSONArray(jsonContent)

            for (i in 0 until jsonArray.length()) {
                val jsonObject = jsonArray.getJSONObject(i)

                val note = Note(
                    id = 0, // New ID will be generated
                    title = jsonObject.optString("title", "Untitled"),
                    value = jsonObject.optString("content", ""),
                    isPrivate = jsonObject.optBoolean("isPrivate", false),
                    creationDate = jsonObject.optLong("createdDate", System.currentTimeMillis()),
                    lastModifiedDate = jsonObject.optLong("lastModified", System.currentTimeMillis())
                )
                notes.add(note)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return notes
    }

    /**
     * Generate filename with timestamp
     */
    fun generateFileName(): String {
        val timestamp = dateFormat.format(Date())
        return "notes_backup_$timestamp.json"
    }

    /**
     * Export notes to PDF format
     */
    fun exportNotesToPdf(notes: List<Note>): String {
        val pdfContent = StringBuilder()

        pdfContent.append("=====================================\n")
        pdfContent.append("     NOTES BACKUP - PDF FORMAT\n")
        pdfContent.append("=====================================\n\n")
        pdfContent.append("Generated: ${dateFormat.format(Date())}\n")
        pdfContent.append("Total Notes: ${notes.size}\n")
        pdfContent.append("=====================================\n\n")

        for ((index, note) in notes.withIndex()) {
            pdfContent.append("NOTE ${index + 1}\n")
            pdfContent.append("-----------------------------------\n")
            pdfContent.append("Title: ${note.title}\n")
            pdfContent.append("Created: ${dateFormat.format(Date(note.creationDate))}\n")
            pdfContent.append("Modified: ${dateFormat.format(Date(note.lastModifiedDate))}\n")
            if (note.isPrivate) pdfContent.append("Status: PRIVATE\n")
            pdfContent.append("\nContent:\n")
            pdfContent.append(note.value)
            pdfContent.append("\n\n")
        }

        pdfContent.append("=====================================\n")
        pdfContent.append("End of Notes Backup\n")
        pdfContent.append("=====================================\n")

        return pdfContent.toString()
    }

    /**
     * Generate PDF filename with timestamp
     */
    fun generatePdfFileName(): String {
        val timestamp = dateFormat.format(Date())
        return "notes_backup_$timestamp.txt"
    }
}
