package com.example.androidapp.pages.emergency

import com.example.androidapp.data.EmergencyLocationSnapshot
import com.example.androidapp.data.SmsRecipient
import java.util.Locale

/** Which channels can reach a contact right now. */
data class ContactChannels(val inApp: Boolean, val sms: Boolean) {
    val selectable: Boolean get() = inApp || sms
}

enum class SmsState { SENDING, SENT, DELIVERED, FAILED }

/**
 * One contact's text for the current alert. Kept only on this phone
 * (memory plus encrypted prefs), never sent to Firebase.
 */
data class SmsContactStatus(
    val key: String,
    val contactId: String,
    val name: String,
    val phone: String,
    val state: SmsState = SmsState.SENDING,
    val reason: String? = null,
    val partCount: Int = 1,
    val sentParts: Int = 0,
    val deliveredParts: Int = 0,
    val updatedAtMillis: Long = 0L
)

/** What happens when the countdown ends: who gets a text, and whether the server is called. */
data class DispatchPlan(val inAppContactIds: List<String>, val smsContactIds: List<String>) {
    /** No in-app contacts means no server call at all, so SMS-only alerts work offline. */
    val callServer: Boolean get() = inAppContactIds.isNotEmpty()
}

/** Lets each key through once while the app runs, plus whatever was already saved as done. */
class OnceClaims {
    private val claimed = mutableSetOf<String>()

    /** True the first time only, and never when it was [alreadySaved] as done. */
    @Synchronized
    fun claim(key: String, alreadySaved: Boolean): Boolean = claimed.add(key) && !alreadySaved

    @Synchronized
    fun isClaimed(key: String): Boolean = key in claimed
}

/** Pure rules for emergency texts, tested without Android. */
object EmergencySmsLogic {
    // Same pattern as firestore.rules requires for emergencySmsRecipient.
    private val E164 = Regex("^[+][1-9][0-9]{7,14}$")

    const val OKAY_TEXT = "Update: I'm okay now. You can ignore my last message."
    const val SMS_PRIVACY_NOTE =
        "Texts are sent from your phone number and will appear in your Messages app's sent history. " +
                "Anyone who checks your Messages app could see them."
    const val PHONE_HINT = "Add a phone number with country code (e.g. +1…)"

    // Values of SmsManager.RESULT_* and Activity.RESULT_OK, kept here so the
    // mapping is testable on the JVM.
    const val RESULT_OK = -1
    const val RESULT_ERROR_GENERIC_FAILURE = 1
    const val RESULT_ERROR_RADIO_OFF = 2
    const val RESULT_ERROR_NULL_PDU = 3
    const val RESULT_ERROR_NO_SERVICE = 4

    const val REASON_PERMISSION = "SMS permission is off"
    const val REASON_GENERIC = "The text couldn't be sent"
    const val REASON_NO_SMS = "This phone can't send texts"
    private const val REASON_NO_SERVICE = "No mobile service"
    private const val REASON_RADIO_OFF = "Mobile network is off (airplane mode?)"

    // Android reports these before anything leaves the phone.
    private val NOTHING_LEFT_THE_PHONE = setOf(REASON_PERMISSION, REASON_NO_SMS, REASON_NO_SERVICE, REASON_RADIO_OFF)

    fun isValidE164(phone: String?): Boolean = phone != null && E164.matches(phone)

    fun smsReady(smsRecipient: Boolean, phone: String?): Boolean = smsRecipient && isValidE164(phone)

    fun channels(
        linkedUserId: String?,
        inAppOptIn: Boolean,
        smsRecipient: Boolean,
        phone: String?,
        ownUid: String?
    ) = ContactChannels(
        inApp = EmergencyAlertLogic.readiness(linkedUserId, inAppOptIn, ownUid) == ContactReadiness.READY,
        sms = smsReady(smsRecipient, phone)
    )

    /** Splits the ticked contacts by channel. A contact ready on both gets both. */
    fun plan(selected: List<Pair<String, ContactChannels>>): DispatchPlan = DispatchPlan(
        inAppContactIds = selected.filter { it.second.inApp }.map { it.first }.distinct().sorted(),
        smsContactIds = selected.filter { it.second.sms }.map { it.first }.distinct().sorted()
    )

    /** One text per phone number: contacts sharing a number become one recipient with both names. */
    fun mergeByPhone(recipients: List<SmsRecipient>): List<SmsRecipient> =
        recipients.groupBy { it.phone }.values.map { same ->
            same.first().copy(name = same.map { it.name }.filter { it.isNotBlank() }.distinct().joinToString(" and "))
        }

    /** Whether this contact may already have the text, in whole or part. */
    fun mayHaveText(status: SmsContactStatus): Boolean =
        status.state != SmsState.FAILED || status.sentParts > 0 || status.deliveredParts > 0 ||
                status.reason !in NOTHING_LEFT_THE_PHONE

