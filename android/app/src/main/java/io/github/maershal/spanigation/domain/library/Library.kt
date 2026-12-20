package io.github.maershal.spanigation.domain.library

import io.github.maershal.spanigation.domain.content.CategoryNote
import io.github.maershal.spanigation.domain.content.FormBuild
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.KnownContent
import io.github.maershal.spanigation.domain.content.NotApplicable
import io.github.maershal.spanigation.domain.content.PackReferences
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Regularity
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.VerbForm
import kotlinx.coroutines.flow.Flow

/** Reads active content only. Withdrawn entries stay stored for the sake of learning history. */
interface LibraryRepository {
    val summary: Flow<LibrarySummary>

    /** Verbs in alphabetical order whose infinitive starts with [prefix]. Accents do not matter. */
    suspend fun verbs(prefix: String = "", page: Page = Page()): List<Verb>

    /** Every form with an answer starting with [prefix], e.g. *fui* of both *ir* and *ser*. Accents do not matter. */
    suspend fun formsByAnswer(prefix: String, page: Page = Page()): List<FormMatch>

    suspend fun verbEntry(verbId: String): VerbEntry?

    suspend fun note(category: VerbCategory): CategoryNote?

    suspend fun builds(formId: String): List<FormBuild>

    /** Light keys for planning a round, ordered by form ID. Answers and explanations are not loaded. */
    suspend fun formCandidates(filter: FormFilter = FormFilter()): List<FormCandidate>

    /** What the validator needs in order to check a pack that refers to existing content. */
    suspend fun knownContent(references: PackReferences): KnownContent
}

/** [hasExamples] means that some content is a trial sample whose language nobody has approved. */
data class LibrarySummary(
    val verbs: Int,
    val forms: Int,
    val builds: Int,
    val notes: Int,
    val exercises: Int,
    val hasExamples: Boolean,
)

data class Page(val limit: Int = 50, val offset: Int = 0)

data class VerbEntry(val verb: Verb, val forms: List<VerbForm>, val notApplicable: List<NotApplicable>)

data class FormMatch(val slot: FormSlot, val lemma: String, val pl: String, val answer: String)

data class FormCandidate(val formId: String, val slot: FormSlot)

/**
 * An empty set or a null [maxRank] means no restriction.
 * In [regularities] and [pronominal] a null element selects verbs with no data, which are never guessed.
 */
data class FormFilter(
    val categories: Set<VerbCategory> = emptySet(),
    val persons: Set<Person> = emptySet(),
    val regularities: Set<Regularity?> = emptySet(),
    val pronominal: Set<Boolean?> = emptySet(),
    val maxRank: Int? = null,
    /** Only matters together with [maxRank]. */
    val includeUnranked: Boolean = false,
)
