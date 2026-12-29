package io.github.maershal.spanigation.db

import android.database.Cursor
import android.os.CancellationSignal
import androidx.core.net.toUri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.byteArrayPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.data.backup.AndroidBackupDocuments
import io.github.maershal.spanigation.data.backup.BackupDocuments
import io.github.maershal.spanigation.data.backup.BackupReader
import io.github.maershal.spanigation.data.backup.BackupReading
import io.github.maershal.spanigation.data.backup.BackupRecord
import io.github.maershal.spanigation.data.backup.RoomPersonalBackup
import io.github.maershal.spanigation.data.db.DraftEntity
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.data.grammar.DataStoreGuideProgressRepository
import io.github.maershal.spanigation.data.settings.DataStoreSettingsRepository
import io.github.maershal.spanigation.domain.AppInfo
import io.github.maershal.spanigation.domain.backup.BackupHeader
import io.github.maershal.spanigation.domain.backup.BackupResult
import io.github.maershal.spanigation.domain.backup.StoredPreference.StringSetValue
import io.github.maershal.spanigation.domain.learning.Answer
import io.github.maershal.spanigation.domain.learning.Draft
import io.github.maershal.spanigation.domain.learning.DraftKeeper
import io.github.maershal.spanigation.domain.learning.GradingResult
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.OccurrenceKey
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Private copies of a real database and of real files of preferences. Only the picked document is a fake. */
@RunWith(AndroidJUnit4::class)
class BackupTest {
    @get:Rule
    val db = TestDatabase()

    private val home = File(db.context.cacheDir, "test-backup")
    private val folder = File(home, "backup")
    private val pending = File(folder, "export-pending.jsonl")
    private val job = Job()
    private val scope = CoroutineScope(Dispatchers.IO + job)
    private lateinit var settingsStore: DataStore<Preferences>
    private lateinit var guideStore: DataStore<Preferences>
    private val documents = MemoryDocuments()
    private var partialFiles = 0

    private val sample = SampleData(db)
    private val sessions get() = sample.sessions
    private val reviews get() = sample.reviews

    @Before
    fun openStores() {
        home.deleteRecursively()
        home.mkdirs()
        settingsStore = DataStoreSettingsRepository.createStore(scope) { File(home, "settings.preferences_pb") }
        guideStore = DataStoreSettingsRepository.createStore(scope) { File(home, "guides.preferences_pb") }
    }

    @After
    fun closeStores() {
        runBlocking { job.cancelAndJoin() }
        home.deleteRecursively()
    }

    private fun backup(
        drafts: List<DraftKeeper> = emptyList(),
        documents: BackupDocuments = this.documents,
    ) = RoomPersonalBackup(
        db.database, DataStoreSettingsRepository(settingsStore), DataStoreGuideProgressRepository(guideStore), drafts,
        documents, folder, AppInfo("test", isTrialBuild = true), TestDatabase.clock,
    ) { ZoneOffset.UTC }

    // What is in the file

    @Test
    fun everythingIsInTheFileAndNothingChanges() = runBlocking {
        sample.fillDatabase()
        sample.fillPreferences(settingsStore, guideStore)
        val before = db.dump()
        assertEquals(BackupResult.Prepared("spanigation-kopia-2026-12-20.jsonl"), backup().prepare())
        assertEquals("Nothing in the database changes, also not the open round", before, db.dump())

        val (valid, records) = readPending()
        assertEquals(BackupHeader(Instant.parse("2026-12-20T10:00:00Z"), "test", true, SpanigationDatabase.VERSION, 2, 2), valid.header)
        assertEquals(SampleData.TABLES + "settings" + "guide_progress", valid.counts.perKind.keys)
        assertEquals(27, SampleData.TABLES.size)
        for (table in SampleData.TABLES) {
            assertEquals(table, db.long("SELECT COUNT(*) FROM `$table`"), valid.counts.perKind[table]!!.toLong())
            assertTrue("$table has nothing to check", valid.counts.perKind[table]!! > 0)
            assertEquals(table, storedRows(table), records.rows(table))
        }
        assertTrue(records.rows("attempts").any { it["matchedFormIds"] != null })
        assertTrue(records.rows("attempts").any { it["answerMethod"] == "SPOKEN" })
        assertEquals(listOf("L12"), records.rows("course_progress").map { it["stepId"] })
        assertTrue(records.rows("sessions").any { it["openKind"] == "COURSE" })
        assertEquals(listOf(SampleData.SETTINGS), records.filterIsInstance<BackupRecord.Settings>().map { it.values })
        assertEquals(
            listOf(mapOf("read_ids" to StringSetValue(setOf("ser-vs-estar", "por-vs-para")))),
            records.filterIsInstance<BackupRecord.GuideProgress>().map { it.values },
        )
    }

