package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.domain.content.looksTheSame
import io.github.maershal.spanigation.domain.learning.Draft
import io.github.maershal.spanigation.domain.learning.DraftKeeper
import io.github.maershal.spanigation.domain.learning.OccurrenceKey
import io.github.maershal.spanigation.domain.learning.UnsavedDraft
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DraftKeeperTest {
    private val question = OccurrenceKey("round", 0)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stored = mutableListOf<Pair<OccurrenceKey, Draft>>()
    private var write: suspend (Draft) -> Boolean = { true }
    private val keeper = DraftKeeper({ key, draft -> write(draft).also { if (it) stored += key to draft } }, scope)

    @Test
    fun textCountsAsStoredOnlyAfterTheWrite() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        write = { gate.await(); true }
        keeper.edit(question, Draft("ha", 2, 1))
        assertEquals(UnsavedDraft(question, Draft("ha", 2, 1)), keeper.unsaved.value)
        gate.complete(Unit)
        assertTrue(keeper.save())
        assertNull(keeper.unsaved.value)
        assertEquals(listOf(question to Draft("ha", 2, 1)), stored)
    }

    @Test
    fun newestTextIsStoredLastEvenWhenTypedDuringAWrite() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        write = { started.complete(Unit); gate.await(); true }
        keeper.edit(question, Draft("h", 1, 1))
        started.await()
        keeper.edit(question, Draft("ha", 2, 2))
        keeper.edit(question, Draft("hab", 3, 3))
        gate.complete(Unit)
        assertTrue(keeper.save())
        assertEquals("One at a time, the text in between is not needed", listOf(1L, 3L), stored.map { it.second.version })
        assertNull(keeper.unsaved.value)
    }

    @Test
    fun brokenWriteKeepsTheTextUntilARetrySucceeds() = runBlocking {
        write = { throw IOException("test") }
        val draft = Draft("habl", 4, 1)
        keeper.edit(question, draft)
        assertFalse(keeper.save())
        assertEquals(UnsavedDraft(question, draft, failed = true), keeper.unsaved.value)

        keeper.edit(question, Draft("hablé", 5, 2))
        assertTrue("The notice must not blink with every key", keeper.unsaved.value!!.failed)
        settle()
        write = { true }
        keeper.retry(question.copy(position = 1))
        settle()
        assertEquals("Another question", emptyList<Any>(), stored)
        keeper.retry(question)
        settle()
        assertEquals(listOf(question to Draft("hablé", 5, 2)), stored)
        assertNull(keeper.unsaved.value)
    }

    @Test
    fun refusedTextIsNotAFailure() = runBlocking {
        write = { false }
        keeper.edit(question, Draft("late", 4, 1))
        assertTrue(keeper.save())
        assertNull(keeper.unsaved.value)
        assertEquals(emptyList<Any>(), stored)
    }

    @Test
    fun writeOutlivesTheScreenThatWaitsForIt() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        write = { started.complete(Unit); gate.await(); true }
        keeper.edit(question, Draft("ha", 2, 1))
        val screen = launch(Dispatchers.IO) { keeper.save() }
        started.await()
        screen.cancelAndJoin()
        gate.complete(Unit)
        settle()
        assertEquals(1, stored.size)
    }

    @Test
    fun textOfAnAnsweredQuestionIsForgotten() = runBlocking {
        write = { throw IOException("test") }
        keeper.edit(question, Draft("ha", 2, 1))
        assertFalse(keeper.save())
        keeper.forgetOthers(question)
        assertEquals("ha", keeper.unsaved.value?.draft?.text)
        keeper.forgetOthers(null)
        assertNull(keeper.unsaved.value)
    }

    @Test
    fun onlyVisibleDifferencesCount() {
        assertTrue(looksTheSame("  habéis \t vuelto ", "habéis vuelto"))
        assertTrue("Composed and decomposed accent", looksTheSame("comi\u0301", "comí"))
        assertFalse(looksTheSame("APRENDISTE", "aprendiste"))
        assertFalse(looksTheSame("fuese", "fuera"))
        assertFalse(looksTheSame("comi", "comí"))
    }

    private suspend fun settle() = scope.coroutineContext.job.children.forEach { it.join() }
}
