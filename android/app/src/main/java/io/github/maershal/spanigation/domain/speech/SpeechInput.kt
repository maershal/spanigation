package io.github.maershal.spanigation.domain.speech

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Turns one spoken Spanish answer into text, on this phone only. Neither the sound nor the text is stored or logged,
 * and nothing here may ever fall back to recognition through a network.
 */
interface SpeechInput {
    val support: StateFlow<SpeechSupport>

    /**
     * Finds out the [support] before the first card needs it, without the microphone. Does nothing once it is known.
     * The service is let go of right after its answer, unless [prepare] comes first.
     */
    fun warmUp()

    /** Checks the support again, because a language can be installed or removed at any time. */
    fun prepare()

    /** Asks the system to fetch the language. The app itself has no access to the network. */
    fun download()

    /**
     * Turns the microphone on for one answer. [onEnd] is called once, on the main thread, unless [cancel] or another
     * [listen] comes first. Needs [SpeechSupport.READY] and the permission of the user.
     */
    fun listen(onEnd: (Heard) -> Unit)

    /** The user has finished speaking. What has been said so far is still recognised. */
    fun finish()

    /** Turns the microphone off and drops everything. */
    fun cancel()

    /** [cancel], and lets go of the service until the next [prepare]. The last known [support] stays. */
    fun release()
}

enum class SpeechSupport {
    /** Nobody knows yet. Only before the first answer of the system. */
    CHECKING,

    /** No recognition on this phone that works without a network and knows es-ES. */
    UNAVAILABLE,

    /** Only the language has to be fetched. */
    LANGUAGE_MISSING,
    LANGUAGE_PENDING,
    READY,
}

sealed interface Heard {
    /** What may have been said, the most likely first. Never empty. */
    data class Words(val candidates: List<String>) : Heard

    /** Silence, or nothing like words. */
    data object Nothing : Heard

    /** The user has not allowed the microphone. */
    data object NoPermission : Heard

    data object Failed : Heard
}

/** For phones without recognition that is sure to stay on the device. */
object NoSpeechInput : SpeechInput {
    override val support = MutableStateFlow(SpeechSupport.UNAVAILABLE)
    override fun warmUp() = Unit
    override fun prepare() = Unit
    override fun download() = Unit
    override fun listen(onEnd: (Heard) -> Unit) = onEnd(Heard.Failed)
    override fun finish() = Unit
    override fun cancel() = Unit
    override fun release() = Unit
}
