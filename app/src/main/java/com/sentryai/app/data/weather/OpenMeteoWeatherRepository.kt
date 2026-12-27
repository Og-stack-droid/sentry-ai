package com.sentryai.app.data.weather

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.sentryai.app.domain.weather.WeatherException
import com.sentryai.app.domain.weather.WeatherReport
import com.sentryai.app.domain.weather.WeatherRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONException
import org.json.JSONObject

/** Weather from Open-Meteo (free for non-commercial use, no key). */
class OpenMeteoWeatherRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : WeatherRepository {

    override suspend fun current(): WeatherReport {
        val location = locate()
        // Two decimals is about a kilometre: enough for weather, less exact than the fix.
        val latitude = String.format(Locale.US, "%.2f", location.latitude)
        val longitude = String.format(Locale.US, "%.2f", location.longitude)
        return withContext(Dispatchers.IO) {
            val now = download(latitude, longitude)
            WeatherReport(
                place = placeName(latitude.toDouble(), longitude.toDouble())
                    ?: "$latitude, $longitude",
                temperatureC = now.getDouble("temperature_2m"),
                feelsLikeC = now.getDouble("apparent_temperature"),
                humidityPercent = now.getInt("relative_humidity_2m"),
                windKmh = now.getDouble("wind_speed_10m"),
                code = now.getInt("weather_code"),
            )
        }
    }

    private suspend fun locate(): Location {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) throw WeatherException("Location permission is needed.")

        val manager = context.getSystemService(LocationManager::class.java)
        val providers = manager.getProviders(true)
        val provider = listOf("fused", LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .firstOrNull { it in providers }
            ?: throw WeatherException("Turn on location in your phone's settings.")

        try {
            val fresh = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                withTimeoutOrNull(20_000) {
                    suspendCancellableCoroutine<Location?> { continuation ->
                        manager.getCurrentLocation(provider, null, context.mainExecutor) {
                            if (continuation.isActive) continuation.resume(it)
                        }
                    }
                }
            } else {
                null
            }
            // Older phones, or no fix in time: use the last known position.
            return fresh
                ?: providers.firstNotNullOfOrNull { manager.getLastKnownLocation(it) }
                ?: throw WeatherException("Your location could not be found. Try again outdoors.")
        } catch (_: SecurityException) {
            throw WeatherException("Location permission is needed.")
        }
    }

    private fun download(latitude: String, longitude: String): JSONObject {
        val url = URL(
            "https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude" +
                "&current=temperature_2m,apparent_temperature,relative_humidity_2m," +
                "weather_code,wind_speed_10m",
        )
        try {
            val connection = url.openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 10_000
                connection.readTimeout = 10_000
                if (connection.responseCode != 200) {
                    throw WeatherException("The weather service is unavailable. Try again later.")
                }
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                return JSONObject(body).getJSONObject("current")
            } finally {
                connection.disconnect()
            }
        } catch (_: IOException) {
            throw WeatherException("No internet connection.")
        } catch (_: JSONException) {
            throw WeatherException("The weather service sent an unexpected reply.")
        }
    }

    /** The phone's own geocoder. It may be missing, so a failure is not an error. */
    @Suppress("DEPRECATION")
    private fun placeName(latitude: Double, longitude: Double): String? = try {
        Geocoder(context, Locale.getDefault()).getFromLocation(latitude, longitude, 1)
            ?.firstOrNull()
            ?.let { listOfNotNull(it.locality ?: it.subAdminArea, it.countryName).joinToString(", ") }
            ?.ifBlank { null }
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}
