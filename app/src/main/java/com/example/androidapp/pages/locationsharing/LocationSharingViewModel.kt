package com.example.androidapp.pages.locationsharing

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.androidapp.data.AuthRepository
import com.example.androidapp.data.LocationSharingRepository
import com.example.androidapp.data.TrustedContact
import com.example.androidapp.data.TrustedContactRepository
import com.example.androidapp.data.toFriendlyFirestoreMessage


data class LocationSharingUiState(
    val contacts: List<TrustedContact> = emptyList(),
    val selectedContactIds: Set<String> = emptySet(),
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val message: String? = null,
    val errorMessage: String? = null
)


class LocationSharingViewModel(
    private val authRepository: AuthRepository =
        AuthRepository(),

    private val trustedContactRepository:
    TrustedContactRepository =
        TrustedContactRepository(),

    private val locationSharingRepository:
    LocationSharingRepository =
        LocationSharingRepository()

) : ViewModel() {


    var uiState by mutableStateOf(
        LocationSharingUiState()
    )
        private set


    init {
        loadContacts()
    }


    private fun loadContacts() {

        val uid =
            authRepository.currentUser?.uid

        if (uid == null) {

            uiState =
                uiState.copy(
                    isLoading = false,
                    errorMessage =
                        "You must be signed in."
                )

            return
        }


        trustedContactRepository.getContacts(uid) {
                contactsResult ->

            contactsResult
                .onSuccess { contacts ->

                    // Only contacts where the user granted access
                    // are eligible for location sharing.
                    val eligibleContacts =
                        contacts.filter {
                            it.accessGiven
                        }

                    locationSharingRepository
                        .getSelectedContacts(uid) {
                                selectionResult ->

                            selectionResult
                                .onSuccess { selected ->

                                    uiState =
                                        uiState.copy(
                                            contacts =
                                                eligibleContacts,

                                            selectedContactIds =
                                                selected.toSet(),

                                            isLoading = false,

                                            errorMessage = null
                                        )
                                }

                                .onFailure {

                                    uiState =
                                        uiState.copy(
                                            contacts =
                                                eligibleContacts,

                                            isLoading = false,

                                            errorMessage =
                                                it.toFriendlyFirestoreMessage()
                                        )
                                }
                        }
                }

                .onFailure {

                    uiState =
                        uiState.copy(
                            isLoading = false,

                            errorMessage =
                                it.toFriendlyFirestoreMessage()
                        )
                }
        }
    }


    fun toggleContact(
        contactId: String
    ) {

        val selected =
            uiState.selectedContactIds
                .toMutableSet()

        if (
            selected.contains(contactId)
        ) {
            selected.remove(contactId)
        } else {
            selected.add(contactId)
        }


        uiState =
            uiState.copy(
                selectedContactIds =
                    selected,

                message = null,
                errorMessage = null
            )
    }


    fun saveSelection() {

        val uid =
            authRepository.currentUser?.uid
                ?: return

        uiState =
            uiState.copy(
                isSaving = true,
                message = null,
                errorMessage = null
            )


        locationSharingRepository
            .saveSelectedContacts(
                uid = uid,

                contactIds =
                    uiState
                        .selectedContactIds
                        .toList()

            ) { result ->

                uiState =
                    result.fold(

                        onSuccess = {

                            uiState.copy(
                                isSaving = false,

                                message =
                                    "Location sharing contacts saved."
                            )
                        },

                        onFailure = {

                            uiState.copy(
                                isSaving = false,

                                errorMessage =
                                    it.toFriendlyFirestoreMessage()
                            )
                        }
                    )
            }
    }
}