package io.github.maershal.spanigation.data.backup

import io.github.maershal.spanigation.data.content.JsonSyntaxException
import io.github.maershal.spanigation.data.content.StrictJsonScanner
import io.github.maershal.spanigation.domain.backup.BackupCounts
import io.github.maershal.spanigation.domain.backup.BackupHeader
import io.github.maershal.spanigation.domain.backup.BackupProblem
import io.github.maershal.spanigation.domain.backup.StoredPreference
import java.io.InputStream
import java.security.MessageDigest
import java.time.DateTimeException
import java.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal sealed interface BackupRecord {
    data class Settings(val values: Map<String, StoredPreference>) : BackupRecord

    data class GuideProgress(val values: Map<String, StoredPreference>) : BackupRecord

    /** Values are [Long], [String] or null. Whether the table and its columns exist is for the caller to check. */
    data class Row(val table: String, val values: Map<String, Any?>) : BackupRecord
}

internal sealed interface BackupReading {
    /** The file is complete and unchanged. Whether its rows make sense together is another question. */
    data class Valid(val header: BackupHeader, val counts: BackupCounts) : BackupReading

    /** [line] counts from 1. */
    data class Damaged(val problem: BackupProblem, val line: Int) : BackupReading
}

/** Reads a private copy line by line, so only one record has to fit in memory. */
internal class BackupReader {
    /**
     * Gives every record to [onRecord] as soon as it is read, which is before the hash at the end of the file is known.
     * So trust them only after [BackupReading.Valid]. [onHeader] comes before them all. Throws [java.io.IOException] when [input] breaks; does not close it.
     */
    fun read(input: InputStream, onHeader: (BackupHeader) -> Unit = {}, onRecord: (BackupRecord) -> Unit = {}): BackupReading {
        val lines = LineReader(input)
        return try {
            read(lines, onHeader, onRecord)
        } catch (e: DamagedBackupException) {
            BackupReading.Damaged(e.problem, lines.number)
        }
    }

    /** Reads what [preferencesJson] has written. */
    fun preferences(text: String): Map<String, StoredPreference> =
        (Json.parseToJsonElement(text) as JsonObject).mapValues { preference(it.value) }

    private fun read(
        lines: LineReader,
        onHeader: (BackupHeader) -> Unit,
        onRecord: (BackupRecord) -> Unit,
    ): BackupReading.Valid {
        if (!lines.next()) damaged(BackupProblem.NOT_A_BACKUP)
        val header = header(lines)
        onHeader(header)
        val digest = MessageDigest.getInstance("SHA-256")
        lines.addTo(digest)
        val counts = mutableMapOf<String, Int>()
        while (lines.next()) {
            val line = lines.json()
            val kind = line.string("kind") ?: damaged(BackupProblem.MALFORMED_LINE)
            if (kind == BackupKind.END) {
                checkEnd(line, digest, counts, lines)
                return BackupReading.Valid(header, BackupCounts(line.counts()))
            }
            lines.addTo(digest)
            if (kind == BackupKind.HEADER) damaged(BackupProblem.REPEATED_RECORD)
            val payload = line["payload"] as? JsonObject ?: damaged(BackupProblem.MALFORMED_LINE)
            val count = counts.merge(kind, 1, Int::plus) ?: 1
            if (count > 1 && kind in BackupKind.reserved) damaged(BackupProblem.REPEATED_RECORD)
            onRecord(
                when (kind) {
                    BackupKind.SETTINGS -> BackupRecord.Settings(payload.mapValues { preference(it.value) })
                    BackupKind.GUIDE_PROGRESS -> BackupRecord.GuideProgress(payload.mapValues { preference(it.value) })
                    else -> BackupRecord.Row(kind, payload.mapValues { column(it.value) })
                },
            )
        }
        damaged(BackupProblem.NO_END)
    }

