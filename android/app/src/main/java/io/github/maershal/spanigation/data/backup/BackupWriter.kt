package io.github.maershal.spanigation.data.backup

import io.github.maershal.spanigation.domain.backup.BackupCounts
import io.github.maershal.spanigation.domain.backup.BackupHeader
import io.github.maershal.spanigation.domain.backup.StoredPreference
import java.io.OutputStream
import java.io.StringWriter
import java.io.Writer
import java.security.DigestOutputStream
import java.security.MessageDigest

/** Values of the field `kind` that are not names of tables. */
internal object BackupKind {
    const val HEADER = "personal-backup"
    const val SETTINGS = "settings"
    const val GUIDE_PROGRESS = "guide_progress"
    const val END = "end"

    val reserved = setOf(HEADER, SETTINGS, GUIDE_PROGRESS, END)
}

/**
 * Writes a private copy as JSON Lines: one object per line, UTF-8, `\n` after each. Call [header], then the records,
 * then [end]. Nothing is collected in memory, so a record may be longer than what fits there. Does not close [output].
 */
internal class BackupWriter(private val output: OutputStream) {
    private val digest = DigestOutputStream(output, MessageDigest.getInstance("SHA-256"))
    private val lines = digest.bufferedWriter()
    private val counts = linkedMapOf<String, Int>()

    fun header(header: BackupHeader) = lines.line {
        field("kind", BackupKind.HEADER)
        field("backupVersion", BackupHeader.BACKUP_VERSION)
        field("createdAt", header.createdAt.toString())
        field("appVersion", header.appVersion)
        field("isTrial", header.isTrial)
        field("databaseVersion", header.databaseVersion)
        field("gradingVersion", header.gradingVersion)
        field("scheduleVersion", header.scheduleVersion)
    }

    /** [kind] is [BackupKind.SETTINGS] or [BackupKind.GUIDE_PROGRESS]. */
    fun preferences(kind: String, values: Map<String, StoredPreference>) = record(kind) { preferences(values) }

    /** Names a table before its rows, so that an empty one is counted too. */
    fun table(name: String) {
        check(name !in BackupKind.reserved) { "A table has the name of another kind of record" }
        counts[name] = 0
    }

    fun row(table: String, columns: JsonObjectWriter.() -> Unit) = record(table, columns)

    /** Ends the file with the numbers of records and the hash of all lines before this one. */
    fun end(): BackupCounts {
        lines.flush()
        val hash = digest.messageDigest.digest().toHex()
        lines.line {
            field("kind", BackupKind.END)
            obj("counts") { for ((kind, count) in counts) field(kind, count) }
            field("sha256", hash)
        }
        lines.flush()
        return BackupCounts(counts.toMap())
    }

    private fun record(kind: String, payload: JsonObjectWriter.() -> Unit) {
        lines.line {
            field("kind", kind)
            obj("payload", payload)
        }
        counts[kind] = (counts[kind] ?: 0) + 1
    }

    private fun Writer.line(fields: JsonObjectWriter.() -> Unit) {
        JsonObjectWriter(this).write(fields)
        write("\n")
    }

    companion object {
        const val TYPE = "type"
        const val VALUE = "value"
    }
}

/** The payload of [BackupWriter.preferences] alone. [BackupReader.preferences] reads it. */
internal fun preferencesJson(values: Map<String, StoredPreference>): String =
    StringWriter().also { JsonObjectWriter(it).write { preferences(values) } }.toString()

private fun JsonObjectWriter.preferences(values: Map<String, StoredPreference>) {
    for ((name, preference) in values.toSortedMap()) obj(name) { preference(preference) }
}

