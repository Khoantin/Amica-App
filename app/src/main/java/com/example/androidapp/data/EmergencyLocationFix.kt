package com.example.androidapp.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/** One-off locations for alerts nobody is watching. Never asks for the permission. */
object EmergencyLocationFix {
    const val FRESH_MAX_MILLIS = 60_000L
    const val LAST_KNOWN_MAX_MILLIS = 120_000L

    fun hasPermission(context: Context): Boolean =
        listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    fun snapshot(location: Location, maxAgeMillis: Long): EmergencyLocationSnapshot? {
        val age = (SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos) / 1_000_000L
        if (age !in 0L..maxAgeMillis || !location.hasAccuracy()) return null
        return EmergencyLocationSnapshot(location.latitude, location.longitude, location.accuracy.toDouble(), location.time)
            .takeIf { it.isValid() }
    }

    /**
     * A fresh fix within [timeoutMillis], or the last known one up to 2 minutes
     * old. Null without permission; in the background Android often gives
     * nothing, so callers need something to fall back on.
     */
    @SuppressLint("MissingPermission")
    suspend fun quick(context: Context, timeoutMillis: Long): EmergencyLocationSnapshot? {
        if (!hasPermission(context)) return null
        val token = CancellationTokenSource()
        val client = LocationServices.getFusedLocationProviderClient(context)
        val lastKnown = client.lastLocation
        val fresh = try {
            withTimeoutOrNull(timeoutMillis) {
                client.getCurrentLocation(
                    CurrentLocationRequest.Builder().setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                        .setMaxUpdateAgeMillis(30_000L).setDurationMillis(timeoutMillis).build(), token.token
                ).await()
            }
        } catch (_: Exception) {
            // A cancelled location task is a failure too, unless this really was cancelled.
            currentCoroutineContext().ensureActive()
            null
        } finally {
            token.cancel()
        }
        return fresh?.let { snapshot(it, FRESH_MAX_MILLIS) }
            ?: (if (lastKnown.isSuccessful) lastKnown.result else null)?.let { snapshot(it, LAST_KNOWN_MAX_MILLIS) }
    }
}
