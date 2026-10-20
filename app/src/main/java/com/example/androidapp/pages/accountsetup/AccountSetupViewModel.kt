package com.example.androidapp.pages.accountsetup

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.androidapp.data.AuthRepository
import com.example.androidapp.data.UserProfile
import com.example.androidapp.data.UserRepository
import com.example.androidapp.data.toFriendlyAuthMessage
import com.example.androidapp.data.toFriendlyFirestoreMessage

class AccountSetupViewModel(
    private val authRepository: AuthRepository = AuthRepository(),
    private val userRepository: UserRepository = UserRepository()
) : ViewModel() {

    var state by mutableStateOf(AccountSetupState())
        private set

    var isSubmitting by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set
    var supportUserId by mutableStateOf("")
        private set

    fun updateSupportUserId(userId: String) {
        if (!isSubmitting) {
            supportUserId = userId
        }
    }
    // Set once the Auth account exists, so a retry only redoes the profile.
    private var registeredUid: String? = null

    fun updateAccountType(accountType: String) {
        state = state.copy(accountType = accountType)
    }

    fun updatePersonalInformation(
        firstName: String,
        lastName: String,
        email: String,
        phoneNumber: String,
        address: String,
        username: String,
        password: String,
        confirmPassword: String
    ) {
        state = state.copy(
            firstName = firstName,
            lastName = lastName,
            email = email,
            phoneNumber = phoneNumber,
            address = address,
            username = username,
            password = password,
            confirmPassword = confirmPassword
        )
    }

    fun addDocument(document: String) {
        state = state.copy(uploadedDocuments = state.uploadedDocuments + document)
    }

    fun addTrustedContact(contact: TrustedContact) {
        state = state.copy(trustedContacts = state.trustedContacts + contact)
    }

    // Creates the Auth account, then the Firestore profile, then calls onSuccess.
    fun submitAccount(onSuccess: () -> Unit) {
        if (isSubmitting) return
        isSubmitting = true
        errorMessage = null

        val s = state
        val profile = UserProfile(
            displayName = s.username.trim(),
            legalName = "${s.firstName.trim()} ${s.lastName.trim()}",
            email = s.email.trim(),
            phoneNumber = s.phoneNumber.trim(),
            address = s.address.trim()
        )

        val existingUid = registeredUid
        if (existingUid != null) {
            saveProfile(existingUid, profile, onSuccess)
            return
        }

        authRepository.register(s.email.trim(), s.password) { result ->
            result
                .onSuccess { user ->
                    registeredUid = user.uid
                    state = state.copy(password = "", confirmPassword = "")
                    saveProfile(user.uid, profile, onSuccess)
                }
                .onFailure {
                    isSubmitting = false
                    errorMessage = it.toFriendlyAuthMessage()
                }
        }
    }

    private fun saveProfile(uid: String, profile: UserProfile, onSuccess: () -> Unit) {
        userRepository.createProfile(uid, profile) { result ->
            isSubmitting = false
            result
                .onSuccess { onSuccess() }
                .onFailure {
                    errorMessage =
                        "Your account was created, but saving your profile failed. " +
                                it.toFriendlyFirestoreMessage()
                }
        }
    }

    fun resetState() {
        state = AccountSetupState()
        supportUserId = ""
        registeredUid = null
        isSubmitting = false
        errorMessage = null

    }
}