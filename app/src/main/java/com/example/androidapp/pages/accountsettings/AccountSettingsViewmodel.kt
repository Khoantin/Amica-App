package com.example.androidapp.pages.accountsettings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.androidapp.repository.SettingsRepository

data class AccountSettingsState(
    val locationSharingEnabled: Boolean = false,
    val disguiseEnabled: Boolean = false,
    val emailNotificationsEnabled: Boolean = false
)

class AccountSettingsViewModel(
    private val settingsRepository: SettingsRepository = SettingsRepository()
) : ViewModel() {

    var settings by mutableStateOf(AccountSettingsState())
        private set

    fun updateLocationSharing(enabled: Boolean) {
        settings = settings.copy(locationSharingEnabled = enabled)
    }

    fun updateDisguiseMode(enabled: Boolean) {
        settings = settings.copy(disguiseEnabled = enabled)
    }

    fun updateEmailNotifications(enabled: Boolean) {
        settings = settings.copy(emailNotificationsEnabled = enabled)
    }
}
