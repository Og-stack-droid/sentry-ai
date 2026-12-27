package com.sentryai.app.domain.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherTest {
    @Test
    fun describesCodes() {
        assertEquals("Clear sky", describeWeather(0))
        assertEquals("Thunderstorm", describeWeather(95))
        assertEquals("Unknown conditions", describeWeather(1234))
    }
}
