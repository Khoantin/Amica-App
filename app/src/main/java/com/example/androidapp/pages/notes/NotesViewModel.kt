package com.example.androidapp.pages.notes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.androidapp.utils.NoteTimestamp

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

    var notes by mutableStateOf<List<NoteEntry>>(emptyList())
        private set

    var searchQuery by mutableStateOf("")
        private set

    var draftTitle by mutableStateOf("")
        private set

    var draftContent by mutableStateOf("")
        private set

    var draftLocation by mutableStateOf("")
        private set

    var draftAttachments by mutableStateOf<List<NoteAttachment>>(emptyList())
        private set

    var editorError by mutableStateOf<String?>(null)
        private set

    var hasUnsavedChanges by mutableStateOf(false)
        private set

    private var editingId: Long? = null
    private var nextId = 1L

    // -----------------------------------------------------
    // SEARCH AND FIND
    // -----------------------------------------------------

    fun updateSearch(value: String) {
        searchQuery = value
    }

    fun findNote(id: Long): NoteEntry? {
        return notes.firstOrNull { it.id == id }
    }

    // -----------------------------------------------------
    // CREATE AND EDIT
    // -----------------------------------------------------

    fun startNewNote() {
        clearDraft()
    }

    fun startEditing(note: NoteEntry) {
        editingId = note.id
        draftTitle = note.title
        draftContent = note.content
        draftLocation = note.location
        draftAttachments = note.attachments.toList()
        editorError = null
        hasUnsavedChanges = false
    }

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
    // ATTACHMENTS
    // -----------------------------------------------------

    fun addAttachments(items: List<NoteAttachment>) {
        val updated = (draftAttachments + items).distinctBy { it.uri }
        if (updated != draftAttachments) {
            draftAttachments = updated
            markChanged()
        }
    }

    fun removeAttachment(uri: String) {
        val updated = draftAttachments.filterNot { it.uri == uri }
        if (updated != draftAttachments) {
            draftAttachments = updated
            markChanged()
        }
    }

    // -----------------------------------------------------
    // SAVE WITH TIMESTAMPS
    // -----------------------------------------------------

    fun saveDraft(): Boolean {
        if (draftTitle.isBlank() || draftContent.isBlank()) {
            editorError = "Please enter a title and note content."
            return false
        }

        val existing = editingId?.let(::findNote)

        if (editingId != null && existing == null) {
            editorError = "This note no longer exists."
            return false
        }

        val now = NoteTimestamp.now()

        val entry = NoteEntry(
            id = existing?.id ?: nextId++,
            title = draftTitle.trim(),
            content = draftContent.trim(),
            location = draftLocation.trim(),
            createdAt = NoteTimestamp.creationTime(
                existingCreatedAt = existing?.createdAt,
                currentTime = now
            ),
            updatedAt = now,
            attachments = draftAttachments.toList()
        )

        notes = (notes.filterNot { it.id == entry.id } + entry)
            .sortedByDescending { it.updatedAt }

        clearDraft()
        return true
    }

    // -----------------------------------------------------
    // DELETE NOTE (IN MEMORY UNTIL DATABASE IS INTEGRATED)
    // -----------------------------------------------------

    fun deleteNote(id: Long) {
        notes = notes.filterNot { it.id == id }
        if (editingId == id) clearDraft()
    }

    // -----------------------------------------------------
    // DISCARD AND DRAFT VALIDATION
    // -----------------------------------------------------

    fun discardDraft() {
        clearDraft()
    }

    private fun markChanged() {
        val original = editingId?.let(::findNote)
        hasUnsavedChanges =
            draftTitle != (original?.title ?: "") ||
                    draftContent != (original?.content ?: "") ||
                    draftLocation != (original?.location ?: "") ||
                    draftAttachments != (original?.attachments ?: emptyList<NoteAttachment>())

        editorError = null
    }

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
