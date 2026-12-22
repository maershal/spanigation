package io.github.maershal.spanigation.domain.content

import java.io.InputStream

/** Turns an exchange file into a [ParsedPack]. Blocking, so call it off the main thread. */
interface ContentPackReader {
    /** Reads at most [MAX_BYTES] of UTF-8 text and does not close [input]. The text may be anything. */
    fun decode(input: InputStream): PackResult<String>

    /** [decode] and [read] in one step. */
    fun read(input: InputStream): PackResult<ParsedPack>

    /** For text that is already in memory. The same limit applies, counted in UTF-8 bytes. */
    fun read(text: String): PackResult<ParsedPack>

    companion object {
        const val MAX_BYTES = 5 * 1024 * 1024
    }
}

/** A pack with a correct shape whose IDs, references and builds have not been checked yet. */
data class ParsedPack(val content: ContentPack)

/** A pack that passed every automatic check. This does not mean a person approved its language. */
data class ValidPack(val content: ContentPack)
