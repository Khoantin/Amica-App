package com.example.androidapp.pages.incominglocationsharing

import com.example.androidapp.pages.locationsharing.LiveLocationLogic
import com.example.androidapp.pages.locationsharing.ShareStatus
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/** A position on the map, without the Maps SDK, so it can be tested. */
data class Point(val lat: Double, val lng: Double)

/** A south-west / north-east box. */
data class Box(val south: Double, val west: Double, val north: Double, val east: Double)

/** Where the sheet rests: just the name, half the screen, or most of it. */
enum class SheetStop { PEEK, HALF, FULL }

/** OWN is Amica teal, PERSON their avatar colour, DIMMED grey. */
enum class MarkerLook { OWN, PERSON, DIMMED }

data class MarkerStyle(val look: MarkerLook, val ring: Boolean)

/** The recipient map's rules, kept apart from Compose and the Maps SDK. */
object LiveMapLogic {
    const val ANIMATION_MILLIS = 1_000L
    private const val EARTH_M = 6_371_000.0

    // ---------------- marker movement ----------------

    /** Straight between [from] and [to]; [fraction] 0..1. Over a few seconds this is close enough to a great circle. */
    fun interpolate(from: Point, to: Point, fraction: Float): Point {
        val f = fraction.coerceIn(0f, 1f).toDouble()
        // Across the date line, go the short way.
        var dLng = to.lng - from.lng
        if (dLng > 180) dLng -= 360 else if (dLng < -180) dLng += 360
        var lng = from.lng + dLng * f
        if (lng > 180) lng -= 360 else if (lng < -180) lng += 360
        return Point(from.lat + (to.lat - from.lat) * f, lng)
    }

    /** The shortest turn from [from] to [to], so 359° to 1° turns 2°, not 358°. Result in 0..360. */
    fun interpolateBearing(from: Float, to: Float, fraction: Float): Float {
        var delta = (to - from) % 360f
        if (delta > 180f) delta -= 360f else if (delta < -180f) delta += 360f
        val value = (from + delta * fraction.coerceIn(0f, 1f)) % 360f
        return if (value < 0f) value + 360f else value
    }

    // ---------------- geometry ----------------

    /** The point [distanceM] from [origin] towards [bearingDeg]. */
    fun offset(origin: Point, distanceM: Double, bearingDeg: Double): Point {
        val d = distanceM / EARTH_M
        val b = Math.toRadians(bearingDeg)
        val lat1 = Math.toRadians(origin.lat)
        val lng1 = Math.toRadians(origin.lng)
        val lat2 = asin(sin(lat1) * cos(d) + cos(lat1) * sin(d) * cos(b))
        val lng2 = lng1 + atan2(sin(b) * sin(d) * cos(lat1), cos(d) - sin(lat1) * sin(lat2))
        return Point(Math.toDegrees(lat2), (Math.toDegrees(lng2) + 540) % 360 - 180)
    }

    /** The translucent cone in the direction they're heading: [spreadDeg] each side, [lengthM] long. */
    fun headingCone(center: Point, bearingDeg: Float, lengthM: Double = 60.0, spreadDeg: Float = 25f, steps: Int = 6): List<Point> {
        val arc = (0..steps).map { i ->
            offset(center, lengthM, (bearingDeg - spreadDeg + 2 * spreadDeg * i / steps).toDouble())
        }
        return listOf(center) + arc
    }

    /** Both of you on screen, with some room around; a minimum size so two close points aren't zoomed in to the street. */
    /**
     * The points "Show both of us" fits: positions only (never accuracy circles),
     * and this phone's own fix only when it's better than 1 km.
     */
    fun fitPoints(them: List<Point>, me: Point?, myAccuracyM: Double?): List<Point> =
        if (me == null || LiveLocationLogic.isApproximate(myAccuracyM)) them else them + me

    fun boundsFor(points: List<Point>, minSpanM: Double = 200.0): Box? {
        if (points.isEmpty()) return null
        var south = points.minOf { it.lat }
        var north = points.maxOf { it.lat }
        var west = points.minOf { it.lng }
        var east = points.maxOf { it.lng }
        val midLat = (south + north) / 2
        val minLatSpan = Math.toDegrees(minSpanM / EARTH_M)
        val minLngSpan = minLatSpan / max(cos(Math.toRadians(midLat)), 0.01)
        if (north - south < minLatSpan) {
            val grow = (minLatSpan - (north - south)) / 2
            south -= grow; north += grow
        }
        if (east - west < minLngSpan) {
            val grow = (minLngSpan - (east - west)) / 2
            west -= grow; east += grow
        }
        return Box(south.coerceAtLeast(-90.0), west, north.coerceAtMost(90.0), east)
    }

