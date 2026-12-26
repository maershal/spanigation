package io.github.maershal.spanigation.sudoku

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.maershal.spanigation.data.exercises.DataStoreVerbSudokuRepository
import io.github.maershal.spanigation.data.settings.DataStoreSettingsRepository
import io.github.maershal.spanigation.domain.exercises.CellPos
import io.github.maershal.spanigation.domain.exercises.DailySudokuProgress
import io.github.maershal.spanigation.domain.exercises.SudokuMistake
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
class DataStoreVerbSudokuRepositoryTest {
    private val file = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "test-verb-sudoku.preferences_pb")

    @Before
    @After
    fun deleteFile() {
        file.delete()
    }

    @Test
    fun progressSurvivesReopeningTheFile() {
        withStore { _, repository ->
            assertNull(repository.load())
            repository.save(PROGRESS)
        }
        withStore { _, repository ->
            assertEquals(PROGRESS, repository.load())
            repository.save(PROGRESS.copy(epochDay = 20_814, isFinished = true))
        }
        withStore { _, repository -> assertEquals(PROGRESS.copy(epochDay = 20_814, isFinished = true), repository.load()) }
    }

    @Test
    fun brokenTextMeansThatNothingIsKept() {
        for (text in listOf("{", "[]", "{\"epochDay\":1}", VALID.replace("0,1", "0"), VALID.replace("0,1", "a,b"), VALID.replace("ACCENT", "OTHER"))) {
            withStore { store, repository ->
                store.edit { it[stringPreferencesKey("daily")] = text }
                assertNull(text, repository.load())
            }
        }
        withStore { store, repository ->
            store.edit { it[stringPreferencesKey("daily")] = VALID }
            assertEquals(setOf(CellPos(0, 1)), repository.load()?.solvedCells)
        }
    }

    @Test
    fun brokenFileMeansThatNothingIsKept() {
        file.writeText("not a file of preferences")
        withStore { _, repository ->
            assertNull(repository.load())
            repository.save(PROGRESS)
            assertEquals(PROGRESS, repository.load())
        }
    }

    /** DataStore allows one open store per file, so each one is closed before the next is made. */
    private fun withStore(action: suspend (DataStore<Preferences>, DataStoreVerbSudokuRepository) -> Unit) = runBlocking {
        val job = Job()
        val store = DataStoreSettingsRepository.createStore(CoroutineScope(Dispatchers.IO + job)) { file }
        action(store, DataStoreVerbSudokuRepository(store))
        job.cancelAndJoin()
    }

    private companion object {
        val PROGRESS = DailySudokuProgress(
            epochDay = 20_813, boardId = "MIXED|comer:ind.pret:1", revealedRows = setOf(2), revealedColumns = setOf(0, 1),
            revealedCells = setOf(CellPos(5, 2)), solvedCells = setOf(CellPos(0, 0), CellPos(3, 1)),
            mistakes = mapOf("comer.pret.1sg" to SudokuMistake.ACCENT, "comer.pret.3pl" to SudokuMistake.SHOWN),
            elapsedSeconds = 102, penaltySeconds = 120,
        )
        const val VALID = """{"epochDay":1,"boardId":"b","revealedRows":[],"revealedCols":[],"revealedCells":[],"solvedCells":["0,1"],
            "mistakeFormIds":{"comer.pret.1sg":"ACCENT"},"elapsedSeconds":1,"penaltySeconds":0,"status":"IN_PROGRESS"}"""
    }
}
