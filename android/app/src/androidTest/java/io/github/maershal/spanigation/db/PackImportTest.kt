package io.github.maershal.spanigation.db

import android.database.sqlite.SQLiteBlobTooBigException
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.data.content.JsonContentPackReader
import io.github.maershal.spanigation.data.learning.RoomReviewRepository
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.data.library.RoomPackImport
import io.github.maershal.spanigation.domain.content.ContentPackReader
import io.github.maershal.spanigation.domain.content.IssueCode
import io.github.maershal.spanigation.domain.content.PackResult
import io.github.maershal.spanigation.domain.learning.Answer
import io.github.maershal.spanigation.domain.learning.GradingResult
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.OccurrenceKey
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.CheckedPack
import io.github.maershal.spanigation.domain.library.RecordCounts
import io.github.maershal.spanigation.domain.library.RecordType
import java.time.ZoneOffset
import kotlin.time.measureTimedValue
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Drafts on a real database file. Only the `drafts` table may ever change. */
@RunWith(AndroidJUnit4::class)
class PackImportTest {
    @get:Rule
    val db = TestDatabase()

    private val imports get() = RoomPackImport(db.database, db.repository, JsonContentPackReader(), TestDatabase.clock)

    private suspend fun check(text: String): CheckedPack = TestDatabase.accepted(imports.check(text))

    private fun dumpWithoutDrafts() = db.dump() - "drafts"

    /** A valid pack of exactly [bytes] bytes, with letters of one, two, three and four bytes. */
    private fun largePack(bytes: Int): String {
        val filler = "Zażółć gęślą jaźń — 😀 ".repeat(80)
        val text = buildString {
            append("""{"schemaVersion": 1, "packId": "large-01", "titlePl": "Duża", "locale": "es-ES", "source": "test", "verbs": [""")
            append("""{"id": "ir", "lemma": "ir", "pl": "iść"}], "forms": [""")
            append("""{"id": "ir.pret.1sg", "verbId": "ir", "category": "ind.pret", "person": "1sg", "answers": ["fui"]}], "exercises": [""")
            var size = toString().toByteArray().size
            var number = 0
            while (true) {
                val record = (if (number == 0) "" else ",") + """{"id": "large-01.$number", "level": "A2", "topic": "t", """ +
                    """"formIds": ["ir.pret.1sg"], "es": "Ayer $number ___.", "pl": "$filler", "whyPl": "$filler"}"""
                size += record.toByteArray().size
                if (size > bytes - 2) break
                append(record)
                number++
            }
            append("]}")
        }
        return text + " ".repeat(bytes - text.toByteArray().size)
    }

    @Test
    fun largestPackSurvivesARestart() = runBlocking {
        db.loadStarterDeck()
        val text = largePack(ContentPackReader.MAX_BYTES)
        assertEquals(ContentPackReader.MAX_BYTES, text.toByteArray().size)
        val (checked, checkTime) = measureTimedValue { check(text) }
        val (draft, saveTime) = measureTimedValue { imports.save(checked) }
        assertEquals("Saved twice", draft, imports.save(checked))
        db.reopen()
        assertEquals(listOf(draft), imports.drafts.first())
        val (opened, openTime) = measureTimedValue { checkNotNull(imports.open(draft.id)) }
        val pack = TestDatabase.accepted(opened.pack)
        assertTrue("The same text", text == pack.text)
        assertTrue(checked.comparison == pack.comparison)
        assertFalse(opened.isLibraryChanged)
        assertThrows("The reason for reading in parts", SQLiteBlobTooBigException::class.java) {
            db.database.openHelper.readableDatabase.query("SELECT content FROM drafts").use { it.moveToFirst() }
        }
        Log.i("PackImportTest", "5 MiB: check $checkTime, save $saveTime, open and check $openTime")
        val tooLarge = imports.check("$text ") as PackResult.Rejected
        assertEquals(IssueCode.TOO_LARGE, tooLarge.issues.single().code)
    }

    private suspend fun startRound(): String {
        val sessions = RoomSessionRepository(
            db.database, db.repository, TestDatabase.clock, { ZoneOffset.UTC }, emptyFlow(),
        ) { 7 }
        val reviews = RoomReviewRepository(db.database, TestDatabase.clock) { ZoneOffset.UTC }
        val round = (sessions.start(SessionRequest(ItemKind.FORM)) as StartResult.Started).session
        val first = OccurrenceKey(round.id, 0)
        assertTrue(sessions.reveal(first))
        assertTrue(reviews.grade(first, Answer.SelfAssessed(knewIt = false)) is GradingResult.Recorded)
        return round.id
    }

