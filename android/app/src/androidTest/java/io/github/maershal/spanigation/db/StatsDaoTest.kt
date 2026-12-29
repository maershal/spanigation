package io.github.maershal.spanigation.db

import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.data.learning.RoomProgressRepository
import io.github.maershal.spanigation.data.learning.RoomReviewRepository
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.AccentChange
import io.github.maershal.spanigation.domain.learning.AnswerSource
import io.github.maershal.spanigation.domain.learning.ChangedForm
import io.github.maershal.spanigation.domain.learning.FadingTense
import io.github.maershal.spanigation.domain.learning.Mastery
import io.github.maershal.spanigation.domain.learning.ProgressPeriod
import io.github.maershal.spanigation.domain.learning.ReviewQueue
import io.github.maershal.spanigation.domain.learning.Score
import io.github.maershal.spanigation.domain.learning.Streak
import io.github.maershal.spanigation.domain.learning.TenseBandStep
import io.github.maershal.spanigation.domain.learning.TenseLeap
import io.github.maershal.spanigation.domain.library.PracticeTarget
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The sums of `StatsDao`, read as the app reads them: through the repository and from a real database file. */
@RunWith(AndroidJUnit4::class)
class StatsDaoTest {
    @get:Rule
    val db = TestDatabase()

    private val today = LocalDate.parse("2026-12-24")
    private val clock = MovableClock("2026-12-24T12:00", ZoneOffset.UTC)
    private val signals = MutableSharedFlow<Unit>()
    private val progress get() = RoomProgressRepository(db.database, clock, { ZoneOffset.UTC }, signals)
    private var sessions = 0

    @Before
    fun addContent() {
        runBlocking { db.import(MIXED_PACK) }
    }

    private fun stats(period: ProgressPeriod = ProgressPeriod.TODAY) = runBlocking { progress.progress(period).first() }

    /** 6 independent hits, 1 hit with help, 2 mistakes, one of them an accent, and 1 "don't know". */
    @Test
    fun exampleFromTheSpecification() {
        repeat(6) { attempt("CORRECT") }
        attempt("CORRECT", helped = true)
        attempt("ACCENT", method = "TYPED")
        attempt("WRONG", method = "TYPED")
        attempt("DONT_KNOW", method = "TYPED")
        val results = stats().results
        assertEquals(Score(6, 10), results.overall)
        assertEquals(60, results.overall.percent)
        assertEquals(1, results.helped)
        assertEquals(1, results.accentMistakes)
        assertEquals(mapOf(AnswerSource.SELF_ASSESSED to Score(6, 7), AnswerSource.TYPED to Score(0, 3)), results.bySource)
        assertEquals(10, stats().answersToday)
    }

    @Test
    fun voidedGradesAndPlacementTestsNeverCount() {
        attempt("WRONG", voided = true)
        attempt("WRONG", sessionKind = "PLACEMENT_TEST")
        val empty = stats(ProgressPeriod.ALL)
        assertTrue(empty.isEmpty)
        assertEquals(Streak(0, 0), empty.streak)
        assertEquals(0, empty.activity.activeDays)
        assertEquals(Score(0, 0), empty.results.overall)
        assertNull("Neither 0% nor NaN", empty.results.overall.percent)
        assertTrue(empty.results.bySource.isEmpty() && empty.results.byTense.isEmpty() && empty.results.hardForms.isEmpty())

        attempt("CORRECT")
        val one = stats(ProgressPeriod.ALL)
        assertFalse(one.isEmpty)
        assertEquals(Score(1, 1), one.results.overall)
        assertEquals(listOf(1, 1), listOf(one.answersToday, one.streak.best))
    }

