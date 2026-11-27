package com.example.androidapp.data

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.androidapp.pages.emergency.DuressSession
import com.example.androidapp.pages.emergency.EmergencySmsLogic
import com.example.androidapp.pages.emergency.OnceClaims
import com.example.androidapp.pages.emergency.SmsContactStatus
import com.example.androidapp.pages.emergency.SmsState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicInteger

// Emergency texts are sent from this phone. Phone numbers, message text and
// SMS status never go to Firebase: they live in memory and, for the current
// alert only, in encrypted SharedPreferences.

/** Someone to text: their contact id, display name and E.164 number. */
data class SmsRecipient(val contactId: String, val name: String, val phone: String)

/** The current alert's texts. [statuses] keys are the contact id, or "okay:<id>" for the follow-up. */
data class SmsAlertRecord(
    val uid: String,
    val alertKey: String,
    val text: String,
    val statuses: List<SmsContactStatus>,
    /** The Messages app was already opened for this alert, so its text may have gone from there. */
    val fallbackOpened: Boolean = false,
    /** 0 for texts sent before this was recorded. */
    val startedAtMillis: Long = 0L
) {
    val alertStatuses: List<SmsContactStatus> get() = statuses.filterNot { it.key.startsWith(OKAY_PREFIX) }
    val okayStatuses: List<SmsContactStatus> get() = statuses.filter { it.key.startsWith(OKAY_PREFIX) }

    companion object {
        const val OKAY_PREFIX = "okay:"
    }
}

/** The current alert's SMS record: one per phone, replaced by the next alert. */
object EmergencySmsStore {
    private const val PREFS = "emergency_sms_status"
    private const val KEY = "current"
    private const val AAD = "emergency-sms-status"

    private val state = MutableStateFlow<SmsAlertRecord?>(null)
    val record: StateFlow<SmsAlertRecord?> = state.asStateFlow()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Loads the saved record (e.g. after the app restarted) into [record]. */
    @Synchronized
    fun load(context: Context) {
        if (state.value == null) state.value = read(context)
    }

    @Synchronized
    fun start(context: Context, record: SmsAlertRecord) = write(context, record)

    @Synchronized
    fun clear(context: Context) {
        prefs(context).edit().remove(KEY).commit()
        state.value = null
    }

    /** Applies [change] to one status of the alert [alertKey]; ignored if a newer alert replaced it. */
    @Synchronized
    fun update(context: Context, alertKey: String, key: String, change: (SmsContactStatus) -> SmsContactStatus) {
        val current = state.value?.takeIf { it.alertKey == alertKey } ?: read(context)?.takeIf { it.alertKey == alertKey } ?: return
        write(context, current.copy(statuses = current.statuses.map { if (it.key == key) change(it) else it }))
    }

    /** Adds statuses (the "I'm okay" follow-up) to the current alert. */
    @Synchronized
    fun add(context: Context, alertKey: String, added: List<SmsContactStatus>) {
        val current = state.value?.takeIf { it.alertKey == alertKey } ?: read(context)?.takeIf { it.alertKey == alertKey } ?: return
        val keys = added.map { it.key }.toSet()
        write(context, current.copy(statuses = current.statuses.filterNot { it.key in keys } + added))
    }

    /** Remembers that "Send by text instead" was used for this alert. */
    @Synchronized
    fun markFallbackOpened(context: Context, alertKey: String) {
        val current = state.value?.takeIf { it.alertKey == alertKey } ?: return
        write(context, current.copy(fallbackOpened = true))
    }

    private fun write(context: Context, record: SmsAlertRecord) {
        try {
            val encrypted = EmergencyPendingLocationCipher.encryptBytes(AAD, toJson(record).toString())
            prefs(context).edit().putString(KEY, encrypted).commit()
        } catch (e: Exception) {
            // Status still shows from memory; only a restart would lose it.
            Log.w("EmergencySmsStore", "Couldn't save SMS status.")
        }
        // Screens show it only when record.uid is the signed-in account.
        state.value = record
    }

    private fun read(context: Context): SmsAlertRecord? = try {
        prefs(context).getString(KEY, null)?.let {
            fromJson(JSONObject(EmergencyPendingLocationCipher.decryptBytes(AAD, it)))
        }
    } catch (_: Exception) {
        null
    }

