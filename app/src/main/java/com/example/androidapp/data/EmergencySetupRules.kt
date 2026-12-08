package com.example.androidapp.data

import com.example.androidapp.pages.emergency.EmergencySmsLogic

/**
 * The checks emergency setup makes before writing, shared by the online
 * transactions and the offline path (which checks the cached copy and
 * queues a plain write). firestore.rules checks the same again on sync.
 */
object EmergencySetupRules {
    const val SAVED_SETTINGS = "Showing saved settings"
    const val SAVED_OFFLINE = "Saved on this phone, will sync when online"

    private val E164 = Regex("^[+][1-9][0-9]{7,14}$")

    /** Offline writes queue instead of using a transaction, which can't run offline. Only when known to be offline. */
    fun queuesOffline(internet: Boolean?): Boolean = internet == false

    /** What a save says: offline it was queued, not confirmed. */
    fun savedNotice(onlineText: String, internet: Boolean?): String =
        if (queuesOffline(internet)) SAVED_OFFLINE else onlineText

    /** The note on a setup screen loaded from the phone's copy. */
    fun loadedNote(fromCache: Boolean): String? = if (fromCache) SAVED_SETTINGS else null

    /** Why in-app alerts can't be turned on for a contact, or null when they can (turning off always can). */
    fun inAppProblem(exists: Boolean, emergencyContact: Boolean?, linkedUid: String?, ownerUid: String, enabled: Boolean): String? = when {
        !exists -> "This contact no longer exists. Reload your contacts."
        !enabled -> null
        emergencyContact != true -> "Save this contact as an emergency contact first."
        linkedUid.isNullOrBlank() || linkedUid == ownerUid || linkedUid.contains("/") ->
            "This contact needs a linked account belonging to another person."
        else -> null
    }

    /** Why texts can't be turned on for a contact, or null when they can. */
    fun smsProblem(exists: Boolean, emergencyContact: Boolean?, phone: String?, enabled: Boolean): String? = when {
        !exists -> "This contact no longer exists. Reload your contacts."
        !enabled -> null
        emergencyContact != true -> "Save this contact as an emergency contact first."
        !E164.matches(phone ?: "") -> "Add a phone number with country code (e.g. +1…) first."
        else -> null
    }

    /** Why email can't be turned on for a contact, or null when it can. Same checks as firestore.rules. */
    fun emailProblem(exists: Boolean, emergencyContact: Boolean?, email: String?, enabled: Boolean): String? = when {
        !exists -> "This contact no longer exists. Reload your contacts."
        !enabled -> null
        emergencyContact != true -> "Save this contact as an emergency contact first."
        !EmergencySmsLogic.isValidEmail(email) -> "Add a valid email address for this contact in Contacts first."
        else -> null
    }

    /** Why the setup can't be saved against [availableIds], the contacts as this phone has them; null when it can. */
    fun setupProblem(availableIds: Set<String>, selectedIds: Set<String>): String? = when {
        !availableIds.containsAll(selectedIds) -> "Your contacts changed. Reload the screen and try again."
        availableIds.size > 100 -> "This setup currently supports up to 100 saved contacts."
        else -> null
    }

    /** What each saved contact changes to: unselecting also turns its channels off. */
    fun contactUpdates(selected: Boolean): Map<String, Any> =
        if (selected) mapOf("emergencyContact" to true)
        else mapOf("emergencyContact" to false, "emergencyEmailOptIn" to false,
            "emergencyInAppOptIn" to false, "emergencySmsRecipient" to false)
}