    /** Whether "Send by text instead" must warn first. */
    fun fallbackNeedsWarning(failed: List<SmsContactStatus>, alreadyOpened: Boolean): Boolean =
        alreadyOpened || failed.any(::mayHaveText)

    /**
     * The text sent by SMS: the alert message, plus a map link when a
     * location snapshot is included. [timeText] is the snapshot's local time.
     */
    fun buildSmsText(message: String, location: EmergencyLocationSnapshot?, timeText: String?): String {
        val body = message.trim()
        if (location == null) return body
        val link = String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f",
            location.latitude, location.longitude)
        val accuracy = "accuracy ~${location.accuracyMeters.toInt()} m"
        val details = if (timeText.isNullOrBlank()) accuracy else "$accuracy, at $timeText"
        return "$body\nLocation: $link ($details)"
    }

    // GSM 03.38 basic set plus the extension table; anything else forces UCS-2.
    private const val GSM_BASIC =
        "@£\$¥èéùìòÇ\nØø\rÅåΔ_ΦΓΛΩΠΨΣΘΞÆæßÉ !\"#¤%&'()*+,-./0123456789:;<=>?" +
                "¡ABCDEFGHIJKLMNOPQRSTUVWXYZÄÖÑÜ§¿abcdefghijklmnopqrstuvwxyzäöñüà"
    private const val GSM_EXTENDED = "^{}\\[~]|€\u000C"

    /** How many texts a message is split into (what SmsManager.divideMessage does). */
    fun segmentCount(text: String): Int {
        if (text.isEmpty()) return 1
        val gsm = text.all { it in GSM_BASIC || it in GSM_EXTENDED }
        return if (gsm) {
            val septets = text.sumOf { (if (it in GSM_EXTENDED) 2 else 1).toInt() }
            if (septets <= 160) 1 else (septets + 152) / 153
        } else {
            // UCS-2 counts UTF-16 units, so an emoji takes two.
            if (text.length <= 70) 1 else (text.length + 66) / 67
        }
    }

    fun sentFailureReason(resultCode: Int): String = when (resultCode) {
        RESULT_ERROR_NO_SERVICE -> REASON_NO_SERVICE
        RESULT_ERROR_RADIO_OFF -> REASON_RADIO_OFF
        else -> REASON_GENERIC
    }

    /** One part's "sent" result. Any failed part fails the contact; all parts sent makes it Sent. */
    fun applySent(status: SmsContactStatus, resultCode: Int, nowMillis: Long): SmsContactStatus {
        if (status.state == SmsState.FAILED) {
            // Still failed, but remember that part of it went.
            return if (resultCode == RESULT_OK) status.copy(sentParts = (status.sentParts + 1).coerceAtMost(status.partCount))
            else status
        }
        if (resultCode != RESULT_OK) {
            return status.copy(state = SmsState.FAILED, reason = sentFailureReason(resultCode), updatedAtMillis = nowMillis)
        }
        val sent = (status.sentParts + 1).coerceAtMost(status.partCount)
        val state = when {
            status.state == SmsState.DELIVERED -> SmsState.DELIVERED
            sent >= status.partCount -> SmsState.SENT
            else -> SmsState.SENDING
        }
        return status.copy(sentParts = sent, state = state, updatedAtMillis = nowMillis)
    }

    /** One part's delivery report. All parts delivered makes it Delivered. */
    fun applyDelivered(status: SmsContactStatus, resultCode: Int, nowMillis: Long): SmsContactStatus {
        if (status.state == SmsState.FAILED || resultCode != RESULT_OK) return status
        val delivered = (status.deliveredParts + 1).coerceAtMost(status.partCount)
        return if (delivered >= status.partCount) {
            status.copy(deliveredParts = delivered, sentParts = status.partCount,
                state = SmsState.DELIVERED, updatedAtMillis = nowMillis)
        } else {
            status.copy(deliveredParts = delivered, updatedAtMillis = nowMillis)
        }
    }

    fun failed(status: SmsContactStatus, reason: String, nowMillis: Long) =
        status.copy(state = SmsState.FAILED, reason = reason, updatedAtMillis = nowMillis)

    fun stateLabel(status: SmsContactStatus): String = when (status.state) {
        SmsState.SENDING -> "Sending…"
        SmsState.SENT -> "Sent"
        SmsState.DELIVERED -> "Delivered"
        SmsState.FAILED -> "Failed: ${status.reason ?: REASON_GENERIC}"
    }

    /** Statuses that should offer "Send by text instead". */
    fun needsFallback(statuses: List<SmsContactStatus>): List<SmsContactStatus> =
        statuses.filter { it.state == SmsState.FAILED }

    /** smsto: URI for the Messages app fallback, numbers separated by ';'. */
    fun smsToUri(phones: List<String>): String = "smsto:" + phones.distinct().joinToString(";")
}
