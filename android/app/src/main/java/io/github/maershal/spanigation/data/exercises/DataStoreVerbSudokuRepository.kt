package io.github.maershal.spanigation.data.exercises

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.maershal.spanigation.domain.exercises.CellPos
import io.github.maershal.spanigation.domain.exercises.DailySudokuProgress
import io.github.maershal.spanigation.domain.exercises.SudokuMistake
import io.github.maershal.spanigation.domain.exercises.VerbSudokuRepository
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One JSON text in a [store] of its own. Deliberately no `SettingsSnapshot`, so the private backup does not take it. */
class DataStoreVerbSudokuRepository(private val store: DataStore<Preferences>) : VerbSudokuRepository {
    override val progress: Flow<DailySudokuProgress?> = store.data.map { read(it) }.catch { if (it is IOException) emit(null) else throw it }

    override suspend fun load(): DailySudokuProgress? = progress.first()

    private fun read(kept: Preferences): DailySudokuProgress? = try {
        kept[DAILY]?.let { JSON.decodeFromString<ProgressDto>(it).toDomain() }
    } catch (_: IllegalArgumentException) {
        // Also what the parser of JSON throws.
        null
    }

    override suspend fun save(progress: DailySudokuProgress) {
        store.edit { it[DAILY] = JSON.encodeToString(ProgressDto.of(progress)) }
    }

    private companion object {
        val DAILY = stringPreferencesKey("daily")
        val JSON = Json { ignoreUnknownKeys = true }
    }
}

@Serializable
private data class ProgressDto(
    val epochDay: Long,
    val boardId: String,
    val revealedRows: Set<Int>,
    val revealedCols: Set<Int>,
    /** Cells are written as `row,column`. */
    val revealedCells: Set<String>,
    val solvedCells: Set<String>,
    /** Kinds of mistakes by form ID, never what was typed. */
    val mistakeFormIds: Map<String, String>,
    val elapsedSeconds: Int,
    val penaltySeconds: Int,
    val status: String,
) {
    fun toDomain() = DailySudokuProgress(
        epochDay, boardId, revealedRows, revealedCols, revealedCells.toCells(), solvedCells.toCells(),
        mistakeFormIds.mapValues { SudokuMistake.valueOf(it.value) }, elapsedSeconds, penaltySeconds, status == FINISHED,
    )

    companion object {
        private const val IN_PROGRESS = "IN_PROGRESS"
        private const val FINISHED = "FINISHED"

        fun of(progress: DailySudokuProgress) = with(progress) {
            ProgressDto(
                epochDay, boardId, revealedRows, revealedColumns, revealedCells.toTexts(), solvedCells.toTexts(),
                mistakes.mapValues { it.value.name }, elapsedSeconds, penaltySeconds, if (isFinished) FINISHED else IN_PROGRESS,
            )
        }

        private fun Set<CellPos>.toTexts() = mapTo(mutableSetOf()) { "${it.row},${it.column}" }

        private fun Set<String>.toCells() = mapTo(mutableSetOf()) { text ->
            val parts = text.split(',').map(String::toInt)
            require(parts.size == 2) { "Not a cell" }
            CellPos(parts[0], parts[1])
        }
    }
}
