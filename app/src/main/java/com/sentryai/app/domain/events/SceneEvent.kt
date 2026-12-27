package com.sentryai.app.domain.events

import com.sentryai.app.domain.detection.BoundingBox

enum class EventType { ENTERED, LEFT, ZONE_ENTERED, ZONE_LEFT, SCENE_CHANGED, LEFT_BEHIND, MISSING }

data class SceneEvent(
    val type: EventType,
    val message: String,
    val timeMs: Long,
    val label: String? = null,
)

/** Preset detection zones, as parts of the image. */
enum class ZonePreset(val title: String, val box: BoundingBox?) {
    OFF("Off", null),
    LEFT("Left", BoundingBox(0f, 0f, 0.5f, 1f)),
    CENTER("Center", BoundingBox(0.25f, 0.2f, 0.75f, 0.8f)),
    RIGHT("Right", BoundingBox(0.5f, 0f, 1f, 1f));

    /** An object is in the zone when the middle of its box is. */
    fun contains(target: BoundingBox): Boolean {
        val zone = box ?: return false
        return target.centerX in zone.left..zone.right && target.centerY in zone.top..zone.bottom
    }
}
