package com.sentryai.app.domain.settings

import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setSensitivity(value: Sensitivity)
    suspend fun setConfidenceThreshold(value: Float)
    suspend fun setShowPerformanceStats(value: Boolean)
    suspend fun reset()
}
