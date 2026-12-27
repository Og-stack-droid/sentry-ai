package com.sentryai.app.features.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sentryai.app.domain.history.HistoryRepository
import com.sentryai.app.domain.history.StoredEvent
import com.sentryai.app.domain.system.GetSystemStatusUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@HiltViewModel
class DashboardViewModel @Inject constructor(
    getSystemStatus: GetSystemStatusUseCase,
    history: HistoryRepository,
) : ViewModel() {
    val total: StateFlow<Int> = history.totalDetections
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
    val recent: StateFlow<List<StoredEvent>> = history.events
        .map { it.take(3) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val _status = MutableStateFlow(getSystemStatus())
    val status: StateFlow<com.sentryai.app.domain.system.SystemStatus> = _status.asStateFlow()
}
