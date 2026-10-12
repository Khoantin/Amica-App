package com.example.androidapp.pages.accountsettings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.androidapp.repository.AccountInformation
import com.example.androidapp.repository.SettingsRepository
import com.example.androidapp.repository.UserDocument
import androidx.lifecycle.viewModelScope
import com.example.androidapp.repository.PasswordRepository
import kotlinx.coroutines.launch

data class AccountSettingsState(

    val accountInformation: AccountInformation = AccountInformation(),

    val locationSharingEnabled: Boolean = false,

    val disguiseEnabled: Boolean = true,

    val emailNotificationsEnabled: Boolean = true,

    val uploadedDocuments: List<UserDocument> = emptyList(),

    val failedPasscodeAttempts: List<String> = emptyList()
)


class AccountSettingsViewModel(
    private val settingsRepository: SettingsRepository = SettingsRepository(),
    private val passwordRepository: PasswordRepository? = null
) : ViewModel() {


    var settings by mutableStateOf(AccountSettingsState())
        private set


    init {
        loadSettings()
    }


    // ---------------------------------------------------------
    // LOAD SETTINGS
    // ---------------------------------------------------------

    private fun loadSettings() {

        val repositorySettings =
            settingsRepository.getSettings()

        settings = AccountSettingsState(

            accountInformation =
                repositorySettings.accountInformation,

            locationSharingEnabled =
                repositorySettings.locationSharingEnabled,

            disguiseEnabled =
                repositorySettings.disguiseEnabled,

            emailNotificationsEnabled =
                repositorySettings.emailNotificationsEnabled,

            uploadedDocuments =
                repositorySettings.uploadedDocuments
        )
    }


    // ---------------------------------------------------------
    // ACCOUNT INFORMATION
    // ---------------------------------------------------------

    fun updateAccountInformation(
        firstName: String,
        lastName: String,
        email: String,
        phoneNumber: String,
        address: String
    ) {

        val updatedAccountInformation =
            settings.accountInformation.copy(
                firstName = firstName,
                lastName = lastName,
                email = email,
                phoneNumber = phoneNumber,
                address = address
            )

        settingsRepository.updateAccountInformation(
            updatedAccountInformation
        )

        settings =
            settings.copy(
                accountInformation = updatedAccountInformation
            )
    }


    // ---------------------------------------------------------
    // LOCATION SHARING
    // ---------------------------------------------------------

    fun updateLocationSharing(
        enabled: Boolean
    ) {

        settingsRepository.updateLocationSharing(
            enabled
        )

        settings =
            settings.copy(
                locationSharingEnabled = enabled
            )
    }


    // ---------------------------------------------------------
    // DISGUISE MODE
    // ---------------------------------------------------------

    fun updateDisguiseMode(
        enabled: Boolean
    ) {

        settingsRepository.updateDisguiseMode(
            enabled
        )

        settings =
            settings.copy(
                disguiseEnabled = enabled
            )
    }


    // ---------------------------------------------------------
    // EMAIL NOTIFICATIONS
    // ---------------------------------------------------------

    fun updateEmailNotifications(
        enabled: Boolean
    ) {

        settingsRepository.updateEmailNotifications(
            enabled
        )

        settings =
            settings.copy(
                emailNotificationsEnabled = enabled
            )
    }


    // ---------------------------------------------------------
// CHANGE DISGUISE PASSCODE
// ---------------------------------------------------------

    fun changeDisguisePasscode(newPasscode: String) {
        settingsRepository.updateDisguisePasscode(newPasscode)
        viewModelScope.launch {
            passwordRepository?.savePassword(newPasscode)
        }
    }


    // ---------------------------------------------------------
    // DOCUMENTS
    // ---------------------------------------------------------

    fun refreshUploadedDocuments() {

        settings =
            settings.copy(
                uploadedDocuments =
                    settingsRepository.getUploadedDocuments()
            )
    }

    fun refreshFailedAttempts() {
        viewModelScope.launch {
            val attempts = passwordRepository?.getFailedAttempts() ?: emptyList()
            settings = settings.copy(failedPasscodeAttempts = attempts)
        }
    }


    fun addUploadedDocument(
        document: UserDocument
    ) {

        settingsRepository.addUploadedDocument(
            document
        )

        refreshUploadedDocuments()
    }


    fun setUploadedDocuments(
        documents: List<UserDocument>
    ) {

        settingsRepository.setUploadedDocuments(
            documents
        )

        refreshUploadedDocuments()
    }
}