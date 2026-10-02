package com.example.androidapp

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp


// Main weather disguise screen
@Composable
fun WeatherScreen() {

    // 0 = Home
    // 1 = Settings
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        bottomBar = {
            WeatherBottomNavigation(
                selectedTab = selectedTab,
                onTabSelected = { selectedTab = it }
            )
        }
    ) { innerPadding ->

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFF4A90E2))
        ) {

            when (selectedTab) {

                0 -> WeatherHomeContent()

                1 -> WeatherSettingsScreen()
            }
        }
    }
}


// --------------------------------------------------
// HOME SCREEN
// --------------------------------------------------

@Composable
fun WeatherHomeContent() {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {

        Spacer(modifier = Modifier.height(30.dp))


        // --------------------------------------------------
        // LOCATION + REFRESH
        // --------------------------------------------------

        Box(
            modifier = Modifier.fillMaxWidth()
        ) {

            Row(
                modifier = Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically
            ) {

                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = "Location",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )

                Spacer(modifier = Modifier.width(5.dp))

                Text(
                    text = "Edmonton",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            IconButton(
                onClick = {
                    // Real weather refresh will be added later
                },
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {

                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Refresh weather",
                    tint = Color.White
                )
            }
        }


        Spacer(modifier = Modifier.height(25.dp))


        // --------------------------------------------------
        // CURRENT WEATHER
        // --------------------------------------------------

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Text(
                text = "☁️",
                fontSize = 58.sp
            )

            Text(
                text = "7°",
                color = Color.White,
                fontSize = 72.sp,
                fontWeight = FontWeight.Light
            )

            Text(
                text = "Cloudy",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium
            )


            Spacer(modifier = Modifier.height(14.dp))


            // High and Low temperatures
            Row(
                horizontalArrangement = Arrangement.spacedBy(35.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {

                Text(
                    text = "↑ 10°",
                    color = Color.White,
                    fontSize = 20.sp
                )

                Text(
                    text = "↓ 3°",
                    color = Color.White,
                    fontSize = 20.sp
                )
            }


            Spacer(modifier = Modifier.height(8.dp))


            Text(
                text = "Feels like 5°",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 15.sp
            )
        }


        Spacer(modifier = Modifier.height(32.dp))


        // --------------------------------------------------
        // HOURLY FORECAST
        // --------------------------------------------------

        HourlyForecastCard()


        Spacer(modifier = Modifier.height(20.dp))


        // --------------------------------------------------
        // SUNRISE / SUNSET
        // --------------------------------------------------

        SunCard()


        Spacer(modifier = Modifier.height(20.dp))


        // --------------------------------------------------
        // WEEKLY FORECAST
        // --------------------------------------------------

        WeeklyForecastCard()


        Spacer(modifier = Modifier.height(30.dp))
    }
}


// --------------------------------------------------
// HOURLY FORECAST CARD
// --------------------------------------------------

@Composable
fun HourlyForecastCard() {

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White.copy(alpha = 0.18f)
        )
    ) {

        Column(
            modifier = Modifier.padding(18.dp)
        ) {

            Text(
                text = "Hourly Forecast",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )


            Spacer(modifier = Modifier.height(18.dp))


            // This row can be scrolled left/right
            Row(
                modifier = Modifier.horizontalScroll(
                    rememberScrollState()
                )
            ) {

                HourWeather(
                    time = "Now",
                    icon = "☁️",
                    temperature = "7°"
                )

                HourWeather(
                    time = "6 PM",
                    icon = "☁️",
                    temperature = "6°"
                )

                HourWeather(
                    time = "7 PM",
                    icon = "🌧️",
                    temperature = "5°"
                )

                HourWeather(
                    time = "8 PM",
                    icon = "🌧️",
                    temperature = "5°"
                )

                HourWeather(
                    time = "9 PM",
                    icon = "☁️",
                    temperature = "4°"
                )

                HourWeather(
                    time = "10 PM",
                    icon = "☁️",
                    temperature = "4°"
                )

                HourWeather(
                    time = "11 PM",
                    icon = "☁️",
                    temperature = "3°"
                )

                HourWeather(
                    time = "12 AM",
                    icon = "☁️",
                    temperature = "3°"
                )
            }
        }
    }
}


