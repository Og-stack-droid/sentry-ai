package com.sentryai.app.features.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sentryai.app.core.ui.ScreenColumn
import com.sentryai.app.core.ui.SectionCard
import com.sentryai.app.domain.history.StoredEvent
import com.sentryai.app.domain.system.SystemStatus
import com.sentryai.app.features.weather.WeatherCard
import com.sentryai.app.navigation.Destination

@Composable
fun DashboardRoute(
    onOpen: (Destination) -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    val total by viewModel.total.collectAsStateWithLifecycle()
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    DashboardScreen(status, total, recent, onOpen)
}

@Composable
private fun DashboardScreen(
    status: SystemStatus,
    total: Int,
    recent: List<StoredEvent>,
    onOpen: (Destination) -> Unit,
) {
    ScreenColumn {
        Text("SENTRY AI", style = MaterialTheme.typography.headlineMedium)
        Text("On-device vision assistant", color = MaterialTheme.colorScheme.onSurfaceVariant)

        WeatherCard()

        SectionCard("System status") {
            Text("Camera: " + if (status.cameraAvailable) "available" else "not found")
            Text("Detection model: " + if (status.detectionModelInstalled) "installed" else "not installed")
            Text("Monitoring: off. The camera runs only while Live Scanner is open.")
        }

        Button(
            onClick = { onOpen(Destination.Scanner) },
            enabled = status.cameraAvailable,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Start camera")
        }

        SectionCard("Total detections") {
            Text("$total tracked objects saved")
        }
        SectionCard("Recent events") {
            if (recent.isEmpty()) Text("None yet.")
            recent.forEach { Text(it.message) }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(Destination.Intelligence, Destination.Assistant).forEach { destination ->
                OutlinedButton(onClick = { onOpen(destination) }, modifier = Modifier.weight(1f)) {
                    Text(destination.title)
                }
            }
        }
    }
}
