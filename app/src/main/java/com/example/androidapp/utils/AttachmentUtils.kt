package com.example.androidapp.utils

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.androidapp.data.PendingAttachment

// Reads the display name, size and type of a file chosen with the system picker.
fun readPendingAttachment(context: Context, uri: Uri): PendingAttachment {
    val name = getFileNameFromUri(context, uri) ?: "file"

    var size = 0L
    try {
        context.contentResolver
            .query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (index >= 0 && cursor.moveToFirst() && !cursor.isNull(index)) {
                    size = cursor.getLong(index)
                }
            }
    } catch (_: Exception) {
        // Unknown size: the Storage rules still enforce the 10 MB limit.
    }

    val mimeType = context.contentResolver.getType(uri) ?: "application/octet-stream"
    return PendingAttachment(uri.toString(), name, size, mimeType)
}
/**
 * Turns a document saved on the Documents page (a local file path or a content
 * uri) into an attachment that can be uploaded. Returns null if it's gone.
 */
fun pendingAttachmentFromSavedDocument(
    context: Context,
    displayName: String,
    storagePath: String
): PendingAttachment? {
    if (storagePath.isBlank()) return null
    if (storagePath.startsWith("content://")) {
        return try {
            readPendingAttachment(context, Uri.parse(storagePath))
                .copy(name = displayName.ifBlank { "file" })
        } catch (_: Exception) {
            null
        }
    }
    val file = java.io.File(storagePath)
    if (!file.isFile) return null
    val extension = file.extension.lowercase()
    val mimeType = android.webkit.MimeTypeMap.getSingleton()
        .getMimeTypeFromExtension(extension) ?: "application/octet-stream"
    // Keep the extension on the name so the other person's viewer can open it.
    val name = displayName.ifBlank { file.name }.let {
        if (extension.isNotEmpty() && !it.lowercase().endsWith(".$extension")) "$it.$extension" else it
    }
    return PendingAttachment(Uri.fromFile(file).toString(), name, file.length(), mimeType)
}
