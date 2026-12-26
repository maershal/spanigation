package io.github.maershal.spanigation.db

import android.database.sqlite.SQLiteException
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.data.content.JsonContentPackReader
import io.github.maershal.spanigation.data.learning.RoomReviewRepository
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.data.library.RoomPackImport
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.learning.Answer
import io.github.maershal.spanigation.domain.learning.GradingResult
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.ApprovalResult
import io.github.maershal.spanigation.domain.library.CheckedPack
import io.github.maershal.spanigation.domain.library.Conflict
import io.github.maershal.spanigation.domain.library.Decision
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.ImportDraft
import io.github.maershal.spanigation.domain.library.OpenedDraft
import io.github.maershal.spanigation.domain.library.RecordType
import io.github.maershal.spanigation.domain.library.Resolution
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** From a draft to the library, on a real database file. */
@RunWith(AndroidJUnit4::class)
class PackApprovalTest {
    @get:Rule
    val db = TestDatabase()

    private val imports get() = RoomPackImport(db.database, db.repository, JsonContentPackReader(), TestDatabase.clock)
    private var seed = 0L
    private val sessions
        get() = RoomSessionRepository(db.database, db.repository, TestDatabase.clock, { ZoneOffset.UTC }, emptyFlow()) { seed++ }
    private val reviews get() = RoomReviewRepository(db.database, TestDatabase.clock) { ZoneOffset.UTC }

    private val madrid = TestDatabase.sample("madryt-demo.json")
    private val valencia = TestDatabase.sample("walencja-01.json")

    private suspend fun save(text: String): Pair<ImportDraft, CheckedPack> {
        val checked = TestDatabase.accepted(imports.check(text))
        return imports.save(checked) to checked
    }

    private suspend fun approve(draft: Pair<ImportDraft, CheckedPack>, decision: Decision? = null): ApprovalResult =
        approve(draft.first.id, draft.second, decision)

    /** The same [decision] for every conflict. */
    private suspend fun approve(id: String, seen: CheckedPack, decision: Decision?): ApprovalResult =
        imports.approve(id, seen, if (decision == null) emptyMap() else seen.comparison.conflicts.associateWith { decision })

    private fun pack(id: String, lists: String) =
        """{"schemaVersion": 1, "packId": "$id", "titlePl": "$id", "locale": "es-ES", "source": "test", $lists}"""

    private fun text(sql: String): String? = db.database.openHelper.readableDatabase.query(sql).use {
        if (it.moveToFirst()) it.getString(0) else null
    }

    private suspend fun assertCounts(verbs: Int, forms: Int, exercises: Int) {
        val summary = db.repository.summary.first()
        assertEquals(Triple(verbs, forms, exercises), Triple(summary.verbs, summary.forms, summary.exercises))
        assertEquals(72 to 1, summary.builds to summary.notes)
    }

    private fun learning() = db.dump().filterKeys { it in setOf("attempts", "review_states", "sessions", "session_occurrences") }

    private fun undoSteps() = db.long("SELECT COUNT(DISTINCT batchId) FROM changes WHERE recordType <> 'DECISION'")

    /** Answers cards until *hacer · vosotros* has been graded in an everyday round. */
    private suspend fun gradeHacer() {
        val filter = SessionFilter(FormFilter(persons = setOf(Person.fromCode("2pl")!!)))
        while (true) {
            val round = (sessions.start(SessionRequest(ItemKind.FORM, filter)) as StartResult.Started).session
            if (round.questions.none { it.item.id == HACER }) {
                sessions.close(round.id)
                continue
            }
            for (question in round.questions) {
                assertTrue(sessions.reveal(question.key))
                assertTrue(reviews.grade(question.key, Answer.SelfAssessed(true)) is GradingResult.Recorded)
                if (question.item.id == HACER) return
            }
        }
    }

