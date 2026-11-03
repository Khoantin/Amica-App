package com.example.androidapp.data

import java.util.UUID

class SupabaseStorageRepository {
    private val storage = SupabaseClient.storage

    suspend fun uploadFile(uid: String, bucketName: String, fileName: String, bytes: ByteArray): Result<String> {
        return try {
            val bucket = storage.from(bucketName)
            val path = "users/$uid/${UUID.randomUUID()}_$fileName"
            bucket.upload(path, bytes) {
                upsert = true
            }
            val publicUrl = bucket.publicUrl(path)
            Result.success(publicUrl)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadDocument(uid: String, fileName: String, bytes: ByteArray): Result<String> {
        return uploadFile(uid, "documents", fileName, bytes)
    }

    suspend fun uploadImage(uid: String, fileName: String, bytes: ByteArray): Result<String> {
        // Fall back to "documents" bucket if images bucket isn't created yet
        return uploadFile(uid, "documents", fileName, bytes)
    }

    suspend fun uploadNoteContent(uid: String, noteId: Long, jsonString: String): Result<String> {
        return uploadFile(uid, "notes", "note_$noteId.json", jsonString.encodeToByteArray())
    }
}
