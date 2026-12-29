package io.github.maershal.spanigation.db

import android.database.sqlite.SQLiteDatabase
import android.os.CancellationSignal
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.data.backup.BackupDocuments
import io.github.maershal.spanigation.data.backup.DatabaseFiles
import io.github.maershal.spanigation.data.backup.PendingRestore
import io.github.maershal.spanigation.data.backup.RoomPersonalBackup
import io.github.maershal.spanigation.data.backup.RoomPersonalRestore
import io.github.maershal.spanigation.data.db.PendingRestoreEntity
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.data.grammar.DataStoreGuideProgressRepository
import io.github.maershal.spanigation.data.learning.RoomProgressRepository
import io.github.maershal.spanigation.data.learning.rebuildOldStates
import io.github.maershal.spanigation.data.library.RoomSavedSetsRepository
import io.github.maershal.spanigation.data.settings.DataStoreSettingsRepository
import io.github.maershal.spanigation.domain.AppInfo
import io.github.maershal.spanigation.domain.backup.BackupResult
import io.github.maershal.spanigation.domain.backup.RestoreCheck
import io.github.maershal.spanigation.domain.backup.RestorePreview
import io.github.maershal.spanigation.domain.backup.RestoreProblem
import io.github.maershal.spanigation.domain.backup.RestoreResult
import io.github.maershal.spanigation.domain.backup.SettingsSnapshot
import io.github.maershal.spanigation.domain.backup.StartupRestoreState
import io.github.maershal.spanigation.domain.backup.StoredPreference
import io.github.maershal.spanigation.domain.backup.StoredPreference.StringSetValue
import io.github.maershal.spanigation.domain.learning.Answer
import io.github.maershal.spanigation.domain.learning.Draft
import io.github.maershal.spanigation.domain.learning.DraftKeeper
import io.github.maershal.spanigation.domain.learning.GradingResult
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.OccurrenceKey
import io.github.maershal.spanigation.domain.learning.ReviewSchedule
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.settings.ThemeChoice
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A backup of installation [a] put into installation [b], with real databases and real files of preferences. */
@RunWith(AndroidJUnit4::class)
class RestoreTest {
    @get:Rule(order = 0)
    val a = TestDatabase()

    @get:Rule(order = 1)
    val b = TestDatabase("test-restored.db")

    private val context = b.context
    private val home = File(context.cacheDir, "test-restore")
    private val folder = File(home, "backup")
    private val aside = context.getDatabasePath("restore-check.db")
    private val damaged = File(context.noBackupFilesDir, "damaged/${TestDatabase.clock.millis()}")
    private val job = Job()
    private val scope = CoroutineScope(Dispatchers.IO + job)
    private val documents = MemoryDocuments()
    private lateinit var settingsOfA: DataStore<Preferences>
    private lateinit var guidesOfA: DataStore<Preferences>
    private lateinit var settingsStore: DataStore<Preferences>
    private lateinit var guideStore: DataStore<Preferences>
    private lateinit var settings: Preference
    private lateinit var guides: Preference

    @Before
    fun openStores() {
        home.deleteRecursively()
        damaged.deleteRecursively()
        home.mkdirs()
        fun store(name: String) = DataStoreSettingsRepository.createStore(scope) { File(home, "$name.preferences_pb") }
        settingsOfA = store("settings-a")
        guidesOfA = store("guides-a")
        settingsStore = store("settings-b")
        guideStore = store("guides-b")
        settings = Preference(DataStoreSettingsRepository(settingsStore))
        guides = Preference(DataStoreGuideProgressRepository(guideStore))
    }

    @After
    fun closeStores() {
        runBlocking { job.cancelAndJoin() }
        home.deleteRecursively()
        damaged.deleteRecursively()
    }

    // The rehearsal of chapter G03

