package com.sentryai.app.features.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sentryai.app.domain.events.ZonePreset
import com.sentryai.app.domain.settings.AppSettings
import com.sentryai.app.domain.settings.Sensitivity
import com.sentryai.app.domain.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun setSensitivity(value: Sensitivity) = viewModelScope.launch { repository.setSensitivity(value) }

    fun setConfidence(value: Float) = viewModelScope.launch { repository.setConfidenceThreshold(value) }

    fun setShowStats(value: Boolean) = viewModelScope.launch { repository.setShowPerformanceStats(value) }

    fun setZone(value: ZonePreset) = viewModelScope.launch { repository.setZone(value) }

    fun reset() = viewModelScope.launch { repository.reset() }
}
