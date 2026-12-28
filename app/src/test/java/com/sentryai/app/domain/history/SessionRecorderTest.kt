package com.sentryai.app.domain.history

import com.sentryai.app.domain.alerts.AlertNotifier
import com.sentryai.app.domain.alerts.Announcer
import com.sentryai.app.domain.events.EventType
import com.sentryai.app.domain.events.SceneEvent
import com.sentryai.app.domain.scene.SceneDescription
import com.sentryai.app.domain.scene.SceneUpdate
import com.sentryai.app.domain.settings.AppSettings
import com.sentryai.app.domain.tracking.TrackedObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionRecorderTest {
    private class FakeHistory : HistoryRepository {
        var sessions = 0
        var ended = 0
        val alerted = mutableListOf<Int>()
        override val events = flowOf(emptyList<StoredEvent>())
        override val totalDetections = flowOf(0)
        override suspend fun startSession(timeMs: Long, settings: AppSettings) = (++sessions).toLong()
        override suspend fun endSession(sessionId: Long, timeMs: Long) {
            ended++
        }
        override suspend fun recordScene(
            sessionId: Long,
            timeMs: Long,
            summary: String,
            objects: List<TrackedObject>,
            events: List<SceneEvent>,
            notified: Set<SceneEvent>,
        ) {
            alerted += notified.size
        }
        override suspend fun latestScenes(limit: Int) = emptyList<SceneSnapshot>()
        override suspend fun sceneLabels(sceneId: Long) = emptyList<String>()
        override suspend fun deleteEvent(id: Long) = Unit
        override suspend fun clear() = Unit
        override suspend fun deleteBefore(timeMs: Long) = Unit
    }

    private val history = FakeHistory()
    private val notifier = object : AlertNotifier {
        override fun show(event: SceneEvent) = true
    }
    private val spoken = mutableListOf<String>()
    private val announcer = object : Announcer {
        override fun speak(text: String) {
            spoken += text
        }
    }
    private val recorder = SessionRecorder(history, notifier, announcer, CoroutineScope(Dispatchers.Unconfined))

    private fun entered(time: Long) = SceneUpdate(
        emptyList(),
        SceneDescription("", emptyMap(), emptyList()),
        listOf(SceneEvent(EventType.ENTERED, "person entered", time, "person")),
        1,
    )

    @Test
    fun oneSessionUntilStoppedAndRepeatAlertsAreHeldBack() {
        val settings = AppSettings(alertsEnabled = true)
        recorder.record(entered(0), settings, 0)
        recorder.record(entered(1_000), settings, 1_000)
        recorder.record(entered(40_000), settings, 40_000)
        recorder.stop(41_000)
        assertEquals(1, history.sessions)
        assertEquals(1, history.ended)
        assertEquals(listOf(1, 0, 1), history.alerted)
    }

    @Test
    fun noAlertsWhenDisabled() {
        recorder.record(entered(0), AppSettings(), 0)
        assertEquals(listOf(0), history.alerted)
    }

    @Test
    fun searchFiltersByTextAndCategory() {
        val events = listOf(
            StoredEvent(1, 1, 1, EventType.ENTERED, "cat", "cat #1 entered the view", 0, false),
            StoredEvent(2, 1, 1, EventType.ZONE_LEFT, "dog", "dog #2 left the zone", 0, true),
        )
        assertEquals(listOf(1L), events.search("CAT", EventCategory.ALL).map { it.id })
        assertEquals(listOf(2L), events.search("", EventCategory.ZONE).map { it.id })
        assertEquals(listOf(2L), events.search("", EventCategory.ALERTS).map { it.id })
    }
}
