package com.sentryai.app.domain.settings

import com.sentryai.app.domain.events.ZonePreset

/** How quickly scene changes are reported. */
enum class Sensitivity { LOW, MEDIUM, HIGH }

data class AppSettings(
    val sensitivity: Sensitivity = Sensitivity.MEDIUM,
    /** Minimum score for a detection to be shown. */
    val confidenceThreshold: Float = DEFAULT_CONFIDENCE,
    val showPerformanceStats: Boolean = true,
    val zone: ZonePreset = ZonePreset.OFF,
    val alertsEnabled: Boolean = false,
    val alertLabels: Set<String> = setOf("person"),
    val zoneAlerts: Boolean = true,
    val itemAlerts: Boolean = true,
    val spokenAlerts: Boolean = false,
    val nightOnly: Boolean = false,
    val batterySaver: Boolean = false,
    /** The larger detection model: finds more, runs slower. */
    val accurateModel: Boolean = false,
    /** Alerts still work, but no events are saved. */
    val privateMode: Boolean = false,
    /** Object types the camera should ignore. */
    val hiddenLabels: Set<String> = emptySet(),
    val cooldownSeconds: Int = 30,
    val snoozeUntilMs: Long = 0,
    val lightTheme: Boolean = false,
    val highContrast: Boolean = false,
    val largeText: Boolean = false,
    val accent: Int = 0,
    /** Say each new object aloud. */
    val announce: Boolean = false,
    /** Vibrate when an object is in the middle of the view. */
    val haptics: Boolean = false,
    val welcomed: Boolean = false,
    /** Events older than this are deleted. 0 keeps everything. */
    val retentionDays: Int = 0,
    /** How alike an object must look to a taught one to take its name. */
    val matchThreshold: Float = 0.70f,
) {
    companion object {
        const val MIN_CONFIDENCE = 0.25f
        const val MAX_CONFIDENCE = 0.90f
        const val DEFAULT_CONFIDENCE = 0.60f

        fun clampConfidence(value: Float): Float =
            if (value.isNaN()) DEFAULT_CONFIDENCE else value.coerceIn(MIN_CONFIDENCE, MAX_CONFIDENCE)

        fun zoneFrom(name: String?): ZonePreset =
            ZonePreset.entries.firstOrNull { it.name == name } ?: ZonePreset.OFF

        fun sensitivityFrom(name: String?): Sensitivity =
            Sensitivity.entries.firstOrNull { it.name == name } ?: Sensitivity.MEDIUM
    }
}
