package org.tcftrainer.app.audio

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Uses only an installed French voice explicitly marked as not requiring network access. */
class LocalFrenchSpeech(context: Context) : AutoCloseable {
    enum class Availability { CHECKING, READY, NO_LOCAL_FRENCH_VOICE, ERROR }

    private val mutableAvailability = MutableStateFlow(Availability.CHECKING)
    val availability: StateFlow<Availability> = mutableAvailability.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private var textToSpeech: TextToSpeech? = null
    private var closed = false

    init {
        // Defer the callback work to the main queue. This guarantees the engine reference has been
        // assigned before configuration, even if an OEM TTS service initializes very quickly.
        textToSpeech = TextToSpeech(context.applicationContext) { status ->
            mainHandler.post {
                if (!closed) configureEngine(status)
            }
        }
    }

    fun speak(text: String): Boolean {
        val engine = textToSpeech ?: return false
        if (closed || mutableAvailability.value != Availability.READY || text.isBlank()) return false
        engine.stop()
        return engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID) == TextToSpeech.SUCCESS
    }

    fun stop() {
        if (!closed) textToSpeech?.stop()
    }

    override fun close() {
        if (closed) return
        closed = true
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
    }

    private fun configureEngine(status: Int) {
        val engine = textToSpeech
        if (status != TextToSpeech.SUCCESS || engine == null) {
            mutableAvailability.value = Availability.ERROR
            return
        }

        val voice = engine.voices
            ?.asSequence()
            ?.filter(::isLocalFrenchVoice)
            ?.sortedBy(::voicePreference)
            ?.firstOrNull()

        if (voice == null) {
            mutableAvailability.value = Availability.NO_LOCAL_FRENCH_VOICE
            return
        }

        if (engine.setLanguage(voice.locale) < TextToSpeech.LANG_AVAILABLE) {
            mutableAvailability.value = Availability.ERROR
            return
        }
        if (engine.setVoice(voice) != TextToSpeech.SUCCESS) {
            mutableAvailability.value = Availability.ERROR
            return
        }
        engine.setSpeechRate(DEFAULT_SPEECH_RATE)
        engine.setPitch(DEFAULT_PITCH)
        mutableAvailability.value = Availability.READY
    }

    private fun isLocalFrenchVoice(voice: Voice): Boolean =
        voice.locale.language == FRENCH_LANGUAGE && !voice.isNetworkConnectionRequired

    private fun voicePreference(voice: Voice): Int = when (voice.locale.country) {
        "CA" -> 0
        "FR" -> 1
        else -> 2
    }

    private companion object {
        const val FRENCH_LANGUAGE = "fr"
        const val UTTERANCE_ID = "tcf-local-voice"
        const val DEFAULT_SPEECH_RATE = 0.92f
        const val DEFAULT_PITCH = 1.0f
    }
}
