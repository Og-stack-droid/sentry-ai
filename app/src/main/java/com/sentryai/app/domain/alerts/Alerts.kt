package com.sentryai.app.domain.alerts

import com.sentryai.app.domain.events.EventType
import com.sentryai.app.domain.events.SceneEvent
import com.sentryai.app.domain.settings.AppSettings

interface AlertNotifier {
    /** Returns false if the notification could not be shown. */
    fun show(event: SceneEvent): Boolean
}

/** Picks the events worth a notification and stops quick repeats. Not thread safe. */
class AlertPolicy(private val cooldownMs: Long = 30_000) {
    private val lastSent = mutableMapOf<String, Long>()

    fun select(events: List<SceneEvent>, settings: AppSettings, nowMs: Long): List<SceneEvent> {
        if (!settings.alertsEnabled) return emptyList()
        return events.filter { event ->
            val wanted = when (event.type) {
                EventType.ENTERED -> event.label in settings.alertLabels
                EventType.ZONE_ENTERED, EventType.ZONE_LEFT -> settings.zoneAlerts
                else -> false
            }
            if (!wanted) return@filter false
            val key = "${event.type}:${event.label}"
            val previous = lastSent[key]
            if (previous != null && nowMs - previous < cooldownMs) return@filter false
            lastSent[key] = nowMs
            true
        }
    }

    companion object {
        val CHOICES = listOf("person", "cat", "dog", "car", "bicycle", "backpack", "laptop", "cell phone")
    }
}
