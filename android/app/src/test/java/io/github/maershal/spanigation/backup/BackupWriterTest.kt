package io.github.maershal.spanigation.backup

import io.github.maershal.spanigation.data.backup.BackupKind
import io.github.maershal.spanigation.data.backup.BackupReading
import io.github.maershal.spanigation.data.backup.BackupRecord
import io.github.maershal.spanigation.domain.backup.StoredPreference
import io.github.maershal.spanigation.domain.backup.StoredPreference.BooleanValue
import io.github.maershal.spanigation.domain.backup.StoredPreference.DoubleValue
import io.github.maershal.spanigation.domain.backup.StoredPreference.FloatValue
import io.github.maershal.spanigation.domain.backup.StoredPreference.IntValue
import io.github.maershal.spanigation.domain.backup.StoredPreference.LongValue
import io.github.maershal.spanigation.domain.backup.StoredPreference.StringSetValue
import io.github.maershal.spanigation.domain.backup.StoredPreference.StringValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupWriterTest {
    /** Ends with halves of Unicode pairs, which UTF-8 cannot hold. */
    private val hardText = "\" \\ / \n \r \t \u0000 \u001f \u007f \u2028 \u2029 ñ á „” 😀 \uD83D \uDE00\uD83D"

    @Test
    fun fileLooksAsAgreed() {
        val lines = smallBackup().split("\n")
        val hash = sha256(lines.take(4).joinToString("") { "$it\n" })
        assertEquals(
            listOf(
                """{"kind":"personal-backup","backupVersion":1,"createdAt":"2026-12-25T13:30:00Z","appVersion":"0.1.0-debug",""" +
                    """"isTrial":true,"databaseVersion":7,"gradingVersion":2,"scheduleVersion":1}""",
                """{"kind":"settings","payload":{"theme":{"type":"string","value":"DARK"}}}""",
                """{"kind":"guide_progress","payload":{"read_ids":{"type":"string_set","value":["por-vs-para"]}}}""",
                """{"kind":"verbs","payload":{"id":"tener","rank":null,"revision":1}}""",
                """{"kind":"end","counts":{"settings":1,"guide_progress":1,"drafts":0,"verbs":1},"sha256":"$hash"}""",
                "",
            ),
            lines,
        )
    }

    @Test
    fun everyTypeOfPreferenceComesBack() {
        val values = mapOf(
            "string" to StringValue(hardText),
            "boolean" to BooleanValue(false),
            "int" to IntValue(Int.MIN_VALUE),
            "long" to LongValue(Long.MAX_VALUE),
            "float" to FloatValue(1.25f),
            "small" to FloatValue(Float.MIN_VALUE),
            "tenth" to FloatValue(0.1f),
            "double" to DoubleValue(-Double.MAX_VALUE),
            "none" to StringSetValue(emptySet()),
            "set" to StringSetValue(setOf("ser-vs-estar", hardText, "por-vs-para")),
        )
        val text = written { preferences(BackupKind.SETTINGS, values) }
        assertTrue(text, """"none":{"type":"string_set","value":[]}""" in text)
        assertTrue(text, text.indexOf("por-vs-para") < text.indexOf("ser-vs-estar"))
        val result = read(text)
        assertEquals(BackupReading.Valid::class, result.reading::class)
        assertEquals(listOf(BackupRecord.Settings(values)), result.records)
    }

    @Test
    fun numbersThatJsonLacksAreRefused() {
        val wrong: List<StoredPreference> =
            listOf(FloatValue(Float.NaN), FloatValue(Float.POSITIVE_INFINITY), DoubleValue(Double.NEGATIVE_INFINITY))
        for (value in wrong) {
            assertThrows(IllegalStateException::class.java) {
                written { preferences(BackupKind.SETTINGS, mapOf("key" to value)) }
            }
        }
    }

    @Test
    fun textInPartsIsOneLine() {
        val parts = listOf("one 😀", "", hardText, "\u2028two\n")
        val text = written {
            preferences(BackupKind.SETTINGS, emptyMap())
            table("drafts")
            row("drafts") { text("content", parts.asSequence()) }
        }
        val lines = text.trimEnd().split("\n", "\r", "\u2028", "\u2029")
        assertEquals("One record, one line, whatever counts as the end of a line", 4, lines.size)
        val row = read(text).records.last() as BackupRecord.Row
        assertEquals(parts.joinToString(""), row.values["content"])
    }

    @Test
    fun tableCannotPretendToBeAnotherRecord() {
        for (name in listOf("settings", "guide_progress", "end", "personal-backup")) {
            assertThrows(IllegalStateException::class.java) { written { table(name) } }
        }
    }
}
