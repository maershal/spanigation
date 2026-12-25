package io.github.maershal.spanigation.ui.practice

import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.text.TextRange
import io.github.maershal.spanigation.domain.content.fitsAnswer
import io.github.maershal.spanigation.domain.content.typedPieces

/**
 * Takes back the whole edit, cursor and selection included, when it would make the answer too long. Nothing is ever
 * cut off. Returns false then, and the user has to be told. Every way of changing the text goes through this.
 */
fun TextFieldBuffer.keepWithinLimit(): Boolean {
    if (fitsAnswer(asCharSequence())) return true
    revertAllChanges()
    return false
}

/** Puts [char] in place of the selection. Returns false when the answer would become too long. */
internal fun TextFieldState.insert(char: Char): Boolean {
    var fits = true
    edit {
        val start = selection.min
        replace(start, selection.max, char.toString())
        selection = TextRange(start + 1)
        fits = keepWithinLimit()
    }
    return fits
}

/**
 * Puts the acute accent on the vowel at [index] of the text, or takes it off. The cursor and the selection stay
 * between the same letters. Any other character is left alone. Returns false when nothing stands at [index], or when
 * the answer would become too long.
 */
internal fun TextFieldState.toggleAccent(index: Int): Boolean {
    val typed = text.toString()
    if (index !in typed.indices) return false
    val vowel = typedPieces(typed).firstOrNull { it.start == index } ?: return true
    val toggled = vowel.toggled ?: return true
    var fits = true
    edit {
        val end = index + vowel.length
        // A vowel with a separate accent becomes one character, so what follows moves back.
        fun moved(place: Int) = if (place >= end) place - vowel.length + 1 else minOf(place, index + 1)
        val kept = TextRange(moved(selection.start), moved(selection.end))
        replace(index, end, toggled.toString())
        selection = kept
        fits = keepWithinLimit()
    }
    return fits
}
