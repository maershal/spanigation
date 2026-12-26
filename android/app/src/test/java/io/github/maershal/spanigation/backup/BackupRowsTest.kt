package io.github.maershal.spanigation.backup

import io.github.maershal.spanigation.data.backup.BackupReader
import io.github.maershal.spanigation.data.backup.ENUM_COLUMNS
import io.github.maershal.spanigation.data.backup.UnfitBackupException
import io.github.maershal.spanigation.data.backup.checkPreferences
import io.github.maershal.spanigation.data.backup.checkRow
import io.github.maershal.spanigation.data.backup.preferencesJson
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.domain.backup.StoredPreference.BooleanValue
import io.github.maershal.spanigation.domain.backup.StoredPreference.DoubleValue
import io.github.maershal.spanigation.domain.backup.StoredPreference.FloatValue
import io.github.maershal.spanigation.domain.backup.StoredPreference.IntValue
import io.github.maershal.spanigation.domain.backup.StoredPreference.LongValue
import io.github.maershal.spanigation.domain.backup.StoredPreference.StringSetValue
import io.github.maershal.spanigation.domain.backup.StoredPreference.StringValue
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rules for single rows of a backup. Every row here is made up. */
class BackupRowsTest {
    @Test
    fun columnsStoreEitherNamesOrCodes() {
        accepts("verbs", """{"regularity": "irregular"}""")
        accepts("verbs", """{"regularity": null}""")
        refuses("verbs", """{"regularity": "IRREGULAR"}""")
        accepts("forms", """{"category": "ind.pret", "person": "1sg"}""")
        refuses("forms", """{"category": "PRETERITE", "person": "1sg"}""")
        refuses("forms", """{"category": "ind.pret", "person": "FIRST_SINGULAR"}""")
        accepts("session_occurrences", occurrence("answerMethod" to "SPOKEN"))
        refuses("session_occurrences", occurrence("answerMethod" to "spoken"))
        accepts("build_blocks", """{"op": "keep", "text": "habl", "replacement": null}""")
        refuses("build_blocks", """{"op": "KEEP", "text": "habl", "replacement": null}""")
        refuses("build_blocks", """{"op": "replace", "text": "o", "replacement": null}""")
        accepts("changes", """{"recordType": "DECISION", "before": null, "after": "KEEP_MINE"}""")
        refuses("changes", """{"recordType": "decision", "before": null, "after": "KEEP_MINE"}""")
    }

    @Test
    fun theSameColumnMeansSomethingElseInAnotherTable() {
        accepts("practice_exclusions", """{"kind": "VERB", "itemId": "tener"}""")
        refuses("attempts", attempt("kind" to "VERB"))
        accepts("attempts", attempt("kind" to "EXERCISE"))
        refuses("practice_exclusions", """{"kind": "EXERCISE", "itemId": "tener"}""")
        accepts("table_of_the_future", """{"kind": "VERB"}""")
    }

    /** A number in a column of names must not pass only because it looks the same when printed. */
    @Test
    fun numberIsNeverAKnownName() = refuses("attempts", """{"result": 1}""")

    @Test
    fun gradesNeedReadableDetails() {
        accepts("attempts", attempt())
        accepts("attempts", attempt("matchedFormIds" to """["tener.pres.1sg"]"""))
        refuses("attempts", attempt("matchedFormIds" to "tener.pres.1sg"))
        refuses("attempts", attempt("matchedFormIds" to "[1]"))
        refuses("attempts", attempt("result" to "PERFECT"))
        refuses("attempts", attempt("zoneId" to "Europe/Atlantis"))
        accepts("attempts", """{"seq": 5, "zoneId": "UTC", "previousSeq": 4}""")
        refuses("attempts", """{"seq": 5, "zoneId": "UTC", "previousSeq": 5}""")
    }

