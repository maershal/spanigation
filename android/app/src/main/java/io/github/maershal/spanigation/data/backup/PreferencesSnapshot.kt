package io.github.maershal.spanigation.data.backup

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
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
