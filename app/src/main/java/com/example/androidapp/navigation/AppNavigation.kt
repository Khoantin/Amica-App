package com.example.androidapp.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.androidapp.pages.accountsettings.AccountSettingsPage
import com.example.androidapp.pages.accountsettings.AccountSettingsViewModel
import com.example.androidapp.pages.dashboardpage.DashboardPage
import com.example.androidapp.pages.quickexit.ExitButtonViewModel
import com.example.androidapp.weather.WeatherScreen

@Composable
fun AppNavigation() {

    val mainNavController = rememberNavController()

    NavHost(
        navController = mainNavController,
        startDestination = "accountSettings"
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
                onDocumentsClick = {},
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
    }
}