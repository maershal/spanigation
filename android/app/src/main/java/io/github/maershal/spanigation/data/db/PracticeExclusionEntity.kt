package io.github.maershal.spanigation.data.db

import androidx.room.Entity
import io.github.maershal.spanigation.domain.library.PracticeTarget

/**
 * A verb or form that new rounds must leave out. No row means that it is practised. This is a setting of the owner,
 * not content: packs, corrections and undoing them never touch it. [itemId] is a stable ID and not a foreign key,
 * because the table it belongs to depends on [kind].
 */
@Entity(tableName = "practice_exclusions", primaryKeys = ["kind", "itemId"])
data class PracticeExclusionEntity(val kind: PracticeTarget, val itemId: String)
