package com.sentryai.app.data.camera

import android.content.Context
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.lifecycle.LifecycleOwner
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.Executors
import javax.inject.Inject

data class FrameInfo(
    val timestampNanos: Long,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int,
)

data class BoundCamera(val usingFront: Boolean, val canSwitch: Boolean)

/** Owns the CameraX use cases. Frames are processed locally and never stored. */
class CameraXController @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val analysisExecutor = Executors.newSingleThreadExecutor()
    private var provider: ProcessCameraProvider? = null
    private var analysis: ImageAnalysis? = null

    /** Call on the main thread. Throws if no camera can be opened. */
    suspend fun bind(
        owner: LifecycleOwner,
        surfaceProvider: Preview.SurfaceProvider,
        preferFront: Boolean,
    ): BoundCamera {
        val cameraProvider = ProcessCameraProvider.awaitInstance(context)
        provider = cameraProvider

        val hasBack = cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
        val hasFront = cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
        check(hasBack || hasFront) { "This device has no usable camera." }
        val useFront = hasFront && (preferFront || !hasBack)

        val preview = Preview.Builder().build().also { it.setSurfaceProvider(surfaceProvider) }

        // A small analysis size and keep-only-latest means frames never queue up.
        val imageAnalysis = ImageAnalysis.Builder()
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(640, 480),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                        ),
                    )
                    .build(),
            )
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()

        cameraProvider.unbindAll()
        cameraProvider.bindToLifecycle(
            owner,
            if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA,
            preview,
            imageAnalysis,
        )
        analysis = imageAnalysis
        return BoundCamera(usingFront = useFront, canSwitch = hasBack && hasFront)
    }

    /** Pass null to pause analysis. The preview keeps running. */
    fun setFrameListener(listener: ((FrameInfo) -> Unit)?) {
        val current = analysis ?: return
        if (listener == null) {
            current.clearAnalyzer()
            return
        }
        current.setAnalyzer(analysisExecutor) { image ->
            try {
                listener(
                    FrameInfo(
                        timestampNanos = image.imageInfo.timestamp,
                        width = image.width,
                        height = image.height,
                        rotationDegrees = image.imageInfo.rotationDegrees,
                    ),
                )
            } finally {
                // Without close() CameraX stops delivering frames.
                image.close()
            }
        }
    }

    fun unbind() {
        analysis?.clearAnalyzer()
        analysis = null
        provider?.unbindAll()
    }

    fun shutdown() {
        unbind()
        analysisExecutor.shutdown()
    }
}
