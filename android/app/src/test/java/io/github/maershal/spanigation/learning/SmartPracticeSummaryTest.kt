package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.FadingTense
import io.github.maershal.spanigation.domain.learning.SmartPracticeSummary
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class SmartPracticeSummaryTest {
    private val today = LocalDate.parse("2026-12-25")

    @Test
    fun tenseFadesAfterAWeekOrWithRepetitionsWaiting() {
        val lastDays = mapOf(
            VerbCategory.PRESENT to today, VerbCategory.PRETERITE to today.minusDays(6), VerbCategory.IMPERFECT to today.minusDays(7),
            VerbCategory.PERFECT to today.minusDays(20), VerbCategory.FUTURE to today.minusDays(30),
            VerbCategory.CONDITIONAL to today.plusDays(1),
        )
        val summary = SmartPracticeSummary(
            today,
            lastDayByTense = lastDays,
            // The last one has never been answered.
            dueByTense = mapOf(VerbCategory.PRESENT to 2, VerbCategory.CONDITIONAL to 1, VerbCategory.COMMAND to 3),
            // Every form of the future has been switched off.
            practisedTenses = lastDays.keys - VerbCategory.FUTURE + VerbCategory.COMMAND,
        )
        assertEquals(
            listOf(
                FadingTense(VerbCategory.PERFECT, 20, 0), FadingTense(VerbCategory.IMPERFECT, 7, 0),
                FadingTense(VerbCategory.PRESENT, 0, 2), FadingTense(VerbCategory.CONDITIONAL, 0, 1),
            ),
            summary.fading,
        )
    }
}
