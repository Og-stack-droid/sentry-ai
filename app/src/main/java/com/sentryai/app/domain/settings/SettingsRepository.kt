package com.sentryai.app.domain.settings

import com.sentryai.app.domain.events.ZonePreset
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setSensitivity(value: Sensitivity)
    suspend fun setConfidenceThreshold(value: Float)
    suspend fun setShowPerformanceStats(value: Boolean)
    suspend fun setZone(value: ZonePreset)
    suspend fun setAlertsEnabled(value: Boolean)
    suspend fun setAlertLabel(label: String, enabled: Boolean)
    suspend fun setZoneAlerts(value: Boolean)
    suspend fun setMatchThreshold(value: Float)
    suspend fun setOption(option: Option, value: Boolean)
    suspend fun setHidden(label: String, hidden: Boolean)
    suspend fun setCooldown(seconds: Int)
    suspend fun setSnoozeUntil(timeMs: Long)
    suspend fun setAccent(index: Int)
    suspend fun setRetentionDays(days: Int)
    suspend fun reset()
}

enum class Option { ITEM_ALERTS, SPOKEN_ALERTS, NIGHT_ONLY, BATTERY_SAVER, ACCURATE_MODEL, PRIVATE_MODE, LIGHT_THEME, HIGH_CONTRAST, LARGE_TEXT, ANNOUNCE, HAPTICS, WELCOMED }
