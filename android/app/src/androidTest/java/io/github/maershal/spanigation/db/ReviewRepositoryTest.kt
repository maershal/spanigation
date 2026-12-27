package io.github.maershal.spanigation.db

import android.database.sqlite.SQLiteException
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.data.learning.RoomReviewRepository
import io.github.maershal.spanigation.data.learning.rebuildOldStates
import io.github.maershal.spanigation.domain.learning.Answer
import io.github.maershal.spanigation.domain.learning.AnswerSource
import io.github.maershal.spanigation.domain.learning.Grade
import io.github.maershal.spanigation.domain.learning.GradingResult
import io.github.maershal.spanigation.domain.learning.ItemKey
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.Memory
import io.github.maershal.spanigation.domain.learning.Mistake
import io.github.maershal.spanigation.domain.learning.OccurrenceKey
import io.github.maershal.spanigation.domain.learning.RefusalReason
import io.github.maershal.spanigation.domain.learning.ReviewState
import io.github.maershal.spanigation.domain.settings.AccentPolicy
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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

/** Grading against a real database file. The rules themselves are covered by JVM tests of the domain. */
@RunWith(AndroidJUnit4::class)
class ReviewRepositoryTest {
    @get:Rule
    val db = TestDatabase()

    private var now: Instant = Instant.parse("2027-03-26T11:00:00Z")
    private var zone: ZoneId = ZoneId.of("Europe/Madrid")
    private var sessions = 0

    private val reviews get() = RoomReviewRepository(
        db.database,
        object : Clock() {
            override fun instant() = now
            override fun getZone(): ZoneId = ZoneOffset.UTC
            override fun withZone(zone: ZoneId) = this
        },
    ) { zone }

    private val form = ItemKey(ItemKind.FORM, "ser.pret.1sg")
    private val knewIt = Answer.SelfAssessed(knewIt = true)
    private val forgot = Answer.SelfAssessed(knewIt = false)

    @Before
    fun addContent() {
        runBlocking { db.import(MIXED_PACK) }
    }

    @Test
    fun simulationFromTheSpecificationSurvivesRestarts() = runBlocking {
        suspend fun answer(date: String, answer: Answer, helped: Boolean = false): ReviewState? {
            now = Instant.parse("${date}T11:00:00Z")
            val result = reviews.grade(question(typed = answer is Answer.Typed, helped = helped), answer)
            db.reopen()
            assertEquals((result as GradingResult.Recorded).state, reviews.state(form))
            return result.state.plain()
        }

        assertEquals(state(0, "2027-03-26", 1), answer("2027-03-26", forgot))
        assertEquals(state(1, "2027-03-27", 2), answer("2027-03-26", Answer.Typed("fui")))
        assertEquals(state(1, "2027-03-29", 3), answer("2027-03-27", knewIt))
        assertEquals(state(3, "2027-04-09", 4), answer("2027-03-31", Answer.Typed("fui")))
        assertEquals(state(0, "2027-04-13", 5), answer("2027-04-13", knewIt, helped = true))
        assertEquals(state(2, "2027-04-17", 6), answer("2027-04-14", Answer.Typed("fui")))

        val before = db.dump()
        reviews.rebuildStates()
        assertEquals("Replaying history must give the same schedule", before, db.dump())
    }

    @Test
    fun repeatedCommandHasExactlyOneEffect() = runBlocking {
        val first = question()
        addOccurrence(first.sessionId, position = 1, itemId = "ir.pret.1sg", phase = "REVEALED")
        val recorded = reviews.grade(first, knewIt) as GradingResult.Recorded
        assertEquals(1, currentPosition(first))
        val before = db.dump()

        assertEquals(GradingResult.AlreadyRecorded(recorded.attempt, recorded.state), reviews.grade(first, knewIt))
        // Not even a different answer may replace the grade, also after a restart.
        db.reopen()
        assertEquals(GradingResult.AlreadyRecorded(recorded.attempt, recorded.state), reviews.grade(first, forgot))
        assertEquals("The next question must stay untouched", before, db.dump())
    }

    @Test
    fun simultaneousCommandsHaveExactlyOneEffect() = runBlocking {
        val question = question(typed = true)
        val repository = reviews
        val results = List(8) { async(Dispatchers.IO) { repository.grade(question, Answer.Typed("fui")) } }.awaitAll()

        assertEquals(1, results.count { it is GradingResult.Recorded })
        assertEquals(7, results.count { it is GradingResult.AlreadyRecorded })
        assertEquals(1, db.long("SELECT COUNT(*) FROM attempts"))
        assertEquals(state(1, "2027-03-28", 1), reviews.state(form).plain())
    }

