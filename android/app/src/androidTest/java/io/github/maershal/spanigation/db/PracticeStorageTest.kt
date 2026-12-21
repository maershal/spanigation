package io.github.maershal.spanigation.db

import android.database.sqlite.SQLiteException
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.data.learning.RoomReviewRepository
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.Answer
import io.github.maershal.spanigation.domain.learning.Draft
import io.github.maershal.spanigation.domain.learning.GradingResult
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.OccurrenceKey
import io.github.maershal.spanigation.domain.learning.OccurrencePhase
import io.github.maershal.spanigation.domain.learning.Session
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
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
    fun checkedTextSurvivesReopeningAndGoesAwayWithNext() = runBlocking {
        val session = start(AnswerMethod.TYPED)
        val key = key(session)
        val typed = session.questions.first().answers.first().uppercase()
        sessions.saveDraft(key, Draft("cons", 2, version = 1))
        val state = (reviews.grade(key, Answer.Typed(typed)) as GradingResult.Recorded).state
        db.reopen()
        assertEquals(OccurrencePhase.CHECKED to typed, resumed().current?.let { it.phase to it.draft.text })

        assertTrue(sessions.advance(key))
        db.reopen()
        assertEquals("" to 0L, storedText(key))
        assertFalse(sessions.saveDraft(key, Draft("late", 4, version = 99)))
        assertEquals("" to 0L, storedText(key))
        assertEquals(1, db.long("SELECT COUNT(*) FROM attempts"))
        assertEquals(1, db.long("SELECT COUNT(*) FROM review_states"))
        assertEquals(state, reviews.state(session.questions.first().item))
    }

    @Test
    fun textIsDroppedOnceNothingNeedsIt() = runBlocking {
        val session = start(AnswerMethod.TYPED)
        suspend fun typeAt(position: Int) = OccurrenceKey(session.id, position).also {
            assertTrue(sessions.saveDraft(it, Draft("habl", 2, version = 1)))
        }

        val unknown = typeAt(0)
        reviews.grade(unknown, Answer.DontKnow)
        assertEquals("" to 0L, storedText(unknown))
        sessions.advance(unknown)

        val revealed = typeAt(1)
        assertTrue(sessions.setAnswerMethod(session.id, AnswerMethod.IN_MIND))
        assertEquals("Switching alone drops nothing", "habl" to 2L, storedText(revealed))
        assertTrue(sessions.reveal(revealed))
        assertEquals("" to 0L, storedText(revealed))
        reviews.grade(revealed, Answer.SelfAssessed(knewIt = true))

        val skipped = typeAt(2)
        db.execute("UPDATE forms SET active = 0 WHERE id = '${session.questions[2].item.id}'")
        assertEquals(3, resumed().position)
        assertEquals("" to 0L, storedText(skipped))

        val closed = typeAt(3)
        val answers = db.long("SELECT SUM(LENGTH(answerSnapshot)) FROM session_occurrences")
        assertTrue(sessions.close(session.id))
        db.reopen()
        assertEquals("" to 0L, storedText(closed))
        for (key in listOf(unknown, revealed, skipped, closed)) {
            assertFalse(sessions.saveDraft(key, Draft("late", 4, version = 99)))
        }
        assertEquals(0, db.long("SELECT COUNT(*) FROM session_occurrences WHERE draftText <> '' OR draftCursor <> 0"))
        assertEquals(2, db.long("SELECT COUNT(*) FROM attempts"))
        assertEquals(2, db.long("SELECT COUNT(*) FROM review_states"))
        assertEquals(answers, db.long("SELECT SUM(LENGTH(answerSnapshot)) FROM session_occurrences"))
    }

    @Test
    fun onlyTheNewestTextOfTheCurrentQuestionIsStored() = runBlocking {
        val session = start(AnswerMethod.TYPED)
        assertFalse("Not its turn", sessions.saveDraft(OccurrenceKey(session.id, 1), Draft("a", 1, version = 1)))

        val repository = sessions
        (1L..20L).shuffled().map { version ->
            async(Dispatchers.IO) { repository.saveDraft(key(session), Draft("v$version", 1, version)) }
        }.awaitAll()
        assertEquals(Draft("v20", 1, 20), resumed().current?.draft)
        assertFalse("The same version", sessions.saveDraft(key(session), Draft("other", 1, version = 20)))
        assertEquals("v20", resumed().current?.draft?.text)
    }

    /** A broken write must be told apart from a refused one, and moving on must drop the text or not happen. */
    @Test
    fun brokenWriteThrowsAndChangesNothing() {
        val key = runBlocking { key(start(AnswerMethod.TYPED)) }
        runBlocking { reviews.grade(key, Answer.Typed("consegui")) }
        db.execute("CREATE TRIGGER fail_text BEFORE UPDATE OF draftText ON session_occurrences BEGIN SELECT RAISE(ABORT, 'test'); END")
        val before = db.dump()
        assertThrows(SQLiteException::class.java) { runBlocking { sessions.advance(key) } }
        assertThrows(SQLiteException::class.java) { runBlocking { sessions.close(key.sessionId) } }
        assertEquals(before, db.dump())
        db.execute("DROP TRIGGER fail_text")
        assertTrue(runBlocking { sessions.advance(key) })
    }

    /** Only a proposal: the app does not run it, because it needs the owner's consent. */
    @Test
    fun proposedCleanupRemovesOnlyLeftoverTexts() = runBlocking {
        val old = start(AnswerMethod.TYPED)
        reviews.grade(key(old), Answer.Typed("consegui"))
        sessions.close(old.id)
        val open = start(AnswerMethod.TYPED)
        reviews.grade(key(open), Answer.DontKnow)
        sessions.advance(key(open))
        reviews.grade(OccurrenceKey(open.id, 1), Answer.Typed("x"))
        // What versions before this change left behind.
        db.execute("UPDATE session_occurrences SET draftText = 'old', draftCursor = 3 WHERE sessionId = '${old.id}' OR position = 0")
        db.execute("UPDATE session_occurrences SET phase = 'SKIPPED', draftText = 'old' WHERE sessionId = '${open.id}' AND position = 5")
        val before = db.dump()

        db.execute(PROPOSED_CLEANUP)
        val after = db.dump()
        assertEquals(before - "session_occurrences", after - "session_occurrences")
        assertEquals(
            "Only the text shown with the feedback stays",
            1, db.long("SELECT COUNT(*) FROM session_occurrences WHERE draftText <> '' OR draftCursor <> 0"),
        )
        assertEquals("x", resumed().current?.draft?.text)
        db.execute(PROPOSED_CLEANUP)
        assertEquals("Repeating it changes nothing", after, db.dump())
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

    /** Straight from the table, with the cursor. */
    private fun storedText(key: OccurrenceKey): Pair<String, Long> {
        val row = "FROM session_occurrences WHERE sessionId = '${key.sessionId}' AND position = ${key.position}"
        val text = db.database.openHelper.readableDatabase.query("SELECT draftText $row").use {
            it.moveToFirst()
            it.getString(0)
        }
        return text to db.long("SELECT draftCursor $row")
    }

    private companion object {
        val PROPOSED_CLEANUP = """
            UPDATE session_occurrences SET draftText = '', draftCursor = 0
            WHERE (draftText <> '' OR draftCursor <> 0) AND (
                phase IN ('REVEALED', 'DONE', 'SKIPPED')
                OR EXISTS (
                    SELECT 1 FROM sessions s WHERE s.id = session_occurrences.sessionId AND s.openKind IS NULL
                )
                OR phase = 'CHECKED' AND EXISTS (
                    SELECT 1 FROM attempts a WHERE a.sessionId = session_occurrences.sessionId
                        AND a.position = session_occurrences.position AND a.result = 'DONT_KNOW'
                )
            )
        """.trimIndent()
    }
}