    @Test
    fun anotherInstallationGoesOnWhereTheFirstOneStopped() = runBlocking {
        fillA()
        fillB()
        val preview = accepted(restore().also { save() })
        assertEquals(a.long("SELECT COUNT(*) FROM verbs WHERE active").toInt(), preview.after.verbs)
        assertEquals(a.long("SELECT COUNT(*) FROM attempts WHERE voidedAt IS NULL").toInt(), preview.after.grades)
        assertEquals(12, preview.now?.verbs)
        assertEquals(1 to 2, preview.now?.guides to preview.after.guides)
        assertEquals(false to true, preview.now?.hasOpenRound to preview.after.hasOpenRound)
        assertTrue(preview.isTrial)

        val round = checkNotNull(SampleData(a).sessions.resume(ItemKind.FORM))
        assertDone()
        assertSameAsA()
        assertEquals(SampleData.SETTINGS, settings.snapshot())
        assertEquals(mapOf("read_ids" to StringSetValue(setOf("ser-vs-estar", "por-vs-para"))), guides.snapshot())
        assertEquals(null, b.database.restoreDao().pending())
        assertNoWorkingFiles()

        // The same question, text, cursor and book, and one grade more, never two.
        val restored = SampleData(b)
        assertEquals(round, restored.sessions.resume(ItemKind.FORM))
        val question = round.current!!
        val highest = b.long("SELECT MAX(seq) FROM attempts")
        val answer = Answer.Typed(question.answers.first())
        val recorded = restored.reviews.grade(question.key, answer) as GradingResult.Recorded
        assertTrue(recorded.attempt.seq > highest)
        assertTrue(restored.reviews.grade(question.key, answer) is GradingResult.AlreadyRecorded)
        assertEquals(highest + 1, b.long("SELECT MAX(seq) FROM attempts"))
    }

    @Test
    fun mistakesToRepeatAreTheSame() = runBlocking {
        fillA()
        accepted(restore().also { save() })
        assertDone()
        val request = SessionRequest(ItemKind.FORM, correctionsOnly = true)
        val (first, second) = listOf(SampleData(a), SampleData(b)).map { sample ->
            assertTrue(sample.sessions.close(sample.sessions.resume(ItemKind.FORM)!!.id))
            sample.start(request).questions.map { it.item to sample.reviews.state(it.item) }
        }
        assertTrue(first.isNotEmpty())
        assertEquals(first, second)
    }

    /** Screens that are open during a restore have to notice it by themselves. */
    @Test
    fun openFlowsShowTheRestoredData() = runBlocking {
        fillA()
        fillB()
        save()
        val progress = RoomProgressRepository(b.database, TestDatabase.clock, { ZoneOffset.UTC })
        val expected = RoomProgressRepository(a.database, TestDatabase.clock, { ZoneOffset.UTC }).answersToday.first()
        assertTrue(expected > 0)
        val loader = b.loader().also { it.load() }
        loader.lookForUpdates()
        val started = CompletableDeferred<Unit>()
        val answers = async(Dispatchers.IO) { progress.answersToday.onEach { started.complete(Unit) }.first { it == expected } }
        val verbs = async(Dispatchers.IO) { b.repository.summary.first { it.verbs > 12 } }
        started.await()
        accepted(restore())
        assertDone()
        withTimeout(TIMEOUT) {
            assertEquals(expected, answers.await())
            verbs.await()
        }
        assertEquals(emptyList<Any>(), withTimeout(TIMEOUT) { loader.availableUpdates.first() })
    }

    @Test
    fun backupFromBeforeGuidesClearsThem() = runBlocking {
        fillA()
        fillB()
        save()
        edit { lines -> lines.filterNot { it.kind == "guide_progress" } }
        assertEquals(0, accepted(restore()).after.guides)
        assertDone()
        assertEquals(emptyMap<String, StoredPreference>(), guides.snapshot())
    }

    /** A backup names its columns, so their order means nothing. */
    @Test
    fun columnsMayComeInAnyOrder() = runBlocking {
        fillA()
        save()
        edit { lines ->
            lines.mapIndexed { index, line ->
                if (line.kind != "verbs" || index % 2 == 0) return@mapIndexed line
                val record = Json.parseToJsonElement(line).jsonObject
                val row = record.getValue("payload").jsonObject.entries.reversed().associate { it.key to it.value }
                JsonObject(mapOf("kind" to record.getValue("kind"), "payload" to JsonObject(row))).toString()
            }
        }
        accepted(restore())
        assertDone()
        assertSameAsA()
    }

    @Test
    fun settingAddedAfterTheBackupDisappears() = runBlocking {
        fillA()
        settingsStore.edit { it[intPreferencesKey("key_of_the_future")] = 1 }
        accepted(restore().also { save() })
        assertDone()
        assertEquals(SampleData.SETTINGS, settings.snapshot())
    }