    @Test
    fun referenceScenario() = runBlocking {
        db.loadStarterDeck()
        assertCounts(12, 72, 0)
        gradeHacer()
        val before = learning()

        val first = save(madrid)
        assertEquals("A draft is not in the library", 0L, undoSteps())
        assertEquals(ApprovalResult.Approved(added = 20, changed = 0), approve(first))
        db.reopen()
        assertCounts(15, 79, 10)
        assertEquals("Nothing else was touched", 72L, db.long("SELECT COUNT(*) FROM forms WHERE batchId = 1 AND revision = 1"))
        assertEquals(emptyList<ImportDraft>(), imports.drafts.first())

        val again = save(madrid)
        // The last one only counts the IDs of batches.
        val notContent = setOf("import_batches", "drafts", "sqlite_sequence")
        val content = db.dump() - notContent
        assertEquals(ApprovalResult.Approved(0, 0), approve(again))
        db.reopen()
        assertCounts(15, 79, 10)
        assertEquals("Nothing to undo", 1L, undoSteps())
        assertEquals(content, db.dump() - notContent)

        assertEquals(ApprovalResult.Approved(8, 0), approve(save(valencia)))
        db.reopen()
        assertCounts(15, 79, 18)
        assertEquals(2L, undoSteps())
        assertEquals(before, learning())
        assertEquals(1L, db.long("SELECT step FROM review_states WHERE itemId = '$HACER'"))
        assertEquals("APPROVED", text("SELECT trust FROM import_batches WHERE id = 4"))
        // Even much later the first draft remembers its own result.
        assertEquals(ApprovalResult.Approved(20, 0), approve(first))
        assertEquals(4L, db.long("SELECT COUNT(*) FROM import_batches"))
    }

    @Test
    fun verbPacksJoinTheStarterDeckOneByOne() = runBlocking {
        val tenses = listOf("presente", "indefinido", "imperfecto", "perfecto")
        val packs = listOf("25", "26-35", "36-105").flatMap { verbs -> tenses.map { TestDatabase.sample("czasowniki-$verbs-$it.json") } } +
            TestDatabase.sample("miejsca-w-rankingu-1-35.json") + TestDatabase.sample("granada-01.json") +
            (tenses.map { "106-400-$it" } + "1-400-futuro" + "1-400-rozkazy").map { TestDatabase.sample("czasowniki-$it.json") }
        db.loadStarterDeck()
        gradeHacer()
        val before = learning()

        val results = packs.map { pack ->
            val draft = save(pack)
            assertEquals(emptyList<Conflict>(), draft.second.comparison.conflicts)
            approve(draft)
        }
        // Verbs are new only once and the starter deck already has 72 forms with builds in indefinido.
        assertEquals(APPROVED.map { (added, changed) -> ApprovalResult.Approved(added, changed) }, results)
        db.reopen()
        val summary = db.repository.summary.first()
        assertEquals(
            listOf(400, 13576, 13503, 6, 8),
            summary.run { listOf(verbs, forms, builds, notes, exercises) },
        )
        assertEquals(before, learning())

        for (pack in packs) assertEquals(ApprovalResult.Approved(0, 0), approve(save(pack)))
        // Madrid gives no regularity, which must not count as a change.
        val madridAfter = save(madrid)
        assertEquals(emptyList<Conflict>(), madridAfter.second.comparison.conflicts)
        assertEquals(ApprovalResult.Approved(added = 10, changed = 0), approve(madridAfter))
    }

    @Test
    fun oneDraftApprovedTwiceAtOnceIsStoredOnce() = runBlocking {
        db.loadStarterDeck()
        val draft = save(madrid)
        val results = List(2) { async(Dispatchers.IO) { approve(draft) } }.awaitAll()
        assertEquals(List(2) { ApprovalResult.Approved(20, 0) }, results)
        assertEquals(2L, db.long("SELECT COUNT(*) FROM import_batches"))
        assertEquals(20L, db.long("SELECT COUNT(*) FROM changes"))
    }

