package com.sentryai.app.domain.scene

import com.sentryai.app.domain.detection.Detection
import com.sentryai.app.domain.events.ChangeDetector
import com.sentryai.app.domain.events.ItemWatcher
import com.sentryai.app.domain.events.SceneEvent
import com.sentryai.app.domain.settings.AppSettings
import com.sentryai.app.domain.settings.Sensitivity
import com.sentryai.app.domain.tracking.ObjectTracker
import com.sentryai.app.domain.tracking.TrackedObject
import com.sentryai.app.domain.tracking.TrackingConfig

data class SceneUpdate(
    val objects: List<TrackedObject>,
    val description: SceneDescription,
    val events: List<SceneEvent>,
    val newObjects: Int,
)

/** Detections in, tracked scene and events out. Use from one thread. */
class ScenePipeline {
    private val tracker = ObjectTracker()
    private val changes = ChangeDetector()
    private val items = ItemWatcher()
    private val analyzer = SceneAnalyzer()

    fun process(
        detections: List<Detection>,
        settings: AppSettings,
        elapsedMs: Long,
        wallClockMs: Long,
    ): SceneUpdate {
        val (config, significantChange) = when (settings.sensitivity) {
            Sensitivity.HIGH -> TrackingConfig(minHits = 2, timeoutMs = 800) to 1
            Sensitivity.MEDIUM -> TrackingConfig(minHits = 3, timeoutMs = 1_500) to 2
            Sensitivity.LOW -> TrackingConfig(minHits = 5, timeoutMs = 3_000) to 3
        }
        val confident = detections.filter {
            it.score >= settings.confidenceThreshold && it.label !in settings.hiddenLabels
        }
        val result = tracker.update(confident, elapsedMs, config)
        return SceneUpdate(
            objects = result.visible,
            description = analyzer.describe(result.visible),
            events = changes.update(result, settings.zone, significantChange, wallClockMs) +
                items.update(result.visible.mapTo(mutableSetOf()) { it.label }, elapsedMs, wallClockMs),
            newObjects = result.entered.size,
        )
    }

    fun reset() {
        tracker.reset()
        changes.reset()
        items.reset()
    }
}
