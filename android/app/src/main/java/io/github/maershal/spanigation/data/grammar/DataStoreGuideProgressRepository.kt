package io.github.maershal.spanigation.data.grammar

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringSetPreferencesKey
import io.github.maershal.spanigation.data.backup.replaceAllPreferences
import io.github.maershal.spanigation.data.backup.snapshotPreferences
import io.github.maershal.spanigation.domain.backup.SettingsSnapshot
import io.github.maershal.spanigation.domain.backup.StoredPreference
import io.github.maershal.spanigation.domain.grammar.GuideProgressRepository
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** IDs of guides that no longer exist may stay in the [store]. They do no harm. */
class DataStoreGuideProgressRepository(
    private val store: DataStore<Preferences>,
) : GuideProgressRepository, SettingsSnapshot {
    override val readIds: Flow<Set<String>> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it[READ_IDS].orEmpty() }

    override suspend fun setRead(guideId: String, isRead: Boolean) {
        store.edit { stored ->
            val current = stored[READ_IDS].orEmpty()
            stored[READ_IDS] = if (isRead) current + guideId else current - guideId
        }
    }

    override suspend fun snapshot(): Map<String, StoredPreference> = snapshotPreferences(store)

    override suspend fun replaceAll(values: Map<String, StoredPreference>) = replaceAllPreferences(store, values)

    private companion object {
        val READ_IDS = stringSetPreferencesKey("read_ids")
    }
}
