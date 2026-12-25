package io.github.maershal.spanigation.data.backup

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import io.github.maershal.spanigation.domain.backup.StoredPreference
import kotlinx.coroutines.flow.first

/** Reads every key, also one that this code has never heard of, but refuses a type that a backup cannot hold. */
internal suspend fun snapshotPreferences(store: DataStore<Preferences>): Map<String, StoredPreference> =
    store.data.first().asMap().entries.associate { (key, value) -> key.name to stored(value) }

private fun stored(value: Any): StoredPreference = when (value) {
    is String -> StoredPreference.StringValue(value)
    is Boolean -> StoredPreference.BooleanValue(value)
    is Int -> StoredPreference.IntValue(value)
    is Long -> StoredPreference.LongValue(value)
    is Float -> StoredPreference.FloatValue(value)
    is Double -> StoredPreference.DoubleValue(value)
    is Set<*> -> StoredPreference.StringSetValue(value.mapTo(mutableSetOf()) { it as String })
    else -> error("A backup cannot hold a preference of type ${value.javaClass.simpleName}")
}

/** The other direction of [snapshotPreferences], in one write. Keys that are not in [values] disappear. */
internal suspend fun replaceAllPreferences(store: DataStore<Preferences>, values: Map<String, StoredPreference>) {
    store.edit {
        it.clear()
        it.putAll(values)
    }
}

internal fun MutablePreferences.putAll(values: Map<String, StoredPreference>) {
    for ((name, preference) in values) {
        when (preference) {
            is StoredPreference.StringValue -> this[stringPreferencesKey(name)] = preference.value
            is StoredPreference.BooleanValue -> this[booleanPreferencesKey(name)] = preference.value
            is StoredPreference.IntValue -> this[intPreferencesKey(name)] = preference.value
            is StoredPreference.LongValue -> this[longPreferencesKey(name)] = preference.value
            is StoredPreference.FloatValue -> this[floatPreferencesKey(name)] = preference.value
            is StoredPreference.DoubleValue -> this[doublePreferencesKey(name)] = preference.value
            is StoredPreference.StringSetValue -> this[stringSetPreferencesKey(name)] = preference.value
        }
    }
}
