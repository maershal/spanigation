package io.github.maershal.spanigation.data.exercises

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.maershal.spanigation.domain.exercises.CellPos
import io.github.maershal.spanigation.domain.exercises.CrosswordDirection
import io.github.maershal.spanigation.domain.exercises.CrosswordMark
import io.github.maershal.spanigation.domain.exercises.CrosswordMistake
import io.github.maershal.spanigation.domain.exercises.CrosswordPlace
import io.github.maershal.spanigation.domain.exercises.CrosswordRepository
import io.github.maershal.spanigation.domain.exercises.CrosswordSlot
import io.github.maershal.spanigation.domain.exercises.DailyCrossword
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One JSON text in a [store] of its own. Deliberately no `SettingsSnapshot`, so the private backup does not take it. */
class DataStoreCrosswordRepository(private val store: DataStore<Preferences>) : CrosswordRepository {
    override val daily: Flow<DailyCrossword?> = store.data.map { read(it) }.catch { if (it is IOException) emit(null) else throw it }

    override suspend fun load(): DailyCrossword? = daily.first()

    private fun read(kept: Preferences): DailyCrossword? = try {
        kept[DAILY]?.let { JSON.decodeFromString<DailyDto>(it).toDomain() }
    } catch (_: IllegalArgumentException) {
        // Also what the parser of JSON throws.
        null
    }

    override suspend fun save(daily: DailyCrossword) {
        store.edit { it[DAILY] = JSON.encodeToString(DailyDto.of(daily)) }
    }

    private companion object {
        val DAILY = stringPreferencesKey("daily")
        val JSON = Json { ignoreUnknownKeys = true }
    }
}

@Serializable
private data class DailyDto(
    val epochDay: Long,
    val words: List<WordDto>,
    val shownCells: List<CellDto>,
    /** Kinds of mistakes by form ID, never what was typed. */
    val mistakeFormIds: Map<String, String>,
) {
    fun toDomain() = DailyCrossword(
        epochDay = epochDay,
        layout = words.map { CrosswordSlot(it.formId, CrosswordPlace(it.row, it.column, CrosswordDirection.valueOf(it.direction))) },
        rightWords = words.withIndex().filter { it.value.right != null }
            .associate { (index, word) -> index to CrosswordMark.valueOf(checkNotNull(word.right)) },
        shownCells = shownCells.mapTo(mutableSetOf()) { CellPos(it.row, it.column) },
        mistakes = mistakeFormIds.mapValues { CrosswordMistake.valueOf(it.value) },
    )

    companion object {
        fun of(daily: DailyCrossword) = DailyDto(
            epochDay = daily.epochDay,
            words = daily.layout.mapIndexed { index, slot ->
                WordDto(slot.formId, slot.place.row, slot.place.column, slot.place.direction.name, daily.rightWords[index]?.name)
            },
            shownCells = daily.shownCells.map { CellDto(it.row, it.column) },
            mistakeFormIds = daily.mistakes.mapValues { it.value.name },
        )
    }
}

/** [right] is how a word that is right got there, and null for any other, so it never tells that a wrong one was typed. */
@Serializable
private data class WordDto(val formId: String, val row: Int, val column: Int, val direction: String, val right: String? = null)

@Serializable
private data class CellDto(val row: Int, val column: Int)