    @Test
    fun checkedTextStaysUntilTheUserGoesOn() = runBlocking {
        val question = question(typed = true, helped = true)
        val attempt = (reviews.grade(question, Answer.Typed(" FUÍ ")) as GradingResult.Recorded).attempt
        assertEquals(Grade.Miss(Mistake.ACCENT), attempt.grade)
        assertEquals(AnswerSource.TYPED, attempt.source)
        assertTrue("A mistake with help keeps both facts", attempt.helped)
        assertEquals(0, currentPosition(question))
        assertEquals(1, db.long("SELECT COUNT(*) FROM session_occurrences WHERE phase = 'CHECKED' AND draftText = ' FUÍ ' AND draftVersion = 1"))
    }

    @Test
    fun onlyATypedAnswerKeepsItsText() = runBlocking {
        fun withText(question: OccurrenceKey) = question.also {
            db.execute("UPDATE session_occurrences SET draftText = 'fu', draftCursor = 1 WHERE sessionId = '${it.sessionId}'")
        }
        val leftover = "SELECT COUNT(*) FROM session_occurrences WHERE draftText <> '' OR draftCursor <> 0"

        val typed = withText(question(typed = true))
        reviews.grade(typed, Answer.Typed("FUI"))
        db.reopen()
        assertTrue(reviews.grade(typed, Answer.Typed("other")) is GradingResult.AlreadyRecorded)
        assertEquals(1, db.long("SELECT COUNT(*) FROM session_occurrences WHERE draftText = 'FUI'"))
        db.execute("UPDATE session_occurrences SET draftText = '', draftCursor = 0")

        reviews.grade(withText(question(typed = true)), Answer.DontKnow)
        assertEquals(0, db.long(leftover))
        // Rounds revealed by an older version may still hold a text.
        reviews.grade(withText(question()), knewIt)
        assertEquals(0, db.long(leftover))
        assertEquals(3, db.long("SELECT COUNT(*) FROM attempts"))
    }

    @Test
    fun otherFormsComeFromTheLibrary() = runBlocking {
        suspend fun grade(itemId: String, answers: String, text: String) =
            (reviews.grade(question(itemId = itemId, answers = answers, typed = true), Answer.Typed(text)) as GradingResult.Recorded)
                .attempt.grade

        assertEquals(Grade.Miss(Mistake.OTHER_FORM), grade("ser.pret.1sg", """["fui"]""", "fuese"))
        assertEquals(Grade.Miss(Mistake.OTHER), grade("ser.pret.1sg", """["fui"]""", "iba"))
        assertEquals(Grade.Hit, grade("ser.subj.impf.1sg", """["fuera","fuese"]""", "fuese"))
        assertEquals(Grade.Miss(Mistake.ACCENT), grade("levantarse.pres.2pl", """["os levantáis"]""", "os levantais"))
    }

    @Test
    fun onlyAnotherFormIsStoredAndNeverTheText() = runBlocking {
        db.execute("INSERT INTO forms SELECT 'ser.subj.impf.3sg', verbId, category, '3sg', revision, active, batchId FROM forms WHERE id = 'ser.subj.impf.1sg'")
        db.execute("INSERT INTO answers SELECT 'ser.subj.impf.3sg', position, text, answerKey, searchKey FROM answers WHERE formId = 'ser.subj.impf.1sg'")
        suspend fun matched(answer: Answer, itemId: String = form.id, itemKind: String = "FORM"): String? {
            val question = question(itemId = itemId, itemKind = itemKind, typed = answer !is Answer.SelfAssessed)
            assertTrue(reviews.grade(question, answer) is GradingResult.Recorded)
            db.reopen()
            return db.database.learningDao().attempt(question.sessionId, 0)?.matchedFormIds
        }
        assertEquals("""["ser.subj.impf.1sg","ser.subj.impf.3sg"]""", matched(Answer.Typed(" FUESE ")))
        assertEquals("""["ir.impf.1sg"]""", matched(Answer.Typed("iba"), "mixed-01.01", "EXERCISE"))
        for (answer in listOf(Answer.Typed("fui"), Answer.Typed("fuí"), Answer.Typed("nada"), Answer.DontKnow, forgot)) {
            assertNull("$answer", matched(answer))
        }
        assertEquals(0, db.long("SELECT COUNT(*) FROM attempts WHERE matchedFormIds LIKE '%fuese%' OR matchedFormIds LIKE '%FUESE%'"))
    }

