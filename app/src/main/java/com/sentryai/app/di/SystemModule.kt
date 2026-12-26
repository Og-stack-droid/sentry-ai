package com.sentryai.app.di

import com.sentryai.app.data.system.AndroidDeviceCapabilities
import com.sentryai.app.domain.system.DeviceCapabilities
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class SystemModule {
    @Binds
    abstract fun bindDeviceCapabilities(impl: AndroidDeviceCapabilities): DeviceCapabilities
}
