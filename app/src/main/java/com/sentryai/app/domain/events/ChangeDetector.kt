package com.sentryai.app.domain.events

import com.sentryai.app.domain.tracking.TrackingResult
import kotlin.math.abs

/** Turns tracking results into events. Each change is reported once. Not thread safe. */
class ChangeDetector {
    private val inZone = mutableMapOf<Int, String>()
    private var baseline: Map<String, Int> = emptyMap()
    private var zoneUsed = ZonePreset.OFF

    fun update(
        result: TrackingResult,
        zone: ZonePreset,
        significantChange: Int,
        timeMs: Long,
    ): List<SceneEvent> {
        val events = mutableListOf<SceneEvent>()
        fun add(type: EventType, message: String) {
            events += SceneEvent(type, message, timeMs)
        }

        if (zone != zoneUsed) {
            inZone.clear()
            zoneUsed = zone
        }

        result.entered.forEach { add(EventType.ENTERED, "${it.label} #${it.id} entered the view") }

        if (zone != ZonePreset.OFF) {
            result.visible.forEach {
                val inside = zone.contains(it.box)
                if (inside && it.id !in inZone) {
                    inZone[it.id] = it.label
                    add(EventType.ZONE_ENTERED, "${it.label} #${it.id} entered the zone")
                } else if (!inside && inZone.remove(it.id) != null) {
                    add(EventType.ZONE_LEFT, "${it.label} #${it.id} left the zone")
                }
            }
        }

        result.left.forEach {
            if (inZone.remove(it.id) != null) {
                add(EventType.ZONE_LEFT, "${it.label} #${it.id} left the zone")
            }
            add(EventType.LEFT, "${it.label} #${it.id} left the view")
        }

        // Compare what is present with the last reported state, only when something changed.
        if (result.entered.isNotEmpty() || result.left.isNotEmpty()) {
            val current = present(result)
            val difference = (current.keys + baseline.keys)
                .sumOf { abs((current[it] ?: 0) - (baseline[it] ?: 0)) }
            if (difference >= significantChange) {
                baseline = current
                add(EventType.SCENE_CHANGED, "Scene changed: $difference objects differ")
            }
        }
        return events
    }

    // Objects briefly hidden are still counted until the tracker says they left.
    private val known = mutableMapOf<Int, String>()

    private fun present(result: TrackingResult): Map<String, Int> {
        result.entered.forEach { known[it.id] = it.label }
        result.left.forEach { known.remove(it.id) }
        return known.values.groupingBy { it }.eachCount()
    }

    fun reset() {
        inZone.clear()
        known.clear()
        baseline = emptyMap()
    }
}