    @Test
    fun answersOnThePathCountLikeAnyOther() {
        attempt("CORRECT", method = "TYPED", sessionKind = "COURSE")
        attempt("WRONG", EXERCISE, method = "TYPED", sessionKind = "COURSE")
        val stats = stats()
        assertEquals(listOf(2, 1), listOf(stats.answersToday, stats.streak.current))
        assertEquals(mapOf(AnswerSource.TYPED to Score(1, 1), AnswerSource.QUIZ to Score(0, 1)), stats.results.bySource)
        assertEquals(mapOf(VerbCategory.PRETERITE to Score(1, 2)), stats.results.byTense)
    }

    @Test
    fun everyWayOfAnsweringHasItsOwnRow() {
        attempt("CORRECT", method = "MULTIPLE_CHOICE")
        attempt("CORRECT", method = "AUDIO_ONLY")
        attempt("CORRECT", EXERCISE, method = "TYPED")
        attempt("OTHER_FORM", EXERCISE, method = "IN_MIND")
        val expected = mapOf(
            AnswerSource.AUDIO_ONLY to Score(1, 1), AnswerSource.MULTIPLE_CHOICE to Score(1, 1), AnswerSource.QUIZ to Score(1, 2),
        )
        val bySource = stats().results.bySource
        assertEquals(expected, bySource)
        assertEquals("In a fixed order", expected.keys.toList(), bySource.keys.toList())
    }

    @Test
    fun periodsUseTheDayStoredWithTheGrade() {
        for (daysAgo in listOf(0L, 6L, 7L, 29L, 30L)) attempt("CORRECT", daysAgo = daysAgo)
        assertEquals(listOf(1, 2, 4, 5), ProgressPeriod.entries.map { stats(it).results.overall.total })
        assertEquals("All 12 weeks, whatever the period", 5, stats().activity.answers)
    }

    @Test
    fun sentenceCountsForTheTenseOfItsTarget() {
        attempt("CORRECT", "ir.impf.1sg")
        attempt("WRONG", "ir.pret.1sg")
        // Its second form is an imperfect.
        attempt("CORRECT", EXERCISE)
        db.execute("UPDATE forms SET active = 0 WHERE id = 'ir.impf.1sg'")
        val byTense = stats().results.byTense
        assertEquals(mapOf(VerbCategory.PRETERITE to Score(1, 2), VerbCategory.IMPERFECT to Score(1, 1)), byTense)
        assertEquals(listOf(VerbCategory.PRETERITE, VerbCategory.IMPERFECT), byTense.keys.toList())
    }

    @Test
    fun tensesOfTodayFollowTheOrderOfAnswers() = runBlocking {
        attempt("CORRECT", "ir.impf.1sg")
        attempt("WRONG", "ser.pret.1sg", daysAgo = 1)
        // Its second form is an imperfect.
        attempt("WRONG", EXERCISE)
        attempt("CORRECT", "oir.nf.ger.none", voided = true)
        attempt("CORRECT", "oir.nf.ger.none", sessionKind = "PLACEMENT_TEST")
        attempt("CORRECT", "levantarse.pres.2pl", helped = true)
        attempt("CORRECT", "ir.impf.1sg")
        db.execute("UPDATE forms SET active = 0 WHERE id = 'ir.impf.1sg'")
        val expected = listOf(VerbCategory.IMPERFECT, VerbCategory.PRETERITE, VerbCategory.PRESENT, VerbCategory.IMPERFECT)
        assertEquals(expected, progress.tensesToday.first())
        assertEquals("One for every answer", expected.size, progress.answersToday.first())
        assertEquals(Streak(2, 2), progress.streak.first())
        clock.moveTo("2026-12-25T00:00")
        assertEquals(emptyList<VerbCategory>(), progress.tensesToday.first())
    }