    @Test
    fun onlyOneOfTwoDraftsSeenTogetherGetsThrough() = runBlocking {
        db.loadStarterDeck()
        val drafts = listOf(save(madrid), save(MIXED_PACK))
        val results = drafts.map { async(Dispatchers.IO) { approve(it) } }.awaitAll()
        assertEquals(1, results.count { it is ApprovalResult.Approved })
        val refreshed = (results.single { it !is ApprovalResult.Approved } as ApprovalResult.LibraryChanged).draft
        assertTrue(refreshed.isLibraryChanged)
        assertEquals(1L, undoSteps())
        assertEquals(refreshed.draft.id, imports.drafts.first().single().id)
        // What both packs have in common was stored by the winner, so nothing is a surprise now.
        val seen = TestDatabase.accepted(refreshed.pack)
        assertTrue(approve(refreshed.draft.id, seen, Decision.REPLACE) is ApprovalResult.Approved)
    }

    @Test
    fun formAgainstAnExceptionFollowsTheDecision() = runBlocking {
        db.import(MIXED_PACK)
        val command = pack(
            "oir-01",
            """"verbs": [], "exercises": [], "forms": [{"id": "oir.imp.aff.1pl", "verbId": "oir", "category": "imp.aff",
               "person": "1pl", "answers": ["oigamos"]}]""",
        )
        val draft = save(command)
        val before = db.dump()
        assertThrows(IllegalStateException::class.java) { runBlocking { imports.saveAndApprove(draft.second) } }
        assertEquals("Not even refreshed", before, db.dump())
        assertEquals(Resolution.Undecided(1), (approve(draft) as ApprovalResult.NotReady).resolution)
        assertEquals(before, db.dump())

        assertEquals(ApprovalResult.Approved(0, 0), approve(draft, Decision.KEEP))
        assertEquals("""{"FORM_MEETS_EXCEPTION":"KEEP"}""", text("SELECT after FROM changes WHERE recordType = 'DECISION'"))
        assertEquals(1L, db.long("SELECT active FROM not_applicable"))
        assertNull(text("SELECT id FROM forms WHERE id = 'oir.imp.aff.1pl'"))
        assertEquals(0L, undoSteps())

        assertEquals(ApprovalResult.Approved(1, 1), approve(save(command), Decision.REPLACE))
        db.reopen()
        assertEquals("Withdrawn, not erased", 0L, db.long("SELECT active FROM not_applicable"))
        assertEquals(1L, db.long("SELECT active FROM forms WHERE id = 'oir.imp.aff.1pl'"))
        val record = """{"verbId":"oir","category":"imp.aff","person":"1pl","reasonPl":"Przykład"}"""
        assertEquals(
            """{"version":1,"revision":1,"active":true,"batchId":1,"record":$record}""",
            text("SELECT `before` FROM changes WHERE recordType = 'NOT_APPLICABLE'"),
        )
        assertEquals(
            """{"version":1,"revision":2,"active":false,"batchId":3,"record":$record}""",
            text("SELECT after FROM changes WHERE recordType = 'NOT_APPLICABLE'"),
        )
    }

    /** As the editor of a later stage will do it: a manual batch and a new revision. */
    private fun correctByHand() {
        db.execute(
            "INSERT INTO import_batches (titlePl, source, origin, trust, createdAt) VALUES ('Ręcznie', '', 'MANUAL', 'APPROVED', 1)",
        )
        db.execute("UPDATE verbs SET pl = 'mieć (coś)', revision = 2, batchId = (SELECT MAX(id) FROM import_batches) WHERE id = 'tener'")
    }

    @Test
    fun olderDraftDoesNotReplaceALaterCorrectionByTheWay() = runBlocking {
        db.loadStarterDeck()
        assertEquals("mieć", text("SELECT pl FROM verbs WHERE id = 'tener'"))
        val draft = save(madrid)
        correctByHand()
        val before = db.dump()
        val refreshed: OpenedDraft = (approve(draft) as ApprovalResult.LibraryChanged).draft
        assertEquals("Nothing stored", before, db.dump())

        val seen = TestDatabase.accepted(refreshed.pack)
        val conflict = seen.comparison.conflicts.single()
        assertEquals(RecordType.VERB to "tener", conflict.type to conflict.recordKey)
        assertTrue((conflict.conflict as Conflict.LaterCorrection).source.isManual)
        assertEquals(ApprovalResult.Approved(20, 0), approve(draft.first.id, seen, Decision.KEEP))
        assertEquals("mieć (coś)", text("SELECT pl FROM verbs WHERE id = 'tener'"))
        assertEquals(2L, db.long("SELECT revision FROM verbs WHERE id = 'tener'"))
        // A pack read again after the correction has to ask as well.
        assertEquals(1, save(madrid).second.comparison.conflicts.size)
    }

