package com.example.androidapp.weather

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.roundToInt


data class HourlyWeather(
    val time: LocalDateTime,
    val temperature: Int,
    val weatherCode: Int
)


data class DailyWeather(
    val date: LocalDate,
    val weatherCode: Int,
    val low: Int,
    val high: Int,
    val sunrise: LocalDateTime,
    val sunset: LocalDateTime
)


data class WeatherData(
    val currentTemperature: Int,
    val feelsLike: Int,
    val currentWeatherCode: Int,
    val todayHigh: Int,
    val todayLow: Int,
    val sunrise: LocalDateTime,
    val sunset: LocalDateTime,
    val hourlyForecast: List<HourlyWeather>,
    val dailyForecast: List<DailyWeather>
)


data class WeatherResult(
    val weather: WeatherData,
    val isOffline: Boolean,
    val lastUpdatedMillis: Long
)


class WeatherRepository(
    context: Context
) {

    private val preferences =
        context.getSharedPreferences(
            "weather_cache",
            Context.MODE_PRIVATE
        )

    companion object {
        private const val CACHED_JSON = "cached_weather_json"
        private const val LAST_UPDATED = "weather_last_updated"
    }


    suspend fun getEdmontonWeather(): WeatherResult =
        withContext(Dispatchers.IO) {

            try {
                val json = downloadWeather()

                val now = System.currentTimeMillis()

                // Save the last successful weather response.
                preferences.edit()
                    .putString(CACHED_JSON, json)
                    .putLong(LAST_UPDATED, now)
                    .apply()

                WeatherResult(
                    weather = parseWeather(json),
                    isOffline = false,
                    lastUpdatedMillis = now
                )

            } catch (e: Exception) {

                // Internet failed. Try the most recent saved weather.
                val cachedJson =
                    preferences.getString(
                        CACHED_JSON,
                        null
                    )

                if (cachedJson != null) {

                    WeatherResult(
                        weather = parseWeather(cachedJson),
                        isOffline = true,
                        lastUpdatedMillis =
                            preferences.getLong(
                                LAST_UPDATED,
                                0L
                            )
                    )

                } else {
                    // No internet AND the app has never successfully
                    // downloaded weather before.
                    throw e
                }
            }
        }


    private fun downloadWeather(): String {

        val urlString =
            "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=53.5461" +
                    "&longitude=-113.4938" +
                    "&current=temperature_2m,apparent_temperature,weather_code" +
                    "&hourly=temperature_2m,weather_code" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset" +
                    "&timezone=America%2FEdmonton" +
                    "&forecast_days=7"

        val connection =
            URL(urlString)
                .openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 10000
            connection.readTimeout = 10000

            if (
                connection.responseCode
                != HttpURLConnection.HTTP_OK
            ) {
                throw Exception(
                    "Weather request failed."
                )
            }

            return connection.inputStream
                .bufferedReader()
                .use { it.readText() }

        } finally {
            connection.disconnect()
        }
    }


    private fun parseWeather(
        jsonString: String
    ): WeatherData {

        val json =
            JSONObject(jsonString)

        // CURRENT WEATHER
        val current =
            json.getJSONObject("current")

        val currentTemperature =
            current
                .getDouble("temperature_2m")
                .roundToInt()

        val feelsLike =
            current
                .getDouble("apparent_temperature")
                .roundToInt()

        val currentWeatherCode =
            current.getInt("weather_code")


        // DAILY WEATHER
        val daily =
            json.getJSONObject("daily")

        val dates =
            daily.getJSONArray("time")

        val codes =
            daily.getJSONArray("weather_code")

        val highs =
            daily.getJSONArray(
                "temperature_2m_max"
            )

        val lows =
            daily.getJSONArray(
                "temperature_2m_min"
            )

        val sunrises =
            daily.getJSONArray("sunrise")

        val sunsets =
            daily.getJSONArray("sunset")


        val dailyForecast =
            mutableListOf<DailyWeather>()


        for (i in 0 until dates.length()) {

            dailyForecast.add(
                DailyWeather(
                    date =
                        LocalDate.parse(
                            dates.getString(i)
                        ),

                    weatherCode =
                        codes.getInt(i),

                    low =
                        lows.getDouble(i)
                            .roundToInt(),

                    high =
                        highs.getDouble(i)
                            .roundToInt(),

                    sunrise =
                        LocalDateTime.parse(
                            sunrises.getString(i)
                        ),

                    sunset =
                        LocalDateTime.parse(
                            sunsets.getString(i)
                        )
                )
            )
        }


        // HOURLY WEATHER
        val hourly =
            json.getJSONObject("hourly")

        val hourlyTimes =
            hourly.getJSONArray("time")

        val hourlyTemps =
            hourly.getJSONArray(
                "temperature_2m"
            )

        val hourlyCodes =
            hourly.getJSONArray(
                "weather_code"
            )


        val allHours =
            mutableListOf<HourlyWeather>()


        for (
        i in 0 until hourlyTimes.length()
        ) {

            allHours.add(
                HourlyWeather(
                    time =
                        LocalDateTime.parse(
                            hourlyTimes.getString(i)
                        ),

                    temperature =
                        hourlyTemps
                            .getDouble(i)
                            .roundToInt(),

                    weatherCode =
                        hourlyCodes.getInt(i)
                )
            )
        }


        val now =
            ZonedDateTime
                .now(
                    ZoneId.of(
                        "America/Edmonton"
                    )
                )
                .toLocalDateTime()
                .withMinute(0)
                .withSecond(0)
                .withNano(0)


        val nextHours =
            allHours
                .filter {
                    !it.time.isBefore(now)
                }
                .take(8)


        val today =
            dailyForecast.first()


        return WeatherData(
            currentTemperature =
                currentTemperature,

            feelsLike =
                feelsLike,

            currentWeatherCode =
                currentWeatherCode,

            todayHigh =
                today.high,

            todayLow =
                today.low,

            sunrise =
                today.sunrise,

            sunset =
                today.sunset,

            hourlyForecast =
                nextHours,

            dailyForecast =
                dailyForecast
        )
    }
}


fun weatherDescription(
    code: Int
): String {

    return when (code) {
        0 -> "Clear"
        1 -> "Mostly Clear"
        2 -> "Partly Cloudy"
        3 -> "Cloudy"

        45, 48 ->
            "Foggy"

        51, 53, 55, 56, 57 ->
            "Drizzle"

        61, 63, 65, 66, 67 ->
            "Rain"

        71, 73, 75, 77 ->
            "Snow"

        80, 81, 82 ->
            "Rain Showers"

        85, 86 ->
            "Snow Showers"

        95, 96, 99 ->
            "Thunderstorm"

        else ->
            "Cloudy"
    }
}


fun weatherEmoji(
    code: Int
): String {

    return when (code) {
        0 -> "☀️"
        1 -> "🌤️"
        2 -> "⛅"
        3 -> "☁️"

        45, 48 ->
            "🌫️"

        51, 53, 55, 56, 57 ->
            "🌦️"

        61, 63, 65, 66, 67 ->
            "🌧️"

        71, 73, 75, 77 ->
            "🌨️"

        80, 81, 82 ->
            "🌧️"

        85, 86 ->
            "🌨️"

        95, 96, 99 ->
            "⛈️"

        else ->
            "☁️"
    }
}