    @Test
    fun textStillInMemoryIsForgotten() = runBlocking {
        fillA()
        val keeper = DraftKeeper({ _, _ -> throw IOException("test") }, scope)
        keeper.edit(OccurrenceKey("old", 0), Draft("hab", 3, 1))
        accepted(restore(listOf(keeper)).also { save() })
        assertDone()
        assertEquals(null, keeper.unsaved.value)
    }

    // Files that must not be restored

    @Test
    fun damagedFilesAreRefusedAndChangeNothing() = runBlocking {
        fillA()
        fillB()
        save()
        val whole = documents.content!!
        val text = whole.decodeToString()
        refuses("cut", RestoreProblem.DAMAGED, whole.copyOf(whole.size / 2))
        refuses("one letter", RestoreProblem.DAMAGED, text.replaceFirst("\"lemma\":\"", "\"lemma\":\"x").encodeToByteArray())
        refuses("not a backup", RestoreProblem.DAMAGED, """{"schemaVersion": 1}""".encodeToByteArray())
        refuses("newer format", RestoreProblem.NEWER, text.replaceFirst("\"backupVersion\":1", "\"backupVersion\":2").encodeToByteArray())
    }

    /** Every file here is complete and has the right hash, so only the meaning of its rows is wrong. */
    @Test
    fun contradictoryRowsAreRefusedAndChangeNothing() = runBlocking {
        fillA()
        fillB()
        save()
        val whole = documents.content!!
        fun change(table: String, column: String, value: JsonElement) = edited(whole) { lines ->
            val index = lines.indexOfFirst { it.kind == table }
            check(index >= 0) { "No row of $table" }
            lines.mapIndexed { i, line -> if (i == index) line.with(column, value) else line }
        }
        val header = { version: Int ->
            edited(whole) { it.map { line -> if (line.kind == "personal-backup") line.replace(VERSION, "\"databaseVersion\":$version") else line } }
        }
        refuses("newer database", RestoreProblem.NEWER, header(SpanigationDatabase.VERSION + 1))
        refuses("foreign record", RestoreProblem.DAMAGED, edited(whole) { it.take(1) + """{"kind":"later","payload":{"id":1}}""" + it.drop(1) })
        refuses("foreign column", RestoreProblem.DAMAGED, change("verbs", "later", JsonPrimitive(1)))
        refuses("text among numbers", RestoreProblem.DAMAGED, change("verbs", "revision", JsonPrimitive("1")))
        refuses("number among texts", RestoreProblem.DAMAGED, change("verbs", "pl", JsonPrimitive(1)))
        refuses("nothing where needed", RestoreProblem.DAMAGED, change("verbs", "pl", JsonNull))
        refuses("unknown result", RestoreProblem.DAMAGED, change("attempts", "result", JsonPrimitive("PERFECT")))
        refuses("name for a code", RestoreProblem.DAMAGED, change("verbs", "regularity", JsonPrimitive("IRREGULAR")))
        refuses("kind of another table", RestoreProblem.DAMAGED, change("attempts", "kind", JsonPrimitive("VERB")))
        refuses("grade without a question", RestoreProblem.DAMAGED, change("attempts", "sessionId", JsonPrimitive("none")))
        refuses("another due day", RestoreProblem.DAMAGED, change("review_states", "dueDay", JsonPrimitive(1)))
        refuses("another memory", RestoreProblem.DAMAGED, change("review_states", "stability", JsonPrimitive(1)))
        refuses("no memory", RestoreProblem.DAMAGED, change("review_states", "stability", JsonNull))
        refuses("position after the end", RestoreProblem.DAMAGED, change("sessions", "currentPosition", JsonPrimitive(31)))
        refuses("grade without a state", RestoreProblem.DAMAGED, edited(whole) { lines -> lines - lines.first { it.kind == "review_states" } })
        refuses("second valid grade", RestoreProblem.DAMAGED, edited(whole) { lines ->
            val grade = lines.last { it.kind == "attempts" }
            lines + grade.with("seq", JsonPrimitive(999))
        })
        refuses("unknown way of answering", RestoreProblem.DAMAGED, change("saved_sets", "answerMethod", JsonPrimitive("INVALID")))
        refuses("unreadable set", RestoreProblem.DAMAGED, change("saved_sets", "filterJson", JsonPrimitive("{")))
        refuses("round without questions", RestoreProblem.DAMAGED, change("saved_sets", "questionCount", JsonPrimitive(0)))
        refuses("numbers instead of verbs", RestoreProblem.DAMAGED, change("verb_lists", "verbIdsJson", JsonPrimitive("[1]")))
        refuses("step that does not exist", RestoreProblem.DAMAGED, change("grammar_reviews", "step", JsonPrimitive(8)))
        refuses("more hits than answers", RestoreProblem.DAMAGED, change("grammar_reviews", "hits", JsonPrimitive(9)))
        refuses("impossible day of grammar", RestoreProblem.DAMAGED, change("grammar_reviews", "dueDay", JsonPrimitive(Long.MAX_VALUE)))
        refuses("impossible memory of grammar", RestoreProblem.DAMAGED, change("grammar_reviews", "difficulty", JsonPrimitive(0)))
        refuses("two guide records", RestoreProblem.DAMAGED, edited(whole) { lines -> lines + lines.first { it.kind == "guide_progress" } })
    }

