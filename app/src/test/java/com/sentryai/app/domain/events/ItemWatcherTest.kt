package com.sentryai.app.domain.events

import com.sentryai.app.domain.history.StoredEvent
import com.sentryai.app.domain.history.toCsv
import com.sentryai.app.domain.scene.ColorNamer
import com.sentryai.app.domain.scene.MotionGate
import com.sentryai.app.domain.detection.BoundingBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemWatcherTest {
    @Test
    fun reportsAnItemLeftBehindOnceThenMissing() {
        val watcher = ItemWatcher()
        fun at(ms: Long, vararg labels: String) = watcher.update(labels.toSet(), ms, ms).map { it.type }
        assertTrue(at(0, "person", "laptop").isEmpty())
        assertTrue(at(1_000, "laptop").isEmpty())
        assertEquals(listOf(EventType.LEFT_BEHIND), at(11_000, "laptop"))
        assertTrue(at(12_000, "laptop").isEmpty())
        assertEquals(listOf(EventType.MISSING), at(18_000))
    }

    @Test
    fun ignoresAnItemSeenOnlyBriefly() {
        val watcher = ItemWatcher()
        watcher.update(setOf("backpack"), 0, 0)
        assertTrue(watcher.update(emptySet(), 6_000, 0).isEmpty())
    }

    @Test
    fun namesColours() {
        assertEquals("red", ColorNamer.name(intArrayOf(0xFFCC1111.toInt())))
        assertEquals("blue", ColorNamer.name(intArrayOf(0xFF1133CC.toInt())))
        assertEquals("white", ColorNamer.name(intArrayOf(0xFFF5F5F5.toInt())))
        assertEquals("black", ColorNamer.name(intArrayOf(0xFF101010.toInt())))
    }

    @Test
    fun sceneBecomesStillAndWakesOnMovement() {
        val gate = MotionGate()
        val box = listOf(BoundingBox(0f, 0f, 0.5f, 0.5f))
        assertEquals(false, gate.isStill(box, 0))
        assertEquals(true, gate.isStill(box, 10_000))
        assertEquals(false, gate.isStill(listOf(BoundingBox(0.4f, 0f, 0.9f, 0.5f)), 10_100))
    }

    @Test
    fun csvEscapesQuotesAndFormulas() {
        val event = StoredEvent(1, 2, 3, EventType.ENTERED, "cup", "=a \"b\"", 0, false)
        val row = toCsv(listOf(event)) { "t" }.lines()[1]
        assertEquals("\"t\",\"ENTERED\",\"cup\",\"'=a \"\"b\"\"\",\"2\"", row)
    }
}
