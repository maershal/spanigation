package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.domain.content.Level
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.Availability
import io.github.maershal.spanigation.domain.learning.CefrEstimate
import io.github.maershal.spanigation.domain.learning.TenseBandStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CefrEstimateTest {
    private val guides = (1..5).associate { "a1-$it" to Level.A1 } + (1..9).associate { "a2-$it" to Level.A2 }

    /** The ten tenses that the library has today. */
    private val tenses = VerbCategory.entries.filter {
        it.code in setOf(
            "ind.pres", "ind.pret", "ind.impf", "ind.perf", "ind.plup", "ind.fut", "ind.cond", "subj.pres", "imp.aff", "imp.neg",
        )
    }

    private fun CefrEstimate.fraction(level: Level) = bands.single { it.level == level }.fraction

    private fun everything(step: Int?) =
        tenses.flatMap { tense -> listOf(100, 200, 400, 9999).map { TenseBandStep(tense, it, step, 600) } }

    @Test
    fun nothingKnownIsZeroWithoutAnyLevel() {
        for (rows in listOf(emptyList(), everything(step = null))) {
            val estimate = CefrEstimate.of(rows, emptySet(), guides)
            assertEquals(Level.entries, estimate.bands.map { it.level })
            assertTrue(estimate.bands.all { it.fraction == 0f })
            assertNull(estimate.estimatedLevel)
        }
    }

    @Test
    fun presentOfFrequentVerbsAndItsGuidesAreA1() {
        val rows = listOf(TenseBandStep(VerbCategory.PRESENT, 100, 4, 600))
        val withoutGuides = CefrEstimate.of(rows, emptySet(), guides)
        assertEquals(0.8f, withoutGuides.fraction(Level.A1), 0.001f)
        val estimate = CefrEstimate.of(rows, (1..5).map { "a1-$it" }.toSet(), guides)
        assertEquals(1f, estimate.fraction(Level.A1), 0.001f)
        assertEquals(Level.A1, estimate.estimatedLevel)
        assertEquals(0f, estimate.fraction(Level.A2), 0f)
    }

    @Test
    fun formsBeingLearnedCountInPart() {
        val rows = listOf(TenseBandStep(VerbCategory.PRESENT, 100, 1, 300), TenseBandStep(VerbCategory.PRESENT, 100, null, 300))
        val estimate = CefrEstimate.of(rows, emptySet(), emptyMap())
        assertEquals(0.175f, estimate.fraction(Level.A1), 0.001f)
        assertEquals("Learning has begun", Level.A1, estimate.estimatedLevel)
        val rare = CefrEstimate.of(listOf(TenseBandStep(VerbCategory.PRESENT, 200, 7, 300)), emptySet(), emptyMap())
        assertEquals("Verbs outside the first hundred", 0f, rare.fraction(Level.A1), 0f)
    }

    @Test
    fun levelWithoutGuidesIsToldFromFormsAlone() {
        val estimate = CefrEstimate.of(everything(step = 4), emptySet(), guides)
        assertEquals(1f, estimate.fraction(Level.B1), 0.001f)
        assertEquals(Level.B1, estimate.estimatedLevel)
    }

    @Test
    fun levelsBeyondTheLibraryNeverLookComplete() {
        val estimate = CefrEstimate.of(everything(step = 7), guides.keys, guides)
        assertEquals(
            listOf(Availability.FULL, Availability.FULL, Availability.FULL, Availability.PARTIAL) + List(2) { Availability.OUTSIDE_BASE },
            estimate.bands.map { it.availability },
        )
        assertEquals("10 tenses out of 15", 10 / 15f, estimate.fraction(Level.B2), 0.001f)
        assertEquals(listOf(0f, 0f), listOf(estimate.fraction(Level.C1), estimate.fraction(Level.C2)))
        assertEquals(Level.B1, estimate.estimatedLevel)
    }
}
