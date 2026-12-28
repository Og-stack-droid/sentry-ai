package com.sentryai.app.domain.assistant

import com.sentryai.app.domain.alerts.AlertPolicy
import com.sentryai.app.domain.events.EventType
import com.sentryai.app.domain.events.SceneEvent
import com.sentryai.app.domain.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtrasTest {
    private val context = AssistantContext("10:00", emptyList(), emptyList(), emptyList())

    @Test
    fun forgivesOneSpellingSlip() {
        assertEquals("laptop", QuestionAnswerer().answer("can you see a laptpo", context).label)
        assertEquals("bottle", QuestionAnswerer().answer("is there a bottel", context).label)
    }

    @Test
    fun answersAboutLastSightingAndYesterday() {
        assertTrue(QuestionAnswerer().answer("when did you last see a cat", context).text.contains("no record"))
        assertTrue(QuestionAnswerer().answer("what about yesterday", context).text.contains("yesterday"))
    }

    @Test
    fun snoozeHoldsAlertsUntilItEnds() {
        val settings = AppSettings(alertsEnabled = true, snoozeUntilMs = 1_000)
        val event = listOf(SceneEvent(EventType.ENTERED, "", 0, "person"))
        assertTrue(AlertPolicy().select(event, settings, 500).isEmpty())
        assertEquals(1, AlertPolicy().select(event, settings, 1_500).size)
    }
}