    /** The app counts them again at its start, but a copy must not depend on that. */
    @Test
    fun statesOfAnOlderScheduleAreCountedAgainFirst() = runBlocking {
        sample.fillDatabase()
        val states = storedRows("review_states").toSet()
        db.execute("UPDATE review_states SET step = 7, dueDay = 1, stability = NULL, difficulty = NULL, lastDay = NULL")
        assertNotNull(backup().prepare() as? BackupResult.Prepared)
        assertTrue(states.isNotEmpty())
        assertEquals(states, readPending().second.rows("review_states").toSet())
        assertEquals(states, storedRows("review_states").toSet())
    }

    @Test
    fun emptyAppMakesACopyWithEveryKind() = runBlocking {
        assertNotNull(backup().prepare() as? BackupResult.Prepared)
        val (valid, records) = readPending()
        assertEquals(SampleData.TABLES.associateWith { 0 } + ("settings" to 1) + ("guide_progress" to 1), valid.counts.perKind)
        assertEquals(listOf(BackupRecord.Settings(emptyMap()), BackupRecord.GuideProgress(emptyMap())), records)
    }

    @Test
    fun longAndUnusualTextsStayTheSame() = runBlocking {
        val special = "\" \\ \n \r\n \t \u2028 \u2029 ñ 😀 \u0001"
        val texts = listOf(
            // Longer than the window of a cursor, first with one byte per character and then with four.
            "a".repeat(5 * 1024 * 1024 - 100) + special,
            "😀".repeat(5 * 1024 * 1024 / 4 - 100) + special,
            // Around the place where reading in parts begins.
            "é".repeat(65_535), "é".repeat(65_536), "é".repeat(65_537), "ab" + "😀".repeat(131_071),
            special, "",
        )
        for ((index, text) in texts.withIndex()) {
            db.database.draftDao().insert(DraftEntity("draft-$index", "pack", special, text, null, 1, 1, null))
        }
        assertNotNull(backup().prepare() as? BackupResult.Prepared)
        val rows = readPending().second.rows("drafts")
        assertEquals(texts.size, rows.size)
        for ((index, text) in texts.withIndex()) {
            // Without the texts in the message, which would be endless.
            assertTrue("draft-$index", rows[index]["content"] == text)
            assertEquals(special, rows[index]["titlePl"])
        }
        val lines = pending.bufferedReader().useLines { it.count() }
        assertEquals("Header, two files of preferences, drafts and the end", 4 + texts.size, lines)
    }

    @Test
    fun moreRowsThanOnePageAreAllThere() = runBlocking {
        db.execute(
            """
            WITH RECURSIVE n(i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM n WHERE i < 1000)
            INSERT INTO favorites (rowid, verbId, addedAt) SELECT i * 3 - 1500, 'v' || i, i FROM n
            """,
        )
        assertNotNull(backup().prepare() as? BackupResult.Prepared)
        assertEquals((1..1000).map { "v$it" }, readPending().second.rows("favorites").map { it["verbId"] })
    }

