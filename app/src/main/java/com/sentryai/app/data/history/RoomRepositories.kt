package com.sentryai.app.data.history

import com.sentryai.app.data.db.ConversationDao
import com.sentryai.app.data.db.ConversationEntity
import com.sentryai.app.data.db.DetectionEntity
import com.sentryai.app.data.db.EventEntity
import com.sentryai.app.data.db.HistoryDao
import com.sentryai.app.data.db.SceneEntity
import com.sentryai.app.data.db.SessionEntity
import com.sentryai.app.data.db.UserSettingsEntity
import com.sentryai.app.domain.events.EventType
import com.sentryai.app.domain.events.SceneEvent
import com.sentryai.app.domain.history.ChatMessage
import com.sentryai.app.domain.history.ConversationRepository
import com.sentryai.app.domain.history.HistoryRepository
import com.sentryai.app.domain.history.SceneSnapshot
import com.sentryai.app.domain.history.StoredEvent
import com.sentryai.app.domain.settings.AppSettings
import com.sentryai.app.domain.tracking.TrackedObject
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomHistoryRepository @Inject constructor(private val dao: HistoryDao) : HistoryRepository {

    override val events: Flow<List<StoredEvent>> = dao.events().map { rows ->
        rows.map { row ->
            val e = row.event
            StoredEvent(
                e.id, row.sessionId, e.sceneId, EventType.valueOf(e.type),
                e.label, e.message, e.timeMs, e.notified,
            )
        }
    }

    override val totalDetections: Flow<Int> = dao.totalDetections()

    override suspend fun startSession(timeMs: Long, settings: AppSettings): Long {
        val settingsId = dao.insertSettings(
            UserSettingsEntity(
                sensitivity = settings.sensitivity.name,
                confidenceThreshold = settings.confidenceThreshold,
                zone = settings.zone.name,
            ),
        )
        return dao.insertSession(SessionEntity(settingsId = settingsId, startedAtMs = timeMs))
    }

    override suspend fun endSession(sessionId: Long, timeMs: Long) = dao.endSession(sessionId, timeMs)

    override suspend fun recordScene(
        sessionId: Long,
        timeMs: Long,
        summary: String,
        objects: List<TrackedObject>,
        events: List<SceneEvent>,
        notified: Set<SceneEvent>,
    ) = dao.insertSceneWithContents(
        SceneEntity(sessionId = sessionId, timeMs = timeMs, summary = summary),
        objects.map {
            DetectionEntity(
                sceneId = 0, trackId = it.id, label = it.label, score = it.score,
                boxLeft = it.box.left, boxTop = it.box.top,
                boxRight = it.box.right, boxBottom = it.box.bottom,
            )
        },
        events.map {
            EventEntity(
                sceneId = 0, type = it.type.name, label = it.label, message = it.message,
                timeMs = it.timeMs, notified = it in notified,
            )
        },
    )

    override suspend fun latestScenes(limit: Int): List<SceneSnapshot> =
        dao.latestScenes(limit).map { SceneSnapshot(it.id, it.timeMs, it.summary, dao.labels(it.id)) }

    override suspend fun sceneLabels(sceneId: Long) = dao.labels(sceneId)

    override suspend fun deleteEvent(id: Long) = dao.deleteEvent(id)

    override suspend fun clear() = dao.clear()

    override suspend fun deleteBefore(timeMs: Long) = dao.deleteScenesBefore(timeMs)
}

class RoomConversationRepository @Inject constructor(
    private val dao: ConversationDao,
) : ConversationRepository {
    override val messages: Flow<List<ChatMessage>> = dao.messages().map { rows ->
        rows.map { ChatMessage(it.id, it.fromUser, it.text, it.timeMs) }
    }

    override suspend fun add(fromUser: Boolean, text: String, timeMs: Long) =
        dao.insert(ConversationEntity(fromUser = fromUser, text = text, timeMs = timeMs))

    override suspend fun clear() = dao.clear()
}
