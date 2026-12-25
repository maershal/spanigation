package io.github.maershal.spanigation.data.backup

import io.github.maershal.spanigation.data.content.readSnapshot
import io.github.maershal.spanigation.data.db.AttemptResult
import io.github.maershal.spanigation.data.db.BLOCK_OPERATIONS
import io.github.maershal.spanigation.data.db.BatchOrigin
import io.github.maershal.spanigation.data.db.ChangeEntity
import io.github.maershal.spanigation.data.db.SessionKind
import io.github.maershal.spanigation.data.learning.FilterSnapshot
import io.github.maershal.spanigation.domain.content.CategoryGroup
import io.github.maershal.spanigation.domain.content.ExampleRegister
import io.github.maershal.spanigation.domain.content.Level
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Regularity
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.OccurrencePhase
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.library.PracticeTarget
import io.github.maershal.spanigation.domain.library.RecordSource
import io.github.maershal.spanigation.domain.library.RecordType
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import java.time.DateTimeException
import java.time.ZoneId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * A backup that must not be restored. [problem] names a table and a rule at most: the content of a backup is private
 * and may reach neither the screen nor a log.
 */
internal class DamagedBackupException(problem: String) : Exception(problem)

/**
 * What the columns that store an enum may hold. Some store the name of the constant and some its code, exactly as the
 * entities and `ContentMapping` do. The key is a table with a column, because `kind` means something else in different
 * tables. A column that is not listed passes unchecked, so add every new one here.
 */
internal val ENUM_COLUMNS: Map<Pair<String, String>, Set<String>> = run {
    val categories = VerbCategory.entries.codes { it.code }
    val persons = Person.entries.codes { it.code }
    val itemKinds = ItemKind.entries.codes { it.name }
    val sessionKinds = SessionKind.entries.codes { it.name }
    val answerMethods = AnswerMethod.entries.codes { it.name }
    mapOf(
        ("categories" to "groupName") to CategoryGroup.entries.codes { it.name },
        ("verbs" to "regularity") to Regularity.entries.codes { it.code },
        ("forms" to "category") to categories,
        ("forms" to "person") to persons,
        ("not_applicable" to "category") to categories,
        ("not_applicable" to "person") to persons,
        ("notes" to "category") to categories,
        ("exercises" to "level") to Level.entries.codes { it.name },
        ("build_blocks" to "op") to BLOCK_OPERATIONS,
        ("verb_examples" to "register") to ExampleRegister.entries.codes { it.code },
        ("import_batches" to "origin") to BatchOrigin.entries.codes { it.name },
        ("import_batches" to "trust") to ContentTrust.entries.codes { it.name },
        ("changes" to "recordType") to RecordType.entries.codes { it.name } + ChangeEntity.DECISION,
        ("review_states" to "kind") to itemKinds,
        ("session_occurrences" to "kind") to itemKinds,
        ("attempts" to "kind") to itemKinds,
        ("sessions" to "kind") to sessionKinds,
        ("sessions" to "openKind") to sessionKinds,
        ("sessions" to "answerMethod") to answerMethods,
        ("session_occurrences" to "answerMethod") to answerMethods,
        ("attempts" to "answerMethod") to answerMethods,
        ("session_occurrences" to "phase") to OccurrencePhase.entries.codes { it.name },
        ("attempts" to "result") to AttemptResult.entries.codes { it.name },
        ("practice_exclusions" to "kind") to PracticeTarget.entries.codes { it.name },
    )
}

private fun <T> List<T>.codes(code: (T) -> String): Set<String> = mapTo(mutableSetOf(), code)

/**
 * Checks everything about one row that SQLite would accept and the app could not read. Types, keys and relations are
 * left to `RowLoader` and the database.
 */
internal fun checkRow(table: String, row: JsonObject) {
    for ((column, value) in row) {
        val known = ENUM_COLUMNS[table to column] ?: continue
        if (value != JsonNull && value.textOrNull() !in known) damaged(table, "unknown value in $column")
    }
    when (table) {
        "build_blocks" ->
            if (row.text("op") == "replace" && row.text("replacement") == null) damaged(table, "no replacement")
        "sessions" -> {
            if (row.text("filters")?.let(FilterSnapshot::decodeOrNull) == null) damaged(table, "unreadable filters")
            val openKind = row.text("openKind")
            if (openKind != null && (openKind != row.text("kind") || row.long("endedAt") != null)) {
                damaged(table, "open and ended at once")
            }
        }
        "session_occurrences" -> {
            if (!isListOfTexts(row.text("answerSnapshot"))) damaged(table, "unreadable answers")
            row.text("openBookForms")?.let { if (!isListOfTexts(it)) damaged(table, "unreadable book") }
        }
        "attempts" -> {
            row.text("matchedFormIds")?.let { if (!isListOfTexts(it)) damaged(table, "unreadable forms") }
            if (!isZone(row.text("zoneId"))) damaged(table, "unknown time zone")
            val previous = row.long("previousSeq")
            if (previous != null && previous >= (row.long("seq") ?: 0)) damaged(table, "wrong order")
        }
        "changes" -> if (row.text("recordType") != ChangeEntity.DECISION) {
            val type = RecordType.valueOf(row.text("recordType") ?: damaged(table, "no type"))
            if (row.text("after") == null) damaged(table, "no new version")
            for (column in listOf("before", "after")) {
                row.text(column)?.let { if (!isSnapshot(type, it)) damaged(table, "unreadable version") }
            }
        }
    }
}

internal fun damaged(table: String, problem: String): Nothing = throw DamagedBackupException("$table: $problem")

/** The text itself, or null for anything else, also for a number. */
internal fun JsonElement?.textOrNull(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

/** A whole number written as one. `1.0`, `1e3`, `true` and `"1"` are none. */
internal fun JsonElement?.wholeNumberOrNull(): Long? =
    (this as? JsonPrimitive)?.takeIf { !it.isString }?.content?.toLongOrNull()

private fun JsonObject.text(column: String) = this[column].textOrNull()

private fun JsonObject.long(column: String) = this[column].wholeNumberOrNull()

private fun isListOfTexts(text: String?): Boolean = text != null && try {
    (Json.parseToJsonElement(text) as? JsonArray)?.all { it.textOrNull() != null } == true
} catch (_: IllegalArgumentException) {
    false
}

private fun isZone(id: String?): Boolean = id != null && try {
    ZoneId.of(id)
    true
} catch (_: DateTimeException) {
    false
}

private fun isSnapshot(type: RecordType, text: String): Boolean = try {
    readSnapshot(type, text) { RecordSource(it, titlePl = "", source = "", isManual = false) }
    true
} catch (_: IllegalArgumentException) {
    false
} catch (_: IllegalStateException) {
    false
} catch (_: NoSuchElementException) {
    false
}