private fun JsonObjectWriter.preference(preference: StoredPreference) = when (preference) {
    is StoredPreference.StringValue -> typed(PreferenceType.STRING) { field(BackupWriter.VALUE, preference.value) }
    is StoredPreference.BooleanValue -> typed(PreferenceType.BOOLEAN) { field(BackupWriter.VALUE, preference.value) }
    is StoredPreference.IntValue -> typed(PreferenceType.INT) { field(BackupWriter.VALUE, preference.value) }
    is StoredPreference.LongValue -> typed(PreferenceType.LONG) { field(BackupWriter.VALUE, preference.value) }
    is StoredPreference.FloatValue -> {
        check(preference.value.isFinite()) { "JSON has no such number" }
        typed(PreferenceType.FLOAT) { field(BackupWriter.VALUE, preference.value) }
    }
    is StoredPreference.DoubleValue -> {
        check(preference.value.isFinite()) { "JSON has no such number" }
        typed(PreferenceType.DOUBLE) { field(BackupWriter.VALUE, preference.value) }
    }
    is StoredPreference.StringSetValue -> typed(PreferenceType.STRING_SET) { field(BackupWriter.VALUE, preference.value.sorted()) }
}

private fun JsonObjectWriter.typed(type: String, value: JsonObjectWriter.() -> Unit) {
    field(BackupWriter.TYPE, type)
    value()
}

/** Values of the field `type` of a preference. */
internal object PreferenceType {
    const val STRING = "string"
    const val BOOLEAN = "boolean"
    const val INT = "int"
    const val LONG = "long"
    const val FLOAT = "float"
    const val DOUBLE = "double"
    const val STRING_SET = "string_set"
}

/** Writes the fields of one JSON object straight to [out]. */
internal class JsonObjectWriter(private val out: Writer) {
    private var isFirst = true

    fun write(fields: JsonObjectWriter.() -> Unit) {
        out.write("{")
        fields()
        out.write("}")
    }

    fun field(name: String, value: String) = text(name, sequenceOf(value))

    /** The caller makes sure that a number is finite. */
    fun field(name: String, value: Number) {
        name(name)
        out.write(value.toString())
    }

    fun field(name: String, value: Boolean) {
        name(name)
        out.write(value.toString())
    }

    fun field(name: String, values: List<String>) {
        name(name)
        out.write("[")
        values.forEachIndexed { index, value ->
            if (index > 0) out.write(",")
            quoted(sequenceOf(value))
        }
        out.write("]")
    }

    fun nothing(name: String) {
        name(name)
        out.write("null")
    }

    /** One long text that comes in [parts], none of which ends inside a character. */
    fun text(name: String, parts: Sequence<String>) {
        name(name)
        quoted(parts)
    }

    fun obj(name: String, fields: JsonObjectWriter.() -> Unit) {
        name(name)
        JsonObjectWriter(out).write(fields)
    }

    private fun name(name: String) {
        if (!isFirst) out.write(",")
        isFirst = false
        quoted(sequenceOf(name))
        out.write(":")
    }

    private fun quoted(parts: Sequence<String>) {
        out.write("\"")
        parts.forEach(::escaped)
        out.write("\"")
    }

    private fun escaped(part: String) {
        var written = 0
        for (i in part.indices) {
            val escape = escapeOf(part, i) ?: continue
            out.write(part, written, i - written)
            out.write(escape)
            written = i + 1
        }
        out.write(part, written, part.length - written)
    }

    private fun escapeOf(text: String, index: Int): String? {
        val char = text[index]
        return when {
            char == '"' -> "\\\""
            char == '\\' -> "\\\\"
            char == '\n' -> "\\n"
            char == '\r' -> "\\r"
            char == '\t' -> "\\t"
            // Some programs would see a new line in the last two.
            char < ' ' || char == '\u2028' || char == '\u2029' -> code(char)
            // UTF-8 cannot hold half of a pair and would silently replace it.
            char.isHighSurrogate() && text.getOrNull(index + 1)?.isLowSurrogate() != true -> code(char)
            char.isLowSurrogate() && text.getOrNull(index - 1)?.isHighSurrogate() != true -> code(char)
            else -> null
        }
    }

    private fun code(char: Char) = "\\u%04x".format(char.code)
}

internal fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }
