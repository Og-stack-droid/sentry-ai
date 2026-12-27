package com.sentryai.app.data.detection

import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.imageembedder.ImageEmbedder
import com.sentryai.app.domain.detection.BoundingBox
import com.sentryai.app.domain.system.EMBEDDING_MODEL_ASSET
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Turns the part of an image inside a box into numbers. Use from one thread. */
class MediaPipeEmbedder @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private var embedder: ImageEmbedder? = null

    private fun create(): ImageEmbedder {
        val options = ImageEmbedder.ImageEmbedderOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath(EMBEDDING_MODEL_ASSET).build())
            .setRunningMode(RunningMode.IMAGE)
            .setL2Normalize(true)
            .build()
        return ImageEmbedder.createFromOptions(context, options)
    }

    fun embed(bitmap: Bitmap, box: BoundingBox): FloatArray? {
        val left = (box.left * bitmap.width).toInt().coerceIn(0, bitmap.width - 1)
        val top = (box.top * bitmap.height).toInt().coerceIn(0, bitmap.height - 1)
        val width = ((box.right * bitmap.width).toInt() - left).coerceAtMost(bitmap.width - left)
        val height = ((box.bottom * bitmap.height).toInt() - top).coerceAtMost(bitmap.height - top)
        if (width < MIN_SIDE || height < MIN_SIDE) return null

        val active = embedder ?: create().also { embedder = it }
        val crop = Bitmap.createBitmap(bitmap, left, top, width, height)
        val result = active.embed(BitmapImageBuilder(crop).build())
        return result.embeddingResult().embeddings().firstOrNull()?.floatEmbedding()
    }

    fun close() {
        embedder?.close()
        embedder = null
    }

    private companion object {
        const val MIN_SIDE = 16
    }
}
