package com.sentryai.app.domain.scene

/** Names the most common colour among ARGB pixels. Lighting changes what the camera sees. */
object ColorNamer {
    fun name(pixels: IntArray): String? =
        pixels.map(::nameOf).groupingBy { it }.eachCount().maxByOrNull { it.value }?.key

    private fun nameOf(argb: Int): String {
        val r = (argb shr 16 and 0xFF) / 255f
        val g = (argb shr 8 and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val max = maxOf(r, g, b)
        val delta = max - minOf(r, g, b)
        val saturation = if (max == 0f) 0f else delta / max
        if (max < 0.2f) return "black"
        if (saturation < 0.18f) return if (max > 0.75f) "white" else "gray"
        val hue = 60f * when (max) {
            r -> ((g - b) / delta).mod(6f)
            g -> (b - r) / delta + 2f
            else -> (r - g) / delta + 4f
        }
        return when {
            hue < 15f || hue >= 345f -> "red"
            hue < 45f -> if (max < 0.6f) "brown" else "orange"
            hue < 70f -> "yellow"
            hue < 170f -> "green"
            hue < 260f -> "blue"
            hue < 300f -> "purple"
            else -> "pink"
        }
    }
}
