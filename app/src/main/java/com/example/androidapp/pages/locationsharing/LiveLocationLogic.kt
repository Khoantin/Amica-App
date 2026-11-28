package com.example.androidapp.pages.locationsharing

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** One position from the phone, with everything Location gives. */
data class LiveFix(
    val lat: Double,
    val lng: Double,
    val accuracyM: Float,
    /** Null when the fix has no speed. */
    val speedMps: Float?,
    /** Null when the fix has no bearing. */
    val bearingDeg: Float?,
    val fixAtMillis: Long
)

/** A trail point: where, and when the phone took it. */
data class TrailPoint(val lat: Double, val lng: Double, val atMillis: Long)

/** What a recipient sees. */
enum class ShareStatus { LIVE, LAST_SEEN, ENDED }

/** How hard the service asks for positions. */
enum class MotionMode { MOVING, STILL }

/** A FusedLocation request, as plain values. */
data class UpdateSpec(val highAccuracy: Boolean, val intervalMillis: Long, val minIntervalMillis: Long, val minDistanceM: Float)

object LiveLocationLogic {
    const val LIVE_MILLIS = 2 * 60_000L
    const val STALE_MILLIS = 15 * 60_000L

    /** The durations offered; null means until stopped. */
    val DURATIONS: List<Int?> = listOf(15, 60, 240, null)
    val ADD_TIME_MINUTES = listOf(15, 60)
    const val MAX_AHEAD_MILLIS = 4 * 60 * 60_000L

    const val TRAIL_MAX_POINTS = 100
    const val TRAIL_MAX_MILLIS = 30 * 60_000L
    /** A point closer than this to the last one adds nothing to the line. */
    private const val TRAIL_MIN_STEP_M = 5.0

    const val BATTERY_LOW_PERCENT = 5

    /** Writes at most this often, and at least this often (a heartbeat) while sharing. */
    const val MIN_WRITE_MILLIS = 5_000L
    const val HEARTBEAT_MILLIS = 60_000L

    private const val MOVING_SPEED_MPS = 0.7f
    private const val MOVED_M = 20.0
    private const val STILL_FIXES = 3

    // ---------------- recipients ----------------

    /**
     * [updatedAtMillis] is the server's time; [nowMillis] this phone's clock. A
     * wrong clock can't keep a share LIVE: the age is never less than the time
     * since this phone got the update ([receivedAgoMillis], from elapsedRealtime).
     */
    fun status(updatedAtMillis: Long?, nowMillis: Long, receivedAgoMillis: Long, ended: Boolean): ShareStatus {
        if (ended) return ShareStatus.ENDED
        // Not written by the server yet: just started, so it's live.
        val age = max(updatedAtMillis?.let { nowMillis - it } ?: 0L, receivedAgoMillis)
        return when {
            age < LIVE_MILLIS -> ShareStatus.LIVE
            age < STALE_MILLIS -> ShareStatus.LAST_SEEN
            else -> ShareStatus.ENDED
        }
    }

    /** "Last seen 3 min ago". */
    fun lastSeenText(ageMillis: Long): String {
        val minutes = (ageMillis / 60_000L).coerceAtLeast(1)
        return "Last seen $minutes min ago"
    }

    // ---------------- duration ----------------

    fun expiresAt(startMillis: Long, durationMinutes: Int?): Long? = durationMinutes?.let { startMillis + it * 60_000L }

    fun isExpired(expiresAtMillis: Long?, nowMillis: Long): Boolean = expiresAtMillis != null && nowMillis >= expiresAtMillis

    /** Null when it can't be extended: no end, already over, or already 4 hours ahead. */
    fun addTime(expiresAtMillis: Long?, nowMillis: Long, minutes: Int): Long? {
        if (expiresAtMillis == null || isExpired(expiresAtMillis, nowMillis)) return null
        val extended = minOf(expiresAtMillis + minutes * 60_000L, nowMillis + MAX_AHEAD_MILLIS)
        return extended.takeIf { it > expiresAtMillis }
    }

    // ---------------- adaptive updates ----------------

    /** The mode after [fix]; [stillCount] counts still fixes in a row. */
    fun nextMode(mode: MotionMode, stillCount: Int, fix: LiveFix, last: LiveFix?): Pair<MotionMode, Int> {
        val moved = last != null && distanceM(last.lat, last.lng, fix.lat, fix.lng) >= MOVED_M
        val fast = (fix.speedMps ?: 0f) >= MOVING_SPEED_MPS
        if (moved || fast) return MotionMode.MOVING to 0
        val still = stillCount + 1
        return (if (still >= STILL_FIXES) MotionMode.STILL else mode) to still
    }

