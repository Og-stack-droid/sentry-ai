package com.sentryai.app.features.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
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
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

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
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    val clock = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }

    ScreenColumn {
        Column {
            Text(greeting, style = MaterialTheme.typography.headlineMedium)
            Text("Sentry is ready when you are.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // The one thing people open the app to do gets the most room.
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Look around", style = MaterialTheme.typography.headlineSmall)
                Text("The camera only runs while the Scanner is open.")
                Button(
                    onClick = { onOpen(Destination.Scanner) },
                    enabled = status.cameraAvailable,
                ) { Text("Start scanning") }
                if (!status.cameraAvailable) Text("No camera was found on this device.")
                if (!status.detectionModelInstalled) Text("The detection model is missing from this build.")
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile("Ask Sentry", "Questions about the scene", Modifier.weight(1f)) {
                onOpen(Destination.Assistant)
            }
            Tile("Check a photo", "From your gallery", Modifier.weight(1f)) {
                onOpen(Destination.Photo)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile("Insights", "$total objects recorded", Modifier.weight(1f)) {
                onOpen(Destination.Insights)
            }
            Tile("Live summary", "What is in view", Modifier.weight(1f)) {
                onOpen(Destination.Intelligence)
            }
        }

        WeatherCard()

        SectionCard("Lately") {
            if (recent.isEmpty()) Text("Nothing yet. Your first scan will show up here.")
            recent.forEach { event ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(event.message, Modifier.weight(1f))
                    Text(
                        clock.format(Date(event.timeMs)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun Tile(title: String, detail: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
