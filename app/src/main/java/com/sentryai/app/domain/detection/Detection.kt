package com.sentryai.app.domain.detection

/** Coordinates are fractions (0..1) of the image as shown on screen. */
data class BoundingBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
    val area: Float get() = (right - left).coerceAtLeast(0f) * (bottom - top).coerceAtLeast(0f)

    /** Intersection over union, 0 (apart) to 1 (identical). */
    fun iou(other: BoundingBox): Float {
        val overlap = BoundingBox(
            maxOf(left, other.left),
            maxOf(top, other.top),
            minOf(right, other.right),
            minOf(bottom, other.bottom),
        ).area
        val union = area + other.area - overlap
        return if (union <= 0f) 0f else overlap / union
    }
}

data class Detection(val label: String, val score: Float, val box: BoundingBox)
