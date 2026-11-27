package com.example.androidapp.pages.locationsharing

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.androidapp.data.AuthRepository
import com.example.androidapp.data.DeviceLocationRepository
import com.example.androidapp.data.LocationSharingRepository
import com.example.androidapp.data.TrustedContact
import com.example.androidapp.data.TrustedContactRepository
import com.example.androidapp.data.toFriendlyFirestoreMessage
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class LocationSharingUiState(
    val contacts: List<TrustedContact> = emptyList(),
    val selectedContactIds: Set<String> = emptySet(),
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val message: String? = null,
    val errorMessage: String? = null,
    val isGettingLocation: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val firstFix: LiveFix? = null,
    val locationError: String? = null,
    val isStartingShare: Boolean = false,
    val isStoppingShare: Boolean = false,
    /** A share is running for this account (on this phone, or another). */
    val sharingActive: Boolean = false,
    /** Null means until stopped. */
    val durationMinutes: Int? = 60,
    val expiresAtMillis: Long? = null
)

/**
 * The sharing screen. The share itself runs in [LocationShareService], so
 * leaving this screen, the cover and the screen turning off don't stop it.
 */
class LocationSharingViewModel(application: Application) : AndroidViewModel(application) {
    private val app get() = getApplication<Application>()
    private val authRepository = AuthRepository()
    private val trustedContactRepository = TrustedContactRepository()
    private val locationSharingRepository = LocationSharingRepository()
    private val deviceLocationRepository = DeviceLocationRepository(app)

    var uiState by mutableStateOf(LocationSharingUiState())
        private set

    init {
        if (LiveShareStore.consumeCutOff(app)) {
            uiState = uiState.copy(message = "Sharing stopped when the app was closed or the phone restarted. Share again to continue.")
        }
        loadContacts()
        viewModelScope.launch {
            LocationShareService.running.collect { running ->
                if (running != null) uiState = uiState.copy(sharingActive = true, expiresAtMillis = running.expiresAtMillis)
                else if (uiState.sharingActive && !uiState.isStoppingShare) loadSharingStatus()
            }
        }
    }

    private fun loadContacts() {
        val uid = authRepository.currentUser?.uid
        if (uid == null) {
            uiState = uiState.copy(isLoading = false, errorMessage = "You must be signed in.")
            return
        }
        trustedContactRepository.getContacts(uid) { contactsResult ->
            contactsResult.onSuccess { contacts ->
                val eligible = contacts.filter { it.accessGiven }
                locationSharingRepository.getSelectedContacts(uid) { selectionResult ->
                    selectionResult.onSuccess { selected ->
                        uiState = uiState.copy(contacts = eligible, selectedContactIds = selected.toSet(), isLoading = false, errorMessage = null)
                        loadSharingStatus()
                    }.onFailure { e ->
                        uiState = uiState.copy(contacts = eligible, isLoading = false, errorMessage = e.toFriendlyFirestoreMessage())
                    }
                }
            }.onFailure { e ->
                uiState = uiState.copy(isLoading = false, errorMessage = e.toFriendlyFirestoreMessage())
            }
        }
    }

    /** Whether this account is sharing, as the server has it; a share from another phone counts too. */
    private fun loadSharingStatus() {
        val uid = authRepository.currentUser?.uid ?: return
        if (LocationShareService.running.value != null) return
        viewModelScope.launch {
            try {
                val snapshot = locationSharingRepository.shareDocument(uid).get().await()
                if (LocationShareService.running.value != null) return@launch
                uiState = uiState.copy(
                    sharingActive = snapshot.exists(),
                    expiresAtMillis = snapshot.getTimestamp("expiresAt")?.toDate()?.time
                )
            } catch (e: Exception) {
                uiState = uiState.copy(errorMessage = e.toFriendlyFirestoreMessage())
            }
        }
    }

    fun toggleContact(contactId: String) {
        if (uiState.sharingActive) return
        val selected = uiState.selectedContactIds.toMutableSet()
        if (!selected.add(contactId)) selected.remove(contactId)
        uiState = uiState.copy(selectedContactIds = selected, message = null, errorMessage = null)
    }

    fun chooseDuration(minutes: Int?) {
        if (!uiState.sharingActive) uiState = uiState.copy(durationMinutes = minutes)
    }

