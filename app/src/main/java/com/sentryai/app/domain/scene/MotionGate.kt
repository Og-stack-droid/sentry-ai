package com.sentryai.app.domain.scene

import com.sentryai.app.domain.detection.BoundingBox

/** Reports a scene as still when nothing has moved for a while. Not thread safe. */
class MotionGate(private val stillAfterMs: Long = 10_000) {
    private var previous = emptyList<BoundingBox>()
    private var movedAtMs: Long? = null

    fun isStill(boxes: List<BoundingBox>, nowMs: Long): Boolean {
        val moved = boxes.size != previous.size ||
            boxes.any { box -> previous.none { it.iou(box) >= 0.85f } }
        val since = movedAtMs
        if (moved || since == null) {
            previous = boxes
            movedAtMs = nowMs
            return false
        }
        return nowMs - since >= stillAfterMs
    }

    fun reset() {
        previous = emptyList()
        movedAtMs = null
    }
}