    @Test
    fun roundsAreOpenOrEnded() {
        fun session(open: String, ended: String, filters: String = "{}") =
            """{"kind": "PRACTICE", "openKind": $open, "endedAt": $ended, "filters": "$filters"}"""
        accepts("sessions", session("\"PRACTICE\"", "null"))
        accepts("sessions", session("null", "7"))
        refuses("sessions", session("\"PRACTICE\"", "7"))
        refuses("sessions", session("\"QUIZ\"", "null"))
        refuses("sessions", session("null", "7", filters = "{"))
        refuses("sessions", session("null", "7", filters = """{\"categories\": [\"ind.unknown\"]}"""))
    }

    @Test
    fun questionsNeedReadableAnswers() {
        accepts("session_occurrences", occurrence())
        accepts("session_occurrences", occurrence("openBookForms" to "[]"))
        refuses("session_occurrences", occurrence("openBookForms" to "{}"))
        refuses("session_occurrences", occurrence("answerSnapshot" to "[null]"))
        refuses("session_occurrences", occurrence("answerSnapshot" to "["))
    }

    @Test
    fun savedSetsAndListsMustBeReadable() {
        fun set(vararg changes: Pair<String, String>) = with(
            """{"id": "a", "name": "Na zajęcia", "filterJson": "{}", "answerMethod": null, "questionCount": null, "updatedAt": 1}""", changes,
        )
        accepts("saved_sets", set())
        accepts("saved_sets", set("answerMethod" to "SPOKEN", "filterJson" to """{"verbIds":["tener"],"changeKinds":["STEM"]}"""))
        refuses("saved_sets", set("answerMethod" to "INVALID"))
        refuses("saved_sets", set("filterJson" to "{"))
        refuses("saved_sets", set("filterJson" to """{"changeKinds":["stem"]}"""))
        accepts("saved_sets", """{"filterJson": "{}", "questionCount": 15}""")
        refuses("saved_sets", """{"filterJson": "{}", "questionCount": 0}""")
        accepts("verb_lists", """{"verbIdsJson": "[\"tener\"]"}""")
        accepts("verb_lists", """{"verbIdsJson": "[]"}""")
        refuses("verb_lists", """{"verbIdsJson": "[1]"}""")
        refuses("verb_lists", """{"verbIdsJson": "tener"}""")
    }

    @Test
    fun changesNeedReadableVersions() {
        fun change(after: String) = JsonObject(
            Json.parseToJsonElement("""{"recordType": "VERB", "before": null}""").jsonObject +
                ("after" to Json.parseToJsonElement(Json.encodeToString(after))),
        ).toString()
        val record = """"record": {"id": "tener", "lemma": "tener", "pl": "mieć"}"""
        accepts("changes", change("""{"version": 1, "revision": 1, "active": true, "batchId": 1, $record}"""))
        refuses("changes", change("""{"version": 2, "revision": 1, "active": true, "batchId": 1, $record}"""))
        refuses("changes", change("""{"version": 1, "revision": 1, "active": true, "batchId": 1, "record": {}}"""))
        refuses("changes", change("""{"version": 1, "revision": 1, "active": true, $record}"""))
        refuses("changes", """{"recordType": "VERB", "before": null, "after": null}""")
    }

    /** Catches a renamed column and a list entry with a typing mistake, which would silently check nothing. */
    @Test
    fun everyListedColumnIsInTheSchema() {
        val columns = schemaColumns()
        assertEquals(emptySet<Any>(), ENUM_COLUMNS.keys - columns.keys)
        for (column in ENUM_COLUMNS.keys) assertEquals("$column", "TEXT", columns[column])
        assertTrue("The backup handles these two types", columns.values.toSet() == setOf("INTEGER", "TEXT"))
    }

    /** A new column named like one with an enum is most likely one too. */
    @Test
    fun columnsWithUsualNamesOfEnumsAreListed() {
        val names = ENUM_COLUMNS.keys.mapTo(mutableSetOf()) { it.second }
        assertEquals(emptySet<Any>(), schemaColumns().keys.filterTo(mutableSetOf()) { it.second in names } - ENUM_COLUMNS.keys - NOT_ENUMS)
    }

