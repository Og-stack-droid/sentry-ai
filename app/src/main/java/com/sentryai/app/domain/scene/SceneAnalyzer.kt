package com.sentryai.app.domain.scene

import com.sentryai.app.domain.detection.BoundingBox
import com.sentryai.app.domain.tracking.TrackedObject
import kotlin.math.hypot

enum class Side { LEFT, CENTER, RIGHT }

data class SceneDescription(
    val summary: String,
    val counts: Map<String, Int>,
    val relations: List<String>,
)

/**
 * Rule-based description. It only states what the detector reported and how the
 * boxes sit in the 2D image; it never guesses activities, posture or depth.
 */
class SceneAnalyzer {
    fun describe(objects: List<TrackedObject>): SceneDescription {
        if (objects.isEmpty()) {
            return SceneDescription("No objects detected.", emptyMap(), emptyList())
        }
        val counts = objects.groupingBy { it.label }.eachCount()
        val parts = counts.entries.map { (label, count) -> "$count ${plural(label, count)}" }
        val list = if (parts.size == 1) {
            parts.first()
        } else {
            parts.dropLast(1).joinToString(", ") + " and " + parts.last()
        }
        val verb = if (objects.size == 1) "is" else "are"

        val relations = mutableListOf<String>()
        for (i in objects.indices) {
            for (j in i + 1 until objects.size) {
                if (relations.size >= MAX_RELATIONS) break
                relation(objects[i], objects[j])?.let { relations += it }
            }
        }
        // A single object has no relations, so say where it is.
        if (objects.size == 1) {
            val only = objects.first()
            relations += "The ${only.label} is ${phrase(sideOf(only.box))}."
        }

        return SceneDescription("$list $verb visible.", counts, relations)
    }

    private fun relation(a: TrackedObject, b: TrackedObject): String? {
        val first = "The ${a.label}"
        val second = "the ${b.label}"
        return when {
            a.box.iou(b.box) >= OVERLAP_IOU -> "$first overlaps $second in the image."
            hypot(a.box.centerX - b.box.centerX, a.box.centerY - b.box.centerY) <= NEAR ->
                "$first is close to $second in the image."
            a.box.right <= b.box.left -> "$first is left of $second."
            b.box.right <= a.box.left -> "$first is right of $second."
            a.box.bottom <= b.box.top -> "$first is above $second."
            b.box.bottom <= a.box.top -> "$first is below $second."
            else -> null
        }
    }

    companion object {
        private const val MAX_RELATIONS = 6
        private const val OVERLAP_IOU = 0.1f
        private const val NEAR = 0.25f

        fun sideOf(box: BoundingBox): Side = when {
            box.centerX < 1f / 3f -> Side.LEFT
            box.centerX > 2f / 3f -> Side.RIGHT
            else -> Side.CENTER
        }

        fun phrase(side: Side): String = when (side) {
            Side.LEFT -> "on the left"
            Side.CENTER -> "in the center"
            Side.RIGHT -> "on the right"
        }

        /** Covers the labels of the COCO model, which EfficientDet-Lite0 uses. */
        fun plural(label: String, count: Int): String = when {
            count == 1 -> label
            label == "person" -> "people"
            label == "mouse" -> "mice"
            label == "knife" -> "knives"
            label == "sheep" || label == "skis" || label == "scissors" -> label
            label.endsWith("s") || label.endsWith("ch") || label.endsWith("sh") -> label + "es"
            else -> label + "s"
        }
    }
}
