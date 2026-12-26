package io.github.maershal.spanigation.data.library

import androidx.room.withTransaction
import io.github.maershal.spanigation.data.db.BatchOrigin
import io.github.maershal.spanigation.data.db.DraftDao
import io.github.maershal.spanigation.data.db.DraftEntity
import io.github.maershal.spanigation.data.db.DraftRow
import io.github.maershal.spanigation.data.db.ImportBatchEntity
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.domain.content.ContentPackReader
import io.github.maershal.spanigation.domain.content.PackResult
import io.github.maershal.spanigation.domain.content.ParsedPack
import io.github.maershal.spanigation.domain.library.ApprovalResult
import io.github.maershal.spanigation.domain.library.CheckedPack
import io.github.maershal.spanigation.domain.library.ConflictId
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.library.Decision
import io.github.maershal.spanigation.domain.library.ImportDraft
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.OpenedDraft
import io.github.maershal.spanigation.domain.library.PackComparer
import io.github.maershal.spanigation.domain.library.PackImport
import io.github.maershal.spanigation.domain.library.Resolution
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

    override suspend fun check(text: String): PackResult<CheckedPack> = check(text, draftBase = Long.MAX_VALUE)

    private suspend fun check(text: String, draftBase: Long) = withContext(Dispatchers.Default) {
        when (val parsed = reader.read(text)) {
            is PackResult.Rejected -> parsed
            is PackResult.Accepted -> compare(text, parsed.value, draftBase)
        }
    }

    private suspend fun compare(text: String, parsed: ParsedPack, draftBase: Long): PackResult<CheckedPack> {
        val excerpt = library.excerptFor(parsed, draftBase)
        return when (val compared = PackComparer.compare(parsed, excerpt)) {
            is PackResult.Rejected -> compared
            is PackResult.Accepted -> PackResult.Accepted(CheckedPack(text, compared.value, excerpt))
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
        val (row, text) = database.withTransaction { dao.waiting(draftId)?.let { it to dao.content(draftId) } } ?: return null
        val pack = check(text, row.draftBase)
        val isChanged = pack is PackResult.Accepted && pack.value.comparison.baseBatchId != row.baseBatchId ||
            dao.wasAnythingRevertedSince(row.updatedAt)
        return OpenedDraft(row.toDomain(), pack, isChanged)
    }

    override suspend fun approve(
        draftId: String,
        seen: CheckedPack,
        decisions: Map<ConflictId, Decision>,
    ): ApprovalResult = withContext(Dispatchers.Default) {
        // Reading JSON does not depend on the library, so it does not have to hold the transaction.
        val parsed = checkNotNull(reader.read(seen.text) as? PackResult.Accepted) { "Not a checked pack" }.value
        database.withTransaction {
            dao.approvedAs(draftId)?.let { return@withTransaction approved(it) }
            val row = dao.waiting(draftId) ?: return@withTransaction ApprovalResult.Gone
            check(dao.content(draftId) == seen.text) { "The pack does not come from this draft" }

            // Compared from scratch with the library of this transaction. The numbers of batches are a part of the
            // comparison, so any change since the preview stops it, even one that this pack does not touch.
            val now = compare(seen.text, parsed, row.draftBase)
            if (now !is PackResult.Accepted || now.value.comparison != seen.comparison) {
                return@withTransaction ApprovalResult.LibraryChanged(
                    OpenedDraft(row.toDomain(), now, isLibraryChanged = true),
                )
            }
            val comparison = now.value.comparison
            val plan = when (val resolution = now.value.resolve(decisions)) {
                is Resolution.Ready -> resolution.plan
                else -> return@withTransaction ApprovalResult.NotReady(resolution)
            }
            val batch = ImportBatchEntity(
                packId = comparison.packId,
                titlePl = comparison.titlePl,
                source = comparison.source,
                origin = BatchOrigin.IMPORT,
                // The owner has just approved it here. Nothing in the pack can say so.
                trust = ContentTrust.APPROVED,
                contentHash = contentHash(seen.text),
                draftId = draftId,
                createdAt = clock.millis(),
            )
            PlanWriter(database).approve(batch, plan, decisions.filterKeys(comparison.conflicts.toSet()::contains))
            approved(checkNotNull(dao.approvedAs(draftId)))
        }
    }

    override suspend fun saveAndApprove(pack: CheckedPack): ApprovalResult.Approved = database.withTransaction {
        // Throwing takes the draft back too: a draft that waits would hide the pack from the list of missing ones.
        checkNotNull(approve(save(pack).id, pack, emptyMap()) as? ApprovalResult.Approved) { "Not approved" }
    }

    /** Read from the log, so the first call and any later one give the same result. */
    private suspend fun approved(batchId: Long): ApprovalResult =
        dao.changeCounts(batchId).let { ApprovalResult.Approved(it.added, it.changed) }

    override suspend fun reject(draftId: String) = dao.reject(draftId, clock.instant().toEpochMilli())

    /** A draft saved in an empty library is older than every batch. */
    private val DraftRow.draftBase get() = baseBatchId ?: 0

    private fun DraftRow.toDomain() = ImportDraft(id, titlePl, Instant.ofEpochMilli(updatedAt))
}

/** The whole text of a draft, read in parts that fit in the window of a database cursor. */
internal suspend fun DraftDao.content(id: String): String = buildString {
    var start = 1
    while (true) {
        val part = contentPart(id, start, PART_LENGTH)
        append(part)
        val length = part.codePointCount(0, part.length)
        if (length < PART_LENGTH) break
        start += length
    }
}

/** At most 1 MiB in UTF-8, half of the window. */
private const val PART_LENGTH = 256 * 1024
