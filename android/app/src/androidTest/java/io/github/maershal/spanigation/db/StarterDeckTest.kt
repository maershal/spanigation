package io.github.maershal.spanigation.db

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.data.content.JsonContentPackReader
import io.github.maershal.spanigation.data.learning.RoomReviewRepository
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.data.library.RoomChangeHistory
import io.github.maershal.spanigation.data.library.RoomPackImport
import io.github.maershal.spanigation.data.library.StarterDeckLoader
import io.github.maershal.spanigation.data.library.contentHash
import io.github.maershal.spanigation.domain.content.PackValidator
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.Answer
import io.github.maershal.spanigation.domain.learning.GradingResult
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.APPROVED_LIBRARY
import io.github.maershal.spanigation.domain.library.ApprovalResult
import io.github.maershal.spanigation.domain.library.Conflict
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.library.LibrarySummary
import io.github.maershal.spanigation.domain.library.PackRelease
import io.github.maershal.spanigation.domain.library.Resolution
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.library.UndoResult
import io.github.maershal.spanigation.domain.library.starterDeckTrust
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import java.io.IOException
import java.time.ZoneOffset
import kotlin.system.measureTimeMillis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** All of these use a database file on disk, not an in-memory database. */
@RunWith(AndroidJUnit4::class)
class StarterDeckTest {
    @get:Rule
    val db = TestDatabase()

    private val deckCounts =
        LibrarySummary(verbs = 12, forms = 72, builds = 72, notes = 1, exercises = 0, hasExamples = true)

    @Test
    fun deckSurvivesClosingAndReopeningTheFile() = runBlocking {
        assertEquals(StarterDeckState.Ready(loadedNow = true), db.loadStarterDeck())
        val before = db.dump()

        db.reopen()

        assertEquals(deckCounts, db.repository.summary.first())
        assertEquals(before, db.dump())
        assertEquals(StarterDeckState.Ready(loadedNow = false), db.loadStarterDeck())
        assertEquals("Initializing again must not change anything", before, db.dump())
    }

    @Test
    fun storedContentEqualsThePackFile() = runBlocking {
        db.loadStarterDeck()
        db.reopen()

        val text = db.appAsset(StarterDeckLoader.ASSET_PATH).use { it.readBytes().decodeToString() }
        val pack = TestDatabase.accepted(
            PackValidator.validate(TestDatabase.accepted(JsonContentPackReader().read(text))),
        ).content
        for (verb in pack.verbs) {
            val entry = checkNotNull(db.repository.verbEntry(verb.id))
            assertEquals(verb, entry.verb)
            assertEquals(pack.forms.filter { it.slot.verbId == verb.id }, entry.forms)
        }
        for (form in pack.forms) {
            assertEquals(pack.builds.filter { it.formId == form.id }, db.repository.builds(form.id))
        }
        assertEquals(pack.notes.single(), db.repository.note(VerbCategory.PRETERITE))
    }

    @Test
    fun simultaneousStartsStoreTheDeckOnce() = runBlocking {
        val results = List(4) { async(Dispatchers.IO) { db.loadStarterDeck() } }.awaitAll()

        assertEquals(1, results.count { it == StarterDeckState.Ready(loadedNow = true) })
        assertEquals(3, results.count { it == StarterDeckState.Ready(loadedNow = false) })
        assertEquals(deckCounts, db.repository.summary.first())
        assertEquals(1, db.long("SELECT COUNT(*) FROM import_batches"))
    }

    @Test
    fun failureHalfwayLeavesEarlierDataUntouched() = runBlocking {
        db.import(MIXED_PACK)
        // Fails after verbs, forms, answers and some builds have already been written.
        db.execute(
            """
            CREATE TRIGGER fail_halfway BEFORE INSERT ON builds WHEN NEW.formId = 'salir.pret.1sg'
            BEGIN SELECT RAISE(ABORT, 'test failure'); END
            """,
        )
        val before = db.dump()

        assertEquals(StarterDeckState.Failed(), db.loadStarterDeck())
        assertEquals(before, db.dump())

        db.execute("DROP TRIGGER fail_halfway")
        db.reopen()
        assertEquals(before, db.dump())
        assertEquals(StarterDeckState.Ready(loadedNow = true), db.loadStarterDeck())
        assertEquals(12 + 4, db.repository.summary.first().verbs)
    }

    @Test
    fun clashWithStoredContentChangesNothing() = runBlocking {
        db.import(TestDatabase.sample("madryt-demo.json"))
        val before = db.dump()

        assertEquals(StarterDeckState.Failed(), db.loadStarterDeck())
        assertEquals(before, db.dump())
    }

