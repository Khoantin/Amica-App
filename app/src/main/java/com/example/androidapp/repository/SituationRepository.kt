package com.example.androidapp.repository

import android.content.Context
import android.util.AtomicFile
import com.example.androidapp.data.EmergencyPendingLocationCipher
import com.example.androidapp.pages.resources.SituationLogic
import com.example.androidapp.pages.resources.SituationNeed
import org.json.JSONArray
import java.io.File
import java.io.FileNotFoundException

/**
 * The "What would help most right now?" answers. Only on this phone:
 * encrypted with the Keystore key, excluded from backup, never sent to Firebase.
 */
class SituationRepository(context: Context) {
    private val file = AtomicFile(File(context.applicationContext.noBackupFilesDir, "situation.enc"))

    /** Empty when nothing was saved, or the file can't be read (it is then deleted). */
    fun load(): Set<SituationNeed> = try {
        val plain = EmergencyPendingLocationCipher.decryptBytes(AAD, file.readFully().toString(Charsets.UTF_8))
        val names = JSONArray(plain)
        SituationLogic.decode(List(names.length()) { names.getString(it) })
    } catch (_: FileNotFoundException) {
        emptySet()
    } catch (_: Exception) {
        clear()
        emptySet()
    }

    /** Saving no answers removes the file. */
    fun save(chips: Set<SituationNeed>) {
        if (chips.isEmpty()) return clear()
        val encrypted = EmergencyPendingLocationCipher.encryptBytes(AAD, JSONArray(SituationLogic.encode(chips)).toString())
        val stream = file.startWrite()
        try {
            stream.write(encrypted.toByteArray(Charsets.UTF_8))
            file.finishWrite(stream)
        } catch (error: Exception) {
            file.failWrite(stream)
            throw error
        }
    }

    fun clear() = file.delete()

    private companion object {
        const val AAD = "situation"
    }
}
