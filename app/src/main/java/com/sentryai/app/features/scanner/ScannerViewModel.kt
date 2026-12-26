package com.sentryai.app.features.scanner

import androidx.camera.core.Preview
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sentryai.app.data.camera.CameraXController
import com.sentryai.app.data.camera.FrameInfo
import com.sentryai.app.domain.camera.FrameRateMeter
import com.sentryai.app.domain.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class ScannerState(
    val preferFront: Boolean = false,
    val canSwitch: Boolean = false,
    val paused: Boolean = false,
    val fps: Float? = null,
    val frameSize: String? = null,
    val error: String? = null,
    /** Bumped by Retry so the screen binds the camera again. */
    val attempt: Int = 0,
)

@HiltViewModel
class ScannerViewModel @Inject constructor(
    private val camera: CameraXController,
    settings: SettingsRepository,
) : ViewModel() {
    private val meter = FrameRateMeter()
    private val _state = MutableStateFlow(ScannerState())
    val state: StateFlow<ScannerState> = _state.asStateFlow()

    val showStats: StateFlow<Boolean> = settings.settings
        .map { it.showPerformanceStats }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    suspend fun startCamera(owner: LifecycleOwner, surfaceProvider: Preview.SurfaceProvider) {
        try {
            val bound = camera.bind(owner, surfaceProvider, _state.value.preferFront)
            _state.update {
                it.copy(preferFront = bound.usingFront, canSwitch = bound.canSwitch, error = null)
            }
            applyAnalysis()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(error = e.message ?: "The camera could not be started.") }
        }
    }

    fun stopCamera() {
        camera.unbind()
        _state.update { it.copy(fps = null, frameSize = null) }
    }

    fun togglePause() {
        _state.update { it.copy(paused = !it.paused, fps = null) }
        applyAnalysis()
    }

    fun switchCamera() = _state.update { it.copy(preferFront = !it.preferFront) }

    fun retry() = _state.update { it.copy(error = null, attempt = it.attempt + 1) }

    private fun applyAnalysis() {
        camera.setFrameListener(null)
        meter.reset()
        if (!_state.value.paused) camera.setFrameListener(::onFrame)
    }

    // Runs on the analysis thread.
    private fun onFrame(frame: FrameInfo) {
        val fps = meter.onFrame(frame.timestampNanos) ?: return
        _state.update {
            if (it.paused) {
                it
            } else {
                val upright = frame.rotationDegrees % 180 == 0
                val width = if (upright) frame.width else frame.height
                val height = if (upright) frame.height else frame.width
                it.copy(fps = fps, frameSize = "$width x $height")
            }
        }
    }

    override fun onCleared() = camera.shutdown()
}
