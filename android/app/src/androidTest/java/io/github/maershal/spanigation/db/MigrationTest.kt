package io.github.maershal.spanigation.db

import android.database.sqlite.SQLiteDatabase
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.maershal.spanigation.data.db.SpanigationDatabase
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
 * Version 1 has no predecessor, so there is no real migration to run yet. These tests guard the starting
 * point: the committed schema of every version must lead to the current one without losing rows, and a file
 * of a newer version must be refused instead of being erased.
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