    @Test
    fun pickedOptionCountsAsAnotherForm() = runBlocking {
        val question = question(typed = true)
        db.execute("UPDATE session_occurrences SET answerMethod = 'MULTIPLE_CHOICE'")
        reviews.grade(question, Answer.Chosen("fuera"))
        assertEquals("""["ser.subj.impf.1sg"]""", db.database.learningDao().attempt(question.sessionId, 0)?.matchedFormIds)
    }

    @Test
    fun quizAndPracticeHaveSeparateSchedules() = runBlocking {
        val quiz = question(itemId = "mixed-01.01", itemKind = "EXERCISE", sessionKind = "QUIZ", typed = true)
        val result = reviews.grade(quiz, Answer.Typed("iba")) as GradingResult.Recorded
        // "iba" is the alternative form, not accepted because the round froze only the target's answers.
        assertEquals(Grade.Miss(Mistake.OTHER_FORM), result.attempt.grade)
        assertEquals(AnswerSource.QUIZ, result.attempt.source)
        assertEquals(state(0, "2027-03-26", 1), reviews.state(ItemKey(ItemKind.EXERCISE, "mixed-01.01")).plain())
        assertNull(reviews.state(ItemKey(ItemKind.FORM, "ir.pret.1sg")))
        assertEquals(1, db.long("SELECT COUNT(*) FROM review_states"))
    }

    @Test
    fun answerOnThePathMovesTheSameSchedule() = runBlocking {
        reviews.grade(question(), knewIt)
        val result = reviews.grade(question(sessionKind = "COURSE", typed = true), Answer.DontKnow) as GradingResult.Recorded
        assertEquals(state(0, "2027-03-26", 2), result.state.plain())
        assertEquals(result.state, reviews.state(form))
        reviews.rebuildStates()
        assertEquals(result.state, reviews.state(form))
    }

    @Test
    fun placementTestDoesNotTouchTheSchedule() = runBlocking {
        reviews.grade(question(), knewIt)
        val test = question(sessionKind = "PLACEMENT_TEST", typed = true)
        val result = reviews.grade(test, Answer.DontKnow) as GradingResult.Recorded
        assertNull(result.state)
        assertEquals(GradingResult.AlreadyRecorded(result.attempt, null), reviews.grade(test, Answer.DontKnow))
        assertEquals(state(1, "2027-03-28", 1), reviews.state(form).plain())

        reviews.rebuildStates()
        assertEquals(state(1, "2027-03-28", 1), reviews.state(form).plain())
    }

    @Test
    fun voidingKeepsHistoryAndRestoresTheSchedule() = runBlocking {
        reviews.grade(question(), knewIt)
        now = Instant.parse("2027-03-27T11:00:00Z")
        reviews.grade(question(), forgot)
        now = Instant.parse("2027-03-28T11:00:00Z")
        val last = question()
        reviews.grade(last, knewIt)
        assertEquals(state(1, "2027-03-30", 3), reviews.state(form).plain())

        // Without the mistake in the middle, the remaining attempts are hits on 26 and 28 March.
        assertTrue(reviews.voidAttempt(2))
        assertEquals(state(3, "2027-04-08", 3), reviews.state(form).plain())
        assertFalse("A second request changes nothing", reviews.voidAttempt(2))
        assertTrue(reviews.voidAttempt(3))
        assertEquals(state(1, "2027-03-28", 1), reviews.state(form).plain())
        assertTrue(reviews.voidAttempt(1))
        assertNull("The item is new again", reviews.state(form))
        assertFalse(reviews.voidAttempt(99))

        assertEquals(3, db.long("SELECT COUNT(*) FROM attempts WHERE voidedAt IS NOT NULL"))
        assertEquals(
            "Voiding alone does not reopen the question",
            GradingResult.Refused(RefusalReason.NOT_CURRENT), reviews.grade(last, knewIt),
        )

        reviews.grade(question(), knewIt)
        assertEquals("Numbers are never reused", state(1, "2027-03-30", 4), reviews.state(form).plain())
    }

