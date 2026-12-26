package com.sentryai.app.features.pending

import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.sentryai.app.core.ui.ScreenColumn
import com.sentryai.app.navigation.Destination

/** Stand-in for a feature that is not built yet. Delete once every screen exists. */
@Composable
fun PendingScreen(destination: Destination, onBack: () -> Unit) {
    ScreenColumn {
        Text(destination.title, style = MaterialTheme.typography.headlineSmall)
        Text("Not built yet. Planned for Phase ${destination.phase}.")
        Button(onClick = onBack) { Text("Back") }
    }
}
