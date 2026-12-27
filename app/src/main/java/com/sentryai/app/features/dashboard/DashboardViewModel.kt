package com.sentryai.app.features.dashboard

import androidx.lifecycle.ViewModel
import com.sentryai.app.domain.scene.LiveScene
import com.sentryai.app.domain.scene.LiveSceneStore
import com.sentryai.app.domain.system.GetSystemStatusUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@HiltViewModel
class DashboardViewModel @Inject constructor(
    getSystemStatus: GetSystemStatusUseCase,
    store: LiveSceneStore,
) : ViewModel() {
    val scene: StateFlow<LiveScene> = store.scene
    private val _status = MutableStateFlow(getSystemStatus())
    val status: StateFlow<com.sentryai.app.domain.system.SystemStatus> = _status.asStateFlow()
}
