package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.AnswerDifference
import io.github.maershal.spanigation.domain.learning.AnswerSource
import io.github.maershal.spanigation.domain.learning.Attempt
import io.github.maershal.spanigation.domain.learning.Grade
import io.github.maershal.spanigation.domain.learning.ItemKey
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.Mistake
import io.github.maershal.spanigation.domain.learning.OccurrenceKey
import io.github.maershal.spanigation.domain.learning.RoundSummary
import io.github.maershal.spanigation.domain.learning.Score
import io.github.maershal.spanigation.ui.polishPlural
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoundSummaryTest {
    /** The example from G01a: 6 independent hits, 1 hit with help, 2 mistakes (one accent) and 1 "don't know". */
    @Test
    fun exampleFromTheSpecification() {
        val attempts = List(6) { attempt(it, Grade.Hit) } + listOf(
            attempt(6, Grade.Hit, helped = true),
            attempt(7, Grade.Miss(Mistake.ACCENT), AnswerSource.TYPED),
            attempt(8, Grade.Miss(Mistake.OTHER)),
            attempt(9, Grade.Miss(Mistake.DONT_KNOW), AnswerSource.TYPED),
        )
        val summary = RoundSummary.of(attempts.reversed())
        assertEquals(Score(6, 10), summary.overall)
        assertEquals(
            mapOf(AnswerSource.SELF_ASSESSED to Score(6, 8), AnswerSource.TYPED to Score(0, 2)),
            summary.bySource,
        )
        assertEquals(1, summary.helped)
        assertEquals(1, summary.accentMistakes)
        assertEquals(listOf(6, 7, 8, 9), summary.toRepeat.map { it.position })
    }

    @Test
    fun mistakeWithHelpIsRepeatedOnceAndVoidedAttemptsDoNotCount() {
        val summary = RoundSummary.of(
            listOf(
                attempt(0, Grade.Miss(Mistake.ACCENT), AnswerSource.TYPED, helped = true),
                attempt(1, Grade.Miss(Mistake.OTHER), isVoided = true),
            ),
        )
        assertEquals(Score(0, 1), summary.overall)
        assertEquals(1, summary.helped)
        assertEquals(1, summary.accentMistakes)
        assertEquals(listOf(0), summary.toRepeat.map { it.position })
    }

    @Test
    fun emptyRoundHasNoResults() {
        assertEquals(RoundSummary(Score(0, 0), emptyMap(), 0, 0, emptyList()), RoundSummary.of(emptyList()))
    }

    @Test
    fun resultsAreSplitByTense() {
        val attempts = listOf(
            attempt(0, Grade.Hit),
            attempt(1, Grade.Hit, helped = true),
            attempt(2, Grade.Miss(Mistake.OTHER), isVoided = true),
            attempt(3, Grade.Hit, AnswerSource.QUIZ),
            attempt(4, Grade.Miss(Mistake.OTHER), AnswerSource.QUIZ),
            attempt(5, Grade.Hit),
        )
        val tenses = listOf(
            VerbCategory.IMPERFECT, VerbCategory.IMPERFECT, VerbCategory.IMPERFECT, VerbCategory.PRETERITE, VerbCategory.PRETERITE, null,
        )
        val summary = RoundSummary.of(attempts) { tenses[it.position] }
        assertEquals(mapOf(VerbCategory.PRETERITE to Score(1, 2), VerbCategory.IMPERFECT to Score(1, 2)), summary.byTense)
        assertEquals("In display order", listOf(VerbCategory.PRETERITE, VerbCategory.IMPERFECT), summary.byTense.keys.toList())
        assertEquals("An unknown tense still counts as an answer", 5, summary.overall.total)
    }

    @Test
    fun differencePointsAtOnePlace() {
        assertEquals(AnswerDifference("e", "i"), AnswerDifference.between("conseguió", "consiguió"))
        assertEquals(AnswerDifference("", "u"), AnswerDifference.between("consigió", "consiguió"))
        assertEquals(AnswerDifference("i", ""), AnswerDifference.between("comiió", "comió"))
        assertEquals(AnswerDifference("n", "ñ"), AnswerDifference.between("ano", "AÑO"))
        assertEquals(AnswerDifference("", " "), AnswerDifference.between("habéisvuelto", "habéis vuelto"))
        assertEquals(AnswerDifference("-", " "), AnswerDifference.between("habéis-vuelto", "habéis vuelto"))
        assertNull("A moved space", AnswerDifference.between("habéi svuelto", "habéis vuelto"))
        assertNull(AnswerDifference.between(" HABÉIS   vuelto ", "habéis vuelto"))
        assertNull("Nothing in common", AnswerDifference.between("xyz", "comió"))
    }

    @Test
    fun missingAndExtraWordsAreGivenWhole() {
        assertEquals(AnswerDifference("", "os"), AnswerDifference.between("levantáis", "os levantáis"))
        assertEquals(AnswerDifference("", "se"), AnswerDifference.between("sienta", "se sienta"))
        assertEquals(AnswerDifference("se", ""), AnswerDifference.between("se sienta", "sienta"))
        assertEquals(AnswerDifference("", "a"), AnswerDifference.between("voy hacer", "voy a hacer"))
        assertEquals(AnswerDifference("me", "os"), AnswerDifference.between("me levantáis", "os levantáis"))
    }

    @Test
    fun polishNounsFollowTheirNumber() {
        val expected = mapOf(0 to 3, 1 to 1, 2 to 2, 4 to 2, 5 to 3, 12 to 3, 14 to 3, 21 to 3, 22 to 2, 112 to 3)
        assertEquals(expected, expected.mapValues { polishPlural(it.key, one = 1, few = 2, many = 3) })
    }

    private fun attempt(
        position: Int,
        grade: Grade,
        source: AnswerSource = AnswerSource.SELF_ASSESSED,
        helped: Boolean = false,
        isVoided: Boolean = false,
    ) = Attempt(
        seq = position + 1L,
        occurrence = OccurrenceKey("round", position),
        item = ItemKey(ItemKind.FORM, "form-$position"),
        grade = grade,
        source = source,
        helped = helped,
        gradedAt = Instant.EPOCH,
        zone = ZoneOffset.UTC,
        day = LocalDate.EPOCH,
        isVoided = isVoided,
    )
}
