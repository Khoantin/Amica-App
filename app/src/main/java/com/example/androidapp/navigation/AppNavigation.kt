package com.example.androidapp.navigation

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import com.example.androidapp.data.AuthRepository
import com.example.androidapp.data.UserRepository
import com.example.androidapp.pages.accountsettings.AccountSettingsPage
import com.example.androidapp.pages.accountsettings.AccountSettingsViewModel
import com.example.androidapp.pages.accountsetup.AccountCreatedStep
import com.example.androidapp.pages.accountsetup.AccountLandingStep
import com.example.androidapp.pages.accountsetup.AccountSetupViewModel
import com.example.androidapp.pages.accountsetup.AccountTypeStep
import com.example.androidapp.pages.accountsetup.DocumentsStep
import com.example.androidapp.pages.accountsetup.PersonalInformationStep
import com.example.androidapp.pages.accountsetup.TrustedContactsStep
import com.example.androidapp.pages.dashboardpage.DashboardPage
import com.example.androidapp.pages.locationsharing.LocationSharingScreen
import com.example.androidapp.pages.login.LoginScreen
import com.example.androidapp.pages.login.LoginViewModel
import com.example.androidapp.pages.quickexit.ExitButtonViewModel
import com.example.androidapp.pages.weather.PasscodeScreenWithViewModel
import com.example.androidapp.pages.weather.PasscodeSetupScreen
import com.example.androidapp.pages.weather.PasscodeSetupViewModel
import com.example.androidapp.pages.weather.WeatherAppViewModel
import com.example.androidapp.repository.LocalPasswordRepository
import com.example.androidapp.repository.SettingsRepository
import com.example.androidapp.weather.WeatherScreen
import kotlinx.coroutines.launch


