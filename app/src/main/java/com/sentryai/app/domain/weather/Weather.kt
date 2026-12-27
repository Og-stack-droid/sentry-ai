package com.sentryai.app.domain.weather

data class WeatherReport(
    /** Town or area name, or rounded coordinates if no name was found. */
    val place: String,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val humidityPercent: Int,
    val windKmh: Double,
    val code: Int,
)

/** Thrown with a message that can be shown to the user. */
class WeatherException(message: String) : Exception(message)

interface WeatherRepository {
    /** Needs location permission. Sends an approximate position over the internet. */
    suspend fun current(): WeatherReport
}

/** Words for the WMO weather codes that Open-Meteo returns. */
fun describeWeather(code: Int): String = when (code) {
    0 -> "Clear sky"
    1, 2 -> "Partly cloudy"
    3 -> "Overcast"
    45, 48 -> "Fog"
    51, 53, 55, 56, 57 -> "Drizzle"
    61, 63, 65, 66, 67 -> "Rain"
    71, 73, 75, 77, 85, 86 -> "Snow"
    80, 81, 82 -> "Rain showers"
    95, 96, 99 -> "Thunderstorm"
    else -> "Unknown conditions"
}