    @Test
    fun tableOfARestoreUnderWayIsLeftOut() = runBlocking {
        db.execute("INSERT INTO pending_restore VALUES ('current', '{}', '{}')")
        db.execute("CREATE TABLE later (id INTEGER PRIMARY KEY, note TEXT)")
        db.execute("INSERT INTO later (note) VALUES ('new')")
        assertNotNull(backup().prepare() as? BackupResult.Prepared)
        val (valid, records) = readPending()
        assertEquals("A new table gets in by itself", SampleData.TABLES + "later", valid.counts.perKind.keys - "settings" - "guide_progress")
        assertEquals(listOf(mapOf("id" to 1L, "note" to "new")), records.rows("later"))
    }

    @Test
    fun typesThatTheFileCannotHoldStopTheCopy() = runBlocking {
        for (table in listOf("(a REAL)", "(a BLOB)", "(a)")) {
            db.execute("CREATE TABLE later $table")
            assertNoCopy(BackupResult.Failed, backup())
            db.execute("DROP TABLE later")
        }
        // SQLite lets a column hold a value of another type.
        db.execute("INSERT INTO favorites (verbId, addedAt) VALUES ('ser', 1.5)")
        assertNoCopy(BackupResult.Failed, backup())
        db.execute("DELETE FROM favorites")
        assertNotNull(backup().prepare() as? BackupResult.Prepared)
        settingsStore.edit { it[byteArrayPreferencesKey("bytes")] = byteArrayOf(1) }
        assertNoCopy(BackupResult.Failed, backup())
    }

    // The same moment for everything

    @Test
    fun gradesGivenMeanwhileAreWholeOrAbsent() = runBlocking {
        db.loadStarterDeck()
        val round = sample.start(SessionRequest(ItemKind.FORM, maxQuestions = 20))
        assertEquals(20, round.questions.size)
        val sessions = sessions
        val reviews = reviews
        val grading = async(Dispatchers.IO) {
            for (question in round.questions) {
                assertTrue(sessions.reveal(question.key))
                assertTrue(reviews.grade(question.key, Answer.SelfAssessed(true)) is GradingResult.Recorded)
            }
        }
        val backup = backup()
        do {
            val isLast = grading.isCompleted
            assertNotNull(backup.prepare() as? BackupResult.Prepared)
            val records = readPending().second
            val attempts = records.rows("attempts")
            val phases = records.rows("session_occurrences").associate { it["position"] to it["phase"] }
            for (attempt in attempts) assertTrue(phases[attempt["position"]] in setOf("DONE", "CHECKED"))
            assertEquals(attempts.size, phases.values.count { it == "DONE" })
            assertEquals(
                attempts.associate { it["itemId"] to it["seq"] },
                records.rows("review_states").associate { it["itemId"] to it["lastSeq"] },
            )
        } while (!isLast)
        grading.await()
        assertEquals(20, readPending().second.rows("attempts").size)
    }

    @Test
    fun textsTypedJustBeforeAreStoredFirst() = runBlocking {
        db.loadStarterDeck()
        sample.approve("madryt-demo.json")
        val practice = sample.start(SessionRequest(ItemKind.FORM, answerMethod = AnswerMethod.TYPED))
        val quiz = sample.start(SessionRequest(ItemKind.EXERCISE, answerMethod = AnswerMethod.TYPED))
        val keepers = List(2) { DraftKeeper(sessions::saveDraft, scope) }
        keepers[0].edit(practice.current!!.key, Draft("habl", cursor = 2, version = 1))
        keepers[1].edit(quiz.current!!.key, Draft("fuim", cursor = 4, version = 1))
        assertNotNull(backup(keepers).prepare() as? BackupResult.Prepared)
        val typed = readPending().second.rows("session_occurrences").filter { it["draftText"] != "" }
        assertEquals(
            setOf(listOf(practice.id, "habl", 2L), listOf(quiz.id, "fuim", 4L)),
            typed.map { listOf(it["sessionId"], it["draftText"], it["draftCursor"]) }.toSet(),
        )
    }