    private fun header(lines: LineReader): BackupHeader {
        val line = try {
            lines.json()
        } catch (e: DamagedBackupException) {
            // Any other file fails here, and its owner needs to know no more than that.
            damaged(if (e.problem == BackupProblem.LINE_TOO_LONG) e.problem else BackupProblem.NOT_A_BACKUP)
        }
        if (line.string("kind") != BackupKind.HEADER) damaged(BackupProblem.NOT_A_BACKUP)
        // First of all, because another version may have other fields.
        val version = line.int("backupVersion") ?: damaged(BackupProblem.MALFORMED_LINE)
        if (version != BackupHeader.BACKUP_VERSION) damaged(BackupProblem.UNSUPPORTED_VERSION)
        return BackupHeader(
            createdAt = line.string("createdAt")?.toInstantOrNull() ?: damaged(BackupProblem.MALFORMED_LINE),
            appVersion = line.string("appVersion") ?: damaged(BackupProblem.MALFORMED_LINE),
            isTrial = line["isTrial"]?.toBooleanOrNull() ?: damaged(BackupProblem.MALFORMED_LINE),
            databaseVersion = line.int("databaseVersion") ?: damaged(BackupProblem.MALFORMED_LINE),
            gradingVersion = line.int("gradingVersion") ?: damaged(BackupProblem.MALFORMED_LINE),
            scheduleVersion = line.int("scheduleVersion") ?: damaged(BackupProblem.MALFORMED_LINE),
        )
    }

    private fun checkEnd(end: JsonObject, digest: MessageDigest, found: Map<String, Int>, lines: LineReader) {
        val counts = end.counts()
        val hash = end.string("sha256") ?: damaged(BackupProblem.MALFORMED_LINE)
        if (lines.hasMore()) damaged(BackupProblem.TEXT_AFTER_END)
        if (hash != digest.digest().toHex()) damaged(BackupProblem.WRONG_HASH)
        // Empty tables have a count, but no records.
        if (counts.filterValues { it != 0 } != found) damaged(BackupProblem.WRONG_COUNTS)
        if (BackupKind.SETTINGS !in found) damaged(BackupProblem.NO_SETTINGS)
    }

    private fun JsonObject.counts(): Map<String, Int> {
        val counts = this["counts"] as? JsonObject ?: damaged(BackupProblem.MALFORMED_LINE)
        return counts.mapValues { it.value.toIntOrNull()?.takeIf { count -> count >= 0 } ?: damaged(BackupProblem.MALFORMED_LINE) }
    }

    private fun column(value: JsonElement): Any? = when {
        value is JsonNull -> null
        value is JsonPrimitive && value.isString -> value.content
        else -> value.toLongOrNull() ?: damaged(BackupProblem.MALFORMED_LINE)
    }

    private fun preference(element: JsonElement): StoredPreference {
        val value = (element as? JsonObject)?.takeIf { it.keys == PREFERENCE_KEYS }?.get(BackupWriter.VALUE)
        return when (value?.let { element.string(BackupWriter.TYPE) }) {
            PreferenceType.STRING -> value.toStringOrNull()?.let(StoredPreference::StringValue)
            PreferenceType.BOOLEAN -> value.toBooleanOrNull()?.let(StoredPreference::BooleanValue)
            PreferenceType.INT -> value.toIntOrNull()?.let(StoredPreference::IntValue)
            PreferenceType.LONG -> value.toLongOrNull()?.let(StoredPreference::LongValue)
            PreferenceType.FLOAT ->
                value.number()?.toFloatOrNull()?.takeIf { it.isFinite() }?.let(StoredPreference::FloatValue)
            PreferenceType.DOUBLE ->
                value.number()?.toDoubleOrNull()?.takeIf { it.isFinite() }?.let(StoredPreference::DoubleValue)
            PreferenceType.STRING_SET -> stringSet(value)?.let(StoredPreference::StringSetValue)
            else -> null
        } ?: damaged(BackupProblem.MALFORMED_PREFERENCES)
    }

    private fun stringSet(value: JsonElement): Set<String>? {
        val texts = (value as? JsonArray)?.map { it.toStringOrNull() ?: return null } ?: return null
        return texts.toSet().takeIf { it.size == texts.size }
    }

