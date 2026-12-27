package com.sentryai.app.domain.scene

/**
 * Remembers what the camera saw in the last minute, so you can pan around a room and then
 * ask what is in it. For each type it keeps the most seen at once, which avoids counting
 * one chair again every time it comes back into view. Not thread safe.
 */
class RecentSightings(private val windowMs: Long = 60_000) {
    private val frames = ArrayDeque<Pair<Long, Map<String, Int>>>()

    fun add(labels: List<String>, nowMs: Long): Map<String, Int> {
        frames.addLast(nowMs to labels.groupingBy { it }.eachCount())
        while (frames.first().first < nowMs - windowMs) frames.removeFirst()
        val most = mutableMapOf<String, Int>()
        for ((_, counts) in frames) {
            for ((label, count) in counts) most[label] = maxOf(count, most[label] ?: 0)
        }
        return most
    }

    fun clear() = frames.clear()
}
