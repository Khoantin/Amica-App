package com.example.androidapp.pages.weather

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.sp

// Ported from PR #59 (weather-only app). onBackground instead of White so it stays readable on the light cover theme.
@Composable
fun WeatherCredits() {
    val uriHandler = LocalUriHandler.current
    val color = MaterialTheme.colorScheme.onBackground

    Column {
        TextButton(onClick = { uriHandler.openUri("https://open-meteo.com/") }) {
            Text("Weather data by Open-Meteo", color = color)
        }
        TextButton(onClick = { uriHandler.openUri("https://creativecommons.org/licenses/by/4.0/") }) {
            Text("Weather data licence: CC BY 4.0", color = color)
        }
        TextButton(onClick = { uriHandler.openUri("https://www.geonames.org/") }) {
            Text("Location data by GeoNames via Open-Meteo", color = color)
        }
        TextButton(onClick = { uriHandler.openUri("https://www.openstreetmap.org/copyright") }) {
            Text("Map data © OpenStreetMap contributors", color = color)
        }
        TextButton(onClick = { uriHandler.openUri("https://github.com/Leaflet/Leaflet/blob/v1.9.4/LICENSE") }) {
            Text("Leaflet licence and copyright", color = color)
        }
        Text(
            text = "Temperatures are rounded and converted to Fahrenheit when selected.",
            color = color.copy(alpha = 0.85f),
            fontSize = 12.sp
        )
    }
}