    private fun toJson(record: SmsAlertRecord) = JSONObject().apply {
        put("uid", record.uid)
        put("alertKey", record.alertKey)
        put("text", record.text)
        put("fallbackOpened", record.fallbackOpened)
        put("startedAt", record.startedAtMillis)
        put("statuses", JSONArray(record.statuses.map { s ->
            JSONObject().apply {
                put("key", s.key); put("contactId", s.contactId); put("name", s.name); put("phone", s.phone)
                put("state", s.state.name); put("reason", s.reason ?: JSONObject.NULL)
                put("partCount", s.partCount); put("sentParts", s.sentParts)
                put("deliveredParts", s.deliveredParts); put("updatedAt", s.updatedAtMillis)
            }
        }))
    }

    private fun fromJson(json: JSONObject): SmsAlertRecord {
        val array = json.getJSONArray("statuses")
        return SmsAlertRecord(
            uid = json.getString("uid"),
            alertKey = json.getString("alertKey"),
            text = json.getString("text"),
            fallbackOpened = json.optBoolean("fallbackOpened", false),
            startedAtMillis = json.optLong("startedAt", 0L),
            statuses = List(array.length()) { i ->
                val s = array.getJSONObject(i)
                SmsContactStatus(
                    key = s.getString("key"), contactId = s.getString("contactId"),
                    name = s.getString("name"), phone = s.getString("phone"),
                    state = SmsState.valueOf(s.getString("state")),
                    reason = if (s.isNull("reason")) null else s.getString("reason"),
                    partCount = s.getInt("partCount"), sentParts = s.getInt("sentParts"),
                    deliveredParts = s.getInt("deliveredParts"), updatedAtMillis = s.getLong("updatedAt")
                )
            }
        )
    }
}

/** Sends emergency texts with SmsManager and tracks each part's sent and delivered result. */
object EmergencySmsSender {
    private const val EXTRA_ALERT = "alertKey"
    private const val EXTRA_KEY = "statusKey"
    private const val EXTRA_KIND = "kind"
    private val requestCodes = AtomicInteger((System.currentTimeMillis() % 100_000).toInt())

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED

