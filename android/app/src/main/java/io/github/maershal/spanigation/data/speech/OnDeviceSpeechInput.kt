package io.github.maershal.spanigation.data.speech

import io.github.maershal.spanigation.domain.speech.Heard
import io.github.maershal.spanigation.domain.speech.SpeechInput
import io.github.maershal.spanigation.domain.speech.SpeechSupport
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The part of the system recognition service that is needed here. Any call may throw, depending on the vendor. */
interface RecognitionEngine {
    fun checkLanguages()
    fun download()
    fun start()
    fun stop()
    fun cancel()
    fun destroy()
}

/** Reported by an engine on the main thread, possibly after it has been given up. */
interface RecognitionEvents {
    fun languages(languages: RecognitionLanguages)

    /** The language may be there now, or its download has moved on. */
    fun downloadChanged()
    fun ended(heard: Heard)
}

/** BCP 47 tags, as the system names them. [online] must be empty in a service that works on the device only. */
data class RecognitionLanguages(
    val installed: List<String> = emptyList(),
    val pending: List<String> = emptyList(),
    val downloadable: List<String> = emptyList(),
    val online: List<String> = emptyList(),
)

/** Everything here happens on the main thread. [connect] returns null on a phone without on-device recognition. */
class OnDeviceSpeechInput(private val connect: (RecognitionEvents) -> RecognitionEngine?) : SpeechInput {
    private val mutableSupport = MutableStateFlow(SpeechSupport.CHECKING)
    override val support: StateFlow<SpeechSupport> = mutableSupport.asStateFlow()

    private var session: Session? = null
    private var onEnd: ((Heard) -> Unit)? = null

    /** A screen needs the service, so it stays connected after a check. */
    private var keepOpen = false

    override fun warmUp() {
        if (support.value == SpeechSupport.CHECKING && session == null) check()
    }

    override fun prepare() {
        val isWarmingUp = !keepOpen && session?.isChecking == true
        keepOpen = true
        if (!isWarmingUp) check()
    }

    private fun check() {
        val current = session ?: open() ?: return
        current.isChecking = true
        if (!attempt { current.engine?.checkLanguages() }) giveUp()
    }

    override fun download() {
        if (support.value == SpeechSupport.LANGUAGE_MISSING) attempt { session?.engine?.download() }
    }

    override fun listen(onEnd: (Heard) -> Unit) {
        cancel()
        // Released while the system was asking for the permission.
        val engine = (session ?: open())?.engine
        if (engine == null || support.value != SpeechSupport.READY) return onEnd(Heard.Failed)
        this.onEnd = onEnd
        if (!attempt { engine.start() }) end(Heard.Failed)
    }

    override fun finish() {
        if (onEnd != null && !attempt { session?.engine?.stop() }) end(Heard.Failed)
    }

    override fun cancel() {
        if (onEnd == null) return
        onEnd = null
        // A new connection for the next answer, because a late result of this one could not be told from it.
        reopen()
    }

    override fun release() {
        onEnd = null
        keepOpen = false
        close()
    }

    private fun open(): Session? {
        val opened = Session()
        session = opened
        if (!attempt { opened.engine = connect(opened) } || opened.engine == null) {
            giveUp()
            return null
        }
        return opened
    }

    private fun reopen() {
        close()
        open()
    }

    private fun giveUp() {
        close()
        mutableSupport.value = SpeechSupport.UNAVAILABLE
        end(Heard.Failed)
    }

    private fun close() {
        val engine = session?.engine
        session = null
        attempt { engine?.cancel() }
        attempt { engine?.destroy() }
    }

    private fun end(heard: Heard) {
        val listener = onEnd ?: return
        onEnd = null
        listener(heard)
    }

    /** One connection to the service. Whatever it reports after it has been replaced is ignored. */
    private inner class Session : RecognitionEvents {
        var engine: RecognitionEngine? = null
        var isChecking = false

        override fun languages(languages: RecognitionLanguages) {
            if (session !== this) return
            isChecking = false
            mutableSupport.value = supportOf(languages)
            if (!keepOpen) close()
        }

        override fun downloadChanged() {
            if (session === this) check()
        }

        override fun ended(heard: Heard) {
            if (session !== this) return
            // A service that cannot be reached answers a check like this. Asking it again at once would never end.
            if (heard == Heard.Failed && isChecking) return giveUp()
            if (heard == Heard.Failed && onEnd != null) {
                // The service may have died or lost its language, so the next answer gets a new connection.
                reopen()
                check()
            }
            end(heard)
        }
    }

    /** Speaking is an extra, so no failure of the service may leave this class. */
    private fun attempt(action: () -> Unit): Boolean = runCatching(action).isSuccess
}

internal fun supportOf(languages: RecognitionLanguages): SpeechSupport = when {
    // It could send the voice away, so it is as good as none.
    languages.online.isNotEmpty() -> SpeechSupport.UNAVAILABLE
    languages.installed.any(::isCastilian) -> SpeechSupport.READY
    languages.pending.any(::isCastilian) -> SpeechSupport.LANGUAGE_PENDING
    languages.downloadable.any(::isCastilian) -> SpeechSupport.LANGUAGE_MISSING
    else -> SpeechSupport.UNAVAILABLE
}

/** No other variant of Spanish is a substitute, as with the voice that reads aloud. */
private fun isCastilian(tag: String): Boolean =
    Locale.forLanguageTag(tag.replace('_', '-')).let { it.language == "es" && it.country == "ES" }
