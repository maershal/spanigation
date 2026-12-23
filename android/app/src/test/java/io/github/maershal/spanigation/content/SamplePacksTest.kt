package io.github.maershal.spanigation.content

import io.github.maershal.spanigation.domain.content.IssueCode
import io.github.maershal.spanigation.domain.content.KnownContent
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
    fun verbPacksFillFourTenses() {
        val packs = Packs.verbTenses.map { valid(it) }
        assertEquals(
            listOf(VerbCategory.PRESENT, VerbCategory.PRETERITE, VerbCategory.IMPERFECT, VerbCategory.PERFECT),
            packs.map { pack -> pack.forms.map { it.slot.category }.distinct().single() },
        )
        assertEquals(listOf(150, 150, 150, 144), packs.map { it.forms.size })
        assertEquals(listOf(0, 0, 0, 6), packs.map { it.notApplicable.size })
        assertEquals(546, packs.sumOf { it.builds.size })
        assertEquals("The same verbs in every pack", 25, packs.map { it.verbs }.distinct().single().size)
        assertEquals(listOf(1, 0, 1, 1), packs.map { it.notes.size })
        val more = Packs.moreVerbTenses.map { valid(it) }
        assertEquals(listOf(60, 60, 60, 60), more.map { it.forms.size })
        assertEquals(listOf(58, 60, 60, 60), more.map { it.builds.size })
        assertEquals("Ten new verbs", 35, (packs + more).flatMap { it.verbs }.distinct().size)
        val ranked = Packs.rankedVerbTenses.map { valid(it) }
        assertEquals(listOf(416, 416, 416, 416), ranked.map { it.forms.size })
        assertEquals(listOf(416, 416, 416, 416), ranked.map { it.builds.size })
        assertEquals(listOf(4, 4, 4, 4), ranked.map { it.notApplicable.size })
        val places = valid(Packs.places)
        assertEquals("Places change nothing else", (packs + more).flatMap { it.verbs }.toSet(), places.verbs.map { it.copy(rank = null) }.toSet())
        val ranks = (places.verbs + ranked.flatMap { it.verbs }.distinct()).map { checkNotNull(it.rank) }
        assertEquals("Every verb has its own place", 105, ranks.distinct().size)
        assertEquals(105, ranks.size)
        val everyday = Packs.everydayVerbTenses.map { valid(it) }
        assertEquals(listOf(1752, 1746, 1752, 1746), everyday.map { it.forms.size })
        assertEquals(listOf(1746, 1740, 1746, 1758), everyday.map { it.builds.size })
        val future = valid(Packs.future)
        val commands = valid(Packs.commands)
        assertEquals(listOf(400, 2372, 2372, 28, 1), future.run { listOf(verbs, forms, builds, notApplicable, notes).map { it.size } })
        assertEquals(listOf(342, 1710, 1693, 0, 1), commands.run { listOf(verbs, forms, builds, notApplicable, notes).map { it.size } })
        assertEquals(setOf(VerbCategory.FUTURE), future.forms.map { it.slot.category }.toSet())
        val placed = (places.verbs + ranked.flatMap { it.verbs } + everyday.flatMap { it.verbs }).toSet()
        assertEquals("A verb is the same in every pack", placed, future.verbs.toSet())
        assertTrue(placed.containsAll(commands.verbs))
        val late = valid(Packs.moreEverydayVerbs)
        assertEquals(listOf(30, 1030, 1030, 0, 0), late.run { listOf(verbs, forms, builds, notApplicable, notes).map { it.size } })
        assertTrue("Only new verbs", late.verbs.none { verb -> placed.any { it.id == verb.id } })
        for (pack in packs + more + ranked + everyday + future + commands + late) {
            val lemmas = pack.verbs.associate { it.id to it.lemma }
            val forms = pack.forms.associateBy { it.id }
            for (build in pack.builds) {
                val form = forms.getValue(build.formId)
                assertEquals(lemmas[form.slot.verbId], build.input)
                assertTrue(build.output in form.answers)
            }
        }
        // What the starter deck already teaches must stay the same.
        val starter = valid(Packs.starter)
        val indefinido = packs[1]
        assertTrue(indefinido.forms.containsAll(starter.forms))
        assertTrue(indefinido.builds.containsAll(starter.builds))
        assertTrue(indefinido.verbs.containsAll(starter.verbs))
        val known = packs.fold(KnownContent.Empty) { all, pack -> all + pack.asKnown() }
        assertEquals(8, valid(Packs.granada, known).exercises.size)
        val everything = (more + ranked + everyday + future + commands).fold(known) { all, pack -> all + pack.asKnown() }
        assertEquals(listOf(20, 55), Packs.sentences.map { valid(it, everything).exercises.size })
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