    @Test
    fun pickedOptionIsAWeakerProof() = runBlocking {
        val question = question(typed = true)
        db.execute("UPDATE session_occurrences SET answerMethod = 'MULTIPLE_CHOICE' WHERE sessionId = '${question.sessionId}'")
        val picked = reviews.grade(question, Answer.Chosen("fui")) as GradingResult.Recorded
        assertEquals(ReviewState(1, LocalDate.parse("2027-03-27"), 1, Memory(1293, 5112, LocalDate.parse("2027-03-26"))), picked.state)
        val before = db.dump()
        reviews.rebuildStates()
        assertEquals("History remembers the way of answering", before, db.dump())
    }

    /** Whatever comes first, a grade, an undo or a voided attempt, counts from the grades and not from the old row. */
    @Test
    fun statesOfAnOlderScheduleAreCountedAgainBeforeAnyChange() = runBlocking {
        reviews.grade(question(itemId = "ir.pret.1sg"), knewIt)
        reviews.grade(question(), knewIt)
        now = Instant.parse("2027-03-28T11:00:00Z")
        val last = question()
        reviews.grade(last, knewIt)
        val states = db.dump().getValue("review_states")
        fun makeOld() = db.execute("UPDATE review_states SET step = 7, dueDay = 1, stability = NULL, difficulty = NULL, lastDay = NULL")

        makeOld()
        db.database.rebuildOldStates()
        assertEquals(states, db.dump().getValue("review_states"))
        val once = db.dump()
        db.database.rebuildOldStates()
        assertEquals("A second call changes nothing", once, db.dump())

        makeOld()
        assertTrue(reviews.undoLast(last))
        assertEquals(state(1, "2027-03-28", 2), reviews.state(form).plain())
        makeOld()
        val again = reviews.grade(last, knewIt) as GradingResult.Recorded
        assertEquals(state(3, "2027-04-08", 4), again.state.plain())
        makeOld()
        assertTrue(reviews.voidAttempt(4))
        assertEquals(state(1, "2027-03-28", 2), reviews.state(form).plain())
        assertEquals("Other items too", state(1, "2027-03-28", 1), reviews.state(ItemKey(ItemKind.FORM, "ir.pret.1sg")).plain())
        assertEquals(0, db.long("SELECT COUNT(*) FROM review_states WHERE stability IS NULL"))
    }

    // Taking a grade back

    /** Everything except the history is as it was before the grade: the schedule, the question and the position. */
    @Test
    fun undoingASelfAssessmentReturnsToTheRevealedCard() = runBlocking {
        reviews.grade(question(), knewIt)
        now = Instant.parse("2027-03-27T11:00:00Z")
        val question = question()
        addOccurrence(question.sessionId, position = 1, itemId = "ir.pret.1sg", phase = "QUESTION")
        val before = db.dump()
        reviews.grade(question, forgot)
        assertEquals(state(0, "2027-03-27", 2), reviews.state(form).plain())

        assertTrue(reviews.undoLast(question))
        db.reopen()
        // The counter of rows does not go back, because the number of an attempt is never used again.
        val history = setOf("attempts", "sqlite_sequence")
        assertEquals(before - history, db.dump() - history)
        assertEquals(1, db.long("SELECT COUNT(*) FROM attempts WHERE voidedAt IS NOT NULL"))
        assertFalse("Only once", reviews.undoLast(question))

        val again = reviews.grade(question, knewIt) as GradingResult.Recorded
        assertEquals("As if the mistake had never happened", state(3, "2027-04-03", 3), again.state.plain())
        assertEquals(1, currentPosition(question))
        assertEquals(GradingResult.AlreadyRecorded(again.attempt, again.state), reviews.grade(question, forgot))
        val replayed = db.dump()
        reviews.rebuildStates()
        assertEquals(replayed, db.dump())
    }

    @Test
    fun undoingATypedAnswerReturnsToTheFieldWithItsText() = runBlocking {
        val question = question(typed = true, helped = true)
        val states = db.dump().getValue("review_states")
        reviews.grade(question, Answer.Typed("fuy"))
        assertEquals(state(0, "2027-03-26", 1), reviews.state(form).plain())

        assertTrue(reviews.undoLast(question))
        db.reopen()
        assertNull("The item is new again", reviews.state(form))
        assertEquals(states, db.dump().getValue("review_states"))
        assertEquals(0, currentPosition(question))
        assertEquals(1, db.long("SELECT COUNT(*) FROM session_occurrences WHERE phase = 'QUESTION' AND draftText = 'fuy' AND helped"))

        val again = reviews.grade(question, Answer.Typed("fui")) as GradingResult.Recorded
        assertEquals(Grade.Hit, again.attempt.grade)
        assertTrue("Help is never taken back", again.attempt.helped)
    }

