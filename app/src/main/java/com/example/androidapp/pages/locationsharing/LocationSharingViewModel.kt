package com.example.androidapp.pages.locationsharing

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.androidapp.data.AddressLookup
import com.example.androidapp.data.AuthRepository
import com.example.androidapp.data.DeviceLocationRepository
import com.example.androidapp.data.LocationSharingRepository
import com.example.androidapp.data.TrustedContact
import com.example.androidapp.data.TrustedContactRepository
import com.example.androidapp.data.UserRepository
import com.example.androidapp.data.toFriendlyFirestoreMessage
import com.example.androidapp.pages.incominglocationsharing.LiveMapLogic
import com.example.androidapp.pages.incominglocationsharing.Point
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class LocationSharingUiState(
    /** Trusted contacts who were given access and linked their app account: the only ones a share can go to. */
    val contacts: List<TrustedContact> = emptyList(),
    val selectedContactIds: Set<String> = emptySet(),
    val isLoading: Boolean = true,
    val message: String? = null,
    val errorMessage: String? = null,
    val isGettingLocation: Boolean = false,
    /** Where this phone is: a one-off fix, or the share's own position while sharing. */
    val firstFix: LiveFix? = null,
    val address: String? = null,
    val locationError: String? = null,
    val isStartingShare: Boolean = false,
    val isStoppingShare: Boolean = false,
    /** A share is running for this account (on this phone, or another). */
    val sharingActive: Boolean = false,
    /** Null means until stopped. */
    val durationMinutes: Int? = 60,
    val startedAtMillis: Long? = null,
    val expiresAtMillis: Long? = null,
    /** Who the running share goes to, by name. */
    val sharingWith: List<String> = emptyList()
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
    private val addressLookup = AddressLookup(app)
    private var shareListener: ListenerRegistration? = null
    private var lookedUp: Pair<Point, Long>? = null
    private var recipientIds: List<String> = emptyList()

    val myUid: String get() = authRepository.currentUser?.uid.orEmpty()
    /** Null shows a person icon. The profile's name replaces the account's once it loads. */
    var myName by mutableStateOf(nameFor(profileName = null))
        private set

    var uiState by mutableStateOf(LocationSharingUiState())
        private set

    private fun nameFor(profileName: String?): String? {
        val user = authRepository.currentUser
        return LiveMapLogic.nameFor(profileName, user?.displayName, user?.email)
    }

    init {
        authRepository.currentUser?.uid?.let { uid ->
            UserRepository().getProfile(uid) { result -> result.onSuccess { myName = nameFor(it?.displayName) } }
        }
        if (LiveShareStore.consumeCutOff(app)) {
            uiState = uiState.copy(message = "Sharing stopped when the app was closed or the phone restarted. Share again to continue.")
        }
        loadContacts()
        listenToShare()
    }

    private fun loadContacts() {
        val uid = authRepository.currentUser?.uid
        if (uid == null) {
            uiState = uiState.copy(isLoading = false, errorMessage = "You must be signed in.")
            return
        }
        trustedContactRepository.getContacts(uid) { contactsResult ->
            contactsResult.onSuccess { contacts ->
                val eligible = contacts.filter { it.accessGiven && !it.linkedUserId.isNullOrBlank() }
                locationSharingRepository.getSelectedContacts(uid) { selectionResult ->
                    // The last selection is only a starting point; a missing one isn't an error.
                    val selected = selectionResult.getOrNull().orEmpty().toSet()
                    uiState = uiState.copy(
                        contacts = eligible,
                        selectedContactIds = selected.intersect(eligible.map { it.id }.toSet()),
                        isLoading = false
                    )
                    updateSharingWith()
                }
            }.onFailure { e ->
                uiState = uiState.copy(isLoading = false, errorMessage = e.toFriendlyFirestoreMessage())
            }
        }
    }

    /** The share as the server has it: whether it runs, its times, who it goes to, and its latest position. */
    private fun listenToShare() {
        val uid = authRepository.currentUser?.uid ?: return
        shareListener = locationSharingRepository.shareDocument(uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                uiState = uiState.copy(errorMessage = error.toFriendlyFirestoreMessage())
                return@addSnapshotListener
            }
            if (snapshot == null || !snapshot.exists()) {
                recipientIds = emptyList()
                uiState = uiState.copy(sharingActive = false, startedAtMillis = null, expiresAtMillis = null, sharingWith = emptyList())
                return@addSnapshotListener
            }
            recipientIds = (snapshot.get("recipientIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
            uiState = uiState.copy(
                sharingActive = true,
                startedAtMillis = snapshot.getTimestamp("startedAt")?.toDate()?.time,
                expiresAtMillis = snapshot.getTimestamp("expiresAt")?.toDate()?.time,
                firstFix = snapshot.toFix() ?: uiState.firstFix
            )
            updateSharingWith()
            uiState.firstFix?.let(::refreshAddress)
        }
    }

    private fun DocumentSnapshot.toFix(): LiveFix? {
        val lat = getDouble("lat") ?: return null
        val lng = getDouble("lng") ?: return null
        return LiveFix(lat, lng, getDouble("accuracyM")?.toFloat() ?: 0f, getDouble("speedMps")?.toFloat(),
            getDouble("bearingDeg")?.toFloat(), getTimestamp("fixAt")?.toDate()?.time ?: 0L)
    }

    private fun updateSharingWith() {
        val byUid = uiState.contacts.associate { it.linkedUserId to it.name }
        uiState = uiState.copy(sharingWith = recipientIds.map { byUid[it] ?: "a contact" })
    }

    private fun refreshAddress(fix: LiveFix) {
        val at = Point(fix.lat, fix.lng)
        val now = System.currentTimeMillis()
        if (!LiveMapLogic.geocodeDue(lookedUp?.first, lookedUp?.second, at, now)) return
        lookedUp = at to now
        viewModelScope.launch {
            runCatching { addressLookup.addressAt(at.lat, at.lng) }.getOrNull()?.let { uiState = uiState.copy(address = it) }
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

    /** Call only once location is allowed. */
    fun getCurrentLocation() {
        uiState = uiState.copy(isGettingLocation = true, locationError = null)
        deviceLocationRepository.getCurrentLocation { result ->
            result.onSuccess { location ->
                val fix = LiveFix(location.latitude, location.longitude, location.accuracyM, location.speedMps,
                    location.bearingDeg, location.fixAtMillis)
                // While sharing, the share's own position is the one shown.
                uiState = uiState.copy(isGettingLocation = false, locationError = null,
                    firstFix = if (uiState.sharingActive) uiState.firstFix ?: fix else fix)
                refreshAddress(uiState.firstFix ?: fix)
            }.onFailure { e ->
                uiState = uiState.copy(isGettingLocation = false, locationError = e.message ?: "Unable to get your location.")
            }
        }
    }

    /** Starts on the server (which picks the recipients), then the service. Call while this screen is visible. */
    fun startSharing() {
        val uid = authRepository.currentUser?.uid
        if (uid == null) {
            uiState = uiState.copy(errorMessage = "You must be signed in.")
            return
        }
        val chosen = uiState.contacts.filter { it.id in uiState.selectedContactIds }
        if (chosen.isEmpty()) {
            uiState = uiState.copy(errorMessage = "Choose at least one contact.")
            return
        }
        uiState = uiState.copy(isStartingShare = true, message = null, errorMessage = null, locationError = null)
        // Remembered as next time's starting choice; not needed for this share.
        locationSharingRepository.saveSelectedContacts(uid, chosen.map { it.id }) {}
        viewModelScope.launch {
            try {
                val started = locationSharingRepository.start(uid, chosen.map { it.id }, uiState.durationMinutes, uiState.firstFix)
                LiveShareStore.save(app, LiveShare(uid, started.shareId, started.startedAtMillis, started.expiresAtMillis))
                LocationShareService.start(app)
                uiState = uiState.copy(isStartingShare = false, sharingActive = true,
                    startedAtMillis = started.startedAtMillis, expiresAtMillis = started.expiresAtMillis)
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

    override fun onCleared() {
        shareListener?.remove()
        shareListener = null
    }

    private fun Exception.toStartMessage(): String = when ((this as? FirebaseFunctionsException)?.details.let { it as? Map<*, *> }?.get("reason")) {
        "not_linked" -> "A selected contact hasn't linked their app account yet."
        "recipient_inactive" -> "A selected contact's account isn't active."
        else -> (this as? FirebaseFunctionsException)?.message ?: "Could not start sharing. Check your connection and try again."
    }
}
