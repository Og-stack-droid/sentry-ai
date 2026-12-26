package com.sentryai.app.domain.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class AppSettingsTest {
    @Test
    fun confidenceIsKeptInRange() {
        assertEquals(AppSettings.MIN_CONFIDENCE, AppSettings.clampConfidence(0f), 0f)
        assertEquals(AppSettings.MAX_CONFIDENCE, AppSettings.clampConfidence(2f), 0f)
        assertEquals(0.6f, AppSettings.clampConfidence(0.6f), 0f)
        assertEquals(AppSettings.DEFAULT_CONFIDENCE, AppSettings.clampConfidence(Float.NaN), 0f)
    }

    @Test
    fun unknownSensitivityFallsBackToMedium() {
        assertEquals(Sensitivity.HIGH, AppSettings.sensitivityFrom("HIGH"))
        assertEquals(Sensitivity.MEDIUM, AppSettings.sensitivityFrom("bogus"))
        assertEquals(Sensitivity.MEDIUM, AppSettings.sensitivityFrom(null))
    }
}
