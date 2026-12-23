package io.github.maershal.spanigation.library

import io.github.maershal.spanigation.content.Packs
import io.github.maershal.spanigation.content.edit
import io.github.maershal.spanigation.content.valid
import io.github.maershal.spanigation.domain.content.BuildBlock
import io.github.maershal.spanigation.domain.content.ContentPack
import io.github.maershal.spanigation.domain.content.FormBuild
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.BookPage
import io.github.maershal.spanigation.domain.library.BookRow
import io.github.maershal.spanigation.domain.library.ChangeKind
import io.github.maershal.spanigation.domain.library.ExplainedAnswer
import io.github.maershal.spanigation.domain.library.FormChange
import io.github.maershal.spanigation.domain.library.OtherBuild
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookPageTest {
    private val starter = valid(Packs.starter)

    private fun ContentPack.page(verbId: String, category: VerbCategory, builds: List<FormBuild> = this.builds) =
        BookPage.of(
            verb = verbs.single { it.id == verbId },
            category = category,
            forms = forms.filter { it.slot.verbId == verbId },
            notApplicable = notApplicable,
            builds = builds,
            note = notes.find { it.category == category },
        )

    private fun BookPage.answers(): List<ExplainedAnswer> = rows.flatMap { (it as BookRow.Form).answers }

    private fun replaced(answer: ExplainedAnswer) =
        checkNotNull(answer.build).blocks.filterIsInstance<BuildBlock.Replace>().map { it.from to it.to }

    @Test
    fun everyVerbOfTheDeckHasSixExplainedPersonsAndTheNote() {
        val pages = starter.verbs.map { starter.page(it.id, VerbCategory.PRETERITE) }
        assertEquals(72, pages.sumOf { page -> page.answers().count { it.build?.output == it.answer } })
        assertTrue(pages.all { it.rows.size == 6 && it.note?.examples?.size == 4 })
        assertEquals("One note for the tense, whatever the verb", starter.notes, pages.map { it.note }.distinct())
    }

    @Test
    fun conseguirChangesOnlyInTheThirdPersons() {
        val answers = starter.page("conseguir", VerbCategory.PRETERITE).answers()
        val change = listOf("e" to "i")
        assertEquals(listOf(emptyList(), emptyList(), change, emptyList(), emptyList(), change), answers.map(::replaced))
        val vosotros = checkNotNull(answers[4].build)
        assertEquals("conseguisteis", vosotros.output)
        assertEquals(BuildBlock.Keep("e"), vosotros.blocks[1])
    }

    @Test
    fun regularAndIrregularStemsAreToldApart() {
        fun blocks(verb: String, answer: String) =
            checkNotNull(starter.page(verb, VerbCategory.PRETERITE).answers().single { it.answer == answer }.build).blocks
        assertEquals(listOf(BuildBlock.Replace("hac", "hiz"), BuildBlock.Remove("er"), BuildBlock.Add("o")), blocks("hacer", "hizo"))
        assertEquals(listOf(BuildBlock.Replace("hac", "hic"), BuildBlock.Remove("er"), BuildBlock.Add("iste")), blocks("hacer", "hiciste"))
        assertEquals(listOf(BuildBlock.Keep("habl"), BuildBlock.Remove("ar"), BuildBlock.Add("é")), blocks("hablar", "hablé"))
        assertEquals(listOf(BuildBlock.Keep("com"), BuildBlock.Remove("er"), BuildBlock.Add("ieron")), blocks("comer", "comieron"))
    }

    /** The rule written out for every pair of forms, as it was before the similar forms were grouped once per page. */
    @Test
    fun similarFormsAreTheSameAsComparedOneByOne() {
        val pack = valid(Packs.future)
        val slots = pack.forms.associate { it.id to it.slot }
        val all = pack.builds.map { OtherBuild(slots.getValue(it.formId), it) }
        val changes = all.associateWith { FormChange.of(it.slot, it.build) }
        val byForm = all.groupBy { it.slot.formId }
        var found = 0
        for (verb in pack.verbs.take(60)) {
            val page = BookPage.of(verb, VerbCategory.FUTURE, pack.forms.filter { it.slot.verbId == verb.id }, emptyList(), pack.builds, null, all)
            for (row in page.rows.filterIsInstance<BookRow.Form>()) for (answer in row.answers) {
                val own = byForm[row.slot.formId].orEmpty().find { it.build === answer.build }?.let(changes::getValue)
                val expected = if (own == null || own.kind == ChangeKind.REGULAR) emptyList() else all.filter {
                    val change = changes.getValue(it)
                    it.slot.person == row.slot.person && it.slot.category == row.slot.category && it.slot.verbId != verb.id &&
                        change.kind == own.kind && change.pattern == own.pattern
                }.map { it.build.answer }.distinct() - answer.answer
                assertEquals(answer.answer, expected, answer.similar)
                found += expected.size
            }
        }
        assertTrue("Some forms are similar", found > 0)
    }

    @Test
    fun gapsAreNamedAndNeverFilledIn() {
        val pack = valid(Packs.complete)
        val perfect = pack.page("volver", VerbCategory.PERFECT)
        assertEquals(listOf(true, true, true, true, false, true), perfect.rows.map { it is BookRow.NoData })
        val habeis = checkNotNull((perfect.rows[4] as BookRow.Form).answers.single().build)
        assertEquals("The space belongs to the first part", listOf("habéis ", "vuelto"), habeis.blocks.map { it.output })
        assertNotNull(perfect.note)

        val command = pack.page("volver", VerbCategory.COMMAND)
        assertEquals("No yo in commands", 5, command.rows.size)
        assertEquals("Przykład", command.rows.filterIsInstance<BookRow.DoesNotExist>().single().reasonPl)
        assertNull(command.note)

        val participle = pack.page("volver", VerbCategory.PARTICIPLE).rows.single() as BookRow.Form
        assertEquals(listOf(ExplainedAnswer("vuelto", null)), participle.answers)
    }

    @Test
    fun variantsKeepTheirOwnExplanation() {
        val pack = valid(Packs.complete.edit(""""answers": ["habéis vuelto"]""", """"answers": ["habéis vuelto", "habéis tornado"]"""))
        val row = pack.page("volver", VerbCategory.PERFECT).rows[4] as BookRow.Form
        assertEquals(listOf("habéis vuelto" to true, "habéis tornado" to false), row.answers.map { it.answer to (it.build != null) })
    }

    @Test
    fun blocksThatDoNotAddUpAreNotShown() {
        val broken = starter.builds.map {
            if (it.formId == "comer.pret.1sg") it.copy(blocks = listOf(BuildBlock.Keep("com"), BuildBlock.Add("í"))) else it
        }
        val answers = starter.page("comer", VerbCategory.PRETERITE, broken).answers()
        assertEquals(listOf(false, true, true, true, true, true), answers.map { it.build != null })
    }
}