    // ---------------- trail ----------------

    /** How strong each trail segment is, oldest first: the newest is solid, older ones fade, never below [minAlpha]. */
    fun trailAlphas(segments: Int, minAlpha: Float = 0.25f): List<Float> =
        if (segments <= 0) emptyList()
        else List(segments) { i -> if (segments == 1) 1f else minAlpha + (1f - minAlpha) * i / (segments - 1) }

    // ---------------- the avatar ----------------

    /**
     * Your own name, as recipients see it: the profile's display name (the
     * username from sign-up), then the account's display name, then the email
     * before the @. Null when there's none: the avatar shows a person icon.
     */
    fun nameFor(profileName: String?, accountName: String?, email: String?): String? =
        listOf(profileName, accountName, email?.substringBefore('@'))
            .firstNotNullOfOrNull { it?.trim()?.takeIf(String::isNotEmpty) }

    /** Per-person avatar colours, as ARGB. None is grey: grey means "Last seen". */
    val AVATAR_COLORS: List<Long> = listOf(
        0xFF1A73E8, 0xFF188038, 0xFFC5221F, 0xFFE37400, 0xFF9334E6, 0xFF007B83, 0xFFB80672
    )

    /** The same colour for the same person, every time. */
    fun avatarColorIndex(key: String): Int = Math.floorMod(key.hashCode(), AVATAR_COLORS.size)

    /**
     * How a share's marker looks: coloured with a pulsing ring while LIVE
     * (Amica teal for your own), dimmed with no ring at "Last seen", and no
     * marker once it has ended.
     */
    fun markerStyle(status: ShareStatus, isMe: Boolean): MarkerStyle? = when (status) {
        ShareStatus.LIVE -> MarkerStyle(if (isMe) MarkerLook.OWN else MarkerLook.PERSON, ring = true)
        ShareStatus.LAST_SEEN -> MarkerStyle(MarkerLook.DIMMED, ring = false)
        ShareStatus.ENDED -> null
    }

    /** Your own position before a share starts: your colour, no ring. */
    val OWN_PREVIEW = MarkerStyle(MarkerLook.OWN, ring = false)

    fun initials(name: String): String {
        val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            words.isEmpty() -> "?"
            words.size == 1 -> words[0].take(2).uppercase()
            else -> "${words.first().first()}${words.last().first()}".uppercase()
        }
    }

    // ---------------- the sheet ----------------

    /** Where the sheet settles after a drag: a fling moves one stop, a slow drag goes to the nearest. */
    fun settle(offsetPx: Float, velocityPxPerSec: Float, anchors: Map<SheetStop, Float>): SheetStop {
        // Offsets grow downwards: FULL is the smallest, PEEK the largest.
        val ordered = anchors.entries.sortedBy { it.value }
        val nearest = ordered.minBy { abs(it.value - offsetPx) }
        if (abs(velocityPxPerSec) < 1_000f) return nearest.key
        val index = ordered.indexOfFirst { it.value > offsetPx }.let { if (it < 0) ordered.size else it }
        // Flinging up goes to the next stop above, down to the next below.
        return if (velocityPxPerSec < 0) ordered[(index - 1).coerceAtLeast(0)].key
        else ordered[index.coerceAtMost(ordered.size - 1)].key
    }

    // ---------------- the address ----------------

    /** Ask the Geocoder again only after moving 50 m, and at most every 30 seconds. */
    fun geocodeDue(last: Point?, lastAtMillis: Long?, now: Point, nowMillis: Long): Boolean {
        if (last == null || lastAtMillis == null) return true
        if (nowMillis - lastAtMillis < 30_000L) return false
        return LiveLocationLogic.distanceM(last.lat, last.lng, now.lat, now.lng) >= 50.0
    }

    // ---------------- sheet texts ----------------

    fun updatedText(ageMillis: Long): String {
        val seconds = (ageMillis / 1_000L).coerceAtLeast(0)
        return when {
            seconds < 5 -> "Updated just now"
            seconds < 60 -> "Updated $seconds s ago"
            seconds < 3_600 -> "Updated ${seconds / 60} min ago"
            else -> "Updated ${seconds / 3_600} h ago"
        }
    }

    fun distanceText(meters: Double): String = when {
        meters < 1_000 -> "${(meters / 10).roundToInt() * 10} m from you"
        meters < 10_000 -> "${"%.1f".format(meters / 1_000)} km from you"
        else -> "${(meters / 1_000).roundToInt()} km from you"
    }

    fun batteryText(percent: Int?, charging: Boolean, low: Boolean): String? = when {
        percent == null -> null
        charging -> "Battery $percent% · charging"
        low -> "Battery $percent% · very low"
        else -> "Battery $percent%"
    }
}
