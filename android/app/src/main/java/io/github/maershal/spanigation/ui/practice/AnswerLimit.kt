package io.github.maershal.spanigation.ui.practice

import androidx.compose.foundation.text.input.TextFieldBuffer
import io.github.maershal.spanigation.domain.content.fitsAnswer

/**
 * Takes back the whole edit, cursor and selection included, when it would make the answer too long. Nothing is ever
 * cut off. Returns false then, and the user has to be told. Every way of changing the text goes through this.
 */
fun TextFieldBuffer.keepWithinLimit(): Boolean {
    if (fitsAnswer(asCharSequence())) return true
    revertAllChanges()
    return false
}