    @Test
    fun spokenAnswerIsNeverAMistakeAndLeavesNoText() = runBlocking {
        val question = question(typed = true)
        assertEquals(GradingResult.Refused(RefusalReason.WRONG_PHASE), reviews.grade(question, Answer.Spoken(listOf("fui"))))
        db.execute("UPDATE session_occurrences SET answerMethod = 'SPOKEN' WHERE sessionId = '${question.sessionId}'")
        val before = db.dump()
        for (heard in listOf(listOf("fuera"), listOf("nada"), listOf(""), listOf("fuera", "fui"), listOf("nada", "fui"))) {
            assertEquals("$heard", GradingResult.NotHeard, reviews.grade(question, Answer.Spoken(heard)))
        }
        assertEquals("Nothing was stored", before, db.dump())

        val hit = reviews.grade(question, Answer.Spoken(listOf("Yo fui."))) as GradingResult.Recorded
        assertEquals(Grade.Hit, hit.attempt.grade)
        assertEquals(AnswerSource.SPOKEN, hit.attempt.source)
        assertEquals(1, db.long("SELECT COUNT(*) FROM session_occurrences WHERE phase = 'CHECKED' AND draftText = ''"))

        assertTrue(reviews.undoLast(question))
        assertEquals("The solution has been seen", 1, db.long("SELECT COUNT(*) FROM session_occurrences WHERE phase = 'REVEALED'"))
        val judged = reviews.grade(question, Answer.SelfAssessed(knewIt = false)) as GradingResult.Recorded
        assertEquals(AnswerSource.SPOKEN, judged.attempt.source)
    }

    @Test
    fun confirmedSpokenAnswerIsStoredOnceWithoutAnyText() = runBlocking {
        val question = question(typed = true)
        assertEquals(GradingResult.Refused(RefusalReason.WRONG_PHASE), reviews.grade(question, Answer.SpokenConfirmed))
        db.execute("UPDATE session_occurrences SET answerMethod = 'SPOKEN' WHERE sessionId = '${question.sessionId}'")
        assertEquals(GradingResult.NotHeard, reviews.grade(question, Answer.Spoken(listOf("fuera"))))

        val hit = reviews.grade(question, Answer.SpokenConfirmed) as GradingResult.Recorded
        assertEquals(Grade.Hit, hit.attempt.grade)
        assertEquals(AnswerSource.SPOKEN, hit.attempt.source)
        assertFalse(hit.attempt.helped)
        assertTrue(reviews.grade(question, Answer.SpokenConfirmed) is GradingResult.AlreadyRecorded)
        assertEquals(1, db.long("SELECT COUNT(*) FROM attempts"))
        assertEquals(1, db.long("SELECT COUNT(*) FROM session_occurrences WHERE phase = 'CHECKED' AND draftText = ''"))

        assertTrue(reviews.undoLast(question))
        assertEquals(1, db.long("SELECT COUNT(*) FROM attempts WHERE voidedAt IS NOT NULL"))
        assertEquals(1, db.long("SELECT COUNT(*) FROM session_occurrences WHERE phase = 'REVEALED'"))
        assertEquals("Now only a judgement", GradingResult.Refused(RefusalReason.WRONG_PHASE), reviews.grade(question, Answer.SpokenConfirmed))
    }