    private fun defaultManager(context: Context): SmsManager? = EmergencySmsLogic.firstAvailable(
        { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) context.getSystemService(SmsManager::class.java) else null },
        { @Suppress("DEPRECATION") SmsManager.getDefault() }
    )

    /** Two SIMs and none chosen for texts: Android would show a SIM picker, even over the cover. Otherwise null. */
    private fun chosenSimManager(context: Context): SmsManager? {
        if (SubscriptionManager.getDefaultSmsSubscriptionId() != SubscriptionManager.INVALID_SUBSCRIPTION_ID) return null
        val simId = SubscriptionManager.getDefaultSubscriptionId()
        if (simId == SubscriptionManager.INVALID_SUBSCRIPTION_ID) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java)?.createForSubscriptionId(simId)
        } else @Suppress("DEPRECATION") SmsManager.getSmsManagerForSubscriptionId(simId)
    }

    private val okayClaims = OnceClaims()

    /**
     * Starts a new alert record and texts every number once. A second call for
     * the same alert does nothing. Works with no internet: only the mobile
     * network is used. Never throws.
     */
    fun sendAlert(context: Context, uid: String, alertKey: String, recipients: List<SmsRecipient>, text: String) {
        val app = context.applicationContext
        if (recipients.isEmpty() || !EmergencyPendingStore.claimTexts(app, uid, alertKey)) return
        val now = System.currentTimeMillis()
        val statuses = EmergencySmsLogic.mergeByPhone(recipients).map { r ->
            SmsContactStatus(key = r.contactId, contactId = r.contactId, name = r.name, phone = r.phone,
                partCount = EmergencySmsLogic.segmentCount(text), updatedAtMillis = now)
        }
        EmergencySmsStore.start(app, SmsAlertRecord(uid, alertKey, text, statuses, startedAtMillis = now))
        statuses.forEach { send(app, alertKey, it, text) }
    }

    /** Sends the "I'm okay" follow-up to the alert's texted contacts. */
    fun sendOkay(context: Context, alertKey: String, recipients: List<SmsContactStatus>) {
        // During a duress session it only looks sent; nothing is texted or saved.
        if (DuressSession.active) return DuressSession.pretendOkay(alertKey)
        val app = context.applicationContext
        val now = System.currentTimeMillis()
        val text = EmergencySmsLogic.OKAY_TEXT
        val alreadySent = EmergencySmsStore.record.value
            ?.let { it.alertKey == alertKey && it.okayStatuses.isNotEmpty() } == true
        if (!okayClaims.claim(alertKey, alreadySent)) return
        val statuses = recipients.map {
            it.copy(key = SmsAlertRecord.OKAY_PREFIX + it.contactId, state = SmsState.SENDING, reason = null,
                partCount = EmergencySmsLogic.segmentCount(text), sentParts = 0, deliveredParts = 0, updatedAtMillis = now)
        }
        EmergencySmsStore.add(app, alertKey, statuses)
        statuses.forEach { send(app, alertKey, it, text) }
    }

    private fun send(context: Context, alertKey: String, status: SmsContactStatus, text: String) {
        fun fail(reason: String) = EmergencySmsStore.update(context, alertKey, status.key) {
            EmergencySmsLogic.failed(it, reason, System.currentTimeMillis())
        }
        // Nothing may escape: the other texts and the in-app alert come after this.
        try {
            if (!hasPermission(context)) return fail(EmergencySmsLogic.REASON_PERMISSION)
            val chosen = EmergencySmsLogic.firstAvailable({ chosenSimManager(context) })
            val manager = chosen ?: defaultManager(context) ?: return fail(EmergencySmsLogic.REASON_NO_SMS)
            val parts = ArrayList(EmergencySmsLogic.partsOrSplit(text, { manager.divideMessage(text) }, ::log))
            // The real split; correct the estimate made when the record started.
            EmergencySmsStore.update(context, alertKey, status.key) { it.copy(partCount = parts.size.coerceAtLeast(1)) }
            val sent = ArrayList(parts.indices.map { resultIntent(context, alertKey, status.key, "sent", it) })
            val delivered = ArrayList(parts.indices.map { resultIntent(context, alertKey, status.key, "delivered", it) })
            EmergencySmsLogic.sendOrDefault(manager, if (chosen != null) defaultManager(context) else null) {
                it.sendMultipartTextMessage(status.phone, null, parts, sent, delivered)
            }
        } catch (e: Exception) {
            log(e)
            runCatching { fail(EmergencySmsLogic.handOverFailure(hasPermission(context), e)) }
        }
    }

    private fun log(error: Exception) {
        Log.w("EmergencySmsSender", EmergencySmsLogic.loggable(error))
    }

    private fun resultIntent(context: Context, alertKey: String, key: String, kind: String, part: Int): PendingIntent {
        val intent = Intent(context, EmergencySmsResultReceiver::class.java).apply {
            // A unique data URI keeps every part's PendingIntent distinct.
            data = Uri.parse("emergencysms://result/${Uri.encode(alertKey)}/${Uri.encode(key)}/$kind/$part")
            putExtra(EXTRA_ALERT, alertKey)
            putExtra(EXTRA_KEY, key)
            putExtra(EXTRA_KIND, kind)
        }
        return PendingIntent.getBroadcast(context, requestCodes.incrementAndGet(), intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT)
    }

    internal fun onResult(context: Context, intent: Intent, resultCode: Int) {
        val alertKey = intent.getStringExtra(EXTRA_ALERT) ?: return
        val key = intent.getStringExtra(EXTRA_KEY) ?: return
        val now = System.currentTimeMillis()
        when (intent.getStringExtra(EXTRA_KIND)) {
            "sent" -> EmergencySmsStore.update(context, alertKey, key) { EmergencySmsLogic.applySent(it, resultCode, now) }
            "delivered" -> EmergencySmsStore.update(context, alertKey, key) { EmergencySmsLogic.applyDelivered(it, resultCode, now) }
        }
    }
}

/** Receives SmsManager's sent and delivered results. Not exported: only our PendingIntents reach it. */
class EmergencySmsResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        EmergencySmsSender.onResult(context, intent, resultCode)
    }
}
