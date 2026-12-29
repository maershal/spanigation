package io.github.maershal.spanigation

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.maershal.spanigation.data.settings.DataStoreSettingsRepository
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.VerbOrder
import io.github.maershal.spanigation.domain.reminder.Reminder
import io.github.maershal.spanigation.domain.settings.AccentPolicy
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.domain.settings.Settings
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import io.github.maershal.spanigation.domain.settings.ThemeChoice
import io.github.maershal.spanigation.domain.settings.VerbLayout
import java.io.File
import java.time.LocalTime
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
            it.setVerbOrder(VerbOrder.FREQUENCY)
            it.setVerbLayout(VerbLayout.GRID)
        }
        withRepository {
            val stored = Settings(
                ThemeChoice.DARK, AnswerMethod.TYPED, verbOrder = VerbOrder.FREQUENCY, verbLayout = VerbLayout.GRID,
            )
            assertEquals(stored, it.settings.first())
        }
    }

    @Test
    fun practiceSetSurvivesAndAnUnreadableOneMeansNoRestriction() {
        val set = FormFilter(setOf(VerbCategory.PRESENT), setOf(Person.SECOND_PLURAL), maxRank = 100, includeUnranked = true)
        withRepository {
            it.setTheme(ThemeChoice.DARK)
            it.setPracticeSet(set)
        }
        withRepository { assertEquals(set, it.settings.first().practiceSet) }
        for (unreadable in listOf("{", """{"categories": ["ind.unknown"]}""", """{"persons": 1}""")) {
            withStore { store -> store.edit { it[stringPreferencesKey("practice_set")] = unreadable } }
            withRepository { assertEquals(Settings(theme = ThemeChoice.DARK), it.settings.first()) }
        }
    }

    @Test
    fun practiceOptionsSurviveAndUnknownValuesMeanTheUsualOnes() {
        withRepository {
            it.setHideTranslation(true)
            it.setAccentPolicy(AccentPolicy.RETRY_ONCE)
            it.setSpeechRate(0.75f)
            it.setAutoPlayTts(true)
            it.setRoundSize(30)
            it.setNewPerDay(20)
            it.setDailyGoal(50)
            it.setEffects(false)
        }
        val stored = Settings(
            hideTranslation = true, accentPolicy = AccentPolicy.RETRY_ONCE, speechRate = 0.75f, autoPlayTts = true, roundSize = 30,
            dailyGoal = 50, newPerDay = 20, effects = false,
        )
        withRepository { assertEquals(stored, it.settings.first()) }
        withStore { store ->
            store.edit {
                it[stringPreferencesKey("accent_policy")] = "UNKNOWN"
                it[floatPreferencesKey("speech_rate")] = 9f
                it[intPreferencesKey("round_size")] = 1000
                it[intPreferencesKey("new_per_day")] = 7
                it[intPreferencesKey("daily_goal")] = 7
            }
        }
        withRepository { assertEquals(Settings(hideTranslation = true, autoPlayTts = true, effects = false), it.settings.first()) }
    }

    @Test
    fun newFormsWithoutALimitAreNotTakenForAMissingChoice() {
        withRepository { assertEquals(10, it.settings.first().newPerDay) }
        withRepository { it.setNewPerDay(null) }
        withRepository { assertEquals(Settings(newPerDay = null), it.settings.first()) }
    }

    @Test
    fun reminderSurvivesAndAnImpossibleTimeMeansTheUsualOne() {
        val reminder = Reminder(isOn = true, time = LocalTime.of(7, 5))
        withRepository { it.setReminder(reminder) }
        withRepository { assertEquals(Settings(reminder = reminder), it.settings.first()) }
        withStore { store -> store.edit { it[intPreferencesKey("reminder_minute")] = 24 * 60 } }
        withRepository { assertEquals(Reminder(isOn = true), it.settings.first().reminder) }
    }

    @Test
    fun damagedFileFallsBackToDefaults() {
        file.writeBytes(byteArrayOf(1, 2, 3, 4))
        withRepository { assertEquals(Settings(), it.settings.first()) }
    }

    /** Cancelling the scope releases the file, so the next repository really reads it from disk. */
    private fun withRepository(block: suspend (SettingsRepository) -> Unit) =
        withStore { block(DataStoreSettingsRepository(it)) }

    private fun withStore(block: suspend (DataStore<Preferences>) -> Unit) = runBlocking {
        val job = Job()
        block(DataStoreSettingsRepository.createStore(CoroutineScope(Dispatchers.IO + job)) { file })
        job.cancelAndJoin()
    }
}
