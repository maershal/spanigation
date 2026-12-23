package io.github.maershal.spanigation.data.speech

import android.speech.tts.TextToSpeech
import io.github.maershal.spanigation.domain.speech.Speaker
import java.util.Locale
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The part of the system speech engine that is needed here. Any call may throw, depending on the vendor. */
interface SpeechEngine {
    fun voices(): List<EngineVoice>

    /** False when the engine has refused. */
    fun setRate(rate: Float): Boolean

    /** False when the engine has refused. */
    fun speak(text: String, id: String): Boolean
    fun stop()
    fun shutdown()
}

/** [select] is slow and returns false when the engine cannot use the voice after all. */
class EngineVoice(
    val name: String,
    val quality: Int,
    val locale: Locale,
    val needsNetwork: Boolean,
    val features: Set<String>,
    val select: () -> Boolean,
)

/** Reported by an engine on any thread, possibly long after it has been given up. */
interface SpeechEvents {
    fun connected(isSuccess: Boolean)
    fun finished(id: String)
}

/**
 * Reads with an installed es-ES voice only. The whole state belongs to the thread of [main], which also has to call
 * the public functions. Slow questions to the engine go to [background], which must run them one at a time.
 */
class OfflineSpeaker(
    private val main: CoroutineScope,
    private val background: CoroutineContext,
    private val connect: (SpeechEvents) -> SpeechEngine,
) : Speaker {
    private class Utterance(val id: String, val text: String)

    private val available = MutableStateFlow(false)
    override val isAvailable: StateFlow<Boolean> = available.asStateFlow()

    private val searching = MutableStateFlow(true)
    override val isSearching: StateFlow<Boolean> = searching.asStateFlow()

    private var session: Session? = null
    private var spoken: Utterance? = null
    private var utterances = 0
    private var rate = 1f

    override fun prepare() {
        // Set before the other flag, and cleared after it, so that both false always means that there is no voice.
        searching.value = true
        // The voice may have been removed in the meantime, so it has to be confirmed again.
        available.value = false
        val current = session
        when {
            current == null -> open()
            current.isConnected -> current.findVoice(isNew = false)
        }
    }

    override fun setRate(rate: Float) {
        this.rate = rate
        // Before the voice has been confirmed the engine may not be ready yet. It gets the rate together with the voice.
        if (available.value) applyRate()
    }

    /** A voice that cannot change its speed is still worth listening to. */
    private fun applyRate() {
        attempt { session?.engine?.setRate(rate) }
    }

    override fun toggle(text: String) {
        if (spoken?.text == text) return stop()
        val engine = session?.engine
        if (engine == null || !available.value) return
        // Numbered, because a late report about an earlier reading of the same text must not end this one.
        val utterance = Utterance("${++utterances}", text)
        spoken = utterance
        if (!attempt { engine.speak(text, utterance.id) }) close()
    }

    override fun stop() {
        if (spoken == null) return
        spoken = null
        attempt { session?.engine?.stop() }
    }

    private fun open() {
        val opened = Session()
        session = opened
        if (!attempt { opened.engine = connect(opened) }) giveUp()
    }

    /** Until the next [prepare]. */
    private fun giveUp() {
        close()
        searching.value = false
    }

    private fun close() {
        val engine = session?.engine
        session = null
        available.value = false
        spoken = null
        attempt { engine?.shutdown() }
    }

    /** One connection to an engine. Whatever it reports after it has been replaced is ignored. */
    private inner class Session : SpeechEvents {
        var engine: SpeechEngine? = null
        var isConnected = false
        private var search: Job? = null

        override fun connected(isSuccess: Boolean) = ifCurrent {
            isConnected = isSuccess
            if (isSuccess) findVoice(isNew = true) else giveUp()
        }

        override fun finished(id: String) = ifCurrent {
            if (spoken?.id == id) spoken = null
        }

        fun findVoice(isNew: Boolean) {
            search?.cancel()
            search = main.launch {
                val isFound = withContext(background) { attempt { selectVoice() } }
                if (session !== this@Session) return@launch
                if (isFound) {
                    applyRate()
                    available.value = true
                    searching.value = false
                } else {
                    // An engine that has died never answers again, and the user may choose another one.
                    close()
                    if (isNew) searching.value = false else open()
                }
            }
        }

        private fun selectVoice(): Boolean {
            val voice = engine?.voices().orEmpty()
                .filter { isOfflineCastilian(it.locale, it.needsNetwork, it.features) }
                .maxWithOrNull(compareBy({ it.quality }, { it.name }))
            return voice != null && voice.select()
        }

        private fun ifCurrent(action: () -> Unit) {
            main.launch { if (session === this@Session) action() }
        }
    }

    /** False after an exception as well. Listening is an extra, so no failure of the engine may leave this class. */
    private fun attempt(action: () -> Any?): Boolean = runCatching(action).getOrDefault(false) != false
}

/** Engines name the language with two or three letters. No other variant of Spanish is a substitute. */
internal fun isOfflineCastilian(locale: Locale, needsNetwork: Boolean, features: Set<String>): Boolean =
    locale.language in setOf("es", "spa") && locale.country in setOf("ES", "ESP") &&
        !needsNetwork && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in features
