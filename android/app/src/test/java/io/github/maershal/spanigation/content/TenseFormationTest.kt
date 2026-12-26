package io.github.maershal.spanigation.content

import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.formation
import io.github.maershal.spanigation.domain.content.mixedParts
import io.github.maershal.spanigation.domain.library.APPROVED_LIBRARY
import io.github.maershal.spanigation.ui.tenses.fitColumns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TenseFormationTest {
    private val formations = VerbCategory.entries.map { it.formation }

    @Test
    fun everyTenseHasATableForItsPersons() {
        assertEquals(20, formations.size)
        for ((tense, formation) in VerbCategory.entries.zip(formations)) {
            assertEquals(tense, formation.category)
            assertEquals("$tense", tense.persons, formation.rows.map { it.person })
            assertTrue("$tense", formation.rows.all { row -> row.cells.size == formation.columns.size && row.cells.none { it.isBlank() } })
            assertTrue("$tense", formation.cues.isNotEmpty())
        }
    }

    @Test
    fun compoundTensesShowTheirAuxiliaryAndTheOthersEndings() {
        for (formation in formations) {
            val tense = formation.category
            val isSimple = !tense.usesHaber && !tense.code.startsWith("peri.")
            assertEquals("$tense", if (isSimple) 3 else 1, formation.columns.size)
            assertEquals("$tense", isSimple, formation.rows.first().cells.all { it.startsWith("-") })
        }
        fun cells(tense: VerbCategory, person: Person) = tense.formation.rows.single { it.person == person }.cells
        assertEquals(listOf("-áis", "-éis", "-ís"), cells(VerbCategory.PRESENT, Person.SECOND_PLURAL))
        assertEquals(listOf("-ara / -ase", "-iera / -iese", "-iera / -iese"), cells(VerbCategory.SUBJUNCTIVE_IMPERFECT, Person.FIRST_SINGULAR))
        assertEquals(listOf("hubiera / hubiese"), cells(VerbCategory.SUBJUNCTIVE_PLUPERFECT, Person.FIRST_SINGULAR))
    }

    @Test
    fun everySentenceMarksAFormOfHablar() {
        for (formation in formations) {
            val anchor = formation.anchor
            assertTrue("${formation.category}: ${anchor.form}", anchor.form.lowercase().contains("habl"))
            assertEquals("Whole words", anchor.form.trim(), anchor.form)
            assertTrue(anchor.es, anchor.start == 0 || !anchor.es[anchor.start - 1].isLetter())
            assertTrue(anchor.es, !anchor.es[anchor.end].isLetter())
            assertTrue(anchor.es, anchor.es.none { it in "[]*" } && anchor.pl.isNotBlank())
        }
        assertEquals("Once each", 20, formations.map { it.anchor.es }.distinct().size)
        assertEquals("voy a hablar", VerbCategory.GOING_TO.formation.anchor.form)
        assertEquals("No hables", VerbCategory.PROHIBITION.formation.anchor.form)
    }

    @Test
    fun irregularGroupsAreFewAndConstructionsWithAnInfinitiveHaveNone() {
        val without = formations.filter { it.groups.isEmpty() }.map { it.category }
        assertEquals(listOf(VerbCategory.GOING_TO, VerbCategory.JUST_DONE), without)
        for (formation in formations - without.map { it.formation }.toSet()) {
            assertTrue("${formation.category}", formation.groups.size in 3..6 && formation.groups.all { it.examples.isNotEmpty() })
        }
    }

    @Test
    fun spanishWordsInPolishTextsAreClosed() {
        for (text in formations.flatMap { listOf(it.rulePl) + it.groups.map { group -> group.titlePl } }) {
            assertEquals(text, 0, text.count { it == '*' } % 2)
        }
        val parts = mixedParts("*Yo* na *-go*, a nie").map { it.text to it.isSpanish }
        assertEquals(listOf("Yo" to true, " na " to false, "-go" to true, ", a nie" to false), parts)
    }

    /** Every example can be opened, and where the app has the tense, its answer is the approved one. */
    @Test
    fun examplesAgreeWithTheBundledLibrary() {
        val packs = APPROVED_LIBRARY.map { Packs.bundled(it.packId) } + Packs.starter
        val everyVerb = valid(Packs.future).verbs.associate { it.id to it.lemma }
        val answers = packs.flatMap { parsed(it).content.forms }.associate { it.id to it.answers }
        var compared = 0
        for (formation in formations) {
            for (example in formation.groups.flatMap { it.examples }) {
                assertEquals("${formation.category}", example.lemma, everyVerb[example.verbId])
                val known = formation.category.persons.mapNotNull { answers[FormSlot(example.verbId, formation.category, it).formId] }
                // A compound tense shows the participle alone and *estar* the gerundio, which end their answers.
                val shown = example.answer.split(" / ")
                if (known.isEmpty()) continue
                compared++
                val endsItsAnswers = formation.category.usesHaber || formation.category == VerbCategory.PROGRESSIVE
                val isKnown = known.any { form -> shown.all { part -> form.any { it == part || endsItsAnswers && it.endsWith(" $part") } } }
                assertTrue("${formation.category} ${example.lemma} ${example.answer}: $known", isKnown)
            }
        }
        assertTrue("$compared", compared > 70)
    }

    @Test
    fun columnsShareTheWidthAndScrollOnlyWhenWordsDoNotFit() {
        val whole = listOf(100.dp, 60.dp)
        val least = listOf(40.dp, 40.dp)
        assertEquals(listOf(120.dp, 80.dp), fitColumns(whole, least, 200.dp))
        assertEquals(listOf(70.dp, 50.dp), fitColumns(whole, least, 120.dp))
        assertEquals("Wider than the place", least, fitColumns(whole, least, 79.dp))
    }
}
