package com.example.androidapp.pages.notes

/**
 * Reads checklist lines out of a note's text for display. It never changes the
 * text: notes keep their "[ ] " and "[x] " lines exactly as they are saved.
 */
internal object NoteChecklist {

    /** [lineIndex] is the position in content.lines(), which toggling uses. */
    data class Item(
        val lineIndex: Int,
        val text: String,
        val done: Boolean
    )

    // Same rule as ChecklistEditor and NotesViewModel.toggleNoteChecklistItem.
    private fun isItem(line: String) =
        line.startsWith("[ ] ") || isDone(line)

    private fun isDone(line: String) =
        line.startsWith("[x] ") || line.startsWith("[X] ")

    // An item with no text yet loses its trailing space when the note is saved,
    // so it is no longer an item, but its marker still shouldn't be shown.
    private fun isBareMarker(line: String) =
        line.trim() in setOf("[ ]", "[x]", "[X]")

    fun items(content: String): List<Item> =
        content.lines().mapIndexedNotNull { index, line ->
            if (isItem(line)) Item(index, line.substring(4), isDone(line)) else null
        }

    /** The note's text without its checklist lines. */
    fun body(content: String): String =
        content.lines()
            .filterNot { isItem(it) || isBareMarker(it) }
            .joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()

    /** One line for a note card: the text, or the items when there is only a checklist. */
    fun preview(content: String): String =
        body(content)
            .ifEmpty { items(content).joinToString(", ") { it.text.trim() } }
            .replace(Regex("\\s+"), " ")
            .trim()
}
