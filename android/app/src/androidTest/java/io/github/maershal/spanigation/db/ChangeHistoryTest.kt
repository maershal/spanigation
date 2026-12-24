package io.github.maershal.spanigation.db

import android.database.sqlite.SQLiteException
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.data.content.JsonContentPackReader
import io.github.maershal.spanigation.data.content.recordSnapshot
import io.github.maershal.spanigation.data.learning.RoomReviewRepository
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.data.library.RoomChangeHistory
import io.github.maershal.spanigation.data.library.RoomPackImport
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.Answer
import io.github.maershal.spanigation.domain.learning.GradingResult
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.OccurrencePhase
import io.github.maershal.spanigation.domain.learning.Session
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.ApprovalResult
import io.github.maershal.spanigation.domain.library.BookRow
import io.github.maershal.spanigation.domain.library.Decision
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.RecordType
import io.github.maershal.spanigation.domain.library.UndoBlocker
import io.github.maershal.spanigation.domain.library.UndoCounts
import io.github.maershal.spanigation.domain.library.UndoPreview
import io.github.maershal.spanigation.domain.library.UndoResult
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Undoing changes of the content on a real database file, with learning history in it. */
@RunWith(AndroidJUnit4::class)
class ChangeHistoryTest {
    @get:Rule
    val db = TestDatabase()

    private val history get() = RoomChangeHistory(db.database, TestDatabase.clock)
    private val imports get() = RoomPackImport(db.database, db.repository, JsonContentPackReader(), TestDatabase.clock)
    private var seed = 0L
    private val sessions
        get() = RoomSessionRepository(db.database, db.repository, TestDatabase.clock, { ZoneOffset.UTC }, emptyFlow()) { seed++ }
    private val reviews get() = RoomReviewRepository(db.database, TestDatabase.clock) { ZoneOffset.UTC }

    private val madrid = TestDatabase.sample("madryt-demo.json")
    private val valencia = TestDatabase.sample("walencja-01.json")

    private suspend fun approve(text: String, decision: Decision = Decision.REPLACE): ApprovalResult {
        val checked = TestDatabase.accepted(imports.check(text))
        return imports.approve(imports.save(checked).id, checked, checked.comparison.conflicts.associateWith { decision })
    }

    /** The bundled deck, then Madrid as batch 2 and Valencia as batch 3. */
    private suspend fun prepareReference() {
        db.loadStarterDeck()
        assertEquals(ApprovalResult.Approved(20, 0), approve(madrid))
        assertEquals(ApprovalResult.Approved(8, 0), approve(valencia))
    }

    private suspend fun preview(batchId: Long): UndoPreview = checkNotNull(history.preview(batchId))

    private suspend fun undoable() = history.undoable.first().map { it.batchId }

    private suspend fun start(kind: ItemKind, filter: SessionFilter = SessionFilter()): Session =
        (sessions.start(SessionRequest(kind, filter, answerMethod = AnswerMethod.TYPED)) as StartResult.Started).session

    /** A finished quiz about one sentence of Valencia, and one grade of a form added by Madrid. */
    private suspend fun gradeValenciaAndMadrid() {
        val quiz = start(ItemKind.EXERCISE, SessionFilter(topics = setOf("kuchnia")))
        val gap = quiz.questions.single()
        assertEquals(PAELLA, gap.item.id)
        assertTrue(reviews.grade(gap.key, Answer.Typed("hicisteis")) is GradingResult.Recorded)
        sessions.advance(gap.key)
        sessions.close(quiz.id)
        val round = start(ItemKind.FORM, SessionFilter(FormFilter(categories = setOf(VerbCategory.PRESENT))))
        assertTrue(reviews.grade(round.questions.first().key, Answer.DontKnow) is GradingResult.Recorded)
        sessions.close(round.id)
        assertEquals(2L, db.long("SELECT COUNT(*) FROM review_states"))
    }

    private fun learning() = db.dump().filterKeys { it in LEARNING }

    private suspend fun assertCounts(verbs: Int, forms: Int, exercises: Int) {
        val summary = db.repository.summary.first()
        assertEquals(Triple(verbs, forms, exercises), Triple(summary.verbs, summary.forms, summary.exercises))
        assertEquals(72 to 1, summary.builds to summary.notes)
    }

    private fun rows(sql: String): List<String> = db.database.openHelper.readableDatabase.query(sql).use {
        buildList { while (it.moveToNext()) add((0 until it.columnCount).joinToString("|") { i -> it.getString(i) ?: "∅" }) }
    }

