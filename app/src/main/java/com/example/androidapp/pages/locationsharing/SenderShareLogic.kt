package com.example.androidapp.pages.locationsharing

/** Where the location permission stands on the sharing screen. */
enum class PermissionStep {
    /** Allowed. */
    READY,
    /** Not asked yet: explain first, then ask. */
    EXPLAIN,
    /** Refused once; asking again still shows the system dialog. */
    DENIED,
    /** "Don't ask again", or refused twice: only Settings can turn it on. */
    BLOCKED
}

/** The sender's screen, as plain logic. */
object SenderShareLogic {

    /**
     * [refused] is whether the last request this screen made was refused.
     * Android shows no rationale both before the first ask and once it's
     * blocked, so a refusal without a rationale means blocked.
     */
    fun permissionStep(granted: Boolean, refused: Boolean, showRationale: Boolean): PermissionStep = when {
        granted -> PermissionStep.READY
        !refused -> PermissionStep.EXPLAIN
        showRationale -> PermissionStep.DENIED
        else -> PermissionStep.BLOCKED
    }

    /** Samsung's battery saver stops background apps; only shown there, and only while it applies. */
    fun showBatteryWarning(manufacturer: String, ignoringOptimizations: Boolean): Boolean =
        manufacturer.trim().equals("samsung", ignoreCase = true) && !ignoringOptimizations

    /** "Sharing with Ana", "Sharing with Ana and Ben", "Sharing with Ana, Ben and Cy". */
    fun sharingWithText(names: List<String>): String {
        val clean = names.map { it.trim() }.filter { it.isNotEmpty() }
        return when (clean.size) {
            0 -> "Sharing your live location"
            1 -> "Sharing with ${clean[0]}"
            else -> "Sharing with ${clean.dropLast(1).joinToString(", ")} and ${clean.last()}"
        }
    }

    /** How long it's been sharing: "Started just now", "Sharing for 12 min", "Sharing for 1 h 05 min". */
    fun elapsedText(elapsedMillis: Long): String {
        val minutes = (elapsedMillis.coerceAtLeast(0L) / 60_000L).toInt()
        return when {
            minutes < 1 -> "Started just now"
            minutes < 60 -> "Sharing for $minutes min"
            else -> "Sharing for ${minutes / 60} h ${(minutes % 60).toString().padStart(2, '0')} min"
        }
    }

    /** "Accurate to 12 m", or null without a usable accuracy. */
    fun accuracyText(accuracyM: Float?): String? =
        accuracyM?.takeIf { it > 0f }?.let { "Accurate to ${Math.round(it)} m" }
}
