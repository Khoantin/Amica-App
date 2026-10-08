package com.example.androidapp.pages.accountsettings
import androidx.compose.runtime.LaunchedEffect
import com.example.androidapp.pages.quickexit.ExitButtonViewModel
import com.example.androidapp.pages.quickexit.QuickExitButton

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.ui.theme.AndroidAppTheme
import androidx.compose.foundation.clickable
import androidx.compose.material3.Switch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController

@Composable
fun AccountSettingsPage(
    modifier: Modifier = Modifier,
    viewModel: AccountSettingsViewModel,
    exitButtonViewModel: ExitButtonViewModel,
    onChangePasscodeClick: () -> Unit,
    onAccountInfoClick: () -> Unit,
    onUploadedDocumentsClick: () -> Unit,
    onBackButtonClick: () -> Unit,
    onQuickExit: () -> Unit
) {

    val settings = viewModel.settings
    LaunchedEffect(exitButtonViewModel.quickExitRequested) {

        if (exitButtonViewModel.quickExitRequested) {

            onQuickExit()

            exitButtonViewModel.clearQuickExitRequest()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BackButton{
                    onBackButtonClick()
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "Settings",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

            }

            Spacer(modifier = Modifier.height(24.dp))

            SettingSectionHeader(title = "Account")
            Spacer(modifier = Modifier.height(12.dp))
            SettingRowItem(title = "Account Information", trailing = ">", onClick = onAccountInfoClick)
            Spacer(modifier = Modifier.height(12.dp))
            SettingRowItem(title = "Change Passcode", trailing = ">", onClick = onChangePasscodeClick)
            Spacer(modifier = Modifier.height(12.dp))
            SettingRowItem(title = "Uploaded Personal Documents", trailing = ">", onClick = onUploadedDocumentsClick)
            Spacer(modifier = Modifier.height(48.dp))

            SettingSectionHeader(title = "Privacy & Location")
            Spacer(modifier = Modifier.height(12.dp))
            SettingToggleRowItem(
                title = "Location Sharing Enabled",
                isToggled = settings.locationSharingEnabled,
                switched = { newValue ->
                    viewModel.updateLocationSharing(newValue)
                }
            )
            Spacer(modifier = Modifier.height(12.dp))
            SettingToggleRowItem(
                title = "Disguised App Toggle",
                isToggled = settings.disguiseEnabled,
                switched = { newValue ->
                    viewModel.updateDisguiseMode(newValue)
                }
            )
            Spacer(modifier = Modifier.height(48.dp))

            SettingSectionHeader(title = "Notifications")
            Spacer(modifier = Modifier.height(12.dp))
            SettingToggleRowItem(
                title = "Email Notifications",
                isToggled = settings.emailNotificationsEnabled,
                switched = { newValue ->
                    viewModel.updateEmailNotifications(newValue)
                }
            )


            Spacer(modifier = Modifier.height(32.dp))
            
        }

        QuickExitButton(
            onClick = {
                exitButtonViewModel.onExitClicked()
            }
        )
    }
}


@Preview(showBackground = true, widthDp = 412, heightDp = 892)
@Composable
fun AccountSettingsPagePreview() {

    AndroidAppTheme {

        AccountSettingsPage(
            viewModel = remember { AccountSettingsViewModel() },
            exitButtonViewModel = remember { ExitButtonViewModel() },
            onUploadedDocumentsClick = {},
            onChangePasscodeClick = {},
            onAccountInfoClick = {},
            onBackButtonClick = {},
            onQuickExit = {}
        )
    }
}

@Composable
fun BackButton(onClick: () -> Unit) {
    Text(
        text = "<",
        fontSize = 32.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.clickable { onClick() }
    )
}


@Composable
fun SettingSectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
fun SettingRowItem(
    title: String,
    trailing: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.tertiary
        )
        Text(
            text = trailing,
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.tertiary
        )
    }
}

@Composable
fun SettingToggleRowItem(
    title: String,
    modifier: Modifier = Modifier,
    isToggled: Boolean=false,
    switched: (Boolean) -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.tertiary
        )
        Switch(isToggled, switched)
    }
}

@Composable
fun EmergencyExitContainer(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color(0xFFD9D9D9)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            EmergencyExitLabel(label = "Exit")
        }
    }
}

@Composable
fun EmergencyExitLabel(label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box {}
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 14.sp,
            color = Color.Black
        )
    }
}