    @Test
    fun textThatCannotBeStoredStopsTheCopy() = runBlocking {
        val good = DraftKeeper({ _, _ -> true }, scope)
        val broken = DraftKeeper({ _, _ -> throw IOException("test") }, scope)
        broken.edit(OccurrenceKey("round", 0), Draft("habl", version = 1))
        for (keepers in listOf(listOf(good, broken), listOf(broken, good))) {
            assertNoCopy(BackupResult.DraftSaveFailed, backup(keepers))
        }
    }

    // The picked document

    @Test
    fun savedMeansReadBackAndTheSame() = runBlocking {
        sample.fillPreferences(settingsStore, guideStore)
        val backup = backup()
        backup.prepare()
        val content = pending.readBytes()
        val result = save(backup) as BackupResult.Saved
        assertEquals(content.size.toLong(), result.bytes)
        assertEquals(1, result.counts.perKind["settings"])
        assertTrue(content.contentEquals(documents.content))
        assertEquals(0, documents.deletions)
        assertFalse("The private file is not needed any more", pending.exists())
    }

    @Test
    fun realFileIsWrittenThroughTheSystem() = runBlocking {
        val target = File(home, "picked.jsonl").apply { writeText("longer than nothing") }
        val backup = backup(documents = AndroidBackupDocuments(db.context.contentResolver))
        backup.prepare()
        val content = pending.readBytes()
        assertTrue(backup.save(target.toUri().toString()) { partialFiles++ } is BackupResult.Saved)
        assertTrue(content.contentEquals(target.readBytes()))
        assertEquals(0, partialFiles)
    }

    @Test
    fun copySurvivesTheEndOfTheProcess() = runBlocking {
        backup().prepare()
        val content = pending.readBytes()
        val result = save(backup()) as BackupResult.Saved
        assertEquals(SampleData.TABLES + "settings" + "guide_progress", result.counts.perKind.keys)
        assertTrue(content.contentEquals(documents.content))
    }

    @Test
    fun withoutThePreparedFileNothingIsWrittenAndAnOlderCopyStays() = runBlocking {
        documents.content = "older copy".encodeToByteArray()
        assertEquals(BackupResult.Failed, save(backup()))
        assertEquals("older copy", documents.content?.decodeToString())
        assertEquals(0, partialFiles)

        // The picker has just made this one.
        documents.content = ByteArray(0)
        assertEquals(BackupResult.Failed, save(backup()))
        assertEquals(null, documents.content)
        assertEquals(0, partialFiles)
    }

    @Test
    fun brokenDocumentIsNeverSuccessAndIsDeleted() = runBlocking {
        val cases = listOf<Pair<BackupResult, MemoryDocuments.() -> Unit>>(
            BackupResult.Failed to { breaksWriting = true },
            BackupResult.Failed to { breaksClosing = true },
            BackupResult.Unchecked to { breaksReading = true },
            BackupResult.Unchecked to { changesReading = { it.also { bytes -> bytes[bytes.size / 2]++ } } },
            BackupResult.Unchecked to { changesReading = { it.copyOf(it.size - 1) } },
        )
        for (canDelete in listOf(true, false)) {
            for ((index, case) in cases.withIndex()) {
                val documents = MemoryDocuments().apply(case.second).also { it.canDelete = canDelete }
                val backup = backup(documents = documents)
                backup.prepare()
                partialFiles = 0
                assertEquals("$index", case.first, save(backup))
                assertEquals("$index", 1, documents.deletions)
                assertEquals("$index", if (canDelete) 0 else 1, partialFiles)
                assertFalse(pending.exists())
            }
        }
    }

    @Test
    fun cancellationStopsABlockedDocumentAndCleansUp() = runBlocking {
        for (canDelete in listOf(true, false)) {
            val documents = MemoryDocuments().also {
                it.blocksWriting = true
                it.canDelete = canDelete
            }
            val backup = backup(documents = documents)
            backup.prepare()
            partialFiles = 0
            val saving = launch(Dispatchers.Default) { save(backup) }
            assertTrue(documents.isBlocked.await(TIMEOUT, TimeUnit.MILLISECONDS))
            saving.cancelAndJoin()
            assertEquals(1, documents.deletions)
            assertEquals(if (canDelete) 0 else 1, partialFiles)
            assertFalse(pending.exists())
        }
    }

