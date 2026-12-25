package io.github.maershal.spanigation.data.content

/** The text is not a single valid JSON value. [isTrailingText] means valid JSON was followed by something else. */
internal class JsonSyntaxException(
    val path: JsonPath,
    val reasonPl: String,
    val isTrailingText: Boolean,
) : Exception(reasonPl)

/**
 * Checks strict JSON grammar (RFC 8259) and finds repeated object keys.
 *
 * kotlinx.serialization alone is not enough: when reading a JSON tree it keeps the last of
 * two equal keys and accepts some unquoted text.
 *
 * [allowsLoneSurrogates] accepts half of a Unicode pair written as an escape: a pack must not have it, but a backup
 * has to repeat whatever is stored.
 */
internal class StrictJsonScanner(private val text: String, private val allowsLoneSurrogates: Boolean = false) {
    private var position = 0
    private val repeatedKeys = mutableListOf<JsonPath>()

    /** Returns the locations of repeated keys; throws [JsonSyntaxException] on malformed text. */
    fun scan(): List<JsonPath> {
        skipSpaces()
        value(JsonPath.Root, depth = 0)
        skipSpaces()
        if (position < text.length) fail(JsonPath.Root, "Tekst po zakończeniu obiektu JSON", isTrailingText = true)
        return repeatedKeys
    }

    private fun value(path: JsonPath, depth: Int) {
        if (depth > MAX_DEPTH) fail(path, "Zbyt wiele zagnieżdżonych poziomów")
        when (peek()) {
            '{' -> obj(path, depth)
            '[' -> array(path, depth)
            '"' -> string(path)
            't' -> literal(path, "true")
            'f' -> literal(path, "false")
            'n' -> literal(path, "null")
            '-', in '0'..'9' -> number(path)
            null -> fail(path, "Nieoczekiwany koniec tekstu")
            else -> fail(path, "Nieoczekiwany znak")
        }
    }

    private fun obj(path: JsonPath, depth: Int) {
        position++
        skipSpaces()
        if (take('}')) return
        val keys = HashSet<String>()
        do {
            skipSpaces()
            if (peek() != '"') fail(path, "Oczekiwano nazwy pola w cudzysłowie")
            val key = string(path)
            val child = path[key]
            if (!keys.add(key) && repeatedKeys.size < MAX_REPEATED) repeatedKeys += child
            skipSpaces()
            if (!take(':')) fail(child, "Brak dwukropka po nazwie pola")
            skipSpaces()
            value(child, depth + 1)
            skipSpaces()
        } while (take(','))
        if (!take('}')) fail(path, "Oczekiwano przecinka lub }")
    }

    private fun array(path: JsonPath, depth: Int) {
        position++
        skipSpaces()
        if (take(']')) return
        var index = 0
        do {
            skipSpaces()
            value(path[index++], depth + 1)
            skipSpaces()
        } while (take(','))
        if (!take(']')) fail(path, "Oczekiwano przecinka lub ]")
    }

    /** Returns the decoded value, so a key written with escapes equals the same key written plainly. */
    private fun string(path: JsonPath): String {
        position++
        // Nearly every text is plain up to its closing quote, and a backup has over a million of them.
        val start = position
        while (position < text.length && text[position].isPlain()) position++
        if (position < text.length && text[position] == '"') return text.substring(start, position++)
        val decoded = StringBuilder().append(text, start, position)
        while (true) {
            val char = peek() ?: fail(path, "Niezamknięty cudzysłów")
            position++
            when {
                char == '"' -> {
                    if (!allowsLoneSurrogates && hasLoneSurrogate(decoded)) fail(path, "Niepełny znak Unicode")
                    return decoded.toString()
                }
                char < ' ' -> fail(path, "Znak sterujący wewnątrz tekstu")
                char == '\\' -> decoded.append(escape(path))
                else -> decoded.append(char)
            }
        }
    }

    private fun escape(path: JsonPath): Char {
        val char = peek() ?: fail(path, "Niezamknięty cudzysłów")
        position++
        return when (char) {
            '"', '\\', '/' -> char
            'b' -> '\b'
            'f' -> '\u000C'
            'n' -> '\n'
            'r' -> '\r'
            't' -> '\t'
            'u' -> {
                val digits = text.substring(position, minOf(position + 4, text.length))
                if (digits.length < 4 || !digits.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                    fail(path, "Nieprawidłowy kod znaku po \\u")
                }
                position += 4
                digits.toInt(radix = 16).toChar()
            }
            else -> fail(path, "Nieprawidłowy znak po \\")
        }
    }

    private fun number(path: JsonPath) {
        take('-')
        if (!take('0')) digits(path)
        if (take('.')) digits(path)
        if (take('e') || take('E')) {
            if (!take('+')) take('-')
            digits(path)
        }
    }

    private fun digits(path: JsonPath) {
        val start = position
        while (peek() in '0'..'9') position++
        if (position == start) fail(path, "Nieprawidłowa liczba")
    }

    private fun literal(path: JsonPath, expected: String) {
        if (!text.startsWith(expected, position)) fail(path, "Nieoczekiwany znak")
        position += expected.length
    }

    private fun skipSpaces() {
        while (position < text.length && text[position] in " \t\r\n") position++
    }

    /** Neither special in JSON nor half of a Unicode pair. */
    private fun Char.isPlain() = this != '"' && this != '\\' && this >= ' ' && !isSurrogate()

    private fun peek(): Char? = text.getOrNull(position)

    private fun take(char: Char): Boolean {
        if (peek() != char) return false
        position++
        return true
    }

    private fun fail(path: JsonPath, reasonPl: String, isTrailingText: Boolean = false): Nothing {
        val before = text.take(position)
        val line = before.count { it == '\n' } + 1
        val column = before.length - before.lastIndexOf('\n')
        throw JsonSyntaxException(path, "$reasonPl (wiersz $line, kolumna $column).", isTrailingText)
    }

    private companion object {
        /** A valid pack needs five levels; the limit only protects the call stack. */
        const val MAX_DEPTH = 32
        const val MAX_REPEATED = 200
    }
}

internal fun hasLoneSurrogate(text: CharSequence): Boolean {
    var i = 0
    while (i < text.length) {
        val char = text[i++]
        if (char.isLowSurrogate()) return true
        if (char.isHighSurrogate() && (i == text.length || !text[i++].isLowSurrogate())) return true
    }
    return false
}
