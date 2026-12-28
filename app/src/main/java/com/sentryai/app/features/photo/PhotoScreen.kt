package com.sentryai.app.features.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sentryai.app.core.ui.ScreenColumn
import com.sentryai.app.data.detection.MediaPipeDetector
import com.sentryai.app.data.detection.MediaPipeEmbedder
import com.sentryai.app.domain.events.ZonePreset
import com.sentryai.app.domain.settings.SettingsRepository
import com.sentryai.app.domain.teach.Relabeler
import com.sentryai.app.domain.teach.TaughtRepository
import com.sentryai.app.domain.tracking.TrackedObject
import com.sentryai.app.features.scanner.DetectionOverlay
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PhotoState(
    val busy: Boolean = false,
    val image: Bitmap? = null,
    val objects: List<TrackedObject> = emptyList(),
    val error: String? = null,
)

@HiltViewModel
class PhotoViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val detector: MediaPipeDetector,
    private val embedder: MediaPipeEmbedder,
    private val taught: TaughtRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(PhotoState())
    val state: StateFlow<PhotoState> = _state.asStateFlow()

    fun open(uri: Uri) {
        if (_state.value.busy) return
        _state.value = PhotoState(busy = true)
        viewModelScope.launch {
            _state.value = try {
                analyze(uri)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                PhotoState(error = "That picture could not be read.")
            } catch (e: OutOfMemoryError) {
                PhotoState(error = "That picture is too large for this phone.")
            }
        }
    }

    private suspend fun analyze(uri: Uri): PhotoState {
        val current = settings.settings.first()
        val samples = taught.samples.first()
        return withContext(Dispatchers.Default) {
            val image = load(uri)
            try {
                val found = Relabeler()
                    .apply(detector.detect(image, current.accurateModel), samples, current.matchThreshold, 0) {
                        embedder.embed(image, it.box)
                    }
                    .filter { it.score >= current.confidenceThreshold }
                PhotoState(
                    image = image,
                    objects = found.mapIndexed { i, it -> TrackedObject(i + 1, it.label, it.score, it.box) },
                )
            } finally {
                // Created and released for each photo, so nothing stays in memory.
                detector.close()
                embedder.close()
            }
        }
    }

    private fun load(uri: Uri): Bitmap {
        val decoded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, info, _ ->
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = maxOf(info.size.width, info.size.height)
                d.setTargetSampleSize((longest / MAX_SIDE).coerceAtLeast(1))
            }
        } else {
            context.contentResolver.openInputStream(uri).use { stream ->
                val options = BitmapFactory.Options().apply { inSampleSize = 4 }
                requireNotNull(BitmapFactory.decodeStream(stream, null, options))
            }
        }
        return decoded.copy(Bitmap.Config.ARGB_8888, false)
    }

    private companion object {
        const val MAX_SIDE = 1280
    }
}

@Composable
fun PhotoRoute(viewModel: PhotoViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.open(uri)
    }

    ScreenColumn {
        Text("Check a photo", style = MaterialTheme.typography.headlineSmall)
        Text("The picture stays on your phone.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(
            enabled = !state.busy,
            onClick = {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
        ) { Text(if (state.busy) "Looking..." else "Choose a photo") }
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        state.image?.let { image ->
            Box(Modifier.fillMaxWidth().aspectRatio(image.width.toFloat() / image.height)) {
                Image(image.asImageBitmap(), contentDescription = "Chosen photo", Modifier.fillMaxSize())
                DetectionOverlay(
                    objects = state.objects,
                    zone = ZonePreset.OFF,
                    imageWidth = image.width,
                    imageHeight = image.height,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Text(
                if (state.objects.isEmpty()) {
                    "I don't recognise anything in this one."
                } else {
                    "Found: " + state.objects.joinToString(", ") { it.label }
                },
            )
        }
    }
}
