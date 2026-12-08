package com.example.androidapp.data

import android.content.Context
import com.example.androidapp.pages.emergency.AlertTrigger
import com.example.androidapp.pages.emergency.EmergencyAlertLogic
import com.example.androidapp.pages.emergency.OnceClaims
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** The current alert as saved on this phone: one per account, from countdown until the next alert. */
data class EmergencyPendingRequest(
    val uid: String,
    val requestId: String,
    val contactIds: List<String>,
    val smsContactIds: List<String>,
    /** An [AlertTrigger]; a retry must repeat it. */
    val trigger: String = AlertTrigger.BUTTON,
    val hadLocation: Boolean = false,
    /** Kept, encrypted, only while [keepsContent]. */
    val location: EmergencyLocationSnapshot? = null,
    /** One-off message; null means the saved preset. Kept like [location]. */
    val message: String? = null,
    val completed: Boolean = false,
    val count: Int = 0,
    val state: String = "",
    val cancellationPending: Boolean = false,
    /** Set on disk before the first text is handed to Android, so texts start at most once. */
    val textsStarted: Boolean = false,
    /** The in-app part failed for lack of a connection and goes by itself once there is one. */
    val waitingForSignal: Boolean = false,
    /** When it was pressed, by this phone's clock. 0 for one saved before this existed. */
    val pressedAtMillis: Long = 0L,
    /** When the server confirmed the in-app part. */
    val confirmedAtMillis: Long? = null,
    /** Emailed by the server; a retry must repeat them. Last, so positional calls keep working. */
    val emailContactIds: List<String> = emptyList()
) {
    val eventId: String get() = "${uid}_${requestId.lowercase()}"

    /** In-app alerts and emails go through the server; texts alone never do. */
    val callsServer: Boolean get() = contactIds.isNotEmpty() || emailContactIds.isNotEmpty()

    /** The location and message are still needed for a retry, or for texts that haven't started. */
    val keepsContent: Boolean get() = !completed || (smsContactIds.isNotEmpty() && !textsStarted)

    /** Texts only: there's no server event. The SMS contacts stay on the request. */
    fun asSmsOnly() = copy(contactIds = emptyList(), emailContactIds = emptyList(), completed = true, count = 0,
        state = STATE_SMS_ONLY, cancellationPending = false, waitingForSignal = false)

    /** The first confirmation time is kept: a later cancellation confirms again. */
    fun confirmed(state: String, count: Int, atMillis: Long = System.currentTimeMillis()) =
        copy(completed = true, state = state, count = count, waitingForSignal = false,
            confirmedAtMillis = confirmedAtMillis ?: atMillis)

    /** What a later visit accepts. Anything else couldn't be acted on. */
    fun isConsistent(): Boolean {
        val lists = listOf(contactIds, smsContactIds, emailContactIds)
        return lists.any { it.isNotEmpty() } &&
                lists.all { list ->
                    list.size <= EmergencyAlertLogic.MAX_RECIPIENTS &&
                            list.all { it.isNotBlank() && !it.contains("/") && it != "." && it != ".." }
                } &&
                (!cancellationPending || (completed && state != STATE_SMS_ONLY)) &&
                when {
                    !completed -> true
                    state == STATE_SMS_ONLY -> !callsServer && smsContactIds.isNotEmpty() && count == 0
                    // count is in-app records only: an email-only alert has none.
                    else -> (state == "active" || state == "cancelled") && callsServer &&
                            count in (if (contactIds.isEmpty()) 0..0 else 1..contactIds.distinct().size)
                }
    }

    companion object {
        const val STATE_SMS_ONLY = "sms_only"
    }
}

/** Saves [EmergencyPendingRequest]s. Only ids are in clear; the location and message are encrypted. */
object EmergencyPendingStore {
    private val claims = OnceClaims()
    private val revision = MutableStateFlow(0)

