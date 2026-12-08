package com.example.androidapp.data

import com.example.androidapp.pages.emergency.CheckInTimerLogic
import com.example.androidapp.pages.emergency.ServerTimer
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.tasks.await

/** A function's answer: the timer, and the server's time when it answered. */
data class TimerReply(val timer: ServerTimer, val serverNowMillis: Long)

/** The timer's alert, as far as its owner's phone needs it. */
data class TimerAlert(val status: String, val contactIds: List<String>, val emailContactIds: List<String> = emptyList())

/** The check-in timer on the server. Changed only through Cloud Functions. */
class CheckInTimerRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance("us-central1")
) {
    suspend fun start(
        uid: String, timerId: String, durationMinutes: Int, note: String, location: EmergencyLocationSnapshot?
    ): TimerReply = call(uid, "startCheckInTimer", buildMap {
        put("timerId", timerId)
        put("durationMinutes", durationMinutes)
        if (note.isNotBlank()) put("note", note.trim())
        location?.let { put("location", it.toMap()) }
    })

    /** [duress]: fire the alert now instead of ending the timer. */
    suspend fun checkIn(uid: String, timerId: String, duress: Boolean = false): TimerReply =
        call(uid, "confirmCheckIn", if (duress) mapOf("timerId" to timerId, "duress" to true) else mapOf("timerId" to timerId))

    suspend fun extend(uid: String, timerId: String, expectedEndsAtMillis: Long, addMinutes: Int): TimerReply =
        call(uid, "extendCheckInTimer", mapOf(
            "timerId" to timerId, "expectedEndsAtMillis" to expectedEndsAtMillis, "addMinutes" to addMinutes))

    /** From the server, never the cache. Null when there's no timer. */
    suspend fun read(uid: String): ServerTimer? {
        val snapshot = db.collection("checkInTimers").document(uid).get(Source.SERVER).await()
        if (!snapshot.exists()) return null
        return ServerTimer(
            timerId = checkNotNull(snapshot.getString("timerId")),
            state = checkNotNull(snapshot.getString("state")),
            endsAtMillis = checkNotNull(snapshot.getTimestamp("endsAt")).toDate().time,
            eventId = snapshot.getString("eventId")
        )
    }

    /** Drops a connection that may be dead without Firestore knowing, for example after the phone was frozen. */
    fun reconnect() {
        db.disableNetwork()
        // Queued behind it, so the network always comes back on.
        db.enableNetwork()
    }

    /** From the server, never the cache. */
    suspend fun readAlert(eventId: String): TimerAlert {
        val snapshot = db.collection("emergencyEvents").document(eventId).get(Source.SERVER).await()
        return TimerAlert(
            status = checkNotNull(snapshot.getString("status")),
            contactIds = (snapshot.get("selectedContactIds") as? List<*>).orEmpty().filterIsInstance<String>(),
            emailContactIds = (snapshot.get("emailContactIds") as? List<*>).orEmpty().filterIsInstance<String>()
        )
    }

    private suspend fun call(uid: String, name: String, data: Map<String, Any>): TimerReply {
        check(auth.currentUser?.uid == uid) { "Please sign in again." }
        val reply = functions.getHttpsCallable(name).call(data).await().data as? Map<*, *> ?: error("Invalid response.")
        check(auth.currentUser?.uid == uid) { "Your account changed." }
        return TimerReply(
            timer = ServerTimer(
                timerId = reply["timerId"] as? String ?: error("Missing timer."),
                state = reply["state"] as? String ?: error("Missing state."),
                endsAtMillis = (reply["endsAtMillis"] as? Number)?.toLong() ?: error("Missing end."),
                eventId = reply["eventId"] as? String
            ),
            serverNowMillis = (reply["serverNowMillis"] as? Number)?.toLong() ?: error("Missing time.")
        )
    }
}

/** The server doesn't have this timer any more. */
fun Throwable.isTimerGone(): Boolean =
    this is FirebaseFunctionsException && code == FirebaseFunctionsException.Code.NOT_FOUND &&
            message != "NOT_FOUND" // An undeployed function; the timer may well be running.

fun Throwable.toCheckInMessage(): String {
    val fallback = "Could not reach the server. Check your connection and try again."
    if (this !is FirebaseFunctionsException) return fallback
    val reason = (details as? Map<*, *>)?.get("reason") as? String
    return CheckInTimerLogic.refusalMessage(reason) ?: when (code) {
        FirebaseFunctionsException.Code.UNAUTHENTICATED -> "Please sign in again."
        FirebaseFunctionsException.Code.PERMISSION_DENIED -> "Your account can't use the check-in timer."
        FirebaseFunctionsException.Code.INVALID_ARGUMENT -> "Check the time, the note and this phone's clock, then try again."
        FirebaseFunctionsException.Code.NOT_FOUND -> "This timer isn't running any more."
        else -> fallback
    }
}
