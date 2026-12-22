package io.github.maershal.spanigation.data.content

import io.github.maershal.spanigation.domain.content.ContentPackReader
import io.github.maershal.spanigation.domain.content.ContentPackReader.Companion.MAX_BYTES
import io.github.maershal.spanigation.domain.content.IssueCode
import io.github.maershal.spanigation.domain.content.IssueCollector
import io.github.maershal.spanigation.domain.content.PackIssue
import io.github.maershal.spanigation.domain.content.PackResult
import io.github.maershal.spanigation.domain.content.PackStage
import io.github.maershal.spanigation.domain.content.ParsedPack
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromJsonElement

/** Reads exchange format v1 without a network or a schema engine. */
class JsonContentPackReader : ContentPackReader {

    override fun read(input: InputStream): PackResult<ParsedPack> = when (val text = decode(input)) {
        is PackResult.Accepted -> parse(text.value)
        is PackResult.Rejected -> text
    }

    override fun decode(input: InputStream): PackResult<String> {
        val bytes = try {
            readLimited(input)
        } catch (_: IOException) {
            return refuse(IssueCode.READ_FAILED, "Nie udało się odczytać pliku.")
        }
        if (bytes == null) return tooLarge()
        return try {
            // Unlike String(bytes), a decoder reports malformed input instead of replacing it.
            PackResult.Accepted(Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString())
        } catch (_: CharacterCodingException) {
            invalidEncoding()
        }
    }

    override fun read(text: String): PackResult<ParsedPack> = when {
        exceedsLimit(text) -> tooLarge()
        hasLoneSurrogate(text) -> invalidEncoding()
        else -> parse(text)
    }

    private fun parse(markedText: String): PackResult<ParsedPack> {
        // Some Windows editors start UTF-8 files with a byte order mark.
        val text = markedText.removePrefix("\uFEFF")
        val repeatedKeys = try {
            StrictJsonScanner(text).scan()
        } catch (e: JsonSyntaxException) {
            val code = if (e.isTrailingText) IssueCode.TRAILING_TEXT else IssueCode.INVALID_JSON
            return refuse(code, e.reasonPl, e.path.toString())
        }
        val root = Json.parseToJsonElement(text)
        return repeatedKeysRejection(root, repeatedKeys)
            ?: structureRejection(root)
            ?: PackResult.Accepted(ParsedPack(Json.decodeFromJsonElement<PackDto>(root).toDomain()))
    }

    private fun repeatedKeysRejection(root: JsonElement, paths: List<JsonPath>): PackResult.Rejected? {
        val issues = IssueCollector()
        for (path in paths) {
            issues.add(
                IssueCode.DUPLICATE_FIELD, path.toString(), recordId(root, path),
                "Pole występuje w tym obiekcie więcej niż raz.",
            )
        }
        return issues.rejection(PackStage.READING)
    }

    private fun structureRejection(root: JsonElement): PackResult.Rejected? {
        val issues = IssueCollector()
        PackStructureCheck(root, issues).run()
        return issues.rejection(PackStage.STRUCTURE)
    }

    /** Null when there is more than the limit; the rest of the stream is left unread. */
    private fun readLimited(input: InputStream): ByteArray? {
        val result = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val count = input.read(buffer, 0, minOf(buffer.size, MAX_BYTES + 1 - result.size()))
            if (count < 0) return result.toByteArray()
            result.write(buffer, 0, count)
            if (result.size() > MAX_BYTES) return null
        }
    }

    /** Counts UTF-8 bytes without encoding the whole text. */
    private fun exceedsLimit(text: String): Boolean {
        if (text.length > MAX_BYTES) return true
        var bytes = 0
        for (char in text) {
            bytes += when {
                char < '\u0080' -> 1
                // Each half of a surrogate pair accounts for two of its four bytes.
                char < '\u0800' || char.isSurrogate() -> 2
                else -> 3
            }
        }
        return bytes > MAX_BYTES
    }

    private fun tooLarge() = refuse(IssueCode.TOO_LARGE, "Paczka przekracza 5 MiB. Podziel ją na mniejsze części.")

    private fun invalidEncoding() = refuse(IssueCode.INVALID_ENCODING, "Tekst nie jest poprawnie zapisany w UTF-8.")

    private fun refuse(code: IssueCode, messagePl: String, path: String = "") =
        PackResult.Rejected(PackStage.READING, listOf(PackIssue(code, path, recordId = null, messagePl)))
}
