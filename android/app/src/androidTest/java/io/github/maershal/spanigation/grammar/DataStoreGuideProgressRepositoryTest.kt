package io.github.maershal.spanigation.grammar

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.maershal.spanigation.data.grammar.DataStoreGuideProgressRepository
import io.github.maershal.spanigation.data.settings.DataStoreSettingsRepository
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DataStoreGuideProgressRepositoryTest {
    private val file = File(
        InstrumentationRegistry.getInstrumentation().targetContext.cacheDir,
        "test-guide-progress.preferences_pb",
    )

    @Before
    @After
    fun deleteFile() {
        file.delete()
    }

    @Test
    fun marksSurviveReopeningTheFile() {
        withRepository {
            assertEquals(emptySet<String>(), it.readIds.first())
            it.setRead("ser-vs-estar", true)
            it.setRead("subjuntivo", true)
            it.setRead("subjuntivo", true)
        }
        withRepository {
            assertEquals(setOf("ser-vs-estar", "subjuntivo"), it.readIds.first())
            it.setRead("ser-vs-estar", false)
            it.setRead("por-vs-para", false)
        }
        withRepository { assertEquals(setOf("subjuntivo"), it.readIds.first()) }
    }

    @Test
    fun brokenFileMeansThatNothingWasRead() {
        file.writeText("not a file of preferences")
        withRepository {
            assertEquals(emptySet<String>(), it.readIds.first())
            it.setRead("subjuntivo", true)
        }
        withRepository { assertEquals(setOf("subjuntivo"), it.readIds.first()) }
    }

    /** DataStore allows one open store per file, so each one is closed before the next is made. */
    private fun withRepository(action: suspend (DataStoreGuideProgressRepository) -> Unit) = runBlocking {
        val job = Job()
        val store = DataStoreSettingsRepository.createStore(CoroutineScope(Dispatchers.IO + job)) { file }
        action(DataStoreGuideProgressRepository(store))
        job.cancelAndJoin()
    }
}
