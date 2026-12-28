package com.sentryai.app.features.history

import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sentryai.app.domain.history.EventCategory
import com.sentryai.app.domain.history.HistoryRepository
import com.sentryai.app.domain.history.StoredEvent
import com.sentryai.app.domain.history.search
import com.sentryai.app.domain.history.toCsv
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class HistoryViewModel @Inject constructor(private val repository: HistoryRepository) : ViewModel() {
    val events: StateFlow<List<StoredEvent>> = repository.events
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    suspend fun labels(sceneId: Long) = repository.sceneLabels(sceneId)

    /** Writes to a file the user picked. Returns false if it could not be written. */
    suspend fun export(resolver: ContentResolver, uri: Uri, csv: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                resolver.openOutputStream(uri, "wt")?.use { it.write(csv.toByteArray()) } != null
            } catch (_: IOException) {
                false
            } catch (_: SecurityException) {
                false
            }
        }

    fun deleteAll(ids: List<Long>) = viewModelScope.launch { ids.forEach { repository.deleteEvent(it) } }

    fun delete(id: Long) = viewModelScope.launch { repository.deleteEvent(id) }
}

private fun startOfDay(daysAgo: Int): Long = Calendar.getInstance().apply {
    add(Calendar.DAY_OF_YEAR, -daysAgo)
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

@Composable
fun HistoryRoute(viewModel: HistoryViewModel = hiltViewModel()) {
    val events by viewModel.events.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(EventCategory.ALL) }
    var selected by remember { mutableStateOf<StoredEvent?>(null) }
    var days by rememberSaveable { mutableStateOf(0) }
    val shown = remember(events, query, category, days) {
        val since = if (days == 0) 0 else startOfDay(daysAgo = days - 1)
        events.search(query, category).filter { it.timeMs >= since }
    }
    val format = remember { DateFormat.getDateTimeInstance() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf(false) }
    var exportMessage by remember { mutableStateOf<String?>(null) }
    val save = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            val csv = toCsv(shown) { format.format(Date(it)) }
            scope.launch {
                val ok = viewModel.export(context.contentResolver, uri, csv)
                exportMessage = if (ok) "Exported." else "The file could not be written."
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Event History", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search events") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EventCategory.entries.forEach {
                FilterChip(selected = category == it, onClick = { category = it }, label = { Text(it.title) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0 to "All time", 1 to "Today", 7 to "7 days").forEach { (value, title) ->
                FilterChip(selected = days == value, onClick = { days = value }, label = { Text(title) })
            }
        }
        if (shown.isEmpty()) {
            Text("No events to show.")
        } else {
            Row {
                TextButton(onClick = { save.launch("sentry-events.csv") }) { Text("Export CSV") }
                TextButton(onClick = { confirmDelete = true }) { Text("Delete these ${shown.size}") }
            }
        }
        exportMessage?.let { Text(it) }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shown, key = { it.id }) { event ->
                Card(Modifier.fillMaxWidth().clickable { selected = event }) {
                    Column(Modifier.padding(12.dp)) {
                        Text(event.message)
                        Text(format.format(Date(event.timeMs)), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${shown.size} events?") },
            text = { Text("This removes every event in the current list and cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteAll(shown.map { it.id })
                    confirmDelete = false
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }

    selected?.let { event ->
        var labels by remember(event.id) { mutableStateOf<List<String>?>(null) }
        LaunchedEffect(event.id) { labels = viewModel.labels(event.sceneId) }
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(event.message) },
            text = {
                Column {
                    Text(format.format(Date(event.timeMs)))
                    Text("Type: " + event.type.name.lowercase().replace('_', ' '))
                    Text("Session ${event.sessionId}")
                    Text("Alert sent: " + if (event.notified) "yes" else "no")
                    labels?.let { Text("Objects then: " + it.joinToString(", ").ifEmpty { "none" }) }
                }
            },
            confirmButton = { TextButton(onClick = { selected = null }) { Text("Close") } },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.delete(event.id)
                    selected = null
                }) { Text("Delete") }
            },
        )
    }
}
