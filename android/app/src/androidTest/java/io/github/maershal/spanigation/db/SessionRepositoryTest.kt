package io.github.maershal.spanigation.db

import android.database.sqlite.SQLiteException
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.data.course.RoomCourseProgressRepository
import io.github.maershal.spanigation.data.learning.RoomReviewRepository
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.domain.content.Level
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Regularity
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.course.CourseMode
import io.github.maershal.spanigation.domain.course.CourseProgress
import io.github.maershal.spanigation.domain.course.CourseScore
import io.github.maershal.spanigation.domain.learning.Answer
import io.github.maershal.spanigation.domain.learning.Grade
import io.github.maershal.spanigation.domain.learning.GradingResult
import io.github.maershal.spanigation.domain.learning.ItemKey
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.OccurrenceKey
import io.github.maershal.spanigation.domain.learning.OccurrencePhase
import io.github.maershal.spanigation.domain.learning.ReviewState
import io.github.maershal.spanigation.domain.learning.Session
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.HintPermission
import io.github.maershal.spanigation.domain.library.PracticeTarget
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Planning and resuming against a real database file. The planner itself is covered by JVM tests. */
@RunWith(AndroidJUnit4::class)
class SessionRepositoryTest {
    @get:Rule
    val db = TestDatabase()

    private var now: Instant = Instant.parse("2026-12-20T11:00:00Z")
    private var seed = 7L
    private val zone = ZoneId.of("Europe/Madrid")
    private val clock = object : Clock() {
        override fun instant() = now
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId) = this
    }

    private val sessions get() = RoomSessionRepository(db.database, db.repository, clock, { zone }) { seed++ }
    private val reviews get() = RoomReviewRepository(db.database, clock) { zone }

    private val practice = SessionRequest(ItemKind.FORM)
    private val quiz = SessionRequest(ItemKind.EXERCISE, answerMethod = AnswerMethod.TYPED)

    // Mistaken forms

    @Test
    fun sniperRoundAsksForExactlyTheNamedForms() = runBlocking {
        db.loadStarterDeck()
        // Learned and not due, switched off, and withdrawn.
        val first = started(practice)
        gradeAll { true }
        sessions.close(first.id)
        val learned = first.questions.first().item.id
        db.repository.setInPractice(PracticeTarget.FORM, "hablar.pret.3sg", false)
        db.execute("UPDATE forms SET active = 0 WHERE id = 'hablar.pret.2pl'")

        val result = sessions.startSniper(listOf(learned, "hablar.pret.3sg", "hablar.pret.2pl"), AnswerMethod.TYPED)
        val round = (result as StartResult.Started).session
        assertEquals(setOf(learned, "hablar.pret.3sg"), round.questions.map { it.item.id }.toSet())
        assertTrue(round.questions.all { it.answerMethod == AnswerMethod.TYPED && it.pronoun != null })
        assertTrue(round.filter.isSniper)
        assertFalse(round.correctionsOnly)
        db.reopen()
        assertEquals(round, sessions.resume(ItemKind.FORM))
    }

    @Test
    fun sniperRoundDoesNotReplaceAnOpenOne() = runBlocking {
        db.loadStarterDeck()
        val open = started(practice)
        val before = db.dump()
        assertEquals(StartResult.AlreadyOpen(open), sessions.startSniper(listOf("hablar.pret.3sg"), AnswerMethod.TYPED))
        assertEquals(before, db.dump())
        sessions.close(open.id)
        assertTrue(sessions.startSniper(listOf("hablar.pret.3sg"), AnswerMethod.TYPED) is StartResult.Started)
    }

    @Test
    fun sniperRoundNeedsFromOneToTenKnownForms() = runBlocking {
        db.loadStarterDeck()
        val before = db.dump()
        assertEquals(StartResult.NothingToAsk(null), sessions.startSniper(listOf("none.pret.3sg"), AnswerMethod.TYPED))
        val eleven = db.repository.formCandidates().take(11).map { it.formId }
        for (forms in listOf(emptyList(), eleven)) {
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { sessions.startSniper(forms, AnswerMethod.TYPED) }
            }
        }
        assertEquals(before, db.dump())
    }

    @Test
    fun mistakesOfASniperRoundCanBeRepeatedAlone() = runBlocking {
        db.loadStarterDeck()
        val forms = listOf("hablar.pret.3sg", "hablar.pret.1sg")
        val round = (sessions.startSniper(forms, AnswerMethod.IN_MIND) as StartResult.Started).session
        gradeAll { it != "hablar.pret.1sg" }
        assertEquals(1, sessions.overview(ItemKind.FORM, round.filter).first().toFix)
        val again = started(practice.copy(filter = round.filter, correctionsOnly = true))
        assertEquals(listOf("hablar.pret.1sg"), again.questions.map { it.item.id })
    }

    // The path

    @Test
    fun roundOfThePathStaysOpenBesidePracticeAndAQuiz() = runBlocking {
        db.import(MIXED_PACK)
        val round = started(practice)
        val sentence = started(quiz)
        val step = (sessions.startCourse(ItemKind.FORM, listOf("ir.pret.1sg", "ser.pret.1sg"), "L16", AnswerMethod.TYPED) as StartResult.Started).session
        assertEquals(listOf("L16", false, false), step.filter.run { listOf(courseStepId, isCourseCheck, isSniper) })
        assertEquals(setOf("ir.pret.1sg", "ser.pret.1sg"), step.questions.map { it.item.id }.toSet())
        assertEquals(StartResult.AlreadyOpen(step), sessions.startCourse(ItemKind.FORM, listOf("ir.impf.1sg"), "L18", AnswerMethod.TYPED))

        reviews.grade(checkNotNull(step.current).key, Answer.Typed("fui"))
        db.reopen()
        assertEquals(1, sessions.resumeCourse()?.let { sessions.attempts(it.id).size })
        assertEquals(round, sessions.resume(ItemKind.FORM))
        assertEquals(sentence, sessions.resume(ItemKind.EXERCISE))
        sessions.close(step.id)
        assertNull(sessions.resumeCourse())
    }

    @Test
    fun milestoneAsksForItsSentencesAlsoAfterARestart() = runBlocking {
        db.import(MIXED_PACK)
        val result = sessions.startCourse(ItemKind.EXERCISE, listOf("mixed-01.01"), "M2", AnswerMethod.TYPED, isCheck = true)
        val round = (result as StartResult.Started).session
        assertEquals(ItemKind.EXERCISE, round.kind)
        assertEquals(exercise("mixed-01.01"), round.questions.single().item)
        db.reopen()
        assertEquals(round, sessions.resumeCourse())
        assertTrue(round.filter.isCourseCheck)
        assertNull("Not a quiz", sessions.resume(ItemKind.EXERCISE))
    }

    @Test
    fun answeredRoundOfThePathDoesNotBlockTheNext() = runBlocking {
        db.import(MIXED_PACK)
        assertEquals(StartResult.NothingToAsk(null), sessions.startCourse(ItemKind.FORM, listOf("none.pres.1sg"), "L01", AnswerMethod.TYPED))
        val first = (sessions.startCourse(ItemKind.FORM, listOf("ir.pret.1sg"), "L16", AnswerMethod.TYPED) as StartResult.Started).session
        val question = checkNotNull(first.current).key
        reviews.grade(question, Answer.Typed("fui"))
        sessions.advance(question)
        assertTrue(sessions.startCourse(ItemKind.FORM, listOf("ir.impf.1sg"), "L18", AnswerMethod.TYPED) is StartResult.Started)
    }

    /** The result and the end of the round are one step, so no round can count twice. */
    @Test
    fun resultOfARoundIsStoredOnce() = runBlocking {
        db.import(MIXED_PACK)
        val progress = RoomCourseProgressRepository(db.database, sessions, clock)
        suspend fun finish(mode: CourseMode, score: CourseScore): Boolean {
            val round = (sessions.startCourse(ItemKind.FORM, listOf("ir.pret.1sg"), "L16", AnswerMethod.TYPED) as StartResult.Started).session
            return progress.finish(round.id, "L16", mode, score).also {
                assertFalse("Closed already", progress.finish(round.id, "L16", mode, score))
            }
        }
        assertTrue(finish(CourseMode.QUIZ, CourseScore(1, 5)))
        assertTrue(finish(CourseMode.CHECK, CourseScore(7, 10)))
        assertEquals(mapOf("L16" to CourseProgress(quizzesDone = 1)), progress.progress.first())
        assertTrue(finish(CourseMode.CHECK, CourseScore(9, 10)))
        assertTrue(finish(CourseMode.CHECK, CourseScore(8, 10)))
        assertEquals(mapOf("L16" to CourseProgress(1, now, CourseScore(9, 10))), progress.progress.first())
    }

    // Practice

    @Test
    fun wholePlanIsStoredAndSurvivesRestart() = runBlocking {
        db.loadStarterDeck()
        val session = started(practice)
        assertEquals("The same plan as on the JVM", JVM_PLAN_FOR_SEED_7, session.questions.map { "${it.item.id}/${it.pronoun}" })
        assertTrue(session.questions.all { it.phase == OccurrencePhase.QUESTION && it.answers.isNotEmpty() && it.revision == 1 })
        assertEquals(10, db.long("SELECT COUNT(*) FROM session_occurrences"))

        val stored = db.dump()
        db.reopen()
        assertEquals(session, sessions.resume(ItemKind.FORM))
        assertEquals(StartResult.AlreadyOpen(session), sessions.start(practice))
        assertEquals("Opening again must not write anything", stored, db.dump())
        assertNull("Quizzes have their own round", sessions.resume(ItemKind.EXERCISE))
    }

    @Test
    fun roundHasTheRequestedLength() = runBlocking {
        db.loadStarterDeck()
        for (size in listOf(5, 15, 30)) {
            val session = started(practice.copy(maxQuestions = size))
            assertEquals(size, session.questions.size)
            assertEquals(4, session.plannerVersion)
            assertEquals(size, sessions.overview(ItemKind.FORM, maxQuestions = size).first().nextRoundSize)
            db.reopen()
            assertEquals(session, sessions.resume(ItemKind.FORM))
            sessions.close(session.id)
        }
        db.execute("UPDATE verbs SET active = 0 WHERE id <> 'hacer'")
        assertEquals("No more than there is", 6, started(practice.copy(maxQuestions = 30)).questions.size)
    }

    /** The plan is stored with the round, so the planner that made it is not needed any more. */
    @Test
    fun roundOfTheEarlierPlannerIsResumedAndFinished() = runBlocking {
        db.loadStarterDeck()
        val session = started(practice)
        db.execute("UPDATE sessions SET plannerVersion = 1")
        db.reopen()
        assertEquals(session.copy(plannerVersion = 1), sessions.resume(ItemKind.FORM))
        assertEquals(10, gradeAll { true }.size)
    }

    @Test
    fun hintBeforeTheAnswerIsHelpForGood() = runBlocking {
        db.loadStarterDeck()
        val session = started(practice)
        val (first, second) = session.questions
        assertFalse("Not the current question", sessions.recordHelp(second.key))
        repeat(2) { assertTrue(sessions.recordHelp(first.key)) }
        db.reopen()
        assertEquals(first.copy(helped = true), sessions.resume(ItemKind.FORM)?.current)
        assertTrue(sessions.reveal(first.key))
        assertFalse("The solution is visible already", sessions.recordHelp(first.key))
        reviews.grade(first.key, Answer.SelfAssessed(true))
        assertEquals(listOf(true), sessions.attempts(session.id).map { it.helped })
        assertEquals("Help brings the card back", 0, reviews.state(first.item)?.step)
    }

    /** What was withdrawn between the two cards is passed over both ways. */
    @Test
    fun undoneCardIsResumedAcrossAWithdrawnOne() = runBlocking {
        db.loadStarterDeck()
        val session = started(practice)
        val ids = session.questions.map { it.item.id }
        gradeCurrent(session, knewIt = false)
        db.execute("UPDATE forms SET active = 0 WHERE id = '${ids[1]}'")
        val resumed = checkNotNull(sessions.resume(ItemKind.FORM))
        assertEquals(2, resumed.position)
        assertTrue(reviews.undoLast(session.questions[0].key))

        val back = checkNotNull(sessions.resume(ItemKind.FORM))
        assertEquals(ids[0] to OccurrencePhase.REVEALED, back.current?.let { it.item.id to it.phase })
        assertEquals(emptyList<Any>(), sessions.attempts(session.id).filterNot { it.isVoided })
        reviews.grade(session.questions[0].key, Answer.SelfAssessed(true))
        assertEquals(ids[2], sessions.resume(ItemKind.FORM)?.current?.item?.id)
    }

    @Test
    fun simultaneousStartsOpenOneRound() = runBlocking {
        db.loadStarterDeck()
        val repository = sessions
        val results = List(6) { async(Dispatchers.IO) { repository.start(practice) } }.awaitAll()
        val session = results.filterIsInstance<StartResult.Started>().single().session
        assertEquals(5, results.count { it == StartResult.AlreadyOpen(session) })
    }

    /** Acceptance test of stage 05. */
    @Test
    fun oneMistakeIsTheOnlyCardToRepeat() = runBlocking {
        db.loadStarterDeck()
        val asked = started(practice).questions[0]
        val failed = asked.item.id
        val graded = gradeAll { it != failed }
        assertEquals(10, graded.size)
        assertNull("The mistake is not added to the round", checkNotNull(sessions.resume(ItemKind.FORM)).current)
        db.reopen()

        val corrections = started(practice.copy(correctionsOnly = true))
        val question = corrections.questions.single()
        assertEquals(failed to asked.pronoun, question.item.id to question.pronoun)
        db.reopen()
        assertEquals(corrections, sessions.resume(ItemKind.FORM))

        gradeAll { true }
        assertEquals(
            "Nothing left to correct",
            StartResult.NothingToAsk(LocalDate.parse("2026-12-21")),
            sessions.start(practice.copy(correctionsOnly = true)),
        )
        assertEquals(11, db.long("SELECT COUNT(*) FROM attempts"))
    }

    @Test
    fun emptyAndShortPoolsAreReportedHonestly() = runBlocking {
        assertEquals(StartResult.NothingToAsk(null), sessions.start(practice))
        db.loadStarterDeck()
        val gerunds = SessionFilter(FormFilter(categories = setOf(VerbCategory.GERUND)))
        val before = db.dump()
        assertEquals(StartResult.NothingToAsk(null), sessions.start(practice.copy(filter = gerunds)))
        assertEquals(StartResult.NothingToAsk(null), sessions.start(quiz))
        assertEquals(StartResult.NothingToAsk(null), sessions.start(practice.copy(correctionsOnly = true)))
        assertEquals("No empty rounds in the database", before, db.dump())

        db.execute("UPDATE verbs SET active = 0 WHERE id NOT IN ('hacer', 'comer', 'hablar')")
        val ustedOnly = SessionFilter(FormFilter(persons = setOf(Person.THIRD_SINGULAR), pronouns = setOf("usted")))
        val short = started(practice.copy(filter = ustedOnly))
        assertEquals(setOf("hacer.pret.3sg", "comer.pret.3sg", "hablar.pret.3sg"), short.questions.map { it.item.id }.toSet())
        assertTrue(short.questions.all { it.pronoun == "usted" })

        gradeAll { true }
        assertEquals(StartResult.NothingToAsk(LocalDate.parse("2026-12-22")), sessions.start(practice.copy(filter = ustedOnly)))
    }

    @Test
    fun dueCardOutsideTheFilterWaits() = runBlocking {
        db.loadStarterDeck()
        fun only(person: Person) = SessionFilter(FormFilter(persons = setOf(person)))
        val failed = started(practice.copy(filter = only(Person.SECOND_SINGULAR))).questions[0].item.id
        gradeAll { it != failed }
        val waiting = reviews.state(form(failed))

        val vosotros = started(practice.copy(filter = only(Person.SECOND_PLURAL)))
        assertTrue(vosotros.questions.all { it.item.id.endsWith(".2pl") })
        sessions.close(vosotros.id)

        assertEquals(0, waiting?.step)
        assertEquals(waiting, reviews.state(form(failed)))
        val back = started(practice.copy(filter = only(Person.SECOND_SINGULAR)))
        assertTrue(back.questions.any { it.item.id == failed })
        assertTrue(back.questions.all { it.item.id.endsWith(".2sg") })
    }

    @Test
    fun changingTheWayOfAnsweringKeepsThePlan() = runBlocking {
        db.loadStarterDeck()
        val session = started(practice)
        gradeCurrent(session, knewIt = true)
        assertTrue(sessions.setAnswerMethod(session.id, AnswerMethod.TYPED))
        db.reopen()

        val typed = checkNotNull(sessions.resume(ItemKind.FORM))
        assertEquals(AnswerMethod.TYPED, typed.answerMethod)
        assertEquals(session.questions.map { it.item to it.pronoun }, typed.questions.map { it.item to it.pronoun })
        assertEquals(listOf(AnswerMethod.IN_MIND) + List(9) { AnswerMethod.TYPED }, typed.questions.map { it.answerMethod })

        val question = checkNotNull(typed.current)
        assertTrue(reviews.grade(question.key, Answer.Typed(question.answers.first())) is GradingResult.Recorded)
        val before = db.dump()
        assertFalse("The solution is already visible", sessions.setAnswerMethod(session.id, AnswerMethod.IN_MIND))
        assertFalse(sessions.setAnswerMethod("none", AnswerMethod.IN_MIND))
        assertEquals(before, db.dump())
    }

    /** A card that could not be asked as chosen is remembered as it was really asked. The rest of the round is not touched. */
    @Test
    fun revealingRemembersHowTheCardWasShown() = runBlocking {
        db.loadStarterDeck()
        val session = started(SessionRequest(ItemKind.FORM, answerMethod = AnswerMethod.AUDIO_ONLY))
        val question = checkNotNull(session.current)
        assertFalse("Never shown like this", sessions.reveal(question.key, AnswerMethod.MULTIPLE_CHOICE))
        assertTrue(sessions.reveal(question.key))
        db.reopen()

        val resumed = checkNotNull(sessions.resume(ItemKind.FORM))
        assertEquals(AnswerMethod.AUDIO_ONLY, resumed.answerMethod)
        assertEquals(
            listOf(AnswerMethod.IN_MIND) + List(9) { AnswerMethod.AUDIO_ONLY },
            resumed.questions.map { it.answerMethod },
        )
        reviews.grade(question.key, Answer.SelfAssessed(true))
        val second = checkNotNull(sessions.resume(ItemKind.FORM)?.current)
        assertTrue(sessions.reveal(second.key, AnswerMethod.AUDIO_ONLY))
        assertTrue(reviews.grade(second.key, Answer.SelfAssessed(true)) is GradingResult.Recorded)
        assertEquals(1, db.long("SELECT COUNT(*) FROM attempts WHERE answerMethod = 'AUDIO_ONLY'"))
        assertEquals(1, db.long("SELECT COUNT(*) FROM attempts WHERE answerMethod = 'IN_MIND'"))
    }

    @Test
    fun bookBeforeTheAnswerIsHelpAndAfterwardsIsNot() = runBlocking {
        db.loadStarterDeck()
        val session = started(practice)
        val (first, second, third) = session.questions
        val asked = first.item.id
        val another = "${first.item.id.substringBefore('.')}.pret.2pl"
        assertFalse("Not the current question", sessions.openBook(second.key))
        assertFalse("The book is closed", sessions.setUnfolded(first.key, another, true))

        assertTrue(sessions.openBook(first.key))
        // Every command may be repeated without changing the result.
        repeat(2) { assertTrue(sessions.setUnfolded(first.key, another, true)) }
        assertTrue("A repeated command does not fold anything", sessions.openBook(first.key))
        db.reopen()
        val both = setOf(asked, another)
        assertEquals(first.copy(helped = true, openBookForms = both), sessions.resume(ItemKind.FORM)?.current)
        for (form in both) repeat(2) { assertTrue(sessions.setUnfolded(first.key, form, false)) }
        db.reopen()
        assertEquals(
            "Open with every row folded is not closed",
            first.copy(helped = true, openBookForms = emptySet()), sessions.resume(ItemKind.FORM)?.current,
        )
        assertTrue(sessions.closeBook(first.key))
        assertFalse(sessions.closeBook(first.key))
        assertEquals(first.copy(helped = true), sessions.resume(ItemKind.FORM)?.current)
        assertEquals("Looking things up is not a grade", 0, db.long("SELECT COUNT(*) FROM attempts"))
        gradeCurrent(session, knewIt = true)

        assertTrue(sessions.reveal(second.key))
        assertTrue(sessions.openBook(second.key))
        assertTrue(sessions.closeBook(second.key))
        assertFalse(checkNotNull(sessions.resume(ItemKind.FORM)?.current).helped)
        reviews.grade(second.key, Answer.SelfAssessed(true))

        sessions.setAnswerMethod(session.id, AnswerMethod.TYPED)
        reviews.grade(third.key, Answer.Typed(third.answers.first()))
        assertTrue(sessions.openBook(third.key))
        assertTrue(sessions.closeBook(third.key))
        assertEquals(listOf(true, false, false), sessions.attempts(session.id).map { it.helped })
        assertEquals(listOf(true, false, false), db.database.openHelper.readableDatabase
            .query("SELECT helped FROM session_occurrences WHERE position < 3 ORDER BY position")
            .use { rows -> buildList { while (rows.moveToNext()) add(rows.getInt(0) == 1) } })
    }

    @Test
    fun bookTakesOnlyFormsOfItsOwnPage() = runBlocking {
        db.loadStarterDeck()
        val first = checkNotNull(started(practice).current)
        val verb = first.item.id.substringBefore('.')
        val otherVerb = if (verb == "conseguir") "hacer" else "conseguir"
        db.execute("UPDATE forms SET category = 'ind.impf' WHERE id = '$verb.pret.2sg'")
        assertTrue(sessions.openBook(first.key))
        val before = db.dump()
        for (foreign in listOf("$otherVerb.pret.1sg", "$verb.pret.2sg", "nobody.pret.1sg", "")) {
            for (isUnfolded in listOf(true, false)) {
                assertFalse(foreign, sessions.setUnfolded(first.key, foreign, isUnfolded))
            }
        }
        assertEquals(before, db.dump())
        assertTrue(sessions.setUnfolded(first.key, "$verb.pret.1pl", true))
    }

    /** The book is left open on purpose, as if the round had moved on or ended before a late command arrived. */
    @Test
    fun lateBookCommandsChangeNothing() = runBlocking {
        db.loadStarterDeck()
        val session = started(practice.copy(answerMethod = AnswerMethod.TYPED))
        val (first, second) = session.questions
        suspend fun assertIgnored(key: OccurrenceKey, formId: String) {
            val before = db.dump()
            assertFalse(sessions.setUnfolded(key, formId, true))
            assertFalse(sessions.setUnfolded(key, formId, false))
            assertFalse(sessions.closeBook(key))
            assertFalse(sessions.openBook(key))
            assertEquals(before, db.dump())
        }

        reviews.grade(first.key, Answer.DontKnow)
        assertTrue(sessions.openBook(first.key))
        assertTrue(sessions.advance(first.key))
        assertIgnored(first.key, first.item.id)

        assertTrue(sessions.openBook(second.key))
        assertTrue(sessions.close(session.id))
        assertIgnored(second.key, second.item.id)
    }

    @Test
    fun withdrawnOrChangedQuestionsAreSkippedWithoutPenalty() = runBlocking {
        db.loadStarterDeck()
        val session = started(practice)
        val ids = session.questions.map { it.item.id }
        reveal(session, 0)
        db.execute("UPDATE forms SET active = 0 WHERE id = '${ids[0]}'")
        db.execute("UPDATE answers SET text = 'changed' WHERE formId = '${ids[1]}'")
        db.execute("UPDATE verbs SET active = 0 WHERE id = '${ids[2].substringBefore('.')}'")
        // A corrected translation raises the revision but does not change the key.
        db.execute("UPDATE forms SET revision = 2 WHERE id = '${ids[3]}'")
        db.execute("UPDATE verbs SET pl = 'inaczej' WHERE id = '${ids[3].substringBefore('.')}'")

        val resumed = checkNotNull(sessions.resume(ItemKind.FORM))
        assertEquals(ids[3], resumed.current?.item?.id)
        assertEquals(List(3) { OccurrencePhase.SKIPPED } + List(7) { OccurrencePhase.QUESTION }, resumed.questions.map { it.phase })
        assertEquals(ids, resumed.questions.map { it.item.id })
        assertEquals(0, db.long("SELECT COUNT(*) FROM attempts"))
        assertEquals(0, db.long("SELECT COUNT(*) FROM review_states"))
        assertEquals(resumed, sessions.resume(ItemKind.FORM))

        // A graded question stays as it is, even when its content goes away while the result is on screen.
        sessions.setAnswerMethod(session.id, AnswerMethod.TYPED)
        reviews.grade(checkNotNull(resumed.current).key, Answer.DontKnow)
        db.execute("UPDATE forms SET active = 0")
        val checked = checkNotNull(sessions.resume(ItemKind.FORM))
        assertEquals(OccurrencePhase.CHECKED, checked.current?.phase)
        assertEquals(1, db.long("SELECT COUNT(*) FROM review_states"))
    }

    @Test
    fun roundWithNothingLeftDoesNotBlockANewOne() = runBlocking {
        db.loadStarterDeck()
        val session = started(practice)
        db.execute("UPDATE verbs SET active = 0")
        assertNull(checkNotNull(sessions.resume(ItemKind.FORM)).current)
        db.execute("UPDATE verbs SET active = 1")
        assertNotEquals(session.id, started(practice).id)
        assertFalse("Closed already", sessions.close(session.id))
    }

    @Test
    fun failedWriteLeavesNoRound() {
        runBlocking { db.loadStarterDeck() }
        db.execute(
            """
            CREATE TRIGGER fail_plan BEFORE INSERT ON session_occurrences WHEN NEW.position = 5
            BEGIN SELECT RAISE(ABORT, 'test'); END
            """,
        )
        val before = db.dump()
        assertThrows(SQLiteException::class.java) { runBlocking { sessions.start(practice) } }
        assertEquals(before, db.dump())
        db.execute("DROP TRIGGER fail_plan")
        runBlocking { started(practice) }
    }

    @Test
    fun filtersAreFrozenWithTheRound() = runBlocking {
        db.import(MIXED_PACK)
        val filter = SessionFilter(
            FormFilter(
                categories = setOf(VerbCategory.PRETERITE, VerbCategory.IMPERFECT),
                persons = setOf(Person.FIRST_SINGULAR),
                pronouns = setOf("yo"),
                regularities = setOf(null, Regularity.IRREGULAR),
                pronominal = setOf(null, false),
                maxRank = 100,
                includeUnranked = true,
            ),
            levels = setOf(Level.A2),
            topics = setOf("podróż"),
        )
        started(practice.copy(filter = filter))
        started(quiz.copy(filter = filter))
        db.reopen()
        assertEquals(filter, sessions.resume(ItemKind.FORM)?.filter)
        assertEquals(filter, sessions.resume(ItemKind.EXERCISE)?.filter)
    }

    /** E.g. written by a newer version. The questions do not depend on it, so the round goes on. */
    @Test
    fun unreadableFilterDoesNotBlockTheRound() = runBlocking {
        db.loadStarterDeck()
        val session = started(practice.copy(filter = SessionFilter(FormFilter(persons = setOf(Person.SECOND_SINGULAR)))))
        for (text in listOf("{", "{\"categories\":[\"ind.none\"]}")) {
            db.execute("UPDATE sessions SET filters = '$text'")
            assertEquals(session.copy(filter = SessionFilter()), sessions.resume(ItemKind.FORM))
        }
        assertEquals(10, gradeAll { true }.size)
    }

    // New forms a day

    @Test
    fun limitOfNewFormsCountsWhatWasStartedTodayInAnyRound() = runBlocking {
        db.loadStarterDeck()
        suspend fun limited() = sessions.overview(ItemKind.FORM, newPerDay = 10).first()
        assertEquals(listOf(72, 10, 10), limited().let { listOf(it.newCount, it.newToday, it.available) })

        val sniper = sessions.startSniper(listOf("hacer.pret.2sg", "hacer.pret.1sg"), AnswerMethod.IN_MIND) as StartResult.Started
        gradeAll { it != "hacer.pret.2sg" }
        sessions.close(sniper.session.id)
        assertEquals(listOf(70, 8, 1), limited().let { listOf(it.newCount, it.newToday, it.toFix) })

        val rest = started(practice.copy(newPerDay = 10))
        assertEquals("The mistake and the eight left", 9, rest.questions.size)
        gradeAll { true }
        sessions.close(rest.id)
        val done = limited()
        assertEquals(listOf(62, 0, 0), listOf(done.newCount, done.newToday, done.available))
        assertTrue(done.isNewLimitReached)
        assertTrue(sessions.start(practice.copy(newPerDay = 10)) is StartResult.NothingToAsk)
        assertEquals("Without the limit", 10, started(practice).questions.size)
    }

    // Pace and rhythm

    @Test
    fun paceComesFromTheLatestFormsAnsweredTheSameWay() = runBlocking {
        db.import(MIXED_PACK)
        db.loadStarterDeck()
        assertEquals(9.0, sessions.secondsPerCard(AnswerMethod.IN_MIND), 0.0)

        val round = started(practice)
        for (seconds in listOf(20L, 20L, 600L, 20L)) {
            now = now.plusSeconds(seconds)
            gradeCurrent(checkNotNull(sessions.resume(ItemKind.FORM)), knewIt = true)
        }
        // Typed cards and the ones after a break take other times.
        assertTrue(sessions.setAnswerMethod(round.id, AnswerMethod.TYPED))
        now = now.plusSeconds(50)
        val typed = checkNotNull(sessions.resume(ItemKind.FORM)?.current).key
        reviews.grade(typed, Answer.Typed("x"))
        sessions.advance(typed)
        assertEquals((3 * 20 + 90 + 12 * 9.0) / 16, sessions.secondsPerCard(AnswerMethod.IN_MIND), 1e-9)
        assertEquals((50 + 12 * 15.0) / 13, sessions.secondsPerCard(AnswerMethod.TYPED), 1e-9)

        // A sentence is no form, and neither a voided grade nor a placement test counts.
        val sentence = started(quiz)
        now = now.plusSeconds(30)
        reviews.grade(checkNotNull(sentence.current).key, Answer.Typed("x"))
        assertEquals((50 + 12 * 15.0) / 13, sessions.secondsPerCard(AnswerMethod.TYPED), 1e-9)
        db.execute("UPDATE attempts SET voidedAt = 1 WHERE position = 2 AND sessionId = '${round.id}'")
        assertEquals("The voided break goes to the next card", (2 * 20 + 90 + 12 * 9.0) / 15, sessions.secondsPerCard(AnswerMethod.IN_MIND), 1e-9)
        db.execute("UPDATE sessions SET kind = 'PLACEMENT_TEST', openKind = NULL WHERE id = '${round.id}'")
        assertEquals(9.0, sessions.secondsPerCard(AnswerMethod.IN_MIND), 0.0)
    }

    /** One mistake among well known cards that are due: it is neither the first nor the last. */
    @Test
    fun plannedRoundStartsAndEndsWithEasyCards() = runBlocking {
        db.loadStarterDeck()
        val failed = started(practice).questions[0].item.id
        gradeAll { it != failed }
        sessions.close(checkNotNull(sessions.resume(ItemKind.FORM)).id)
        now = now.plusSeconds(5 * 86_400L)
        val round = started(practice)
        assertEquals("Due and failed cards fill the round", 10, round.questions.size)
        assertTrue(round.questions.any { it.item.id == failed })
        assertNotEquals(failed, round.questions.first().item.id)
        assertNotEquals(failed, round.questions.last().item.id)
    }

    // Switched off in practice

    @Test
    fun formSwitchedOffStaysInTheOpenRoundAndLeavesTheNext() = runBlocking {
        db.loadStarterDeck()
        val failed = started(practice).questions[0].item.id
        gradeAll { it != failed }
        val open = started(practice)
        assertTrue("A correction always gets in", open.questions.any { it.item.id == failed })

        db.repository.setInPractice(PracticeTarget.FORM, failed, false)
        db.reopen()
        assertEquals("The open round is as it was", open, sessions.resume(ItemKind.FORM))
        assertTrue("It is still asked and graded", failed in gradeAll { it != failed })
        val waiting = checkNotNull(reviews.state(form(failed)))
        assertEquals(0, waiting.step)

        val overview = sessions.overview(ItemKind.FORM).first()
        assertEquals("Not counted as a mistake to repeat", 0, overview.toFix)
        assertTrue(sessions.start(practice.copy(correctionsOnly = true)) is StartResult.NothingToAsk)
        val next = started(practice)
        assertTrue(next.questions.none { it.item.id == failed })
        sessions.close(next.id)
        assertEquals(waiting, reviews.state(form(failed)))

        db.repository.setInPractice(PracticeTarget.FORM, failed, true)
        assertEquals(waiting, reviews.state(form(failed)))
        val back = started(practice.copy(correctionsOnly = true))
        assertEquals(listOf(failed), back.questions.map { it.item.id })
    }

    @Test
    fun verbSwitchedOffKeepsItsOpenQuestion() = runBlocking {
        db.loadStarterDeck()
        val session = started(practice)
        val current = checkNotNull(session.current)
        assertTrue(sessions.openBook(current.key))
        val before = sessions.resume(ItemKind.FORM)
        db.repository.setInPractice(PracticeTarget.VERB, current.item.id.substringBefore('.'), false)
        assertEquals(before, sessions.resume(ItemKind.FORM))
        gradeCurrent(session, knewIt = true)
        assertEquals(1, sessions.resume(ItemKind.FORM)?.position)
    }

    @Test
    fun everythingSwitchedOffLeavesAnEmptyPoolAndAWholeDictionary() = runBlocking {
        db.loadStarterDeck()
        val failed = started(practice).questions[0].item.id
        gradeAll { it != failed }
        sessions.close(checkNotNull(sessions.resume(ItemKind.FORM)).id)
        val states = db.dump().getValue("review_states")
        val verbs = db.repository.search().first()
        val ids = verbs.matches.map { it.verb.id }
        val full = sessions.overview(ItemKind.FORM).first()

        for (id in ids) db.repository.setInPractice(PracticeTarget.VERB, id, false)
        val empty = sessions.overview(ItemKind.FORM).first()
        assertEquals(listOf(0, 0, 0), listOf(empty.toFix, empty.available, empty.nextRoundSize))
        assertNull("The due days of hidden cards are not announced", empty.nextDueDay)
        assertEquals(StartResult.NothingToAsk(null), sessions.start(practice))
        assertEquals(verbs.matches.map { it.verb }, db.repository.search().first().matches.map { it.verb })

        for (id in ids) db.repository.setInPractice(PracticeTarget.VERB, id, true)
        assertEquals(full, sessions.overview(ItemKind.FORM).first())
        assertEquals(states, db.dump().getValue("review_states"))
    }

    /** The same open overview all the time, the way the screen keeps it. */
    @Test
    fun openOverviewFollowsTheSwitches() = runBlocking {
        db.loadStarterDeck()
        val available = Channel<Int>(Channel.UNLIMITED)
        val open = launch(Dispatchers.Default) {
            sessions.overview(ItemKind.FORM).collect { available.send(it.available) }
        }
        suspend fun next() = withTimeout(10_000) { available.receive() }
        assertEquals(72, next())
        db.repository.setInPractice(PracticeTarget.FORM, "hacer.pret.2sg", false)
        assertEquals(71, next())
        db.repository.setInPractice(PracticeTarget.VERB, "hacer", false)
        assertEquals(66, next())
        db.repository.setInPractice(PracticeTarget.VERB, "hacer", true)
        assertEquals(71, next())
        open.cancelAndJoin()
    }

    @Test
    fun starJoinsAnOpenOverviewOfFavourites() = runBlocking {
        db.loadStarterDeck()
        val available = Channel<Int>(Channel.UNLIMITED)
        val open = launch(Dispatchers.Default) {
            sessions.overview(ItemKind.FORM, SessionFilter(FormFilter(favoritesOnly = true))).collect { available.send(it.available) }
        }
        suspend fun next() = withTimeout(10_000) { available.receive() }
        assertEquals(0, next())
        db.repository.setFavorite("hacer", true)
        assertEquals(6, next())
        db.repository.setFavorite("hacer", false)
        assertEquals(0, next())
        open.cancelAndJoin()
    }

    // Quiz

    @Test
    fun sentencesOfAFormSwitchedOffLeaveTheNextQuiz() = runBlocking {
        val hotel = "madryt-demo-01.01"
        val museum = "madryt-demo-01.04"
        db.import(TestDatabase.sample("madryt-demo.json"))
        val target = "tener.pres.2pl"
        val quizAboutIt = quiz.copy(
            filter = SessionFilter(FormFilter(categories = setOf(VerbCategory.PRESENT), persons = setOf(Person.SECOND_PLURAL))),
        )
        val open = started(quizAboutIt.copy(filter = quizAboutIt.filter.copy(topics = setOf("hotel"))))
        db.repository.setInPractice(PracticeTarget.FORM, target, false)
        assertEquals("The open quiz is as it was", open, sessions.resume(ItemKind.EXERCISE))
        reviews.grade(checkNotNull(open.current).key, Answer.Typed("teneis"))
        sessions.close(open.id)
        val waiting = reviews.state(exercise(hotel))

        val corrections = quizAboutIt.copy(correctionsOnly = true)
        assertEquals("Neither the sentence nor a substitute", StartResult.NothingToAsk(null), sessions.start(corrections))
        val whole = started(quiz)
        assertEquals("The rest of the ten", 0, whole.questions.count { it.item.id == hotel || it.item.id == museum })
        sessions.close(whole.id)

        db.repository.setInPractice(PracticeTarget.VERB, "tener", false)
        db.repository.setInPractice(PracticeTarget.FORM, target, true)
        assertEquals("The verb is off", StartResult.NothingToAsk(null), sessions.start(corrections))
        db.repository.setInPractice(PracticeTarget.VERB, "tener", true)
        assertEquals(waiting, reviews.state(exercise(hotel)))
        val back = started(corrections).questions.single()
        assertEquals(museum to hotel, back.item.id to back.substituteFor)
    }

    /** The example from chapter D: after a mistake in the hotel sentence, the museum one is asked. */
    @Test
    fun otherSentenceIsGradedInsteadOfTheFailedOne() = runBlocking {
        val hotel = "madryt-demo-01.01"
        val museum = "madryt-demo-01.04"
        db.import(TestDatabase.sample("madryt-demo.json"))
        val tener = quiz.copy(filter = SessionFilter(FormFilter(categories = setOf(VerbCategory.PRESENT), persons = setOf(Person.SECOND_PLURAL))))
        val atHotel = tener.copy(filter = tener.filter.copy(topics = setOf("hotel")))

        val first = started(atHotel)
        assertEquals(listOf(hotel), first.questions.map { it.item.id })
        assertNull("The sentence itself says who it is about", first.questions.single().pronoun)
        reviews.grade(checkNotNull(first.current).key, Answer.Typed("teneis"))
        sessions.close(first.id)

        val sameTopic = started(atHotel.copy(correctionsOnly = true)).questions.single()
        assertEquals("No other sentence about a hotel", hotel to null, sameTopic.item.id to sameTopic.substituteFor)
        sessions.close(sameTopic.key.sessionId)

        val corrections = tener.copy(correctionsOnly = true)
        val substitute = started(corrections).questions.single()
        assertEquals(museum to hotel, substitute.item.id to substitute.substituteFor)
        // Choosing it changes nothing yet, and an unanswered round does not use up the turn.
        assertEquals(ReviewState(0, LocalDate.parse("2026-12-20"), 1), reviews.state(exercise(hotel))?.copy(memory = null))
        assertNull(reviews.state(exercise(museum)))
        sessions.close(substitute.key.sessionId)

        val again = started(corrections).questions.single()
        assertEquals(museum, again.item.id)
        reviews.grade(again.key, Answer.Typed("tenéis"))
        sessions.close(again.key.sessionId)
        assertEquals("The hotel still waits", ReviewState(0, LocalDate.parse("2026-12-20"), 1), reviews.state(exercise(hotel))?.copy(memory = null))
        assertEquals(ReviewState(1, LocalDate.parse("2026-12-22"), 2), reviews.state(exercise(museum))?.copy(memory = null))
        assertNull("Practice is not affected", reviews.state(form("tener.pres.2pl")))

        val back = started(corrections).questions.single()
        assertEquals("Now it is the hotel's turn", hotel to null, back.item.id to back.substituteFor)
        sessions.close(back.key.sessionId)

        // The grade of the museum counts even when a filter hides it and offers a new beach sentence instead.
        db.import(TestDatabase.sample("walencja-01.json"))
        val withoutMuseum = corrections.copy(filter = tener.filter.copy(topics = setOf("hotel", "plaża")))
        val filtered = started(withoutMuseum).questions.single()
        assertEquals(hotel to null, filtered.item.id to filtered.substituteFor)
    }

    @Test
    fun quizFreezesOnlyTheAnswersOfItsTarget() = runBlocking {
        db.import(MIXED_PACK)
        val question = started(quiz).questions.single()
        assertEquals("mixed-01.01", question.item.id)
        assertEquals(listOf("fui"), question.answers)
        db.execute("UPDATE exercises SET active = 0")
        assertEquals(OccurrencePhase.SKIPPED, sessions.resume(ItemKind.EXERCISE)?.questions?.single()?.phase)
    }

    @Test
    fun practiceAndQuizStayOpenSideBySide() = runBlocking {
        db.import(MIXED_PACK)
        val round = started(practice)
        val sentence = started(quiz)
        assertEquals(StartResult.AlreadyOpen(round), sessions.start(practice))
        assertEquals(StartResult.AlreadyOpen(sentence), sessions.start(quiz))
        reviews.grade(checkNotNull(sentence.current).key, Answer.Typed("fui"))
        sessions.close(sentence.id)
        db.reopen()
        assertEquals("The quiz has changed nothing in practice", round, sessions.resume(ItemKind.FORM))
        assertNull(sessions.resume(ItemKind.EXERCISE))
    }

    @Test
    fun hiddenTenseLetsInTheOtherFormsBehindTheTarget() = runBlocking {
        db.import(MIXED_PACK)
        val hiding = quiz.copy(filter = SessionFilter(hideCategory = true))
        suspend fun answers(request: SessionRequest): List<String> =
            started(request).also { sessions.close(it.id) }.questions.single().answers
        assertEquals("Nobody has allowed it", listOf("fui"), answers(hiding))

        db.repository.setHintPermission("mixed-01.01", 1, HintPermission(canHideCategory = true))
        assertEquals("The tense is shown", listOf("fui"), answers(quiz))
        assertEquals(listOf("fui", "iba"), answers(hiding))

        db.repository.setHintPermission("mixed-01.01", 1, HintPermission(canHidePerson = true))
        assertEquals("The other form has another tense", listOf("fui"), answers(quiz.copy(filter = SessionFilter(hidePerson = true))))
    }

    @Test
    fun openQuizKeepsTheAnswersOfAHiddenTense() = runBlocking {
        db.import(MIXED_PACK)
        db.repository.setHintPermission("mixed-01.01", 1, HintPermission(canHideCategory = true))
        val open = started(quiz.copy(filter = SessionFilter(hideCategory = true)))
        db.reopen()
        assertEquals("Not skipped", open, sessions.resume(ItemKind.EXERCISE))
        val result = reviews.grade(checkNotNull(open.current).key, Answer.Typed("iba"))
        assertTrue("$result", (result as GradingResult.Recorded).attempt.grade == Grade.Hit)
    }

    @Test
    fun withdrawnAlternativeSkipsAnOpenQuestion() = runBlocking {
        db.import(MIXED_PACK)
        db.repository.setHintPermission("mixed-01.01", 1, HintPermission(canHideCategory = true))
        started(quiz.copy(filter = SessionFilter(hideCategory = true)))
        db.execute("UPDATE forms SET active = 0 WHERE id = 'ir.impf.1sg'")
        assertEquals(OccurrencePhase.SKIPPED, sessions.resume(ItemKind.EXERCISE)?.questions?.single()?.phase)
    }

    private fun form(id: String) = ItemKey(ItemKind.FORM, id)

    private fun exercise(id: String) = ItemKey(ItemKind.EXERCISE, id)

    private suspend fun started(request: SessionRequest): Session {
        val result = sessions.start(request)
        assertTrue("$result", result is StartResult.Started)
        return (result as StartResult.Started).session
    }

    /** Revealing belongs to the practice screen of stage 06, so the tests do it directly. */
    private fun reveal(session: Session, position: Int) = db.execute(
        "UPDATE session_occurrences SET phase = 'REVEALED' WHERE sessionId = '${session.id}' AND position = $position",
    )

    private suspend fun gradeCurrent(session: Session, knewIt: Boolean) {
        reveal(session, session.position)
        val result = reviews.grade(checkNotNull(session.current).key, Answer.SelfAssessed(knewIt))
        assertTrue("$result", result is GradingResult.Recorded)
    }

    /** Answers the rest of the open practice round and returns the graded IDs. */
    private suspend fun gradeAll(knewIt: (String) -> Boolean): List<String> = buildList {
        while (true) {
            val session = checkNotNull(sessions.resume(ItemKind.FORM))
            val question = session.current ?: break
            gradeCurrent(session, knewIt(question.item.id))
            add(question.item.id)
        }
    }

    private companion object {
        val JVM_PLAN_FOR_SEED_7 = listOf(
            "hacer.pret.3pl/ellas", "escribir.pret.1pl/nosotros", "trabajar.pret.2sg/tú", "comprar.pret.3sg/ella",
            "hablar.pret.2pl/vosotros", "comer.pret.1sg/yo", "salir.pret.3sg/ella", "aprender.pret.1sg/yo",
            "beber.pret.3pl/ustedes", "conseguir.pret.2sg/tú",
        )
    }
}
