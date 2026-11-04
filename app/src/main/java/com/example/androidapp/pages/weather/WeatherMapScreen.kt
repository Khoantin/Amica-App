package com.example.androidapp.pages.weather

import com.example.androidapp.repository.weatherDescription

import android.content.pm.PackageManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.*

@Composable
fun WeatherMapScreen(
    location: WeatherLocation,
    state: WeatherUiState,
    night: Boolean,
    isRefreshing: Boolean,
    onPointSelected: (WeatherLocation) -> Unit,
    onSearch: () -> Unit,
    onViewForecast: () -> Unit,
    onRefresh: () -> Unit
) {
    val preferences = LocalWeatherPreferences.current
    val point = LatLng(location.latitude, location.longitude)
    val markerState = rememberUpdatedMarkerState(point)
    val camera = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(point, 5f)
    }
    var mapLoaded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val hasMapKey = remember(context) {
        runCatching {
            val key = context.packageManager.getApplicationInfo(
                context.packageName, PackageManager.GET_META_DATA
            ).metaData?.getString("com.google.android.geo.API_KEY")
            !key.isNullOrBlank() && key != "DEFAULT_KEY"
        }.getOrDefault(false)
    }

    LaunchedEffect(location.latitude, location.longitude, mapLoaded) {
        if (mapLoaded) {
            camera.animate(CameraUpdateFactory.newLatLng(point), durationMs = 500)
        }
    }
    val mapProperties = remember(night) {
        MapProperties(
            mapStyleOptions = if (night) MapStyleOptions(
                """[{"elementType":"geometry","stylers":[{"color":"#121212"}]},
                    {"elementType":"labels.text.fill","stylers":[{"color":"#dddddd"}]},
                    {"elementType":"labels.text.stroke","stylers":[{"color":"#121212"}]},
                    {"featureType":"water","elementType":"geometry","stylers":[{"color":"#0b1520"}]}]"""
            ) else null
        )
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Weather map", color = androidx.compose.ui.graphics.Color.White,
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Pan, zoom, and tap a point",
                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.bodySmall)
            }
            FilledTonalIconButton(onClick = onSearch) {
                Icon(Icons.Default.Search, contentDescription = "Search for a location")
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (hasMapKey) {
                GoogleMap(
                    modifier = Modifier.fillMaxSize(),
                    cameraPositionState = camera,
                    properties = mapProperties,
                    uiSettings = MapUiSettings(
                        zoomControlsEnabled = true,
                        mapToolbarEnabled = false
                    ),
                    onMapLoaded = { mapLoaded = true },
                    onMapClick = { onPointSelected(WeatherLocation.fromCoordinates(it.latitude, it.longitude)) },
                    onMapLongClick = { onPointSelected(WeatherLocation.fromCoordinates(it.latitude, it.longitude)) }
                ) {
                    Marker(
                        state = markerState,
                        title = location.label,
                        snippet = "Selected weather location"
                    )
                }
            } else {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Column(
                        Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("Map is unavailable", style = MaterialTheme.typography.titleMedium)
                        Text("You can still search for places and view their forecasts.",
                            modifier = Modifier.padding(vertical = 12.dp))
                        Button(onClick = onSearch) { Text("Search locations") }
                    }
                }
            }
        }

        Surface(tonalElevation = 4.dp) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 240.dp)
                    .verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(location.label, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                when (state) {
                    WeatherUiState.Loading -> {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text("Loading weather for this point…")
                    }
                    is WeatherUiState.Error -> {
                        Text(state.message, color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = onRefresh) { Text("Retry") }
                    }
                    is WeatherUiState.Success -> {
                        val weather = state.result.weather
                        Text(
                            "${preferences.temperature(weather.currentTemperature)} • ${weatherDescription(weather.currentWeatherCode)}",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text("Feels like ${preferences.temperature(weather.feelsLike)} • High ${preferences.temperature(weather.todayHigh)} • Low ${preferences.temperature(weather.todayLow)}")
                        if (state.result.isOffline) Text("Offline — showing the last saved forecast.")
                        if (isRefreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
                        Button(onClick = onViewForecast, modifier = Modifier.fillMaxWidth()) {
                            Text("View full forecast")
                        }
                    }
                }
            }
        }
    }
}
