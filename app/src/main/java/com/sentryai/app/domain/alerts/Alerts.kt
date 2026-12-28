package com.sentryai.app.domain.alerts

import com.sentryai.app.domain.events.EventType
import com.sentryai.app.domain.events.SceneEvent
import com.sentryai.app.domain.settings.AppSettings
import java.util.Calendar

interface AlertNotifier {
    /** Returns false if the notification could not be shown. */
    fun show(event: SceneEvent): Boolean
}

interface Announcer {
    fun speak(text: String)
}

/** Picks the events worth a notification and stops quick repeats. Not thread safe. */
class AlertPolicy(
    private val hourOf: (Long) -> Int = { time ->
        Calendar.getInstance().apply { timeInMillis = time }.get(Calendar.HOUR_OF_DAY)
    },
) {
    private val lastSent = mutableMapOf<String, Long>()

    fun select(events: List<SceneEvent>, settings: AppSettings, nowMs: Long): List<SceneEvent> {
        if (!settings.alertsEnabled && !settings.spokenAlerts) return emptyList()
        if (nowMs < settings.snoozeUntilMs) return emptyList()
        if (settings.nightOnly && hourOf(nowMs) in 6..21) return emptyList()
        return events.filter { event ->
            val wanted = when (event.type) {
                EventType.ENTERED -> event.label in settings.alertLabels
                EventType.ZONE_ENTERED, EventType.ZONE_LEFT -> settings.zoneAlerts
                EventType.LEFT_BEHIND, EventType.MISSING -> settings.itemAlerts
                else -> false
            }
            if (!wanted) return@filter false
            val key = "${event.type}:${event.label}"
            val previous = lastSent[key]
            if (previous != null && nowMs - previous < settings.cooldownSeconds * 1_000L) return@filter false
            lastSent[key] = nowMs
            true
        }
    }

    companion object {
        val CHOICES = listOf("person", "cat", "dog", "car", "bicycle", "backpack", "laptop", "cell phone")
    }
}