    /** The whole way of a draft, in the middle of a round with one mistake. */
    @Test
    fun draftChangesNothingButTheDraftsTable() = runBlocking {
        db.loadStarterDeck()
        startRound()
        val before = dumpWithoutDrafts()
        val counts = db.repository.summary.first()
        assertEquals(1L, db.long("SELECT COUNT(*) FROM attempts"))

        val madrid = TestDatabase.sample("madryt-demo.json")
        val checked = check(madrid)
        assertEquals("Checking stores nothing", 0L, db.long("SELECT COUNT(*) FROM drafts"))
        val draft = imports.save(checked)
        assertEquals("Weekend w Madrycie – 10 luk", draft.titlePl)
        assertEquals(1L, db.long("SELECT baseBatchId FROM drafts"))
        assertEquals(before, dumpWithoutDrafts())

        db.reopen()
        val opened = checkNotNull(imports.open(draft.id))
        val pack = TestDatabase.accepted(opened.pack)
        assertEquals(madrid, pack.text)
        assertEquals(checked.comparison, pack.comparison)
        assertFalse(opened.isLibraryChanged)
        assertEquals(counts, db.repository.summary.first())

        imports.reject(draft.id)
        imports.reject(draft.id)
        db.reopen()
        assertEquals(emptyList<Any>(), imports.drafts.first())
        assertNull(imports.open(draft.id))
        assertEquals("Rejected, not erased", 1L, db.long("SELECT COUNT(*) FROM drafts WHERE rejectedAt IS NOT NULL"))
        assertEquals(before, dumpWithoutDrafts())
        assertNotEquals("A rejected pack can come again", draft.id, imports.save(checked).id)
    }

    @Test
    fun oldDraftIsComparedWithTheLibraryOfToday() = runBlocking {
        db.loadStarterDeck()
        val draft = imports.save(check(TestDatabase.sample("madryt-demo.json")))
        db.import(MIXED_PACK)
        db.reopen()
        val opened = checkNotNull(imports.open(draft.id))
        assertTrue(opened.isLibraryChanged)
        val comparison = TestDatabase.accepted(opened.pack).comparison
        // Of the three new verbs, "ir" and "levantarse" are in the library by now.
        assertEquals(1, comparison.counts(RecordType.VERB).added)
        assertEquals(2L, comparison.baseBatchId)
        assertEquals("Opening only reads", 1L, db.long("SELECT baseBatchId FROM drafts"))
    }

    @Test
    fun draftWhoseFormIsGoneIsRefusedButKept() = runBlocking {
        db.import(TestDatabase.sample("madryt-demo.json"))
        val valencia = check(TestDatabase.sample("walencja-01.json"))
        assertEquals(RecordCounts(added = 8), valencia.comparison.counts(RecordType.EXERCISE))
        val draft = imports.save(valencia)
        db.execute("UPDATE forms SET active = 0 WHERE verbId = 'ir'")
        db.reopen()
        val refused = checkNotNull(imports.open(draft.id)).pack as PackResult.Rejected
        assertEquals(setOf(IssueCode.MISSING_REFERENCE), refused.issues.map { it.code }.toSet())
        assertEquals(listOf(draft), imports.drafts.first())
    }

    @Test
    fun packOfExamplesNeedsItsFormsAndNothingElse() = runBlocking {
        val refused = imports.check(EXAMPLES_PACK) as PackResult.Rejected
        assertEquals(setOf(IssueCode.MISSING_REFERENCE), refused.issues.map { it.code }.toSet())
        db.loadStarterDeck()
        val before = dumpWithoutDrafts()
        val draft = imports.save(check(EXAMPLES_PACK))
        db.reopen()
        val comparison = TestDatabase.accepted(checkNotNull(imports.open(draft.id)).pack).comparison
        assertEquals(RecordCounts(added = 3), comparison.counts(RecordType.EXAMPLE))
        assertEquals(0, comparison.conflicts.size)
        for (type in RecordType.entries - RecordType.EXAMPLE) assertEquals(type.name, 0, comparison.records(type).size)
        assertEquals(before, dumpWithoutDrafts())
    }

    @Test
    fun wrongPackLeavesNoTrace() = runBlocking {
        db.loadStarterDeck()
        val before = db.dump()
        val madrid = TestDatabase.sample("madryt-demo.json")
        val wrong = mapOf(
            madrid.replaceFirst("\"pl\": \"mieć\"", "\"pl\": \"mieć\", \"pl\": \"mieć\"") to IssueCode.DUPLICATE_FIELD,
            madrid.replaceFirst("[\"ir.impf.2sg\"]", "[\"ir.impf.3sg\"]") to IssueCode.MISSING_REFERENCE,
            "https://example.com/paczka.json" to IssueCode.INVALID_JSON,
        )
        for ((text, code) in wrong) {
            assertEquals(code, (imports.check(text) as PackResult.Rejected).issues.single().code)
        }
        assertEquals(before, db.dump())
    }

    @Test
    fun fullDiskKeepsTheOldStateAndAllowsAnotherTry() = runBlocking {
        db.loadStarterDeck()
        val checked = check(largePack(200_000))
        val before = db.dump()
        db.limitSize(extraPages = 5)
        try {
            imports.save(checked)
            fail("Saved without any space")
        } catch (_: SQLiteException) {
            // Not always a "full" one: SQLite may have ended the transaction before Android tries to.
            assertEquals(before, db.dump())
        }
        db.limitSize(extraPages = 10_000)
        val draft = imports.save(checked)
        db.reopen()
        assertEquals(listOf(draft), imports.drafts.first())
    }
}
