package io.github.maershal.spanigation.db

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.data.content.JsonContentPackReader
import io.github.maershal.spanigation.data.library.StarterDeckLoader
import io.github.maershal.spanigation.domain.content.PackValidator
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.library.LibrarySummary
import io.github.maershal.spanigation.domain.library.StarterDeckState
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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

        val rejected = db.loader { wrongForm.byteInputStream() }.load(ContentTrust.EXAMPLE)
        assertTrue((rejected as StarterDeckState.Failed).issues.isNotEmpty())
        assertEquals(StarterDeckState.Failed(), db.loader { throw IOException("test") }.load(ContentTrust.EXAMPLE))
        assertEquals(before, db.dump())
    }

    @Test
    fun unapprovedDeckIsNotStored() = runBlocking {
        val before = db.dump()
        assertEquals(StarterDeckState.AwaitingApproval, db.loader().load(null))
        assertEquals(before, db.dump())
    }

    @Test
    fun approvedDeckIsNotMarkedAsExample() = runBlocking {
        db.loader().load(ContentTrust.APPROVED)
        assertEquals(deckCounts.copy(hasExamples = false), db.repository.summary.first())
    }
}
