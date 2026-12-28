package com.sentryai.app.features.settings

import com.sentryai.app.domain.teach.cleanName
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sentryai.app.domain.events.ZonePreset
import com.sentryai.app.domain.history.ConversationRepository
import com.sentryai.app.domain.history.SessionRecorder
import com.sentryai.app.domain.scene.LiveSceneStore
import com.sentryai.app.domain.settings.AppSettings
import com.sentryai.app.domain.settings.Option
import com.sentryai.app.domain.settings.Sensitivity
import com.sentryai.app.domain.settings.SettingsRepository
import com.sentryai.app.domain.teach.TaughtRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val conversation: ConversationRepository,
    private val recorder: SessionRecorder,
    private val store: LiveSceneStore,
    private val taughtRepository: TaughtRepository,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun setSensitivity(value: Sensitivity) = viewModelScope.launch { repository.setSensitivity(value) }

    fun setConfidence(value: Float) = viewModelScope.launch { repository.setConfidenceThreshold(value) }

    fun setShowStats(value: Boolean) = viewModelScope.launch { repository.setShowPerformanceStats(value) }

    fun setZone(value: ZonePreset) = viewModelScope.launch { repository.setZone(value) }

    /** Name to number of saved views. */
    val taught: StateFlow<Map<String, Int>> = taughtRepository.samples
        .map { list -> list.groupingBy { it.name }.eachCount() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    fun forget(name: String) = viewModelScope.launch { taughtRepository.forget(name) }

    fun setMatchThreshold(value: Float) =
        viewModelScope.launch { repository.setMatchThreshold(value) }

    fun setOption(option: Option, value: Boolean) =
        viewModelScope.launch { repository.setOption(option, value) }

    fun setHidden(label: String, hidden: Boolean) =
        viewModelScope.launch { repository.setHidden(label, hidden) }

    fun setCooldown(seconds: Int) = viewModelScope.launch { repository.setCooldown(seconds) }

    fun snooze(minutes: Int) = viewModelScope.launch {
        val until = if (minutes == 0) 0 else System.currentTimeMillis() + minutes * 60_000L
        repository.setSnoozeUntil(until)
    }

    fun setAccent(index: Int) = viewModelScope.launch { repository.setAccent(index) }

    fun setRetention(days: Int) = viewModelScope.launch { repository.setRetentionDays(days) }

    fun rename(name: String, newName: String) {
        val clean = cleanName(newName)
        if (clean.isEmpty() || clean == "person") return
        viewModelScope.launch { taughtRepository.rename(name, clean) }
    }

    fun setAlerts(value: Boolean) = viewModelScope.launch { repository.setAlertsEnabled(value) }

    fun setAlertLabel(label: String, on: Boolean) =
        viewModelScope.launch { repository.setAlertLabel(label, on) }

    fun setZoneAlerts(value: Boolean) = viewModelScope.launch { repository.setZoneAlerts(value) }

    fun clearData() {
        recorder.clearHistory()
        store.clear()
        viewModelScope.launch { conversation.clear() }
    }

    fun reset() = viewModelScope.launch { repository.reset() }
}