    @Test
    fun rejectedOrUnreadableDeckIsNotStored() = runBlocking {
        val before = db.dump()
        val text = db.appAsset(StarterDeckLoader.ASSET_PATH).use { it.readBytes().decodeToString() }
        val wrongForm = text.replaceFirst("\"conseguiste\"]", "\"conseguisteX\"]")

        val rejected = db.loader { wrongForm.byteInputStream() }.load()
        assertTrue((rejected as StarterDeckState.Failed).issues.isNotEmpty())
        assertEquals(StarterDeckState.Failed(), db.loader { throw IOException("test") }.load())
        assertEquals(before, db.dump())
    }

    @Test
    fun unapprovedDeckIsNotStored() = runBlocking {
        val before = db.dump()
        assertEquals(StarterDeckState.AwaitingApproval, db.loader(trustOf = { null }).load())
        assertEquals(before, db.dump())
    }

    @Test
    fun approvedDeckIsNotMarkedAsExample() = runBlocking {
        everyday(bundled).load()
        assertEquals(deckCounts.copy(hasExamples = false), db.repository.summary.first())
    }

    @Test
    fun newInstallationGetsTheWholeLibraryAndImportingItAgainChangesNothing() = runBlocking {
        val time = measureTimeMillis {
            assertEquals(StarterDeckState.Ready(loadedNow = true), db.wholeLibraryLoader().load())
        }
        Log.i("BundledLibrary", "Stored in $time ms")
        db.reopen()
        val whole = LibrarySummary(verbs = 550, forms = 44725, builds = 48874, notes = 16, exercises = 495, hasExamples = false, examples = 6507)
        assertEquals(whole, db.repository.summary.first())
        assertEquals(0L, db.long("SELECT COUNT(*) FROM verbs WHERE id IN ('ser', 'tener', 'garantizar') AND rank IS NULL"))
        assertEquals(StarterDeckState.Ready(loadedNow = false), db.wholeLibraryLoader().load())
        for (name in listOf("czasowniki-25-presente", "miejsca-w-rankingu-1-35", "czasowniki-1-400-rozkazy", "czasowniki-401-430", "zdania-02", "grammar-quiz-01", "czasowniki-1-400-zakazy", "przyklady-1-25", "przyklady-301-400", "czasowniki-431-550", "zdania-03")) {
            val checked = TestDatabase.accepted(imports.check(TestDatabase.sample("$name.json")))
            assertEquals(emptyList<Any>(), checked.comparison.conflicts)
            assertEquals(ApprovalResult.Approved(0, 0), imports.approve(imports.save(checked).id, checked, emptyMap()))
        }
        assertEquals(whole, db.repository.summary.first())
    }

    @Test
    fun installationThatHasSomethingKeepsItsOwnChoice() = runBlocking {
        db.loadStarterDeck()
        val before = db.dump()
        assertEquals(StarterDeckState.Ready(loadedNow = false), db.wholeLibraryLoader().load())
        assertEquals("Only the deck, as before the update", before, db.dump())
    }

    @Test
    fun aPackThatIsNotTheApprovedOneStopsTheWholeLibrary() = runBlocking {
        val before = db.dump()
        val changed = APPROVED_LIBRARY.take(2).map { it.copy(contentHash = "0") }
        assertEquals(StarterDeckState.Failed(), db.wholeLibraryLoader(changed).load())
        assertEquals(before, db.dump())
        assertEquals(StarterDeckState.Ready(loadedNow = true), db.wholeLibraryLoader(APPROVED_LIBRARY.take(2)).load())
        assertEquals(35, db.repository.summary.first().verbs)
    }

    @Test
    fun libraryOlderThanThePacksIsOfferedTheMissingOnesInOrder() = runBlocking {
        everyday(bundled).load()
        val before = db.dump()
        val loader = db.wholeLibraryLoader()
        assertEquals(StarterDeckState.Ready(loadedNow = false), loader.load())
        assertEquals("Nothing before the files are looked through", emptyList<PackRelease>(), loader.availableUpdates.first())
        loader.lookForUpdates()
        assertEquals(APPROVED_LIBRARY, loader.availableUpdates.first())
        assertEquals("Only offered", before, db.dump())

        val (places, present, past) = APPROVED_LIBRARY
        // Approved from the app.
        val checked = TestDatabase.accepted(imports.check(loader.read(places)))
        val draft = imports.save(checked)
        assertEquals("Its draft is on the list instead", APPROVED_LIBRARY - places, loader.availableUpdates.first())
        assertTrue(imports.approve(draft.id, checked, emptyMap()) is ApprovalResult.Approved)
        assertEquals(APPROVED_LIBRARY - places, loader.availableUpdates.first())
        // Approved from a file, saved with other line endings.
        val file = TestDatabase.accepted(imports.check(loader.read(present).replace("\n", "\r\n")))
        assertTrue(imports.approve(imports.save(file).id, file, emptyMap()) is ApprovalResult.Approved)
        // Rejected.
        imports.reject(imports.save(TestDatabase.accepted(imports.check(loader.read(past)))).id)
        val left = APPROVED_LIBRARY.drop(3)
        assertEquals(left, loader.availableUpdates.first())

        db.reopen()
        val restarted = db.wholeLibraryLoader().apply { lookForUpdates() }
        assertEquals("A rejected pack does not come back", left, restarted.availableUpdates.first())
        val history = RoomChangeHistory(db.database, TestDatabase.clock)
        assertTrue(history.undo(checkNotNull(history.preview(history.undoable.first().first().batchId))) is UndoResult.Undone)
        assertEquals("An undone one does", listOf(present) + left, restarted.availableUpdates.first())
    }

