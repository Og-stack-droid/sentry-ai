package com.sentryai.app.features.scanner

import com.sentryai.app.domain.scene.MotionNotes
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.camera.core.Preview
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sentryai.app.data.camera.CameraXController
import com.sentryai.app.data.camera.FrameInfo
import com.sentryai.app.data.detection.MediaPipeDetector
import com.sentryai.app.data.detection.MediaPipeEmbedder
import com.sentryai.app.domain.camera.FrameRateMeter
import com.sentryai.app.domain.detection.BoundingBox
import com.sentryai.app.domain.events.ZonePreset
import com.sentryai.app.domain.scene.ColorNamer
import com.sentryai.app.domain.scene.MotionGate
import com.sentryai.app.domain.history.SessionRecorder
import com.sentryai.app.domain.scene.LiveSceneStore
import com.sentryai.app.domain.scene.ScenePipeline
import com.sentryai.app.domain.settings.AppSettings
import com.sentryai.app.domain.settings.SettingsRepository
import com.sentryai.app.domain.teach.Relabeler
import com.sentryai.app.domain.teach.TaughtRepository
import com.sentryai.app.domain.teach.TaughtSample
import com.sentryai.app.domain.teach.cleanName
import com.sentryai.app.domain.detection.Detection
import com.sentryai.app.domain.tracking.TrackedObject
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ScannerState(
    val preferFront: Boolean = false,
    val canSwitch: Boolean = false,
    val paused: Boolean = false,
    val objects: List<TrackedObject> = emptyList(),
    val imageWidth: Int = 3,
    val imageHeight: Int = 4,
    val fps: Float? = null,
    val inferenceMs: Long? = null,
    val zone: ZonePreset = ZonePreset.OFF,
    val showStats: Boolean = false,
    val error: String? = null,
    val teachMessage: String? = null,
    val hasTorch: Boolean = false,
    val torchOn: Boolean = false,
    val zoom: Float = 0f,
    val lowLight: Boolean = false,
    val haptics: Boolean = false,
    /** Bumped by Retry so the screen binds the camera again. */
    val attempt: Int = 0,
)

