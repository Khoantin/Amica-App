package com.example.androidapp.repository

import android.content.Context

/** Which hidden triggers are on, per account. Only on this phone, never in Firestore. Off by default. */
class HiddenTriggerRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("hidden_triggers", Context.MODE_PRIVATE)

    /** [trigger] is an AlertTrigger value. */
    fun isEnabled(uid: String, trigger: String): Boolean = prefs.getBoolean("${trigger}_$uid", false)

    fun setEnabled(uid: String, trigger: String, enabled: Boolean): Boolean =
        prefs.edit().putBoolean("${trigger}_$uid", enabled).commit()

    /** SystemClock.elapsedRealtime() of the last hidden alert, shared by every trigger; null if none. */
    var lastSentElapsedMillis: Long?
        get() = prefs.getLong(KEY_LAST_SENT, -1L).takeIf { it >= 0 }
        set(value) {
            prefs.edit().putLong(KEY_LAST_SENT, value ?: -1L).commit()
        }

    /** The last duress passcode alert, so a repeated duress unlock can show the same session without resending. */
    data class LastDuress(val elapsedMillis: Long, val requestId: String, val hideFromMillis: Long, val previousSnapshot: String?)

    var lastDuress: LastDuress?
        get() {
            val requestId = prefs.getString(KEY_DURESS_ID, null) ?: return null
            return LastDuress(prefs.getLong(KEY_DURESS_ELAPSED, -1L), requestId, prefs.getLong(KEY_DURESS_HIDE_FROM, 0L),
                prefs.getString(KEY_DURESS_PREVIOUS, null))
        }
        set(value) {
            val edit = prefs.edit()
            if (value == null) edit.remove(KEY_DURESS_ID).remove(KEY_DURESS_ELAPSED).remove(KEY_DURESS_HIDE_FROM).remove(KEY_DURESS_PREVIOUS)
            else edit.putString(KEY_DURESS_ID, value.requestId).putLong(KEY_DURESS_ELAPSED, value.elapsedMillis)
                .putLong(KEY_DURESS_HIDE_FROM, value.hideFromMillis).putString(KEY_DURESS_PREVIOUS, value.previousSnapshot)
            edit.commit()
        }

    private companion object {
        const val KEY_LAST_SENT = "last_sent_elapsed"
        const val KEY_DURESS_ID = "duress_request_id"
        const val KEY_DURESS_ELAPSED = "duress_elapsed"
        const val KEY_DURESS_HIDE_FROM = "duress_hide_from"
        const val KEY_DURESS_PREVIOUS = "duress_previous"
    }
}
