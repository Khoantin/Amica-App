package com.example.androidapp.data

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.util.AtomicFile
import android.util.Log
import com.example.androidapp.pages.emergency.LocalTimer
import com.example.androidapp.pages.emergency.ServerClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * This phone's check-in timer: encrypted, and never backed up. A copy restored
 * to a second phone could text everyone twice.
 */
object CheckInTimerStore {
    private const val FILE = "forecast_state"
    private const val AAD = "check-in-timer"

    private val state = MutableStateFlow<LocalTimer?>(null)
    private var loaded = false

    val timer: StateFlow<LocalTimer?> = state.asStateFlow()

    private fun file(context: Context) = AtomicFile(File(context.applicationContext.noBackupFilesDir, FILE))

    @Synchronized
    fun load(context: Context): LocalTimer? {
        if (!loaded) {
            state.value = read(context)
            loaded = true
        }
        return state.value
    }

    /** False when it couldn't be stored; it's then kept until the app's process ends. */
    @Synchronized
    fun save(context: Context, timer: LocalTimer): Boolean {
        loaded = true
        state.value = timer
        val file = file(context)
        return try {
            val bytes = EmergencyPendingLocationCipher.encryptBytes(AAD, toJson(timer).toString()).toByteArray(Charsets.UTF_8)
            val stream = file.startWrite()
            try {
                stream.write(bytes)
                file.finishWrite(stream)
            } catch (e: Exception) {
                file.failWrite(stream)
                throw e
            }
            true
        } catch (_: Exception) {
            Log.w("CheckInTimerStore", "Couldn't save the state.")
            false
        }
    }

    /** Applies [change] to the timer [timerId]; ignored if another one replaced it. */
    @Synchronized
    fun update(context: Context, timerId: String, change: (LocalTimer) -> LocalTimer): LocalTimer? {
        val current = load(context)?.takeIf { it.timerId == timerId } ?: return null
        return change(current).also { if (it != current) save(context, it) }
    }

    /**
     * True exactly once per timer, recorded on disk before the first text so a
     * restart can't send them again.
     */
    @Synchronized
    fun claimTexts(context: Context, timerId: String, sending: Boolean): Boolean {
        val current = load(context)?.takeIf { it.timerId == timerId } ?: return false
        if (current.textsDone || current.checkedIn) return false
        // If the save fails the claim still holds until the app restarts; the alert matters more.
        save(context, current.copy(textsDone = true, textsStarted = sending))
        return true
    }

    @Synchronized
    fun clear(context: Context) {
        file(context).delete()
        loaded = true
        state.value = null
    }

    @Synchronized
    fun clear(context: Context, timerId: String) {
        if (load(context)?.timerId == timerId) clear(context)
    }

    fun clockAt(context: Context, serverMillis: Long) =
        ServerClock(serverMillis, SystemClock.elapsedRealtime(), System.currentTimeMillis(), bootCount(context))

    /** The server's time now, as well as this phone can tell. */
    fun now(context: Context, timer: LocalTimer): Long =
        timer.clock.now(SystemClock.elapsedRealtime(), System.currentTimeMillis(), bootCount(context))

    /** See [ServerClock.agrees]. */
    fun clocksAgree(context: Context, timer: LocalTimer): Boolean =
        timer.clock.agrees(SystemClock.elapsedRealtime(), System.currentTimeMillis(), bootCount(context))

    private fun bootCount(context: Context): Int =
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)

    private fun read(context: Context): LocalTimer? = try {
        val file = file(context)
        if (!file.baseFile.exists()) null
        else fromJson(JSONObject(EmergencyPendingLocationCipher.decryptBytes(AAD, String(file.readFully(), Charsets.UTF_8))))
    } catch (_: Exception) {
        null
    }

    private fun toJson(timer: LocalTimer) = JSONObject().apply {
        put("uid", timer.uid)
        put("timerId", timer.timerId)
        put("clock", JSONArray(listOf(timer.clock.serverMillis, timer.clock.elapsedMillis, timer.clock.wallMillis,
            timer.clock.bootCount.toLong())))
        put("endsAt", timer.endsAtMillis)
        put("state", timer.state)
        timer.eventId?.let { put("eventId", it) }
        put("note", timer.note)
        timer.location?.let { put("location", JSONObject(it.toMap())) }
        put("recipients", JSONArray(timer.recipients.map {
            JSONObject().put("id", it.contactId).put("name", it.name).put("phone", it.phone)
        }))
        put("message", timer.message)
        put("ownsTexts", timer.ownsTexts)
        put("checkedIn", timer.checkedIn)
        put("cancelIfFired", timer.cancelIfFired)
        put("remindersShown", timer.remindersShown)
        put("textsDone", timer.textsDone)
        put("textsStarted", timer.textsStarted)
        put("adopted", timer.adopted)
        put("duress", timer.duress)
    }

    private fun fromJson(json: JSONObject): LocalTimer {
        val clock = json.getJSONArray("clock")
        val people = json.getJSONArray("recipients")
        return LocalTimer(
            uid = json.getString("uid"),
            timerId = json.getString("timerId"),
            clock = ServerClock(clock.getLong(0), clock.getLong(1), clock.getLong(2), clock.getInt(3)),
            endsAtMillis = json.getLong("endsAt"),
            state = json.getString("state"),
            eventId = if (json.has("eventId")) json.getString("eventId") else null,
            note = json.getString("note"),
            location = json.optJSONObject("location")?.let { saved ->
                EmergencyLocationSnapshot.fromMap(mapOf(
                    "latitude" to saved.getDouble("latitude"), "longitude" to saved.getDouble("longitude"),
                    "accuracyMeters" to saved.getDouble("accuracyMeters"), "capturedAtMillis" to saved.getLong("capturedAtMillis")))
            },
            recipients = List(people.length()) { i ->
                people.getJSONObject(i).let { SmsRecipient(it.getString("id"), it.getString("name"), it.getString("phone")) }
            },
            message = json.getString("message"),
            ownsTexts = json.getBoolean("ownsTexts"),
            checkedIn = json.getBoolean("checkedIn"),
            cancelIfFired = json.getBoolean("cancelIfFired"),
            remindersShown = json.getInt("remindersShown"),
            textsDone = json.getBoolean("textsDone"),
            textsStarted = json.getBoolean("textsStarted"),
            adopted = json.getBoolean("adopted"),
            duress = json.optBoolean("duress", false)
        )
    }
}
