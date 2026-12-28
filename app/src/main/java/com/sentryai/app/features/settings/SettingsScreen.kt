package com.sentryai.app.features.settings

import com.sentryai.app.core.ui.ACCENT_NAMES
import androidx.compose.material3.OutlinedTextField
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import com.sentryai.app.domain.alerts.AlertPolicy
import com.sentryai.app.domain.events.ZonePreset
import com.sentryai.app.domain.settings.AppSettings
import com.sentryai.app.domain.settings.Option
import com.sentryai.app.domain.settings.Sensitivity
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

@Composable
fun SettingsRoute(viewModel: SettingsViewModel = hiltViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val taught by viewModel.taught.collectAsStateWithLifecycle()
    var strictness by remember(settings.matchThreshold) {
        mutableFloatStateOf(settings.matchThreshold)
    }
    val context = LocalContext.current
    var confirmReset by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }
    val notificationPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            permissionDenied = !it
            viewModel.setAlerts(it)
        }
    // Follows the finger while dragging; saved when released.
    var confidence by remember(settings.confidenceThreshold) {
        mutableFloatStateOf(settings.confidenceThreshold)
    }
    val version = remember {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }

    var renaming by remember { mutableStateOf<String?>(null) }
    val storageKb = remember(settings) {
        listOf("sentry.db", "sentry.db-wal").sumOf { context.getDatabasePath(it).length() } / 1024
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

        SectionCard("Appearance") {
            OptionRow("Light theme", settings.lightTheme) { viewModel.setOption(Option.LIGHT_THEME, it) }
            OptionRow("High contrast", settings.highContrast) {
                viewModel.setOption(Option.HIGH_CONTRAST, it)
            }
            OptionRow("Larger text", settings.largeText) { viewModel.setOption(Option.LARGE_TEXT, it) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ACCENT_NAMES.forEachIndexed { index, title ->
                    FilterChip(
                        selected = settings.accent == index,
                        onClick = { viewModel.setAccent(index) },
                        label = { Text(title) },
                    )
                }
            }
        }

        SectionCard("Accessibility") {
            OptionRow("Say each new object aloud", settings.announce) {
                viewModel.setOption(Option.ANNOUNCE, it)
            }
            OptionRow("Vibrate when an object is centred", settings.haptics) {
                viewModel.setOption(Option.HAPTICS, it)
            }
        }

        SectionCard("Ignore these objects") {
            AlertPolicy.CHOICES.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { label ->
                        val hidden = label in settings.hiddenLabels
                        FilterChip(
                            selected = hidden,
                            onClick = { viewModel.setHidden(label, !hidden) },
                            label = { Text(label) },
                        )
                    }
                }
            }
        }

        SectionCard("Alert timing") {
            Text("Wait before repeating an alert")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(10 to "10 s", 30 to "30 s", 120 to "2 min", 300 to "5 min").forEach { (value, title) ->
                    FilterChip(
                        selected = settings.cooldownSeconds == value,
                        onClick = { viewModel.setCooldown(value) },
                        label = { Text(title) },
                    )
                }
            }
            val snoozed = settings.snoozeUntilMs > System.currentTimeMillis()
            if (snoozed) {
                val until = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(settings.snoozeUntilMs))
                Text("Alerts are snoozed until $until")
            }
            OutlinedButton(onClick = { viewModel.snooze(if (snoozed) 0 else 60) }) {
                Text(if (snoozed) "End snooze" else "Snooze for 1 hour")
            }
        }

        SectionCard("Detection model") {
            OptionRow("Accurate mode: finds more, runs slower", settings.accurateModel) {
                viewModel.setOption(Option.ACCURATE_MODEL, it)
            }
        }

        SectionCard("My objects") {
            if (taught.isEmpty()) Text("None yet. Use Teach on the Scanner screen.")
            taught.forEach { (name, views) ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("$name ($views saved views)", Modifier.weight(1f))
                    TextButton(onClick = { renaming = name }) { Text("Rename") }
                    TextButton(onClick = { viewModel.forget(name) }) { Text("Forget") }
                }
            }
            Text("Match strictness: ${(strictness * 100).roundToInt()}%. Raise it if wrong things get your names.")
            Slider(
                value = strictness,
                onValueChange = { strictness = it },
                onValueChangeFinished = { viewModel.setMatchThreshold(strictness) },
                valueRange = 0.5f..0.9f,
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
            OptionRow("Battery saver when nothing moves", settings.batterySaver) {
                viewModel.setOption(Option.BATTERY_SAVER, it)
            }
        }

        SectionCard("Notifications") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Alerts while the Scanner is open", Modifier.weight(1f))
                Switch(
                    checked = settings.alertsEnabled,
                    onCheckedChange = { on ->
                        if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            viewModel.setAlerts(on)
                        }
                    },
                )
            }
            if (permissionDenied) {
                Text("Notifications are blocked for this app.")
                OutlinedButton(onClick = { openAppSettings(context) }) { Text("Open app settings") }
            }
            OptionRow("Speak alerts aloud", settings.spokenAlerts) {
                viewModel.setOption(Option.SPOKEN_ALERTS, it)
            }
            if (settings.alertsEnabled || settings.spokenAlerts) {
                OptionRow("Items left behind or missing", settings.itemAlerts) {
                    viewModel.setOption(Option.ITEM_ALERTS, it)
                }
                OptionRow("Only from 10 pm to 6 am", settings.nightOnly) {
                    viewModel.setOption(Option.NIGHT_ONLY, it)
                }
                Text("Alert me when these enter the view")
                AlertPolicy.CHOICES.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { label ->
                            val on = label in settings.alertLabels
                            FilterChip(
                                selected = on,
                                onClick = { viewModel.setAlertLabel(label, !on) },
                                label = { Text(label) },
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Zone entry and exit", Modifier.weight(1f))
                    Switch(checked = settings.zoneAlerts, onCheckedChange = { viewModel.setZoneAlerts(it) })
                }
            }
        }

        SectionCard("Privacy") {
            OptionRow("Private mode: don't save events", settings.privateMode) {
                viewModel.setOption(Option.PRIVATE_MODE, it)
            }
            Text("Camera frames are processed on this device and are not saved or uploaded.")
            Text("The weather card sends your approximate location to Open-Meteo when you tap it.")
            Text("The detection library may send usage and performance statistics to Google.")
            Text("Speech input uses your phone's speech app, which follows its own privacy rules.")
            OutlinedButton(onClick = { openAppSettings(context) }) { Text("Manage camera permission") }
        }

        SectionCard("Storage") {
            Text("Stored on this phone: settings, history, chat and taught objects.")
            Text("History uses about $storageKb KB.")
            Text("Delete old events when you next scan")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Never", 7 to "7 days", 30 to "30 days").forEach { (days, title) ->
                    FilterChip(
                        selected = settings.retentionDays == days,
                        onClick = { viewModel.setRetention(days) },
                        label = { Text(title) },
                    )
                }
            }
            OutlinedButton(onClick = { confirmClear = true }) { Text("Clear history and chat") }
            OutlinedButton(onClick = { confirmReset = true }) { Text("Reset settings") }
        }

        SectionCard("About") {
            Text("SENTRY AI version $version")
        }
    }

    renaming?.let { old ->
        var newName by remember(old) { mutableStateOf(old) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Rename $old") },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.rename(old, newName)
                    renaming = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Cancel") } },
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear history and chat?") },
            text = { Text("Saved events and messages are deleted permanently.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearData()
                    confirmClear = false
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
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

@Composable
private fun OptionRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
