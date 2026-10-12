package com.example.androidapp.weather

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter


@Composable
fun WeatherHomeScreen(
    viewModel: WeatherDataViewModel =
        viewModel()
) {

    val uiState by
    viewModel.uiState.collectAsState()

    var edmontonTime by remember {
        mutableStateOf(
            getEdmontonTime()
        )
    }


    // Keep the displayed Edmonton clock live,
    // even without internet.
    LaunchedEffect(Unit) {

        while (true) {

            edmontonTime =
                getEdmontonTime()

            delay(1000)
        }
    }


    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(
                rememberScrollState()
            )
            .padding(
                horizontal = 20.dp
            )
    ) {

        Spacer(
            modifier =
                Modifier.height(30.dp)
        )


        // LOCATION + CLOCK + REFRESH
        Box(
            modifier =
                Modifier.fillMaxWidth()
        ) {

            Column(
                modifier =
                    Modifier.align(
                        Alignment.Center
                    ),

                horizontalAlignment =
                    Alignment.CenterHorizontally
            ) {

                Row(
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {

                    Icon(
                        imageVector =
                            Icons.Default.LocationOn,

                        contentDescription =
                            "Location",

                        tint =
                            Color.White,

                        modifier =
                            Modifier.size(22.dp)
                    )


                    Spacer(
                        modifier =
                            Modifier.width(5.dp)
                    )


                    Text(
                        text = "Edmonton",

                        color =
                            Color.White,

                        fontSize =
                            22.sp,

                        fontWeight =
                            FontWeight.Medium
                    )
                }


                Spacer(
                    modifier =
                        Modifier.height(3.dp)
                )


                Text(
                    text =
                        edmontonTime,

                    color =
                        Color.White.copy(
                            alpha = 0.85f
                        ),

                    fontSize =
                        14.sp
                )
            }


            IconButton(
                onClick = {
                    viewModel.refreshWeather()
                },

                modifier =
                    Modifier.align(
                        Alignment.CenterEnd
                    )
            ) {

                Icon(
                    imageVector =
                        Icons.Default.Refresh,

                    contentDescription =
                        "Refresh weather",

                    tint =
                        Color.White
                )
            }
        }


        Spacer(
            modifier =
                Modifier.height(12.dp)
        )


        // OFFLINE NOTICE
        val currentState = uiState

        if (
            currentState
                    is WeatherUiState.Success &&
            currentState.result.isOffline
        ) {

            Text(
                text =
                    "⚠ Offline • Showing weather from ${
                        formatLastUpdated(
                            currentState
                                .result
                                .lastUpdatedMillis
                        )
                    }",

                color =
                    Color.White.copy(
                        alpha = 0.9f
                    ),

                fontSize =
                    13.sp,

                modifier =
                    Modifier.align(
                        Alignment.CenterHorizontally
                    )
            )
        }


        Spacer(
            modifier =
                Modifier.height(15.dp)
        )


        when (
            val state = uiState
        ) {

            WeatherUiState.Loading -> {

                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(80.dp),

                    contentAlignment =
                        Alignment.Center
                ) {

                    CircularProgressIndicator(
                        color =
                            Color.White
                    )
                }
            }


            is WeatherUiState.Error -> {

                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(40.dp),

                    horizontalAlignment =
                        Alignment.CenterHorizontally
                ) {

                    Text(
                        text =
                            "Weather unavailable",

                        color =
                            Color.White,

                        fontSize =
                            20.sp,

                        fontWeight =
                            FontWeight.SemiBold
                    )


                    Spacer(
                        modifier =
                            Modifier.height(8.dp)
                    )


                    Text(
                        text =
                            state.message,

                        color =
                            Color.White.copy(
                                alpha = 0.8f
                            )
                    )
                }
            }


            is WeatherUiState.Success -> {

                val weather =
                    state.result.weather


                Column(
                    modifier =
                        Modifier.fillMaxWidth(),

                    horizontalAlignment =
                        Alignment.CenterHorizontally
                ) {

                    Text(
                        text =
                            weatherEmoji(
                                weather
                                    .currentWeatherCode
                            ),

                        fontSize =
                            58.sp
                    )


                    Text(
                        text =
                            "${weather.currentTemperature}°",

                        color =
                            Color.White,

                        fontSize =
                            72.sp,

                        fontWeight =
                            FontWeight.Light
                    )


                    Text(
                        text =
                            weatherDescription(
                                weather
                                    .currentWeatherCode
                            ),

                        color =
                            Color.White,

                        fontSize =
                            22.sp,

                        fontWeight =
                            FontWeight.Medium
                    )


                    Spacer(
                        modifier =
                            Modifier.height(14.dp)
                    )


                    Row(
                        horizontalArrangement =
                            Arrangement.spacedBy(
                                35.dp
                            )
                    ) {

                        Text(
                            text =
                                "↑ ${weather.todayHigh}°",

                            color =
                                Color.White,

                            fontSize =
                                18.sp
                        )


                        Text(
                            text =
                                "↓ ${weather.todayLow}°",

                            color =
                                Color.White,

                            fontSize =
                                18.sp
                        )
                    }


                    Spacer(
                        modifier =
                            Modifier.height(8.dp)
                    )


                    Text(
                        text =
                            "Feels like ${weather.feelsLike}°",

                        color =
                            Color.White.copy(
                                alpha = 0.85f
                            ),

                        fontSize =
                            15.sp
                    )
                }


                Spacer(
                    modifier =
                        Modifier.height(32.dp)
                )


                HourlyForecastCard(
                    hourlyForecast =
                        weather.hourlyForecast
                )


                Spacer(
                    modifier =
                        Modifier.height(20.dp)
                )


                SunCard(
                    sunrise =
                        weather.sunrise,

                    sunset =
                        weather.sunset
                )


                Spacer(
                    modifier =
                        Modifier.height(20.dp)
                )


                WeeklyForecastCard(
                    forecast =
                        weather.dailyForecast
                )


                Spacer(
                    modifier =
                        Modifier.height(30.dp)
                )
            }
        }
    }
}


private fun getEdmontonTime(): String {

    return ZonedDateTime
        .now(
            ZoneId.of(
                "America/Edmonton"
            )
        )
        .format(
            DateTimeFormatter.ofPattern(
                "EEE, MMM d • h:mm:ss a"
            )
        )
}


private fun formatLastUpdated(
    millis: Long
): String {

    if (millis == 0L) {
        return "earlier"
    }

    return Instant
        .ofEpochMilli(millis)
        .atZone(
            ZoneId.of(
                "America/Edmonton"
            )
        )
        .format(
            DateTimeFormatter
                .ofPattern(
                    "h:mm a"
                )
        )
}