    @Test
    fun draftOlderThanAnotherImportAsksToo() = runBlocking {
        db.loadStarterDeck()
        val (draft, _) = save(pack("old-01", """"forms": [], "exercises": [], "verbs": [{"id": "tener", "lemma": "tener", "pl": "posiadać"}]"""))
        approve(save(pack("new-01", """"forms": [], "exercises": [], "verbs": [{"id": "tener", "lemma": "tener", "pl": "mieć (coś)"}]""")))
        db.reopen()
        val opened = checkNotNull(imports.open(draft.id))
        assertTrue(opened.isLibraryChanged)
        val conflict = TestDatabase.accepted(opened.pack).comparison.conflicts.single().conflict as Conflict.LaterCorrection
        assertEquals("new-01", conflict.source.titlePl)
    }

    @Test
    fun undoingABatchAlsoStopsAnOldPreview() = runBlocking {
        db.loadStarterDeck()
        approve(save(MIXED_PACK), Decision.REPLACE)
        val draft = save(madrid)
        db.execute("UPDATE import_batches SET revertedAt = ${TestDatabase.clock.millis() + 1} WHERE id = 2")
        assertTrue(approve(draft) is ApprovalResult.LibraryChanged)
        assertTrue(checkNotNull(imports.open(draft.first.id)).isLibraryChanged)
        assertEquals(1L, undoSteps())
    }

    @Test
    fun failureHalfWayLeavesNoTrace() = runBlocking {
        db.loadStarterDeck()
        gradeHacer()
        val draft = save(madrid)
        val before = db.dump()
        val failures = listOf(
            "exercises WHEN NEW.id = 'madryt-demo-01.06'",
            "changes WHEN NEW.recordKey = 'madryt-demo-01.10'",
        )
        for (place in failures) {
            db.execute("CREATE TRIGGER broken BEFORE INSERT ON $place BEGIN SELECT RAISE(ABORT, 'test'); END")
            try {
                approve(draft)
                fail("Stored in spite of the failure at $place")
            } catch (_: SQLiteException) {
                assertEquals(before, db.dump())
            }
            db.reopen()
            assertEquals(before, db.dump())
            db.execute("DROP TRIGGER broken")
        }
        assertEquals(listOf(draft.first), imports.drafts.first())
        assertEquals(ApprovalResult.Approved(20, 0), approve(draft))
        assertCounts(15, 79, 10)
    }

