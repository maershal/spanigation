package io.github.maershal.spanigation.db

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.maershal.spanigation.data.content.JsonContentPackReader
import io.github.maershal.spanigation.data.db.AttemptResult
import io.github.maershal.spanigation.data.db.CourseProgressEntity
import io.github.maershal.spanigation.data.db.GrammarReviewEntity
import io.github.maershal.spanigation.data.db.GrammarTrackedGuideEntity
import io.github.maershal.spanigation.data.db.PendingRestoreEntity
import io.github.maershal.spanigation.data.db.ReviewStateEntity
import io.github.maershal.spanigation.data.db.SessionKind
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.data.learning.FilterSnapshot
import io.github.maershal.spanigation.data.learning.RoomProgressRepository
import io.github.maershal.spanigation.data.learning.RoomReviewRepository
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.data.learning.rebuildOldStates
import io.github.maershal.spanigation.data.library.RoomLibraryRepository
import io.github.maershal.spanigation.data.library.RoomPackImport
import io.github.maershal.spanigation.data.library.RoomSavedSetsRepository
import io.github.maershal.spanigation.domain.learning.Draft
import io.github.maershal.spanigation.domain.learning.ItemKey
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.ReviewState
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.library.ApprovalResult
import io.github.maershal.spanigation.domain.library.PracticeExclusions
import io.github.maershal.spanigation.domain.library.PracticeTarget
import io.github.maershal.spanigation.domain.library.StarterDeckState
import java.time.LocalDate
import java.time.ZoneOffset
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

    /** An old file with a grade, a due day and an open round, whose question has a typed text and an open book. */
    @Test
    fun exclusionsStartEmptyAndDoNotTouchOldLearning() {
        for (version in 1..2) {
            val name = "migration-exclusions-$version.db"
            db.context.deleteDatabase(name)
            helper.createDatabase(name, version).use { fillWithRounds(it, version) }
            val opened = SpanigationDatabase.open(db.context, name)
            try {
                runBlocking { checkExclusions(opened) }
            } finally {
                opened.close()
                db.context.deleteDatabase(name)
            }
        }
    }

    private suspend fun checkExclusions(opened: SpanigationDatabase) {
        val library = RoomLibraryRepository(opened)
        val sessions = RoomSessionRepository(opened, library, TestDatabase.clock, { ZoneOffset.UTC }) { 1 }
        val reviews = RoomReviewRepository(opened, TestDatabase.clock) { ZoneOffset.UTC }
        val due = LocalDate.parse("2026-12-23")
        suspend fun forms() = library.formCandidates().map { it.formId }
        suspend fun nextDueDay() = sessions.overview(ItemKind.FORM).first().nextDueDay

        assertEquals(PracticeExclusions(), library.practiceExclusions())
        val round = checkNotNull(sessions.resume(ItemKind.FORM))
        val question = checkNotNull(round.current)
        assertEquals(Draft("hic", 2, 5), question.draft)
        assertEquals(setOf("hacer.pret.1sg"), question.openBookForms)
        assertEquals(true, question.helped)
        val all = forms()
        assertEquals(6, all.size)
        assertEquals(due, nextDueDay())

        library.setInPractice(PracticeTarget.FORM, "hacer.pret.2sg", false)
        assertEquals(all - "hacer.pret.2sg", forms())
        assertEquals(null, nextDueDay())
        library.setInPractice(PracticeTarget.VERB, "hacer", false)
        assertEquals(emptyList<String>(), forms())
        assertEquals("The open round is as it was", round, sessions.resume(ItemKind.FORM))
        library.setInPractice(PracticeTarget.VERB, "hacer", true)
        assertEquals("5 of 6", all - "hacer.pret.2sg", forms())
        library.setInPractice(PracticeTarget.FORM, "hacer.pret.2sg", true)

        assertEquals(all, forms())
        assertEquals(due, nextDueDay())
        assertEquals(ReviewState(2, due, 4), reviews.state(ItemKey(ItemKind.FORM, "hacer.pret.2sg")))
        assertEquals(AttemptResult.CORRECT, opened.learningDao().attempt("old", 0)?.result)
        assertEquals(round, sessions.resume(ItemKind.FORM))
    }

    /** From version 4 a question may be graded again once its grade has been taken back, but never twice at once. */
    @Test
    fun gradesOfVersion3StayAndMayBeTakenBack() {
        val name = "migration-undo.db"
        db.context.deleteDatabase(name)
        val columns = "seq, sessionId, position, kind, itemId, result, helped, answerMethod, gradedAt, zoneId, localDay, " +
            "gradingVersion, scheduleVersion, previousStep, previousDueDay, previousSeq, voidedAt"
        fun SupportSQLiteDatabase.grade(seq: Int, voidedAt: Int? = null) = execSQL(
            "INSERT INTO attempts($columns) VALUES ($seq, 'old', 0, 'FORM', 'hacer.pret.2sg', 'WRONG', 0, 'TYPED', 6, 'UTC', " +
                "20000, 1, 1, NULL, NULL, NULL, $voidedAt)",
        )
        fun SupportSQLiteDatabase.grades() = query("SELECT $columns FROM attempts ORDER BY seq").use { rows ->
            buildList { while (rows.moveToNext()) add(List(rows.columnCount) { rows.getString(it) }) }
        }
        val before = helper.createDatabase(name, 3).use {
            fillWithRounds(it, 3)
            it.execSQL("UPDATE attempts SET voidedAt = 9 WHERE seq = 4")
            assertThrows("Version 3 kept the place of a voided grade", SQLiteConstraintException::class.java) { it.grade(5) }
            it.execSQL("UPDATE attempts SET voidedAt = NULL WHERE seq = 4")
            it.grades()
        }

        helper.runMigrationsAndValidate(name, 4, true, *SpanigationDatabase.MIGRATIONS).use {
            assertEquals(before, it.grades())
            assertThrows("Two valid grades", SQLiteConstraintException::class.java) { it.grade(5) }
            it.execSQL("UPDATE attempts SET voidedAt = 9 WHERE seq = 4")
            it.grade(5)
            it.grade(6, voidedAt = 9)
            assertThrows("Two valid grades", SQLiteConstraintException::class.java) { it.grade(7) }
            assertEquals(3, it.grades().size)
        }
        val opened = SpanigationDatabase.open(db.context, name)
        try {
            assertEquals("The valid one", 5L, runBlocking { opened.learningDao().attempt("old", 0) }?.seq)
        } finally {
            opened.close()
            db.context.deleteDatabase(name)
        }
    }

    /** Room itself would create an index that also counts voided grades. */
    @Test
    fun newFileHasTheSameIndexAsAMigratedOne() {
        fun index(database: SpanigationDatabase) = database.openHelper.readableDatabase
            .query("SELECT sql FROM sqlite_master WHERE name = 'index_attempts_sessionId_position'")
            .use { it.moveToFirst(); it.getString(0).replace(Regex("\\s+"), " ").trim() }
        val name = "migration-index.db"
        db.context.deleteDatabase(name)
        helper.createDatabase(name, 3).close()
        val migrated = SpanigationDatabase.open(db.context, name)
        try {
            assertEquals(index(migrated), index(db.database))
            assertEquals(true, index(db.database).endsWith("WHERE `voidedAt` IS NULL"))
        } finally {
            migrated.close()
            db.context.deleteDatabase(name)
        }
    }

    /** Older grades keep everything and stay without the typed form, and a second valid grade is still impossible. */
    @Test
    fun gradesOfVersion6HaveNoTypedForm() {
        val name = "migration-confusions.db"
        db.context.deleteDatabase(name)
        val columns = "seq, sessionId, position, kind, itemId, result, helped, answerMethod, gradedAt, zoneId, localDay, " +
            "gradingVersion, scheduleVersion, previousStep, previousDueDay, previousSeq, voidedAt"
        fun SupportSQLiteDatabase.grades() = query("SELECT $columns FROM attempts ORDER BY seq").use { rows ->
            buildList { while (rows.moveToNext()) add(List(rows.columnCount) { rows.getString(it) }) }
        }
        val before = helper.createDatabase(name, 6).use {
            fillWithRounds(it, 6)
            // The helper creates the full index of the schema file, while the app has had the partial one since version 4.
            it.execSQL("DROP INDEX index_attempts_sessionId_position")
            it.execSQL("CREATE UNIQUE INDEX index_attempts_sessionId_position ON attempts (sessionId, position) WHERE voidedAt IS NULL")
            it.execSQL("UPDATE attempts SET result = 'OTHER_FORM'")
            it.grades()
        }
        helper.runMigrationsAndValidate(name, 7, true, *SpanigationDatabase.MIGRATIONS).use {
            assertEquals(before, it.grades())
            val copy = "INSERT INTO attempts($columns) SELECT ${columns.replace("seq,", "9,")} FROM attempts"
            assertThrows(SQLiteConstraintException::class.java) { it.execSQL(copy) }
        }
        val opened = SpanigationDatabase.open(db.context, name)
        try {
            runBlocking {
                assertEquals(null, opened.learningDao().attempt("old", 0)?.matchedFormIds)
                val history = RoomProgressRepository(opened, TestDatabase.clock, { ZoneOffset.UTC }).confusions.first()
                assertEquals("hacer.pret.2sg" to null, history.mistakes.single().let { it.expected.formId to it.typed })
                assertEquals(listOf("hiciste"), history.forms.getValue("hacer.pret.2sg").answers)
            }
        } finally {
            opened.close()
            db.context.deleteDatabase(name)
        }
    }

    /** Version 6 only adds a table, which can be filled at once. */
    @Test
    fun examplesJoinTheRowsOfVersion5() {
        val name = "migration-examples.db"
        db.context.deleteDatabase(name)
        fun SupportSQLiteDatabase.rows() = listOf(
            "import_batches", "categories", "verbs", "forms", "answers", "sessions", "session_occurrences", "attempts",
            "review_states",
        ).associateWith { table ->
            query("SELECT * FROM $table ORDER BY rowid").use { rows ->
                buildList { while (rows.moveToNext()) add(List(rows.columnCount) { rows.getString(it) }) }
            }
        }
        val before = helper.createDatabase(name, 5).use {
            fillWithRounds(it, 5)
            it.rows()
        }
        assertEquals(emptyList<String>(), before.filterValues { it.isEmpty() }.keys.toList())
        helper.runMigrationsAndValidate(name, 6, true, *SpanigationDatabase.MIGRATIONS).use { assertEquals(before, it.rows()) }

        val opened = SpanigationDatabase.open(db.context, name)
        try {
            runBlocking {
                val library = RoomLibraryRepository(opened)
                assertEquals(0, library.summary.first().examples)
                val imports = RoomPackImport(opened, library, JsonContentPackReader(), TestDatabase.clock)
                val checked = TestDatabase.accepted(
                    imports.check(
                        """{"schemaVersion": 1, "packId": "ex-01", "titlePl": "P", "locale": "es-ES", "source": "test",
                            "verbs": [], "forms": [], "exercises": [],
                            "examples": [{"id": "ex-01.1", "verbId": "hacer", "formId": "hacer.pret.1sg", "answer": "hice",
                              "es": "Hice la cena.", "pl": "Zrobiłem kolację.", "targetStart": 0, "targetEnd": 4}]}""",
                    ),
                )
                assertEquals(ApprovalResult.Approved(added = 1, changed = 0), imports.approve(imports.save(checked).id, checked, emptyMap()))
                assertEquals(listOf("Hice la cena."), library.examplesForForm("hacer.pret.1sg").map { it.es })
            }
        } finally {
            opened.close()
            db.context.deleteDatabase(name)
        }
    }

    /** Version 8 only adds the table of unfinished restores, which no old file can have. */
    @Test
    fun nothingWaitsToBeRestoredAfterVersion7() {
        val name = "migration-restore.db"
        db.context.deleteDatabase(name)
        fun SupportSQLiteDatabase.rows() = listOf(
            "import_batches", "categories", "verbs", "forms", "answers", "sessions", "session_occurrences", "attempts",
            "review_states", "favorites", "practice_exclusions",
        ).associateWith { table ->
            query("SELECT * FROM $table ORDER BY rowid").use { rows ->
                buildList { while (rows.moveToNext()) add(List(rows.columnCount) { rows.getString(it) }) }
            }
        }
        val before = helper.createDatabase(name, 7).use {
            fillWithRounds(it, 7)
            it.execSQL("INSERT INTO favorites(verbId, addedAt) VALUES ('hacer', 5)")
            it.execSQL("INSERT INTO practice_exclusions(kind, itemId) VALUES ('FORM', 'hacer.pret.1sg')")
            it.execSQL("UPDATE attempts SET matchedFormIds = '[\"hacer.pret.1sg\"]'")
            it.rows()
        }
        assertEquals(emptyList<String>(), before.filterValues { it.isEmpty() }.keys.toList())
        helper.runMigrationsAndValidate(name, 8, true, *SpanigationDatabase.MIGRATIONS).use { assertEquals(before, it.rows()) }

        val opened = SpanigationDatabase.open(db.context, name)
        try {
            runBlocking {
                assertEquals(null, opened.restoreDao().pending())
                val row = PendingRestoreEntity("current", settings = "{}", guideProgress = "{}")
                opened.restoreDao().insert(row)
                assertEquals(row, opened.restoreDao().pending())
            }
        } finally {
            opened.close()
            db.context.deleteDatabase(name)
        }
    }

    /** Version 10 only adds the path. Nothing that has been learned may change, and nothing is passed yet. */
    @Test
    fun pathStartsEmptyAndNothingElseChanges() {
        val name = "migration-course.db"
        db.context.deleteDatabase(name)
        val tables = listOf("sessions", "session_occurrences", "attempts", "review_states", "favorites", "practice_exclusions")
        fun SupportSQLiteDatabase.rows() = tables.associateWith { table ->
            query("SELECT * FROM $table ORDER BY rowid").use { rows ->
                buildList { while (rows.moveToNext()) add(List(rows.columnCount) { rows.getString(it) }) }
            }
        }
        val old = helper.createDatabase(name, 9).use {
            fillWithRounds(it, 9)
            it.execSQL("INSERT INTO favorites(verbId, addedAt) VALUES ('hacer', 5)")
            it.execSQL("INSERT INTO practice_exclusions(kind, itemId) VALUES ('FORM', 'hacer.pret.1sg')")
            it.rows()
        }
        assertEquals(emptyList<String>(), old.filterValues { it.isEmpty() }.keys.toList())
        helper.runMigrationsAndValidate(name, 10, true, *SpanigationDatabase.MIGRATIONS).use { assertEquals(old, it.rows()) }

        val opened = SpanigationDatabase.open(db.context, name)
        try {
            runBlocking {
                val row = CourseProgressEntity("L01", quizzesDone = 1, passedAt = null, bestCorrect = null, bestTotal = null, updatedAt = 5)
                assertEquals(null, opened.courseProgressDao().get("L01"))
                opened.courseProgressDao().upsert(row)
                assertEquals(row, opened.courseProgressDao().get("L01"))
            }
        } finally {
            opened.close()
            db.context.deleteDatabase(name)
        }
    }

    /** Version 11 adds the memory of every item, empty at first. The app then counts all states again from the grades. */
    @Test
    fun statesOfVersion10AreCountedAgainFromTheGrades() {
        val name = "migration-memory.db"
        db.context.deleteDatabase(name)
        val columns = mapOf(
            "sessions" to "*", "session_occurrences" to "*", "attempts" to "*",
            "review_states" to "kind, itemId, step, dueDay, lastSeq",
        )
        fun SupportSQLiteDatabase.rows() = columns.mapValues { (table, names) ->
            query("SELECT $names FROM $table ORDER BY rowid").use { rows ->
                buildList { while (rows.moveToNext()) add(List(rows.columnCount) { rows.getString(it) }) }
            }
        }
        val old = helper.createDatabase(name, 10).use {
            fillWithRounds(it, 10)
            // A mistake in a round of its own, and a hit from a placement test, which has no state.
            for ((seq, round) in listOf(5 to "PRACTICE", 6 to "PLACEMENT_TEST")) {
                it.execSQL("INSERT INTO sessions SELECT 's$seq', '$round', NULL, 0, filters, 7, 1, 'TYPED', 1, 5, 9 FROM sessions WHERE id = 'old'")
                it.execSQL(
                    """
                    INSERT INTO session_occurrences(sessionId, position, kind, itemId, contentRevision, answerSnapshot, phase,
                        answerMethod, helped, draftText, draftCursor, draftVersion)
                    VALUES ('s$seq', 0, 'FORM', 'hacer.pret.${seq - 2}pl', 1, '["x"]', 'DONE', 'TYPED', 0, '', 0, 0)
                    """,
                )
                it.execSQL(
                    """
                    INSERT INTO attempts(seq, sessionId, position, kind, itemId, result, helped, answerMethod, gradedAt, zoneId,
                        localDay, gradingVersion, scheduleVersion)
                    VALUES ($seq, 's$seq', 0, 'FORM', 'hacer.pret.${seq - 2}pl', '${if (seq == 5) "WRONG" else "CORRECT"}', 0,
                        'TYPED', 6, 'UTC', 20000, 1, 1)
                    """,
                )
            }
            it.execSQL("INSERT INTO review_states(kind, itemId, step, dueDay, lastSeq) VALUES ('FORM', 'hacer.pret.3pl', 0, 20000, 5)")
            it.rows()
        }
        helper.runMigrationsAndValidate(name, 11, true, *SpanigationDatabase.MIGRATIONS).use {
            assertEquals(old, it.rows())
            it.query("SELECT COUNT(*) FROM review_states WHERE stability IS NULL AND difficulty IS NULL AND lastDay IS NULL").use { rows ->
                rows.moveToFirst()
                assertEquals(2, rows.getInt(0))
            }
        }

        val opened = SpanigationDatabase.open(db.context, name)
        try {
            runBlocking {
                val dao = opened.learningDao()
                assertEquals(true, dao.hasOldStates())
                opened.rebuildOldStates()
                assertEquals(false, dao.hasOldStates())
                assertEquals(
                    setOf(
                        ReviewStateEntity(ItemKind.FORM, "hacer.pret.2sg", 1, 20002, 4, 2307, 2118, 20000),
                        ReviewStateEntity(ItemKind.FORM, "hacer.pret.3pl", 0, 20000, 5, 212, 6413, 20000),
                    ),
                    dao.allStates().toSet(),
                )
                val rows = opened.openHelper.writableDatabase.rows()
                assertEquals("No grade changes", old - "review_states", rows - "review_states")
            }
        } finally {
            opened.close()
            db.context.deleteDatabase(name)
        }
    }

    /** Version 9 only adds saved sets and lists of verbs. Both start empty and take rows at once. */
    @Test
    fun savedSetsStartEmptyAfterVersion8() {
        val name = "migration-sets.db"
        db.context.deleteDatabase(name)
        fun SupportSQLiteDatabase.rows() =
            listOf("verbs", "forms", "answers", "sessions", "session_occurrences", "attempts", "review_states", "favorites")
                .associateWith { table ->
                    query("SELECT * FROM $table ORDER BY rowid").use { rows ->
                        buildList { while (rows.moveToNext()) add(List(rows.columnCount) { rows.getString(it) }) }
                    }
                }
        val before = helper.createDatabase(name, 8).use {
            fillWithRounds(it, 8)
            it.execSQL("INSERT INTO favorites(verbId, addedAt) VALUES ('hacer', 5)")
            it.rows()
        }
        assertEquals(emptyList<String>(), before.filterValues { it.isEmpty() }.keys.toList())
        helper.runMigrationsAndValidate(name, 9, true, *SpanigationDatabase.MIGRATIONS).use { assertEquals(before, it.rows()) }

        val opened = SpanigationDatabase.open(db.context, name)
        try {
            runBlocking {
                val saved = RoomSavedSetsRepository(opened.savedSetsDao(), TestDatabase.clock)
                assertEquals(0 to 0, saved.sets.first().size to saved.lists.first().size)
                saved.saveList("Lista", listOf("hacer"))
                assertEquals(setOf("hacer"), saved.lists.first().single().verbIds)
            }
        } finally {
            opened.close()
            db.context.deleteDatabase(name)
        }
    }

    /** Version 12 only adds the memory of grammar, empty at first. No grade and no state of a verb may change. */
    @Test
    fun repetitionsOfGrammarStartEmptyAfterVersion11() {
        val name = "migration-grammar.db"
        db.context.deleteDatabase(name)
        val tables = listOf("verbs", "forms", "sessions", "session_occurrences", "attempts", "review_states")
        fun SupportSQLiteDatabase.rows() = tables.associateWith { table ->
            query("SELECT * FROM $table ORDER BY rowid").use { rows ->
                buildList { while (rows.moveToNext()) add(List(rows.columnCount) { rows.getString(it) }) }
            }
        }
        val old = helper.createDatabase(name, 11).use {
            fillWithRounds(it, 11)
            it.execSQL("UPDATE review_states SET stability = 2307, difficulty = 2118, lastDay = 20000")
            it.rows()
        }
        assertEquals(emptyList<String>(), old.filterValues { it.isEmpty() }.keys.toList())
        helper.runMigrationsAndValidate(name, 12, true, *SpanigationDatabase.MIGRATIONS).use { assertEquals(old, it.rows()) }

        val opened = SpanigationDatabase.open(db.context, name)
        try {
            runBlocking {
                val dao = opened.grammarReviewDao()
                assertEquals(emptyList<Any>(), dao.reviews().first() + dao.trackedGuides().first())
                val row = GrammarReviewEntity("mm-01", "muy-czy-mucho", 1, 20002, 2307, 2118, 20000, answers = 1, hits = 1)
                dao.put(row)
                dao.put(row.copy(answers = 2))
                assertEquals(listOf(row.copy(answers = 2)), dao.reviews().first())
                dao.track(GrammarTrackedGuideEntity("muy-czy-mucho", 5))
                assertEquals(listOf("muy-czy-mucho"), dao.trackedGuides().first())
            }
            assertEquals(old, opened.openHelper.writableDatabase.rows())
        } finally {
            opened.close()
            db.context.deleteDatabase(name)
        }
    }

    private fun fillWithRounds(old: SupportSQLiteDatabase, version: Int) {
        old.execSQL(
            """
            INSERT INTO import_batches(id, packId, titlePl, source, origin, trust, createdAt)
            VALUES (1, 'old', 'Stara', 'test', 'IMPORT', 'APPROVED', 0)
            """,
        )
        old.execSQL(
            """
            INSERT INTO categories(code, nameEs, groupName, position, usesHaber)
            VALUES ('ind.pret', 'Pretérito indefinido', 'INDICATIVE', 0, 0)
            """,
        )
        old.execSQL(
            """
            INSERT INTO verbs(id, lemma, searchKey, pl, revision, active, batchId)
            VALUES ('hacer', 'hacer', 'hacer', 'robić', 1, 1, 1)
            """,
        )
        val answers = mapOf(
            "1sg" to "hice", "2sg" to "hiciste", "3sg" to "hizo",
            "1pl" to "hicimos", "2pl" to "hicisteis", "3pl" to "hicieron",
        )
        for ((person, answer) in answers) {
            val id = "hacer.pret.$person"
            old.execSQL(
                """
                INSERT INTO forms(id, verbId, category, person, revision, active, batchId)
                VALUES ('$id', 'hacer', 'ind.pret', '$person', 1, 1, 1)
                """,
            )
            old.execSQL(
                "INSERT INTO answers(formId, position, text, answerKey, searchKey) VALUES ('$id', 0, '$answer', '$answer', '$answer')",
            )
        }
        val (bookColumn, book) =
            if (version == 1) "bookFormId" to "hacer.pret.1sg" else "openBookForms" to """["hacer.pret.1sg"]"""
        val filters = FilterSnapshot.encode(SessionFilter())
        for ((session, openKind, endedAt) in listOf(Triple("old", "NULL", "9"), Triple("open", "'PRACTICE'", "NULL"))) {
            old.execSQL(
                """
                INSERT INTO sessions(id, kind, openKind, correctionsOnly, filters, seed, plannerVersion, answerMethod,
                    currentPosition, startedAt, endedAt)
                VALUES ('$session', 'PRACTICE', $openKind, 0, '$filters', 7, 1, 'TYPED', 0, 5, $endedAt)
                """,
            )
        }
        for (values in listOf(
            "'old', 'hacer.pret.2sg', '[\"hiciste\"]', 'tú', 'DONE', 0, '', 0, 3, NULL",
            "'open', 'hacer.pret.1sg', '[\"hice\"]', 'yo', 'QUESTION', 1, 'hic', 2, 5, '$book'",
        )) {
            old.execSQL(
                """
                INSERT INTO session_occurrences(position, kind, contentRevision, answerMethod, sessionId, itemId,
                    answerSnapshot, pronoun, phase, helped, draftText, draftCursor, draftVersion, $bookColumn)
                VALUES (0, 'FORM', 1, 'TYPED', $values)
                """,
            )
        }
        old.execSQL(
            """
            INSERT INTO attempts(seq, sessionId, position, kind, itemId, result, helped, answerMethod, gradedAt,
                zoneId, localDay, gradingVersion, scheduleVersion)
            VALUES (4, 'old', 0, 'FORM', 'hacer.pret.2sg', 'CORRECT', 0, 'TYPED', 6, 'UTC', 20000, 1, 1)
            """,
        )
        old.execSQL(
            """
            INSERT INTO review_states(kind, itemId, step, dueDay, lastSeq)
            VALUES ('FORM', 'hacer.pret.2sg', 2, ${LocalDate.parse("2026-12-23").toEpochDay()}, 4)
            """,
        )
    }

    /** Switches of practice, grades and the open round of version 4 stay, and no verb has a star yet. */
    @Test
    fun favouritesStartEmptyAndDoNotTouchVersion4() {
        val name = "migration-favourites.db"
        db.context.deleteDatabase(name)
        helper.createDatabase(name, 4).use {
            fillWithRounds(it, 4)
            it.execSQL("INSERT INTO practice_exclusions(kind, itemId) VALUES ('VERB', 'hacer'), ('FORM', 'hacer.pret.1sg')")
        }
        helper.runMigrationsAndValidate(name, 5, true, *SpanigationDatabase.MIGRATIONS).close()
        val opened = SpanigationDatabase.open(db.context, name)
        try {
            runBlocking {
                val library = RoomLibraryRepository(opened, TestDatabase.clock)
                assertEquals(emptySet<String>(), library.favorites())
                assertEquals(PracticeExclusions(setOf("hacer"), setOf("hacer.pret.1sg")), library.practiceExclusions())
                assertEquals(AttemptResult.CORRECT, opened.learningDao().attempt("old", 0)?.result)
                val sessions = RoomSessionRepository(opened, library, TestDatabase.clock, { ZoneOffset.UTC }) { 1 }
                val round = checkNotNull(sessions.resume(ItemKind.FORM))
                library.setFavorite("hacer", true)
                assertEquals(setOf("hacer"), library.favorites())
                assertEquals(round, sessions.resume(ItemKind.FORM))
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
        assertEquals(StarterDeckState.Failed(), runBlocking { db.loader().load() })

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
