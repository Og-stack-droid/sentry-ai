package com.sentryai.app.features.insights

import com.sentryai.app.domain.history.highlightsFrom
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.OutlinedButton
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sentryai.app.core.ui.ScreenColumn
import com.sentryai.app.core.ui.SectionCard
import com.sentryai.app.domain.history.HistoryRepository
import com.sentryai.app.domain.history.StoredEvent
import com.sentryai.app.domain.history.insightsFrom
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class InsightsViewModel @Inject constructor(history: HistoryRepository) : ViewModel() {
    val events: StateFlow<List<StoredEvent>> = history.events
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

private fun lastSevenMidnights(): List<Long> = (6 downTo 0).map { daysAgo ->
    Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, -daysAgo)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

@Composable
fun InsightsRoute(viewModel: InsightsViewModel = hiltViewModel()) {
    val events by viewModel.events.collectAsStateWithLifecycle()
    val days = remember { lastSevenMidnights() }
    val insights = remember(events) {
        insightsFrom(events, days) { time ->
            Calendar.getInstance().apply { timeInMillis = time }.get(Calendar.HOUR_OF_DAY)
        }
    }
    val dayName = remember { SimpleDateFormat("EEE", Locale.getDefault()) }
    val most = insights.perDay.maxOrNull()?.coerceAtLeast(1) ?: 1

    val context = LocalContext.current

    ScreenColumn {
        Text("Insights", style = MaterialTheme.typography.headlineSmall)

        SectionCard("Objects seen, last 7 days") {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                insights.perDay.forEachIndexed { index, count ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$count", style = MaterialTheme.typography.labelSmall)
                        Box(
                            Modifier.fillMaxWidth()
                                .height((4 + 100 * count / most).dp)
                                .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small),
                        )
                        Text(dayName.format(Date(days[index])), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        SectionCard("Busiest hours") {
            val peak = insights.perHour.maxOrNull() ?: 0
            if (peak == 0) {
                Text("No activity this week.")
            } else {
                Row(
                    Modifier.fillMaxWidth().height(80.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    insights.perHour.forEach { count ->
                        Box(
                            Modifier.weight(1f)
                                .height((2 + 78 * count / peak).dp)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                }
                Text("Midnight to midnight. Busiest: ${insights.perHour.indexOf(peak)}:00")
            }
        }

        SectionCard("Seen most often") {
            val top = insights.topObjects
            if (top.isEmpty()) Text("Scan for a while and this fills in.")
            top.forEach { (label, count) ->
                Text("$label, $count")
                LinearProgressIndicator(
                    progress = { count.toFloat() / top.first().second },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        val highlights = highlightsFrom(events, days.first(), days.first() - 7 * 86_400_000L)
        SectionCard("This week") {
            Text("Objects seen: ${highlights.thisWeek}. The week before: ${highlights.lastWeek}.")
            Text("Alerts sent: ${highlights.alerts}")
            highlights.missing.take(3).forEach { (label, count) -> Text("$label went missing: $count") }
        }
        OutlinedButton(onClick = {
            val top = insights.topObjects.joinToString(", ") { "${it.first} (${it.second})" }
            val text = "Sentry this week: ${highlights.thisWeek} objects seen. Most often: $top"
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
            context.startActivity(Intent.createChooser(send, "Share insights"))
        }) { Text("Share") }

        Text("Based on your latest 500 events.", style = MaterialTheme.typography.bodySmall)
    }
}
