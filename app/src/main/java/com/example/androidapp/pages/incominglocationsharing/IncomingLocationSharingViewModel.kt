package com.example.androidapp.pages.incominglocationsharing

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.androidapp.data.AddressLookup
import com.example.androidapp.data.AuthRepository
import com.example.androidapp.data.DeviceLocationRepository
import com.example.androidapp.data.IncomingLocationShare
import com.example.androidapp.data.IncomingLocationSharingRepository
import com.example.androidapp.data.TrustedContactRepository
import com.example.androidapp.pages.locationsharing.LiveLocationLogic
import com.example.androidapp.data.toFriendlyFirestoreMessage
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch

data class IncomingLocationSharingUiState(
    val shares: List<IncomingLocationShare> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    /** Street addresses by sharer, from the phone's own Geocoder. */
    val addresses: Map<String, String> = emptyMap(),
    /** Phone numbers by sharer, from this account's own trusted contacts. */
    val phones: Map<String, String> = emptyMap(),
    /** Where this phone is, only if location is allowed. */
    val myLocation: Point? = null,
    val myAccuracyM: Double? = null
) {
    /** This phone's position, unless it's only approximate (worse than 1 km). */
    val usableMe: Point? get() = myLocation?.takeUnless { LiveLocationLogic.isApproximate(myAccuracyM) }
}

class IncomingLocationSharingViewModel(application: Application) : AndroidViewModel(application) {
    private val authRepository = AuthRepository()
    private val repository = IncomingLocationSharingRepository()
    private val addressLookup = AddressLookup(application)
    private val deviceLocation = DeviceLocationRepository(application)
    private var listenerRegistration: ListenerRegistration? = null

    // When each sharer's address was last looked up, and where.
    private val lookedUp = mutableMapOf<String, Pair<Point, Long>>()

    var uiState by mutableStateOf(IncomingLocationSharingUiState())
        private set

    init {
        startListening()
        loadPhones()
        // Only if already allowed: this screen asks only when "Show both of us" is pressed.
        if (hasLocationPermission()) locateMe()
    }

    private fun startListening() {
        val uid = authRepository.currentUser?.uid
        if (uid == null) {
            uiState = uiState.copy(isLoading = false, errorMessage = "You must be signed in.")
            return
        }
        listenerRegistration = repository.listenForIncomingShares(recipientUid = uid) { result ->
            result.onSuccess { shares ->
                val merged = IncomingShareLogic.withEnded(uiState.shares, shares)
                // Nothing is kept about a share that ended.
                val live = merged.filterNot { it.ended }.map { it.ownerId }.toSet()
                uiState = uiState.copy(
                    shares = merged, isLoading = false, errorMessage = null,
                    addresses = uiState.addresses.filterKeys { it in live }
                )
                lookedUp.keys.retainAll(live)
                merged.filter { it.hasPosition && !it.ended }.forEach(::refreshAddress)
            }.onFailure { e ->
                uiState = uiState.copy(isLoading = false, errorMessage = e.toFriendlyFirestoreMessage())
            }
        }
    }

    private fun refreshAddress(share: IncomingLocationShare) {
        val at = Point(share.latitude, share.longitude)
        val now = System.currentTimeMillis()
        val last = lookedUp[share.ownerId]
        if (!LiveMapLogic.geocodeDue(last?.first, last?.second, at, now)) return
        lookedUp[share.ownerId] = at to now
        viewModelScope.launch {
            val address = runCatching { addressLookup.addressAt(at.lat, at.lng) }.getOrNull() ?: return@launch
            // Still sharing: an address that arrives after the share ended is dropped.
            if (uiState.shares.any { it.ownerId == share.ownerId && !it.ended }) {
                uiState = uiState.copy(addresses = uiState.addresses + (share.ownerId to address))
            }
        }
    }

    private fun loadPhones() {
        val uid = authRepository.currentUser?.uid ?: return
        TrustedContactRepository().getContacts(uid) { result ->
            result.onSuccess { contacts ->
                uiState = uiState.copy(phones = contacts
                    .filter { !it.linkedUserId.isNullOrBlank() && it.phoneNumber.isNotBlank() }
                    .associate { it.linkedUserId!! to it.phoneNumber })
            }
        }
    }

    /** This phone's position, for the distance and "Show both of us". Call only once location is allowed. */
    fun locateMe() {
        deviceLocation.getCurrentLocation { result ->
            result.onSuccess {
                uiState = uiState.copy(myLocation = Point(it.latitude, it.longitude), myAccuracyM = it.accuracyM.toDouble())
            }
        }
    }

    fun hasLocationPermission(): Boolean {
        val app = getApplication<Application>()
        return ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }

    override fun onCleared() {
        listenerRegistration?.remove()
        listenerRegistration = null
    }
}
