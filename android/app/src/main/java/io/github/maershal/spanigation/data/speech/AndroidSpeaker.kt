package io.github.maershal.spanigation.data.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import io.github.maershal.spanigation.domain.speech.Speaker
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The system speech engine. Call it from the main thread; [scope] is for slow questions to the engine. */
class AndroidSpeaker(context: Context, private val scope: CoroutineScope) : Speaker {
    private enum class Connection { NONE, CONNECTING, READY }

    private val appContext = context.applicationContext
    private val available = MutableStateFlow(false)
    override val isAvailable: StateFlow<Boolean> = available.asStateFlow()

    private var engine: TextToSpeech? = null

    // Also changed by callbacks of the engine, which come on its own threads.
    @Volatile
    private var connection = Connection.NONE

    @Volatile
    private var spoken: String? = null

    override fun prepare() {
        when (connection) {
            Connection.CONNECTING -> Unit
            Connection.READY -> findVoice()
            Connection.NONE -> {
                engine?.shutdown()
                connection = Connection.CONNECTING
                engine = TextToSpeech(appContext) { status ->
                    if (status == TextToSpeech.SUCCESS) {
                        connection = Connection.READY
                        findVoice()
                    } else {
                        disconnect()
                    }
                }.apply { setOnUtteranceProgressListener(Progress()) }
            }
        }
    }

    override fun toggle(text: String) {
        if (spoken == text) return stop()
        if (!available.value) return
        spoken = text
        // The text doubles as the ID, so a late callback cannot clear the text that replaced it.
        if (engine?.speak(text, TextToSpeech.QUEUE_FLUSH, null, text) != TextToSpeech.SUCCESS) disconnect()
    }

    override fun stop() {
        if (spoken == null) return
        spoken = null
        engine?.stop()
    }

    private fun findVoice() {
        val engine = engine ?: return
        scope.launch {
            // Engines of some vendors return null or throw here.
            available.value = runCatching {
                val voice = engine.voices.orEmpty().filter { it.isOfflineCastilian() }
                    .maxWithOrNull(compareBy({ it.quality }, { it.name }))
                voice != null && engine.setVoice(voice) == TextToSpeech.SUCCESS
            }.getOrDefault(false)
        }
    }

    private fun disconnect() {
        connection = Connection.NONE
        available.value = false
        spoken = null
    }

    private inner class Progress : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = Unit

        override fun onDone(utteranceId: String?) = finished(utteranceId)

        @Deprecated("Required by the base class")
        override fun onError(utteranceId: String?) = finished(utteranceId)

        private fun finished(utteranceId: String?) {
            if (spoken == utteranceId) spoken = null
        }
    }
}

private fun Voice.isOfflineCastilian() = isOfflineCastilian(locale, isNetworkConnectionRequired, features.orEmpty())

/** Engines name the language with two or three letters. No other variant of Spanish is a substitute. */
internal fun isOfflineCastilian(locale: Locale, needsNetwork: Boolean, features: Set<String>): Boolean =
    locale.language in setOf("es", "spa") && locale.country in setOf("ES", "ESP") &&
        !needsNetwork && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in features
