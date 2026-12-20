package io.github.maershal.spanigation.data.content

/** Location inside a JSON document, rendered as `exercises[5].formIds[0]` only when a problem is reported. */
internal class JsonPath private constructor(
    private val parent: JsonPath?,
    private val key: String?,
    private val index: Int,
) {
    operator fun get(key: String) = JsonPath(this, key, -1)

    operator fun get(index: Int) = JsonPath(this, null, index)

    /** Keys (String) and indexes (Int) from the root down. */
    val segments: List<Any>
        get() = generateSequence(this) { it.parent }
            .filter { it.parent != null }
            .map { it.key ?: it.index }
            .toList()
            .asReversed()

    override fun toString(): String = buildString {
        for (segment in segments) {
            if (segment is String && plainKey.matches(segment)) {
                if (isNotEmpty()) append('.')
                append(segment)
            } else if (segment is String) {
                append("[\"${segment.shortened()}\"]")
            } else {
                append("[$segment]")
            }
        }
    }

    companion object {
        val Root = JsonPath(null, null, -1)
        private val plainKey = Regex("[A-Za-z0-9_-]{1,64}")
    }
}

/** Keeps reports readable when a broken file contains a very long value. */
internal fun String.shortened(): String = if (length <= 80) this else take(80) + "…"
