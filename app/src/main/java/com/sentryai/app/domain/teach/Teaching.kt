package com.sentryai.app.domain.teach

import com.sentryai.app.domain.detection.BoundingBox
import com.sentryai.app.domain.detection.Detection
import kotlin.math.sqrt
import kotlinx.coroutines.flow.Flow

/** One view of an object the user named, stored as numbers, not as a picture. */
class TaughtSample(val name: String, val vector: FloatArray)

interface TaughtRepository {
    val samples: Flow<List<TaughtSample>>
    suspend fun add(name: String, vector: FloatArray)
    suspend fun forget(name: String)
    suspend fun rename(name: String, newName: String)
}

/** Lower case letters and single spaces, so the assistant can find the name in a question. */
fun cleanName(raw: String): String =
    raw.lowercase().replace(Regex("[^a-z ]"), " ").replace(Regex(" +"), " ").trim().take(30)

object TeachMatcher {
    data class Match(val name: String, val similarity: Float)

    fun cosine(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size) return 0f
        var dot = 0f
        var lengthA = 0f
        var lengthB = 0f
        for (i in a.indices) {
            dot += a[i] * b[i]
            lengthA += a[i] * a[i]
            lengthB += b[i] * b[i]
        }
        return if (lengthA == 0f || lengthB == 0f) 0f else dot / sqrt(lengthA * lengthB)
    }

    /** The closest taught view, if it is at least [threshold] similar. */
    fun match(vector: FloatArray, samples: List<TaughtSample>, threshold: Float): Match? =
        samples.map { Match(it.name, cosine(vector, it.vector)) }
            .maxByOrNull { it.similarity }
            ?.takeIf { it.similarity >= threshold }
}

/**
 * Renames detections that look like a taught object. Results are reused for a box that
 * has barely moved, so the second model does not run on every frame. Use from one thread.
 */
class Relabeler {
    private class Entry(
        val box: BoundingBox,
        val label: String,
        val atMs: Long,
        val match: TeachMatcher.Match?,
    )

    private var cache = emptyList<Entry>()
    private var knownSamples: List<TaughtSample>? = null

    fun apply(
        detections: List<Detection>,
        samples: List<TaughtSample>,
        threshold: Float,
        nowMs: Long,
        embed: (Detection) -> FloatArray?,
    ): List<Detection> {
        if (samples !== knownSamples) {
            cache = emptyList()
            knownSamples = samples
        }
        if (samples.isEmpty()) return detections

        val next = mutableListOf<Entry>()
        val result = detections.map { detection ->
            // People are never renamed, so the app cannot be taught to identify someone.
            if (detection.label == "person") return@map detection
            val near = cache
                .filter { it.label == detection.label && it.box.iou(detection.box) >= SAME_BOX }
                .maxByOrNull { it.box.iou(detection.box) }
            val entry = if (near != null && nowMs - near.atMs < REUSE_MS) {
                Entry(detection.box, detection.label, near.atMs, near.match)
            } else {
                // A box already matched keeps its name slightly below the threshold,
                // which stops the label flickering between frames.
                val needed = if (near?.match != null) threshold - HOLD_MARGIN else threshold
                val match = embed(detection)?.let { TeachMatcher.match(it, samples, needed) }
                Entry(detection.box, detection.label, nowMs, match)
            }
            next += entry
            entry.match?.let { detection.copy(label = it.name, score = it.similarity) } ?: detection
        }
        cache = next
        return result
    }

    private companion object {
        const val SAME_BOX = 0.7f
        const val REUSE_MS = 1_000L
        const val HOLD_MARGIN = 0.05f
    }
}