    @Test
    fun scheduleOfTheHeaderDecidesWhetherItCanBeRead() = runBlocking {
        fillA()
        fillB()
        save()
        val whole = documents.content!!
        fun schedule(version: Int) = edited(whole) { it.withHeader(schedule = version) }
        refuses("newer schedule", RestoreProblem.NEWER, schedule(ReviewSchedule.VERSION + 1))
        refuses("impossible schedule", RestoreProblem.DAMAGED, schedule(0))
    }

    /** Fixed intervals gave other steps and days, so the states of such a copy never match the present rules. */
    @Test
    fun statesOfAnOlderBackupAreCountedAgain() = runBlocking {
        fillA()
        fillB()
        save()
        val whole = documents.content!!
        val memory = listOf("stability", "difficulty", "lastDay")
        val old = edited(whole) { lines ->
            lines.withHeader(database = 10, schedule = 1).map { line ->
                if (line.kind != "review_states") return@map line
                memory.fold(line.with("step", JsonPrimitive(3)).with("dueDay", JsonPrimitive(30_000))) { row, column -> row.without(column) }
            }
        }
        val oldSchedule = edited(whole) { lines ->
            lines.withHeader(schedule = 1).map { if (it.kind == "review_states") it.with("dueDay", JsonPrimitive(30_000)) else it }
        }
        for (file in listOf(old, oldSchedule)) {
            fillB()
            documents.content = file
            val preview = accepted(restore())
            assertEquals(a.long("SELECT COUNT(*) FROM review_states").toInt(), preview.after.schedules)
            assertDone()
            assertSameAsA()
        }
        refuses("impossible day", RestoreProblem.DAMAGED, edited(old) { lines ->
            val index = lines.indexOfFirst { it.kind == "attempts" }
            lines.mapIndexed { i, line -> if (i == index) line.with("localDay", JsonPrimitive(Long.MAX_VALUE)) else line }
        })
    }

    @Test
    fun tableThatThisAppDoesNotKnowIsRefused() = runBlocking {
        fillA()
        for (db in listOf(a, b)) db.execute("CREATE TABLE later (id INTEGER PRIMARY KEY, kind TEXT)")
        a.execute("INSERT INTO later VALUES (1, 'VERB')")
        save()
        // Even when the present database has such a table: the one aside is made from the entities alone.
        refuses("table without an entity", RestoreProblem.DAMAGED, documents.content!!)
    }

    @Test
    fun olderBackupMayLackTablesAndColumns() = runBlocking {
        fillA()
        save()
        fun without(version: Int) = edited(documents.content!!, dropped = setOf("favorites")) { lines ->
            lines.filterNot { it.kind == "favorites" }.map { line ->
                when (line.kind) {
                    "personal-backup" -> line.replace(VERSION, "\"databaseVersion\":$version")
                    "attempts" -> line.without("matchedFormIds")
                    else -> line
                }
            }
        }
        val older = without(SpanigationDatabase.VERSION - 1)
        refuses("the same without them", RestoreProblem.DAMAGED, without(SpanigationDatabase.VERSION))
        documents.content = older
        accepted(restore())
        assertDone()
        assertEquals(0, b.long("SELECT COUNT(*) FROM favorites"))
        assertEquals(0, b.long("SELECT COUNT(*) FROM attempts WHERE matchedFormIds IS NOT NULL"))
        assertEquals(a.dump().getValue("review_states").toSet(), b.dump().getValue("review_states").toSet())
    }