    private fun pack(id: String, lists: String) =
        """{"schemaVersion": 1, "packId": "$id", "titlePl": "$id", "locale": "es-ES", "source": "test", $lists}"""

    @Test
    fun referenceScenarioGoesBackToMadridAndKeepsWhatWasLearnt() = runBlocking {
        db.loadStarterDeck()
        assertEquals("The base has nothing to undo", emptyList<Long>(), undoable())
        assertNull(history.preview(1))
        assertFalse(db.repository.summary.first().canUndo)
        approve(madrid)
        val sentences = rows("SELECT id FROM exercises WHERE active ORDER BY id")
        val untouched = "SELECT id, revision, active, batchId FROM %s WHERE batchId < 3 ORDER BY id"
        val content = listOf("verbs", "forms", "exercises").map { rows(untouched.format(it)) }
        approve(valencia)
        assertCounts(15, 79, 18)
        gradeValenciaAndMadrid()
        val learnt = learning()
        val log = rows("SELECT * FROM changes ORDER BY batchId, recordType, recordKey")

        assertEquals(listOf(3L, 2L), undoable())
        assertTrue(db.repository.summary.first().canUndo)
        val before = db.dump()
        val preview = preview(3)
        assertEquals("A preview stores nothing", before, db.dump())
        assertTrue(preview.isAllowed)
        assertEquals(UndoCounts(withdrawn = 8), preview.counts)
        assertEquals((1..8).map { "walencja-01.0$it" }, preview.records.map { it.key })

        assertEquals(UndoResult.Undone(UndoCounts(withdrawn = 8)), history.undo(preview))
        db.reopen()
        assertCounts(15, 79, 10)
        assertEquals(sentences, rows("SELECT id FROM exercises WHERE active ORDER BY id"))
        assertEquals(content, listOf("verbs", "forms", "exercises").map { rows(untouched.format(it)) })
        assertEquals("Attempts, states and dates", learnt, learning())
        assertEquals(1L, db.long("SELECT step FROM review_states WHERE itemId = '$PAELLA'"))
        assertEquals("The log stays", log, rows("SELECT * FROM changes ORDER BY batchId, recordType, recordKey"))
        assertEquals(8L, db.long("SELECT COUNT(*) FROM exercises WHERE NOT active AND revision = 2 AND batchId = 3"))
        assertEquals(listOf("3"), rows("SELECT id FROM import_batches WHERE revertedAt IS NOT NULL"))
        assertEquals(listOf(2L), undoable())
        assertEquals(sentences, db.repository.exerciseCandidates().map { it.exerciseId })
        assertTrue(sessions.start(SessionRequest(ItemKind.EXERCISE, SessionFilter(topics = setOf("kuchnia")))) is StartResult.NothingToAsk)
    }

    @Test
    fun theSameIdsComeBackWithTheirHistoryAndCanBeUndoneAgain() = runBlocking {
        prepareReference()
        gradeValenciaAndMadrid()
        val learnt = learning()
        history.undo(preview(3))
        assertEquals(ApprovalResult.Approved(added = 0, changed = 8), approve(valencia))
        db.reopen()
        assertCounts(15, 79, 18)
        assertEquals(learnt, learning())
        val states = "SELECT itemId, step, dueDay, lastSeq FROM review_states ORDER BY itemId"
        assertTrue(rows(states).any { it.startsWith("$PAELLA|1|") })

        assertEquals(listOf(4L, 2L), undoable())
        assertEquals(UndoResult.Undone(UndoCounts(withdrawn = 8)), history.undo(preview(4)))
        assertCounts(15, 79, 10)
        assertEquals(learnt, learning())
        assertEquals("Revisions only grow", 8L, db.long("SELECT COUNT(*) FROM exercises WHERE NOT active AND revision = 4"))
        // Madrid is as its own approval left it, so it can go as well.
        assertEquals(UndoResult.Undone(UndoCounts(withdrawn = 20)), history.undo(preview(2)))
        assertCounts(12, 72, 0)
        assertEquals(emptyList<Long>(), undoable())
        assertEquals(learnt, learning())
    }

    @Test
    fun madridWaitsForValenciaAndNamesTheSentences() = runBlocking {
        prepareReference()
        val before = db.dump()
        val blocked = preview(2)
        assertFalse(blocked.isAllowed)
        assertEquals(listOf("Weekend w Walencji"), blocked.undoFirst.map { it.titlePl })
        assertEquals(
            listOf(
                "walencja-01.01" to "tener.pres.2pl", "walencja-01.03" to "ir.impf.2sg", "walencja-01.04" to "ir.pret.2sg",
                "walencja-01.05" to "tener.pres.2pl", "walencja-01.07" to "ir.impf.2sg", "walencja-01.08" to "ir.pret.2sg",
            ),
            blocked.blockers.map { it.key to (it as UndoBlocker.StillNeeds).neededKey },
        )
        assertTrue(blocked.blockers.all { it.type == RecordType.EXERCISE && it.source?.batchId == 3L })
        assertEquals(UndoResult.NotUndone(blocked), history.undo(blocked))
        assertEquals("Nothing goes away in a cascade", before, db.dump())
    }

