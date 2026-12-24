package io.github.maershal.spanigation.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A verb marked by the owner. Like [PracticeExclusionEntity], a setting and not content: [verbId] is a stable ID and
 * not a foreign key, so packs, corrections and undoing them never touch it.
 */
@Entity(tableName = "favorites")
data class FavoriteEntity(@PrimaryKey val verbId: String, val addedAt: Long)
