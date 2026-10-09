package com.example.androidapp.navigation

 import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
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
import com.example.androidapp.pages.quickexit.ExitButtonViewModel
import com.example.androidapp.weather.WeatherScreen

@Composable
fun AppNavigation() {

    val mainNavController = rememberNavController()

    NavHost(
        navController = mainNavController,
        // Add a boolean to check if the user is logged in or not
        startDestination = "accountSetup"
    ) {

        composable("dashboard") {
            val exitButtonViewModel: ExitButtonViewModel = viewModel()

            DashboardPage(
                exitButtonViewModel = exitButtonViewModel,
                onSettingsClick = {
                    mainNavController.navigate("accountSettings")
                },
                onNotesClick = {},
                onMessagesClick = {},
                onContactsClick = {},
                onResourcesClick = {},
                onDocumentsClick = {
                    mainNavController.navigate("accountSettings")
                },
                onLocationSharingClick = {},
                onEmergencyClick = {},
                onQuickExit = {
                    mainNavController.navigate("weather") {
                        popUpTo(mainNavController.graph.startDestinationId) {
                            inclusive = true
                        }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable("weather") {
            WeatherScreen()
        }

        composable("accountSettings") {

            val accountSettingsViewModel: AccountSettingsViewModel = viewModel()
            val exitButtonViewModel: ExitButtonViewModel = viewModel()

            AccountSettingsPage(
                viewModel = accountSettingsViewModel,
                exitButtonViewModel = exitButtonViewModel,

                onBackButtonClick = {
                    mainNavController.navigate("dashboard")
                },

                onUploadedDocumentsClick = {},

                onChangePasscodeClick = {},

                onAccountInfoClick = {},

                onQuickExit = {

                    mainNavController.navigate("weather") {

                        popUpTo(mainNavController.graph.startDestinationId) {
                            inclusive = true
                        }

                        launchSingleTop = true
                    }
                }
            )
        }

        navigation(startDestination = "accountSetup/landing", route = "accountSetup") {
            composable("accountSetup/landing") {
                AccountLandingStep(
                    onLoginClick = {
                        mainNavController.navigate("dashboard") {
                            popUpTo("accountSetup") { inclusive = true }
                        }
                    },
                    onCreateAccountClick = {
                        mainNavController.navigate("accountSetup/type")
                    }
                )
            }

            composable("accountSetup/type") { backStackEntry ->
                val parentEntry = remember(backStackEntry) {
                    mainNavController.getBackStackEntry("accountSetup")
                }
                val setupViewModel: AccountSetupViewModel = viewModel(parentEntry)

                AccountTypeStep(
                    selectedAccountType = setupViewModel.state.accountType,
                    onAccountTypeSelected = { setupViewModel.updateAccountType(it) },
                    onBackClick = { mainNavController.popBackStack() },
                    onContinueClick = { mainNavController.navigate("accountSetup/personal") }
                )
            }

            composable("accountSetup/personal") { backStackEntry ->
                val parentEntry = remember(backStackEntry) {
                    mainNavController.getBackStackEntry("accountSetup")
                }
                val setupViewModel: AccountSetupViewModel = viewModel(parentEntry)

                PersonalInformationStep(
                    firstName = setupViewModel.state.firstName,
                    onFirstNameChange = { fn ->
                        setupViewModel.updatePersonalInformation(
                            firstName = fn,
                            lastName = setupViewModel.state.lastName,
                            email = setupViewModel.state.email,
                            phoneNumber = setupViewModel.state.phoneNumber,
                            address = setupViewModel.state.address,
                            username = setupViewModel.state.username,
                            password = setupViewModel.state.password,
                            confirmPassword = setupViewModel.state.confirmPassword
                        )
                    },
                    lastName = setupViewModel.state.lastName,
                    onLastNameChange = { ln ->
                        setupViewModel.updatePersonalInformation(
                            firstName = setupViewModel.state.firstName,
                            lastName = ln,
                            email = setupViewModel.state.email,
                            phoneNumber = setupViewModel.state.phoneNumber,
                            address = setupViewModel.state.address,
                            username = setupViewModel.state.username,
                            password = setupViewModel.state.password,
                            confirmPassword = setupViewModel.state.confirmPassword
                        )
                    },
                    email = setupViewModel.state.email,
                    onEmailChange = { em ->
                        setupViewModel.updatePersonalInformation(
                            firstName = setupViewModel.state.firstName,
                            lastName = setupViewModel.state.lastName,
                            email = em,
                            phoneNumber = setupViewModel.state.phoneNumber,
                            address = setupViewModel.state.address,
                            username = setupViewModel.state.username,
                            password = setupViewModel.state.password,
                            confirmPassword = setupViewModel.state.confirmPassword
                        )
                    },
                    phoneNumber = setupViewModel.state.phoneNumber,
                    onPhoneNumberChange = { pn ->
                        setupViewModel.updatePersonalInformation(
                            firstName = setupViewModel.state.firstName,
                            lastName = setupViewModel.state.lastName,
                            email = setupViewModel.state.email,
                            phoneNumber = pn,
                            address = setupViewModel.state.address,
                            username = setupViewModel.state.username,
                            password = setupViewModel.state.password,
                            confirmPassword = setupViewModel.state.confirmPassword
                        )
                    },
                    address = setupViewModel.state.address,
                    onAddressChange = { ad ->
                        setupViewModel.updatePersonalInformation(
                            firstName = setupViewModel.state.firstName,
                            lastName = setupViewModel.state.lastName,
                            email = setupViewModel.state.email,
                            phoneNumber = setupViewModel.state.phoneNumber,
                            address = ad,
                            username = setupViewModel.state.username,
                            password = setupViewModel.state.password,
                            confirmPassword = setupViewModel.state.confirmPassword
                        )
                    },
                    username = setupViewModel.state.username,
                    onUsernameChange = { un ->
                        setupViewModel.updatePersonalInformation(
                            firstName = setupViewModel.state.firstName,
                            lastName = setupViewModel.state.lastName,
                            email = setupViewModel.state.email,
                            phoneNumber = setupViewModel.state.phoneNumber,
                            address = setupViewModel.state.address,
                            username = un,
                            password = setupViewModel.state.password,
                            confirmPassword = setupViewModel.state.confirmPassword
                        )
                    },
                    password = setupViewModel.state.password,
                    onPasswordChange = { pw ->
                        setupViewModel.updatePersonalInformation(
                            firstName = setupViewModel.state.firstName,
                            lastName = setupViewModel.state.lastName,
                            email = setupViewModel.state.email,
                            phoneNumber = setupViewModel.state.phoneNumber,
                            address = setupViewModel.state.address,
                            username = setupViewModel.state.username,
                            password = pw,
                            confirmPassword = setupViewModel.state.confirmPassword
                        )
                    },
                    confirmPassword = setupViewModel.state.confirmPassword,
                    onConfirmPasswordChange = { cp ->
                        setupViewModel.updatePersonalInformation(
                            firstName = setupViewModel.state.firstName,
                            lastName = setupViewModel.state.lastName,
                            email = setupViewModel.state.email,
                            phoneNumber = setupViewModel.state.phoneNumber,
                            address = setupViewModel.state.address,
                            username = setupViewModel.state.username,
                            password = setupViewModel.state.password,
                            confirmPassword = cp
                        )
                    },
                    onBackClick = { mainNavController.popBackStack() },
                    onNextClick = { mainNavController.navigate("accountSetup/documents") }
                )
            }

            composable("accountSetup/documents") { backStackEntry ->
                val parentEntry = remember(backStackEntry) {
                    mainNavController.getBackStackEntry("accountSetup")
                }
                val setupViewModel: AccountSetupViewModel = viewModel(parentEntry)

                DocumentsStep(
                    uploadedDocuments = setupViewModel.state.uploadedDocuments,
                    onAddDocument = { setupViewModel.addDocument(it) },
                    onBackClick = { mainNavController.popBackStack() },
                    onNextClick = { mainNavController.navigate("accountSetup/contacts") }
                )
            }

            composable("accountSetup/contacts") { backStackEntry ->
                val parentEntry = remember(backStackEntry) {
                    mainNavController.getBackStackEntry("accountSetup")
                }
                val setupViewModel: AccountSetupViewModel = viewModel(parentEntry)

                TrustedContactsStep(
                    trustedContacts = setupViewModel.state.trustedContacts,
                    onAddContact = { setupViewModel.addTrustedContact(it) },
                    onBackClick = { mainNavController.popBackStack() },
                    onFinishClick = { mainNavController.navigate("accountSetup/created") }
                )
            }

            composable("accountSetup/created") { backStackEntry ->
                val parentEntry = remember(backStackEntry) {
                    mainNavController.getBackStackEntry("accountSetup")
                }
                val setupViewModel: AccountSetupViewModel = viewModel(parentEntry)

                AccountCreatedStep(
                    onGoToLoginClick = {
                        setupViewModel.resetState()
                        mainNavController.navigate("dashboard") {
                            popUpTo("accountSetup") { inclusive = true }
                        }
                    }
                )
            }
        }
    }
}
