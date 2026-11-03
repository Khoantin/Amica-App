package com.example.androidapp.pages.documents

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.androidapp.data.AuthRepository
import com.example.androidapp.data.SupabaseStorageRepository
import com.example.androidapp.repository.SettingsRepository
import com.example.androidapp.repository.UserDocument
import com.example.androidapp.utils.NoteTimestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class DocumentsViewModel(
    private val settingsRepository: SettingsRepository = SettingsRepository(),
    private val storageRepository: SupabaseStorageRepository = SupabaseStorageRepository(),
    private val authRepository: AuthRepository = AuthRepository()
) : ViewModel() {

    var documents by mutableStateOf<List<UserDocument>>(emptyList())
        private set

    var isUploading by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    var successMessage by mutableStateOf<String?>(null)
        private set

    fun loadDocuments(context: Context) {
        val repo = SettingsRepository(context)
        documents = repo.getUploadedDocuments()
    }

    fun uploadDocument(
        context: Context,
        uri: Uri,
        documentType: String
    ) {
        if (isUploading) return
        isUploading = true
        errorMessage = null
        successMessage = null

        viewModelScope.launch {
            try {
                val uid = authRepository.currentUser?.uid ?: "anonymous"

                // 1. Get file display name
                val name = getFileName(context, uri) ?: "Document_${System.currentTimeMillis()}"

                // 2. Copy to internal filesDir for permanent local access
                val destFile = File(context.filesDir, "doc_${System.currentTimeMillis()}_$name")
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        destFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                    if (destFile.exists()) destFile.readBytes() else null
                }

                if (bytes == null) {
                    isUploading = false
                    errorMessage = "Could not read document bytes."
                    return@launch
                }

                // 3. Upload to Supabase Storage
                val uploadResult = storageRepository.uploadDocument(uid, name, bytes)
                val onlineUrl = uploadResult.getOrNull()

                // 4. Save metadata to SettingsRepository
                val userDoc = UserDocument(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    type = documentType,
                    storagePath = destFile.absolutePath,
                    onlineUrl = onlineUrl,
                    uploadedAt = NoteTimestamp.now(),
                    sharedWithSupport = false
                )

                val repo = SettingsRepository(context)
                repo.addUploadedDocument(userDoc)
                documents = repo.getUploadedDocuments()

                isUploading = false
                successMessage = "Document \"$name\" uploaded successfully!"
            } catch (e: Exception) {
                isUploading = false
                errorMessage = "Upload failed: ${e.localizedMessage}"
            }
        }
    }

    fun toggleShareWithSupport(context: Context, docId: String) {
        val repo = SettingsRepository(context)
        val updatedList = documents.map { doc ->
            if (doc.id == docId) {
                doc.copy(sharedWithSupport = !doc.sharedWithSupport)
            } else {
                doc
            }
        }
        repo.setUploadedDocuments(updatedList)
        documents = updatedList
    }

    fun deleteDocument(context: Context, docId: String) {
        val repo = SettingsRepository(context)
        val docToDelete = documents.find { it.id == docId }
        docToDelete?.storagePath?.let { path ->
            try {
                File(path).delete()
            } catch (_: Exception) {}
        }
        val updatedList = documents.filterNot { it.id == docId }
        repo.setUploadedDocuments(updatedList)
        documents = updatedList
    }

    private fun getFileName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
