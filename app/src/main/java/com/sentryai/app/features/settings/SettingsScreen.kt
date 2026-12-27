package com.sentryai.app.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sentryai.app.core.ui.ScreenColumn
import com.sentryai.app.core.ui.SectionCard
import com.sentryai.app.core.ui.openAppSettings
import com.sentryai.app.domain.events.ZonePreset
import com.sentryai.app.domain.settings.AppSettings
import com.sentryai.app.domain.settings.Sensitivity
import kotlin.math.roundToInt

@Composable
fun SettingsRoute(viewModel: SettingsViewModel = hiltViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var confirmReset by remember { mutableStateOf(false) }
    // Follows the finger while dragging; saved when released.
    var confidence by remember(settings.confidenceThreshold) {
        mutableFloatStateOf(settings.confidenceThreshold)
    }
    val version = remember {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }

    ScreenColumn {
        Text("Settings", style = MaterialTheme.typography.headlineSmall)

        SectionCard("Detection") {
            Text("Sensitivity: how quickly changes are reported")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Sensitivity.entries.forEach { option ->
                    FilterChip(
                        selected = settings.sensitivity == option,
                        onClick = { viewModel.setSensitivity(option) },
                        label = { Text(option.name.lowercase().replaceFirstChar { it.uppercase() }) },
                    )
                }
            }
            Text("Confidence threshold: ${(confidence * 100).roundToInt()}%")
            Slider(
                value = confidence,
                onValueChange = { confidence = it },
                onValueChangeFinished = { viewModel.setConfidence(confidence) },
                valueRange = AppSettings.MIN_CONFIDENCE..AppSettings.MAX_CONFIDENCE,
            )
        }

        SectionCard("Detection zone") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ZonePreset.entries.forEach { option ->
                    FilterChip(
                        selected = settings.zone == option,
                        onClick = { viewModel.setZone(option) },
                        label = { Text(option.title) },
                    )
                }
            }
        }

        SectionCard("Camera") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Show performance statistics", Modifier.weight(1f))
                Switch(checked = settings.showPerformanceStats, onCheckedChange = { viewModel.setShowStats(it) })
            }
        }

        SectionCard("Notifications") {
            Text("Alerts are not built yet. Their controls arrive in Phase 7.")
        }

        SectionCard("Privacy") {
            Text("Camera frames are processed on this device and are not saved or uploaded.")
            OutlinedButton(onClick = { openAppSettings(context) }) { Text("Manage camera permission") }
        }

        SectionCard("Storage") {
            Text("Only the settings on this screen are stored.")
            OutlinedButton(onClick = { confirmReset = true }) { Text("Reset settings") }
        }

        SectionCard("About") {
            Text("SENTRY AI version $version")
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset settings?") },
            text = { Text("All settings return to their defaults.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.reset()
                    confirmReset = false
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
}
