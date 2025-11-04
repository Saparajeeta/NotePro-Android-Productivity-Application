package com.simplemobiletools.notes.pro.helpers

import com.simplemobiletools.notes.pro.database.Note
import com.simplemobiletools.notes.pro.database.NoteLink

class NoteLinkDetector {

    // Regex pattern for wiki-style links [[Note Title]]
    private val wikiLinkRegex = """\[\[([^\]]+)\]\]""".toRegex()

    /**
     * Detect links in note content
     * @param currentNote The note to analyze
     * @param allNotes List of all notes to search for potential links
     * @return List of detected links
     */
    fun detectLinks(currentNote: Note, allNotes: List<Note>): List<NoteLink> {
        val links = mutableListOf<NoteLink>()
        val content = currentNote.value

        if (content.isEmpty() || currentNote.id == 0L) {
            return links
        }

        // First, detect wiki-style links [[Note Title]]
        wikiLinkRegex.findAll(content).forEach { match ->
            val linkedTitle = match.groupValues[1].trim()
            val targetNote = allNotes.find {
                it.title.equals(linkedTitle, ignoreCase = true) && it.id != currentNote.id
            }

            if (targetNote != null) {
                links.add(
                    NoteLink(
                        sourceNoteId = currentNote.id,
                        targetNoteId = targetNote.id,
                        linkText = linkedTitle,
                        position = match.range.first
                    )
                )
            }
        }

        // Second, detect exact title mentions in plain text
        allNotes.filter { it.id != currentNote.id && it.title.isNotEmpty() }.forEach { otherNote ->
            // Escape special regex characters in the title
            val escapedTitle = Regex.escape(otherNote.title)
            val titlePattern = "\\b$escapedTitle\\b".toRegex(RegexOption.IGNORE_CASE)

            titlePattern.findAll(content).forEach { match ->
                // Avoid duplicating wiki-style links
                if (!isInsideWikiLink(content, match.range.first)) {
                    links.add(
                        NoteLink(
                            sourceNoteId = currentNote.id,
                            targetNoteId = otherNote.id,
                            linkText = match.value,
                            position = match.range.first
                        )
                    )
                }
            }
        }

        return links
    }

    /**
     * Check if a position is inside [[...]] brackets
     */
    private fun isInsideWikiLink(content: String, position: Int): Boolean {
        val beforePosition = content.substring(0, position)
        val lastOpenBracket = beforePosition.lastIndexOf("[[")
        val lastCloseBracket = beforePosition.lastIndexOf("]]")
        return lastOpenBracket > lastCloseBracket
    }
}
