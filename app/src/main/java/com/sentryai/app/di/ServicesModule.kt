package com.sentryai.app.di

import com.sentryai.app.data.alerts.AndroidAlertNotifier
import com.sentryai.app.data.speech.Speaker
import com.sentryai.app.data.weather.OpenMeteoWeatherRepository
import com.sentryai.app.domain.alerts.AlertNotifier
import com.sentryai.app.domain.alerts.Announcer
import com.sentryai.app.domain.weather.WeatherRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Services that talk to the phone or the outside world. */
@Module
@InstallIn(SingletonComponent::class)
abstract class ServicesModule {
    @Binds
    abstract fun bindNotifier(impl: AndroidAlertNotifier): AlertNotifier

    @Binds
    abstract fun bindAnnouncer(impl: Speaker): Announcer

    @Binds
    abstract fun bindWeather(impl: OpenMeteoWeatherRepository): WeatherRepository
}