    // Still stays on high accuracy, just once a minute: balanced power falls back to wifi
    // and cell fixes, often kilometres off indoors and on the emulator.
    fun specFor(mode: MotionMode): UpdateSpec = when (mode) {
        MotionMode.MOVING -> UpdateSpec(highAccuracy = true, intervalMillis = 10_000L, minIntervalMillis = 5_000L, minDistanceM = 10f)
        MotionMode.STILL -> UpdateSpec(highAccuracy = true, intervalMillis = 60_000L, minIntervalMillis = 30_000L, minDistanceM = 25f)
    }

    // ---------------- fix quality ----------------

    /** A fix at least this accurate is "good". */
    const val GOOD_ACCURACY_M = 100f
    /** A good fix younger than this isn't replaced by a coarse one. */
    const val GOOD_FIX_FRESH_MILLIS = 5 * 60_000L
    /** Worse than this, a position is only "approximate": no accuracy circle, and not used to fit the map. */
    const val APPROXIMATE_M = 1_000.0

    /**
     * Whether [fix] replaces the shared position. A coarse fix (worse than 100 m)
     * is skipped while [lastGood] is under 5 minutes old; the heartbeat then keeps
     * the share live at the good position. Both times are the fixes' own clock.
     */
    fun acceptFix(fix: LiveFix, lastGood: LiveFix?): Boolean =
        fix.accuracyM <= GOOD_ACCURACY_M || lastGood == null ||
                fix.fixAtMillis - lastGood.fixAtMillis >= GOOD_FIX_FRESH_MILLIS

    fun isGood(fix: LiveFix): Boolean = fix.accuracyM <= GOOD_ACCURACY_M

    fun isApproximate(accuracyM: Double?): Boolean = accuracyM != null && accuracyM > APPROXIMATE_M

    /** The accuracy circle's radius, or null: none without an accuracy, or when it's only approximate. */
    fun accuracyCircleM(accuracyM: Double?): Double? = accuracyM?.takeIf { it > 0 && !isApproximate(it) }

    /** "Accurate to 12 m", "Approximate location", or null without an accuracy. */
    fun accuracyText(accuracyM: Double?): String? = when {
        accuracyM == null || accuracyM <= 0 -> null
        isApproximate(accuracyM) -> "Approximate location"
        else -> "Accurate to ${accuracyM.roundToInt()} m"
    }

    /** Whether a new fix is written now: never more often than every 5 seconds. */
    fun shouldWrite(lastWriteElapsed: Long?, nowElapsed: Long): Boolean =
        lastWriteElapsed == null || nowElapsed - lastWriteElapsed >= MIN_WRITE_MILLIS

    /** Whether the heartbeat rewrites the last fix, so a still sender stays LIVE. */
    fun heartbeatDue(lastWriteElapsed: Long?, nowElapsed: Long): Boolean =
        lastWriteElapsed != null && nowElapsed - lastWriteElapsed >= HEARTBEAT_MILLIS

    // ---------------- trail ----------------

    /** Adds [point], then keeps the last 30 minutes, 100 points at most. */
    fun addToTrail(trail: List<TrailPoint>, point: TrailPoint): List<TrailPoint> {
        val last = trail.lastOrNull()
        val added = if (last != null && distanceM(last.lat, last.lng, point.lat, point.lng) < TRAIL_MIN_STEP_M) trail else trail + point
        return added.filter { point.atMillis - it.atMillis <= TRAIL_MAX_MILLIS }.takeLast(TRAIL_MAX_POINTS)
    }

    // ---------------- battery ----------------

    /** One final update flagged low, the first time it's at or below 5% and not charging. */
    fun batteryLowNow(percent: Int?, charging: Boolean, alreadySent: Boolean): Boolean =
        !alreadySent && !charging && percent != null && percent <= BATTERY_LOW_PERCENT

    // ---------------- speed ----------------

    fun activityLabel(speedMps: Float?): String {
        val kmh = ((speedMps ?: 0f) * 3.6f)
        return when {
            speedMps == null || kmh < 1.5f -> "Not moving"
            kmh < 7f -> "Walking · ${kmh.roundToInt()} km/h"
            kmh < 20f -> "Running or cycling · ${kmh.roundToInt()} km/h"
            else -> "Driving · ${kmh.roundToInt()} km/h"
        }
    }

    // ---------------- geometry ----------------

    fun distanceM(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2) * sin(dLng / 2)
        return 2 * r * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }
}
