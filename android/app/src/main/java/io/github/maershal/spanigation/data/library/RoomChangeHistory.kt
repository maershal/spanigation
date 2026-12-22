package io.github.maershal.spanigation.data.library

import androidx.room.withTransaction
import io.github.maershal.spanigation.data.content.readSnapshot
import io.github.maershal.spanigation.data.db.BatchOrigin
import io.github.maershal.spanigation.data.db.ImportBatchEntity
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.domain.library.ChangeHistory
import io.github.maershal.spanigation.domain.library.LibraryChange
import io.github.maershal.spanigation.domain.library.LoggedRecord
import io.github.maershal.spanigation.domain.library.RecordType
import io.github.maershal.spanigation.domain.library.UndoCounts
import io.github.maershal.spanigation.domain.library.UndoPlanner
import io.github.maershal.spanigation.domain.library.UndoPreview
import io.github.maershal.spanigation.domain.library.UndoResult
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class RoomChangeHistory(private val database: SpanigationDatabase, private val clock: Clock) : ChangeHistory {
    private val dao = database.changeLogDao()

    override val undoable: Flow<List<LibraryChange>> = dao.undoable().map { rows -> rows.map { it.toDomain() } }

    override suspend fun preview(batchId: Long): UndoPreview? = withContext(Dispatchers.Default) {
        database.withTransaction { previewNow(batchId) }
    }

    override suspend fun undo(seen: UndoPreview): UndoResult = withContext(Dispatchers.Default) {
        val batchId = seen.change.batchId
        database.withTransaction {
            // First of all: a repeated command must not reach any other change.
            if (dao.isReverted(batchId)) return@withTransaction undone(batchId)
            // Worked out from scratch in this transaction, with the present revisions.
            val now = checkNotNull(previewNow(batchId)) { "Not a change that can be undone" }
            if (now != seen || !now.isAllowed) return@withTransaction UndoResult.NotUndone(now)
            PlanWriter(database).undo(batchId, now.plan)
            check(dao.markReverted(batchId, clock.millis()) == 1)
            undone(batchId)
        }
    }

    /** Call it in a transaction. */
    private suspend fun previewNow(batchId: Long): UndoPreview? {
        val batches = dao.undoableFrom(batchId)
        val batch = batches.lastOrNull()?.takeIf { it.id == batchId } ?: return null
        val log = log(batchId)
        return UndoPlanner.preview(
            change = batch.toDomain(),
            log = log,
            library = ExcerptReader(database.excerptDao()).read(log),
            undoFirst = (batches - batch).map { it.toDomain() },
        )
    }

    /** Read from the log, so the first call and any later one give the same result. */
    private suspend fun undone(batchId: Long) = UndoResult.Undone(UndoCounts.of(log(batchId).map { it.effect }))

    private suspend fun log(batchId: Long): List<LoggedRecord> {
        val sources = database.excerptDao().sources()
        return dao.changesOf(batchId).map { row ->
            val type = RecordType.valueOf(row.recordType)
            LoggedRecord(
                type = type,
                key = row.recordKey,
                before = row.before?.let { readSnapshot(type, it, sources::getValue) },
                after = readSnapshot(type, checkNotNull(row.after), sources::getValue),
            )
        }
    }

    private fun ImportBatchEntity.toDomain() =
        LibraryChange(id, titlePl, source, isManual = origin == BatchOrigin.MANUAL, Instant.ofEpochMilli(createdAt))
}