    /** Changes whenever a saved request does. */
    val changes: StateFlow<Int> = revision.asStateFlow()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("emergency_pending_requests", Context.MODE_PRIVATE)

    private fun claimKey(uid: String, requestId: String) = "$uid:${requestId.lowercase()}"

    /** Throws when the saved request can't be read. */
    @Synchronized
    fun load(context: Context, uid: String): EmergencyPendingRequest? {
        val request = parse(uid, prefs(context).getString(uid, null) ?: return null)
        // Earlier versions could save one with no contacts after a refused retry, and then never read it back.
        if (request == null) remove(context, uid)
        return request
    }

    /** A [snapshot] as a request; null if there's none or it can't be read. */
    fun fromSnapshot(uid: String, snapshot: String?): EmergencyPendingRequest? =
        snapshot?.let { runCatching { parse(uid, it) }.getOrNull() }

    /** Null for one with no contacts. Throws when it can't be read. */
    private fun parse(uid: String, saved: String): EmergencyPendingRequest? {
        val data = JSONObject(saved)
        val request = parseFields(uid, data, claimed = { claims.isClaimed(claimKey(uid, it)) }) ?: return null
        val id = request.requestId
        if (!request.keepsContent) return request
        fun <T> content(needed: Boolean, read: () -> T): T? =
            if (!needed) null
            // A confirmed alert is still worth showing without them; a retry isn't possible.
            else if (request.completed) runCatching(read).getOrNull() else read()
        return request.copy(
            location = content(request.hadLocation) {
                EmergencyPendingLocationCipher.decrypt(uid, id, data.getString("encryptedLocation"))
            },
            message = content(data.optBoolean("hadMessage", false)) {
                EmergencyPendingLocationCipher.decryptMessage(uid, id, data.getString("encryptedMessage"))
            }
        )
    }

    /**
     * The clear fields every writer saves (see [save]); fields added later are optional, so
     * requests saved by older versions still load. Null for one with no contacts; throws when
     * it isn't a request this app could act on. [claimed] says whether its texts were claimed.
     */
    internal fun parseFields(uid: String, data: JSONObject, claimed: (String) -> Boolean = { false }): EmergencyPendingRequest? {
        val id = data.getString("requestId")
        check(UUID.fromString(id).version() == 4)
        fun idList(name: String): List<String> {
            val array = data.optJSONArray(name) ?: JSONArray()
            return List(array.length()) { array.getString(it) }
        }
        val request = EmergencyPendingRequest(
            uid = uid,
            requestId = id,
            contactIds = idList("contactIds"),
            smsContactIds = idList("smsContactIds"),
            emailContactIds = idList("emailContactIds"),
            trigger = data.optString("trigger", AlertTrigger.BUTTON),
            hadLocation = data.optBoolean("hadLocation", false),
            completed = data.getBoolean("completed"),
            count = data.optInt("count", 0),
            state = data.optString("state", ""),
            cancellationPending = data.optBoolean("cancellationPending", false),
            // Saved before this flag existed: assume they started, so they can't go twice.
            textsStarted = data.optBoolean("textsStarted", true) || claimed(id),
            waitingForSignal = data.optBoolean("waitingForSignal", false),
            pressedAtMillis = data.optLong("pressedAtMillis", 0L),
            confirmedAtMillis = data.optLong("confirmedAtMillis", 0L).takeIf { it > 0L }
        )
        if (request.contactIds.isEmpty() && request.smsContactIds.isEmpty() && request.emailContactIds.isEmpty()) return null
        check(request.isConsistent())
        return request
    }

    /**
     * Moves a saved request this app can't read out of the way, unchanged, so it never blocks the
     * Send screen and a new alert can't overwrite it. Returns its request id when that's readable.
     */
    @Synchronized
    fun setAsideUnreadable(context: Context, uid: String): String? {
        val raw = prefs(context).getString(uid, null) ?: return null
        prefs(context).edit().putString("$UNREADABLE_PREFIX$uid", raw).remove(uid).commit().also { if (it) revision.value++ }
        return runCatching { JSONObject(raw).getString("requestId").takeIf { UUID.fromString(it).version() == 4 } }.getOrNull()
    }

