package com.example.androidapp.weather

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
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
fun WeatherSettingsScreen(
    onContactUsClick: () -> Unit = {}
) {

    var temperatureUnit by remember {
        mutableStateOf("°C")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp)
    ) {

        Spacer(modifier = Modifier.height(35.dp))

        Text(
            text = "Settings",
            color = Color.White,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(30.dp))


        // -------------------------
        // UNITS
        // -------------------------

        SettingsSectionTitle("UNITS")

        SettingsRow(
            title = "Temperature",
            value = temperatureUnit,
            onClick = {
                temperatureUnit =
                    if (temperatureUnit == "°C") {
                        "°F"
                    } else {
                        "°C"
                    }
            }
        )

        SettingsRow(
            title = "Wind speed",
            value = "km/h"
        )


        Spacer(modifier = Modifier.height(25.dp))


        // -------------------------
        // WEATHER
        // -------------------------

        SettingsSectionTitle("WEATHER")

        SettingsRow(
            title = "Default location",
            value = "Edmonton"
        )

        SettingsRow(
            title = "Refresh weather",
            value = "↻"
        )


        Spacer(modifier = Modifier.height(25.dp))


        // -------------------------
        // APPEARANCE
        // -------------------------

        SettingsSectionTitle("APPEARANCE")

        SettingsRow(
            title = "Theme",
            value = "Auto"
        )


        Spacer(modifier = Modifier.height(25.dp))


        // -------------------------
        // ABOUT
        // -------------------------

        SettingsSectionTitle("ABOUT")

        SettingsRow(
            title = "Weather information",
            value = "›"
        )
        SettingsRow(
            title = "Contact us",
            value = "›",
            onClick = onContactUsClick
        )
        SettingsRow(
            title = "App version",
            value = "1.0.0"
        )
    }
}


@Composable
fun SettingsSectionTitle(
    title: String
) {

    Text(
        text = title,
        color = Color.White.copy(alpha = 0.60f),
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold
    )

    Spacer(modifier = Modifier.height(5.dp))
}


@Composable
fun SettingsRow(
    title: String,
    value: String,
    onClick: () -> Unit = {}
) {

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onClick()
            }
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {

            Text(
                text = title,
                color = Color.White,
                fontSize = 17.sp
            )

            Text(
                text = value,
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 16.sp
            )
        }

        HorizontalDivider(
            color = Color.White.copy(alpha = 0.18f)
        )
    }
}