// One item inside the hourly forecast
@Composable
fun HourWeather(
    time: String,
    icon: String,
    temperature: String
) {

    Column(
        modifier = Modifier.width(70.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Text(
            text = time,
            color = Color.White,
            fontSize = 14.sp
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = icon,
            fontSize = 26.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = temperature,
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.Medium
        )
    }
}


// --------------------------------------------------
// SUNRISE / SUNSET CARD
// --------------------------------------------------

@Composable
fun SunCard() {

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White.copy(alpha = 0.18f)
        )
    ) {

        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Text(
                text = "☀️",
                fontSize = 32.sp
            )

            Spacer(modifier = Modifier.height(5.dp))

            Text(
                text = "Sunset 7:14 PM",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            )


            Spacer(modifier = Modifier.height(20.dp))


            // Sunrise/Sunset visual line
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {

                Text(
                    text = "🌅",
                    fontSize = 22.sp
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp)
                        .height(2.dp)
                        .background(
                            Color.White.copy(alpha = 0.65f)
                        )
                )

                Text(
                    text = "🌇",
                    fontSize = 22.sp
                )
            }


            Spacer(modifier = Modifier.height(10.dp))


            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {

                Column {

                    Text(
                        text = "Sunrise",
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 13.sp
                    )

                    Text(
                        text = "7:32 AM",
                        color = Color.White,
                        fontSize = 15.sp
                    )
                }


                Column(
                    horizontalAlignment = Alignment.End
                ) {

                    Text(
                        text = "Sunset",
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 13.sp
                    )

                    Text(
                        text = "7:14 PM",
                        color = Color.White,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}


// --------------------------------------------------
// WEEKLY FORECAST
// --------------------------------------------------

@Composable
fun WeeklyForecastCard() {

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White.copy(alpha = 0.18f)
        )
    ) {

        Column(
            modifier = Modifier.padding(18.dp)
        ) {

            Text(
                text = "7-Day Forecast",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )


            Spacer(modifier = Modifier.height(10.dp))


            ForecastRow(
                day = "Today",
                icon = "☁️",
                low = "3°",
                high = "10°"
            )

            ForecastRow(
                day = "Friday",
                icon = "☀️",
                low = "4°",
                high = "12°"
            )

            ForecastRow(
                day = "Saturday",
                icon = "🌧️",
                low = "2°",
                high = "8°"
            )

            ForecastRow(
                day = "Sunday",
                icon = "☁️",
                low = "1°",
                high = "9°"
            )

            ForecastRow(
                day = "Monday",
                icon = "☀️",
                low = "3°",
                high = "11°"
            )

            ForecastRow(
                day = "Tuesday",
                icon = "🌧️",
                low = "4°",
                high = "9°"
            )

            ForecastRow(
                day = "Wednesday",
                icon = "☁️",
                low = "2°",
                high = "8°"
            )
        }
    }
}


// One row inside the weekly forecast
@Composable
fun ForecastRow(
    day: String,
    icon: String,
    low: String,
    high: String
) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Text(
            text = day,
            color = Color.White,
            fontSize = 15.sp,
            modifier = Modifier.weight(1f)
        )

        Text(
            text = icon,
            fontSize = 22.sp,
            modifier = Modifier.weight(0.5f)
        )

        Text(
            text = low,
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 15.sp,
            modifier = Modifier.width(45.dp)
        )

        Text(
            text = high,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(45.dp)
        )
    }
}


// --------------------------------------------------
// BOTTOM NAVIGATION
// --------------------------------------------------

@Composable
fun WeatherBottomNavigation(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit
) {

    NavigationBar(
        containerColor = Color.White
    ) {

        // Home
        NavigationBarItem(
            selected = selectedTab == 0,
            onClick = {
                onTabSelected(0)
            },
            icon = {

                Icon(
                    imageVector = Icons.Default.Home,
                    contentDescription = "Home"
                )
            },
            label = {

                Text(
                    text = "Home"
                )
            }
        )


        // Settings
        NavigationBarItem(
            selected = selectedTab == 1,
            onClick = {
                onTabSelected(1)
            },
            icon = {

                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings"
                )
            },
            label = {

                Text(
                    text = "Settings"
                )
            }
        )
    }
}


// --------------------------------------------------
// SETTINGS SCREEN
// --------------------------------------------------

@Composable
fun WeatherSettingsScreen() {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Spacer(modifier = Modifier.height(60.dp))


        Text(
            text = "Weather Settings",
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.SemiBold
        )


        Spacer(modifier = Modifier.height(20.dp))


        Text(
            text = "Settings will be added here.",
            color = Color.White,
            fontSize = 16.sp
        )
    }
}