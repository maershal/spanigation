package io.github.maershal.spanigation.db

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.data.learning.RoomReviewRepository
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.Answer
import io.github.maershal.spanigation.domain.learning.Draft
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.OccurrenceKey
import io.github.maershal.spanigation.domain.learning.OccurrencePhase
import io.github.maershal.spanigation.domain.learning.Session
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** What the practice screen stores besides grades: revealing, drafts and going on. */
@RunWith(AndroidJUnit4::class)
class PracticeStorageTest {
    @get:Rule
    val db = TestDatabase()

    private val sessions
        get() = RoomSessionRepository(db.database, db.repository, TestDatabase.clock, { ZoneOffset.UTC }) { 7 }
    private val reviews get() = RoomReviewRepository(db.database, TestDatabase.clock) { ZoneOffset.UTC }

    @Before
    fun loadDeck() {
        runBlocking { db.loadStarterDeck() }
    }

    @Test
    fun revealingWorksOnlyForTheCurrentUnansweredQuestion() = runBlocking {
        val session = start(AnswerMethod.IN_MIND)
        assertFalse("Not its turn", sessions.reveal(OccurrenceKey(session.id, 1)))
        assertTrue(sessions.reveal(key(session)))
        assertFalse("Already revealed", sessions.reveal(key(session)))
        assertFalse("Self-assessment is left by a grade only", sessions.advance(key(session)))
        assertEquals(OccurrencePhase.REVEALED, resumed().current?.phase)
        assertEquals(0, db.long("SELECT COUNT(*) FROM attempts"))

        sessions.close(session.id)
        val typed = start(AnswerMethod.TYPED)
        assertFalse("Typing has no separate revealing", sessions.reveal(key(typed)))
        assertFalse("The round is closed", sessions.reveal(key(session)))
    }

    @Test
    fun olderOrLateDraftNeverReplacesTheText() = runBlocking {
        val key = key(start(AnswerMethod.TYPED))
        assertTrue(sessions.saveDraft(key, Draft("cons", 2, version = 2)))
        assertFalse(sessions.saveDraft(key, Draft("con", 3, version = 1)))
        db.reopen()
        assertEquals(Draft("cons", 2, 2), resumed().current?.draft)

        reviews.grade(key, Answer.Typed("consegui"))
        assertFalse(sessions.saveDraft(key, Draft("late", 4, version = 99)))
        assertEquals("consegui", resumed().current?.draft?.text)
        assertTrue(sessions.advance(key))
        assertFalse("Repeated, it does not skip the next question", sessions.advance(key))
        assertEquals(1, resumed().position)
        assertEquals(Draft(), resumed().current?.draft)
    }

    @Test
    fun overviewFollowsGradesAndRounds() = runBlocking {
        val fresh = overview()
        assertEquals(listOf(0, 72, 10), listOf(fresh.toFix, fresh.available, fresh.nextRoundSize))
        assertEquals(listOf(VerbCategory.PRETERITE), fresh.categories)
        assertNull(fresh.open)
        assertNull(fresh.nextDueDay)

        val session = start(AnswerMethod.TYPED)
        val attempts = session.questions.mapIndexed { index, question ->
            reviews.grade(question.key, if (index == 0) Answer.DontKnow else Answer.Typed(question.answers.first()))
            sessions.advance(question.key)
            question.key
        }
        val after = overview()
        assertEquals(listOf(1, 63), listOf(after.toFix, after.available))
        assertEquals(LocalDate.parse("2026-12-21"), after.nextDueDay)
        assertNull("Nothing left to answer", after.open)
        assertEquals(attempts, sessions.attempts(session.id).map { it.occurrence })

        reviews.voidAttempt(1)
        assertEquals(9, sessions.attempts(session.id).size)
        assertEquals(0, overview().toFix)
    }

    @Test
    fun summaryStaysWhenThereIsNothingToStart() = runBlocking {
        val session = start(AnswerMethod.TYPED)
        for (question in session.questions) {
            reviews.grade(question.key, Answer.Typed(question.answers.first()))
            sessions.advance(question.key)
        }
        val corrections = SessionRequest(ItemKind.FORM, correctionsOnly = true)
        assertTrue(sessions.start(corrections) is StartResult.NothingToAsk)
        assertEquals(session.id, sessions.resume(ItemKind.FORM)?.id)
    }

    @Test
    fun namesOfWithdrawnFormsStayReadable() = runBlocking {
        db.execute("UPDATE forms SET active = 0")
        db.execute("UPDATE verbs SET active = 0")
        val titles = db.repository.formTitles(listOf("hacer.pret.2sg", "none"))
        assertEquals(setOf("hacer.pret.2sg"), titles.keys)
        assertEquals("hacer", titles.getValue("hacer.pret.2sg").verb.lemma)
    }

    private suspend fun start(method: AnswerMethod): Session =
        (sessions.start(SessionRequest(ItemKind.FORM, answerMethod = method)) as StartResult.Started).session

    private suspend fun resumed() = checkNotNull(sessions.resume(ItemKind.FORM))

    private suspend fun overview() = sessions.overview(ItemKind.FORM).first()

    private fun key(session: Session) = OccurrenceKey(session.id, 0)
}
