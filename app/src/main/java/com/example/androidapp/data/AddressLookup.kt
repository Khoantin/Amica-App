package com.example.androidapp.data

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * A street address for a position, from Android's own Geocoder: no paid
 * Geocoding API. Null when the phone has no geocoder or nothing is found.
 * Callers throttle it (LiveMapLogic.geocodeDue).
 */
class AddressLookup(context: Context) {
    private val geocoder = Geocoder(context.applicationContext)

    suspend fun addressAt(lat: Double, lng: Double): String? {
        if (!Geocoder.isPresent()) return null
        val address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { continuation ->
                geocoder.getFromLocation(lat, lng, 1, object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) {
                        if (continuation.isActive) continuation.resume(addresses.firstOrNull())
                    }

                    override fun onError(errorMessage: String?) {
                        if (continuation.isActive) continuation.resume(null)
                    }
                })
            }
        } else withContext(Dispatchers.IO) {
            @Suppress("DEPRECATION")
            runCatching { geocoder.getFromLocation(lat, lng, 1)?.firstOrNull() }.getOrNull()
        }
        return address?.let(::describe)
    }

    private fun describe(address: Address): String? =
        address.getAddressLine(0)?.takeIf { it.isNotBlank() }
            ?: listOfNotNull(address.thoroughfare, address.locality).joinToString(", ").takeIf { it.isNotBlank() }
}
