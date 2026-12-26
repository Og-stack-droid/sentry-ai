package com.sentryai.app.domain.camera

/**
 * Measures the real frame rate from frame timestamps.
 * Returns a value about once per window, and null in between. Not thread safe.
 */
class FrameRateMeter(private val windowNanos: Long = 1_000_000_000L) {
    private var windowStart: Long? = null
    private var frames = 0

    fun onFrame(timestampNanos: Long): Float? {
        val start = windowStart
        if (start == null || timestampNanos < start) {
            windowStart = timestampNanos
            frames = 0
            return null
        }
        frames++
        val elapsed = timestampNanos - start
        if (elapsed < windowNanos) return null

        val fps = frames * 1_000_000_000f / elapsed
        windowStart = timestampNanos
        frames = 0
        return fps
    }

    fun reset() {
        windowStart = null
        frames = 0
    }
}