    /** Two keys change under an open round and an open quiz: one gets another answer, one is withdrawn. */
    @Test
    fun changedKeyEndsConsentAndSkipsTheQuestionWithoutAGrade() = runBlocking {
        db.import(MIXED_PACK)
        db.execute("INSERT INTO hint_permissions VALUES ('mixed-01.01', 1, 1, 1, 0)")
        val round = (sessions.start(SessionRequest(ItemKind.FORM)) as StartResult.Started).session
        assertEquals(6, round.questions.size)
        sessions.start(SessionRequest(ItemKind.EXERCISE))
        val reworded = MIXED_PACK.replace("Wczoraj pojechałem do Toledo.", "Wczoraj pojechałam do Toledo.")

        assertEquals(ApprovalResult.Approved(0, 1), approve(save(reworded)))
        assertEquals("A translation is not a key", 0, sessions.resume(ItemKind.EXERCISE)?.position)
        assertEquals(2L, db.long("SELECT revision FROM exercises"))
        assertEquals("Consent covers one revision", 0L, db.long(
            "SELECT COUNT(*) FROM hint_permissions h JOIN exercises e ON e.id = h.exerciseId AND e.revision = h.exerciseRevision",
        ))
        db.execute("INSERT INTO hint_permissions VALUES ('mixed-01.01', 2, 1, 1, 0)")

        val change = pack(
            "keys-01",
            """"verbs": [], "exercises": [],
               "forms": [{"id": "ir.pret.1sg", "verbId": "ir", "category": "ind.pret", "person": "1sg", "answers": ["me fui"]}],
               "notApplicable": [{"verbId": "ser", "category": "ind.pret", "person": "1sg", "reasonPl": "Próba"}]""",
        )
        assertEquals(ApprovalResult.Approved(added = 1, changed = 2), approve(save(change), Decision.REPLACE))
        db.reopen()
        assertEquals(0L, db.long("SELECT COUNT(*) FROM hint_permissions"))
        assertEquals("me fui", text("SELECT text FROM answers WHERE formId = 'ir.pret.1sg'"))
        assertNull("The only sentence cannot be asked any more", sessions.resume(ItemKind.EXERCISE)?.current)
        while (true) {
            val question = sessions.resume(ItemKind.FORM)?.current ?: break
            assertTrue(question.item.id !in setOf("ir.pret.1sg", "ser.pret.1sg"))
            assertTrue(sessions.reveal(question.key))
            reviews.grade(question.key, Answer.SelfAssessed(true))
        }
        assertEquals(4L, db.long("SELECT COUNT(*) FROM attempts"))
        assertEquals(3L, db.long("SELECT COUNT(*) FROM session_occurrences WHERE phase = 'SKIPPED'"))
    }

    @Test
    fun examplesAreAddedWithoutTouchingVerbsAndForms() = runBlocking {
        db.loadStarterDeck()
        val others = db.dump() - setOf("verb_examples", "changes", "import_batches", "drafts", "sqlite_sequence")
        assertEquals(ApprovalResult.Approved(added = 3, changed = 0), approve(save(EXAMPLES_PACK)))
        db.reopen()
        assertEquals(others, db.dump().filterKeys { it in others })
        assertEquals(3, db.repository.summary.first().examples)
        assertEquals(listOf("ex-01.1", "ex-01.2"), db.repository.examplesForForm("conseguir.pret.1sg").map { it.id })
        assertEquals("The same pack again has nothing to add", ApprovalResult.Approved(0, 0), approve(save(EXAMPLES_PACK)))

        val corrected = EXAMPLES_PACK.replace("Zdobyłem dwa bilety.", "Zdobyłam dwa bilety.")
        assertEquals(ApprovalResult.Approved(added = 0, changed = 1), approve(save(corrected)))
        assertEquals("Zdobyłam dwa bilety.", db.repository.examplesForForm("conseguir.pret.1sg").last().pl)
        assertEquals(others, db.dump().filterKeys { it in others })
    }

    @Test
    fun closedDraftsStayClosed() = runBlocking {
        db.loadStarterDeck()
        val rejected = save(madrid)
        imports.reject(rejected.first.id)
        assertEquals(ApprovalResult.Gone, approve(rejected))
        assertEquals(ApprovalResult.Gone, imports.approve("unknown", rejected.second, emptyMap()))
        val approved = save(madrid)
        approve(approved)
        imports.reject(approved.first.id)
        assertNull(imports.open(approved.first.id))
        assertEquals(1L, db.long("SELECT COUNT(*) FROM drafts WHERE rejectedAt IS NOT NULL"))
    }

    private companion object {
        const val HACER = "hacer.pret.2pl"

        /** Added and changed records of every pack; the one with 35 changes only gives places to known verbs. */
        val APPROVED = listOf(290, 144, 289, 295, 128, 120, 120, 120, 906, 836, 836, 836).map { it to 0 } + listOf(0 to 35, 8 to 0) +
            listOf(3811, 3510, 3516, 3528, 4773, 3404).map { it to 0 }
    }
}
