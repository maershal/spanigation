package io.github.maershal.spanigation.backup

import io.github.maershal.spanigation.data.backup.BackupReader
import io.github.maershal.spanigation.data.backup.BackupReading
import io.github.maershal.spanigation.data.backup.BackupRecord
import io.github.maershal.spanigation.domain.backup.BackupCounts
import io.github.maershal.spanigation.domain.backup.BackupProblem
import io.github.maershal.spanigation.domain.backup.StoredPreference
import java.io.IOException
import java.io.InputStream
import java.io.SequenceInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupReaderTest {
    private val good = smallBackup()

    private fun assertDamaged(problem: BackupProblem, text: String, line: Int? = null) {
        val reading = read(text).reading
        assertEquals(problem, (reading as? BackupReading.Damaged)?.problem)
        if (line != null) assertEquals(line, (reading as BackupReading.Damaged).line)
    }

    @Test
    fun goodFileGivesItsHeaderRecordsAndCounts() {
        val result = read(good)
        val counts = mapOf("settings" to 1, "guide_progress" to 1, "drafts" to 0, "verbs" to 1)
        assertEquals(BackupReading.Valid(testHeader, BackupCounts(counts)), result.reading)
        assertEquals(
            listOf(
                BackupRecord.Settings(mapOf("theme" to StoredPreference.StringValue("DARK"))),
                BackupRecord.GuideProgress(mapOf("read_ids" to StoredPreference.StringSetValue(setOf("por-vs-para")))),
                BackupRecord.Row("verbs", mapOf("id" to "tener", "rank" to null, "revision" to 1L)),
            ),
            result.records,
        )
    }

    @Test
    fun olderFileMayLackGuidesButNoFileMayHaveThemTwice() {
        val counts = mapOf("settings" to 1, "drafts" to 0, "verbs" to 1)
        assertEquals(BackupReading.Valid(testHeader, BackupCounts(counts)), read(smallBackup(hasGuides = false)).reading)

        val settings = """{"kind":"settings","payload":{}}"""
        val guides = """{"kind":"guide_progress","payload":{}}"""
        assertDamaged(
            BackupProblem.REPEATED_RECORD,
            backupOf(listOf(settings, guides, guides), """{"settings":1,"guide_progress":2}"""), line = 4,
        )
        assertDamaged(BackupProblem.REPEATED_RECORD, backupOf(listOf(settings, settings), """{"settings":2}"""))
        assertDamaged(BackupProblem.NO_SETTINGS, backupOf(listOf(guides), """{"guide_progress":1}"""))
    }

    @Test
    fun cutFileIsNeverComplete() {
        assertDamaged(BackupProblem.CUT_LINE, good.take(good.indexOf("tener")), line = 4)
        assertDamaged(BackupProblem.NO_END, good.take(good.indexOf("""{"kind":"end"""")))
        // Every other place, in the end as well. Without the very last new line nothing is missing.
        for (length in 0 until good.length - 1) {
            assertEquals("$length", BackupReading.Damaged::class, read(good.take(length)).reading::class)
        }
    }

    @Test
    fun changesAreFound() {
        assertDamaged(BackupProblem.WRONG_HASH, good.replace("tener", "tenar"))
        assertDamaged(BackupProblem.WRONG_COUNTS, good.replace(""""verbs":1""", """"verbs":2"""))
        assertDamaged(BackupProblem.WRONG_COUNTS, good.replace(""""drafts":0""", """"drafts":1"""))
        assertDamaged(BackupProblem.TEXT_AFTER_END, "$good{}\n")
        assertDamaged(BackupProblem.TEXT_AFTER_END, "$good\n")
    }

    @Test
    fun otherFilesAndNewerVersionsAreNamed() {
        for (other in listOf("", "\n", "text", "[]\n", """{"schemaVersion":1}""", """{"kind":"verbs","payload":{}}""" + "\n")) {
            assertDamaged(BackupProblem.NOT_A_BACKUP, other)
        }
        assertDamaged(BackupProblem.UNSUPPORTED_VERSION, good.replace(""""backupVersion":1""", """"backupVersion":2"""))
        // A newer header may look different.
        assertDamaged(BackupProblem.UNSUPPORTED_VERSION, """{"kind":"personal-backup","backupVersion":2}""" + "\n")
        assertDamaged(BackupProblem.MALFORMED_LINE, good.replace("2026-12-25T13:30:00Z", "yesterday"))
    }

    @Test
    fun endlessLineIsNotCollected() {
        val start = good.lineSequence().first() + "\n" + """{"kind":"drafts","payload":{"content":""""
        val endless = object : InputStream() {
            override fun read() = 'a'.code
        }
        val input = SequenceInputStream(start.encodeToByteArray().inputStream(), endless)
        assertEquals(BackupReading.Damaged(BackupProblem.LINE_TOO_LONG, line = 2), BackupReader().read(input))
    }

    @Test
    fun longestLineIsRead() {
        fun file(bytes: Int): String {
            val frame = """{"kind":"drafts","payload":{"content":""}}"""
            val draft = frame.replace("\"\"", "\"" + "a".repeat(bytes - frame.length) + "\"")
            return backupOf(listOf("""{"kind":"settings","payload":{}}""", draft), """{"settings":1,"drafts":1}""")
        }
        assertEquals(BackupReading.Valid::class, read(file(BackupReader.MAX_LINE_BYTES)).reading::class)
        assertDamaged(BackupProblem.LINE_TOO_LONG, file(BackupReader.MAX_LINE_BYTES + 1))
    }

    @Test
    fun rowsHoldOnlyWholeNumbersTextsAndNulls() {
        for (value in listOf("1.5", "1e3", "true", "[]", "{}", "9223372036854775808")) {
            val row = """{"kind":"verbs","payload":{"id":$value}}"""
            assertDamaged(BackupProblem.MALFORMED_LINE, backupOf(listOf(row), """{"verbs":1}"""), line = 2)
        }
        for (line in listOf("", "{}", "[]", """{"kind":"verbs"}""", """{"kind":"verbs","payload":{"id":1,"id":2}}""")) {
            assertDamaged(BackupProblem.MALFORMED_LINE, backupOf(listOf(line), """{"verbs":1}"""), line = 2)
        }
    }

    @Test
    fun preferencesNeedAKnownTypeAndAValueOfThatType() {
        val wrong = listOf(
            """1""",
            """{"value":"DARK"}""",
            """{"type":"string"}""",
            """{"type":"bytes","value":"DARK"}""",
            """{"type":"string","value":1}""",
            """{"type":"string","value":null}""",
            """{"type":"string","value":"DARK","more":1}""",
            """{"type":"boolean","value":"true"}""",
            """{"type":"int","value":2147483648}""",
            """{"type":"int","value":"15"}""",
            """{"type":"long","value":1.0}""",
            """{"type":"float","value":1e99}""",
            """{"type":"float","value":"1.25"}""",
            """{"type":"double","value":1e999}""",
            """{"type":"string_set","value":"a"}""",
            """{"type":"string_set","value":["a",1]}""",
            """{"type":"string_set","value":["a","a"]}""",
        )
        for (kind in listOf("settings", "guide_progress")) {
            for (preference in wrong) {
                val record = """{"kind":"$kind","payload":{"key":$preference}}"""
                assertDamaged(BackupProblem.MALFORMED_PREFERENCES, backupOf(listOf(record), """{"$kind":1}"""), line = 2)
            }
        }
    }

    @Test
    fun brokenStreamIsNotADamagedFile() {
        val broken = object : InputStream() {
            override fun read(): Int = throw IOException("test")
        }
        assertThrows(IOException::class.java) { BackupReader().read(broken) }
    }
}
