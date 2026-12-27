package com.sentryai.app.data.speech

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import com.sentryai.app.domain.alerts.Announcer
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Text to speech using the engine installed on the phone. */
class Speaker @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : Announcer {
    // All state is touched on the main thread only.
    private val main = Handler(Looper.getMainLooper())
    private var engine: TextToSpeech? = null
    private var ready = false
    private var pending: String? = null

    override fun speak(text: String) {
        main.post { say(text) }
    }

    private fun say(text: String) {
        if (ready) {
            engine?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "answer")
            return
        }
        pending = text
        if (engine == null) {
            engine = TextToSpeech(context) { status ->
                main.post {
                    ready = status == TextToSpeech.SUCCESS
                    if (ready) pending?.let { say(it) }
                    pending = null
                }
            }
        }
    }

    fun shutdown() {
        main.post {
            engine?.shutdown()
            engine = null
            ready = false
        }
    }
}
