package io.github.maershal.spanigation.content

import io.github.maershal.spanigation.domain.content.IssueCode
import io.github.maershal.spanigation.domain.content.PackReferences
import io.github.maershal.spanigation.domain.content.PackStage.CONSISTENCY
import io.github.maershal.spanigation.domain.content.PackStage.STRUCTURE
import io.github.maershal.spanigation.domain.content.PackValidator
import io.github.maershal.spanigation.domain.content.answerKey
import java.text.Normalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PackValidatorTest {
    private val consiguioBlocks =
        """"op":"keep","text":"cons"},{"op":"replace","from":"e","to":"i"},{"op":"keep","text":"gu"},{"op":"remove","text":"ir"},{"op":"add","text":"ió"}"""
    private val ibasForm =
        """    {"id": "ir.impf.2sg", "verbId": "ir", "category": "ind.impf", "person": "2sg", "answers": ["ibas"]},"""

    @Test
    fun missingReferenceNamesExerciseAndForm() {
        val issue = assertRefused(
            Packs.madrid.edit(ibasForm, ""),
            CONSISTENCY, IssueCode.MISSING_REFERENCE, "exercises[5].formIds[0]", "madryt-demo-01.06",
        )
        assertTrue(issue.messagePl.contains("ir.impf.2sg"))
    }

    @Test
    fun missingVerbIsReportedForEachForm() {
        val text = Packs.madrid.edit("""{"id": "volver", "lemma": "volver", "pl": "wracać"},""", "")
        assertRefused(text, CONSISTENCY, IssueCode.MISSING_REFERENCE, "forms[6].verbId", "volver.perf.2pl")
    }

    @Test
    fun wrongEndingIsCaughtByBlocks() {
        val text = Packs.starter.edit(consiguioBlocks, consiguioBlocks.replace("ió", "io"))
        val issue = assertRefused(
            text, CONSISTENCY, IssueCode.BUILD_OUTPUT_MISMATCH, "builds[2].blocks", "conseguir.pret.3sg",
        )
        assertEquals("Bloki dają „consiguio”, a odpowiedź to „consiguió”.", issue.messagePl)
    }

    @Test
    fun blocksMustStartFromLemma() {
        val text = Packs.starter.edit(consiguioBlocks, consiguioBlocks.replace(""""from":"e"""", """"from":"a""""))
        assertRefused(text, CONSISTENCY, IssueCode.BUILD_INPUT_MISMATCH, "builds[2].blocks", "conseguir.pret.3sg")
    }

    @Test
    fun buildMustExplainAcceptedAnswer() {
        val text = Packs.withoutExamples.edit(""""answers": ["habéis vuelto"]""", """"answers": ["habéis regresado"]""")
        assertRefused(text, CONSISTENCY, IssueCode.UNKNOWN_BUILD_ANSWER, "builds[0].answer", "volver.perf.2pl")
    }

    @Test
    fun formIdMustMatchItsFields() {
        val text = Packs.madrid.edit(""""verbId": "salir", "category": "ind.impf"""", """"verbId": "salir", "category": "ind.pres"""")
        val issue = assertRefused(text, CONSISTENCY, IssueCode.ID_MISMATCH, "forms[7].id", "salir.impf.2pl")
        assertTrue(issue.messagePl.contains("salir.pres.2pl"))
    }

    @Test
    fun repeatedRecordsAreRefused() {
        val form = ibasForm.trim()
        assertRefused(
            Packs.madrid.edit(form, form + form), CONSISTENCY, IssueCode.DUPLICATE_ID, "forms[5].id", "ir.impf.2sg",
        )
        val verb = """{"id": "ir", "lemma": "ir", "pl": "iść, jechać"},"""
        assertRefused(Packs.madrid.edit(verb, verb + verb), CONSISTENCY, IssueCode.DUPLICATE_ID, "verbs[4].id", "ir")
        assertRefused(
            Packs.madrid.edit("madryt-demo-01.10", "madryt-demo-01.09"),
            CONSISTENCY, IssueCode.DUPLICATE_ID, "exercises[9].id", "madryt-demo-01.09",
        )
        val exception = """{"verbId": "volver", "category": "imp.aff", "person": "1pl", "reasonPl": "Przykład"}"""
        assertRefused(
            Packs.complete.edit(exception, "$exception, ${exception.replace("Przykład", "Inny")}"),
            CONSISTENCY, IssueCode.DUPLICATE_ID, "notApplicable[1]", "volver.imp.aff.1pl",
        )
    }

    @Test
    fun sameAnswerInAnotherUnicodeFormOrCaseIsRepeated() {
        for (variant in listOf(Normalizer.normalize("habéis vuelto", Normalizer.Form.NFD), "Habéis vuelto")) {
            val text = Packs.complete.edit(""""answers": ["habéis vuelto"]""", """"answers": ["habéis vuelto", "$variant"]""")
            assertRefused(text, CONSISTENCY, IssueCode.DUPLICATE_ANSWER, "forms[0].answers[1]", "volver.perf.2pl")
        }
        val identical = Packs.complete.edit(""""answers": ["vuelto"]""", """"answers": ["vuelto", "vuelto"]""")
        assertRefused(identical, STRUCTURE, IssueCode.DUPLICATE_ITEM, "forms[2].answers[1]", "volver.nf.part.none")
    }

    @Test
    fun decomposedTextEqualsComposedText() {
        val decomposed = Normalizer.normalize(Packs.starter, Normalizer.Form.NFD)
        assertNotEquals(Packs.starter, decomposed)
        assertEquals(valid(Packs.starter), valid(decomposed))
    }

    @Test
    fun sameCellCannotHaveFormAndException() {
        val text = Packs.complete.edit(
            """"category": "imp.aff", "person": "1pl"""", """"category": "ind.pret", "person": "2pl"""",
        )
        assertRefused(text, CONSISTENCY, IssueCode.FORM_AND_EXCEPTION, "notApplicable[0]", "volver.pret.2pl")
    }

    @Test
    fun alternativesMustShareVerbAndPerson() {
        val text = Packs.madrid.edit(""""formIds": ["ir.impf.2sg"]""", """"formIds": ["ir.impf.2sg", "hacer.pret.2pl"]""")
        assertRefused(text, CONSISTENCY, IssueCode.MIXED_TARGETS, "exercises[5].formIds[1]", "madryt-demo-01.06")
    }

    @Test
    fun recordOrderDoesNotMatter() {
        val lines = Packs.madrid.lines()
        val start = lines.indexOfFirst { it.contains("\"verbs\"") }
        val end = lines.indexOfFirst { it.contains("\"exercises\"") }
        val moved = lines.subList(0, start) + lines.subList(end, lines.size - 2).dropLast(1) +
            "  ]," + lines.subList(start, end).dropLast(1) + "  ]" + "}"
        val pack = valid(moved.joinToString("\n"))
        assertEquals(valid(Packs.madrid), pack)
        val reversed = parsed(Packs.starter).let { it.copy(it.content.copy(forms = it.content.forms.reversed())) }
        accepted(PackValidator.validate(reversed))
    }

    @Test
    fun correctingContentKeepsIds() {
        val before = valid(Packs.madrid)
        val after = valid(
            Packs.madrid.edit(""""pl": "wstawać"""", """"pl": "wstawać, podnosić się"""").edit("\"hicisteis\"", "\"hicisteis\", \"hicistéis\""),
        )
        assertEquals(before.verbs.map { it.id }, after.verbs.map { it.id })
        assertEquals(before.forms.map { it.slot.formId }, after.forms.map { it.slot.formId })
        assertNotEquals(before, after)
    }

    @Test
    fun laterPackMayExplainKnownForm() {
        val build = """
            {"schemaVersion": 1, "packId": "b-01", "titlePl": "B", "locale": "es-ES", "source": "test",
             "verbs": [], "forms": [], "exercises": [],
             "builds": [{"formId": "salir.impf.2pl", "answer": "salíais", "rulePl": "R",
               "blocks": [{"op": "keep", "text": "sal"}, {"op": "remove", "text": "ir"}, {"op": "add", "text": "íais"}]}]}
        """
        assertEquals(PackReferences(setOf("salir"), setOf("salir.impf.2pl")), PackValidator.missingFrom(parsed(build)))
        valid(build, valid(Packs.madrid).asKnown())
        assertRefused(build, CONSISTENCY, IssueCode.MISSING_REFERENCE, "builds[0].formId", "salir.impf.2pl")
    }

    /** A pack of one example for a form that is only in the library. */
    private fun overlay(
        es: String, start: Int, end: Int, answer: String = "levántate", formId: String = "levantarse.imp.aff.2sg",
        verbId: String = "levantarse",
    ) = """
        {"schemaVersion": 1, "packId": "ex-01", "titlePl": "Przykłady", "locale": "es-ES", "source": "test",
         "verbs": [], "forms": [], "exercises": [],
         "examples": [{"id": "ex-01.1", "verbId": "$verbId", "formId": "$formId", "answer": "$answer",
           "es": "$es", "pl": "Test", "targetStart": $start, "targetEnd": $end}]}
    """

    private val library = valid(
        """
        {"schemaVersion": 1, "packId": "lib-01", "titlePl": "Baza", "locale": "es-ES", "source": "test",
         "verbs": [{"id": "levantarse", "lemma": "levantarse", "pl": "wstawać"}, {"id": "hablar", "lemma": "hablar", "pl": "mówić"},
           {"id": "tener", "lemma": "tener", "pl": "mieć"}],
         "forms": [
           {"id": "levantarse.imp.aff.2sg", "verbId": "levantarse", "category": "imp.aff", "person": "2sg", "answers": ["levántate"]},
           {"id": "levantarse.perf.3sg", "verbId": "levantarse", "category": "ind.perf", "person": "3sg", "answers": ["se ha levantado"]},
           {"id": "hablar.pret.3sg", "verbId": "hablar", "category": "ind.pret", "person": "3sg", "answers": ["habló"]},
           {"id": "tener.imp.aff.2sg", "verbId": "tener", "category": "imp.aff", "person": "2sg", "answers": ["ten"]}],
         "exercises": []}
        """,
    ).asKnown()

    @Test
    fun exampleMayPointAtAKnownForm() {
        val text = overlay("¡Levántate ya!", 1, 10)
        assertEquals(PackReferences(setOf("levantarse"), setOf("levantarse.imp.aff.2sg")), PackValidator.missingFrom(parsed(text)))
        val accepted = listOf(
            text,
            overlay("Ten cuidado.", 0, 3, "ten", "tener.imp.aff.2sg", "tener"),
            overlay("Hoy se ha levantado tarde.", 4, 19, "se ha levantado", "levantarse.perf.3sg"),
            // Counted in code points: the emoji is one of them, but two units of UTF-16.
            overlay("😀 ¡Levántate!", 3, 12),
            // An accent written apart is joined before anything is counted.
            Normalizer.normalize(text, Normalizer.Form.NFD),
        )
        for (pack in accepted) assertEquals(1, valid(pack, library).examples.size)
        assertRefused(text, CONSISTENCY, IssueCode.MISSING_REFERENCE, "examples[0].formId", "ex-01.1", library.copy(forms = emptyMap()))
    }

    @Test
    fun exampleMustBeAboutAnAnswerOfItsForm() {
        val first = """"id": "full-01.ex2", "verbId": "volver""""
        val otherVerb = Packs.complete.edit(first, first.replace("volver", "ir"))
        assertRefused(otherVerb, CONSISTENCY, IssueCode.ID_MISMATCH, "examples[1].verbId", "full-01.ex2")
        val otherForm = Packs.complete.edit(
            """"formId": "volver.pret.2pl", "answer"""", """"formId": "volver.pret.3pl", "answer"""",
        )
        assertRefused(otherForm, CONSISTENCY, IssueCode.MISSING_REFERENCE, "examples[1].formId", "full-01.ex2")
        val otherAnswer = Packs.complete.edit(""""answer": "volvisteis"""", """"answer": "volvimos"""")
            .edit("Volvisteis tarde.", "Volvimos tarde.").edit(""""targetEnd": 10""", """"targetEnd": 8""")
        assertRefused(otherAnswer, CONSISTENCY, IssueCode.UNKNOWN_EXAMPLE_ANSWER, "examples[1].answer", "full-01.ex2")
        assertRefused(
            Packs.complete.edit("full-01.ex2", "full-01.ex1"),
            CONSISTENCY, IssueCode.DUPLICATE_ID, "examples[1].id", "full-01.ex1",
        )
    }

    @Test
    fun exampleMustHaveItsFormExactlyThere() {
        val wrong = listOf(
            // One accent makes it another form.
            overlay("Ayer hablo con ella.", 5, 10, "habló", "hablar.pret.3sg", "hablar"),
            overlay("¡Levántate ya!", 0, 9),
            overlay("¡Levántate ya!", 1, 12),
            overlay("¡Levántate ya!", 5, 5),
            overlay("¡Levántate ya!", 10, 1),
            overlay("¡Levántate ya!", 1, 15),
            // Places counted in UTF-16 units.
            overlay("😀 ¡Levántate!", 4, 13),
        )
        for (text in wrong) {
            assertRefused(text, CONSISTENCY, IssueCode.INVALID_TARGET_SPAN, "examples[0].targetStart", "ex-01.1", library)
        }
        assertRefused(overlay("¡Levántate ___!", 1, 10), STRUCTURE, IssueCode.INVALID_GAP, "examples[0].es", "ex-01.1", library)
        assertRefused(overlay("  ", 1, 10), STRUCTURE, IssueCode.EMPTY_TEXT, "examples[0].es", "ex-01.1", library)
    }

    @Test
    fun answerKeyIgnoresCaseAndSpacesButNotAccents() {
        assertEquals("habéis vuelto", answerKey("  HABÉIS \t\u00A0 vuelto\n"))
        assertNotEquals(answerKey("hablo"), answerKey("habló"))
        assertNotEquals(answerKey("ano"), answerKey("año"))
    }
}
