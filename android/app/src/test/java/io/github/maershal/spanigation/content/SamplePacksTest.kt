package io.github.maershal.spanigation.content

import io.github.maershal.spanigation.domain.content.IssueCode
import io.github.maershal.spanigation.domain.content.PackReferences
import io.github.maershal.spanigation.domain.content.PackResult
import io.github.maershal.spanigation.domain.content.PackStage
import io.github.maershal.spanigation.domain.content.PackValidator
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SamplePacksTest {
    @Test
    fun starterDeckIsComplete() {
        val pack = valid(Packs.starter)
        assertEquals(listOf(12, 72, 0, 72, 1), pack.run { listOf(verbs, forms, exercises, builds, notes).map { it.size } })
        for (verb in pack.verbs) {
            val persons = pack.forms.filter { it.slot.verbId == verb.id }.onEach {
                assertEquals(VerbCategory.PRETERITE, it.slot.category)
            }.map { it.slot.person }
            assertEquals(Person.entries - Person.NONE, persons)
        }
    }

    @Test
    fun all72BuildsRecreateLemmaAndAnswer() {
        val pack = valid(Packs.starter)
        val lemmas = pack.verbs.associate { it.id to it.lemma }
        val builds = pack.builds.associateBy { it.formId }
        assertEquals(72, builds.size)
        for (form in pack.forms) {
            val build = builds.getValue(form.id)
            assertEquals(lemmas[form.slot.verbId], build.input)
            assertEquals(form.answers.single(), build.output)
        }
    }

    @Test
    fun conseguirMatchesSpecificationTable() {
        val answers = valid(Packs.starter).forms.filter { it.slot.verbId == "conseguir" }.flatMap { it.answers }
        assertEquals(
            listOf("conseguí", "conseguiste", "consiguió", "conseguimos", "conseguisteis", "consiguieron"),
            answers,
        )
    }

    @Test
    fun madridIsValidOnItsOwn() {
        val pack = valid(Packs.madrid)
        assertEquals(listOf(6, 8, 10), pack.run { listOf(verbs, forms, exercises).map { it.size } })
    }

    @Test
    fun valenciaAloneHasValidShapeButMissingForms() {
        val parsed = parsed(Packs.valencia)
        val missing = setOf("tener.pres.2pl", "hacer.pret.2pl", "ir.impf.2sg", "ir.pret.2sg")
        assertEquals(PackReferences(emptySet(), missing), PackValidator.missingFrom(parsed))

        val result = PackValidator.validate(parsed) as PackResult.Rejected
        assertEquals(PackStage.CONSISTENCY, result.stage)
        assertEquals(8, result.totalIssues)
        assertTrue(result.issues.all { it.code == IssueCode.MISSING_REFERENCE })
        assertEquals("exercises[2].formIds[0]", result.issues[2].path)
        assertEquals("walencja-01.03", result.issues[2].recordId)
        assertTrue(result.issues[2].messagePl.contains("ir.impf.2sg"))
    }

    @Test
    fun packsAddUpToReferenceScenario() {
        val starter = valid(Packs.starter).asKnown()
        val withMadrid = starter + valid(Packs.madrid, starter).asKnown()
        assertEquals(15 to 79, withMadrid.verbs.size to withMadrid.forms.size)
        assertEquals(8, valid(Packs.valencia, withMadrid).exercises.size)
        // The shared form must not differ between the two packs.
        assertEquals(starter.forms["hacer.pret.2pl"], withMadrid.forms["hacer.pret.2pl"])
    }

    @Test
    fun valenciaJsonMatchesMarkdownSource() {
        val entry = Regex(
            """### (\d\d) · (.+) \((..)\)\s+- \*\*Forma:\*\* `(.+)`\s+- \*\*ES:\*\* (.+)\s+- \*\*PL:\*\* (.+)\s+- \*\*Dlaczego:\*\* (.+)""",
        )
        val expected = entry.findAll(Packs.valenciaSource).map { match ->
            match.groupValues.drop(1).map { it.trim() }
        }.toList()
        val actual = parsed(Packs.valencia).content.exercises.map {
            listOf(it.id.removePrefix("walencja-01."), it.topic, it.level.name, it.formIds.single(), it.sentenceEs, it.pl, it.whyPl)
        }
        assertEquals(8, expected.size)
        assertEquals(expected, actual)
    }

    @Test
    fun completePackKeepsOptionalFields() {
        val pack = valid(Packs.complete)
        val verb = pack.verbs.single()
        assertEquals(7, verb.rank)
        assertEquals(false, verb.pronominal)
        assertEquals("volver.imp.aff.1pl", pack.notApplicable.single().slot.formId)
        assertEquals(null, valid(Packs.madrid).verbs.first().regularity)
    }
}
