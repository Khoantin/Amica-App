
package com.example.androidapp.pages.notes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

// ---------------------------------------------------------
// DATA MODELS
// ---------------------------------------------------------

data class NoteAttachment(
    val uri: String,
    val name: String
)

data class NoteEntry(
    val id: Long,
    val title: String,
    val content: String,
    val location: String,
    val createdAt: Long,
    val updatedAt: Long,
    val attachments: List<NoteAttachment>
)

// ---------------------------------------------------------
// NOTES VIEWMODEL
// ---------------------------------------------------------

// UI state only. Database storage can be connected later.

class NotesViewModel : ViewModel() {

    // List of saved notes
    var notes by mutableStateOf<List<NoteEntry>>(emptyList())
        private set

    // Search query
    var searchQuery by mutableStateOf("")
        private set

    // Draft fields
    var draftTitle by mutableStateOf("")
        private set

    var draftContent by mutableStateOf("")
        private set

    var draftLocation by mutableStateOf("")
        private set

    var draftAttachments by mutableStateOf<List<NoteAttachment>>(
        emptyList()
    )
        private set

    // Validation and unsaved changes
    var editorError by mutableStateOf<String?>(null)
        private set

    var hasUnsavedChanges by mutableStateOf(false)
        private set

    // Tracks note currently being edited
    private var editingId: Long? = null

    // Generates unique IDs during the current ViewModel lifetime
    private var nextId = 1L

    // -----------------------------------------------------
    // SEARCH NOTES
    // -----------------------------------------------------

    fun updateSearch(value: String) {
        searchQuery = value
    }

    // -----------------------------------------------------
    // FIND NOTE BY ID
    // -----------------------------------------------------

    fun findNote(id: Long): NoteEntry? {
        return notes.firstOrNull { it.id == id }
    }

    // -----------------------------------------------------
    // CREATE NEW NOTE
    // -----------------------------------------------------

    fun startNewNote() {
        clearDraft()
    }

    // -----------------------------------------------------
    // EDIT EXISTING NOTE
    // -----------------------------------------------------

    fun startEditing(note: NoteEntry) {
        editingId = note.id

        draftTitle = note.title
        draftContent = note.content
        draftLocation = note.location
        draftAttachments = note.attachments.toList()

        editorError = null
        hasUnsavedChanges = false
    }

    // -----------------------------------------------------
    // UPDATE DRAFT FIELDS
    // -----------------------------------------------------

    fun updateTitle(value: String) {
        draftTitle = value
        markChanged()
    }

    fun updateContent(value: String) {
        draftContent = value
        markChanged()
    }

    fun updateLocation(value: String) {
        draftLocation = value
        markChanged()
    }

    // -----------------------------------------------------
    // ADD ATTACHMENTS TO NOTE
    // -----------------------------------------------------

    fun addAttachments(items: List<NoteAttachment>) {

        val updated = (draftAttachments + items)
            .distinctBy { it.uri }

        if (updated != draftAttachments) {
            draftAttachments = updated
            markChanged()
        }
    }

    // -----------------------------------------------------
    // REMOVE ATTACHMENT FROM NOTE
    // -----------------------------------------------------

    fun removeAttachment(uri: String) {

        val updated = draftAttachments.filterNot {
            it.uri == uri
        }

        if (updated != draftAttachments) {
            draftAttachments = updated
            markChanged()
        }
    }

    // -----------------------------------------------------
    // SAVE NEW OR EXISTING NOTE
    // -----------------------------------------------------

    fun saveDraft(): Boolean {

        // Validate required fields
        if (draftTitle.isBlank() || draftContent.isBlank()) {
            editorError = "Please enter a title and note content."
            return false
        }

        // Retrieve existing note if editing
        val existing = editingId?.let(::findNote)

        // Prevent editing a note that no longer exists
        if (editingId != null && existing == null) {
            editorError = "This note no longer exists."
            return false
        }

        val now = System.currentTimeMillis()

        // Create updated note object
        val entry = NoteEntry(
            id = existing?.id ?: nextId++,
            title = draftTitle.trim(),
            content = draftContent.trim(),
            location = draftLocation.trim(),
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            attachments = draftAttachments.toList()
        )

        // Add or replace note, newest first
        notes = (
                notes.filterNot { it.id == entry.id } + entry
                ).sortedByDescending { it.updatedAt }

        clearDraft()

        return true
    }

    // -----------------------------------------------------
    // DISCARD UNSAVED CHANGES
    // -----------------------------------------------------

    fun discardDraft() {
        clearDraft()
    }

    // -----------------------------------------------------
    // CHECK IF DRAFT HAS UNSAVED CHANGES
    // -----------------------------------------------------

    private fun markChanged() {

        val original = editingId?.let(::findNote)

        hasUnsavedChanges =
            draftTitle != (original?.title ?: "") ||
                    draftContent != (original?.content ?: "") ||
                    draftLocation != (original?.location ?: "") ||
                    draftAttachments != (
                    original?.attachments ?: emptyList<NoteAttachment>()
                    )

        // Clear previous validation error after editing
        editorError = null
    }

    // -----------------------------------------------------
    // CLEAR DRAFT STATE
    // -----------------------------------------------------

    private fun clearDraft() {
        editingId = null

        draftTitle = ""
        draftContent = ""
        draftLocation = ""
        draftAttachments = emptyList()

        editorError = null
        hasUnsavedChanges = false
    }
}
