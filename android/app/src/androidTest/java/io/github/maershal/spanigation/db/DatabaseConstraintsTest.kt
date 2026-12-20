package io.github.maershal.spanigation.db

import android.database.sqlite.SQLiteConstraintException
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Rules that must hold even if a future query or screen has a bug. Uses plain SQL on purpose. */
@RunWith(AndroidJUnit4::class)
class DatabaseConstraintsTest {
    @get:Rule
    val db = TestDatabase()

    @Before
    fun addContentAndOneGrade() {
        runBlocking { db.import(MIXED_PACK) }
        insertSession("s1", "PRACTICE", openKind = "'PRACTICE'")
        insertOccurrence("s1", 0, "ser.pret.1sg")
        insertOccurrence("s1", 1, "ir.pret.1sg")
        insertAttempt("s1", 0, "ser.pret.1sg")
        db.execute("INSERT INTO review_states(kind, itemId, step, dueDay, lastSeq) VALUES ('FORM', 'ser.pret.1sg', 1, 20808, 1)")
    }

    @Test
    fun recordsCannotPointAtMissingOnes() {
        refused("FOREIGN KEY", "INSERT INTO forms VALUES ('x.pret.1sg', 'x', 'ind.pret', '1sg', 1, 1, 1)")
        refused("FOREIGN KEY", "INSERT INTO forms VALUES ('ser.nope.1sg', 'ser', 'nope', '1sg', 1, 1, 1)")
        refused("FOREIGN KEY", "INSERT INTO answers VALUES ('ser.pres.1sg', 0, 'soy', 'soy', 'soy')")
        refused("FOREIGN KEY", "INSERT INTO exercise_forms VALUES ('mixed-01.01', 2, 'ir.pres.1sg')")
        refused("FOREIGN KEY", "INSERT INTO build_blocks VALUES ('ser.pret.1sg', 'fui', 0, 'add', 'fui', NULL)")
        assertThrows(SQLiteConstraintException::class.java) { insertAttempt("s1", 9, "ser.pret.1sg") }
    }

    @Test
    fun duplicatesAreRefused() {
        // A different ID for the same cell of the conjugation table.
        refused("UNIQUE", "INSERT INTO forms VALUES ('other-id', 'ser', 'ind.pret', '1sg', 1, 1, 1)")
        refused("UNIQUE", "INSERT INTO answers VALUES ('ser.subj.impf.1sg', 2, 'FUERA', 'fuera', 'fuera')")
        refused("UNIQUE", "INSERT INTO answers VALUES ('ser.subj.impf.1sg', 1, 'x', 'x', 'x')")
        refused("UNIQUE", "INSERT INTO exercise_forms VALUES ('mixed-01.01', 2, 'ir.pret.1sg')")
        refused("UNIQUE", "INSERT INTO verbs SELECT * FROM verbs WHERE id = 'ser'")
    }

    @Test
    fun oneOccurrenceHasOneGrade() {
        val error = assertThrows(SQLiteConstraintException::class.java) { insertAttempt("s1", 0, "ser.pret.1sg") }
        assertTrue(error.message.orEmpty().contains("UNIQUE"))
        insertAttempt("s1", 1, "ir.pret.1sg")
        assertEquals(2, db.long("SELECT COUNT(*) FROM attempts"))
        assertTrue(db.long("SELECT MAX(seq) FROM attempts") > db.long("SELECT MIN(seq) FROM attempts"))
    }

    @Test
    fun onlyOneOpenSessionOfEachKind() {
        assertThrows(SQLiteConstraintException::class.java) { insertSession("s2", "PRACTICE", openKind = "'PRACTICE'") }
        insertSession("q1", "QUIZ", openKind = "'QUIZ'")
        insertSession("s3", "PRACTICE", openKind = "NULL")
        insertSession("s4", "PRACTICE", openKind = "NULL")
        assertEquals(4, db.long("SELECT COUNT(*) FROM sessions"))
    }

    @Test
    fun resultsAreNeverDeletedByCascade() {
        refused("FOREIGN KEY", "DELETE FROM sessions WHERE id = 's1'")
        refused("FOREIGN KEY", "DELETE FROM session_occurrences WHERE position = 0")
        refused("FOREIGN KEY", "DELETE FROM verbs WHERE id = 'ser'")
        assertEquals(
            "No foreign key may cascade",
            0,
            db.long(
                """
                SELECT COUNT(*) FROM sqlite_master m JOIN pragma_foreign_key_list(m.name) f
                WHERE m.type = 'table' AND (f.on_delete <> 'NO ACTION' OR f.on_update <> 'NO ACTION')
                """,
            ),
        )

        // Even physically removing a form, which the app never does, leaves the results alone.
        db.execute("DELETE FROM answers WHERE formId = 'ser.pret.1sg'")
        db.execute("DELETE FROM forms WHERE id = 'ser.pret.1sg'")
        assertEquals(1, db.long("SELECT COUNT(*) FROM attempts WHERE itemId = 'ser.pret.1sg'"))
        assertEquals(1, db.long("SELECT COUNT(*) FROM review_states WHERE itemId = 'ser.pret.1sg'"))
    }

    private fun refused(reason: String, sql: String) {
        val error = assertThrows(sql, SQLiteConstraintException::class.java) { db.execute(sql) }
        assertTrue("$sql: ${error.message}", error.message.orEmpty().contains(reason))
    }

    private fun insertSession(id: String, kind: String, openKind: String) = db.execute(
        """
        INSERT INTO sessions(id, kind, openKind, correctionsOnly, filters, seed, plannerVersion, answerMethod,
            currentPosition, startedAt, endedAt)
        VALUES ('$id', '$kind', $openKind, 0, '{}', 7, 1, 'IN_MIND', 0, 0, NULL)
        """,
    )

    private fun insertOccurrence(session: String, position: Int, itemId: String) = db.execute(
        """
        INSERT INTO session_occurrences(sessionId, position, kind, itemId, contentRevision, answerSnapshot, phase,
            answerMethod, helped, draftText, draftCursor, draftVersion)
        VALUES ('$session', $position, 'FORM', '$itemId', 1, '["fui"]', 'QUESTION', 'IN_MIND', 0, '', 0, 0)
        """,
    )

    private fun insertAttempt(session: String, position: Int, itemId: String) = db.execute(
        """
        INSERT INTO attempts(sessionId, position, kind, itemId, result, helped, answerMethod, gradedAt, zoneId,
            localDay, gradingVersion, scheduleVersion)
        VALUES ('$session', $position, 'FORM', '$itemId', 'CORRECT', 0, 'IN_MIND', 0, 'Europe/Warsaw', 20807, 1, 1)
        """,
    )
}
