package io.github.maershal.spanigation.domain.content

private const val PLAIN = "aeiouAEIOU"
private const val ACCENTED = "áéíóúÁÉÍÓÚ"

/** The same vowel with its acute accent put on or taken off. Null for anything else, *ñ* and *ü* included. */
fun toggleAcute(char: Char): Char? {
    val plain = PLAIN.indexOf(char)
    if (plain >= 0) return ACCENTED[plain]
    val accented = ACCENTED.indexOf(char)
    return if (accented >= 0) PLAIN[accented] else null
}

/**
 * A piece of a typed text, which begins at [start] and is [length] units long there. A vowel is always alone and has
 * [toggled], the same letter with its accent put on or taken off; everything between two vowels is one piece.
 */
data class TypedPiece(val start: Int, val length: Int, val text: String, val toggled: Char?) {
    val isAccented: Boolean get() = text.length == 1 && text[0] in ACCENTED
}

/** A letter sent as a base with a separate accent is still one letter, as it is for the reader. */
fun typedPieces(text: String): List<TypedPiece> {
    val pieces = mutableListOf<TypedPiece>()
    var start = 0
    while (start < text.length) {
        var end = start + 1
        while (end < text.length && text[end].isCombiningMark()) end++
        val letter = normalizeNfc(text.substring(start, end))
        val toggled = letter.singleOrNull()?.let(::toggleAcute)
        val previous = pieces.lastOrNull()
        if (toggled == null && previous != null && previous.toggled == null) {
            pieces[pieces.lastIndex] = previous.copy(length = end - previous.start, text = previous.text + letter)
        } else {
            pieces += TypedPiece(start, end - start, letter, toggled)
        }
        start = end
    }
    return pieces
}

private fun Char.isCombiningMark() = Character.getType(this) == Character.NON_SPACING_MARK.toInt()
