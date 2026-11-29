package com.example.androidapp.pages.locationsharing

import android.content.Context

/** The share this phone is running. */
data class LiveShare(val uid: String, val shareId: String, val startedAtMillis: Long, val expiresAtMillis: Long?)

/**
 * The share this phone started, kept until it ends. If the app's process
 * dies or the phone restarts mid-share, this is how the next start knows a
 * share was cut off and must be ended. Ids and times only, no location.
 */
object LiveShareStore {
    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("forecast_session", Context.MODE_PRIVATE)

    fun load(context: Context): LiveShare? {
        val prefs = prefs(context)
        val uid = prefs.getString("uid", null) ?: return null
        val shareId = prefs.getString("id", null) ?: return null
        return LiveShare(uid, shareId, prefs.getLong("started", 0L), prefs.getLong("expires", -1L).takeIf { it >= 0 })
    }

    fun save(context: Context, share: LiveShare): Boolean = prefs(context).edit()
        .putString("uid", share.uid).putString("id", share.shareId).putLong("started", share.startedAtMillis)
        .putLong("expires", share.expiresAtMillis ?: -1L).commit()

    fun clear(context: Context) {
        prefs(context).edit().remove("uid").remove("id").remove("started").remove("expires").commit()
    }

    /** Remembers that a share was cut off, so the sharing screen can say so once. */
    fun markCutOff(context: Context) {
        prefs(context).edit().putBoolean("cut_off", true).commit()
    }

    /** True once after [markCutOff]. */
    fun consumeCutOff(context: Context): Boolean {
        val prefs = prefs(context)
        if (!prefs.getBoolean("cut_off", false)) return false
        prefs.edit().remove("cut_off").commit()
        return true
    }
}
