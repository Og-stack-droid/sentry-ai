package com.sentryai.app.domain.history

import com.sentryai.app.domain.events.EventType

data class Insights(
    /** Objects that entered the view, one number per day, oldest first. */
    val perDay: List<Int>,
    /** Most frequent first. */
    val topObjects: List<Pair<String, Int>>,
    /** 24 numbers, midnight first. */
    val perHour: List<Int>,
)

/** [dayStarts] holds the midnight that begins each day, oldest first. */
fun insightsFrom(
    events: List<StoredEvent>,
    dayStarts: List<Long>,
    hourOf: (Long) -> Int = { 0 },
): Insights {
    val entered = events.filter {
        it.type == EventType.ENTERED && dayStarts.isNotEmpty() && it.timeMs >= dayStarts.first()
    }
    val perDay = IntArray(dayStarts.size)
    entered.forEach { event -> perDay[dayStarts.indexOfLast { event.timeMs >= it }]++ }
    val top = entered.mapNotNull { it.label }
        .groupingBy { it }.eachCount()
        .entries.sortedByDescending { it.value }
        .take(5)
        .map { it.key to it.value }
    val perHour = IntArray(24)
    entered.forEach { perHour[hourOf(it.timeMs)]++ }
    return Insights(perDay.toList(), top, perHour.toList())
}

data class Highlights(
    val thisWeek: Int,
    val lastWeek: Int,
    val alerts: Int,
    /** Most often missing first. */
    val missing: List<Pair<String, Int>>,
)

fun highlightsFrom(events: List<StoredEvent>, weekStart: Long, previousStart: Long): Highlights {
    val week = events.filter { it.timeMs >= weekStart }
    return Highlights(
        thisWeek = week.count { it.type == EventType.ENTERED },
        lastWeek = events.count {
            it.type == EventType.ENTERED && it.timeMs >= previousStart && it.timeMs < weekStart
        },
        alerts = week.count { it.notified },
        missing = week.filter { it.type == EventType.MISSING }
            .mapNotNull { it.label }
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }
            .map { it.key to it.value },
    )
}
