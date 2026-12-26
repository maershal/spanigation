package io.github.maershal.spanigation.domain.content

import java.text.Normalizer
import java.util.Locale

private val spanish = Locale.forLanguageTag("es-ES")

/** Keeps case, accents and spaces; only unifies the Unicode representation. */
fun normalizeNfc(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC)

/** Key for comparing answers: outer and repeated whitespace, case and Unicode form do not matter; accents do. */
fun answerKey(text: String): String =
    normalizeNfc(text.trim { it.isPatternSpace() }.collapseSpaces().lowercase(spanish))

/** The same text as far as a reader can see: unlike in [answerKey], case matters. Never use it to grade an answer. */
fun looksTheSame(first: String, second: String): Boolean = visibleText(first) == visibleText(second)

/** Spaces are tidied up; case stays. */
internal fun visibleText(text: String): String = normalizeNfc(text.trim { it.isPatternSpace() }.collapseSpaces())

private fun String.collapseSpaces(): String = buildString(length) {
    var pendingSpace = false
    for (char in this@collapseSpaces) {
        if (char.isPatternSpace()) {
            pendingSpace = true
        } else {
            if (pendingSpace) append(' ')
            pendingSpace = false
            append(char)
        }
    }
}

/**
 * Whitespace as `\s` means it in JSON Schema patterns (ECMA-262).
 * A regex would not do: `\s` covers different characters on the JVM and on Android.
 */
fun Char.isPatternSpace(): Boolean =
    this in '\t'..'\r' || this == '\u2028' || this == '\u2029' || this == '\uFEFF' ||
        Character.getType(this) == Character.SPACE_SEPARATOR.toInt()

/** Key for finding entries without typing accents. Never use it to grade an answer: *año* and *ano* share one key. */
fun searchKey(text: String): String =
    Normalizer.normalize(answerKey(text), Normalizer.Form.NFD)
        .filterNot { Character.getType(it) == Character.NON_SPACING_MARK.toInt() }

/**
 * [searchKey] for Polish text. Unicode does not decompose *ł* into *l* and a mark, so it needs its own rule.
 * It is not part of [searchKey], because that key is stored in the database.
 */
fun meaningKey(text: String): String = searchKey(text).replace('ł', 'l')