@Composable
fun AppNavigation() {

    val mainNavController =
        rememberNavController()


    NavHost(
        navController =
            mainNavController,

        startDestination =
            "weather"
    ) {


        // ---------------------------------------------------------
        // WEATHER DISGUISE
        // ---------------------------------------------------------

        composable("weather") {

            val appContext =
                LocalContext.current.applicationContext

            val settingsRepo =
                remember {
                    SettingsRepository(
                        appContext
                    )
                }

            val disguiseEnabled =
                settingsRepo
                    .getSettings()
                    .disguiseEnabled


            LaunchedEffect(
                disguiseEnabled
            ) {

                if (!disguiseEnabled) {

                    val hasPasscode =
                        LocalPasswordRepository(
                            appContext
                        )
                            .hasPassword()

                    val signedIn =
                        AuthRepository()
                            .currentUser != null


                    val destination =
                        if (
                            hasPasscode &&
                            signedIn
                        ) {
                            "dashboard"
                        } else if (
                            signedIn
                        ) {
                            "createPasscode"
                        } else {
                            "accountSetup"
                        }


                    mainNavController
                        .navigate(
                            destination
                        ) {

                            popUpTo(
                                "weather"
                            ) {
                                inclusive = true
                            }
                        }
                }
            }


            if (disguiseEnabled) {

                WeatherScreen(
                    onContactUsClick = {

                        mainNavController
                            .navigate(
                                "passcode"
                            )
                    }
                )
            }
        }


        // ---------------------------------------------------------
        // LOCATION SHARING
        // ---------------------------------------------------------

        composable(
            "locationSharing"
        ) {

            LocationSharingScreen(
                onBackClick = {

                    mainNavController
                        .popBackStack()
                }
            )
        }


        // ---------------------------------------------------------
        // PASSCODE
        // ---------------------------------------------------------

        composable(
            "passcode"
        ) {

            val appContext =
                LocalContext.current.applicationContext


            val passcodeViewModel:
                    WeatherAppViewModel =
                viewModel(

                    factory =
                        viewModelFactory {

                            initializer {

                                WeatherAppViewModel(
                                    LocalPasswordRepository(
                                        appContext
                                    )
                                )
                            }
                        }
                )


            val isUnlocked by
            passcodeViewModel
                .isUnlocked
                .collectAsState()


            val needsPasscode by
            passcodeViewModel
                .needsPasscode
                .collectAsState()


            LaunchedEffect(
                isUnlocked,
                needsPasscode
            ) {

                val signedIn =
                    AuthRepository()
                        .currentUser != null


                val destination =
                    when {

                        isUnlocked -> {

                            if (signedIn) {
                                "dashboard"
                            } else {
                                "accountSetup"
                            }
                        }


                        needsPasscode == false -> {

                            if (signedIn) {
                                "createPasscode"
                            } else {
                                "accountSetup"
                            }
                        }


                        else ->
                            null
                    }


                if (
                    destination != null
                ) {

                    mainNavController
                        .navigate(
                            destination
                        ) {

                            popUpTo(
                                "passcode"
                            ) {
                                inclusive = true
                            }
                        }
                }
            }


            if (
                needsPasscode == true
            ) {

                PasscodeScreenWithViewModel(
                    viewModel =
                        passcodeViewModel
                )
            }
        }


        // ---------------------------------------------------------
        // CREATE PASSCODE
        // ---------------------------------------------------------

        composable(
            "createPasscode"
        ) {

            val appContext =
                LocalContext.current.applicationContext


            val setupViewModel:
                    PasscodeSetupViewModel =
                viewModel(

                    factory =
                        viewModelFactory {

                            initializer {

                                PasscodeSetupViewModel(
                                    LocalPasswordRepository(
                                        appContext
                                    )
                                )
                            }
                        }
                )


            val isDone by
            setupViewModel
                .isDone
                .collectAsState()


            LaunchedEffect(
                isDone
            ) {

                if (isDone) {

                    mainNavController
                        .navigate(
                            "dashboard"
                        ) {

                            popUpTo(
                                "createPasscode"
                            ) {
                                inclusive = true
                            }
                        }
                }
            }


            PasscodeSetupScreen(
                viewModel =
                    setupViewModel
            )
        }


        // ---------------------------------------------------------
        // POST AUTH
        // ---------------------------------------------------------

        composable(
            "postAuth"
        ) {

            val appContext =
                LocalContext.current.applicationContext


            LaunchedEffect(Unit) {

                val hasPasscode =
                    LocalPasswordRepository(
                        appContext
                    )
                        .hasPassword()


                val destination =
                    if (hasPasscode) {
                        "dashboard"
                    } else {
                        "createPasscode"
                    }


                mainNavController
                    .navigate(
                        destination
                    ) {

                        popUpTo(
                            "postAuth"
                        ) {
                            inclusive = true
                        }
                    }
            }
        }


        // ---------------------------------------------------------
        // DASHBOARD
        // ---------------------------------------------------------

        composable(
            "dashboard"
        ) {

            var userName by
            remember {
                mutableStateOf("")
            }


            LaunchedEffect(Unit) {

                val uid =
                    AuthRepository()
                        .currentUser
                        ?.uid
                        ?: return@LaunchedEffect


                UserRepository()
                    .getProfile(
                        uid
                    ) { result ->

                        result.onSuccess {
                                profile ->

                            if (
                                profile != null &&
                                profile.displayName
                                    .isNotBlank()
                            ) {

                                userName =
                                    profile.displayName
                            }
                        }
                    }
            }


            val exitButtonViewModel:
                    ExitButtonViewModel =
                viewModel()


            DashboardPage(

                userName =
                    userName,

                exitButtonViewModel =
                    exitButtonViewModel,


                onSettingsClick = {

                    mainNavController
                        .navigate(
                            "accountSettings"
                        )
                },


                onNotesClick = {},


                onMessagesClick = {},


                onContactsClick = {},


                onResourcesClick = {},


                onDocumentsClick = {

                    mainNavController
                        .navigate(
                            "accountSettings"
                        )
                },


                // IMPORTANT:
                // Location Sharing navigation belongs here,
                // not inside dashboard.kt.
                onLocationSharingClick = {

                    mainNavController
                        .navigate(
                            "locationSharing"
                        )
                },


                onEmergencyClick = {},


                onQuickExit = {

                    mainNavController
                        .navigate(
                            "weather"
                        ) {

                            popUpTo(
                                mainNavController
                                    .graph
                                    .id
                            ) {
                                inclusive = true
                            }

                            launchSingleTop =
                                true
                        }
                }
            )
        }


        // ---------------------------------------------------------
        // LOGIN
        // ---------------------------------------------------------

        composable(
            "login"
        ) {

            val loginViewModel:
                    LoginViewModel =
                viewModel()


            LoginScreen(

                viewModel =
                    loginViewModel,

                onBackClick = {

                    mainNavController
                        .popBackStack()
                },

                onLoginSuccess = {

                    mainNavController
                        .navigate(
                            "postAuth"
                        ) {

                            popUpTo(
                                "accountSetup"
                            ) {
                                inclusive = true
                            }
                        }
                }
            )
        }


        // ---------------------------------------------------------
        // ACCOUNT SETTINGS
        // ---------------------------------------------------------

        composable(
            "accountSettings"
        ) {

            val scope =
                rememberCoroutineScope()


            val appContext =
                LocalContext.current.applicationContext


            val accountSettingsViewModel:
                    AccountSettingsViewModel =
                viewModel(

                    factory =
                        viewModelFactory {

                            initializer {

                                AccountSettingsViewModel(

                                    settingsRepository =
                                        SettingsRepository(
                                            appContext
                                        ),

                                    passwordRepository =
                                        LocalPasswordRepository(
                                            appContext
                                        ),

                                    authRepository =
                                        AuthRepository(),

                                    userRepository =
                                        UserRepository()
                                )
                            }
                        }
                )


            val exitButtonViewModel:
                    ExitButtonViewModel =
                viewModel()


            AccountSettingsPage(

                viewModel =
                    accountSettingsViewModel,

                exitButtonViewModel =
                    exitButtonViewModel,


                onBackButtonClick = {

                    mainNavController
                        .navigate(
                            "dashboard"
                        )
                },


                onUploadedDocumentsClick = {},


                onChangePasscodeClick = {},


                onAccountInfoClick = {},


                onLogoutClick = {

                    scope.launch {

                        LocalPasswordRepository(
                            appContext
                        )
                            .clearPassword()


                        appContext
                            .getSharedPreferences(
                                "app_settings",
                                Context.MODE_PRIVATE
                            )
                            .edit()
                            .clear()
                            .commit()


                        AuthRepository()
                            .logout()


                        mainNavController
                            .navigate(
                                "weather"
                            ) {

                                popUpTo(
                                    mainNavController
                                        .graph
                                        .id
                                ) {
                                    inclusive = true
                                }

                                launchSingleTop =
                                    true
                            }
                    }
                },


                onQuickExit = {

                    mainNavController
                        .navigate(
                            "weather"
                        ) {

                            popUpTo(
                                mainNavController
                                    .graph
                                    .id
                            ) {
                                inclusive = true
                            }

                            launchSingleTop =
                                true
                        }
                }
            )
        }


        // ---------------------------------------------------------
        // ACCOUNT SETUP FLOW
        // ---------------------------------------------------------

        navigation(
            startDestination =
                "accountSetup/landing",

            route =
                "accountSetup"
        ) {


            // -----------------------------------------------------
            // LANDING
            // -----------------------------------------------------

            composable(
                "accountSetup/landing"
            ) {

                AccountLandingStep(

                    onLoginClick = {

                        mainNavController
                            .navigate(
                                "login"
                            )
                    },

                    onCreateAccountClick = {

                        mainNavController
                            .navigate(
                                "accountSetup/type"
                            )
                    }
                )
            }


            // -----------------------------------------------------
            // ACCOUNT TYPE
            // -----------------------------------------------------

            composable(
                "accountSetup/type"
            ) { backStackEntry ->

                val parentEntry =
                    remember(
                        backStackEntry
                    ) {

                        mainNavController
                            .getBackStackEntry(
                                "accountSetup"
                            )
                    }


                val setupViewModel:
                        AccountSetupViewModel =
                    viewModel(
                        parentEntry
                    )


                AccountTypeStep(

                    selectedAccountType =
                        setupViewModel
                            .state
                            .accountType,

                    onAccountTypeSelected = {

                        setupViewModel
                            .updateAccountType(
                                it
                            )
                    },

                    onBackClick = {

                        mainNavController
                            .popBackStack()
                    },

                    onContinueClick = {

                        mainNavController
                            .navigate(
                                "accountSetup/personal"
                            )
                    }
                )
            }


            // -----------------------------------------------------
            // PERSONAL INFORMATION
            // -----------------------------------------------------

            composable(
                "accountSetup/personal"
            ) { backStackEntry ->

                val parentEntry =
                    remember(
                        backStackEntry
                    ) {

                        mainNavController
                            .getBackStackEntry(
                                "accountSetup"
                            )
                    }


                val setupViewModel:
                        AccountSetupViewModel =
                    viewModel(
                        parentEntry
                    )


                PersonalInformationStep(

                    firstName =
                        setupViewModel
                            .state
                            .firstName,

                    onFirstNameChange = { fn ->

                        setupViewModel
                            .updatePersonalInformation(

                                firstName =
                                    fn,

                                lastName =
                                    setupViewModel
                                        .state
                                        .lastName,

                                email =
                                    setupViewModel
                                        .state
                                        .email,

                                phoneNumber =
                                    setupViewModel
                                        .state
                                        .phoneNumber,

                                address =
                                    setupViewModel
                                        .state
                                        .address,

                                username =
                                    setupViewModel
                                        .state
                                        .username,

                                password =
                                    setupViewModel
                                        .state
                                        .password,

                                confirmPassword =
                                    setupViewModel
                                        .state
                                        .confirmPassword
                            )
                    },


                    lastName =
                        setupViewModel
                            .state
                            .lastName,

                    onLastNameChange = { ln ->

                        setupViewModel
                            .updatePersonalInformation(

                                firstName =
                                    setupViewModel
                                        .state
                                        .firstName,

                                lastName =
                                    ln,

                                email =
                                    setupViewModel
                                        .state
                                        .email,

                                phoneNumber =
                                    setupViewModel
                                        .state
                                        .phoneNumber,

                                address =
                                    setupViewModel
                                        .state
                                        .address,

                                username =
                                    setupViewModel
                                        .state
                                        .username,

                                password =
                                    setupViewModel
                                        .state
                                        .password,

                                confirmPassword =
                                    setupViewModel
                                        .state
                                        .confirmPassword
                            )
                    },


                    email =
                        setupViewModel
                            .state
                            .email,

                    onEmailChange = { email ->

                        setupViewModel
                            .updatePersonalInformation(

                                firstName =
                                    setupViewModel
                                        .state
                                        .firstName,

                                lastName =
                                    setupViewModel
                                        .state
                                        .lastName,

                                email =
                                    email,

                                phoneNumber =
                                    setupViewModel
                                        .state
                                        .phoneNumber,

                                address =
                                    setupViewModel
                                        .state
                                        .address,

                                username =
                                    setupViewModel
                                        .state
                                        .username,

                                password =
                                    setupViewModel
                                        .state
                                        .password,

                                confirmPassword =
                                    setupViewModel
                                        .state
                                        .confirmPassword
                            )
                    },


                    phoneNumber =
                        setupViewModel
                            .state
                            .phoneNumber,

                    onPhoneNumberChange = { phone ->

                        setupViewModel
                            .updatePersonalInformation(

                                firstName =
                                    setupViewModel
                                        .state
                                        .firstName,

                                lastName =
                                    setupViewModel
                                        .state
                                        .lastName,

                                email =
                                    setupViewModel
                                        .state
                                        .email,

                                phoneNumber =
                                    phone,

                                address =
                                    setupViewModel
                                        .state
                                        .address,

                                username =
                                    setupViewModel
                                        .state
                                        .username,

                                password =
                                    setupViewModel
                                        .state
                                        .password,

                                confirmPassword =
                                    setupViewModel
                                        .state
                                        .confirmPassword
                            )
                    },


                    address =
                        setupViewModel
                            .state
                            .address,

                    onAddressChange = { address ->

                        setupViewModel
                            .updatePersonalInformation(

                                firstName =
                                    setupViewModel
                                        .state
                                        .firstName,

                                lastName =
                                    setupViewModel
                                        .state
                                        .lastName,

                                email =
                                    setupViewModel
                                        .state
                                        .email,

                                phoneNumber =
                                    setupViewModel
                                        .state
                                        .phoneNumber,

                                address =
                                    address,

                                username =
                                    setupViewModel
                                        .state
                                        .username,

                                password =
                                    setupViewModel
                                        .state
                                        .password,

                                confirmPassword =
                                    setupViewModel
                                        .state
                                        .confirmPassword
                            )
                    },


                    username =
                        setupViewModel
                            .state
                            .username,

                    onUsernameChange = { username ->

                        setupViewModel
                            .updatePersonalInformation(

                                firstName =
                                    setupViewModel
                                        .state
                                        .firstName,

                                lastName =
                                    setupViewModel
                                        .state
                                        .lastName,

                                email =
                                    setupViewModel
                                        .state
                                        .email,

                                phoneNumber =
                                    setupViewModel
                                        .state
                                        .phoneNumber,

                                address =
                                    setupViewModel
                                        .state
                                        .address,

                                username =
                                    username,

                                password =
                                    setupViewModel
                                        .state
                                        .password,

                                confirmPassword =
                                    setupViewModel
                                        .state
                                        .confirmPassword
                            )
                    },


                    password =
                        setupViewModel
                            .state
                            .password,

                    onPasswordChange = { password ->

                        setupViewModel
                            .updatePersonalInformation(

                                firstName =
                                    setupViewModel
                                        .state
                                        .firstName,

                                lastName =
                                    setupViewModel
                                        .state
                                        .lastName,

                                email =
                                    setupViewModel
                                        .state
                                        .email,

                                phoneNumber =
                                    setupViewModel
                                        .state
                                        .phoneNumber,

                                address =
                                    setupViewModel
                                        .state
                                        .address,

                                username =
                                    setupViewModel
                                        .state
                                        .username,

                                password =
                                    password,

                                confirmPassword =
                                    setupViewModel
                                        .state
                                        .confirmPassword
                            )
                    },


                    confirmPassword =
                        setupViewModel
                            .state
                            .confirmPassword,

                    onConfirmPasswordChange = {
                            confirmPassword ->

                        setupViewModel
                            .updatePersonalInformation(

                                firstName =
                                    setupViewModel
                                        .state
                                        .firstName,

                                lastName =
                                    setupViewModel
                                        .state
                                        .lastName,

                                email =
                                    setupViewModel
                                        .state
                                        .email,

                                phoneNumber =
                                    setupViewModel
                                        .state
                                        .phoneNumber,

                                address =
                                    setupViewModel
                                        .state
                                        .address,

                                username =
                                    setupViewModel
                                        .state
                                        .username,

                                password =
                                    setupViewModel
                                        .state
                                        .password,

                                confirmPassword =
                                    confirmPassword
                            )
                    },


                    onBackClick = {

                        mainNavController
                            .popBackStack()
                    },


                    onNextClick = {

                        mainNavController
                            .navigate(
                                "accountSetup/documents"
                            )
                    }
                )
            }


            // -----------------------------------------------------
            // DOCUMENTS
            // -----------------------------------------------------

            composable(
                "accountSetup/documents"
            ) { backStackEntry ->

                val parentEntry =
                    remember(
                        backStackEntry
                    ) {

                        mainNavController
                            .getBackStackEntry(
                                "accountSetup"
                            )
                    }


                val setupViewModel:
                        AccountSetupViewModel =
                    viewModel(
                        parentEntry
                    )


                DocumentsStep(

                    uploadedDocuments =
                        setupViewModel
                            .state
                            .uploadedDocuments,

                    onAddDocument = {

                        setupViewModel
                            .addDocument(
                                it
                            )
                    },

                    onBackClick = {

                        mainNavController
                            .popBackStack()
                    },

                    onNextClick = {

                        mainNavController
                            .navigate(
                                "accountSetup/contacts"
                            )
                    }
                )
            }


            // -----------------------------------------------------
            // TRUSTED CONTACTS
            // -----------------------------------------------------

            composable(
                "accountSetup/contacts"
            ) { backStackEntry ->

                val parentEntry =
                    remember(
                        backStackEntry
                    ) {

                        mainNavController
                            .getBackStackEntry(
                                "accountSetup"
                            )
                    }


                val setupViewModel:
                        AccountSetupViewModel =
                    viewModel(
                        parentEntry
                    )


                TrustedContactsStep(

                    trustedContacts =
                        setupViewModel
                            .state
                            .trustedContacts,

                    isSubmitting =
                        setupViewModel
                            .isSubmitting,

                    errorMessage =
                        setupViewModel
                            .errorMessage,

                    onAddContact = {

                        setupViewModel
                            .addTrustedContact(
                                it
                            )
                    },

                    onBackClick = {

                        mainNavController
                            .popBackStack()
                    },

                    onFinishClick = {

                        setupViewModel
                            .submitAccount {

                                mainNavController
                                    .navigate(
                                        "accountSetup/created"
                                    )
                            }
                    }
                )
            }


            // -----------------------------------------------------
            // ACCOUNT CREATED
            // -----------------------------------------------------

            composable(
                "accountSetup/created"
            ) { backStackEntry ->

                val parentEntry =
                    remember(
                        backStackEntry
                    ) {

                        mainNavController
                            .getBackStackEntry(
                                "accountSetup"
                            )
                    }


                val setupViewModel:
                        AccountSetupViewModel =
                    viewModel(
                        parentEntry
                    )


                AccountCreatedStep(

                    onGoToLoginClick = {

                        setupViewModel
                            .resetState()


                        mainNavController
                            .navigate(
                                "createPasscode"
                            ) {

                                popUpTo(
                                    "accountSetup"
                                ) {
                                    inclusive = true
                                }
                            }
                    }
                )
            }
        }
    }
}