package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.content.Packs
import io.github.maershal.spanigation.content.valid
import io.github.maershal.spanigation.domain.content.BuildBlock
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.ChangedForm
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.learning.SmartPattern
import io.github.maershal.spanigation.domain.library.APPROVED_LIBRARY
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.PackJoiner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The patterns of "Mądre powtórki", found in the packs that come with the app. */
class SmartPatternsTest {
    /** As `LibraryDao.changedForms` chooses them: changed in more than the ending. */
    private val forms: List<ChangedForm> = run {
        val joiner = PackJoiner()
        val packs = (listOf(Packs.starter) + APPROVED_LIBRARY.map { Packs.bundled(it.packId) })
            .map { joiner.add(valid(it, joiner.known)).content }
        val slots = packs.flatMap { it.forms }.associate { it.id to it.slot }
        packs.flatMap { it.builds }
            .filter { build -> build.blocks.sumOf { it.weight } > 1 }
            .map { ChangedForm(slots.getValue(it.formId), it.blocks) }
    }

    private val BuildBlock.weight: Int
        get() = when (this) {
            is BuildBlock.Replace -> 2
            is BuildBlock.Add -> if (text.endsWith(' ')) 0 else 1
            else -> 0
        }

    private fun found(pattern: SmartPattern): Set<String> =
        pattern.formsAmong(forms.filter { it.slot.category == pattern.tense })

    @Test
    fun everyPatternHasItsVerbsAndForms() {
        val verbs = forms.associate { it.slot.formId to it.slot.verbId }
        val counts = SmartPattern.entries.associateWith { pattern ->
            found(pattern).let { ids -> ids.map(verbs::getValue).toSet().size to ids.size }
        }
        val expected = mapOf(
            SmartPattern.E_IE to (47 to 176), SmartPattern.O_UE to (30 to 115), SmartPattern.E_I to (16 to 63),
            SmartPattern.C_ZC to (23 to 23), SmartPattern.PLUS_G to (17 to 17), SmartPattern.CAR_GAR_ZAR to (65 to 65),
        )
        assertEquals(expected, counts)
    }

    @Test
    fun knownFormsAreInTheirPatterns() {
        assertTrue("querer.pres.1sg" in found(SmartPattern.E_IE))
        assertTrue("poder.pres.3pl" in found(SmartPattern.O_UE))
        assertTrue("pedir.pres.1sg" in found(SmartPattern.E_I))
        assertTrue("reirse.pres.1sg" in found(SmartPattern.E_I))
        assertTrue("conocer.pres.1sg" in found(SmartPattern.C_ZC))
        assertTrue(found(SmartPattern.PLUS_G).containsAll(listOf("tener.pres.1sg", "salir.pres.1sg")))
        assertTrue(found(SmartPattern.CAR_GAR_ZAR).containsAll(listOf("buscar.pret.1sg", "llegar.pret.1sg", "empezar.pret.1sg")))
        assertFalse("tener.pres.1pl" in SmartPattern.entries.flatMap(::found))
    }

    @Test
    fun onlyARoundWithoutATenseIsASniperRound() {
        val ids = setOf("querer.pres.1sg")
        assertTrue(SessionFilter(FormFilter(withAdvanced = true), formIds = ids).isSniper)
        assertFalse(SessionFilter(FormFilter(setOf(VerbCategory.PRESENT), withAdvanced = true), formIds = ids).isSniper)
        assertFalse(SessionFilter().isSniper)
    }
}
