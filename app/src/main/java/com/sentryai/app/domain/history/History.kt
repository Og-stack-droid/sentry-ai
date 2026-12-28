package com.sentryai.app.domain.history

import com.sentryai.app.domain.events.EventType
import com.sentryai.app.domain.events.SceneEvent
import com.sentryai.app.domain.settings.AppSettings
import com.sentryai.app.domain.tracking.TrackedObject
import kotlinx.coroutines.flow.Flow

data class StoredEvent(
    val id: Long,
    val sessionId: Long,
    val sceneId: Long,
    val type: EventType,
    val label: String?,
    val message: String,
    val timeMs: Long,
    val notified: Boolean,
)

data class SceneSnapshot(
    val id: Long,
    val timeMs: Long,
    val summary: String,
    val labels: List<String>,
)

data class ChatMessage(val id: Long, val fromUser: Boolean, val text: String, val timeMs: Long)

interface HistoryRepository {
    /** Newest first. */
    val events: Flow<List<StoredEvent>>
    val totalDetections: Flow<Int>
    suspend fun startSession(timeMs: Long, settings: AppSettings): Long
    suspend fun endSession(sessionId: Long, timeMs: Long)

    /** Saves one scene with its objects and events. [notified] lists events that raised an alert. */
    suspend fun recordScene(
        sessionId: Long,
        timeMs: Long,
        summary: String,
        objects: List<TrackedObject>,
        events: List<SceneEvent>,
        notified: Set<SceneEvent>,
    )

    /** Newest first. */
    suspend fun latestScenes(limit: Int): List<SceneSnapshot>
    suspend fun sceneLabels(sceneId: Long): List<String>
    suspend fun deleteEvent(id: Long)
    suspend fun clear()
    suspend fun deleteBefore(timeMs: Long)
}

interface ConversationRepository {
    /** Oldest first. */
    val messages: Flow<List<ChatMessage>>
    suspend fun add(fromUser: Boolean, text: String, timeMs: Long)
    suspend fun clear()
}

enum class EventCategory(val title: String) {
    ALL("All"), OBJECTS("Objects"), ZONE("Zone"), SCENE("Scene"), ALERTS("Alerts");

    fun matches(event: StoredEvent): Boolean = when (this) {
        ALL -> true
        OBJECTS -> event.type == EventType.ENTERED || event.type == EventType.LEFT ||
            event.type == EventType.LEFT_BEHIND || event.type == EventType.MISSING
        ZONE -> event.type == EventType.ZONE_ENTERED || event.type == EventType.ZONE_LEFT
        SCENE -> event.type == EventType.SCENE_CHANGED
        ALERTS -> event.notified
    }
}

fun List<StoredEvent>.search(query: String, category: EventCategory): List<StoredEvent> =
    filter { category.matches(it) && it.message.contains(query.trim(), ignoreCase = true) }

/** Spreadsheet text. Cells that could run as formulas are quoted with an apostrophe. */
fun toCsv(events: List<StoredEvent>, formatTime: (Long) -> String): String {
    fun cell(value: String): String {
        val safe = if (value.firstOrNull() in listOf('=', '+', '-', '@')) "'$value" else value
        return "\"" + safe.replace("\"", "\"\"") + "\""
    }
    val rows = events.map {
        listOf(formatTime(it.timeMs), it.type.name, it.label.orEmpty(), it.message, it.sessionId.toString())
    }
    return (listOf(listOf("time", "type", "object", "message", "session")) + rows)
        .joinToString("\r\n", postfix = "\r\n") { row -> row.joinToString(",") { cell(it) } }
}
