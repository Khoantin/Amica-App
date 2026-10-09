package com.example.androidapp.pages.accountsetup

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

class AccountSetupViewModel : ViewModel() {
    var state by mutableStateOf(AccountSetupState())
        private set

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
        state = state.copy(
            uploadedDocuments = state.uploadedDocuments + document
        )
    }

    fun addTrustedContact(contact: TrustedContact) {
        state = state.copy(
            trustedContacts = state.trustedContacts + contact
        )
    }

    fun resetState() {
        state = AccountSetupState()
    }
}
