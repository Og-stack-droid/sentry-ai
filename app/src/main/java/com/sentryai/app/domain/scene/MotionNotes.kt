package com.sentryai.app.domain.scene

import com.sentryai.app.domain.tracking.TrackedObject

/** A short note per object: which way it is moving and how long it has been in view. */
class MotionNotes {
    private class Seen(val firstMs: Long, var anchorX: Float, var anchorMs: Long, var direction: String?)

    private val seen = mutableMapOf<Int, Seen>()

    fun update(objects: List<TrackedObject>, nowMs: Long): Map<Int, String> {
        seen.keys.retainAll(objects.mapTo(mutableSetOf()) { it.id })
        return objects.associate { item ->
            val x = item.box.centerX
            val entry = seen.getOrPut(item.id) { Seen(nowMs, x, nowMs, null) }
            // Compared over half a second, so box jitter is not read as movement.
            if (nowMs - entry.anchorMs >= 500) {
                entry.direction = when {
                    x - entry.anchorX > 0.05f -> "moving right"
                    entry.anchorX - x > 0.05f -> "moving left"
                    else -> null
                }
                entry.anchorX = x
                entry.anchorMs = nowMs
            }
            val time = "${(nowMs - entry.firstMs) / 1_000}s"
            item.id to listOfNotNull(time, entry.direction).joinToString(", ")
        }
    }

    fun reset() = seen.clear()
}
