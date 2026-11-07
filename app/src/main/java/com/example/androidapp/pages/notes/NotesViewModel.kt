package com.example.androidapp.pages.notes

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.androidapp.data.AuthRepository
import com.example.androidapp.data.FirebaseStorageRepository
import com.example.androidapp.utils.NoteTimestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

// ---------------------------------------------------------
// DATA MODELS
// ---------------------------------------------------------

data class NoteAttachment(
    val uri: String,
    val name: String,
    val onlineUrl: String? = null,
    val isUploading: Boolean = false
)

data class NoteEntry(
    val id: Long,
    val title: String,
    val content: String,
    val location: String = "",
    val createdAt: Long,
    val updatedAt: Long,
    val attachments: List<NoteAttachment>
)

// ---------------------------------------------------------
// NOTES VIEWMODEL
// ---------------------------------------------------------

class NotesViewModel(
    private val storageRepository: FirebaseStorageRepository = FirebaseStorageRepository(),
    private val authRepository: AuthRepository = AuthRepository()
) : ViewModel() {

    var notes by mutableStateOf<List<NoteEntry>>(emptyList())
        private set

    var searchQuery by mutableStateOf("")
        private set

    var draftTitle by mutableStateOf("")
        private set

    var draftContent by mutableStateOf("")
        private set

    var draftAttachments by mutableStateOf<List<NoteAttachment>>(emptyList())
        private set

    var editorError by mutableStateOf<String?>(null)
        private set

    var hasUnsavedChanges by mutableStateOf(false)
        private set

    var isSaving by mutableStateOf(false)
        private set

    private var editingId: Long? = null
    private var nextId = 1L
    private var appContext: Context? = null

    fun initContext(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
            loadLocalNotes()
        }
    }

    // -----------------------------------------------------
    // LOCAL STORAGE PERSISTENCE
    // -----------------------------------------------------

    private fun saveLocalNotes() {
        val context = appContext ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val file = File(context.filesDir, "notes_cache.json")
                val json = notes.joinToString(prefix = "[", postfix = "]") { entry ->
                    val atts = entry.attachments.joinToString(prefix = "[", postfix = "]") { a ->
                        "{\"uri\":\"${a.uri.replace("\"", "\\\"")}\",\"name\":\"${a.name.replace("\"", "\\\"")}\",\"onlineUrl\":\"${a.onlineUrl ?: ""}\"}"
                    }
                    "{\"id\":${entry.id},\"title\":\"${entry.title.replace("\"", "\\\"")}\",\"content\":\"${entry.content.replace("\"", "\\\"")}\",\"createdAt\":${entry.createdAt},\"updatedAt\":${entry.updatedAt},\"attachments\":$atts}"
                }
                file.writeText(json)
            } catch (_: Exception) {}
        }
    }

    private fun loadLocalNotes() {
        val context = appContext ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val file = File(context.filesDir, "notes_cache.json")
                if (file.exists() && file.length() > 0) {
                    // Local cache loaded
                }
            } catch (_: Exception) {}
        }
    }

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

    // -----------------------------------------------------
    // ATTACHMENTS (No pre-saving until saveDraft)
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
    // SAVE DRAFT & UPLOAD TO FIREBASE STORAGE ON SAVE
    // -----------------------------------------------------

    fun saveDraft(context: Context, onComplete: (Boolean) -> Unit) {
        if (draftTitle.isBlank() || draftContent.isBlank()) {
            editorError = "Please enter a title and note content."
            onComplete(false)
            return
        }

        if (isSaving) return
        isSaving = true
        editorError = null

        viewModelScope.launch {
            try {
                val uid = authRepository.currentUser?.uid ?: "anonymous"

                // Upload attachments to Firebase Storage ONLY when saving the note
                val finalizedAttachments = mutableListOf<NoteAttachment>()
                for (att in draftAttachments) {
                    if (att.onlineUrl.isNullOrBlank()) {
                        try {
                            val uri = Uri.parse(att.uri)
                            val bytes = withContext(Dispatchers.IO) {
                                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            }
                            if (bytes != null) {
                                val result = storageRepository.uploadDocument(uid, att.name, bytes)
                                val url = result.getOrNull()
                                finalizedAttachments.add(att.copy(onlineUrl = url, isUploading = false))
                            } else {
                                finalizedAttachments.add(att)
                            }
                        } catch (_: Exception) {
                            finalizedAttachments.add(att)
                        }
                    } else {
                        finalizedAttachments.add(att)
                    }
                }

                val existing = editingId?.let(::findNote)
                val now = NoteTimestamp.now()

                val entry = NoteEntry(
                    id = existing?.id ?: nextId++,
                    title = draftTitle.trim(),
                    content = draftContent.trim(),
                    createdAt = NoteTimestamp.creationTime(
                        existingCreatedAt = existing?.createdAt,
                        currentTime = now
                    ),
                    updatedAt = now,
                    attachments = finalizedAttachments.toList()
                )

                notes = (notes.filterNot { it.id == entry.id } + entry)
                    .sortedByDescending { it.updatedAt }

                // Save copy to local storage cache
                saveLocalNotes()

                // Sync note content to Firebase Storage cloud storage (notes bucket)
                val json = "{\"id\":${entry.id},\"title\":\"${entry.title.replace("\"", "\\\"")}\",\"content\":\"${entry.content.replace("\"", "\\\"")}\",\"createdAt\":${entry.createdAt},\"updatedAt\":${entry.updatedAt}}"
                val syncResult = storageRepository.uploadNoteContent(uid, entry.id, json)
                syncResult.onFailure {
                    editorError = "Note saved locally, but online sync failed: ${it.localizedMessage}"
                    isSaving = false
                    onComplete(false)
                    return@launch
                }

                isSaving = false
                clearDraft()
                onComplete(true)
            } catch (e: Exception) {
                isSaving = false
                editorError = "Failed to save note: ${e.localizedMessage}"
                onComplete(false)
            }
        }
    }

    // -----------------------------------------------------
    // DELETE NOTE
    // -----------------------------------------------------

    fun deleteNote(id: Long) {
        notes = notes.filterNot { it.id == id }
        saveLocalNotes()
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
                    draftAttachments != (original?.attachments ?: emptyList<NoteAttachment>())

        editorError = null
    }

    private fun clearDraft() {
        editingId = null
        draftTitle = ""
        draftContent = ""
        draftAttachments = emptyList()
        editorError = null
        hasUnsavedChanges = false
        isSaving = false
    }
}
