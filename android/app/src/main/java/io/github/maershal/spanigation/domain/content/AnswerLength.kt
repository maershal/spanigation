package io.github.maershal.spanigation.domain.content

/** The longest accepted answer a pack may hold, in Unicode code points as JSON Schema counts them. */
const val MAX_ANSWER_LENGTH = 120

/**
 * Whether [text] is short enough to be typed as an answer, in a card or in a gap. Counted in NFC, the form in which
 * answers are kept: a keyboard that sends *é* as a letter and a separate accent must not run out of space sooner.
 */
fun fitsAnswer(text: CharSequence): Boolean {
    val composed = normalizeNfc(text.toString())
    return composed.codePointCount(0, composed.length) <= MAX_ANSWER_LENGTH
}