    @Test
    fun onlyFilesOfTheExportAreDeleted() = runBlocking {
        folder.mkdirs()
        val restore = File(folder, "restore-input.jsonl").apply { writeText("other") }
        val leftover = File(folder, "export-old.jsonl").apply { writeText("old") }
        val backup = backup()
        backup.prepare()
        assertFalse(leftover.exists())
        assertTrue(pending.exists())
        backup.discard()
        assertEquals(listOf(restore), folder.listFiles()!!.toList())

        val now = TestDatabase.clock.millis()
        backup.prepare()
        assertTrue(pending.setLastModified(now - 23 * HOUR))
        assertTrue(restore.setLastModified(now - 25 * HOUR))
        backup.deleteOld()
        assertEquals(listOf(pending), folder.listFiles()!!.toList())
    }

    private suspend fun save(backup: RoomPersonalBackup) = backup.save("memory:copy") { partialFiles++ }

    private suspend fun assertNoCopy(expected: BackupResult, backup: RoomPersonalBackup) {
        assertEquals(expected, backup.prepare())
        assertEquals(emptyList<File>(), folder.listFiles().orEmpty().toList())
    }

    private fun readPending(): Pair<BackupReading.Valid, List<BackupRecord>> {
        val records = mutableListOf<BackupRecord>()
        val reading = pending.inputStream().use { BackupReader().read(it, onRecord = records::add) }
        return reading as BackupReading.Valid to records
    }

    private fun List<BackupRecord>.rows(table: String) = filterIsInstance<BackupRecord.Row>().filter { it.table == table }.map { it.values }

    private fun storedRows(table: String): List<Map<String, Any?>> =
        db.database.openHelper.readableDatabase.query("SELECT * FROM `$table` ORDER BY rowid").use { rows ->
            buildList {
                while (rows.moveToNext()) {
                    add(
                        rows.columnNames.withIndex().associate { (index, name) ->
                            name to when {
                                rows.isNull(index) -> null
                                rows.getType(index) == Cursor.FIELD_TYPE_INTEGER -> rows.getLong(index)
                                else -> rows.getString(index)
                            }
                        },
                    )
                }
            }
        }

    /** One document that behaves as told. */
    private class MemoryDocuments : BackupDocuments {
        var content: ByteArray? = null
        var breaksWriting = false
        var breaksClosing = false
        var breaksReading = false
        var blocksWriting = false
        var canDelete = true
        var changesReading: (ByteArray) -> ByteArray = { it }
        var deletions = 0
        val isBlocked = CountDownLatch(1)

        override fun write(address: String, signal: CancellationSignal): OutputStream = object : ByteArrayOutputStream() {
            private val closed = CountDownLatch(1)

            override fun write(b: ByteArray, off: Int, len: Int) {
                super.write(b, off, if (breaksWriting) len / 2 else len)
                content = toByteArray()
                if (breaksWriting) throw IOException("test")
                if (blocksWriting) {
                    isBlocked.countDown()
                    closed.await()
                    throw IOException("closed")
                }
            }

            override fun close() {
                closed.countDown()
                if (breaksClosing) throw IOException("test")
            }
        }

        override fun read(address: String, signal: CancellationSignal): InputStream {
            if (breaksReading) throw IOException("test")
            return changesReading(content!!.copyOf()).inputStream()
        }

        override fun delete(address: String): Boolean {
            deletions++
            if (!canDelete) throw UnsupportedOperationException("test")
            content = null
            return true
        }
    }

    private companion object {
        const val TIMEOUT = 5_000L
        const val HOUR = 60 * 60 * 1000L
    }
}
