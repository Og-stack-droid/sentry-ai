package com.sentryai.app.data.detection

import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.objectdetector.ObjectDetector
import com.sentryai.app.domain.detection.BoundingBox
import com.sentryai.app.domain.detection.Detection
import com.sentryai.app.domain.settings.AppSettings
import com.sentryai.app.domain.system.ACCURATE_MODEL_ASSET
import com.sentryai.app.domain.system.DETECTION_MODEL_ASSET
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * EfficientDet-Lite0, or Lite2 in accurate mode, on the CPU. Call [detect] and [close] from the same thread.
 */
class MediaPipeDetector @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private var detector: ObjectDetector? = null
    private var loadedModel = ""

    private fun create(model: String): ObjectDetector {
        val options = ObjectDetector.ObjectDetectorOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath(model).build())
            // Lowest user setting; the chosen threshold is applied afterwards.
            .setScoreThreshold(AppSettings.MIN_CONFIDENCE)
            .setMaxResults(MAX_RESULTS)
            .setRunningMode(RunningMode.IMAGE)
            .build()
        return ObjectDetector.createFromOptions(context, options)
    }

    fun detect(bitmap: Bitmap, accurate: Boolean): List<Detection> {
        val model = if (accurate) ACCURATE_MODEL_ASSET else DETECTION_MODEL_ASSET
        if (model != loadedModel) close()
        val active = detector ?: create(model).also {
            detector = it
            loadedModel = model
        }
        val width = bitmap.width.toFloat()
        val height = bitmap.height.toFloat()
        val result = active.detect(BitmapImageBuilder(bitmap).build())

        return result.detections().mapNotNull { detection ->
            val category = detection.categories().firstOrNull() ?: return@mapNotNull null
            val box = detection.boundingBox()
            Detection(
                label = category.categoryName(),
                score = category.score(),
                box = BoundingBox(
                    (box.left / width).coerceIn(0f, 1f),
                    (box.top / height).coerceIn(0f, 1f),
                    (box.right / width).coerceIn(0f, 1f),
                    (box.bottom / height).coerceIn(0f, 1f),
                ),
            )
        }
    }

    fun close() {
        detector?.close()
        detector = null
    }

    private companion object {
        const val MAX_RESULTS = 25
    }
}