    /** Version 9 added both tables, so a copy made before it cannot have them. */
    @Test
    fun backupFromBeforeSavedSetsLeavesNone() = runBlocking {
        fillA()
        fillB()
        RoomSavedSetsRepository(b.database.savedSetsDao(), TestDatabase.clock).saveList("Stara", listOf("tener"))
        save()
        val added = setOf("saved_sets", "verb_lists")
        documents.content = edited(documents.content!!, dropped = added) { lines ->
            lines.filterNot { it.kind in added }
                .map { if (it.kind == "personal-backup") it.replace(VERSION, "\"databaseVersion\":8") else it }
        }
        accepted(restore())
        assertDone()
        for (table in added) assertEquals(table, 0, b.long("SELECT COUNT(*) FROM $table"))
        assertEquals(a.dump().getValue("attempts"), b.dump().getValue("attempts"))
    }

    @Test
    fun savedSetsAndListsComeBack() = runBlocking {
        fillA()
        accepted(restore().also { save() })
        assertDone()
        val (first, second) = listOf(a, b).map { RoomSavedSetsRepository(it.database.savedSetsDao(), TestDatabase.clock) }
        assertEquals(listOf("Trudne", "Zwykłe"), second.sets.first().map { it.name }.sorted())
        assertEquals(first.sets.first(), second.sets.first())
        assertEquals(setOf("salir", "gone"), second.lists.first().single().verbIds)
        assertEquals(first.lists.first(), second.lists.first())
    }

    @Test
    fun repetitionsOfGrammarComeBack() = runBlocking {
        fillA()
        fillB()
        b.execute("INSERT INTO grammar_reviews VALUES ('of-b', 'guide', 1, 20000, 2000, 5000, 19999, 1, 1)")
        accepted(restore().also { save() })
        assertDone()
        for (table in GRAMMAR) {
            assertTrue(table, a.dump().getValue(table).isNotEmpty())
            assertEquals(table, a.dump().getValue(table), b.dump().getValue(table))
        }
    }

    /** Version 11 had no table for grammar. Everything else comes back, and what B knew about grammar goes. */
    @Test
    fun backupFromBeforeTheRepetitionsOfGrammarLeavesThemEmpty() = runBlocking {
        fillA()
        fillB()
        b.execute("INSERT INTO grammar_tracked_guides VALUES ('guide', 1)")
        save()
        documents.content = edited(documents.content!!, dropped = GRAMMAR) { lines ->
            lines.filterNot { it.kind in GRAMMAR }
                .map { if (it.kind == "personal-backup") it.replace(VERSION, "\"databaseVersion\":11") else it }
        }
        accepted(restore())
        assertDone()
        for (table in GRAMMAR) assertEquals(table, 0, b.long("SELECT COUNT(*) FROM $table"))
        for (table in listOf("attempts", "review_states")) assertEquals(a.dump().getValue(table).toSet(), b.dump().getValue(table).toSet())
    }

    /** The version before the path had neither its table nor its rounds. */
    @Test
    fun backupFromBeforeThePathLeavesItEmpty() = runBlocking {
        fillA()
        a.execute("DELETE FROM session_occurrences WHERE sessionId IN (SELECT id FROM sessions WHERE kind = 'COURSE')")
        a.execute("DELETE FROM sessions WHERE kind = 'COURSE'")
        save()
        documents.content = edited(documents.content!!, dropped = setOf("course_progress")) { lines ->
            lines.filterNot { it.kind == "course_progress" }.map { line ->
                if (line.kind == "personal-backup") line.replace(VERSION, "\"databaseVersion\":9") else line
            }
        }
        accepted(restore())
        assertDone()
        assertEquals(0, b.long("SELECT COUNT(*) FROM course_progress"))
        assertEquals(a.dump().getValue("attempts"), b.dump().getValue("attempts"))
    }

    @Test
    fun everydayBuildRefusesExamples() = runBlocking {
        a.loadStarterDeck()
        save()
        refuses("active examples", RestoreProblem.EXAMPLE, documents.content!!, isTrialBuild = false)
        a.execute("UPDATE import_batches SET trust = 'APPROVED'")
        save()
        accepted(restore(isTrialBuild = false))
        assertDone()
    }

    @Test
    fun cancelledPreviewLeavesNothing() = runBlocking {
        fillA()
        save()
        val before = b.dump()
        val restore = restore()
        accepted(restore)
        assertEquals(1, folder.listFiles()!!.size)
        assertEquals("The kept copy can be checked again", true, restore.check(null) is RestoreCheck.Accepted)
        restore.discard()
        assertNoWorkingFiles()
        assertEquals(RestoreResult.FAILED, restore.replace())
        assertEquals(before, b.dump())
        assertEquals(RestoreCheck.Refused(RestoreProblem.FAILED), restore.check(null))
    }

