package com.sentryai.app.domain.history

import com.sentryai.app.domain.events.EventType
import com.sentryai.app.domain.alerts.AlertNotifier
import com.sentryai.app.domain.alerts.AlertPolicy
import com.sentryai.app.domain.alerts.Announcer
import com.sentryai.app.domain.scene.SceneUpdate
import com.sentryai.app.domain.settings.AppSettings
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/** Saves scenes and raises alerts, one command at a time and in order. */
@Singleton
class SessionRecorder(
    private val history: HistoryRepository,
    private val notifier: AlertNotifier,
    private val announcer: Announcer,
    scope: CoroutineScope,
) {
    @Inject
    constructor(history: HistoryRepository, notifier: AlertNotifier, announcer: Announcer) :
        this(history, notifier, announcer, CoroutineScope(SupervisorJob() + Dispatchers.IO))

    private sealed interface Command {
        data class Record(val update: SceneUpdate, val settings: AppSettings, val timeMs: Long) : Command
        data class Stop(val timeMs: Long) : Command
        data object Clear : Command
    }

    private val commands = Channel<Command>(Channel.UNLIMITED)
    private val policy = AlertPolicy()
    private var sessionId: Long? = null

    init {
        scope.launch {
            for (command in commands) {
                try {
                    handle(command)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // A full disk must not stop the camera. The next command tries again.
                    println("SessionRecorder: ${e.message}")
                }
            }
        }
    }

    fun record(update: SceneUpdate, settings: AppSettings, timeMs: Long) {
        if (update.events.isNotEmpty()) commands.trySend(Command.Record(update, settings, timeMs))
    }

    fun stop(timeMs: Long) {
        commands.trySend(Command.Stop(timeMs))
    }

    fun clearHistory() {
        commands.trySend(Command.Clear)
    }

    private suspend fun handle(command: Command) {
        when (command) {
            is Command.Record -> {
                val update = command.update
                val alerts = policy.select(update.events, command.settings, command.timeMs)
                val alertsAloud = if (command.settings.spokenAlerts) alerts else emptyList()
                val arrivals = if (command.settings.announce) {
                    update.events.filter { it.type == EventType.ENTERED }
                } else {
                    emptyList()
                }
                // One sentence, so later messages do not cut off earlier ones.
                val aloud = (alertsAloud + arrivals).distinct()
                if (aloud.isNotEmpty()) {
                    announcer.speak(aloud.joinToString(". ") { it.message.replace(Regex(" #\\d+"), "") })
                }
                val notified = if (command.settings.alertsEnabled) {
                    alerts.filter { notifier.show(it) }.toSet()
                } else {
                    emptySet()
                }
                if (command.settings.privateMode) return
                val days = command.settings.retentionDays
                if (sessionId == null && days > 0) {
                    history.deleteBefore(command.timeMs - days * 86_400_000L)
                }
                val id = sessionId
                    ?: history.startSession(command.timeMs, command.settings).also { sessionId = it }
                history.recordScene(
                    id, command.timeMs, update.description.summary,
                    update.objects, update.events, notified,
                )
            }
            is Command.Stop -> {
                sessionId?.let { history.endSession(it, command.timeMs) }
                sessionId = null
            }
            Command.Clear -> {
                sessionId = null
                history.clear()
            }
        }
    }
}
