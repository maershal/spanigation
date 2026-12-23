package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.domain.learning.AnswerSource
import io.github.maershal.spanigation.domain.learning.Attempt
import io.github.maershal.spanigation.domain.learning.Grade
import io.github.maershal.spanigation.domain.learning.ItemKey
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.OccurrenceKey
import io.github.maershal.spanigation.domain.learning.OccurrencePhase
import io.github.maershal.spanigation.domain.learning.OccurrencePhase.CHECKED
import io.github.maershal.spanigation.domain.learning.OccurrencePhase.DONE
import io.github.maershal.spanigation.domain.learning.OccurrencePhase.QUESTION
import io.github.maershal.spanigation.domain.learning.OccurrencePhase.REVEALED
import io.github.maershal.spanigation.domain.learning.OccurrencePhase.SKIPPED
import io.github.maershal.spanigation.domain.learning.Session
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.learning.SessionQuestion
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.domain.settings.AnswerMethod.AUDIO_ONLY
import io.github.maershal.spanigation.domain.settings.AnswerMethod.IN_MIND
import io.github.maershal.spanigation.domain.settings.AnswerMethod.MULTIPLE_CHOICE
import io.github.maershal.spanigation.domain.settings.AnswerMethod.TYPED
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class UndoableGradeTest {
    @Test
    fun selfAssessedCardCanBeTakenBackFromTheNextOne() {
        assertEquals(0, undoable(1, listOf(0), IN_MIND, DONE, QUESTION))
        assertEquals("Also when the next one is revealed", 0, undoable(1, listOf(0), IN_MIND, DONE, REVEALED))
        assertEquals("Only the last one", 1, undoable(2, listOf(0, 1), IN_MIND, DONE, DONE, QUESTION))
        assertEquals("From the summary", 1, undoable(2, listOf(0, 1), IN_MIND, DONE, DONE))
        assertEquals("Withdrawn questions were never asked", 0, undoable(3, listOf(0), IN_MIND, DONE, SKIPPED, SKIPPED, QUESTION))
    }

    @Test
    fun typedCardCanBeTakenBackOnlyWhileItsResultIsShown() {
        assertEquals(0, undoable(0, listOf(0), TYPED, CHECKED, QUESTION))
        assertEquals(null, undoable(1, listOf(0), TYPED, DONE, QUESTION))
    }

    @Test
    fun nothingIsLeftToTakeBackWithoutAValidGrade() {
        assertEquals(null, undoable(0, emptyList(), IN_MIND, QUESTION))
        assertEquals("Taken back already", null, undoable(0, emptyList(), IN_MIND, REVEALED, QUESTION))
    }

    @Test
    fun newMethodsFollowTheOnesTheyResemble() {
        assertEquals("As in self-assessment", 0, undoable(1, listOf(0), AUDIO_ONLY, DONE, QUESTION))
        assertEquals("As when typing", 0, undoable(0, listOf(0), MULTIPLE_CHOICE, CHECKED, QUESTION))
        assertEquals(null, undoable(1, listOf(0), MULTIPLE_CHOICE, DONE, QUESTION))
    }

    /** The position of the question that can be taken back. */
    private fun undoable(position: Int, graded: List<Int>, method: AnswerMethod, vararg phases: OccurrencePhase): Int? {
        val questions = phases.mapIndexed { index, phase ->
            SessionQuestion(
                key = OccurrenceKey("s", index),
                item = ItemKey(ItemKind.FORM, "x$index"),
                substituteFor = null,
                revision = 1,
                answers = listOf("x"),
                pronoun = null,
                phase = phase,
                answerMethod = method,
                helped = false,
            )
        }
        val session = Session("s", ItemKind.FORM, SessionFilter(), false, seed = 7, plannerVersion = 2, method, questions, position)
        return session.undoable(graded.map { attempt(it) } + attempt(phases.size, isVoided = true))?.position
    }

    private fun attempt(position: Int, isVoided: Boolean = false) = Attempt(
        seq = position + 1L,
        occurrence = OccurrenceKey("s", position),
        item = ItemKey(ItemKind.FORM, "x$position"),
        grade = Grade.Hit,
        helped = false,
        source = AnswerSource.SELF_ASSESSED,
        gradedAt = Instant.EPOCH,
        zone = ZoneOffset.UTC,
        day = LocalDate.EPOCH,
        isVoided = isVoided,
    )
}