    private fun LineReader.json(): JsonObject = try {
        val text = text()
        if (StrictJsonScanner(text, allowsLoneSurrogates = true).scan().isNotEmpty()) damaged(BackupProblem.MALFORMED_LINE)
        Json.parseToJsonElement(text) as? JsonObject ?: damaged(BackupProblem.MALFORMED_LINE)
    } catch (_: JsonSyntaxException) {
        damaged(if (isWhole) BackupProblem.MALFORMED_LINE else BackupProblem.CUT_LINE)
    } catch (_: CharacterCodingException) {
        damaged(if (isWhole) BackupProblem.MALFORMED_LINE else BackupProblem.CUT_LINE)
    }

    private fun JsonObject.string(name: String) = this[name]?.toStringOrNull()

    private fun JsonObject.int(name: String) = this[name]?.toIntOrNull()

    private fun JsonElement.toStringOrNull() = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

    /** Text that is neither quoted nor null: a number or a boolean. */
    private fun JsonElement.number() = (this as? JsonPrimitive)?.takeIf { !it.isString && it !is JsonNull }?.content

    private fun JsonElement.toBooleanOrNull() = number()?.toBooleanStrictOrNull()

    private fun JsonElement.toIntOrNull() = number()?.toIntOrNull()

    private fun JsonElement.toLongOrNull() = number()?.toLongOrNull()

    private fun String.toInstantOrNull() = try {
        Instant.parse(this)
    } catch (_: DateTimeException) {
        null
    }

    companion object {
        /** A saved pack takes up to 5 MiB and escaping can double it. */
        const val MAX_LINE_BYTES = 16 * 1024 * 1024
        private val PREFERENCE_KEYS = setOf(BackupWriter.TYPE, BackupWriter.VALUE)
    }
}

private class DamagedBackupException(val problem: BackupProblem) : Exception()

private fun damaged(problem: BackupProblem): Nothing = throw DamagedBackupException(problem)

/** Splits bytes, not characters, because the hash is counted from bytes. */
private class LineReader(private val input: InputStream) {
    private val block = ByteArray(BLOCK)
    private var blockStart = 0
    private var blockEnd = 0
    private var line = ByteArray(BLOCK)
    private var length = 0

    /** The number of the last line, from 1. */
    var number = 0
        private set

    /** False for a last line without `\n`. */
    var isWhole = false
        private set

    /** Returns false at the end of the file. */
    fun next(): Boolean {
        if (!hasMore()) return false
        number++
        length = 0
        isWhole = false
        // One huge record must not take its memory until the end of the file.
        if (line.size > KEPT) line = ByteArray(BLOCK)
        while (!isWhole && hasMore()) {
            var end = blockStart
            while (end < blockEnd && block[end] != NEW_LINE) end++
            isWhole = end < blockEnd
            append(end - blockStart)
            blockStart = if (isWhole) end + 1 else end
        }
        return true
    }

    fun hasMore(): Boolean {
        while (blockStart == blockEnd) {
            val read = input.read(block)
            if (read < 0) return false
            blockStart = 0
            blockEnd = read
        }
        return true
    }

    fun text(): String = line.decodeToString(0, length, throwOnInvalidSequence = true)

    fun addTo(digest: MessageDigest) {
        digest.update(line, 0, length)
        if (isWhole) digest.update(NEW_LINE)
    }

    private fun append(count: Int) {
        if (length + count > BackupReader.MAX_LINE_BYTES) damaged(BackupProblem.LINE_TOO_LONG)
        if (length + count > line.size) line = line.copyOf(maxOf(length + count, minOf(line.size * 2, BackupReader.MAX_LINE_BYTES)))
        block.copyInto(line, length, blockStart, blockStart + count)
        length += count
    }

    private companion object {
        const val NEW_LINE = '\n'.code.toByte()
        const val BLOCK = 64 * 1024
        const val KEPT = 1024 * 1024
    }
}
