package io.github.maershal.spanigation.domain.speech

import kotlinx.coroutines.flow.StateFlow

/** Reads Spanish aloud with the voice of the phone. Never needed for learning, so it fails silently. */
interface Speaker {
    /** True only with an installed es-ES voice that works offline. Without it no listening button may be shown. */
    val isAvailable: StateFlow<Boolean>

    /** Until this is false, a missing voice may still be found. True from the start, before the first [prepare]. */
    val isSearching: StateFlow<Boolean>

    /** Looks for a voice again, because the user can install one at any time. */
    fun prepare()

    /** 1 is the ordinary speed of the voice. Applies from the next reading on, also after the voice has been found again. */
    fun setRate(rate: Float)

    /** Reads [text] instead of whatever is being read. The same text again only stops it. */
    fun toggle(text: String)

    fun stop()
}
