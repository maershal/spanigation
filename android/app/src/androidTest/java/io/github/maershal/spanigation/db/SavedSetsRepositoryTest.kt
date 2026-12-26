package io.github.maershal.spanigation.db

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.data.library.RoomSavedSetsRepository
import io.github.maershal.spanigation.domain.library.ChangeKind
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.MAX_SAVED_NAME
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SavedSetsRepositoryTest {
    @get:Rule
    val db = TestDatabase()

    private val clock = MovableClock("2026-12-20T10:00:00", ZoneOffset.UTC)
    private val saved get() = RoomSavedSetsRepository(db.database.savedSetsDao(), clock)
    private val filter = FormFilter(verbIds = setOf("tener", "gone"), changeKinds = setOf(ChangeKind.STEM))

    private suspend fun sets() = saved.sets.first()
    private suspend fun lists() = saved.lists.first()

    @Test
    fun setIsSavedReplacedRenamedAndDeleted() = runBlocking {
        val id = checkNotNull(saved.saveSet("  Na zajęcia ", filter, AnswerMethod.TYPED, 15))
        db.reopen()
        val set = sets().single()
        assertEquals(listOf(id, "Na zajęcia", filter, AnswerMethod.TYPED, 15), listOf(set.id, set.name, set.filter, set.answerMethod, set.questionCount))

        clock.moveTo("2026-12-20T10:01:00")
        val other = checkNotNull(saved.saveSet("Drugi", FormFilter()))
        assertNotEquals(id, other)
        assertEquals("The latest comes first", listOf(other, id), sets().map { it.id })
        assertEquals(null to null, sets().first().run { answerMethod to questionCount })

        clock.moveTo("2026-12-20T10:02:00")
        assertEquals(id, saved.saveSet("Na zajęcia", FormFilter(maxRank = 50), id = id))
        assertEquals(listOf(id, other), sets().map { it.id })
        assertEquals(FormFilter(maxRank = 50), sets().first().filter)

        assertTrue(saved.renameSet(other, "Inny"))
        assertEquals(setOf("Na zajęcia", "Inny"), sets().map { it.name }.toSet())
        saved.deleteSet(id)
        assertEquals(listOf("Inny"), sets().map { it.name })
    }

    @Test
    fun namesAreChecked() = runBlocking {
        for (name in listOf("", "  ", "a".repeat(MAX_SAVED_NAME + 1))) {
            assertNull(saved.saveSet(name, filter))
            assertNull(saved.saveList(name, listOf("tener")))
        }
        assertEquals(0 to 0, sets().size to lists().size)
        val id = checkNotNull(saved.saveSet("a".repeat(MAX_SAVED_NAME), filter))
        assertEquals(false, saved.renameSet(id, " "))
        assertEquals("a".repeat(MAX_SAVED_NAME), sets().single().name)
    }

    /** A verb that is not in the library stays on the list, because it may come back. */
    @Test
    fun listKeepsEveryVerbUntilItIsTakenOff() = runBlocking {
        val id = checkNotNull(saved.saveList("Lista", listOf("tener", "gone", "tener", "hacer")))
        assertEquals("""["gone","hacer","tener"]""", stored())
        saved.setInList(id, "ir", true)
        saved.setInList(id, "ir", true)
        saved.setInList(id, "hacer", false)
        saved.setInList("none", "hacer", true)
        assertEquals(setOf("gone", "ir", "tener"), lists().single().verbIds)
        assertEquals(id, saved.saveList("Nowa nazwa", listOf("ir"), id))
        assertEquals("Nowa nazwa" to setOf("ir"), lists().single().run { name to verbIds })
        saved.setInList(id, "ir", false)
        assertEquals("An empty list stays", emptySet<String>(), lists().single().verbIds)
        saved.deleteList(id)
        assertEquals(0, lists().size)
    }

    @Test
    fun whatCannotBeReadHidesNothingElse() = runBlocking {
        saved.saveSet("Dobry", filter)
        saved.saveList("Dobra", listOf("tener"))
        db.execute("INSERT INTO saved_sets VALUES ('bad', 'Zły', '{', 'LATER', 7, 0)")
        db.execute("INSERT INTO verb_lists VALUES ('bad', 'Zła', '{', 0)")
        assertEquals(listOf("Dobry", "Zły"), sets().map { it.name })
        assertNotNull(sets().first().filter)
        assertEquals(listOf(null, null, null), sets().last().run { listOf(filter, answerMethod, questionCount) })
        saved.setInList("bad", "ir", true)
        assertEquals("Left as it was", 1, db.long("SELECT COUNT(*) FROM verb_lists WHERE verbIdsJson = '{'"))
    }

    private fun stored() = db.database.openHelper.readableDatabase.query("SELECT verbIdsJson FROM verb_lists").use {
        it.moveToFirst()
        it.getString(0)
    }
}
