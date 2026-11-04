package com.example.androidapp.repository

import com.example.androidapp.pages.weather.WeatherLocation

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class WeatherLocationRepository {
    suspend fun search(query: String): List<WeatherLocation> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val connection = URL(
            "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=10&language=en&format=json"
        ).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            check(connection.responseCode == HttpURLConnection.HTTP_OK) { "Location search failed" }
            val json = connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
            val results = json.optJSONArray("results")
            buildList {
                if (results != null) {
                    for (index in 0 until results.length()) {
                        val place = results.getJSONObject(index)
                        val label = listOf(
                            place.getString("name"),
                            place.optString("admin1"),
                            place.optString("country")
                        ).filter { it.isNotBlank() }.distinct().joinToString(", ")
                        add(WeatherLocation(
                            label, place.getDouble("latitude"), place.getDouble("longitude"),
                            place.optString("timezone", "UTC")
                        ))
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
    }
}
