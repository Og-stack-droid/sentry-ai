package com.sentryai.app.data.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Text to speech using the engine installed on the phone. */
class Speaker @Inject constructor(@param:ApplicationContext private val context: Context) {
    private var engine: TextToSpeech? = null
    private var ready = false
    private var pending: String? = null

    fun speak(text: String) {
        if (ready) {
            engine?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "answer")
            return
        }
        pending = text
        if (engine == null) {
            engine = TextToSpeech(context) { status ->
                ready = status == TextToSpeech.SUCCESS
                if (ready) pending?.let { speak(it) }
                pending = null
            }
        }
    }

    fun shutdown() {
        engine?.shutdown()
        engine = null
        ready = false
    }
}