    @Test
    fun hardFormsAreSortedByMistakesAndThenByShare() = runBlocking {
        repeat(2) { attempt("WRONG", "ser.pret.1sg") }
        attempt("CORRECT", "ser.pret.1sg")
        attempt("WRONG", "ir.pret.1sg")
        attempt("CORRECT", "ir.pret.1sg", helped = true)
        attempt("WRONG", "ir.impf.1sg")
        state("ir.impf.1sg", step = 0)
        // Wrong once and not waiting for correction, then never wrong at all.
        attempt("WRONG", "oir.nf.ger.none")
        state("oir.nf.ger.none", step = 1)
        repeat(3) { attempt("CORRECT", "levantarse.pres.2pl") }
        repeat(5) { attempt("WRONG", EXERCISE) }

        fun hard() = stats().results.hardForms.map { it.slot.formId to it.score }
        assertEquals(
            listOf("ir.pret.1sg" to Score(0, 2), "ser.pret.1sg" to Score(1, 3), "ir.impf.1sg" to Score(0, 1)),
            hard(),
        )
        assertEquals("ir", stats().results.hardForms.first().lemma)
        assertEquals("Read alone", stats().results.hardForms.first(), runBlocking { progress.hardestForm(ProgressPeriod.TODAY).first() })

        db.repository.setInPractice(PracticeTarget.VERB, "ser", false)
        db.execute("UPDATE forms SET active = 0 WHERE id = 'ir.pret.1sg'")
        assertEquals(listOf("ir.impf.1sg" to Score(0, 1)), hard())
    }

    @Test
    fun queueCountsOnlyWhatCanBePractised() = runBlocking {
        attempt("WRONG")
        state("ser.pret.1sg", step = 0)
        state("ir.pret.1sg", step = 1)
        state("ir.impf.1sg", step = 7)
        state(EXERCISE, step = 0)
        // Mistakes made again and again are still one form to correct.
        repeat(3) { attempt("WRONG") }
        val steps = listOf(1, 0, 0, 0, 0, 0, 1)
        assertEquals(ReviewQueue(newForms = 3, formsToFix = 1, formsBySteps = steps, sentencesToFix = 1), stats().queue)

        db.repository.setInPractice(PracticeTarget.FORM, "ser.pret.1sg", false)
        db.repository.setInPractice(PracticeTarget.VERB, "ir", false)
        db.execute("UPDATE verbs SET active = 0 WHERE id = 'oir'")
        assertEquals(ReviewQueue(newForms = 2, formsToFix = 0, formsBySteps = List(7) { 0 }, sentencesToFix = 0), stats().queue)
    }

    @Test
    fun masteryNamesOnlyAnsweredFormsOfTheVerb() {
        for ((id, step) in listOf("ir.impf.1sg" to 0, "ir.pret.1sg" to 4, "ser.pret.1sg" to 5)) {
            attempt("CORRECT", id)
            state(id, step)
        }
        val mastery = runBlocking { progress.mastery("ir").first() }
        assertEquals(mapOf("ir.impf.1sg" to Mastery.LEARNING, "ir.pret.1sg" to Mastery.SURE), mastery)
    }

    @Test
    fun midnightAndNewGradesAreNoticed() = runBlocking {
        attempt("CORRECT")
        val counts = Channel<Int>(Channel.UNLIMITED)
        val job = launch(Dispatchers.Default) { progress.answersToday.collect { counts.send(it) } }
        suspend fun next() = withTimeout(10_000) { counts.receive() }
        assertEquals(1, next())
        db.database.withTransaction { attempt("WRONG") }
        assertEquals(2, next())
        clock.moveTo("2026-12-25T00:00")
        signals.emit(Unit)
        assertEquals(0, next())
        assertEquals("Yesterday keeps the streak", Streak(1, 1), stats().streak)
        job.cancel()
    }

