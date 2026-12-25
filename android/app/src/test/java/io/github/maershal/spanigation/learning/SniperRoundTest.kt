package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.ConfusionMatrix
import io.github.maershal.spanigation.domain.learning.FormConfusion
import io.github.maershal.spanigation.domain.learning.FormMistake
import io.github.maershal.spanigation.domain.learning.ProgressPeriod
import io.github.maershal.spanigation.domain.learning.SniperRound
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SniperRoundTest {
    private fun slot(id: String) = checkNotNull(FormSlot.parse(id))

    private fun confusion(expected: String, vararg typed: String, count: Int = 1) =
        FormConfusion(slot(expected), typed.map(::slot), count)

    private fun choose(vararg confusions: FormConfusion, withdrawn: Set<String> = emptySet()) =
        SniperRound.choose(confusions.toList()) { it.formId !in withdrawn }

    @Test
    fun fivePairsFillTheRound() {
        val pairs = List(7) { confusion("verb$it.pres.1sg", "verb$it.pret.3sg", count = 10 - it) }
        val round = choose(*pairs.toTypedArray())
        assertEquals(List(5) { listOf("verb$it.pres.1sg", "verb$it.pret.3sg") }.flatten(), round)
    }

    @Test
    fun noFormComesTwiceAndBothDirectionsAreOnePair() {
        val round = choose(
            confusion("ser.pres.1sg", "ser.pret.1sg", count = 3),
            confusion("ir.pres.1sg", "ir.impf.1sg", count = 2),
            confusion("ir.impf.1sg", "ir.pres.1sg", count = 2),
            confusion("ser.pres.1sg", "ser.impf.1sg"),
        )
        assertEquals("Four mistakes in two directions outweigh three", listOf("ir.pres.1sg", "ir.impf.1sg"), round.take(2))
        assertEquals(listOf("ser.pres.1sg", "ser.pret.1sg", "ser.impf.1sg"), round.drop(2))
    }

    @Test
    fun lastPlaceGoesToAPairThatFits() {
        val shared = listOf(
            confusion("a.pres.1sg", "a.pret.1sg", count = 9), confusion("a.pres.1sg", "a.impf.1sg", count = 8),
        )
        val pairs = List(3) { confusion("verb$it.pres.1sg", "verb$it.pret.1sg", count = 7) }
        val tooBig = confusion("b.pres.1sg", "b.pret.1sg", count = 6)
        val fitting = confusion("a.pres.1sg", "a.fut.1sg", count = 5)
        val round = choose(*(shared + pairs + tooBig + fitting).toTypedArray())
        assertEquals(10, round.size)
        assertEquals(round.distinct(), round)
        assertEquals("a.fut.1sg", round.last())
    }

    @Test
    fun formsThatCannotBeAskedTakeTheirPairAlong() {
        val pairs = arrayOf(confusion("ser.pres.1sg", "ser.pret.1sg", count = 5), confusion("ir.pres.1sg", "ir.pret.1sg"))
        assertEquals(listOf("ir.pres.1sg", "ir.pret.1sg"), choose(*pairs, withdrawn = setOf("ser.pret.1sg")))
        assertEquals(listOf("ir.pres.1sg", "ir.pret.1sg"), choose(*pairs, withdrawn = setOf("ser.pres.1sg")))
        assertEquals(emptyList<String>(), choose(*pairs, withdrawn = setOf("ser.pres.1sg", "ir.pret.1sg")))
        assertEquals(emptyList<String>(), choose())
    }

    @Test
    fun roundOfTwoTensesTakesOnlyTheirDirectionAndTheirForms() {
        fun mistake(expected: String, vararg typed: String) = FormMistake(slot(expected), typed.map(::slot), LocalDate.EPOCH)
        val mistakes = listOf(
            mistake("hablar.pret.1sg", "hablar.impf.1sg", "hablar.impf.3sg"),
            mistake("ser.impf.1sg", "ser.pret.1sg"),
            mistake("ir.pret.1sg", "ir.pres.1sg"),
            // Spelled alike in two tenses, of which only one was chosen.
            mistake("comer.impf.1pl", "comer.pres.1pl", "comer.pret.1pl"),
        )
        val matrix = ConfusionMatrix.of(mistakes, ProgressPeriod.ALL, LocalDate.EPOCH)
        fun round(expected: VerbCategory, typed: VerbCategory, withdrawn: String = "") =
            SniperRound.ofTenses(matrix, expected, typed) { it.formId != withdrawn }

        assertEquals(listOf("hablar.pret.1sg", "hablar.impf.1sg"), round(VerbCategory.PRETERITE, VerbCategory.IMPERFECT))
        assertEquals(listOf("comer.impf.1pl", "comer.pres.1pl"), round(VerbCategory.IMPERFECT, VerbCategory.PRESENT))
        assertEquals(
            setOf("comer.impf.1pl", "comer.pret.1pl", "ser.impf.1sg", "ser.pret.1sg"),
            round(VerbCategory.IMPERFECT, VerbCategory.PRETERITE).toSet(),
        )
        assertEquals(emptyList<String>(), round(VerbCategory.PRETERITE, VerbCategory.PRESENT, withdrawn = "ir.pres.1sg"))
        assertEquals(emptyList<String>(), round(VerbCategory.PRESENT, VerbCategory.PRETERITE))
    }

    @Test
    fun ofFormsSpelledAlikeTheClosestOneIsAsked() {
        val mistake = confusion("comer.pres.3sg", "comer.impf.1sg", "comer.impf.3sg")
        assertEquals(listOf("comer.pres.3sg", "comer.impf.3sg"), SniperRound.pair(mistake) { true })
        assertEquals(
            listOf("comer.pres.3sg", "comer.impf.1sg"), SniperRound.pair(mistake) { it.formId != "comer.impf.3sg" },
        )
        assertNull(SniperRound.pair(mistake) { it.formId == "comer.pres.3sg" })
    }
}
