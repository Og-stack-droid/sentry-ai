package com.sentryai.app.domain.settings

/** How quickly scene changes are reported. Used from Phase 5. */
enum class Sensitivity { LOW, MEDIUM, HIGH }

data class AppSettings(
    val sensitivity: Sensitivity = Sensitivity.MEDIUM,
    /** Minimum score for a detection to be shown. Used from Phase 4. */
    val confidenceThreshold: Float = DEFAULT_CONFIDENCE,
    val showPerformanceStats: Boolean = true,
) {
    companion object {
        const val MIN_CONFIDENCE = 0.25f
        const val MAX_CONFIDENCE = 0.90f
        const val DEFAULT_CONFIDENCE = 0.50f

        fun clampConfidence(value: Float): Float =
            if (value.isNaN()) DEFAULT_CONFIDENCE else value.coerceIn(MIN_CONFIDENCE, MAX_CONFIDENCE)

        fun sensitivityFrom(name: String?): Sensitivity =
            Sensitivity.entries.firstOrNull { it.name == name } ?: Sensitivity.MEDIUM
    }
}
