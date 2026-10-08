package com.example.androidapp.repository


// ---------------------------------------------------------
// ACCOUNT INFORMATION
// ---------------------------------------------------------

data class AccountInformation(
    val firstName: String = "",
    val lastName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val address: String = "",
    val accountType: String = "Normal User"
)


// ---------------------------------------------------------
// USER DOCUMENT
// ---------------------------------------------------------

data class UserDocument(
    val id: String = "",
    val name: String = "",
    val type: String = "",
    val storagePath: String = ""
)


// ---------------------------------------------------------
// USER SETTINGS
// ---------------------------------------------------------

data class UserSettings(

    val accountInformation: AccountInformation =
        AccountInformation(),

    val locationSharingEnabled: Boolean = false,

    val disguiseEnabled: Boolean = true,

    val emailNotificationsEnabled: Boolean = true,

    /*
     * We do NOT store the actual disguise passcode
     * in this temporary local model.
     *
     * This tells the UI/data layer whether a disguise
     * passcode has been configured.
     *
     * The real secure passcode implementation can later
     * be connected through Firebase/backend.
     */
    val disguisePasscodeConfigured: Boolean = false,

    val uploadedDocuments: List<UserDocument> =
        emptyList()
)


// ---------------------------------------------------------
// SETTINGS REPOSITORY
// ---------------------------------------------------------

class SettingsRepository {

    /*
     * Temporary in-memory storage.
     *
     * Khoan can replace these implementations with
     * Firebase/Firestore calls without requiring changes
     * to the Compose UI.
     */
    private var userSettings =
        UserSettings()


    // -----------------------------------------------------
    // GET SETTINGS
    // -----------------------------------------------------

    fun getSettings(): UserSettings {

        return userSettings
    }


    // -----------------------------------------------------
    // ACCOUNT INFORMATION
    // -----------------------------------------------------

    fun updateAccountInformation(
        accountInformation: AccountInformation
    ) {

        userSettings =
            userSettings.copy(
                accountInformation =
                    accountInformation
            )
    }


    // -----------------------------------------------------
    // LOCATION SHARING
    // -----------------------------------------------------

    fun updateLocationSharing(
        enabled: Boolean
    ) {

        userSettings =
            userSettings.copy(
                locationSharingEnabled =
                    enabled
            )
    }


    // -----------------------------------------------------
    // DISGUISE MODE
    // -----------------------------------------------------

    fun updateDisguiseMode(
        enabled: Boolean
    ) {

        userSettings =
            userSettings.copy(
                disguiseEnabled =
                    enabled
            )
    }


    // -----------------------------------------------------
    // EMAIL NOTIFICATIONS
    // -----------------------------------------------------

    fun updateEmailNotifications(
        enabled: Boolean
    ) {

        userSettings =
            userSettings.copy(
                emailNotificationsEnabled =
                    enabled
            )
    }


    // -----------------------------------------------------
    // DISGUISE PASSCODE
    // -----------------------------------------------------

    fun updateDisguisePasscode(
        newPasscode: String
    ) {

        /*
         * IMPORTANT:
         *
         * Do NOT persist newPasscode directly.
         *
         * This method is intentionally the handoff point
         * for the future secure Firebase/backend
         * implementation.
         *
         * The real implementation should securely create
         * and store the appropriate passcode verifier.
         */

        if (newPasscode.isBlank()) {
            return
        }


        /*
         * For now we only record that a passcode
         * has been configured.
         */

        userSettings =
            userSettings.copy(
                disguisePasscodeConfigured =
                    true
            )
    }


    // -----------------------------------------------------
    // DOCUMENTS
    // -----------------------------------------------------

    fun getUploadedDocuments():
            List<UserDocument> {

        return userSettings.uploadedDocuments
    }


    fun setUploadedDocuments(
        documents: List<UserDocument>
    ) {

        userSettings =
            userSettings.copy(
                uploadedDocuments =
                    documents
            )
    }


    fun addUploadedDocument(
        document: UserDocument
    ) {

        userSettings =
            userSettings.copy(

                uploadedDocuments =
                    userSettings
                        .uploadedDocuments +
                            document
            )
    }
}