    @Test
    fun chosenOptionIsGradedStrictlyAndLeavesNoTextWhenUndone() = runBlocking {
        val question = question(typed = true)
        db.execute("UPDATE session_occurrences SET answerMethod = 'MULTIPLE_CHOICE' WHERE sessionId = '${question.sessionId}'")
        assertEquals(
            "Only an option may be chosen",
            GradingResult.Refused(RefusalReason.WRONG_PHASE), reviews.grade(question, Answer.Typed("fui")),
        )
        val wrong = reviews.grade(question, Answer.Chosen("fuí"), AccentPolicy.LENIENT) as GradingResult.Recorded
        assertEquals("No accent is forgiven", Grade.Miss(Mistake.ACCENT), wrong.attempt.grade)
        assertEquals(AnswerSource.MULTIPLE_CHOICE, wrong.attempt.source)
        assertEquals(1, db.long("SELECT COUNT(*) FROM session_occurrences WHERE phase = 'CHECKED' AND draftText = 'fuí'"))

        assertTrue(reviews.undoLast(question))
        assertEquals(0, db.long("SELECT COUNT(*) FROM session_occurrences WHERE draftText <> ''"))
        val right = reviews.grade(question, Answer.Chosen("fui")) as GradingResult.Recorded
        assertEquals(Grade.Hit, right.attempt.grade)
    }

    @Test
    fun onlyTheLastGradeOfAnOpenRoundCanBeUndone() = runBlocking {
        suspend fun refused(question: OccurrenceKey) {
            val before = db.dump()
            assertFalse(reviews.undoLast(question))
            assertEquals(before, db.dump())
        }
        val first = question()
        refused(first)
        addOccurrence(first.sessionId, position = 1, itemId = "ir.pret.1sg", phase = "REVEALED")
        val second = first.copy(position = 1)
        reviews.grade(first, knewIt)
        reviews.grade(second, knewIt)
        refused(first)
        refused(first.copy(position = 7))
        refused(OccurrenceKey("none", 0))
        assertTrue("From the summary", reviews.undoLast(second))
        assertTrue("One after another", reviews.undoLast(first))
        assertEquals(0, currentPosition(first))
        reviews.grade(first, knewIt)
        closeSessions()
        refused(first)

        val typed = question(typed = true)
        reviews.grade(typed, Answer.Typed("fui"))
        db.execute("UPDATE session_occurrences SET phase = 'DONE' WHERE sessionId = '${typed.sessionId}'")
        db.execute("UPDATE sessions SET currentPosition = 1 WHERE id = '${typed.sessionId}'")
        refused(typed)
    }

    @Test
    fun failedUndoLeavesTheGrade() {
        val question = question()
        runBlocking { reviews.grade(question, knewIt) }
        db.execute("CREATE TRIGGER fail_undo BEFORE UPDATE ON sessions BEGIN SELECT RAISE(ABORT, 'test'); END")
        val before = db.dump()
        assertThrows(SQLiteException::class.java) { runBlocking { reviews.undoLast(question) } }
        assertEquals(before, db.dump())
        db.execute("DROP TRIGGER fail_undo")
        assertTrue(runBlocking { reviews.undoLast(question) })
    }

    @Test
    fun accentPolicyDecidesWhetherAnythingIsStored() = runBlocking {
        val question = question(typed = true)
        val before = db.dump()
        assertEquals(GradingResult.AccentRetry, reviews.grade(question, Answer.Typed("fuí"), AccentPolicy.RETRY_ONCE))
        assertEquals("Nothing at all is stored", before, db.dump())
        val strict = reviews.grade(question, Answer.Typed("fuí"), AccentPolicy.STRICT) as GradingResult.Recorded
        assertEquals(Grade.Miss(Mistake.ACCENT), strict.attempt.grade)
        assertEquals(2, db.long("SELECT gradingVersion FROM attempts"))

        val lenient = reviews.grade(question(typed = true), Answer.Typed("fuí"), AccentPolicy.LENIENT) as GradingResult.Recorded
        assertEquals(Grade.Hit, lenient.attempt.grade)
        val otherForm = question(typed = true)
        val other = reviews.grade(otherForm, Answer.Typed("fuese"), AccentPolicy.LENIENT) as GradingResult.Recorded
        assertEquals(Grade.Miss(Mistake.OTHER_FORM), other.attempt.grade)
    }

    @Test
    fun failedWriteLeavesNoTrace() {
        val question = question(typed = true)
        db.execute("CREATE TRIGGER fail_state BEFORE INSERT ON review_states BEGIN SELECT RAISE(ABORT, 'test'); END")
        val before = db.dump()
        assertThrows(SQLiteException::class.java) { runBlocking { reviews.grade(question, Answer.Typed("fui")) } }
        assertEquals(before, db.dump())

        db.execute("DROP TRIGGER fail_state")
        assertTrue(runBlocking { reviews.grade(question, Answer.Typed("fui")) } is GradingResult.Recorded)
    }

