package io.github.maershal.spanigation.data.library

import io.github.maershal.spanigation.data.db.SavedSetEntity
import io.github.maershal.spanigation.data.db.SavedSetsDao
import io.github.maershal.spanigation.data.db.VerbListEntity
import io.github.maershal.spanigation.data.learning.FilterSnapshot
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.SavedSet
import io.github.maershal.spanigation.domain.library.SavedSetsRepository
import io.github.maershal.spanigation.domain.library.VerbList
import io.github.maershal.spanigation.domain.library.savedName
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.domain.settings.Settings
import java.time.Clock
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

class RoomSavedSetsRepository(private val dao: SavedSetsDao, private val clock: Clock) : SavedSetsRepository {
    override val sets: Flow<List<SavedSet>> = dao.sets().map { rows -> rows.map { it.toDomain() } }

    override val lists: Flow<List<VerbList>> = dao.lists().map { rows ->
        rows.map { VerbList(it.id, it.name, verbIdsOrNull(it).orEmpty().toSet(), Instant.ofEpochMilli(it.updatedAt)) }
    }

    override suspend fun saveSet(
        name: String,
        filter: FormFilter,
        answerMethod: AnswerMethod?,
        questionCount: Int?,
        id: String?,
    ): String? {
        val stored = savedName(name) ?: return null
        val row = SavedSetEntity(
            id = id ?: newId(),
            name = stored,
            filterJson = FilterSnapshot.encode(SessionFilter(filter)),
            answerMethod = answerMethod?.name,
            questionCount = questionCount,
            updatedAt = clock.millis(),
        )
        dao.putSet(row)
        return row.id
    }

    override suspend fun renameSet(id: String, name: String): Boolean {
        dao.updateSetName(id, savedName(name) ?: return false, clock.millis())
        return true
    }

    override suspend fun deleteSet(id: String) = dao.deleteSet(id)

    override suspend fun saveList(name: String, verbIds: Collection<String>, id: String?): String? {
        val row = VerbListEntity(id ?: newId(), savedName(name) ?: return null, encoded(verbIds), clock.millis())
        dao.putList(row)
        return row.id
    }

    override suspend fun setInList(listId: String, verbId: String, isIn: Boolean) = dao.changeList(listId) { row ->
        // A list that cannot be read is left alone rather than replaced by one verb.
        val before = verbIdsOrNull(row)
        if (before == null || (verbId in before) == isIn) return@changeList null
        row.copy(verbIdsJson = encoded(if (isIn) before + verbId else before - verbId), updatedAt = clock.millis())
    }

    override suspend fun deleteList(id: String) = dao.deleteList(id)

    private fun newId() = UUID.randomUUID().toString()

    private fun encoded(verbIds: Collection<String>) = Json.encodeToString(verbIds.distinct().sorted())

    private fun verbIdsOrNull(row: VerbListEntity): List<String>? = try {
        Json.decodeFromString<List<String>>(row.verbIdsJson)
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun SavedSetEntity.toDomain() = SavedSet(
        id = id,
        name = name,
        filter = FilterSnapshot.decodeOrNull(filterJson)?.forms,
        answerMethod = AnswerMethod.entries.find { it.name == answerMethod },
        questionCount = questionCount?.takeIf { it in Settings.ROUND_SIZES },
        updatedAt = Instant.ofEpochMilli(updatedAt),
    )
}