    /** As the editor of a later stage will do it: a manual batch with a log. */
    private fun correctByHand(batchId: Long, withLog: Boolean) {
        db.execute(
            "INSERT INTO import_batches (id, titlePl, source, origin, trust, createdAt) VALUES ($batchId, 'Ręcznie', '', 'MANUAL', 'APPROVED', 1)",
        )
        val verb = runBlocking { checkNotNull(db.repository.verbEntry("ir")).verb }
        val before = recordSnapshot(verb, 1, isActive = true, batchId = 2)
        val after = recordSnapshot(verb.copy(pl = "iść (dokądś)"), 2, isActive = true, batchId = batchId)
        db.execute("UPDATE verbs SET pl = 'iść (dokądś)', revision = 2, batchId = $batchId WHERE id = 'ir'")
        if (withLog) db.execute("INSERT INTO changes VALUES ($batchId, 'VERB', 'ir', '$before', '$after')")
    }

    @Test
    fun laterManualCorrectionIsUndoneFirst() = runBlocking {
        db.loadStarterDeck()
        approve(madrid)
        val seen = preview(2)
        val original = rows("SELECT pl FROM verbs WHERE id = 'ir'")
        correctByHand(3, withLog = true)
        val before = db.dump()
        val now = (history.undo(seen) as UndoResult.NotUndone).now
        assertEquals("An old preview undoes nothing", before, db.dump())
        assertEquals(listOf(3L), now.undoFirst.map { it.batchId })
        val blocker = now.blockers.single() as UndoBlocker.ChangedLater
        assertEquals(RecordType.VERB to "ir", blocker.type to blocker.key)
        assertTrue(checkNotNull(blocker.source).isManual)

        val manual = history.undoable.first().first()
        assertTrue(manual.isManual)
        assertEquals(UndoResult.Undone(UndoCounts(changed = 1)), history.undo(preview(manual.batchId)))
        assertEquals(original, rows("SELECT pl FROM verbs WHERE id = 'ir'"))
        assertEquals("The version before, under a new number", listOf("3|1|2"), rows("SELECT revision, active, batchId FROM verbs WHERE id = 'ir'"))
        assertEquals(UndoResult.Undone(UndoCounts(withdrawn = 20)), history.undo(preview(2)))
        assertCounts(12, 72, 0)
    }

    @Test
    fun correctionWithoutALogBlocksAndStays() = runBlocking {
        db.loadStarterDeck()
        approve(madrid)
        correctByHand(3, withLog = false)
        val blocked = preview(2)
        assertEquals(emptyList<Any>(), blocked.undoFirst)
        assertEquals(listOf("ir"), blocked.blockers.map { it.key })
        assertEquals(UndoResult.NotUndone(blocked), history.undo(blocked))
        assertEquals(listOf("iść (dokądś)|1"), rows("SELECT pl, active FROM verbs WHERE id = 'ir'"))
    }

    @Test
    fun repeatedCommandNeverReachesTheChangeBefore() = runBlocking {
        prepareReference()
        val seen = preview(3)
        val done = UndoResult.Undone(UndoCounts(withdrawn = 8))
        assertEquals(List(2) { done }, List(2) { async(Dispatchers.IO) { history.undo(seen) } }.awaitAll())
        assertCounts(15, 79, 10)
        val before = db.dump()
        db.reopen()
        assertEquals("After a restart", done, history.undo(seen))
        assertEquals(before, db.dump())
        assertNull(history.preview(3))
    }

    @Test
    fun approvalWithoutChangesIsNotAStep() = runBlocking {
        prepareReference()
        assertEquals(ApprovalResult.Approved(0, 0), approve(valencia))
        val decided = pack("keep-01", """"forms": [], "exercises": [], "verbs": [{"id": "tener", "lemma": "tenerse", "pl": "mieć"}]""")
        assertEquals(ApprovalResult.Approved(0, 0), approve(decided, Decision.KEEP))
        assertEquals(1L, db.long("SELECT COUNT(*) FROM changes WHERE recordType = 'DECISION'"))
        assertEquals(listOf(3L, 2L), undoable())
        assertTrue(preview(3).isAllowed)
    }

