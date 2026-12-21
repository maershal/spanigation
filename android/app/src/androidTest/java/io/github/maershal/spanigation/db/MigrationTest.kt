package io.github.maershal.spanigation.db

import android.database.sqlite.SQLiteDatabase
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.maershal.spanigation.data.db.AttemptResult
import io.github.maershal.spanigation.data.db.ReviewStateEntity
import io.github.maershal.spanigation.data.db.SessionKind
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.library.StarterDeckState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The committed schema of every version must lead to the current one without losing rows, and a file of a newer
 * version must be refused instead of being erased.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule
    val db = TestDatabase()

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), SpanigationDatabase::class.java)

    @Test
    fun everyCommittedVersionOpensWithItsRows() {
        for (version in 1..SpanigationDatabase.VERSION) {
            val name = "migration-$version.db"
            db.context.deleteDatabase(name)
            helper.createDatabase(name, version).use {
                it.execSQL(
                    """
                    INSERT INTO import_batches(id, packId, titlePl, source, origin, trust, createdAt)
                    VALUES (1, 'old', 'Stara', 'test', 'IMPORT', 'APPROVED', 0)
                    """,
                )
                it.execSQL(
                    """
                    INSERT INTO verbs(id, lemma, searchKey, pl, revision, active, batchId)
                    VALUES ('oir', 'oír', 'oir', 'słyszeć', 1, 1, 1)
                    """,
                )
            }
            helper.runMigrationsAndValidate(name, SpanigationDatabase.VERSION, true, *SpanigationDatabase.MIGRATIONS)
                .close()

            val opened = SpanigationDatabase.open(db.context, name)
            try {
                assertEquals("oír", runBlocking { opened.libraryDao().verbsById(listOf("oir")) }.single().lemma)
            } finally {
                opened.close()
                db.context.deleteDatabase(name)
            }
        }
    }

    /** Version 1 knew only one unfolded form. Grades, due days, help and the typed text must stay as they were. */
    @Test
    fun openBookOfVersion1KeepsItsFormAndEverythingElse() {
        val name = "migration-book.db"
        db.context.deleteDatabase(name)
        helper.createDatabase(name, 1).use {
            it.execSQL(
                """
                INSERT INTO sessions(id, kind, openKind, correctionsOnly, filters, seed, plannerVersion, answerMethod,
                    currentPosition, startedAt, endedAt)
                VALUES ('s', 'PRACTICE', 'PRACTICE', 0, '{}', 7, 1, 'TYPED', 1, 5, NULL)
                """,
            )
            for ((position, rest) in listOf(
                "'DONE', 'TYPED', 0, 'comí', 4, 3, NULL",
                "'QUESTION', 'TYPED', 1, 'cosegu', 2, 9, 'conseguir.pret.1sg'",
                "'QUESTION', 'TYPED', 0, '', 0, 0, NULL",
            ).withIndex()) {
                it.execSQL(
                    """
                    INSERT INTO session_occurrences(sessionId, position, kind, itemId, substituteFor, contentRevision,
                        answerSnapshot, pronoun, phase, answerMethod, helped, draftText, draftCursor, draftVersion,
                        bookFormId)
                    VALUES ('s', $position, 'FORM', 'item.$position', NULL, 1, '["x"]', 'yo', $rest)
                    """,
                )
            }
            it.execSQL(
                """
                INSERT INTO attempts(seq, sessionId, position, kind, itemId, result, helped, answerMethod, gradedAt,
                    zoneId, localDay, gradingVersion, scheduleVersion)
                VALUES (4, 's', 0, 'FORM', 'item.0', 'CORRECT', 0, 'TYPED', 6, 'UTC', 20000, 1, 1)
                """,
            )
            it.execSQL("INSERT INTO review_states(kind, itemId, step, dueDay, lastSeq) VALUES ('FORM', 'item.0', 2, 20003, 4)")
        }

        val opened = SpanigationDatabase.open(db.context, name)
        try {
            runBlocking {
                val dao = opened.learningDao()
                val rows = dao.occurrences("s")
                assertEquals(listOf(null, """["conseguir.pret.1sg"]""", null), rows.map { it.openBookForms })
                assertEquals(listOf(false, true, false), rows.map { it.helped })
                assertEquals(listOf("comí", "cosegu", ""), rows.map { it.draftText })
                assertEquals(listOf(4, 2, 0), rows.map { it.draftCursor })
                assertEquals(listOf(3L, 9L, 0L), rows.map { it.draftVersion })
                assertEquals(listOf("item.0", "item.1", "item.2"), rows.map { it.itemId })
                assertEquals(1, dao.openSession(SessionKind.PRACTICE)?.currentPosition)
                assertEquals(AttemptResult.CORRECT, dao.attempt("s", 0)?.result)
                assertEquals(ReviewStateEntity(ItemKind.FORM, "item.0", 2, 20003, 4), dao.state(ItemKind.FORM, "item.0"))
            }
        } finally {
            opened.close()
            db.context.deleteDatabase(name)
        }
    }

    @Test
    fun newerVersionIsRefusedAndKept() {
        runBlocking { db.loadStarterDeck() }
        setFileVersion(SpanigationDatabase.VERSION + 1)

        assertThrows(IllegalStateException::class.java) {
            runBlocking { db.repository.summary.first() }
        }
        assertEquals(StarterDeckState.Failed(), runBlocking { db.loader().load(ContentTrust.EXAMPLE) })

        setFileVersion(SpanigationDatabase.VERSION)
        assertEquals(12, runBlocking { db.repository.summary.first() }.verbs)
    }

    /** Edits the closed file directly, then opens it again through Room. */
    private fun setFileVersion(version: Int) {
        db.database.close()
        SQLiteDatabase.openDatabase(
            db.context.getDatabasePath(TestDatabase.FILE_NAME).path, null, SQLiteDatabase.OPEN_READWRITE,
        ).use { it.version = version }
        db.reopen()
    }
}