    private const val UNREADABLE_PREFIX = "unreadable:"

    /** False when it couldn't be stored; what was saved before is then unchanged. */
    @Synchronized
    fun save(context: Context, request: EmergencyPendingRequest): Boolean {
        // Readers check the same, so never save what load() would refuse.
        if (!request.isConsistent()) return false
        val current = request.copy(
            textsStarted = request.textsStarted || claims.isClaimed(claimKey(request.uid, request.requestId)))
        val json = try {
            JSONObject().apply {
                put("requestId", current.requestId)
                put("contactIds", JSONArray(current.contactIds))
                // Contact ids only; numbers and SMS status are kept by EmergencySmsStore.
                put("smsContactIds", JSONArray(current.smsContactIds))
                put("emailContactIds", JSONArray(current.emailContactIds))
                put("trigger", current.trigger)
                put("completed", current.completed)
                put("count", current.count)
                put("state", current.state)
                put("hadLocation", current.hadLocation)
                put("cancellationPending", current.cancellationPending)
                put("textsStarted", current.textsStarted)
                // Times and a flag only, in clear like the ids.
                put("waitingForSignal", current.waitingForSignal)
                put("pressedAtMillis", current.pressedAtMillis)
                current.confirmedAtMillis?.let { put("confirmedAtMillis", it) }
                put("hadMessage", current.keepsContent && current.message != null)
                if (current.keepsContent) {
                    current.location?.let {
                        put("encryptedLocation", EmergencyPendingLocationCipher.encrypt(current.uid, current.requestId, it))
                    }
                    current.message?.let {
                        put("encryptedMessage", EmergencyPendingLocationCipher.encryptMessage(current.uid, current.requestId, it))
                    }
                }
            }
        } catch (_: Exception) {
            return false
        }
        return prefs(context).edit().putString(current.uid, json.toString()).commit().also { if (it) revision.value++ }
    }

    /** The saved request as stored, to put back if a newer alert is cancelled before it's sent. */
    @Synchronized
    fun snapshot(context: Context, uid: String): String? = prefs(context).getString(uid, null)

    /** Puts [snapshot] back, unless another request than [replacing] was saved since. */
    @Synchronized
    fun restore(context: Context, uid: String, snapshot: String?, replacing: String) {
        val currentId = runCatching { JSONObject(prefs(context).getString(uid, null) ?: "{}").optString("requestId") }.getOrNull()
        if (currentId != replacing && currentId != "") return
        if (prefs(context).edit().putString(uid, snapshot).commit()) revision.value++
    }

    @Synchronized
    fun remove(context: Context, uid: String): Boolean =
        prefs(context).edit().remove(uid).commit().also { if (it) revision.value++ }

    /**
     * True exactly once per alert: the caller may start its texts. Recorded on
     * disk first, so a restart, another account or a lost SMS record can't
     * start them again.
     */
    @Synchronized
    fun claimTexts(context: Context, uid: String, requestId: String): Boolean {
        val stored = try {
            prefs(context).getString(uid, null)?.let { JSONObject(it) }
                ?.takeIf { it.optString("requestId").equals(requestId, ignoreCase = true) }
        } catch (_: Exception) {
            null
        }
        if (!claims.claim(claimKey(uid, requestId), stored?.optBoolean("textsStarted", true) == true)) return false
        if (stored != null) {
            stored.put("textsStarted", true)
            if (stored.optBoolean("completed")) {
                stored.remove("encryptedLocation")
                stored.remove("encryptedMessage")
                stored.put("hadMessage", false)
            }
            // If this fails the claim still holds until the app restarts; the alert matters more.
            if (prefs(context).edit().putString(uid, stored.toString()).commit()) revision.value++
        }
        return true
    }
}