    /** Only rounds without a question left count, whether their summary was closed or not. */
    @Test
    fun completedRoundsHaveNoQuestionLeft() {
        attempt("CORRECT")
        attempt("CORRECT", EXERCISE)
        attempt("CORRECT", sessionKind = "PLACEMENT_TEST")
        attempt("CORRECT", voided = true)
        assertEquals("A round and a quiz", 2, stats().completedRounds)
        assertEquals(2, stats(ProgressPeriod.TODAY).totalAnswers)

        for (phase in listOf("QUESTION", "REVEALED", "CHECKED")) {
            attempt("CORRECT")
            addQuestion(phase)
        }
        assertEquals("Ended or left after one answer", 2, stats().completedRounds)
        db.execute("UPDATE session_occurrences SET phase = 'SKIPPED' WHERE position = 1")
        db.execute("UPDATE sessions SET openKind = 'PRACTICE' WHERE id = 's$sessions'")
        assertEquals("The last one still shows its summary", 5, stats().completedRounds)
        assertEquals(5, stats(ProgressPeriod.TODAY).totalAnswers)
    }

    @Test
    fun lastDayOfATenseComesFromTheWholeHistory() {
        attempt("CORRECT", "ir.impf.1sg", daysAgo = 40)
        attempt("WRONG", "ir.impf.1sg", daysAgo = 9)
        attempt("CORRECT", "ser.pret.1sg", daysAgo = 5)
        // Its target is in the preterite.
        attempt("CORRECT", EXERCISE, daysAgo = 2)
        attempt("CORRECT", "levantarse.pres.2pl", voided = true)
        attempt("CORRECT", "oir.nf.ger.none", sessionKind = "PLACEMENT_TEST")
        val expected = mapOf(VerbCategory.IMPERFECT to today.minusDays(9), VerbCategory.PRETERITE to today.minusDays(2))
        assertEquals(expected, stats(ProgressPeriod.TODAY).lastDayByTense)
        assertEquals(expected, smart().lastDayByTense)
    }

    @Test
    fun coverageIsCountedByTenseBandAndStep() = runBlocking {
        db.execute("UPDATE verbs SET rank = 100 WHERE id = 'ser'")
        db.execute("UPDATE verbs SET rank = 101 WHERE id = 'ir'")
        db.execute("UPDATE verbs SET rank = 400 WHERE id = 'levantarse'")
        attempt("CORRECT")
        state("ser.pret.1sg", step = 4)
        val rows = setOf(
            TenseBandStep(VerbCategory.SUBJUNCTIVE_IMPERFECT, 100, null, 1), TenseBandStep(VerbCategory.PRETERITE, 100, 4, 1),
            TenseBandStep(VerbCategory.PRETERITE, 200, null, 1), TenseBandStep(VerbCategory.IMPERFECT, 200, null, 1),
            TenseBandStep(VerbCategory.PRESENT, 400, null, 1), TenseBandStep(VerbCategory.GERUND, 9999, null, 1),
        )
        assertEquals(rows, stats().coverageRows.toSet())
        assertEquals(6, stats().coverageRows.size)
        assertEquals(2, smart().top100Count)
        db.repository.setInPractice(PracticeTarget.VERB, "ser", false)
        assertEquals(0, smart().top100Count)
        assertFalse(VerbCategory.SUBJUNCTIVE_IMPERFECT in smart().practisedTenses)
    }

