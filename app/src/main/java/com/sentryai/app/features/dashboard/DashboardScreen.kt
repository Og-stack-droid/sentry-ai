package com.sentryai.app.features.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sentryai.app.domain.system.SystemStatus
import com.sentryai.app.navigation.Destination

@Composable
fun DashboardRoute(
    onOpen: (Destination) -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    DashboardScreen(status, onOpen)
}

@Composable
private fun DashboardScreen(status: SystemStatus, onOpen: (Destination) -> Unit) {
    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("SENTRY AI", style = MaterialTheme.typography.headlineMedium)

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("System status", style = MaterialTheme.typography.titleMedium)
                    Text("Camera: " + if (status.cameraAvailable) "available" else "not found")
                    Text(
                        "Detection model: " +
                            if (status.detectionModelInstalled) "installed" else "not installed",
                    )
                }
            }

            Destination.entries
                .filter { it != Destination.Dashboard }
                .forEach { destination ->
                    OutlinedButton(
                        onClick = { onOpen(destination) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(destination.title)
                    }
                }
        }
    }
}
