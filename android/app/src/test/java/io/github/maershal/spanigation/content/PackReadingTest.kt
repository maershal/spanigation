package io.github.maershal.spanigation.content

import io.github.maershal.spanigation.data.content.JsonContentPackReader
import io.github.maershal.spanigation.domain.content.ContentPackReader
import io.github.maershal.spanigation.domain.content.IssueCode
import io.github.maershal.spanigation.domain.content.PackResult
import io.github.maershal.spanigation.domain.content.PackStage.READING
import io.github.maershal.spanigation.domain.content.PackStage.STRUCTURE
import java.io.IOException
import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reading and structure: everything that can be refused without knowing other records. */
class PackReadingTest {
    private val conseguirHe = """"id":"conseguir.pret.3sg","verbId":"conseguir","category":"ind.pret","person":"3sg""""

    @Test
    fun unknownFieldIsRefused() {
        val text = Packs.madrid.edit(""""pl": "mieć"""", """"pl": "mieć", "approved": true""")
        val issue = assertRefused(text, STRUCTURE, IssueCode.UNKNOWN_FIELD, "verbs[0].approved", "tener")
        assertEquals("verbs[0].approved · tener · Nieznane pole „approved”. · UNKNOWN_FIELD", issue.toString())
    }

    @Test
    fun repeatedKeyIsRefusedEvenWhenEscaped() {
        for (key in listOf("pl", "\\u0070l")) {
            val text = Packs.madrid.edit(""""pl": "mieć"""", """"pl": "mieć", "$key": "mieć"""")
            assertRefused(text, READING, IssueCode.DUPLICATE_FIELD, "verbs[0].pl", "tener")
        }
        val twoLists = Packs.madrid.edit(""""verbs": [""", """"forms": [], "verbs": [""")
        assertRefused(twoLists, READING, IssueCode.DUPLICATE_FIELD, "forms", "madryt-demo-01")
    }

    @Test
    fun commandForYoIsRefused() {
        val text = Packs.starter.edit(
            conseguirHe, """"id":"conseguir.pret.3sg","verbId":"conseguir","category":"imp.aff","person":"1sg"""",
        )
        assertRefused(text, STRUCTURE, IssueCode.PERSON_NOT_ALLOWED, "forms[2].person", "conseguir.pret.3sg")
    }

    @Test
    fun ordinaryFormWithoutPersonIsRefused() {
        val none = Packs.starter.edit(conseguirHe, conseguirHe.replace("\"3sg\"", "\"none\""))
        assertRefused(none, STRUCTURE, IssueCode.PERSON_NOT_ALLOWED, "forms[2].person", "conseguir.pret.3sg")
        val absent = Packs.starter.edit(conseguirHe, conseguirHe.replace(""","person":"3sg"""", ""))
        assertRefused(absent, STRUCTURE, IssueCode.MISSING_FIELD, "forms[2].person", "conseguir.pret.3sg")
    }

    @Test
    fun sentenceNeedsExactlyOneGap() {
        for (gaps in listOf("___ y ___", "____", "___ _", "__")) {
            val text = Packs.madrid.edit("¿Vosotros ya ___ de", "¿Vosotros ya $gaps de")
            assertRefused(text, STRUCTURE, IssueCode.INVALID_GAP, "exercises[7].es", "madryt-demo-01.08")
        }
    }

    @Test
    fun unknownCategorySuggestsUpdate() {
        val text = Packs.complete.edit(""""category": "ind.perf", "meaningPl"""", """"category": "ind.new", "meaningPl"""")
        val issue = assertRefused(text, STRUCTURE, IssueCode.UNKNOWN_CATEGORY, "notes[0].category", "ind.new")
        assertTrue(issue.messagePl.contains("zaktualizuj aplikację"))
    }

    @Test
    fun otherVersionIsReportedAlone() {
        val text = Packs.madrid.edit(""""schemaVersion": 1""", """"schemaVersion": 2, "newField": []""")
        assertRefused(text, STRUCTURE, IssueCode.UNSUPPORTED_VERSION, "schemaVersion", "madryt-demo-01")
    }

    @Test
    fun wrongTypesAreNotConverted() {
        val quoted = Packs.complete.edit(""""rank": 7""", """"rank": "7"""")
        assertRefused(quoted, STRUCTURE, IssueCode.WRONG_TYPE, "verbs[0].rank", "volver")
        val empty = Packs.complete.edit(""""rank": 7""", """"rank": null""")
        assertRefused(empty, STRUCTURE, IssueCode.WRONG_TYPE, "verbs[0].rank", "volver")
        val huge = Packs.complete.edit(""""rank": 7""", """"rank": 1e999999999""")
        assertRefused(huge, STRUCTURE, IssueCode.INVALID_VALUE, "verbs[0].rank", "volver")
    }

    @Test
    fun whitespaceIsJudgedByUnicodeNotByRegexEngine() {
        val hardSpace = Packs.complete.replace("habéis vuelto", "habéis\u00A0vuelto")
        val result = read(hardSpace) as PackResult.Rejected
        assertEquals(setOf(IssueCode.INVALID_ANSWER), result.issues.map { it.code }.toSet())
        val newLine = Packs.madrid.edit(""""packId": "madryt-demo-01"""", """"packId": "madryt-demo-01\n"""")
        assertRefused(newLine, STRUCTURE, IssueCode.INVALID_ID, "packId", "madryt-demo-01\n")
    }

    @Test
    fun textAfterObjectIsRefused() {
        for (tail in listOf(" {}", "x", " // koniec", "\n```")) {
            assertRefused(Packs.madrid.trimEnd() + tail, READING, IssueCode.TRAILING_TEXT, "", null)
        }
        accepted(read(Packs.madrid + " \r\n\t"))
    }

    @Test
    fun onlyStrictJsonIsRead() {
        val malformed = listOf(
            "", "{", "[1,]", "{\"a\":1,}", "{a:1}", "{'a':1}", "[abc]", "[01]", "[+1]", "[1.]", "[.5]", "[1e]", "[NaN]",
            "[\"\\x\"]", "[\"\\u12g4\"]", "[\"\\ud800\"]", "[\"a\nb\"]", "[\"a]", "[tru]", "/* */ {}", "\u00A0{}",
            "[".repeat(100_000),
        )
        for (text in malformed) {
            val result = read(text) as PackResult.Rejected
            assertEquals(text.take(20), IssueCode.INVALID_JSON, result.issues.single().code)
        }
        assertEquals(IssueCode.WRONG_TYPE, (read("[]") as PackResult.Rejected).issues.single().code)
    }

    @Test
    fun syntaxErrorNamesPlace() {
        val issue = (read("{\n  \"verbs\": [1 2]\n}") as PackResult.Rejected).issues.single()
        assertEquals("verbs", issue.path)
        assertTrue(issue.messagePl, issue.messagePl.contains("wiersz 2, kolumna 15"))
    }

    @Test
    fun encodingMustBeUtf8() {
        val utf8 = Packs.madrid.toByteArray()
        accepted(JsonContentPackReader().read(utf8.inputStream()))
        accepted(JsonContentPackReader().read((byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + utf8).inputStream()))
        for (bytes in listOf(Packs.madrid.toByteArray(Charsets.ISO_8859_1), utf8 + 0xC3.toByte())) {
            val result = JsonContentPackReader().read(bytes.inputStream()) as PackResult.Rejected
            assertEquals(IssueCode.INVALID_ENCODING, result.issues.single().code)
        }
        assertEquals(IssueCode.INVALID_ENCODING, (read("[\"\uD800\"]") as PackResult.Rejected).issues.single().code)
    }

    @Test
    fun sizeIsLimitedBeforeWholeFileIsRead() {
        val limit = ContentPackReader.MAX_BYTES
        val padding = limit - Packs.madrid.toByteArray().size
        accepted(read(Packs.madrid + " ".repeat(padding)))
        assertEquals(IssueCode.TOO_LARGE, (read(Packs.madrid + " ".repeat(padding + 1)) as PackResult.Rejected).issues.single().code)
        // Fewer characters than the limit, but more bytes.
        assertEquals(IssueCode.TOO_LARGE, (read("é".repeat(limit / 2 + 1)) as PackResult.Rejected).issues.single().code)

        var served = 0
        val endless = object : InputStream() {
            override fun read(): Int = ' '.code.also { served++ }
        }
        val result = JsonContentPackReader().read(endless) as PackResult.Rejected
        assertEquals(IssueCode.TOO_LARGE, result.issues.single().code)
        assertEquals(limit + 1, served)
    }

    @Test
    fun readFailureIsReported() {
        val broken = object : InputStream() {
            override fun read(): Int = throw IOException("disk")
        }
        val result = JsonContentPackReader().read(broken) as PackResult.Rejected
        assertEquals(IssueCode.READ_FAILED, result.issues.single().code)
    }

    @Test
    fun longReportsAreCapped() {
        val text = Packs.madrid.edit(""""verbs": [""", """"notes": [${"0,".repeat(999)}0], "verbs": [""")
        val result = read(text) as PackResult.Rejected
        assertEquals(200, result.issues.size)
        assertEquals(1000, result.totalIssues)
    }
}