    @Test
    fun undoingMakesOldPreviewsOfPacksOutOfDate() = runBlocking {
        prepareReference()
        val checked = TestDatabase.accepted(imports.check(MIXED_PACK))
        val draft = imports.save(checked)
        history.undo(preview(3))
        val result = imports.approve(draft.id, checked, checked.comparison.conflicts.associateWith { Decision.REPLACE })
        assertTrue(result is ApprovalResult.LibraryChanged)
        assertCounts(15, 79, 10)
    }

    /** Examples come with one pack, are withdrawn by a corrected answer and return with the old one. */
    @Test
    fun examplesFollowTheAnswerOfTheirFormAndLeaveAlone() = runBlocking {
        db.loadStarterDeck()
        val content = setOf("verbs", "forms", "answers", "builds", "build_blocks")
        fun content() = db.dump().filterKeys { it in content }
        val before = content()
        assertEquals(ApprovalResult.Approved(added = 3, changed = 0), approve(EXAMPLES_PACK))
        val change = pack(
            "answer-01",
            """"verbs": [], "exercises": [],
               "forms": [{"id": "conseguir.pret.1sg", "verbId": "conseguir", "category": "ind.pret", "person": "1sg", "answers": ["conseguí yo"]}]""",
        )
        assertEquals("With the explanation and both examples", ApprovalResult.Approved(added = 0, changed = 4), approve(change))
        assertEquals(emptyList<Any>(), db.repository.examplesForForm("conseguir.pret.1sg"))
        assertEquals("Another form keeps its own", 1, db.repository.summary.first().examples)
        assertFalse("The later change goes first", preview(2).isAllowed)

        assertEquals(UndoResult.Undone(UndoCounts(restored = 3, changed = 1)), history.undo(preview(3)))
        db.reopen()
        assertEquals(listOf("ex-01.1", "ex-01.2"), db.repository.examplesForForm("conseguir.pret.1sg").map { it.id })
        val restored = content()
        assertEquals(UndoResult.Undone(UndoCounts(withdrawn = 3)), history.undo(preview(2)))
        assertEquals("Only examples are left out", restored, content())
        assertEquals(before.keys, restored.keys)
        assertEquals(before.getValue("verbs"), restored.getValue("verbs"))
        assertEquals(before.getValue("answers").toSet(), restored.getValue("answers").toSet())
        assertEquals(0, db.repository.summary.first().examples)
        assertEquals("Withdrawn, not erased", 3L, db.long("SELECT COUNT(*) FROM verb_examples WHERE NOT active"))
    }

    @Test
    fun failureHalfWayLeavesNoTrace() = runBlocking {
        prepareReference()
        gradeValenciaAndMadrid()
        val seen = preview(3)
        val before = db.dump()
        for (place in listOf("exercises WHEN NEW.id = 'walencja-01.05'", "import_batches WHEN NEW.revertedAt IS NOT NULL")) {
            db.execute("CREATE TRIGGER broken BEFORE UPDATE ON $place BEGIN SELECT RAISE(ABORT, 'test'); END")
            try {
                history.undo(seen)
                fail("Stored in spite of the failure at $place")
            } catch (_: SQLiteException) {
                assertEquals(before, db.dump())
            }
            db.reopen()
            assertEquals(before, db.dump())
            db.execute("DROP TRIGGER broken")
        }
        assertEquals(UndoResult.Undone(UndoCounts(withdrawn = 8)), history.undo(seen))
        assertCounts(15, 79, 10)
    }

