package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.Confusion
import io.github.maershal.spanigation.domain.learning.ConfusionMatrix
import io.github.maershal.spanigation.domain.learning.FormConfusion
import io.github.maershal.spanigation.domain.learning.FormMistake
import io.github.maershal.spanigation.domain.learning.LegacyForm
import io.github.maershal.spanigation.domain.learning.ProgressPeriod
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfusionMatrixTest {
    private val today = LocalDate.parse("2026-12-24")
    private val hablo = slot("hablar.pres.1sg")
    private val hablas = slot("hablar.pres.2sg")
    private val habloPast = slot("hablar.pret.3sg")
    private val hablamos = listOf(slot("hablar.pres.1pl"), slot("hablar.pret.1pl"))
    private val hablabamos = slot("hablar.impf.1pl")

    private fun slot(id: String) = checkNotNull(FormSlot.parse(id))

    private fun mistake(expected: FormSlot, vararg typed: FormSlot, daysAgo: Long = 0) =
        FormMistake(expected, typed.toList(), today.minusDays(daysAgo))

    private fun matrix(vararg mistakes: FormMistake, period: ProgressPeriod = ProgressPeriod.ALL) =
        ConfusionMatrix.of(mistakes.toList(), period, today)

    @Test
    fun pairsAreCountedInTheirDirectionAndTheMostFrequentComesFirst() {
        val matrix = matrix(mistake(hablo, habloPast), mistake(habloPast, hablo), mistake(habloPast, hablo))
        assertEquals(
            listOf(
                Confusion(VerbCategory.PRETERITE, VerbCategory.PRESENT, 2.0),
                Confusion(VerbCategory.PRESENT, VerbCategory.PRETERITE, 1.0),
            ),
            matrix.tenses,
        )
        assertEquals(
            listOf(
                Confusion(Person.THIRD_SINGULAR, Person.FIRST_SINGULAR, 2.0),
                Confusion(Person.FIRST_SINGULAR, Person.THIRD_SINGULAR, 1.0),
            ),
            matrix.persons,
        )
        assertEquals(
            listOf(FormConfusion(habloPast, listOf(hablo), 2), FormConfusion(hablo, listOf(habloPast), 1)),
            matrix.forms,
        )
    }

    @Test
    fun latestOfEquallyFrequentPairsComesFirst() {
        val matrix = matrix(mistake(hablo, habloPast, daysAgo = 2), mistake(hablo, hablas, daysAgo = 1))
        assertEquals(listOf(listOf(hablas), listOf(habloPast)), matrix.forms.map { it.typed })
    }

    @Test
    fun rightTenseOrPersonIsNoConfusion() {
        val matrix = matrix(mistake(hablo, hablas))
        assertEquals(emptyList<Confusion<VerbCategory>>(), matrix.tenses)
        assertEquals(listOf(Confusion(Person.FIRST_SINGULAR, Person.SECOND_SINGULAR, 1.0)), matrix.persons)
    }

    @Test
    fun answerMatchingSeveralFormsIsStillOneMistake() {
        val matrix = matrix(mistake(hablabamos, *hablamos.toTypedArray()), mistake(hablabamos, *hablamos.reversed().toTypedArray()))
        assertEquals("Two halves of two answers", 2.0, matrix.tenses.sumOf { it.count }, 1e-9)
        assertEquals(
            mapOf(VerbCategory.PRESENT to 1.0, VerbCategory.PRETERITE to 1.0),
            matrix.tenses.associate { it.typed to it.count },
        )
        assertEquals("The person was right", emptyList<Confusion<Person>>(), matrix.persons)
        assertEquals("One group, whatever the order", listOf(FormConfusion(hablabamos, hablamos, 2)), matrix.forms)
    }

    @Test
    fun threeThirdsWeighAsMuchAsAWhole() {
        val several = arrayOf(slot("hablar.impf.1sg"), slot("hablar.pret.1sg"), slot("hablar.fut.1sg"))
        val matrix = matrix(
            mistake(hablo, habloPast.copy(category = VerbCategory.CONDITIONAL)),
            mistake(hablo, *several), mistake(hablo, *several), mistake(hablo, *several),
        )
        assertEquals("Ties go to the latest", VerbCategory.IMPERFECT, matrix.tenses.first().typed)
        assertEquals(VerbCategory.CONDITIONAL, matrix.tenses.last().typed)
    }

    @Test
    fun gradesWithoutTheTypedFormAreCountedApart() {
        val old = FormMistake(hablo, null, today)
        val matrix = matrix(old, old, FormMistake(hablas, null, today), mistake(hablo, habloPast))
        assertEquals(listOf(LegacyForm(hablo, 2), LegacyForm(hablas, 1)), matrix.legacyForms)
        assertEquals(3, matrix.legacyWithoutTarget)
        assertEquals(1, matrix.forms.sumOf { it.count })
        assertFalse(matrix.isEmpty)
        assertFalse(matrix(old).isEmpty)
    }

    @Test
    fun monthHoldsThirtyDaysWithToday() {
        val mistakes = arrayOf(
            mistake(hablo, hablas, daysAgo = 30), mistake(hablo, habloPast, daysAgo = 29),
            FormMistake(hablas, null, today.minusDays(30)), mistake(habloPast, hablo),
        )
        val month = matrix(*mistakes, period = ProgressPeriod.MONTH)
        assertEquals(listOf(listOf(hablo), listOf(habloPast)), month.forms.map { it.typed })
        assertEquals(0, month.legacyWithoutTarget)
        assertEquals(3, matrix(*mistakes).forms.size)
    }

    @Test
    fun nothingGivesAnEmptyMatrix() {
        assertEquals(ConfusionMatrix(emptyList(), emptyList(), emptyList(), emptyList()), matrix())
        assertTrue(matrix().isEmpty)
    }
}