    // Interruptions

    @Test
    fun brokenReplacementLeavesEverything() = runBlocking {
        fillA()
        fillB()
        save()
        val preferences = settings.snapshot()
        b.execute("CREATE TRIGGER refusal BEFORE INSERT ON attempts BEGIN SELECT RAISE(ABORT, 'test'); END")
        val before = b.dump()
        accepted(restore())
        assertEquals(RestoreResult.FAILED, last.replace())
        assertEquals(before, b.dump())
        b.execute("DROP TRIGGER refusal")

        b.limitSize(extraPages = 0)
        accepted(restore())
        assertEquals(RestoreResult.FAILED, last.replace())
        b.reopen()
        assertEquals(before, b.dump())
        assertEquals(null, b.database.restoreDao().pending())
        assertEquals(preferences, settings.snapshot())
        assertNoWorkingFiles()
    }

    /** Either file of preferences may fail. The next start finishes both, and the one after it changes nothing. */
    @Test
    fun interruptedPreferencesAreFinishedAtTheNextStart() = runBlocking {
        fillA()
        for (broken in listOf(settings, guides)) {
            fillB()
            save()
            accepted(restore())
            broken.isBroken = true
            assertEquals(RestoreResult.UNFINISHED, last.replace())
            assertEquals(StartupRestoreState.FAILED, pending.state.value)
            assertNotEquals(null, b.database.restoreDao().pending())
            assertSameAsA()

            b.reopen()
            val start = pending()
            assertEquals(StartupRestoreState.CHECKING, start.state.value)
            assertFalse("Still broken", start.finish())
            assertEquals(StartupRestoreState.FAILED, start.state.value)
            broken.isBroken = false
            assertTrue(start.finish())
            assertEquals(StartupRestoreState.READY, start.state.value)
            assertEquals(SampleData.SETTINGS, settings.snapshot())
            assertEquals(2, (guides.snapshot().getValue("read_ids") as StringSetValue).value.size)
            assertEquals(null, b.database.restoreDao().pending())

            DataStoreSettingsRepository(settingsStore).setTheme(ThemeChoice.LIGHT)
            assertTrue(pending().finish())
            assertEquals(StoredPreference.StringValue("LIGHT"), settings.snapshot()["theme"])
        }
    }

    /** No screen may show days of the older schedule, and no answer may be lost when they cannot be counted again. */
    @Test
    fun appWaitsUntilOldStatesAreCountedAgain() = runBlocking {
        SampleData(b).fillDatabase()
        val states = b.dump().getValue("review_states").toSet()
        b.execute("UPDATE review_states SET step = 7, dueDay = 1, stability = NULL, difficulty = NULL, lastDay = NULL")
        b.execute("CREATE TRIGGER refusal BEFORE INSERT ON review_states BEGIN SELECT RAISE(ABORT, 'test'); END")
        val before = b.dump()
        val start = pending()
        assertFalse(start.finish())
        assertEquals(StartupRestoreState.FAILED, start.state.value)
        assertEquals(before, b.dump())

        b.execute("DROP TRIGGER refusal")
        assertTrue(start.finish())
        assertEquals(StartupRestoreState.READY, start.state.value)
        assertEquals(states, b.dump().getValue("review_states").toSet())
        assertEquals(before - "review_states", b.dump() - "review_states")
    }

    // A database that cannot be opened

    @Test
    fun databaseOfANewerVersionIsPutAside() = runBlocking {
        fillA()
        fillB()
        save()
        makeNewer()
        assertEquals("The app starts and says so", StartupRestoreState.READY, pending().also { it.finish() }.state.value)
        assertEquals(null, accepted(restore()).now)
        assertEquals(RestoreResult.RESTART_NEEDED, last.replace())
        assertTrue(File(damaged, B_NAME).length() > 0)
        assertEquals(SpanigationDatabase.VERSION + 1, versionOf(File(damaged, B_NAME)))
        assertNoWorkingFiles()

        DatabaseFiles(context, B_NAME).completeSwap()
        b.reopen()
        assertSameAsA()
        assertTrue(pending().finish())
        assertEquals(SampleData.SETTINGS, settings.snapshot())
        assertEquals(null, b.database.restoreDao().pending())
    }