    @Test
    fun mistakesAreInOnePartOnly() = runBlocking {
        // Waits for correction, though it was corrected once in the meantime.
        attempt("CORRECT", "ser.pret.1sg", previousStep = 0, daysAgo = 1)
        attempt("WRONG", "ser.pret.1sg", previousStep = 1)
        state("ser.pret.1sg", step = 0)
        // Corrected on the first of the 7 days, and twice, with a mistake in between.
        attempt("CORRECT", "ir.pret.1sg", previousStep = 0, daysAgo = 6)
        attempt("WRONG", "ir.pret.1sg", previousStep = 1, daysAgo = 6)
        attempt("CORRECT", "ir.pret.1sg", previousStep = 0, daysAgo = 6)
        state("ir.pret.1sg", step = 1)
        attempt("CORRECT", "ir.impf.1sg", previousStep = 0, daysAgo = 5)
        attempt("CORRECT", "ir.impf.1sg", previousStep = 1, daysAgo = 2)
        state("ir.impf.1sg", step = 2)
        // Too long ago, never a mistake, and corrected with help or in a grade taken back.
        attempt("CORRECT", "levantarse.pres.2pl", previousStep = 0, daysAgo = 7)
        state("levantarse.pres.2pl", step = 2)
        attempt("CORRECT", "oir.nf.ger.none")
        state("oir.nf.ger.none", step = 1)
        attempt("CORRECT", "ser.subj.impf.1sg", previousStep = 0, helped = true)
        attempt("CORRECT", "ser.subj.impf.1sg", previousStep = 0, voided = true)
        state("ser.subj.impf.1sg", step = 1)

        val summary = smart()
        assertEquals(mapOf(VerbCategory.PRETERITE to 1), summary.toClearByTense)
        assertEquals(mapOf(VerbCategory.PRETERITE to 1), summary.freshlyClearedByTense)
        assertEquals(mapOf(VerbCategory.IMPERFECT to 1), summary.steadyClearedByTense)
        assertEquals(listOf(1, 2), listOf(summary.toClear, summary.cleared))
        db.repository.setInPractice(PracticeTarget.VERB, "ir", false)
        assertEquals(listOf(1, 0), listOf(smart().toClear, smart().cleared))
    }

    /** One good answer may be worth several steps, and two may be worth one. */
    @Test
    fun steadyMeansTwoHitsWhateverTheStep() {
        fun hit(itemId: String, helped: Boolean = false, voided: Boolean = false, sessionKind: String = "PRACTICE") =
            attempt("CORRECT", itemId, previousStep = 0, helped = helped, voided = voided, sessionKind = sessionKind)

        attempt("WRONG", "ser.pret.1sg")
        hit("ser.pret.1sg")
        state("ser.pret.1sg", step = 2)
        attempt("WRONG", "ir.impf.1sg")
        repeat(2) { hit("ir.impf.1sg") }
        state("ir.impf.1sg", step = 1)
        assertEquals(mapOf(VerbCategory.PRETERITE to 1), smart().freshlyClearedByTense)
        assertEquals(mapOf(VerbCategory.IMPERFECT to 1), smart().steadyClearedByTense)

        // Neither a grade taken back nor a placement test is a second hit, and help starts the count again.
        hit("ser.pret.1sg", voided = true)
        hit("ser.pret.1sg", sessionKind = "PLACEMENT_TEST")
        hit("ir.impf.1sg", helped = true)
        hit("ir.impf.1sg")
        assertEquals(listOf(2, 0), listOf(smart().freshlyCleared, smart().steadyCleared))
        hit("ser.pret.1sg")
        assertEquals("With the same step as before", listOf(1, 1), listOf(smart().freshlyCleared, smart().steadyCleared))
    }

    @Test
    fun repetitionsWaitingAreCountedWithoutMistakes() {
        attempt("CORRECT")
        state("ser.pret.1sg", step = 1)
        state("ir.pret.1sg", step = 3, dueIn = -4)
        state("ir.impf.1sg", step = 2, dueIn = 1)
        state("levantarse.pres.2pl", step = 0)
        assertEquals(mapOf(VerbCategory.PRETERITE to 2), smart().dueByTense)
        assertEquals(mapOf(VerbCategory.PRETERITE to 2), stats().dueByTense)
        assertEquals(listOf(FadingTense(VerbCategory.PRETERITE, daysAgo = 0, due = 2)), smart().fading)
    }

    @Test
    fun changedFormsComeWithTheirBlocks() = runBlocking {
        db.loadStarterDeck()
        val forms = progress.changedForms(VerbCategory.PRETERITE).associate { it.slot.formId to it.blocks }
        assertTrue("hacer.pret.1sg" in forms)
        assertFalse("Regular", "hablar.pret.1sg" in forms)
        assertEquals(emptyList<ChangedForm>(), progress.changedForms(VerbCategory.PRESENT))
    }

