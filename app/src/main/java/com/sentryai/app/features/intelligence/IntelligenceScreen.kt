package com.sentryai.app.features.intelligence

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sentryai.app.core.ui.ScreenColumn
import com.sentryai.app.core.ui.SectionCard
import com.sentryai.app.domain.scene.LiveScene
import com.sentryai.app.domain.scene.LiveSceneStore
import com.sentryai.app.domain.scene.SceneAnalyzer
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

@HiltViewModel
class IntelligenceViewModel @Inject constructor(store: LiveSceneStore) : ViewModel() {
    val scene: StateFlow<LiveScene> = store.scene
}

@Composable
fun IntelligenceRoute(viewModel: IntelligenceViewModel = hiltViewModel()) {
    val scene by viewModel.scene.collectAsStateWithLifecycle()
    val time = DateFormat.getTimeInstance()
    val description = scene.description

    ScreenColumn {
        Text("Intelligence", style = MaterialTheme.typography.headlineSmall)

        if (description == null) {
            Text("Nothing analyzed yet. Open Scanner and point the camera at something.")
            return@ScreenColumn
        }

        SectionCard("Last scene, ${time.format(Date(scene.updatedAtMs))}") {
            Text(description.summary)
            Text("Rule-based summary of detector results.", style = MaterialTheme.typography.bodySmall)
        }
        SectionCard("Object counts") {
            if (description.counts.isEmpty()) Text("None")
            description.counts.forEach { (label, count) ->
                Text("${SceneAnalyzer.plural(label, count)}: $count")
            }
        }
        SectionCard("Positions") {
            if (description.relations.isEmpty()) Text("None")
            description.relations.forEach { Text(it) }
        }
        SectionCard("Latest observations") {
            if (scene.events.isEmpty()) Text("None yet.")
            scene.events.take(20).forEach {
                Text("${time.format(Date(it.timeMs))}  ${it.message}")
            }
        }
    }
}