    @Test
    fun unreadableDatabaseStaysWhenItCannotBeReplaced() = runBlocking {
        fillA()
        fillB()
        save()
        makeNewer()
        accepted(restore())
        folder.deleteRecursively()
        assertEquals("The copy is gone", RestoreResult.FAILED, last.replace())
        accepted(restore())
        damaged.mkdirs()
        assertEquals("No place for the old file", RestoreResult.FAILED_RESTART_NEEDED, last.replace())
        b.database.close()
        assertEquals(SpanigationDatabase.VERSION + 1, versionOf(context.getDatabasePath(B_NAME)))
        setVersion(SpanigationDatabase.VERSION)
        assertEquals("Its rows too", 12, b.repository.summary.first().verbs)
        assertFalse(context.getDatabasePath("restored-$B_NAME").exists())
    }

    /** The process may die between the two moves, or while the new file is still being made. */
    @Test
    fun interruptedSwapIsCompletedAtTheNextStart() = runBlocking {
        b.loadStarterDeck()
        val files = DatabaseFiles(context, B_NAME)
        SpanigationDatabase.open(context, files.newName).run {
            restoreDao().insert(PendingRestoreEntity("current", "{}", "{}"))
            close()
        }
        val unfinished = context.getDatabasePath(files.newName)
        val copy = unfinished.readBytes()
        files.completeSwap()
        assertFalse("Not needed while the old one is there", unfinished.exists())
        assertEquals(12, b.repository.summary.first().verbs)

        b.database.close()
        unfinished.writeBytes(copy)
        damaged.mkdirs()
        assertTrue(context.getDatabasePath(B_NAME).renameTo(File(damaged, B_NAME)))
        files.completeSwap()
        b.reopen()
        assertEquals("current", b.database.restoreDao().pending()?.id)
        assertEquals(0, b.repository.summary.first().verbs)
    }

    private suspend fun fillA() {
        SampleData(a).run {
            fillDatabase()
            fillPreferences(settingsOfA, guidesOfA)
        }
    }

    private suspend fun fillB() {
        if (b.long("SELECT COUNT(*) FROM verbs") == 0L) b.loadStarterDeck()
        DataStoreSettingsRepository(settingsStore).setRoundSize(30)
        DataStoreGuideProgressRepository(guideStore).run {
            setRead("ser-vs-estar", false)
            setRead("por-vs-para", false)
            setRead("another-guide", true)
        }
    }

    /** Puts a real backup of [a] into the document. */
    private suspend fun save() {
        val backup = RoomPersonalBackup(
            a.database, DataStoreSettingsRepository(settingsOfA), DataStoreGuideProgressRepository(guidesOfA), emptyList(), documents,
            File(home, "export"), AppInfo("test", isTrialBuild = true), TestDatabase.clock,
        ) { ZoneOffset.UTC }
        assertTrue(backup.prepare() is BackupResult.Prepared)
        assertTrue(backup.save("memory:copy") {} is BackupResult.Saved)
    }

    private lateinit var last: RoomPersonalRestore
    private lateinit var pending: PendingRestore

    private fun pending() = PendingRestore(b.database.restoreDao(), settings, guides, b.database::rebuildOldStates)

    private fun restore(drafts: List<DraftKeeper> = emptyList(), isTrialBuild: Boolean = true): RoomPersonalRestore {
        pending = pending()
        last = RoomPersonalRestore(
            context, b.database, B_NAME, settings, guides, drafts, pending, documents, folder, isTrialBuild, TestDatabase.clock, scope,
        )
        return last
    }

    private suspend fun accepted(restore: RoomPersonalRestore): RestorePreview =
        when (val result = restore.check("memory:copy")) {
            is RestoreCheck.Accepted -> result.preview
            is RestoreCheck.Refused -> throw AssertionError("Refused: ${result.problem}")
        }

    private suspend fun assertDone() = assertEquals(RestoreResult.DONE, last.replace())

    private suspend fun refuses(case: String, problem: RestoreProblem, file: ByteArray, isTrialBuild: Boolean = true) {
        val before = b.dump()
        val preferences = settings.snapshot() to guides.snapshot()
        documents.content = file
        val restore = restore(isTrialBuild = isTrialBuild)
        assertEquals(case, RestoreCheck.Refused(problem), restore.check("memory:copy"))
        assertEquals(case, RestoreResult.FAILED, restore.replace())
        assertEquals(case, before, b.dump())
        assertEquals(case, preferences, settings.snapshot() to guides.snapshot())
        assertNoWorkingFiles()
    }

