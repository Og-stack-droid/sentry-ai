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
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import javax.inject.Inject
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
) : ViewModel() {
    private val answerer = QuestionAnswerer()
    private var lastLabel: String? = null

    val messages: StateFlow<List<ChatMessage>> = conversation.messages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun ask(question: String) {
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
            if (text.lowercase().startsWith("where")) speaker.speak(answer.text)
            conversation.add(false, answer.text, System.currentTimeMillis())
        }
    }

    fun speak(text: String) = speaker.speak(text)

    fun clear() {
        lastLabel = null
        viewModelScope.launch { conversation.clear() }
    }

    override fun onCleared() = speaker.shutdown()
}