@HiltViewModel
class ScannerViewModel @Inject constructor(
    private val camera: CameraXController,
    private val detector: MediaPipeDetector,
    private val store: LiveSceneStore,
    private val recorder: SessionRecorder,
    private val embedder: MediaPipeEmbedder,
    private val taughtRepository: TaughtRepository,
    repository: SettingsRepository,
) : ViewModel() {
    private val meter = FrameRateMeter()
    private val pipeline = ScenePipeline()
    private val _state = MutableStateFlow(ScannerState())
    val state: StateFlow<ScannerState> = _state.asStateFlow()

    @Volatile
    private var settings = AppSettings()

    @Volatile
    private var samples = emptyList<TaughtSample>()

    @Volatile
    private var pendingTeach: Pair<TrackedObject, String>? = null

    private val relabeler = Relabeler()
    private val motion = MotionGate()
    private var still = false
    private val notes = MotionNotes()

    // Only touched on the analysis thread.
    private var lastProcessedNanos = 0L

    init {
        viewModelScope.launch { taughtRepository.samples.collect { samples = it } }
        viewModelScope.launch {
            repository.settings.collect { value ->
                settings = value
                _state.update { it.copy(zone = value.zone, showStats = value.showPerformanceStats, haptics = value.haptics) }
            }
        }
    }

    suspend fun startCamera(owner: LifecycleOwner, surfaceProvider: Preview.SurfaceProvider) {
        try {
            stopAnalysis()
            val bound = camera.bind(owner, surfaceProvider, _state.value.preferFront)
            _state.update {
                it.copy(
                    preferFront = bound.usingFront, canSwitch = bound.canSwitch,
                    hasTorch = bound.hasTorch, torchOn = false, zoom = 0f, error = null,
                )
            }
            startAnalysis()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(error = e.message ?: "The camera could not be started.") }
        }
    }

    fun stopCamera() {
        stopAnalysis()
        camera.unbind()
    }

    /** Saves a view of [target] under [name] from the next camera frame. */
    fun teach(target: TrackedObject, name: String) {
        val clean = cleanName(name)
        if (clean.isEmpty() || clean == "person") return
        pendingTeach = target to clean
    }

    private fun savePendingView(bitmap: Bitmap, detections: List<Detection>) {
        val (target, name) = pendingTeach ?: return
        pendingTeach = null
        val now = detections
            .filter { it.label != "person" }
            .maxByOrNull { it.box.iou(target.box) }
            ?.takeIf { it.box.iou(target.box) >= 0.3f }
        val vector = now?.let { embedder.embed(bitmap, it.box) }
        if (vector == null) {
            _state.update { it.copy(teachMessage = "Not saved: the object moved or is too small. Try again.") }
            return
        }
        viewModelScope.launch {
            taughtRepository.add(name, vector)
            _state.update {
                it.copy(teachMessage = "Saved a view of $name. Teach 3 to 5 angles for better matching.")
            }
        }
    }

    fun toggleTorch() {
        val on = !_state.value.torchOn
        camera.setTorch(on)
        _state.update { it.copy(torchOn = on) }
    }

    fun setZoom(value: Float) {
        camera.setZoom(value)
        _state.update { it.copy(zoom = value) }
    }

    fun pinch(factor: Float) = setZoom((_state.value.zoom + (factor - 1f) * 0.5f).coerceIn(0f, 1f))

    fun togglePause() {
        val pause = !_state.value.paused
        _state.update { it.copy(paused = pause) }
        if (pause) stopAnalysis() else startAnalysis()
    }

    fun switchCamera() = _state.update { it.copy(preferFront = !it.preferFront) }

    fun retry() {
        _state.update { it.copy(error = null, paused = false, attempt = it.attempt + 1) }
    }

    private fun startAnalysis() {
        if (_state.value.paused) return
        camera.setFrameListener(::wantsFrame, ::onFrame)
    }

    private fun stopAnalysis() {
        pendingTeach = null
        camera.setFrameListener(::wantsFrame, null)
        // Queued behind any frame in progress, so nothing stale survives the reset.
        camera.runOnAnalysisThread {
            pipeline.reset()
            motion.reset()
            notes.reset()
            still = false
            recorder.stop(System.currentTimeMillis())
            meter.reset()
            lastProcessedNanos = 0L
            _state.update { it.copy(objects = emptyList(), fps = null, inferenceMs = null) }
        }
    }

    private fun wantsFrame(timestampNanos: Long): Boolean =
        timestampNanos - lastProcessedNanos >=
            if (still && settings.batterySaver) STILL_INTERVAL_NANOS else MIN_FRAME_INTERVAL_NANOS

    // Runs on the analysis thread.
    private fun onFrame(bitmap: Bitmap, frame: FrameInfo) {
        lastProcessedNanos = frame.timestampNanos
        try {
            val started = SystemClock.elapsedRealtime()
            val detections = recognise(bitmap, started)
            val finished = SystemClock.elapsedRealtime()
            if (_state.value.paused) return

            val objects = track(bitmap, detections, finished)
            val dark = isDark(bitmap)
            val fps = meter.onFrame(frame.timestampNanos)
            _state.update {
                it.copy(
                    objects = objects,
                    lowLight = dark,
                    imageWidth = frame.width,
                    imageHeight = frame.height,
                    inferenceMs = finished - started,
                    fps = fps ?: it.fps,
                )
            }
        } catch (e: Exception) {
            fail("Object detection failed: ${e.message}")
        } catch (e: UnsatisfiedLinkError) {
            fail("Object detection is not supported on this device.")
        } catch (e: OutOfMemoryError) {
            fail("The device ran out of memory. Close other apps and retry.")
        }
    }

    /** Runs the detector, saves a view if one was asked for, and applies taught names. */
    private fun recognise(bitmap: Bitmap, nowMs: Long): List<Detection> {
        val found = detector.detect(bitmap, settings.accurateModel)
        savePendingView(bitmap, found)
        return relabeler.apply(found, samples, settings.matchThreshold, nowMs) {
            embedder.embed(bitmap, it.box)
        }
    }

    /** Follows objects between frames, then shares and records what changed. */
    private fun track(bitmap: Bitmap, detections: List<Detection>, elapsedMs: Long): List<TrackedObject> {
        val now = System.currentTimeMillis()
        val update = pipeline.process(detections, settings, elapsedMs, now)
        still = motion.isStill(update.objects.map { it.box }, elapsedMs)
        val coloured = update.copy(
            objects = update.objects.map { it.copy(color = colorOf(bitmap, it.box)) },
        )
        store.publish(coloured, now)
        recorder.record(coloured, settings, now)
        val byId = notes.update(coloured.objects, elapsedMs)
        return coloured.objects.map { it.copy(note = byId[it.id]) }
    }

    /** Samples a grid from the middle of the box, where the object most likely is. */
    private fun colorOf(bitmap: Bitmap, box: BoundingBox): String? {
        val pixels = IntArray(GRID * GRID) { i ->
            val x = box.left + (box.right - box.left) * (0.25f + 0.5f * (i % GRID) / (GRID - 1))
            val y = box.top + (box.bottom - box.top) * (0.25f + 0.5f * (i / GRID) / (GRID - 1))
            bitmap.getPixel(
                (x * bitmap.width).toInt().coerceIn(0, bitmap.width - 1),
                (y * bitmap.height).toInt().coerceIn(0, bitmap.height - 1),
            )
        }
        return ColorNamer.name(pixels)
    }

    /** Average brightness of a coarse grid over the whole frame. */
    private fun isDark(bitmap: Bitmap): Boolean {
        var total = 0
        for (i in 0 until GRID * GRID) {
            val pixel = bitmap.getPixel(
                (i % GRID) * (bitmap.width - 1) / (GRID - 1),
                (i / GRID) * (bitmap.height - 1) / (GRID - 1),
            )
            total += ((pixel shr 16 and 0xFF) + (pixel shr 8 and 0xFF) + (pixel and 0xFF)) / 3
        }
        return total / (GRID * GRID) < 45
    }

    private fun fail(message: String) {
        camera.setFrameListener(::wantsFrame, null)
        _state.update { it.copy(error = message, paused = true, objects = emptyList()) }
    }

    override fun onCleared() {
        camera.setFrameListener(::wantsFrame, null)
        camera.runOnAnalysisThread {
            detector.close()
            embedder.close()
        }
        camera.shutdown()
    }

    private companion object {
        /** At most 10 analyses a second, to save battery and heat. */
        const val MIN_FRAME_INTERVAL_NANOS = 100_000_000L
        /** Battery saver, when nothing moves. */
        const val STILL_INTERVAL_NANOS = 500_000_000L
        const val GRID = 8
    }
}
