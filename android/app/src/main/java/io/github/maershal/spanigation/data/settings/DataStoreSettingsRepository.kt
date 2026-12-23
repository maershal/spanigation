package io.github.maershal.spanigation.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.maershal.spanigation.data.learning.FilterSnapshot
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.VerbOrder
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.domain.settings.Settings
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import io.github.maershal.spanigation.domain.settings.ThemeChoice
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** Preferences only. Cards, sessions and results belong in Room. Missing or unknown values mean defaults. */
class DataStoreSettingsRepository(private val store: DataStore<Preferences>) : SettingsRepository {
    override val settings: Flow<Settings> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { stored ->
            val defaults = Settings()
            Settings(
                theme = ThemeChoice.entries.find { it.name == stored[THEME] } ?: defaults.theme,
                answerMethod = AnswerMethod.entries.find { it.name == stored[ANSWER_METHOD] } ?: defaults.answerMethod,
                practiceSet = stored[PRACTICE_SET]?.let(::readSet) ?: defaults.practiceSet,
                verbOrder = VerbOrder.entries.find { it.name == stored[VERB_ORDER] } ?: defaults.verbOrder,
            )
        }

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

    /** Null for a text that cannot be read, e.g. one naming a tense this version does not know. */
    private fun readSet(text: String): FormFilter? = try {
        FilterSnapshot.decode(text).forms
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: IllegalStateException) {
        null
    }

    companion object {
        private val THEME = stringPreferencesKey("theme")
        private val ANSWER_METHOD = stringPreferencesKey("answer_method")
        private val PRACTICE_SET = stringPreferencesKey("practice_set")
        private val VERB_ORDER = stringPreferencesKey("verb_order")

        /** Create one store per file; DataStore refuses to open the same file twice. */
        fun createStore(scope: CoroutineScope, file: () -> File): DataStore<Preferences> =
            PreferenceDataStoreFactory.create(
                // Losing two preferences is better than refusing to start.
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = scope,
                produceFile = file,
            )
    }
}
