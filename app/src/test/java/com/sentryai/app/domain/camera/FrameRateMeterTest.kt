package com.sentryai.app.domain.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FrameRateMeterTest {
    private val second = 1_000_000_000L

    @Test
    fun reportsFramesPerSecondOncePerWindow() {
        val meter = FrameRateMeter()
        val readings = (0..10).map { meter.onFrame(it * second / 10) }
        assertEquals(10f, readings.last()!!, 0.01f)
        assertEquals(10, readings.count { it == null })
    }

    @Test
    fun resetStartsANewWindow() {
        val meter = FrameRateMeter()
        meter.onFrame(0)
        meter.reset()
        assertNull(meter.onFrame(5 * second))
    }

    @Test
    fun earlierTimestampRestartsTheWindow() {
        val meter = FrameRateMeter()
        meter.onFrame(5 * second)
        assertNull(meter.onFrame(0))
        assertEquals(1f, meter.onFrame(second)!!, 0.01f)
    }
}
