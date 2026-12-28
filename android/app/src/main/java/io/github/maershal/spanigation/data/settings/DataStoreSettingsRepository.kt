package io.github.maershal.spanigation.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.maershal.spanigation.data.backup.replaceAllPreferences
import io.github.maershal.spanigation.data.backup.snapshotPreferences
import io.github.maershal.spanigation.data.learning.FilterSnapshot
import io.github.maershal.spanigation.domain.backup.SettingsSnapshot
import io.github.maershal.spanigation.domain.backup.StoredPreference
import io.github.maershal.spanigation.domain.learning.SessionFilter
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
import java.io.IOException
import java.time.LocalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** Preferences only. Cards, sessions and results belong in Room. Missing or unknown values mean defaults. */
class DataStoreSettingsRepository(private val store: DataStore<Preferences>) : SettingsRepository, SettingsSnapshot {
    override val settings: Flow<Settings> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map(::settingsOf)

    override suspend fun setTheme(theme: ThemeChoice) {
        store.edit { it[THEME] = theme.name }
    }

    override suspend fun setAnswerMethod(method: AnswerMethod) {
        store.edit { it[ANSWER_METHOD] = method.name }
    }

    override suspend fun setPracticeSet(set: FormFilter) {
        store.edit { it[PRACTICE_SET] = FilterSnapshot.encode(SessionFilter(set)) }
    }

    override suspend fun setVerbOrder(order: VerbOrder) {
        store.edit { it[VERB_ORDER] = order.name }
    }

    override suspend fun setVerbLayout(layout: VerbLayout) {
        store.edit { it[VERB_LAYOUT] = layout.name }
    }

    override suspend fun setHideTranslation(isHidden: Boolean) {
        store.edit { it[HIDE_TRANSLATION] = isHidden }
    }

    override suspend fun setAccentPolicy(policy: AccentPolicy) {
        store.edit { it[ACCENT_POLICY] = policy.name }
    }

    override suspend fun setSpeechRate(rate: Float) {
        store.edit { it[SPEECH_RATE] = rate }
    }

    override suspend fun setAutoPlayTts(isOn: Boolean) {
        store.edit { it[AUTO_PLAY_TTS] = isOn }
    }

    override suspend fun setRoundSize(size: Int) {
        store.edit { it[ROUND_SIZE] = size }
    }

    override suspend fun setNewPerDay(limit: Int?) {
        store.edit { it[NEW_PER_DAY] = limit ?: NO_LIMIT }
    }

    override suspend fun setDailyGoal(goal: Int) {
        store.edit { it[DAILY_GOAL] = goal }
    }

    override suspend fun setReminder(reminder: Reminder) {
        store.edit {
            it[REMINDER_ON] = reminder.isOn
            it[REMINDER_MINUTE] = reminder.time.hour * 60 + reminder.time.minute
        }
    }

    override suspend fun setEffects(isOn: Boolean) {
        store.edit { it[EFFECTS] = isOn }
    }

    override suspend fun snapshot(): Map<String, StoredPreference> = snapshotPreferences(store)

    override suspend fun replaceAll(values: Map<String, StoredPreference>) = replaceAllPreferences(store, values)

    companion object {
        /** Fails with a [ClassCastException] when a known key holds another type, which only a foreign file can do. */
        internal fun settingsOf(stored: Preferences): Settings {
            val defaults = Settings()
            return Settings(
                theme = ThemeChoice.entries.find { it.name == stored[THEME] } ?: defaults.theme,
                answerMethod = AnswerMethod.entries.find { it.name == stored[ANSWER_METHOD] } ?: defaults.answerMethod,
                practiceSet = stored[PRACTICE_SET]?.let(FilterSnapshot::decodeOrNull)?.forms ?: defaults.practiceSet,
                verbOrder = VerbOrder.entries.find { it.name == stored[VERB_ORDER] } ?: defaults.verbOrder,
                hideTranslation = stored[HIDE_TRANSLATION] ?: defaults.hideTranslation,
                accentPolicy = AccentPolicy.entries.find { it.name == stored[ACCENT_POLICY] } ?: defaults.accentPolicy,
                speechRate = stored[SPEECH_RATE]?.takeIf { it in Settings.SPEECH_RATES } ?: defaults.speechRate,
                autoPlayTts = stored[AUTO_PLAY_TTS] ?: defaults.autoPlayTts,
                verbLayout = VerbLayout.entries.find { it.name == stored[VERB_LAYOUT] } ?: defaults.verbLayout,
                roundSize = stored[ROUND_SIZE]?.takeIf { it in Settings.ROUND_SIZES } ?: defaults.roundSize,
                newPerDay = when (val limit = stored[NEW_PER_DAY]) {
                    null -> defaults.newPerDay
                    NO_LIMIT -> null
                    in Settings.NEW_PER_DAY -> limit
                    else -> defaults.newPerDay
                },
                dailyGoal = stored[DAILY_GOAL]?.takeIf { it in Settings.DAILY_GOALS } ?: defaults.dailyGoal,
                reminder = Reminder(
                    isOn = stored[REMINDER_ON] ?: defaults.reminder.isOn,
                    time = stored[REMINDER_MINUTE]?.takeIf { it in 0 until MINUTES_IN_DAY }
                        ?.let { LocalTime.of(it / 60, it % 60) } ?: defaults.reminder.time,
                ),
                effects = stored[EFFECTS] ?: defaults.effects,
            )
        }

        private val THEME = stringPreferencesKey("theme")
        private val ANSWER_METHOD = stringPreferencesKey("answer_method")
        private val PRACTICE_SET = stringPreferencesKey("practice_set")
        private val VERB_ORDER = stringPreferencesKey("verb_order")
        private val VERB_LAYOUT = stringPreferencesKey("verb_layout")
        private val HIDE_TRANSLATION = booleanPreferencesKey("hide_translation")
        private val ACCENT_POLICY = stringPreferencesKey("accent_policy")
        private val SPEECH_RATE = floatPreferencesKey("speech_rate")
        private val AUTO_PLAY_TTS = booleanPreferencesKey("auto_play_tts")
        private val ROUND_SIZE = intPreferencesKey("round_size")
        private val NEW_PER_DAY = intPreferencesKey("new_per_day")

        /** Stored instead of a number, because a missing key means the default. */
        private const val NO_LIMIT = 0
        private val DAILY_GOAL = intPreferencesKey("daily_goal")
        private val EFFECTS = booleanPreferencesKey("effects")
        private val REMINDER_ON = booleanPreferencesKey("reminder_on")

        /** Counted from midnight. */
        private val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        private const val MINUTES_IN_DAY = 24 * 60

        /** Create one store per file; DataStore refuses to open the same file twice. */
        fun createStore(scope: CoroutineScope, file: () -> File): DataStore<Preferences> =
            PreferenceDataStoreFactory.create(
                // Losing four preferences is better than refusing to start.
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = scope,
                produceFile = file,
            )
    }
}