    fun saveSelection() {
        val uid = authRepository.currentUser?.uid ?: return
        uiState = uiState.copy(isSaving = true, message = null, errorMessage = null)
        locationSharingRepository.saveSelectedContacts(uid, uiState.selectedContactIds.toList()) { result ->
            uiState = result.fold(
                { uiState.copy(isSaving = false, message = "Location sharing contacts saved.") },
                { uiState.copy(isSaving = false, errorMessage = it.toFriendlyFirestoreMessage()) }
            )
        }
    }

    fun getCurrentLocation() {
        uiState = uiState.copy(isGettingLocation = true, locationError = null, message = null)
        deviceLocationRepository.getCurrentLocation { result ->
            result.onSuccess { location ->
                uiState = uiState.copy(
                    isGettingLocation = false, latitude = location.latitude, longitude = location.longitude,
                    firstFix = LiveFix(location.latitude, location.longitude, location.accuracyM, location.speedMps,
                        location.bearingDeg, location.fixAtMillis),
                    locationError = null
                )
            }.onFailure { e ->
                uiState = uiState.copy(isGettingLocation = false, locationError = e.message ?: "Unable to get current location.")
            }
        }
    }

    fun locationPermissionDenied() {
        uiState = uiState.copy(isGettingLocation = false, locationError = "Location permission is required to share your location.")
    }

    /** Starts on the server (which picks the recipients), then the service. Call while this screen is visible. */
    fun startSharing() {
        val uid = authRepository.currentUser?.uid
        if (uid == null) {
            uiState = uiState.copy(errorMessage = "You must be signed in.")
            return
        }
        val linked = uiState.contacts.filter { it.id in uiState.selectedContactIds && !it.linkedUserId.isNullOrBlank() }
        if (linked.isEmpty()) {
            uiState = uiState.copy(errorMessage = "Select at least one contact who has linked their app account.")
            return
        }
        uiState = uiState.copy(isStartingShare = true, message = null, errorMessage = null, locationError = null)
        viewModelScope.launch {
            try {
                val started = locationSharingRepository.start(uid, linked.map { it.id }, uiState.durationMinutes, uiState.firstFix)
                LiveShareStore.save(app, LiveShare(uid, started.shareId, started.startedAtMillis, started.expiresAtMillis))
                LocationShareService.start(app)
                uiState = uiState.copy(isStartingShare = false, sharingActive = true, expiresAtMillis = started.expiresAtMillis,
                    message = "Sharing your live location with ${linked.joinToString { it.name }}.")
            } catch (e: Exception) {
                uiState = uiState.copy(isStartingShare = false, errorMessage = e.toStartMessage())
            }
        }
    }

    fun addTime(minutes: Int) {
        val uid = authRepository.currentUser?.uid ?: return
        val extended = LiveLocationLogic.addTime(uiState.expiresAtMillis, System.currentTimeMillis(), minutes)
        if (extended == null) {
            uiState = uiState.copy(errorMessage = "It can't be extended past 4 hours from now.")
            return
        }
        viewModelScope.launch {
            try {
                locationSharingRepository.addTime(uid, extended)
                // The service picks the new end up from the share itself.
                uiState = uiState.copy(expiresAtMillis = extended, message = "Added $minutes minutes.", errorMessage = null)
            } catch (e: Exception) {
                uiState = uiState.copy(errorMessage = e.toFriendlyFirestoreMessage())
            }
        }
    }

    /** Ends the share: the position, the trail and who it went to are deleted. */
    fun stopSharing() {
        val uid = authRepository.currentUser?.uid ?: return
        uiState = uiState.copy(isStoppingShare = true, message = null, errorMessage = null)
        val runningHere = LocationShareService.running.value != null
        LiveShareStore.clear(app)
        if (runningHere) LocationShareService.stop(app)
        viewModelScope.launch {
            try {
                // Also when running here: if the service is slow, recipients still see it end now.
                locationSharingRepository.end(uid).await()
                uiState = uiState.copy(isStoppingShare = false, sharingActive = false, expiresAtMillis = null,
                    message = "Live location sharing stopped.")
            } catch (e: Exception) {
                uiState = uiState.copy(isStoppingShare = false, errorMessage = e.toFriendlyFirestoreMessage())
            }
        }
    }

    private fun Exception.toStartMessage(): String = when ((this as? FirebaseFunctionsException)?.details.let { it as? Map<*, *> }?.get("reason")) {
        "not_linked" -> "A selected contact hasn't linked their app account yet."
        "recipient_inactive" -> "A selected contact's account isn't active."
        else -> (this as? FirebaseFunctionsException)?.message ?: "Could not start sharing. Check your connection and try again."
    }
}
