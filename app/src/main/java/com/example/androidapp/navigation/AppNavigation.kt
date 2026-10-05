package com.example.androidapp.navigation
import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.androidapp.pages.accountsettings.AccountSettingsPage
import com.example.androidapp.pages.dashboardpage.DashboardPage

@Composable
fun AppNavigation()
{
    val mainNavController = rememberNavController()
    NavHost(
        navController = mainNavController,
        startDestination = "dashboard"
    )
    {
        composable("dashboard") {
            DashboardPage()
        }
        composable("accountSettings") {
            AccountSettingsPage(
                onUploadedDocumentsClick = {},
                onDisguisedAppToggle = {},
                onLocationSharingToggleClick = {},
                onChangePasscodeClick = {},
                onAccountInfoClick = {},
                onEmailNotificationsClick = {},
                onBackButtonClick = {},
                navController = mainNavController
            )
        }
    }
}