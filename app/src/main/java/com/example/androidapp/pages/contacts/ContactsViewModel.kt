package com.example.androidapp.pages.contacts

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.androidapp.data.AuthRepository
import com.example.androidapp.data.TrustedContact
import com.example.androidapp.data.TrustedContactRepository
import com.example.androidapp.data.toFriendlyFirestoreMessage
import java.util.UUID

data class ContactsUiState(
    val contacts: List<TrustedContact> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class ContactsViewModel(
    private val contactRepository: TrustedContactRepository = TrustedContactRepository(),
    private val authRepository: AuthRepository = AuthRepository()
) : ViewModel() {

    var state by mutableStateOf(ContactsUiState())
        private set

    init {
        loadContacts()
    }

    fun loadContacts() {
        val uid = authRepository.currentUser?.uid ?: return
        state = state.copy(isLoading = true, errorMessage = null)
        contactRepository.getContacts(uid) { result ->
            result.onSuccess { list ->
                state = state.copy(contacts = list, isLoading = false)
            }.onFailure {
                state = state.copy(
                    isLoading = false,
                    errorMessage = it.toFriendlyFirestoreMessage()
                )
            }
        }
    }

    fun saveContact(contact: TrustedContact) {
        val uid = authRepository.currentUser?.uid ?: return
        val contactToSave = if (contact.id.isBlank()) {
            contact.copy(id = UUID.randomUUID().toString())
        } else {
            contact
        }

        contactRepository.saveContact(uid, contactToSave) { result ->
            result.onSuccess {
                loadContacts()
            }.onFailure {
                state = state.copy(
                    errorMessage = it.toFriendlyFirestoreMessage()
                )
            }
        }
    }

    fun deleteContact(contactId: String) {
        val uid = authRepository.currentUser?.uid ?: return
        contactRepository.deleteContact(uid, contactId) { result ->
            result.onSuccess {
                loadContacts()
            }.onFailure {
                state = state.copy(
                    errorMessage = it.toFriendlyFirestoreMessage()
                )
            }
        }
    }
}
