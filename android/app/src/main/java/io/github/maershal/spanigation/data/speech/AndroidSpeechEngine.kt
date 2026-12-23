package io.github.maershal.spanigation.data.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener

/** The speech engine chosen in the settings of the phone. Connecting starts at once and ends with an event. */
class AndroidSpeechEngine(context: Context, private val events: SpeechEvents) : SpeechEngine {
    private val engine = TextToSpeech(context) { status -> events.connected(status == TextToSpeech.SUCCESS) }
        .apply { setOnUtteranceProgressListener(Progress()) }

    /** Null from a broken engine, in spite of the documentation. */
    override fun voices(): List<EngineVoice> = engine.voices.orEmpty().map { voice ->
        EngineVoice(
            name = voice.name,
            quality = voice.quality,
            locale = voice.locale,
            needsNetwork = voice.isNetworkConnectionRequired,
            features = voice.features.orEmpty(),
            select = { engine.setVoice(voice) == TextToSpeech.SUCCESS },
        )
    }

    override fun setRate(rate: Float): Boolean = engine.setSpeechRate(rate) == TextToSpeech.SUCCESS

    override fun speak(text: String, id: String): Boolean =
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) == TextToSpeech.SUCCESS

    override fun stop() {
        engine.stop()
    }

    override fun shutdown() = engine.shutdown()

    private inner class Progress : UtteranceProgressListener() {
        override fun onStart(utteranceId: String) = Unit

        override fun onDone(utteranceId: String) = events.finished(utteranceId)

        override fun onStop(utteranceId: String, interrupted: Boolean) = events.finished(utteranceId)

        override fun onError(utteranceId: String?, errorCode: Int) {
            if (utteranceId != null) events.finished(utteranceId)
        }

        @Deprecated("Required by the base class")
        override fun onError(utteranceId: String) = events.finished(utteranceId)
    }
}