    @Test
    fun weakFormsGoByUrgencyAndThenByRecency() {
        fun weak() = runBlocking { progress.weakForms(today) }
        assertEquals(emptyList<String>(), weak())
        // Corrected since a mistake of 20 days ago.
        attempt("WRONG", "ser.pret.1sg", daysAgo = 20)
        attempt("CORRECT", "ser.pret.1sg", daysAgo = 19)
        state("ser.pret.1sg", step = 1, dueIn = 3)
        // Due, with a good answer only.
        attempt("CORRECT", "ir.pret.1sg", daysAgo = 5)
        state("ir.pret.1sg", step = 2, dueIn = -1)
        // Waiting for correction.
        attempt("ACCENT", "ir.impf.1sg", daysAgo = 1)
        state("ir.impf.1sg", step = 0)
        // Missed too long ago, and never missed at all.
        attempt("WRONG", "levantarse.pres.2pl", daysAgo = 40)
        state("levantarse.pres.2pl", step = 3, dueIn = 9)
        attempt("CORRECT", "oir.nf.ger.none")
        state("oir.nf.ger.none", step = 1, dueIn = 1)
        assertEquals(listOf("ir.impf.1sg", "ir.pret.1sg", "ser.pret.1sg"), weak())
        runBlocking { db.repository.setInPractice(PracticeTarget.VERB, "ir", isIn = false) }
        assertEquals(listOf("ser.pret.1sg"), weak())
    }

    /** The number has to follow from the stored grades alone, so the states are built from them as in the app. */
    @Test
    fun newFormsForAMonthMatchTheHistory() = runBlocking {
        fun hits(itemId: String, vararg daysAgo: Long) = daysAgo.forEach { attempt("CORRECT", itemId, "TYPED", daysAgo = it) }
        hits("ser.pret.1sg", 12, 10, 0)
        hits("ir.pret.1sg", 18, 16, 6)
        // Above the line already before, crossed a day too early, and never.
        hits("ir.impf.1sg", 40, 38, 28, 2)
        hits("levantarse.pres.2pl", 19, 17, 7)
        hits("oir.nf.ger.none", 4, 1)
        hits("ser.subj.impf.1sg", 12, 10)
        // Neither of them is a third answer.
        attempt("CORRECT", "ser.subj.impf.1sg", "TYPED", voided = true)
        attempt("CORRECT", "ser.subj.impf.1sg", "TYPED", sessionKind = "PLACEMENT_TEST")
        rebuildStates()
        assertEquals(4, db.long("SELECT COUNT(*) FROM review_states WHERE stability >= 30000"))
        assertEquals(listOf(4, 2), insight().let { listOf(it.forMonth, it.newForMonth) })
        assertEquals(db.long("SELECT COUNT(*) FROM review_states WHERE stability >= 7000").toInt(), insight().forWeek)
        assertEquals("Today and 1, 2, 4 and 6 days ago", 5, insight().activeDays)

        attempt("WRONG", "ir.pret.1sg", "TYPED")
        rebuildStates()
        assertEquals("Forgotten again", listOf(3, 1), insight().let { listOf(it.forMonth, it.newForMonth) })
        db.repository.setInPractice(PracticeTarget.VERB, "ser", false)
        db.execute("UPDATE forms SET active = 0 WHERE id = 'levantarse.pres.2pl'")
        assertEquals(listOf(1, 0), insight().let { listOf(it.forMonth, it.newForMonth) })
    }

