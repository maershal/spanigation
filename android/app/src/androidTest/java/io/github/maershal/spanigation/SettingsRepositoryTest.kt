package io.github.maershal.spanigation

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.maershal.spanigation.data.settings.DataStoreSettingsRepository
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.domain.settings.Settings
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import io.github.maershal.spanigation.domain.settings.ThemeChoice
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
class SettingsRepositoryTest {
    private val file = File(
        InstrumentationRegistry.getInstrumentation().targetContext.cacheDir,
        "test-settings.preferences_pb",
    )

    @Before
    @After
    fun deleteFile() {
        file.delete()
    }

    @Test
    fun settingsSurviveReopeningTheFile() {
        withRepository {
            assertEquals(Settings(ThemeChoice.SYSTEM, AnswerMethod.IN_MIND), it.settings.first())
            it.setTheme(ThemeChoice.DARK)
            it.setAnswerMethod(AnswerMethod.TYPED)
        }
        withRepository {
            assertEquals(Settings(ThemeChoice.DARK, AnswerMethod.TYPED), it.settings.first())
        }
    }

    @Test
    fun damagedFileFallsBackToDefaults() {
        file.writeBytes(byteArrayOf(1, 2, 3, 4))
        withRepository { assertEquals(Settings(), it.settings.first()) }
    }

    /** Cancelling the scope releases the file, so the next repository really reads it from disk. */
    private fun withRepository(block: suspend (SettingsRepository) -> Unit) = runBlocking {
        val job = Job()
        block(DataStoreSettingsRepository(DataStoreSettingsRepository.createStore(CoroutineScope(Dispatchers.IO + job)) { file }))
        job.cancelAndJoin()
    }
}