    /** The library of version 0.1.0 with the fifteen packs that came in 0.2.0. */
    @Test
    fun packsOfTheUpdateJoinTheLibraryWithoutAnyDecision() = runBlocking {
        db.wholeLibraryLoader(APPROVED_LIBRARY.take(35)).load()
        val loader = db.wholeLibraryLoader().apply { lookForUpdates() }
        val offered = loader.availableUpdates.first()
        assertEquals(APPROVED_LIBRARY.drop(35), offered)
        for (release in offered) {
            val pack = TestDatabase.accepted(imports.check(loader.read(release)))
            val plan = (pack.resolve(emptyMap()) as Resolution.Ready).plan
            assertEquals(release.packId, 0, plan.withdrawn)
            assertEquals(pack.comparison.titlePl, loader.titlePl(release))
            assertEquals(ApprovalResult.Approved(plan.added, plan.changed), imports.saveAndApprove(pack))
        }
        assertEquals(emptyList<PackRelease>(), loader.availableUpdates.first())
        val joined = db.repository.summary.first()
        assertEquals(550, joined.verbs)
        assertEquals(44_725, joined.forms)
    }

    @Test
    fun missingPacksAreNotOfferedToAnEmptyOrACompleteLibrary() = runBlocking {
        val loader = db.wholeLibraryLoader(APPROVED_LIBRARY.take(2)).apply { lookForUpdates() }
        assertEquals("Empty", emptyList<PackRelease>(), loader.availableUpdates.first())
        assertEquals(StarterDeckState.Ready(loadedNow = true), loader.load())
        assertEquals("Complete", emptyList<PackRelease>(), loader.availableUpdates.first())
    }

    @Test
    fun aFileThatIsNotTheOfferedReleaseIsNotRead() = runBlocking {
        val changed = APPROVED_LIBRARY.first().copy(contentHash = "0")
        assertThrows(IOException::class.java) { runBlocking { db.wholeLibraryLoader(listOf(changed)).read(changed) } }
        Unit
    }

    // What the app would bundle after an edit. These are copies: the file in content/ stays as it is.
    private val bundled by lazy {
        db.appAsset(StarterDeckLoader.ASSET_PATH).use { it.readBytes().decodeToString() }.replace("\r\n", "\n")
    }
    private val newer by lazy {
        bundled.replaceFirst("\"pl\":\"mieć\"", "\"pl\":\"mieć, posiadać\"").also { assertNotEquals(bundled, it) }
    }

    /** The real rule of the everyday build and of the trial one. */
    private fun everyday(text: String) = db.loader({ starterDeckTrust(it, isTrialBuild = false) }) { text.byteInputStream() }
    private fun trial(text: String) = db.loader({ starterDeckTrust(it, isTrialBuild = true) }) { text.byteInputStream() }

    /** An app whose approved release is [text]. */
    private fun approving(text: String) = db.loader(
        trustOf = { if (it.contentHash == contentHash(text)) ContentTrust.APPROVED else null },
    ) { text.byteInputStream() }

    /** One start of the app over a library that already has the deck. Returns the text of the deck it offers. */
    private suspend fun start(loader: StarterDeckLoader): String? {
        assertEquals(StarterDeckState.Ready(loadedNow = false), loader.load())
        loader.lookForUpdates()
        return loader.availableUpdates.first().singleOrNull()?.let { loader.read(it) }
    }

    private val imports get() = RoomPackImport(db.database, db.repository, JsonContentPackReader(), TestDatabase.clock)

    private suspend fun meaningOfTener() = checkNotNull(db.repository.verbEntry("tener")).verb.pl

    @Test
    fun lineEndingsDoNotMakeAnotherRelease() = runBlocking {
        assertEquals(StarterDeckState.Ready(loadedNow = true), everyday(bundled.replace("\n", "\r\n")).load())
        assertEquals(deckCounts.copy(hasExamples = false), db.repository.summary.first())
        assertNull(start(everyday(bundled)))
        assertNull(start(everyday(bundled.replace("\n", "\r\n"))))
    }

