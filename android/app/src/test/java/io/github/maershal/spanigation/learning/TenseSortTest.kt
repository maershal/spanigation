package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.Score
import io.github.maershal.spanigation.ui.progress.TenseSort
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class TenseSortTest {
    private val today = LocalDate.parse("2026-12-25")
    private val scores = mapOf(
        VerbCategory.IMPERFECT to Score(1, 2), VerbCategory.PRESENT to Score(9, 10), VerbCategory.PRETERITE to Score(5, 10),
    )
    private val lastDays = mapOf(VerbCategory.PRESENT to today.minusDays(3), VerbCategory.IMPERFECT to today)

    private fun order(sort: TenseSort) = sort.sorted(scores, lastDays).map { it.first }

    @Test
    fun equalSharesKeepTheUsualOrder() {
        assertEquals(listOf(VerbCategory.PRESENT, VerbCategory.PRETERITE, VerbCategory.IMPERFECT), order(TenseSort.ORDER))
        assertEquals(listOf(VerbCategory.PRETERITE, VerbCategory.IMPERFECT, VerbCategory.PRESENT), order(TenseSort.WEAKEST))
    }

    @Test
    fun tenseWithoutAnyDayIsTheOldest() =
        assertEquals(listOf(VerbCategory.PRETERITE, VerbCategory.PRESENT, VerbCategory.IMPERFECT), order(TenseSort.OLDEST))
}
