package io.github.maershal.spanigation.crossword

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.maershal.spanigation.data.exercises.DataStoreCrosswordRepository
import io.github.maershal.spanigation.data.settings.DataStoreSettingsRepository
import io.github.maershal.spanigation.domain.exercises.CellPos
import io.github.maershal.spanigation.domain.exercises.CrosswordDirection
import io.github.maershal.spanigation.domain.exercises.CrosswordMark
import io.github.maershal.spanigation.domain.exercises.CrosswordMistake
import io.github.maershal.spanigation.domain.exercises.CrosswordPlace
import io.github.maershal.spanigation.domain.exercises.CrosswordSlot
import io.github.maershal.spanigation.domain.exercises.DailyCrossword
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DataStoreCrosswordRepositoryTest {
    private val file = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "test-verb-crossword.preferences_pb")

    @Before
    @After
    fun deleteFile() {
        file.delete()
    }

    @Test
    fun boardSurvivesReopeningTheFile() {
        withStore { _, repository ->
            assertNull(repository.load())
            repository.save(KEPT)
        }
        withStore { _, repository ->
            assertEquals(KEPT, repository.load())
            repository.save(KEPT.copy(epochDay = 20_814))
        }
        withStore { _, repository -> assertEquals(KEPT.copy(epochDay = 20_814), repository.load()) }
    }

    @Test
    fun brokenTextMeansThatNothingIsKept() {
        val broken = listOf(
            "{", "[]", "{\"epochDay\":1}", VALID.replace("ACROSS", "UP"), VALID.replace("\"RIGHT\"", "\"OTHER\""), VALID.replace("ACCENT", "OTHER"),
        )
        for (text in broken) {
            withStore { store, repository ->
                store.edit { it[stringPreferencesKey("daily")] = text }
                assertNull(text, repository.load())
            }
        }
        withStore { store, repository ->
            store.edit { it[stringPreferencesKey("daily")] = VALID }
            assertEquals(mapOf(0 to CrosswordMark.RIGHT), repository.load()?.rightWords)
        }
    }

    @Test
    fun brokenFileMeansThatNothingIsKept() {
        file.writeText("not a file of preferences")
        withStore { _, repository ->
            assertNull(repository.load())
            repository.save(KEPT)
            assertEquals(KEPT, repository.load())
        }
    }

    /** DataStore allows one open store per file, so each one is closed before the next is made. */
    private fun withStore(action: suspend (DataStore<Preferences>, DataStoreCrosswordRepository) -> Unit) = runBlocking {
        val job = Job()
        val store = DataStoreSettingsRepository.createStore(CoroutineScope(Dispatchers.IO + job)) { file }
        action(store, DataStoreCrosswordRepository(store))
        job.cancelAndJoin()
    }

    private companion object {
        val KEPT = DailyCrossword(
            epochDay = 20_815,
            layout = listOf(
                CrosswordSlot("comer.pret.1sg", CrosswordPlace(4, 2, CrosswordDirection.ACROSS)),
                CrosswordSlot("ser.pres.1sg", CrosswordPlace(3, 3, CrosswordDirection.DOWN)),
            ),
            rightWords = mapOf(1 to CrosswordMark.SHOWN), shownCells = setOf(CellPos(4, 2)),
            mistakes = mapOf("ser.pres.1sg" to CrosswordMistake.SHOWN),
        )
        const val VALID = """{"epochDay":1,"words":[{"formId":"ser.pres.1sg","row":0,"column":1,"direction":"ACROSS","right":"RIGHT"}],
            "shownCells":[{"row":0,"column":1}],"mistakeFormIds":{"ser.pres.1sg":"ACCENT"}}"""
    }
}
