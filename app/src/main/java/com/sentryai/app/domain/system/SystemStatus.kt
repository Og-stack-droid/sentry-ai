package com.sentryai.app.domain.system

/** Device facts the app depends on. Implemented in the data layer. */
interface DeviceCapabilities {
    fun hasCamera(): Boolean
    fun hasAsset(name: String): Boolean
}

data class SystemStatus(
    val cameraAvailable: Boolean,
    val detectionModelInstalled: Boolean,
) {
    val readyForDetection: Boolean
        get() = cameraAvailable && detectionModelInstalled
}

const val DETECTION_MODEL_ASSET = "efficientdet_lite0.tflite"
const val ACCURATE_MODEL_ASSET = "efficientdet_lite2.tflite"
const val EMBEDDING_MODEL_ASSET = "mobilenet_v3_small.tflite"
