package com.sentryai.app.domain.system

import javax.inject.Inject

class GetSystemStatusUseCase @Inject constructor(
    private val device: DeviceCapabilities,
) {
    operator fun invoke() = SystemStatus(
        cameraAvailable = device.hasCamera(),
        detectionModelInstalled = device.hasAsset(DETECTION_MODEL_ASSET),
    )
}
