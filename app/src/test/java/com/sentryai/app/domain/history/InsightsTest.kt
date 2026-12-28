package com.sentryai.app.domain.history

import com.sentryai.app.domain.events.EventType
import org.junit.Assert.assertEquals
import org.junit.Test

class InsightsTest {
    private fun entered(label: String, time: Long) =
        StoredEvent(time, 1, 1, EventType.ENTERED, label, "", time, false)

    @Test
    fun countsByDayAndObject() {
        val result = insightsFrom(
            listOf(entered("cat", 5), entered("cup", 110), entered("cup", 150), entered("dog", 250)),
            listOf(100L, 200L),
        )
        assertEquals(listOf(2, 1), result.perDay)
        assertEquals(listOf("cup" to 2, "dog" to 1), result.topObjects)
    }
}
