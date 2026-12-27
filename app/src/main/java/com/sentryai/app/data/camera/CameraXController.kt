package com.sentryai.app.data.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Size
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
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
    val usingFront: Boolean,
)

data class BoundCamera(val usingFront: Boolean, val canSwitch: Boolean, val hasTorch: Boolean)

/** Owns the CameraX use cases. Frames are processed locally and never stored. */
class CameraXController @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val analysisExecutor = Executors.newSingleThreadExecutor()
    private var provider: ProcessCameraProvider? = null
    private var analysis: ImageAnalysis? = null
    private var usingFront = false
    private var camera: Camera? = null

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

        // Preview and analysis are both 4:3, so boxes line up with the picture.
        val preview = Preview.Builder()
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .build(),
            )
            .build()
            .also { it.setSurfaceProvider(surfaceProvider) }

        // A small analysis size and keep-only-latest means frames never queue up.
        val imageAnalysis = ImageAnalysis.Builder()
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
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
        val bound = cameraProvider.bindToLifecycle(
            owner,
            if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA,
            preview,
            imageAnalysis,
        )
        analysis = imageAnalysis
        usingFront = useFront
        camera = bound
        return BoundCamera(
            usingFront = useFront,
            canSwitch = hasBack && hasFront,
            hasTorch = bound.cameraInfo.hasFlashUnit(),
        )
    }

    fun setTorch(on: Boolean) {
        camera?.cameraControl?.enableTorch(on)
    }

    /** 0 is no zoom, 1 is the most the camera allows. */
    fun setZoom(linear: Float) {
        camera?.cameraControl?.setLinearZoom(linear.coerceIn(0f, 1f))
    }

    /**
     * Pass null to pause analysis; the preview keeps running. [wants] is asked first,
     * so skipped frames cost no bitmap conversion. Both run on the analysis thread.
     */
    fun setFrameListener(
        wants: (timestampNanos: Long) -> Boolean,
        listener: ((Bitmap, FrameInfo) -> Unit)?,
    ) {
        val current = analysis ?: return
        if (listener == null) {
            current.clearAnalyzer()
            return
        }
        val front = usingFront
        current.setAnalyzer(analysisExecutor) { image ->
            try {
                val timestamp = image.imageInfo.timestamp
                if (wants(timestamp)) {
                    val rotation = image.imageInfo.rotationDegrees
                    val raw = image.toBitmap()
                    // Upright, and mirrored for the front camera to match the preview.
                    val matrix = Matrix().apply {
                        postRotate(rotation.toFloat())
                        if (front) postScale(-1f, 1f)
                    }
                    val upright = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
                    listener(
                        upright,
                        FrameInfo(timestamp, upright.width, upright.height, rotation, front),
                    )
                }
            } finally {
                // Without close() CameraX stops delivering frames.
                image.close()
            }
        }
    }

    /** Runs [block] after any frame that is being processed. */
    fun runOnAnalysisThread(block: () -> Unit) {
        if (!analysisExecutor.isShutdown) analysisExecutor.execute(block)
    }

    fun unbind() {
        analysis?.clearAnalyzer()
        analysis = null
        camera = null
        provider?.unbindAll()
    }

    fun shutdown() {
        unbind()
        analysisExecutor.shutdown()
    }
}
