package com.example.androidapp.pages.weather

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp


@Composable
fun WeatherContactSupportScreen(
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


    val categories =
        listOf(
            "Weather data",
            "Location",
            "Notifications",
            "App issue"
        )


    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(
                    rememberScrollState()
                )
                .background(
                    MaterialTheme
                        .colorScheme
                        .background
                )
                .padding(
                    horizontal = 20.dp
                )
    ) {

        Spacer(
            modifier =
                Modifier.height(
                    12.dp
                )
        )


        TextButton(
            onClick =
                onBackClick
        ) {

            Text(
                text = "←",
                fontSize = 30.sp,
                fontWeight =
                    FontWeight.Bold
            )
        }


        Spacer(
            modifier =
                Modifier.height(
                    4.dp
                )
        )


        // ---------------------------------------------------------
        // HEADER
        // ---------------------------------------------------------

        Card(
            modifier =
                Modifier.fillMaxWidth(),

            shape =
                RoundedCornerShape(
                    24.dp
                ),

            colors =
                CardDefaults.cardColors(
                    containerColor =
                        MaterialTheme
                            .colorScheme
                            .primaryContainer
                )
        ) {

            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            22.dp
                        )
            ) {

                Row(
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {

                    Surface(
                        shape =
                            CircleShape,

                        color =
                            MaterialTheme
                                .colorScheme
                                .primary
                    ) {

                        Icon(
                            imageVector =
                                Icons.Outlined.Cloud,

                            contentDescription =
                                null,

                            modifier =
                                Modifier
                                    .padding(
                                        12.dp
                                    )
                                    .size(
                                        28.dp
                                    ),

                            tint =
                                MaterialTheme
                                    .colorScheme
                                    .onPrimary
                        )
                    }


                    Spacer(
                        modifier =
                            Modifier.size(
                                14.dp
                            )
                    )


                    Column {

                        Text(
                            text =
                                "WeatherNow Support",

                            fontSize =
                                24.sp,

                            fontWeight =
                                FontWeight.Bold,

                            color =
                                MaterialTheme
                                    .colorScheme
                                    .onPrimaryContainer
                        )


                        Text(
                            text =
                                "We're here to help",

                            fontSize =
                                14.sp,

                            color =
                                MaterialTheme
                                    .colorScheme
                                    .onPrimaryContainer
                                    .copy(
                                        alpha = 0.75f
                                    )
                        )
                    }
                }


                Spacer(
                    modifier =
                        Modifier.height(
                            18.dp
                        )
                )


                Text(
                    text =
                        "Having trouble with the app or weather information? Send us a message and our support team will review it.",

                    fontSize =
                        15.sp,

                    color =
                        MaterialTheme
                            .colorScheme
                            .onPrimaryContainer
                )
            }
        }


        Spacer(
            modifier =
                Modifier.height(
                    22.dp
                )
        )


        // ---------------------------------------------------------
        // SUPPORT STATUS
        // ---------------------------------------------------------

        Card(
            modifier =
                Modifier.fillMaxWidth(),

            shape =
                RoundedCornerShape(
                    18.dp
                ),

            colors =
                CardDefaults.cardColors(
                    containerColor =
                        MaterialTheme
                            .colorScheme
                            .surfaceVariant
                )
        ) {

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            16.dp
                        ),

                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Surface(
                    shape =
                        CircleShape,

                    color =
                        Color(
                            0xFFE7F6EC
                        )
                ) {

                    Icon(
                        imageVector =
                            Icons.Outlined.SupportAgent,

                        contentDescription =
                            null,

                        modifier =
                            Modifier.padding(
                                9.dp
                            ),

                        tint =
                            Color(
                                0xFF18864B
                            )
                    )
                }


                Spacer(
                    modifier =
                        Modifier.size(
                            12.dp
                        )
                )


                Column {

                    Text(
                        text =
                            "Support available",

                        fontWeight =
                            FontWeight.SemiBold,

                        fontSize =
                            15.sp
                    )


                    Text(
                        text =
                            "Typical response time: within 24 hours",

                        fontSize =
                            13.sp,

                        color =
                            MaterialTheme
                                .colorScheme
                                .onSurfaceVariant
                    )
                }
            }
        }


        Spacer(
            modifier =
                Modifier.height(
                    24.dp
                )
        )


        // ---------------------------------------------------------
        // CATEGORY
        // ---------------------------------------------------------

        Text(
            text =
                "What can we help with?",

            fontSize =
                18.sp,

            fontWeight =
                FontWeight.Bold
        )


        Spacer(
            modifier =
                Modifier.height(
                    12.dp
                )
        )


        FlowRow(
            horizontalArrangement =
                Arrangement.spacedBy(
                    10.dp
                ),

            verticalArrangement =
                Arrangement.spacedBy(
                    10.dp
                )
        ) {

            categories
                .forEach { category ->

                    val selected =
                        selectedCategory ==
                                category


                    Surface(
                        modifier =
                            Modifier
                                .clickable {
                                    selectedCategory =
                                        category
                                },

                        shape =
                            RoundedCornerShape(
                                50.dp
                            ),

                        color =
                            if (selected) {
                                MaterialTheme
                                    .colorScheme
                                    .primary
                            } else {
                                MaterialTheme
                                    .colorScheme
                                    .surfaceVariant
                            }
                    ) {

                        Text(
                            text =
                                category,

                            modifier =
                                Modifier.padding(
                                    horizontal = 16.dp,
                                    vertical = 10.dp
                                ),

                            fontSize =
                                13.sp,

                            fontWeight =
                                if (selected) {
                                    FontWeight.SemiBold
                                } else {
                                    FontWeight.Normal
                                },

                            color =
                                if (selected) {
                                    MaterialTheme
                                        .colorScheme
                                        .onPrimary
                                } else {
                                    MaterialTheme
                                        .colorScheme
                                        .onSurfaceVariant
                                }
                        )
                    }
                }
        }


        Spacer(
            modifier =
                Modifier.height(
                    24.dp
                )
        )


        // ---------------------------------------------------------
        // FORM
        // ---------------------------------------------------------

        Card(
            modifier =
                Modifier.fillMaxWidth(),

            shape =
                RoundedCornerShape(
                    22.dp
                ),

            colors =
                CardDefaults.cardColors(
                    containerColor =
                        MaterialTheme
                            .colorScheme
                            .surface
                ),

            elevation =
                CardDefaults.cardElevation(
                    defaultElevation =
                        2.dp
                )
        ) {

            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            18.dp
                        )
            ) {

                Text(
                    text =
                        "Send us a message",

                    fontSize =
                        19.sp,

                    fontWeight =
                        FontWeight.Bold
                )


                Spacer(
                    modifier =
                        Modifier.height(
                            18.dp
                        )
                )


                OutlinedTextField(
                    value =
                        name,

                    onValueChange = {
                        name =
                            it
                    },

                    label = {
                        Text(
                            "Name"
                        )
                    },

                    modifier =
                        Modifier.fillMaxWidth(),

                    singleLine =
                        true
                )


                Spacer(
                    modifier =
                        Modifier.height(
                            14.dp
                        )
                )


                OutlinedTextField(
                    value =
                        email,

                    onValueChange = {
                        email =
                            it
                    },

                    label = {
                        Text(
                            "Email"
                        )
                    },

                    leadingIcon = {

                        Icon(
                            imageVector =
                                Icons.Outlined.Email,

                            contentDescription =
                                null
                        )
                    },

                    modifier =
                        Modifier.fillMaxWidth(),

                    singleLine =
                        true
                )


                Spacer(
                    modifier =
                        Modifier.height(
                            14.dp
                        )
                )


                OutlinedTextField(
                    value =
                        subject,

                    onValueChange = {
                        subject =
                            it
                    },

                    label = {
                        Text(
                            "Subject"
                        )
                    },

                    modifier =
                        Modifier.fillMaxWidth(),

                    singleLine =
                        true
                )


                Spacer(
                    modifier =
                        Modifier.height(
                            14.dp
                        )
                )


                OutlinedTextField(
                    value =
                        message,

                    onValueChange = {
                        message =
                            it
                    },

                    label = {
                        Text(
                            "Describe your issue"
                        )
                    },

                    placeholder = {
                        Text(
                            "Tell us what happened..."
                        )
                    },

                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(
                                170.dp
                            ),

                    minLines =
                        5
                )


                Spacer(
                    modifier =
                        Modifier.height(
                            20.dp
                        )
                )


                Button(
                    onClick = {

                        val secretPhrase =
                            "clear skies ahead"


                        if (
                            message
                                .trim()
                                .equals(
                                    secretPhrase,
                                    ignoreCase = true
                                )
                        ) {

                            confirmationMessage =
                                null

                            onSecretAccess()

                        } else {

                            confirmationMessage =
                                "Thanks for contacting WeatherNow Support. Your request has been submitted successfully."

                            name =
                                ""

                            email =
                                ""

                            subject =
                                ""

                            message =
                                ""
                        }
                    },

                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(
                                56.dp
                            ),

                    shape =
                        RoundedCornerShape(
                            16.dp
                        ),

                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor =
                                MaterialTheme
                                    .colorScheme
                                    .primary
                        )
                ) {

                    Icon(
                        imageVector =
                            Icons.Outlined.Send,

                        contentDescription =
                            null
                    )


                    Spacer(
                        modifier =
                            Modifier.size(
                                8.dp
                            )
                    )


                    Text(
                        text =
                            "Send Message",

                        fontSize =
                            16.sp,

                        fontWeight =
                            FontWeight.SemiBold
                    )
                }
            }
        }


        confirmationMessage
            ?.let { confirmation ->

                Spacer(
                    modifier =
                        Modifier.height(
                            18.dp
                        )
                )


                Card(
                    modifier =
                        Modifier.fillMaxWidth(),

                    shape =
                        RoundedCornerShape(
                            18.dp
                        ),

                    colors =
                        CardDefaults.cardColors(
                            containerColor =
                                Color(
                                    0xFFEAF7EE
                                )
                        )
                ) {

                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(
                                    16.dp
                                ),

                        verticalAlignment =
                            Alignment.CenterVertically
                    ) {

                        Icon(
                            imageVector =
                                Icons.Outlined.CheckCircle,

                            contentDescription =
                                null,

                            tint =
                                Color(
                                    0xFF18864B
                                )
                        )


                        Spacer(
                            modifier =
                                Modifier.size(
                                    10.dp
                                )
                        )


                        Text(
                            text =
                                confirmation,

                            fontSize =
                                14.sp,

                            color =
                                Color(
                                    0xFF17653B
                                )
                        )
                    }
                }
            }


        Spacer(
            modifier =
                Modifier.height(
                    18.dp
                )
        )


        // ---------------------------------------------------------
        // FOOTER
        // ---------------------------------------------------------

        Row(
            modifier =
                Modifier.fillMaxWidth(),

            horizontalArrangement =
                Arrangement.Center,

            verticalAlignment =
                Alignment.CenterVertically
        ) {

            Icon(
                imageVector =
                    Icons.Outlined.LocationOn,

                contentDescription =
                    null,

                modifier =
                    Modifier.size(
                        16.dp
                    ),

                tint =
                    MaterialTheme
                        .colorScheme
                        .onSurfaceVariant
            )


            Spacer(
                modifier =
                    Modifier.size(
                        5.dp
                    )
            )


            Text(
                text =
                    "WeatherNow Support",

                fontSize =
                    12.sp,

                color =
                    MaterialTheme
                        .colorScheme
                        .onSurfaceVariant
            )
        }


        Spacer(
            modifier =
                Modifier.height(
                    32.dp
                )
        )
    }
}