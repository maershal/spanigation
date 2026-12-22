package io.github.maershal.spanigation.data.library

import androidx.room.withTransaction
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.data.db.slotOf
import io.github.maershal.spanigation.data.db.toDomain
import io.github.maershal.spanigation.domain.content.CategoryNote
import io.github.maershal.spanigation.domain.content.FormBuild
import io.github.maershal.spanigation.domain.content.KnownContent
import io.github.maershal.spanigation.domain.content.Level
import io.github.maershal.spanigation.domain.content.PackReferences
import io.github.maershal.spanigation.domain.content.PackValidator
import io.github.maershal.spanigation.domain.content.ParsedPack
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.searchKey
import io.github.maershal.spanigation.domain.library.BookPage
import io.github.maershal.spanigation.domain.library.ExerciseCandidate
import io.github.maershal.spanigation.domain.library.FormCandidate
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.FormMatch
import io.github.maershal.spanigation.domain.library.FormTitle
import io.github.maershal.spanigation.domain.library.LibraryExcerpt
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.LibrarySummary
import io.github.maershal.spanigation.domain.library.Page
import io.github.maershal.spanigation.domain.library.VerbEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomLibraryRepository(private val database: SpanigationDatabase) : LibraryRepository {
    private val dao = database.libraryDao()

    override val summary: Flow<LibrarySummary> = dao.summary().map {
        LibrarySummary(it.verbs, it.forms, it.builds, it.notes, it.exercises, it.hasExamples)
    }

    override suspend fun verbs(prefix: String, page: Page): List<Verb> {
        val key = searchKey(prefix)
        return dao.verbs(key, key + RANGE_END, page.limit, page.offset).map { it.toDomain() }
    }

    override suspend fun formsByAnswer(prefix: String, page: Page): List<FormMatch> {
        val key = searchKey(prefix)
        return dao.formsByAnswer(key, key + RANGE_END, page.limit, page.offset).map {
            FormMatch(slotOf(it.verbId, it.category, it.person), it.lemma, it.pl, it.answer)
        }
    }

    override suspend fun verbEntry(verbId: String): VerbEntry? = database.withTransaction {
        dao.verbsById(listOf(verbId)).singleOrNull()?.let { verb ->
            VerbEntry(
                verb = verb.toDomain(),
                forms = dao.formsOfVerb(verbId).map { it.toDomain() }
                    .sortedWith(compareBy({ it.slot.category }, { it.slot.person })),
                notApplicable = dao.notApplicable(verbId).map { it.toDomain() }
                    .sortedWith(compareBy({ it.slot.category }, { it.slot.person })),
            )
        }
    }

    override suspend fun note(category: VerbCategory): CategoryNote? = dao.note(category.code)?.toDomain()

    override suspend fun builds(formId: String): List<FormBuild> = database.withTransaction {
        val blocks = dao.buildBlocks(formId).groupBy { it.answer }
        dao.builds(formId).map { it.toDomain(blocks[it.answer].orEmpty()) }
    }

    override suspend fun bookPage(verbId: String, category: VerbCategory): BookPage = database.withTransaction {
        val entry = verbEntry(verbId)
        val forms = entry?.forms.orEmpty().filter { it.slot.category == category }
        BookPage.of(
            verb = entry?.verb ?: dao.verbsEvenWithdrawn(listOf(verbId)).single().toDomain(),
            category = category,
            forms = forms,
            notApplicable = entry?.notApplicable.orEmpty(),
            builds = forms.flatMap { builds(it.id) },
            note = note(category),
        )
    }

    override suspend fun formTitles(formIds: Collection<String>): Map<String, FormTitle> = database.withTransaction {
        val forms = formIds.distinct().chunked(MAX_VARIABLES).flatMap { dao.formsEvenWithdrawn(it) }
        val verbs = forms.map { it.verbId }.distinct().chunked(MAX_VARIABLES)
            .flatMap { dao.verbsEvenWithdrawn(it) }.associateBy { it.id }
        forms.associate {
            it.id to FormTitle(slotOf(it.verbId, it.category, it.person), verbs.getValue(it.verbId).toDomain())
        }
    }

    override suspend fun formCandidates(filter: FormFilter): List<FormCandidate> = dao.formCandidates(
        anyCategory = filter.categories.isEmpty(),
        categories = filter.categories.map { it.code },
        anyPerson = filter.persons.isEmpty(),
        persons = filter.persons.map { it.code },
        anyRegularity = filter.regularities.isEmpty(),
        regularities = filter.regularities.map { it?.code.orEmpty() },
        anyPronominal = filter.pronominal.isEmpty(),
        pronominal = filter.pronominal.map { if (it == null) -1 else if (it) 1 else 0 },
        maxRank = filter.maxRank,
        includeUnranked = filter.includeUnranked,
    ).map { FormCandidate(it.id, slotOf(it.verbId, it.category, it.person), it.revision) }
        .filter { filter.allowedPronouns(it.slot) != null }

    override suspend fun exerciseCandidates(
        filter: FormFilter,
        levels: Set<Level>,
        topics: Set<String>,
    ): List<ExerciseCandidate> = dao.exerciseCandidates(
        anyCategory = filter.categories.isEmpty(),
        categories = filter.categories.map { it.code },
        anyPerson = filter.persons.isEmpty(),
        persons = filter.persons.map { it.code },
        anyRegularity = filter.regularities.isEmpty(),
        regularities = filter.regularities.map { it?.code.orEmpty() },
        anyPronominal = filter.pronominal.isEmpty(),
        pronominal = filter.pronominal.map { if (it == null) -1 else if (it) 1 else 0 },
        maxRank = filter.maxRank,
        includeUnranked = filter.includeUnranked,
        anyLevel = levels.isEmpty(),
        levels = levels.map { it.name },
        anyTopic = topics.isEmpty(),
        topics = topics.toList(),
    ).map { ExerciseCandidate(it.id, slotOf(it.verbId, it.category, it.person), it.revision) }
        .filter { filter.allowsSentence(it.target) }

    override suspend fun knownContent(references: PackReferences): KnownContent = database.withTransaction {
        KnownContent(
            verbs = references.verbIds.chunked(MAX_VARIABLES)
                .flatMap { dao.verbsById(it) }.associate { it.id to it.toDomain() },
            forms = references.formIds.chunked(MAX_VARIABLES)
                .flatMap { dao.formsById(it) }.associate { it.form.id to it.toDomain() },
        )
    }

    override suspend fun excerptFor(parsed: ParsedPack, draftBase: Long): LibraryExcerpt = database.withTransaction {
        ExcerptReader(database.excerptDao(), MAX_VARIABLES, draftBase)
            .read(parsed.content, knownContent(PackValidator.missingFrom(parsed)))
    }

    private companion object {
        /** Sorts after every letter, so `key..key + RANGE_END` covers all texts starting with `key`. */
        const val RANGE_END = "\uFFFF"

        /** SQLite in Android 8 accepts at most 999 bound values. */
        const val MAX_VARIABLES = 900
    }
}
