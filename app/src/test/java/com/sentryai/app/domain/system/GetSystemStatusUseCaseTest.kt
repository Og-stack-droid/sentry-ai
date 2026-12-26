package com.sentryai.app.domain.system

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GetSystemStatusUseCaseTest {

    private class FakeDevice(
        private val camera: Boolean,
        private val assets: Set<String>,
    ) : DeviceCapabilities {
        override fun hasCamera() = camera
        override fun hasAsset(name: String) = name in assets
    }

    private fun status(camera: Boolean, vararg assets: String) =
        GetSystemStatusUseCase(FakeDevice(camera, assets.toSet()))()

    @Test
    fun readyWhenCameraAndModelArePresent() {
        assertTrue(status(true, DETECTION_MODEL_ASSET).readyForDetection)
    }

    @Test
    fun notReadyWhenModelIsMissing() {
        val result = status(true)
        assertFalse(result.detectionModelInstalled)
        assertFalse(result.readyForDetection)
    }

    @Test
    fun notReadyWithoutCamera() {
        assertFalse(status(false, DETECTION_MODEL_ASSET).readyForDetection)
    }
}