    /** Undoing gives one form its old answer back and brings another one back into use. */
    @Test
    fun returningKeyEndsConsentAndSkipsTheQuestionWithoutAGrade() = runBlocking {
        db.import(MIXED_PACK)
        val change = pack(
            "keys-01",
            """"verbs": [], "exercises": [],
               "forms": [{"id": "ir.pret.1sg", "verbId": "ir", "category": "ind.pret", "person": "1sg", "answers": ["me fui"]}],
               "notApplicable": [{"verbId": "ser", "category": "ind.pret", "person": "1sg", "reasonPl": "Próba"}]""",
        )
        assertEquals(ApprovalResult.Approved(added = 1, changed = 2), approve(change))
        db.execute("INSERT INTO hint_permissions VALUES ('mixed-01.01', 1, 1, 1, 0)")
        assertEquals(5, start(ItemKind.FORM).questions.size)
        start(ItemKind.EXERCISE)

        val preview = preview(2)
        assertEquals(UndoCounts(withdrawn = 1, restored = 1, changed = 1), preview.counts)
        assertEquals(
            listOf("Ayer fui a Toledo.", "Ayer iba a Toledo."),
            preview.records.single { it.key == "ir.pret.1sg" }.affected.exercises.single().after,
        )
        assertTrue(history.undo(preview) is UndoResult.Undone)
        db.reopen()
        assertEquals("Consent was about another answer", 0L, db.long("SELECT COUNT(*) FROM hint_permissions"))
        assertEquals(listOf("fui"), rows("SELECT text FROM answers WHERE formId = 'ir.pret.1sg'"))
        assertEquals(listOf("1"), rows("SELECT active FROM forms WHERE id = 'ser.pret.1sg'"))
        assertEquals(listOf("0"), rows("SELECT active FROM not_applicable WHERE verbId = 'ser'"))
        assertNull("The only sentence has another answer now", sessions.resume(ItemKind.EXERCISE)?.current)
        while (true) {
            val question = sessions.resume(ItemKind.FORM)?.current ?: break
            assertTrue(question.item.id != "ir.pret.1sg")
            assertTrue(reviews.grade(question.key, Answer.DontKnow) is GradingResult.Recorded)
            sessions.advance(question.key)
        }
        assertEquals(4L, db.long("SELECT COUNT(*) FROM attempts"))
        assertEquals(2L, db.long("SELECT COUNT(*) FROM session_occurrences WHERE phase = 'SKIPPED'"))
    }

    @Test
    fun returningTranslationKeepsTheQuestionButNotTheConsent() = runBlocking {
        db.import(MIXED_PACK)
        approve(MIXED_PACK.replace("Wczoraj pojechałem do Toledo.", "Wczoraj pojechałam do Toledo.").replace("\"iść\"", "\"jechać\""))
        db.execute("INSERT INTO hint_permissions VALUES ('mixed-01.01', 2, 1, 1, 0)")
        val round = start(ItemKind.FORM)
        val quiz = start(ItemKind.EXERCISE)
        assertEquals(UndoResult.Undone(UndoCounts(changed = 2)), history.undo(preview(2)))
        db.reopen()
        assertEquals(round.questions, sessions.resume(ItemKind.FORM)?.questions)
        assertEquals(quiz.current, sessions.resume(ItemKind.EXERCISE)?.current)
        assertEquals(listOf("Wczoraj pojechałem do Toledo.|3"), rows("SELECT pl, revision FROM exercises"))
        assertEquals("Consent covers one revision", 0L, db.long(
            "SELECT COUNT(*) FROM hint_permissions h JOIN exercises e ON e.id = h.exerciseId AND e.revision = h.exerciseRevision",
        ))
    }

    @Test
    fun checkedCardWithItsBookOutlivesItsForm() = runBlocking {
        db.loadStarterDeck()
        approve(madrid)
        // The deck has only the preterite, so all of these come from Madrid.
        val round = start(ItemKind.FORM, SessionFilter(FormFilter(categories = setOf(VerbCategory.PRESENT))))
        val first = round.questions.first()
        assertTrue(reviews.grade(first.key, Answer.Typed("zzzz")) is GradingResult.Recorded)
        assertTrue(sessions.openBook(first.key))
        val attempts = rows("SELECT * FROM attempts")
        val states = rows("SELECT * FROM review_states")
        assertTrue(history.undo(preview(2)) is UndoResult.Undone)
        db.reopen()

        val current = checkNotNull(sessions.resume(ItemKind.FORM)?.current)
        assertEquals(first.key, current.key)
        assertEquals(OccurrencePhase.CHECKED, current.phase)
        assertEquals("zzzz" to first.answers, current.draft.text to current.answers)
        assertEquals(setOf(first.item.id), current.openBookForms)
        val title = db.repository.formTitles(listOf(first.item.id)).getValue(first.item.id)
        val page = checkNotNull(db.repository.bookPage(title.verb.id, title.slot.category))
        assertTrue(page.rows.size == 6 && page.rows.all { it is BookRow.NoData })
        assertTrue(sessions.closeBook(first.key))
        assertTrue(sessions.advance(first.key))
        val finished = checkNotNull(sessions.resume(ItemKind.FORM))
        assertNull(finished.current)
        assertEquals(round.questions.size - 1, finished.questions.count { it.phase == OccurrencePhase.SKIPPED })
        assertEquals(attempts, rows("SELECT * FROM attempts"))
        assertEquals(states, rows("SELECT * FROM review_states"))
    }

    private companion object {
        const val PAELLA = "walencja-01.06"
        val LEARNING = setOf("attempts", "review_states", "sessions", "session_occurrences")
    }
}
