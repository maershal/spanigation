package io.github.maershal.spanigation.domain.library

import io.github.maershal.spanigation.domain.settings.AnswerMethod
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** A practice set under a name, with its own way of answering and number of questions if they were chosen. */
data class SavedSet(
    val id: String,
    val name: String,
    /** Null when this version of the app cannot read it. The set is then only listed, never changed by itself. */
    val filter: FormFilter?,
    /** Null means the one from the settings. */
    val answerMethod: AnswerMethod?,
    /** Null means the one from the settings. */
    val questionCount: Int?,
    val updatedAt: Instant,
)

/** [verbIds] may name verbs that the library does not have now. They stay, because a verb can come back. */
data class VerbList(val id: String, val name: String, val verbIds: Set<String>, val updatedAt: Instant)

const val MAX_SAVED_NAME = 60

/** The name as it is stored, or null when nothing is left of it or it is too long. */
fun savedName(text: String): String? = text.trim().takeIf { it.length in 1..MAX_SAVED_NAME }

/** Sets and lists made by the owner. Nothing but the owner's own command ever removes any of them. */
interface SavedSetsRepository {
    /** The ones changed last come first. */
    val sets: Flow<List<SavedSet>>

    /** The ones changed last come first. */
    val lists: Flow<List<VerbList>>

    /** Replaces the set [id], or adds a new one without it. Returns the ID, or null for a name that [savedName] refuses. */
    suspend fun saveSet(
        name: String,
        filter: FormFilter,
        answerMethod: AnswerMethod? = null,
        questionCount: Int? = null,
        id: String? = null,
    ): String?

    /** Returns false for a name that [savedName] refuses. */
    suspend fun renameSet(id: String, name: String): Boolean

    suspend fun deleteSet(id: String)

    /** Replaces the list [id], or adds a new one without it. Returns the ID, or null for a name that [savedName] refuses. */
    suspend fun saveList(name: String, verbIds: Collection<String>, id: String? = null): String?

    /** Repeating it changes nothing, and neither does naming a list that is gone. */
    suspend fun setInList(listId: String, verbId: String, isIn: Boolean)

    suspend fun deleteList(id: String)
}

/** For tests and previews that do not need any. */
object NoSavedSets : SavedSetsRepository {
    override val sets: Flow<List<SavedSet>> = flowOf(emptyList())
    override val lists: Flow<List<VerbList>> = flowOf(emptyList())

    override suspend fun saveSet(
        name: String, filter: FormFilter, answerMethod: AnswerMethod?, questionCount: Int?, id: String?,
    ): String? = null

    override suspend fun renameSet(id: String, name: String) = false

    override suspend fun deleteSet(id: String) = Unit

    override suspend fun saveList(name: String, verbIds: Collection<String>, id: String?): String? = null

    override suspend fun setInList(listId: String, verbId: String, isIn: Boolean) = Unit

    override suspend fun deleteList(id: String) = Unit
}
