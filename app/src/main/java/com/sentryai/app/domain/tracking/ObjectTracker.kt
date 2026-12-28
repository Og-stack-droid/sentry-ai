package com.sentryai.app.domain.tracking

import com.sentryai.app.domain.detection.BoundingBox
import com.sentryai.app.domain.detection.Detection

data class TrackedObject(
    val id: Int,
    val label: String,
    val score: Float,
    val box: BoundingBox,
    val color: String? = null,
    /** Time in view and direction, shown on the camera. */
    val note: String? = null,
)

data class TrackingConfig(
    /** Frames an object must be seen in before it counts. Filters out flicker. */
    val minHits: Int = 3,
    /** How long an unseen object is remembered before it has left. */
    val timeoutMs: Long = 1_500,
    val iouThreshold: Float = 0.3f,
)

data class TrackingResult(
    /** Confirmed objects seen in this frame. */
    val visible: List<TrackedObject>,
    val entered: List<TrackedObject>,
    val left: List<TrackedObject>,
)

/** Greedy IoU tracker. Objects only match others with the same label. Not thread safe. */
class ObjectTracker {
    private class Track(var obj: TrackedObject, var lastSeenMs: Long) {
        var hits = 1
        var confirmed = false
    }

    private val tracks = mutableListOf<Track>()
    private var nextId = 1

    fun update(detections: List<Detection>, nowMs: Long, config: TrackingConfig): TrackingResult {
        val entered = mutableListOf<TrackedObject>()
        val left = mutableListOf<TrackedObject>()

        // Expire first, so a long gap never revives an old track.
        val iterator = tracks.iterator()
        while (iterator.hasNext()) {
            val track = iterator.next()
            if (nowMs - track.lastSeenMs > config.timeoutMs) {
                if (track.confirmed) left += track.obj
                iterator.remove()
            }
        }

        val pairs = tracks.flatMap { track ->
            detections.indices
                .filter { detections[it].label == track.obj.label }
                .map { Triple(track, it, track.obj.box.iou(detections[it].box)) }
        }.filter { it.third >= config.iouThreshold }
            .sortedByDescending { it.third }

        val usedTracks = mutableSetOf<Track>()
        val usedDetections = mutableSetOf<Int>()
        val seen = mutableListOf<Track>()

        for ((track, index, _) in pairs) {
            if (track in usedTracks || index in usedDetections) continue
            usedTracks += track
            usedDetections += index
            val detection = detections[index]
            track.obj = track.obj.copy(score = detection.score, box = detection.box)
            track.lastSeenMs = nowMs
            track.hits++
            seen += track
        }

        detections.forEachIndexed { index, detection ->
            if (index !in usedDetections) {
                val track = Track(
                    TrackedObject(nextId++, detection.label, detection.score, detection.box),
                    nowMs,
                )
                tracks += track
                seen += track
            }
        }

        seen.forEach { track ->
            if (!track.confirmed && track.hits >= config.minHits) {
                track.confirmed = true
                entered += track.obj
            }
        }

        val visible = seen.filter { it.confirmed }.map { it.obj }.sortedBy { it.id }
        return TrackingResult(visible, entered, left)
    }

    /** Forgets all objects. IDs keep increasing so they stay unique. */
    fun reset() = tracks.clear()
}