    @Test
    fun weeksAreComparedByTenseAndByTypedAnswers() = runBlocking {
        repeat(5) { attempt("CORRECT", "ir.pret.1sg", daysAgo = 13) }
        repeat(5) { attempt("ACCENT", "ir.pret.1sg", "TYPED", daysAgo = 7) }
        repeat(5) { attempt("WRONG", "ir.pret.1sg", "TYPED", daysAgo = 7) }
        repeat(9) { attempt("CORRECT", "ir.pret.1sg", "TYPED", daysAgo = 6) }
        attempt("ACCENT", EXERCISE, "TYPED")
        // Outside of both weeks, and in grades that never count.
        repeat(9) { attempt("CORRECT", "ir.pret.1sg", daysAgo = 14) }
        repeat(9) { attempt("WRONG", "ir.pret.1sg", "TYPED", voided = true) }
        // Perfect now, but with too few answers before.
        repeat(9) { attempt("CORRECT", "ir.impf.1sg") }
        assertEquals(TenseLeap(VerbCategory.PRETERITE, Score(9, 10), Score(5, 15)), insight().leap)
        assertEquals(AccentChange(now = 10, before = 50), insight().accents)
        db.repository.setInPractice(PracticeTarget.VERB, "ir", false)
        assertEquals("Switched off in practice", listOf(null, null), insight().let { listOf(it.leap, it.accents) })
    }

    private fun insight() = runBlocking { progress.weeklyInsight.first() }

    private suspend fun rebuildStates() = RoomReviewRepository(db.database, clock) { ZoneOffset.UTC }.rebuildStates()

    private fun smart() = runBlocking { progress.smartSummary.first() }

    private fun state(itemId: String, step: Int, dueIn: Long = 0) = db.execute(
        """
        INSERT INTO review_states(kind, itemId, step, dueDay, lastSeq)
        SELECT '${kindOf(itemId)}', '$itemId', $step, ${today.plusDays(dueIn).toEpochDay()}, MAX(seq) FROM attempts
        """,
    )

    /** Another question of the latest round, without a grade. */
    private fun addQuestion(phase: String) = db.execute(
        """
        INSERT INTO session_occurrences(sessionId, position, kind, itemId, contentRevision, answerSnapshot, phase,
            answerMethod, helped, draftText, draftCursor, draftVersion)
        VALUES ('s$sessions', 1, 'FORM', 'ir.pret.1sg', 1, '["x"]', '$phase', 'IN_MIND', 0, '', 0, 0)
        """,
    )

    private fun kindOf(itemId: String) = if (itemId == EXERCISE) "EXERCISE" else "FORM"

    /** A closed round with one graded question. */
    private fun attempt(
        result: String,
        itemId: String = "ser.pret.1sg",
        method: String = "IN_MIND",
        helped: Boolean = false,
        daysAgo: Long = 0,
        voided: Boolean = false,
        sessionKind: String = if (itemId == EXERCISE) "QUIZ" else "PRACTICE",
        previousStep: Int? = null,
    ) {
        val id = "s${++sessions}"
        val help = if (helped) 1 else 0
        db.execute(
            """
            INSERT INTO sessions(id, kind, openKind, correctionsOnly, filters, seed, plannerVersion, answerMethod,
                currentPosition, startedAt, endedAt)
            VALUES ('$id', '$sessionKind', NULL, 0, '{}', 7, 1, '$method', 1, 0, 1)
            """,
        )
        db.execute(
            """
            INSERT INTO session_occurrences(sessionId, position, kind, itemId, contentRevision, answerSnapshot, phase,
                answerMethod, helped, draftText, draftCursor, draftVersion)
            VALUES ('$id', 0, '${kindOf(itemId)}', '$itemId', 1, '["x"]', 'DONE', '$method', $help, '', 0, 0)
            """,
        )
        db.execute(
            """
            INSERT INTO attempts(sessionId, position, kind, itemId, result, helped, answerMethod, gradedAt, zoneId, localDay,
                gradingVersion, scheduleVersion, previousStep, voidedAt)
            VALUES ('$id', 0, '${kindOf(itemId)}', '$itemId', '$result', $help, '$method', 0, 'UTC',
                ${today.minusDays(daysAgo).toEpochDay()}, 1, 1, $previousStep, ${if (voided) "1" else "NULL"})
            """,
        )
    }

    private companion object {
        /** Its target is *ir.pret.1sg*, its other form *ir.impf.1sg*. */
        const val EXERCISE = "mixed-01.01"
    }
}
