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

    private companion object {
        const val KEY_LAST_SENT = "last_sent_elapsed"
    }
}
