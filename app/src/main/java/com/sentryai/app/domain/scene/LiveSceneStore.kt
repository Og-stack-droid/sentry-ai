package com.sentryai.app.domain.scene

import com.sentryai.app.domain.events.SceneEvent
import com.sentryai.app.domain.tracking.TrackedObject
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class LiveScene(
    /** Null until the scanner has analyzed a frame. */
    val description: SceneDescription? = null,
    val updatedAtMs: Long = 0,
    val objects: List<TrackedObject> = emptyList(),
    /** Newest first. */
    val events: List<SceneEvent> = emptyList(),
    val totalObjects: Int = 0,
)

@Singleton
class LiveSceneStore @Inject constructor() {
    private val _scene = MutableStateFlow(LiveScene())
    val scene: StateFlow<LiveScene> = _scene.asStateFlow()

    fun publish(update: SceneUpdate, timeMs: Long) = _scene.update {
        it.copy(
            description = update.description,
            updatedAtMs = timeMs,
            objects = update.objects,
            events = (update.events.asReversed() + it.events).take(MAX_EVENTS),
            totalObjects = it.totalObjects + update.newObjects,
        )
    }

    fun clear() {
        _scene.value = LiveScene()
    }

    private companion object {
        const val MAX_EVENTS = 100
    }
}
