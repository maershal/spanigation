package io.github.maershal.spanigation.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import io.github.maershal.spanigation.domain.settings.AnswerMethod

/** A practice set kept by the owner. Like [FavoriteEntity], a setting and not content, so it has no foreign keys. */
@Entity(tableName = "saved_sets")
data class SavedSetEntity(
    @PrimaryKey val id: String,
    val name: String,
    /** A `FilterSnapshot`. */
    val filterJson: String,
    /** Name of [AnswerMethod], or null to keep the current setting when starting. */
    val answerMethod: String?,
    /** Null to keep the current setting when starting. */
    val questionCount: Int?,
    val updatedAt: Long,
)

/** Verbs put together by the owner. */
@Entity(tableName = "verb_lists")
data class VerbListEntity(
    @PrimaryKey val id: String,
    val name: String,
    /** Sorted, distinct verb IDs as a JSON array of strings. Missing or withdrawn IDs are ignored on read, never deleted. */
    val verbIdsJson: String,
    val updatedAt: Long,
)
