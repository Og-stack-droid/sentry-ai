package com.sentryai.app.features.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sentryai.app.data.speech.Speaker
import com.sentryai.app.domain.assistant.AssistantContext
import com.sentryai.app.domain.assistant.QuestionAnswerer
import com.sentryai.app.domain.history.ChatMessage
import com.sentryai.app.domain.history.ConversationRepository
import com.sentryai.app.domain.history.HistoryRepository
import com.sentryai.app.domain.scene.LiveSceneStore
import com.sentryai.app.domain.teach.TaughtRepository
import com.sentryai.app.domain.weather.WeatherException
import com.sentryai.app.domain.weather.WeatherRepository
import com.sentryai.app.domain.weather.describeWeather
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class AssistantViewModel @Inject constructor(
    private val conversation: ConversationRepository,
    private val history: HistoryRepository,
    private val store: LiveSceneStore,
    private val speaker: Speaker,
    private val taught: TaughtRepository,
    private val weather: WeatherRepository,
) : ViewModel() {
    private val answerer = QuestionAnswerer()
    private var lastLabel: String? = null

    val messages: StateFlow<List<ChatMessage>> = conversation.messages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** [aloud] reads the answer out, for questions that were spoken. */
    fun ask(question: String, aloud: Boolean = false) {
        val text = question.trim()
        if (text.isEmpty()) return
        viewModelScope.launch {
            conversation.add(true, text, System.currentTimeMillis())
            val live = store.scene.value
            val answer = answerer.answer(
                text,
                AssistantContext(
                    observedAt = live.description?.let {
                        DateFormat.getTimeInstance().format(Date(live.updatedAtMs))
                    },
                    objects = live.objects,
                    scenes = history.latestScenes(2),
                    events = history.events.first(),
                    lastLabel = lastLabel,
                    around = live.around,
                    timeOf = { DateFormat.getDateTimeInstance().format(Date(it)) },
                    todayStartMs = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }.timeInMillis,
                    taughtNames = taught.samples.first().map { it.name }.distinct(),
                ),
            )
            lastLabel = answer.label
            val reply = if (answer.wantsWeather) weatherReply() else answer.text
            if (aloud || text.lowercase().startsWith("where")) speaker.speak(reply)
            conversation.add(false, reply, System.currentTimeMillis())
        }
    }

    private suspend fun weatherReply(): String = try {
        val now = weather.current()
        "In ${now.place}: ${describeWeather(now.code).lowercase()}, ${now.temperatureC.roundToInt()} °C, " +
            "feels like ${now.feelsLikeC.roundToInt()} °C."
    } catch (e: WeatherException) {
        "${e.message} You can also check the weather card on Home."
    }

    fun speak(text: String) = speaker.speak(text)

    fun clear() {
        lastLabel = null
        viewModelScope.launch { conversation.clear() }
    }

    override fun onCleared() = speaker.shutdown()
}
