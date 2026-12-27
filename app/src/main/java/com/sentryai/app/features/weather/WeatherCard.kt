package com.sentryai.app.features.weather

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sentryai.app.core.ui.SectionCard
import com.sentryai.app.core.ui.openAppSettings
import com.sentryai.app.domain.weather.WeatherException
import com.sentryai.app.domain.weather.WeatherReport
import com.sentryai.app.domain.weather.WeatherRepository
import com.sentryai.app.domain.weather.describeWeather
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class WeatherState(
    val loading: Boolean = false,
    val report: WeatherReport? = null,
    val error: String? = null,
)

@HiltViewModel
class WeatherViewModel @Inject constructor(private val repository: WeatherRepository) : ViewModel() {
    private val _state = MutableStateFlow(WeatherState())
    val state: StateFlow<WeatherState> = _state.asStateFlow()

    fun load() {
        if (_state.value.loading) return
        _state.value = _state.value.copy(loading = true, error = null)
        viewModelScope.launch {
            _state.value = try {
                WeatherState(report = repository.current())
            } catch (e: WeatherException) {
                _state.value.copy(loading = false, error = e.message)
            }
        }
    }
}

/** Nothing is located or sent until the button is tapped. */
@Composable
fun WeatherCard(viewModel: WeatherViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var denied by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        denied = !it
        if (it) viewModel.load()
    }

    SectionCard("Location and weather") {
        state.report?.let {
            Text(it.place, style = MaterialTheme.typography.titleMedium)
            Text("${describeWeather(it.code)}, ${it.temperatureC.roundToInt()} °C")
            Text("Feels like ${it.feelsLikeC.roundToInt()} °C")
            Text("Humidity ${it.humidityPercent}%, wind ${it.windKmh.roundToInt()} km/h")
            Text("Weather data by Open-Meteo.com", style = MaterialTheme.typography.bodySmall)
        }
        if (state.report == null) {
            Text(
                "Sends your approximate location over the internet to get the weather.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (denied) {
            Text("Location was not allowed.")
            OutlinedButton(onClick = { openAppSettings(context) }) { Text("Open app settings") }
        }
        OutlinedButton(
            enabled = !state.loading,
            onClick = {
                val granted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.ACCESS_COARSE_LOCATION,
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    denied = false
                    viewModel.load()
                } else {
                    permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            },
        ) {
            Text(
                when {
                    state.loading -> "Checking..."
                    state.report == null -> "Show my weather"
                    else -> "Refresh"
                },
            )
        }
    }
}
