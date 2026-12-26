package com.sentryai.app.features.pending

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sentryai.app.navigation.Destination

/** Stand-in for a feature that is not built yet. Delete once every screen exists. */
@Composable
fun PendingScreen(destination: Destination, onBack: () -> Unit) {
    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(destination.title, style = MaterialTheme.typography.headlineSmall)
            Text("Not built yet. Planned for Phase ${destination.phase}.")
            Button(onClick = onBack) { Text("Back") }
        }
    }
}
