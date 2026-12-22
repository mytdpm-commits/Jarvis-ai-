package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class WeatherData(
    val cityName: String,
    val temperatureC: Double,
    val apparentTempC: Double,
    val humidityPercent: Int,
    val windSpeedKmh: Double,
    val condition: String,
    val weatherCode: Int,
    val isDay: Boolean,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class CitySearchResult(
    val name: String,
    val admin: String,
    val country: String,
    val lat: Double,
    val lon: Double
)

sealed interface WeatherResult {
    data class Success(val data: WeatherData) : WeatherResult
    data class Error(val message: String) : WeatherResult
}

/**
 * Fetches genuine live weather data from Open-Meteo HTTPS API (no API key required).
 * Never fabricates live readings.
 */
class WeatherRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun fetchWeather(cityName: String, lat: Double, lon: Double): WeatherResult =
        withContext(Dispatchers.IO) {
            try {
                val url = "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m" +
                    "&timezone=auto"
                val request = Request.Builder().url(url).get().build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext WeatherResult.Error("Weather service error (HTTP ${response.code})")
                    }
                    val body = response.body?.string().orEmpty()
                    val json = JSONObject(body)
                    val current = json.getJSONObject("current")
                    val code = current.getInt("weather_code")
                    WeatherResult.Success(
                        WeatherData(
                            cityName = cityName,
                            temperatureC = current.getDouble("temperature_2m"),
                            apparentTempC = current.getDouble("apparent_temperature"),
                            humidityPercent = current.getInt("relative_humidity_2m"),
                            windSpeedKmh = current.getDouble("wind_speed_10m"),
                            condition = describeWmoCode(code),
                            weatherCode = code,
                            isDay = current.optInt("is_day", 1) == 1,
                            updatedAtMs = System.currentTimeMillis()
                        )
                    )
                }
            } catch (e: Exception) {
                WeatherResult.Error("Offline or weather unavailable. Check internet connection.")
            }
        }

    suspend fun searchCities(query: String): List<CitySearchResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()
        try {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=5&language=en&format=json"
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList()
                val body = response.body?.string().orEmpty()
                val results = JSONObject(body).optJSONArray("results") ?: return@withContext emptyList()
                buildList {
                    for (i in 0 until results.length()) {
                        val obj = results.getJSONObject(i)
                        add(
                            CitySearchResult(
                                name = obj.optString("name"),
                                admin = obj.optString("admin1"),
                                country = obj.optString("country"),
                                lat = obj.getDouble("latitude"),
                                lon = obj.getDouble("longitude")
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun describeWmoCode(code: Int): String = when (code) {
        0 -> "Clear Sky"
        1 -> "Mainly Clear"
        2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Drizzle"
        56, 57 -> "Freezing Drizzle"
        61, 63, 65 -> "Rain"
        66, 67 -> "Freezing Rain"
        71, 73, 75 -> "Snowfall"
        77 -> "Snow Grains"
        80, 81, 82 -> "Rain Showers"
        85, 86 -> "Snow Showers"
        95 -> "Thunderstorm"
        96, 99 -> "Thunderstorm w/ Hail"
        else -> "Variable Conditions"
    }
}
