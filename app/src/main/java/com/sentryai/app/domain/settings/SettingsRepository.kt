package com.sentryai.app.domain.settings

import com.sentryai.app.domain.events.ZonePreset
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setSensitivity(value: Sensitivity)
    suspend fun setConfidenceThreshold(value: Float)
    suspend fun setShowPerformanceStats(value: Boolean)
    suspend fun setZone(value: ZonePreset)
    suspend fun reset()
}
