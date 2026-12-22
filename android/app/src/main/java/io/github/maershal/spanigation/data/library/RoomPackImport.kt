package io.github.maershal.spanigation.data.library

import androidx.room.withTransaction
import io.github.maershal.spanigation.data.db.DraftEntity
import io.github.maershal.spanigation.data.db.DraftRow
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.domain.content.ContentPackReader
import io.github.maershal.spanigation.domain.content.PackResult
import io.github.maershal.spanigation.domain.library.CheckedPack
import io.github.maershal.spanigation.domain.library.ImportDraft
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.OpenedDraft
import io.github.maershal.spanigation.domain.library.PackComparer
import io.github.maershal.spanigation.domain.library.PackImport
import java.time.Clock
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class RoomPackImport(
    private val database: SpanigationDatabase,
    private val library: LibraryRepository,
    private val reader: ContentPackReader,
    private val clock: Clock,
) : PackImport {
    private val dao = database.draftDao()

    override val drafts: Flow<List<ImportDraft>> = dao.waiting().map { rows -> rows.map { it.toDomain() } }

    override suspend fun check(text: String): PackResult<CheckedPack> = withContext(Dispatchers.Default) {
        when (val parsed = reader.read(text)) {
            is PackResult.Rejected -> parsed
            is PackResult.Accepted ->
                when (val compared = PackComparer.compare(parsed.value, library.excerptFor(parsed.value))) {
                    is PackResult.Rejected -> compared
                    is PackResult.Accepted -> PackResult.Accepted(CheckedPack(text, compared.value))
                }
        }
    }

    override suspend fun save(pack: CheckedPack): ImportDraft {
        val comparison = pack.comparison
        val now = clock.instant().toEpochMilli()
        return database.withTransaction {
            val id = dao.waitingWith(comparison.packId, pack.text)
                ?.also { dao.refresh(it, comparison.baseBatchId, now) }
                ?: UUID.randomUUID().toString().also {
                    dao.insert(
                        DraftEntity(
                            id = it,
                            packId = comparison.packId,
                            titlePl = comparison.titlePl,
                            content = pack.text,
                            baseBatchId = comparison.baseBatchId,
                            createdAt = now,
                            updatedAt = now,
                        ),
                    )
                }
            ImportDraft(id, comparison.titlePl, Instant.ofEpochMilli(now))
        }
    }

    override suspend fun open(draftId: String): OpenedDraft? {
        val (row, text) = database.withTransaction { dao.waiting(draftId)?.let { it to content(draftId) } } ?: return null
        val pack = check(text)
        val isChanged = pack is PackResult.Accepted && pack.value.comparison.baseBatchId != row.baseBatchId
        return OpenedDraft(row.toDomain(), pack, isChanged)
    }

    override suspend fun reject(draftId: String) = dao.reject(draftId, clock.instant().toEpochMilli())

    private suspend fun content(id: String): String = buildString {
        var start = 1
        while (true) {
            val part = dao.contentPart(id, start, PART_LENGTH)
            append(part)
            val length = part.codePointCount(0, part.length)
            if (length < PART_LENGTH) break
            start += length
        }
    }

    private fun DraftRow.toDomain() = ImportDraft(id, titlePl, Instant.ofEpochMilli(updatedAt))

    private companion object {
        /** At most 1 MiB in UTF-8, half of the window. */
        const val PART_LENGTH = 256 * 1024
    }
}
