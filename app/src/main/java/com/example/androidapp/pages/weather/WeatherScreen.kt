package com.example.androidapp.pages.weather

import com.example.androidapp.repository.DailyWeather
import com.example.androidapp.repository.HourlyWeather
import com.example.androidapp.repository.WeatherData
import com.example.androidapp.repository.WeatherResult

import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.ZoneId

@Composable
fun WeatherScreen(onContactUsClick: () -> Unit = {}) {
    val model: WeatherDataViewModel = viewModel()
    val preferences by model.preferences.collectAsState()
    val state by model.uiState.collectAsState()
    val refreshing by model.isRefreshing.collectAsState()
    val searchState by model.locationSearch.collectAsState()
    var now by remember(preferences.city) {
        mutableStateOf(LocalDateTime.now(ZoneId.of(preferences.city.timeZone)))
    }
    LaunchedEffect(preferences.city) {
        while (true) {
            now = LocalDateTime.now(ZoneId.of(preferences.city.timeZone))
            delay(30.seconds)
        }
    }
    val forecast = (state as? WeatherUiState.Success)?.result?.weather?.dailyForecast.orEmpty()
    WeatherContent(
        preferences = preferences,
        state = state,
        night = isWeatherNight(preferences.theme, now, forecast),
        isRefreshing = refreshing,
        onPreferencesChange = model::updatePreferences,
        onRefresh = model::refreshWeather,
        onContactUsClick = onContactUsClick,
        searchState = searchState,
        onSearchQueryChange = model::searchLocations,
        onLocationSelected = model::selectLocation
    )
}

@Composable
private fun WeatherContent(
    preferences: WeatherPreferences,
    state: WeatherUiState,
    night: Boolean,
    isRefreshing: Boolean = false,
    onPreferencesChange: (WeatherPreferences) -> Unit = {},
    onRefresh: () -> Unit = {},
    onContactUsClick: () -> Unit = {},
    searchState: LocationSearchState = LocationSearchState(),
    onSearchQueryChange: (String) -> Unit = {},
    onLocationSelected: (WeatherLocation) -> Unit = {},
    initialTab: Int = 0
) {
    val activity = LocalActivity.current as? ComponentActivity
    DisposableEffect(activity, night) {
        activity?.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        if (Build.VERSION.SDK_INT >= 29) {
            activity?.window?.isNavigationBarContrastEnforced = false
        }
        onDispose { activity?.enableEdgeToEdge() }
    }
    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab) }
    var showLocationPicker by rememberSaveable { mutableStateOf(false) }
    val tabState = rememberSaveableStateHolder()
    val colors = weatherColorScheme(night)
    CompositionLocalProvider(LocalWeatherPreferences provides preferences) {
        MaterialTheme(colorScheme = colors) {
            Scaffold(
                containerColor = colors.background,
                bottomBar = {
                    WeatherBottomNavigation(selectedTab, { selectedTab = it })
                }
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
                    .background(colors.background)) {
                    tabState.SaveableStateProvider(selectedTab) {
                    when (selectedTab) {
                        0 -> WeatherHomeScreen(state = state, onRefresh = onRefresh,
                            isRefreshing = isRefreshing, night = night,
                            onChangeLocation = { showLocationPicker = true })
                        2 -> WeatherSettingsScreen(
                            onContactUsClick = onContactUsClick,
                            preferences = preferences,
                            onPreferencesChange = onPreferencesChange,
                            onChangeLocation = { showLocationPicker = true },
                            onRefresh = onRefresh,
                            isRefreshing = isRefreshing,
                            refreshMessage = when (state) {
                                is WeatherUiState.Error -> state.message
                                is WeatherUiState.Success -> if (state.result.isOffline) {
                                    "Offline — showing the last saved forecast."
                                } else "Weather is up to date."
                                else -> null
                            }
                        )
                        1 -> WeatherMapScreen(
                            location = preferences.city,
                            state = state,
                            night = night,
                            isRefreshing = isRefreshing,
                            onPointSelected = onLocationSelected,
                            onSearch = { showLocationPicker = true },
                            onViewForecast = { selectedTab = 0 },
                            onRefresh = onRefresh
                        )
                    }
                    }
                }
            }
            if (showLocationPicker) {
                WeatherLocationPicker(
                    state = searchState,
                    onQueryChange = onSearchQueryChange,
                    onSelect = {
                        onLocationSelected(it)
                        showLocationPicker = false
                    },
                    onDismiss = { showLocationPicker = false }
                )
            }
        }
    }
}

@Composable
fun WeatherBottomNavigation(selectedTab: Int, onTabSelected: (Int) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        NavigationBarItem(
            selected = selectedTab == 0, onClick = { onTabSelected(0) },
            icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
            label = { Text("Home") }
        )
        NavigationBarItem(
            selected = selectedTab == 1, onClick = { onTabSelected(1) },
            icon = { Icon(Icons.Default.Map, contentDescription = "Map") },
            label = { Text("Map") }
        )
        NavigationBarItem(
            selected = selectedTab == 2, onClick = { onTabSelected(2) },
            icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
            label = { Text("Settings") }
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun WeatherDayPreview() {
    WeatherContent(WeatherPreferences(), previewWeather(), night = false)
}

@Preview(showBackground = true)
@Composable
private fun WeatherNightPreview() {
    WeatherContent(WeatherPreferences(), previewWeather(), night = true)
}

@Preview(showBackground = true)
@Composable
private fun WeatherMapPreview() {
    WeatherContent(WeatherPreferences(), previewWeather(), night = false, initialTab = 1)
}

private fun previewWeather(): WeatherUiState {
    val date = java.time.LocalDate.of(2026, 11, 3)
    val sunrise = date.atTime(7, 30)
    val sunset = date.atTime(17, 0)
    val daily = DailyWeather(date, 0, -2, 8, sunrise, sunset)
    return WeatherUiState.Success(
        WeatherResult(
            WeatherData(
                currentTemperature = 5, feelsLike = 2, currentWeatherCode = 0,
                todayHigh = 8, todayLow = -2, sunrise = sunrise, sunset = sunset,
                hourlyForecast = (0..7).map { HourlyWeather(date.atTime(12, 0).plusHours(it.toLong()), 5 - it, 0) },
                dailyForecast = listOf(daily), windSpeedKmh = 16.0
            ),
            isOffline = false, lastUpdatedMillis = 0
        )
    )
}
