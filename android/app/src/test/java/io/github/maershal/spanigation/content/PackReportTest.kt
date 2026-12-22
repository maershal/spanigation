package io.github.maershal.spanigation.content

import io.github.maershal.spanigation.domain.content.PackResult
import io.github.maershal.spanigation.domain.content.reportPl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PackReportTest {
    private fun report(text: String) = (check(text) as PackResult.Rejected).reportPl()

    @Test
    fun namesRecordPathAndReason() {
        val report = report(Packs.madrid.edit("\"formIds\": [\"ir.impf.2sg\"]", "\"formIds\": [\"ir.impf.3sg\"]"))
        val (summary, issue) = report.lines()
        assertEquals("Paczka odrzucona. Etap: spójność. Usterki: 1.", summary)
        assertTrue(issue, issue.startsWith("exercises[5].formIds[0] · madryt-demo-01.06 · "))
        assertTrue(issue, "ir.impf.3sg" in issue)
    }

    @Test
    fun hugeOrMultilineNamesDoNotSpoilTheReport() {
        val huge = report(Packs.madrid.edit(""""pl": "mieć"""", """"pl": "mieć", "${"x".repeat(1_000_000)}": 1"""))
        assertEquals(2, huge.lines().size)
        assertTrue(huge.length.toString(), huge.length < 1_000)
        val faked = report(Packs.madrid.edit(""""pl": "mieć"""", """"pl": "mieć", "a\nPaczka przyjęta": 1"""))
        assertEquals(2, faked.lines().size)
    }

    @Test
    fun saysHowManyIssuesAreLeftOut() {
        val verbs = (1..300).joinToString { """{"id": "v$it", "lemma": "ir", "pl": "iść", "extra": 1}""" }
        val report = report(
            """{"schemaVersion": 1, "packId": "p", "titlePl": "T", "locale": "es-ES", "source": "s",
                "verbs": [$verbs], "forms": [], "exercises": []}""",
        ).lines()
        assertEquals("Paczka odrzucona. Etap: struktura. Usterki: 300.", report.first())
        assertEquals("Dalsze usterki, bez opisu: 100.", report.last())
        assertEquals(202, report.size)
    }
}
