package com.example.androidapp.pages.emergency

import com.example.androidapp.data.EmergencyLocationSnapshot
import com.example.androidapp.data.SmsRecipient
import java.util.Locale

/** Which channels can reach a contact right now. [email] is sent by the server, so it needs internet. */
data class ContactChannels(val inApp: Boolean, val sms: Boolean, val email: Boolean = false) {
    val selectable: Boolean get() = inApp || sms || email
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
data class DispatchPlan(
    val inAppContactIds: List<String>,
    val smsContactIds: List<String>,
    val emailContactIds: List<String> = emptyList()
) {
    /** The server sends in-app alerts and emails. Neither means no server call, so SMS-only alerts work offline. */
    val callServer: Boolean get() = inAppContactIds.isNotEmpty() || emailContactIds.isNotEmpty()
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
    // Same pattern as firestore.rules and functions/mail.js require for emergencyEmailOptIn.
    private val EMAIL = Regex("^[^@ ]+@[^@ ]+[.][^@ .]+$")

    /** Shown wherever email is offered: unlike texts, it goes through the internet. */
    const val EMAIL_NOTE = "Emails are sent by our server, so they need an internet connection. " +
            "They come from \"Account Notices\" with the subject \"Please check on\" and your name."

    const val OKAY_TEXT = "Update: I'm okay now. You can ignore my last message."
    const val SMS_PRIVACY_NOTE =
        "Texts are sent from your phone number and will appear in your Messages app's sent history. " +
                "Anyone who checks your Messages app could see them."
    const val PERMISSION_WARNING =
        "SMS permission is off, so this phone can't send emergency texts by itself. To allow it, open your phone's " +
                "Settings, then Apps, this app, Permissions, SMS."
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
    const val REASON_BLOCKED = "The phone blocked the text"
    private const val REASON_NO_SERVICE = "No mobile service"
    private const val REASON_RADIO_OFF = "Mobile network is off (airplane mode?)"

    // Android reports these before anything leaves the phone.
    private val NOTHING_LEFT_THE_PHONE = setOf(REASON_PERMISSION, REASON_NO_SMS, REASON_NO_SERVICE, REASON_RADIO_OFF)

    fun isValidE164(phone: String?): Boolean = phone != null && E164.matches(phone)

    fun smsReady(smsRecipient: Boolean, phone: String?): Boolean = smsRecipient && isValidE164(phone)

    fun isValidEmail(email: String?): Boolean = email != null && email.length <= 254 && EMAIL.matches(email)

    fun emailReady(emailOptIn: Boolean, email: String?): Boolean = emailOptIn && isValidEmail(email)

    fun channels(
        linkedUserId: String?,
        inAppOptIn: Boolean,
        smsRecipient: Boolean,
        phone: String?,
        ownUid: String?,
        emailOptIn: Boolean = false,
        email: String? = null
    ) = ContactChannels(
        inApp = EmergencyAlertLogic.readiness(linkedUserId, inAppOptIn, ownUid) == ContactReadiness.READY,
        sms = smsReady(smsRecipient, phone),
        email = emailReady(emailOptIn, email)
    )

    /** Splits the ticked contacts by channel. A contact ready on both gets both. */
    fun plan(selected: List<Pair<String, ContactChannels>>): DispatchPlan = DispatchPlan(
        inAppContactIds = selected.filter { it.second.inApp }.map { it.first }.distinct().sorted(),
        smsContactIds = selected.filter { it.second.sms }.map { it.first }.distinct().sorted(),
        emailContactIds = selected.filter { it.second.email }.map { it.first }.distinct().sorted()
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
        // Newer Android versions write times with a narrow no-break space. That one character
        // would turn the whole text into Unicode: more parts, and see partsOrSplit.
        val plainTime = timeText?.replace(Regex("[\\u202F\\u00A0\\u2009]"), " ")
        val details = if (plainTime.isNullOrBlank()) accuracy else "$accuracy, at $plainTime"
        return "$body\nLocation: $link ($details)"
    }

    // GSM 03.38 basic set plus the extension table; anything else forces UCS-2.
    private const val GSM_BASIC =
        "@£\$¥èéùìòÇ\nØø\rÅåΔ_ΦΓΛΩΠΨΣΘΞÆæßÉ !\"#¤%&'()*+,-./0123456789:;<=>?" +
                "¡ABCDEFGHIJKLMNOPQRSTUVWXYZÄÖÑÜ§¿abcdefghijklmnopqrstuvwxyzäöñüà"
    private const val GSM_EXTENDED = "^{}\\[~]|€\u000C"

    /** How many texts a message is split into (what SmsManager.divideMessage does). */
    fun segmentCount(text: String): Int = splitText(text).size

    /** The message's parts, without asking Android. No half emoji, and joining them gives [text]. */
    fun splitText(text: String): List<String> {
        val gsm = text.all { it in GSM_BASIC || it in GSM_EXTENDED }
        // UCS-2 counts UTF-16 units, so an emoji takes two. An extended GSM character takes two septets.
        fun cost(char: Char) = if (gsm && char in GSM_EXTENDED) 2 else 1
        if (text.sumOf { cost(it) } <= (if (gsm) 160 else 70)) return listOf(text)
        val limit = if (gsm) 153 else 67
        val parts = mutableListOf<String>()
        var start = 0
        while (start < text.length) {
            var end = start
            var used = 0
            while (end < text.length && used + cost(text[end]) <= limit) used += cost(text[end++])
            if (end < text.length && text[end].isLowSurrogate() && text[end - 1].isHighSurrogate()) end--
            parts += text.substring(start, end)
            start = end
        }
        return parts
    }

    /**
     * Android's own split, or ours if that fails: on some phones divideMessage
     * reads SIM details for long Unicode texts, which needs READ_PHONE_STATE.
     */
    fun partsOrSplit(text: String, divide: () -> List<String>?, onError: (Exception) -> Unit = {}): List<String> =
        try {
            divide()?.takeIf { it.isNotEmpty() }
        } catch (e: Exception) {
            onError(e)
            null
        } ?: splitText(text)

    /** The first source that gives something; one that can't be read is skipped. */
    fun <M : Any> firstAvailable(vararg sources: () -> M?): M? =
        sources.firstNotNullOfOrNull { source -> runCatching(source).getOrNull() }

    /**
     * Calls [send] once. Only if that call itself is refused, before Android
     * accepts any part, it's made once more with [default]. Any other failure
     * is thrown: part of the text may have gone.
     */
    fun <M : Any> sendOrDefault(first: M, default: M?, send: (M) -> Unit) {
        try {
            send(first)
        } catch (refused: SecurityException) {
            if (default == null) throw refused
            send(default)
        }
    }

    /** What a failed hand-over to Android is called. Permission only when it's really missing. */
    fun handOverFailure(hasPermission: Boolean, error: Throwable): String = when {
        !hasPermission -> REASON_PERMISSION
        error is SecurityException -> REASON_BLOCKED
        error is UnsupportedOperationException -> REASON_NO_SMS
        else -> REASON_GENERIC
    }

    /** For the log: never a phone number or message text. */
    fun loggable(error: Throwable): String =
        if (error is SecurityException) "SecurityException: " + error.message.orEmpty().replace(Regex("[+]?[0-9]{7,}"), "#")
        else error.javaClass.simpleName

    /** The text failed because the phone had no mobile service, or the radio was off. */
    fun isNoServiceReason(reason: String?): Boolean = reason == REASON_NO_SERVICE || reason == REASON_RADIO_OFF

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

    /** Whether sending to these contacts must ask for SEND_SMS first. */
    fun needsPermission(smsContactIds: Collection<String>, hasPermission: Boolean): Boolean =
        smsContactIds.isNotEmpty() && !hasPermission

    /** Every text failed, so nothing may claim they were sent. */
    fun allFailed(statuses: List<SmsContactStatus>): Boolean =
        statuses.isNotEmpty() && statuses.all { it.state == SmsState.FAILED }

    /** What really happened to an alert's texts so far. Counts numbers, since contacts can share one. */
    fun resultHeading(statuses: List<SmsContactStatus>): String {
        val total = statuses.size
        val failed = statuses.count { it.state == SmsState.FAILED }
        val waiting = statuses.count { it.state == SmsState.SENDING }
        val numbers = if (total == 1) "1 number" else "$total numbers"
        return when {
            allFailed(statuses) -> if (statuses.none(::mayHaveText)) "No texts were sent." else "The texts failed. Part of them may have been sent."
            waiting > 0 && failed > 0 -> "Sending texts to $numbers. $failed failed so far."
            waiting > 0 -> "Sending texts to $numbers…"
            failed > 0 -> "Texts sent to ${total - failed} of $numbers. $failed failed."
            else -> "Texts sent to $numbers."
        }
    }

    /** Statuses that should offer "Send by text instead". */
    fun needsFallback(statuses: List<SmsContactStatus>): List<SmsContactStatus> =
        statuses.filter { it.state == SmsState.FAILED }

    /** smsto: URI for the Messages app fallback, numbers separated by ';'. */
    fun smsToUri(phones: List<String>): String = "smsto:" + phones.distinct().joinToString(";")
}