    @Test
    fun knownPreferencesKeepTheirTypes() {
        checkPreferences(emptyMap(), emptyMap())
        checkPreferences(
            mapOf("round_size" to IntValue(15), "speech_rate" to FloatValue(1f), "key_of_the_future" to LongValue(1)),
            mapOf("read_ids" to StringSetValue(setOf("ser-vs-estar"))),
        )
        for (settings in listOf("round_size" to StringValue("15"), "practice_set" to IntValue(1), "speech_rate" to DoubleValue(1.0))) {
            assertThrows("$settings", UnfitBackupException::class.java) { checkPreferences(mapOf(settings), emptyMap()) }
        }
        assertThrows(UnfitBackupException::class.java) {
            checkPreferences(emptyMap(), mapOf("read_ids" to StringValue("ser-vs-estar")))
        }
    }

    /** The text that waits in the database between the two halves of a restore. */
    @Test
    fun waitingPreferencesComeBackWithTheirTypes() {
        val values = mapOf(
            "a" to StringValue("\"ż\\\n\u2028"), "b" to BooleanValue(true), "c" to IntValue(-1), "d" to LongValue(Long.MAX_VALUE),
            "e" to FloatValue(0.75f), "f" to DoubleValue(0.1), "g" to StringSetValue(setOf("y", "x")), "h" to StringSetValue(emptySet()),
        )
        assertEquals(values, BackupReader().preferences(preferencesJson(values)))
        assertEquals(emptyMap<String, Any>(), BackupReader().preferences(preferencesJson(emptyMap())))
    }

    private fun schemaColumns(): Map<Pair<String, String>, String> {
        val schema = File(System.getProperty("spanigation.repository"), "$SCHEMAS/${SpanigationDatabase.VERSION}.json").readText()
        val entities = Json.parseToJsonElement(schema).jsonObject.getValue("database").jsonObject.getValue("entities").jsonArray
        return entities.map { it.jsonObject }.flatMap { entity ->
            entity.getValue("fields").jsonArray.map { it.jsonObject }.map { field ->
                (entity.text("tableName") to field.text("columnName")) to field.text("affinity")
            }
        }.toMap()
    }

    private fun JsonObject.text(name: String) = getValue(name).jsonPrimitive.content

    private fun attempt(vararg changes: Pair<String, String>) = with(
        """{"seq": 5, "kind": "FORM", "result": "CORRECT", "answerMethod": "TYPED", "zoneId": "Europe/Warsaw",
            "previousSeq": null, "matchedFormIds": null}""",
        changes,
    )

    private fun occurrence(vararg changes: Pair<String, String>) = with(
        """{"kind": "FORM", "phase": "QUESTION", "answerMethod": "TYPED", "answerSnapshot": "[\"tengo\"]", "openBookForms": null}""",
        changes,
    )

    private fun with(row: String, changes: Array<out Pair<String, String>>) = JsonObject(
        Json.parseToJsonElement(row).jsonObject +
            changes.map { (name, text) -> name to Json.parseToJsonElement(Json.encodeToString(text)) },
    ).toString()

    private fun accepts(table: String, row: String) = checkRow(
        table,
        Json.parseToJsonElement(row).jsonObject.mapValues { (_, value) ->
            value.jsonPrimitive.let { if (it.isString) it.content else it.longOrNull }
        },
    )

    private fun refuses(table: String, row: String) {
        assertThrows("$table: $row", UnfitBackupException::class.java) { accepts(table, row) }
    }

    private companion object {
        const val SCHEMAS = "android/app/schemas/io.github.maershal.spanigation.data.db.SpanigationDatabase"

        /** Its foreign key leads to `notes.category`, which is checked. */
        val NOT_ENUMS = setOf("note_examples" to "category")
    }
}
