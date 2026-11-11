package com.example.androidapp.pages.weather
import androidx.compose.ui.graphics.Color

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// WeatherNow blue theme
private val WeatherBlue = Color(0xFF4A90E2)
private val WeatherCardBlue = Color.White.copy(alpha = 0.20f)
private val WeatherFieldBlue = Color.White.copy(alpha = 0.15f)
private val WeatherSelectedBlue = Color.White.copy(alpha = 0.32f)

private val WeatherWhite = Color.White
private val WeatherSecondary = Color.White.copy(alpha = 0.85f)
private val WeatherMuted = Color.White.copy(alpha = 0.75f)
private val WeatherDivider = Color.White.copy(alpha = 0.22f)

@Composable
fun WeatherContactSupportScreen(
    onBackClick: () -> Unit,
    onSecretAccess: () -> Unit,
    weatherModel: WeatherDataViewModel = viewModel()
) {
    val preferences by weatherModel.preferences.collectAsState()
    val state by weatherModel.uiState.collectAsState()
    val night = rememberWeatherNight(preferences, state)
    WeatherPageTheme(preferences, night) {
        WeatherContactSupportContent(onBackClick, onSecretAccess)
    }
}

@Composable
private fun WeatherContactSupportContent(
    onBackClick: () -> Unit,
    onSecretAccess: () -> Unit
) {
    var name by remember {
        mutableStateOf("")
    }

    var email by remember {
        mutableStateOf("")
    }

    var subject by remember {
        mutableStateOf("")
    }

    var message by remember {
        mutableStateOf("")
    }

    var selectedCategory by remember {
        mutableStateOf("Weather data")
    }

    var confirmationMessage by remember {
        mutableStateOf<String?>(null)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WeatherBlue)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {

        Spacer(modifier = Modifier.height(16.dp))

        // BACK BUTTON
        TextButton(onClick = onBackClick) {
            Text(
                text = "←  ",
                color = WeatherWhite,
                fontSize = 32.sp
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // HEADER
        Text(
            text = "Contact Support",
            color = WeatherWhite,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "WeatherNow Support",
            color = WeatherWhite,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Having trouble with the app or weather " +
                    "information? Send us a message and our " +
                    "support team will review it.",
            color = WeatherSecondary,
            fontSize = 15.sp,
            lineHeight = 23.sp
        )

        Spacer(modifier = Modifier.height(24.dp))

        // SUPPORT INFORMATION CARD
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = WeatherCardBlue
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Cloud,
                        contentDescription = null,
                        tint = WeatherWhite,
                        modifier = Modifier.size(26.dp)
                    )

                    Spacer(modifier = Modifier.size(12.dp))

                    Column {
                        Text(
                            text = "WeatherNow Support",
                            color = WeatherWhite,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )

                        Text(
                            text = "We're here to help",
                            color = WeatherSecondary,
                            fontSize = 13.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                HorizontalDivider(color = WeatherDivider)

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SupportAgent,
                        contentDescription = null,
                        tint = WeatherWhite,
                        modifier = Modifier.size(25.dp)
                    )

                    Spacer(modifier = Modifier.size(12.dp))

                    Column {
                        Text(
                            text = "Support available",
                            color = WeatherWhite,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )

                        Text(
                            text = "Typical response time: within 24 hours",
                            color = WeatherSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // CATEGORY TITLE
        WeatherSupportSectionTitle(
            title = "WHAT CAN WE HELP WITH?"
        )

        Spacer(modifier = Modifier.height(12.dp))

        // CATEGORY ROW 1
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SupportCategoryChip(
                text = "Weather data",
                selected = selectedCategory == "Weather data",
                modifier = Modifier.weight(1f),
                onClick = {
                    selectedCategory = "Weather data"
                }
            )

            SupportCategoryChip(
                text = "Location",
                selected = selectedCategory == "Location",
                modifier = Modifier.weight(1f),
                onClick = {
                    selectedCategory = "Location"
                }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // CATEGORY ROW 2
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SupportCategoryChip(
                text = "Notifications",
                selected = selectedCategory == "Notifications",
                modifier = Modifier.weight(1f),
                onClick = {
                    selectedCategory = "Notifications"
                }
            )

            SupportCategoryChip(
                text = "App issue",
                selected = selectedCategory == "App issue",
                modifier = Modifier.weight(1f),
                onClick = {
                    selectedCategory = "App issue"
                }
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        // FORM SECTION
        WeatherSupportSectionTitle(
            title = "SEND US A MESSAGE"
        )

        Spacer(modifier = Modifier.height(12.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = WeatherCardBlue
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {

                WeatherSupportTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Name"
                )

                Spacer(modifier = Modifier.height(14.dp))

                WeatherSupportTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = "Email",
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Email,
                            contentDescription = null,
                            tint = WeatherWhite
                        )
                    }
                )

                Spacer(modifier = Modifier.height(14.dp))

                WeatherSupportTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = "Subject"
                )

                Spacer(modifier = Modifier.height(14.dp))

                WeatherSupportTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = "Describe your issue",
                    placeholder = "Tell us what happened...",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp),
                    singleLine = false,
                    minLines = 5
                )

                Spacer(modifier = Modifier.height(20.dp))

                // ORIGINAL SUBMIT LOGIC — UNCHANGED
                Button(
                    onClick = {
                        val secretPhrase = "clear skies ahead"

                        if (
                            message.trim().equals(
                                secretPhrase,
                                ignoreCase = true
                            )
                        ) {
                            confirmationMessage = null
                            onSecretAccess()
                        } else {
                            confirmationMessage =
                                "Thanks for contacting WeatherNow Support. " +
                                        "Your request has been submitted successfully."

                            name = ""
                            email = ""
                            subject = ""
                            message = ""
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = WeatherBlue
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Send,
                        contentDescription = null
                    )

                    Spacer(modifier = Modifier.size(10.dp))

                    Text(
                        text = "Send Message",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // CONFIRMATION MESSAGE — ORIGINAL LOGIC
        confirmationMessage?.let { confirmation ->
            Spacer(modifier = Modifier.height(18.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = WeatherCardBlue,
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = WeatherWhite
                    )

                    Spacer(modifier = Modifier.size(10.dp))

                    Text(
                        text = confirmation,
                        color = WeatherWhite,
                        fontSize = 14.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(35.dp))
    }
}

// SECTION TITLE
@Composable
private fun WeatherSupportSectionTitle(
    title: String
) {
    Text(
        text = title,
        color = WeatherSecondary,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold
    )
}

// TEXT FIELD COMPONENT
@Composable
private fun WeatherSupportTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    placeholder: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = {
            Text(label)
        },
        placeholder = placeholder?.let { hint ->
            { Text(hint) }
        },
        leadingIcon = leadingIcon,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        singleLine = singleLine,
        minLines = minLines,
        colors = TextFieldDefaults.colors(
            focusedTextColor = WeatherWhite,
            unfocusedTextColor = WeatherWhite,
            focusedContainerColor = WeatherFieldBlue,
            unfocusedContainerColor = WeatherFieldBlue,
            focusedIndicatorColor = WeatherWhite,
            unfocusedIndicatorColor = WeatherDivider,
            focusedLabelColor = WeatherWhite,
            unfocusedLabelColor = WeatherSecondary,
            focusedPlaceholderColor = WeatherMuted,
            unfocusedPlaceholderColor = WeatherMuted,
            cursorColor = WeatherWhite
        )
    )
}

// CATEGORY BUTTON COMPONENT
@Composable
private fun SupportCategoryChip(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable {
            onClick()
        },
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            WeatherSelectedBlue
        } else {
            WeatherFieldBlue
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 12.dp,
                    vertical = 14.dp
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                color = WeatherWhite,
                fontSize = 13.sp,
                fontWeight = if (selected) {
                    FontWeight.SemiBold
                } else {
                    FontWeight.Normal
                }
            )
        }
    }
}

// COMPLETE SCREEN PREVIEW
@Preview(
    name = "Weather Contact Support - Blue",
    showBackground = true,
    showSystemUi = true,
    backgroundColor = 0xFF4A90E2
)
@Composable
fun WeatherContactSupportScreenPreview() {
    MaterialTheme {
        WeatherContactSupportScreen(
            onBackClick = {},
            onSecretAccess = {}
        )
    }
}

@Preview(name = "Contact us — day", widthDp = 400, heightDp = 1000)
@Composable
private fun WeatherContactDayPreview() {
    WeatherPageTheme(WeatherPreferences(theme = WeatherTheme.DAY), night = false) {
        WeatherContactSupportContent(onBackClick = {}, onSecretAccess = {})
    }
}

@Preview(name = "Contact us — night", widthDp = 400, heightDp = 1000)
@Composable
private fun WeatherContactNightPreview() {
    WeatherPageTheme(WeatherPreferences(theme = WeatherTheme.NIGHT), night = true) {
        WeatherContactSupportContent(onBackClick = {}, onSecretAccess = {})
    }
}