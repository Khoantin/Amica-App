package com.example.androidapp.navigation
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.androidapp.pages.accountsettings.AccountSettingsPage
import com.example.androidapp.pages.dashboardpage.DashboardPage

@Preview
@Composable
fun AppNavigation()
{
    val mainNavController = rememberNavController()
    NavHost(
        navController = mainNavController,
        startDestination = "accountSettings"
    )
    {
        composable("dashboard") {
            DashboardPage()
        }
        composable("accountSettings") {
            AccountSettingsPage(
                onBackButtonClick = {mainNavController.navigate("dashboard")},
                onUploadedDocumentsClick = {/*some code here that calls the viewmodel*/},
                onChangePasscodeClick = {/*some code here that calls the viewmodel*/},
                onAccountInfoClick = {/*some code here that calls the viewmodel*/},

            )
        }
    }
}