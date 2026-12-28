package com.sentryai.app.domain.scene

import com.sentryai.app.domain.detection.BoundingBox
import com.sentryai.app.domain.events.EventType
import com.sentryai.app.domain.history.StoredEvent
import com.sentryai.app.domain.history.highlightsFrom
import com.sentryai.app.domain.tracking.TrackedObject
import org.junit.Assert.assertEquals
import org.junit.Test

class MotionNotesTest {
    private fun at(x: Float) = listOf(TrackedObject(1, "cat", 0.9f, BoundingBox(x, 0f, x + 0.2f, 0.2f)))

    @Test
    fun notesTimeAndDirection() {
        val notes = MotionNotes()
        assertEquals("0s", notes.update(at(0.1f), 0)[1])
        assertEquals("1s, moving right", notes.update(at(0.3f), 1_000)[1])
        assertEquals("2s", notes.update(at(0.3f), 2_000)[1])
    }

    @Test
    fun comparesWeeks() {
        fun event(time: Long, type: EventType) = StoredEvent(time, 1, 1, type, "bag", "", time, false)
        val result = highlightsFrom(
            listOf(event(50, EventType.ENTERED), event(150, EventType.ENTERED), event(160, EventType.MISSING)),
            100,
            0,
        )
        assertEquals(1, result.thisWeek)
        assertEquals(1, result.lastWeek)
        assertEquals(listOf("bag" to 1), result.missing)
    }
}