    @Test
    fun changedDeckUnderTheSameIdDoesNotInheritTheApproval() = runBlocking {
        val before = db.dump()
        assertEquals(StarterDeckState.AwaitingApproval, everyday(newer).load())
        assertEquals(before, db.dump())

        assertEquals(StarterDeckState.Ready(loadedNow = true), trial(newer).load())
        assertEquals(deckCounts, db.repository.summary.first())
    }

    @Test
    fun unapprovedOrBrokenNewerDeckIsNotOfferedAndDoesNotStopLearning() = runBlocking {
        everyday(bundled).load()
        val before = db.dump()

        assertNull(start(everyday(newer)))
        assertNull(start(trial(newer)))
        assertNull(start(approving("{")))
        assertNull(start(db.loader { throw IOException("test") }))
        assertEquals(before, db.dump())
    }

    @Test
    fun approvedNewerDeckIsOnlyOfferedAndTheExampleStaysAnExample() = runBlocking {
        db.loadStarterDeck()
        val before = db.dump()

        repeat(2) {
            assertEquals(newer, start(approving(newer)))
            db.reopen()
        }
        assertEquals(before, db.dump())
        assertEquals(deckCounts, db.repository.summary.first())
        // The very release that was stored as an example, approved since then.
        assertNull(start(everyday(bundled)))
        assertEquals(before, db.dump())
    }

    @Test
    fun localCorrectionIsAConflictAndARejectedUpdateDoesNotComeBack() = runBlocking {
        everyday(bundled).load()
        db.execute(
            "INSERT INTO import_batches (titlePl, source, origin, trust, createdAt) VALUES ('Ręcznie', '', 'MANUAL', 'APPROVED', 1)",
        )
        db.execute("UPDATE verbs SET pl = 'mieć (coś)', revision = 2, batchId = (SELECT MAX(id) FROM import_batches) WHERE id = 'tener'")
        val library = db.dump() - "drafts"

        val offered = checkNotNull(start(approving(newer)))
        val checked = TestDatabase.accepted(imports.check(offered))
        val conflict = checked.comparison.conflicts.single()
        assertEquals("tener", conflict.recordKey)
        assertTrue(conflict.conflict is Conflict.LaterCorrection)
        val draft = imports.save(checked)
        assertNull("The draft is on the list instead", start(approving(newer)))

        imports.reject(draft.id)
        db.reopen()
        assertNull(start(approving(newer.replace("\n", "\r\n"))))
        assertEquals(library, db.dump() - "drafts")
        assertEquals("mieć (coś)", meaningOfTener())

        val evenNewer = newer.replaceFirst("mieć, posiadać", "mieć coś")
        assertEquals("Another release is another decision", evenNewer, start(approving(evenNewer)))
    }

    @Test
    fun approvedUpdateCanBeUndoneAndNeverTouchesLearning() = runBlocking {
        everyday(bundled).load()
        val sessions = RoomSessionRepository(db.database, db.repository, TestDatabase.clock, { ZoneOffset.UTC }, emptyFlow()) { 1 }
        val reviews = RoomReviewRepository(db.database, TestDatabase.clock) { ZoneOffset.UTC }
        val request = SessionRequest(ItemKind.FORM, answerMethod = AnswerMethod.TYPED)
        val round = (sessions.start(request) as StartResult.Started).session
        assertTrue(reviews.grade(round.questions.first().key, Answer.DontKnow) is GradingResult.Recorded)
        fun learning() = db.dump().filterKeys { it in listOf("review_states", "attempts") }
        val learnt = learning()
        assertEquals(1, learnt.getValue("review_states").size)
        assertEquals(1, learnt.getValue("attempts").size)

        val checked = TestDatabase.accepted(imports.check(checkNotNull(start(approving(newer)))))
        assertEquals(ApprovalResult.Approved(added = 0, changed = 1), imports.approve(imports.save(checked).id, checked, emptyMap()))
        assertEquals("mieć, posiadać", meaningOfTener())
        assertEquals(learnt, learning())
        db.reopen()
        assertNull(start(approving(newer)))
        assertNull("An older app does not offer to go back", start(approving(bundled)))

        val history = RoomChangeHistory(db.database, TestDatabase.clock)
        val update = history.undoable.first().single()
        assertTrue(history.undo(checkNotNull(history.preview(update.batchId))) is UndoResult.Undone)
        assertEquals("mieć", meaningOfTener())
        assertEquals(learnt, learning())
        assertEquals(newer, start(approving(newer)))
    }
}