    private fun assertSameAsA() {
        // States that were counted again come in another order, which means nothing.
        fun rows(db: TestDatabase) = (db.dump() - "sqlite_sequence" - "pending_restore")
            .mapValues { (table, rows) -> if (table == "review_states") rows.sorted() else rows }
        val (expected, restored) = rows(a) to rows(b)
        assertEquals(expected.keys, restored.keys)
        for (table in expected.keys) assertEquals(table, expected[table], restored[table])
    }

    private fun assertNoWorkingFiles() {
        assertEquals(emptyList<File>(), folder.listFiles().orEmpty().toList())
        assertFalse(aside.exists())
        assertFalse(File("${aside.path}-wal").exists())
    }

    private fun makeNewer() {
        b.database.close()
        setVersion(SpanigationDatabase.VERSION + 1)
    }

    private fun setVersion(version: Int) {
        SQLiteDatabase.openDatabase(context.getDatabasePath(B_NAME).path, null, SQLiteDatabase.OPEN_READWRITE)
            .use { it.version = version }
        b.reopen()
    }

    private fun versionOf(file: File): Int =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { it.version }

    // Changes a file and signs it again, as only somebody who knows the format could

    private fun edit(change: (List<String>) -> List<String>) {
        documents.content = edited(documents.content!!, change = change)
    }

    private fun edited(file: ByteArray, dropped: Set<String> = emptySet(), change: (List<String>) -> List<String>): ByteArray {
        val lines = file.decodeToString().removeSuffix("\n").split("\n")
        val body = change(lines.dropLast(1))
        val text = body.joinToString("") { it + "\n" }
        val kinds = Json.parseToJsonElement(lines.last()).jsonObject.getValue("counts").jsonObject.keys
        val found = body.drop(1).groupingBy { it.kind }.eachCount()
        val counts = (kinds.associateWith { 0 } + found - dropped).entries.joinToString { "\"${it.key}\":${it.value}" }
        val hash = MessageDigest.getInstance("SHA-256").digest(text.encodeToByteArray()).joinToString("") { "%02x".format(it) }
        return (text + """{"kind":"end","counts":{$counts},"sha256":"$hash"}""" + "\n").encodeToByteArray()
    }

    /** [this] are all lines, with the header first. */
    private fun List<String>.withHeader(database: Int = SpanigationDatabase.VERSION, schedule: Int = ReviewSchedule.VERSION) =
        map { line ->
            if (line.kind != "personal-backup") return@map line
            line.replace(VERSION, "\"databaseVersion\":$database")
                .replace("\"scheduleVersion\":${ReviewSchedule.VERSION}", "\"scheduleVersion\":$schedule")
        }

    private val String.kind get() = removePrefix("{\"kind\":\"").substringBefore('"')

    private fun String.with(column: String, value: JsonElement) = payload { it + (column to value) }

    private fun String.without(column: String) = payload { it - column }

    private fun String.payload(change: (Map<String, JsonElement>) -> Map<String, JsonElement>): String {
        val line = Json.parseToJsonElement(this).jsonObject
        val kind = line.getValue("kind").jsonPrimitive
        return JsonObject(mapOf("kind" to kind, "payload" to JsonObject(change(line.getValue("payload").jsonObject)))).toString()
    }

    /** A file of preferences on a disk that may be full. */
    private class Preference(private val file: SettingsSnapshot) : SettingsSnapshot by file {
        var isBroken = false

        override suspend fun replaceAll(values: Map<String, StoredPreference>) {
            if (isBroken) throw IOException("test")
            file.replaceAll(values)
        }
    }

    private class MemoryDocuments : BackupDocuments {
        var content: ByteArray? = null

        override fun write(address: String, signal: CancellationSignal): OutputStream =
            object : java.io.ByteArrayOutputStream() {
                override fun close() {
                    content = toByteArray()
                }
            }

        override fun read(address: String, signal: CancellationSignal): InputStream = content!!.inputStream()

        override fun delete(address: String) = true
    }

    private companion object {
        const val TIMEOUT = 10_000L
        val GRAMMAR = setOf("grammar_reviews", "grammar_tracked_guides")
        const val B_NAME = "test-restored.db"
        val VERSION = "\"databaseVersion\":${SpanigationDatabase.VERSION}"
    }
}