    @Test
    fun commandsThatDoNotFitAreRefused() = runBlocking {
        val hidden = question(phase = "QUESTION")
        addOccurrence(hidden.sessionId, position = 1, itemId = "ir.pret.1sg", phase = "REVEALED")
        suspend fun refused(reason: RefusalReason, occurrence: OccurrenceKey, answer: Answer) {
            val before = db.dump()
            assertEquals(GradingResult.Refused(reason), reviews.grade(occurrence, answer))
            assertEquals(before, db.dump())
        }
        refused(RefusalReason.WRONG_PHASE, hidden, knewIt)
        refused(RefusalReason.WRONG_PHASE, hidden, Answer.Typed("fui"))
        refused(RefusalReason.NOT_CURRENT, hidden.copy(position = 1), knewIt)
        refused(RefusalReason.UNKNOWN_QUESTION, hidden.copy(position = 7), knewIt)
        refused(RefusalReason.UNKNOWN_QUESTION, OccurrenceKey("none", 0), knewIt)
        refused(RefusalReason.BLANK_ANSWER, question(typed = true), Answer.Typed("  "))

        val closed = question()
        closeSessions()
        refused(RefusalReason.SESSION_CLOSED, closed, knewIt)
    }

    @Test
    fun dayIsTheLocalDateInTheCurrentZone() = runBlocking {
        now = Instant.parse("2026-12-31T23:30:00Z")
        val inMadrid = (reviews.grade(question(), knewIt) as GradingResult.Recorded)
        assertEquals(LocalDate.parse("2027-01-01"), inMadrid.attempt.day)
        assertEquals(state(1, "2027-01-03", 1), inMadrid.state.plain())

        zone = ZoneId.of("America/New_York")
        val inNewYork = (reviews.grade(question(), knewIt) as GradingResult.Recorded)
        assertEquals(LocalDate.parse("2026-12-31"), inNewYork.attempt.day)
        assertEquals("America/New_York", inNewYork.attempt.zone.id)
        assertEquals("Early in the new zone, so the date stays", state(1, "2027-01-03", 2), inNewYork.state.plain())
    }

    /** Without the memory, whose numbers have tests of their own. */
    private fun ReviewState?.plain() = this?.copy(memory = null)

    private fun state(step: Int, due: String, lastSeq: Long) = ReviewState(step, LocalDate.parse(due), lastSeq)

    private fun currentPosition(question: OccurrenceKey) =
        db.long("SELECT currentPosition FROM sessions WHERE id = '${question.sessionId}'").toInt()

    private fun closeSessions() = db.execute("UPDATE sessions SET openKind = NULL, endedAt = 1")

    /** Opens a new round with one question, closing the previous one. Planning rounds is a later stage. */
    private fun question(
        itemId: String = form.id,
        itemKind: String = "FORM",
        sessionKind: String = "PRACTICE",
        answers: String = """["fui"]""",
        typed: Boolean = false,
        helped: Boolean = false,
        phase: String = if (typed) "QUESTION" else "REVEALED",
    ): OccurrenceKey {
        closeSessions()
        val id = "s${++sessions}"
        db.execute(
            """
            INSERT INTO sessions(id, kind, openKind, correctionsOnly, filters, seed, plannerVersion, answerMethod,
                currentPosition, startedAt, endedAt)
            VALUES ('$id', '$sessionKind', '$sessionKind', 0, '{}', 7, 1, '${method(typed)}', 0, 0, NULL)
            """,
        )
        addOccurrence(id, 0, itemId, phase, itemKind, answers, typed, helped)
        return OccurrenceKey(id, 0)
    }

    private fun addOccurrence(
        sessionId: String,
        position: Int,
        itemId: String,
        phase: String,
        itemKind: String = "FORM",
        answers: String = """["fui"]""",
        typed: Boolean = false,
        helped: Boolean = false,
    ) = db.execute(
        """
        INSERT INTO session_occurrences(sessionId, position, kind, itemId, contentRevision, answerSnapshot, phase,
            answerMethod, helped, draftText, draftCursor, draftVersion)
        VALUES ('$sessionId', $position, '$itemKind', '$itemId', 1, '$answers', '$phase', '${method(typed)}',
            ${if (helped) 1 else 0}, '', 0, 0)
        """,
    )

    private fun method(typed: Boolean) = if (typed) "TYPED" else "IN_MIND"
}
