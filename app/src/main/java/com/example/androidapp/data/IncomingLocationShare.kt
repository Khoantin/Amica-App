package com.example.androidapp.data

import com.google.firebase.Timestamp

/** Someone's live location, as a recipient sees it. */
data class IncomingLocationShare(
    val ownerId: String = "",
    val ownerDisplayName: String = "",
    /** False until the first position arrives, and after the share ends. */
    val hasPosition: Boolean = false,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyM: Double? = null,
    val speedMps: Double? = null,
    val bearingDeg: Double? = null,
    val fixAt: Timestamp? = null,
    /** The server's time of the last update. */
    val updatedAt: Timestamp? = null,
    val expiresAt: Timestamp? = null,
    val batteryPct: Int? = null,
    val charging: Boolean = false,
    val batteryLow: Boolean = false,
    /** SystemClock.elapsedRealtime() when this phone got this version. */
    val receivedAtElapsed: Long = 0L,
    /** It was removed while this screen watched it: shown as "Sharing ended", with no position. */
    val ended: Boolean = false
)
