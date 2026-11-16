
package com.example.androidapp.pages.supportlinking

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.androidapp.data.SupportLink
import com.example.androidapp.data.SupportLinkRepository
import com.google.firebase.firestore.ListenerRegistration

class SupportLinkingViewModel(
    private val repository: SupportLinkRepository =
        SupportLinkRepository()
) : ViewModel() {

    // Six-digit pairing code input
    var pairingCode by mutableStateOf("")
        private set

    var isSubmitting by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    var successMessage by mutableStateOf<String?>(null)
        private set

    // Support user connections
    var connections by mutableStateOf<List<SupportLink>>(
        emptyList()
    )
        private set

    var isLoadingConnections by mutableStateOf(true)
        private set

    var connectionsError by mutableStateOf<String?>(null)
        private set

    private var connectionsListener: ListenerRegistration? = null

    var removingLinkId by mutableStateOf<String?>(null)
        private set

    init {
        loadConnections()
    }

    private fun loadConnections() {
        connectionsListener?.remove()
        isLoadingConnections = true

        connectionsListener =
            repository.listenToSupportConnections { result ->
                isLoadingConnections = false

                result.onSuccess { links ->
                    connections = links
                    connectionsError = null
                }.onFailure { error ->
                    connectionsError =
                        error.localizedMessage
                            ?: "Unable to load connections."
                }
            }
    }

    fun updatePairingCode(value: String) {
        pairingCode = value
            .filter { it in '0'..'9' }
            .take(6)

        errorMessage = null
        successMessage = null
    }

    fun sendLinkRequest() {
        if (pairingCode.length != 6) {
            errorMessage = "Please enter a valid 6-digit pairing code."
            return
        }

        if (isSubmitting) return

        errorMessage =
            "Pairing-code requests are not available yet."

        // Do not call repository.requestLink(pairingCode).
        // That method expects a Firebase UID, not a pairing code.
    }

    fun removeConnection(linkId: String) {
        if (removingLinkId != null) return

        removingLinkId = linkId
        errorMessage = null
        successMessage = null

        repository.removeConnection(linkId) { result ->
            removingLinkId = null

            result.onSuccess {
                successMessage =
                    "Connection removed successfully."
            }.onFailure { error ->
                errorMessage =
                    error.localizedMessage
                        ?: "Could not remove connection."
            }
        }
    }

    override fun onCleared() {
        connectionsListener?.remove()
        connectionsListener = null
        super.onCleared()
    }
}
