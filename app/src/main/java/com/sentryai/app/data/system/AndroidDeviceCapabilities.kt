package com.sentryai.app.data.system

import android.content.Context
import android.content.pm.PackageManager
import com.sentryai.app.domain.system.DeviceCapabilities
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject

class AndroidDeviceCapabilities @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : DeviceCapabilities {

    override fun hasCamera(): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)

    override fun hasAsset(name: String): Boolean =
        try {
            context.assets.open(name).close()
            true
        } catch (_: IOException) {
            false
        }
}
