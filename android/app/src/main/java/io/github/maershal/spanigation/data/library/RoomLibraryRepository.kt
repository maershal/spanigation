package io.github.maershal.spanigation.data.library

import androidx.room.withTransaction
import io.github.maershal.spanigation.data.db.ExerciseWithForms
import io.github.maershal.spanigation.data.db.FavoriteEntity
import io.github.maershal.spanigation.data.db.HintPermissionEntity
import io.github.maershal.spanigation.data.db.PracticeExclusionEntity
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.data.db.VerbFormRow
import io.github.maershal.spanigation.data.db.slotOf
import io.github.maershal.spanigation.data.db.toDomain
import io.github.maershal.spanigation.domain.content.CategoryNote
import io.github.maershal.spanigation.domain.content.FilledSentence
import io.github.maershal.spanigation.domain.content.FormBuild
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.KnownContent
import io.github.maershal.spanigation.domain.content.Level
import io.github.maershal.spanigation.domain.content.PackReferences
import io.github.maershal.spanigation.domain.content.PackValidator
import io.github.maershal.spanigation.domain.content.ParsedPack
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.VerbExample
import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.content.searchKey
import io.github.maershal.spanigation.domain.exercises.CrosswordForm
import io.github.maershal.spanigation.domain.exercises.SUDOKU_PERSONS
import io.github.maershal.spanigation.domain.exercises.SudokuColumnSource
import io.github.maershal.spanigation.domain.exercises.SudokuForm
import io.github.maershal.spanigation.domain.exercises.crosswordWord
import io.github.maershal.spanigation.domain.library.BookPage
import io.github.maershal.spanigation.domain.library.ChangeKind
import io.github.maershal.spanigation.domain.library.ExerciseCandidate
import io.github.maershal.spanigation.domain.library.ExerciseChoices
import io.github.maershal.spanigation.domain.library.FormCandidate
import io.github.maershal.spanigation.domain.library.FormChange
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.FormTitle
import io.github.maershal.spanigation.domain.library.HintPermission
import io.github.maershal.spanigation.domain.library.LibraryExcerpt
import io.github.maershal.spanigation.domain.library.LibraryExercise
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.LibrarySummary
import io.github.maershal.spanigation.domain.library.MatchedForm
import io.github.maershal.spanigation.domain.library.OtherBuild
import io.github.maershal.spanigation.domain.library.Page
import io.github.maershal.spanigation.domain.library.PoolSize
import io.github.maershal.spanigation.domain.library.PracticeChoices
import io.github.maershal.spanigation.domain.library.PracticeExclusions
import io.github.maershal.spanigation.domain.library.PracticeTarget
import io.github.maershal.spanigation.domain.library.ShownExample
import io.github.maershal.spanigation.domain.library.SwitchedOff
import io.github.maershal.spanigation.domain.library.VerbEntry
import io.github.maershal.spanigation.domain.library.VerbFilter
import io.github.maershal.spanigation.domain.library.VerbLikeness
import io.github.maershal.spanigation.domain.library.VerbMatch
import io.github.maershal.spanigation.domain.library.VerbName
import io.github.maershal.spanigation.domain.library.VerbOrder
import io.github.maershal.spanigation.domain.library.VerbSearch
import io.github.maershal.spanigation.domain.library.VerbSearchPage
import java.time.Clock
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class RoomLibraryRepository(
    private val database: SpanigationDatabase,
    private val clock: Clock = Clock.systemUTC(),
) : LibraryRepository {
    private val dao = database.libraryDao()

    @Volatile
    private var keptChanges: KnownChanges? = null

    override val summary: Flow<LibrarySummary> = dao.summary().map {
        LibrarySummary(it.verbs, it.forms, it.builds, it.notes, it.exercises, it.hasExamples, it.canUndo, it.examples)
    }

    override val changes: Flow<Unit> = database.invalidationTracker.createFlow(
        "verbs", "forms", "answers", "not_applicable", "builds", "build_blocks", "notes", "note_examples",
        "exercises", "exercise_forms", "hint_permissions", "practice_exclusions", "favorites", "verb_examples",
    ).map { }

    override fun search(query: String, page: Page, order: VerbOrder, filter: VerbFilter): Flow<VerbSearchPage> =
        database.invalidationTracker.createFlow("verbs", "forms", "answers", "practice_exclusions", "favorites")
            .map { searchNow(query, page, order, filter) }
            .distinctUntilChanged()

    /** Verbs are merged before the page is cut, so a verb found in several ways is on one page only. */
    private suspend fun searchNow(
        query: String,
        page: Page,
        order: VerbOrder,
        filter: VerbFilter,
    ): VerbSearchPage = database.withTransaction {
        val key = searchKey(query)
        val entries = dao.searchEntries(key, key + RANGE_END, VerbSearch.looksInside(key))
        val found = VerbSearch.find(entries, query, order, filter)
        val ids = found.drop(page.offset).take(page.limit)
        val verbs = ids.chunked(MAX_VARIABLES).flatMap { dao.verbsById(it) }.associateBy { it.id }
        val forms = if (key.isEmpty()) emptyMap() else matchingForms(ids, key)
        val marks = entries.associateBy { it.id }
        val matches = ids.map {
            val entry = marks.getValue(it)
            VerbMatch(verbs.getValue(it).toDomain(), forms[it].orEmpty(), entry.practice, entry.isFavorite)
        }
        VerbSearchPage(
            total = found.size,
            matches = matches,
            hasRanks = entries.any { it.rank != null },
            letters = if (key.isEmpty() && order == VerbOrder.ALPHABET) {
                VerbSearch.letters(found.map { marks.getValue(it).lemma })
            } else {
                emptyList()
            },
            switchedOff = SwitchedOff(verbs = entries.count { !it.isOn }, forms = entries.sumOf { it.forms - it.formsOn }),
        )
    }

    /** Forms with [key] in the middle count only for a verb that has none beginning with it. */
    private suspend fun matchingForms(verbIds: List<String>, key: String): Map<String, List<MatchedForm>> =
        verbIds.chunked(MAX_VARIABLES)
            .flatMap { dao.matchingAnswers(it, key, key + RANGE_END, VerbSearch.looksInside(key)) }
            .groupBy { it.verbId }.values
            .flatMap { rows -> rows.filter { it.isStart }.ifEmpty { rows } }
            .groupBy({ slotOf(it.verbId, it.category, it.person) }, { it.answer })
            .map { (slot, answers) -> MatchedForm(slot, answers) }
            .sortedWith(compareBy({ it.slot.category }, { it.slot.person }))
            .groupBy { it.slot.verbId }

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

    override suspend fun examples(verbId: String): List<ShownExample> = database.withTransaction {
        val examples = dao.examplesOfVerb(verbId).map { ShownExample.of(it.toDomain()) }
        val sentences = dao.exerciseSentences(verbId).map {
            val slot = slotOf(verbId, it.category, it.person)
            ShownExample.of(it.id, slot, FilledSentence.of(it.sentenceEs, it.answer), it.pl, it.whyPl)
        }
        // Sorting keeps the order of equal elements, so examples come before sentences of quizzes about the same form.
        (examples.sortedBy { it.id } + sentences.sortedBy { it.id }).distinctBy { it.slot to it.es }
            .sortedWith(compareBy({ it.slot.category }, { it.slot.person }))
    }

    override suspend fun examplesForForm(formId: String): List<VerbExample> =
        dao.examplesOfForm(formId).map { it.toDomain() }

    override suspend fun exercise(id: String): LibraryExercise? = dao.exercise(id)?.toLibrary()

    override suspend fun exercisesById(ids: Collection<String>): Map<String, LibraryExercise> = database.withTransaction {
        ids.distinct().chunked(MAX_VARIABLES).flatMap { dao.exercisesEvenWithdrawn(it) }
            .associate { it.exercise.id to it.toLibrary() }
    }

    private fun ExerciseWithForms.toLibrary() = LibraryExercise(toDomain(), exercise.meta.revision)

    override suspend fun exerciseChoices(): ExerciseChoices {
        val groups = dao.exerciseGroups()
        return ExerciseChoices(
            levels = groups.map { Level.valueOf(it.level) }.distinct().sorted(),
            topics = groups.map { it.topic }.distinct().sorted(),
            sentences = groups.sumOf { it.sentences },
            canHideCategory = groups.any { it.canHideCategory },
            canHidePerson = groups.any { it.canHidePerson },
        )
    }

    override suspend fun hintPermission(exerciseId: String, revision: Int): HintPermission =
        dao.hintPermission(exerciseId, revision)?.let { HintPermission(it.canHideCategory, it.canHidePerson) } ?: HintPermission()

    override suspend fun setHintPermission(exerciseId: String, revision: Int, permission: HintPermission) =
        dao.putHintPermission(
            HintPermissionEntity(exerciseId, revision, permission.canHideCategory, permission.canHidePerson, clock.millis()),
        )

    override suspend fun note(category: VerbCategory): CategoryNote? = dao.note(category.code)?.toDomain()

    override suspend fun builds(formId: String): List<FormBuild> = buildsOf(listOf(formId))

    private suspend fun buildsOf(formIds: List<String>): List<FormBuild> = database.withTransaction {
        formIds.chunked(MAX_VARIABLES).flatMap { ids ->
            val blocks = dao.buildBlocksForForms(ids).groupBy { it.formId to it.answer }
            dao.buildsForForms(ids).map { it.toDomain(blocks[it.formId to it.answer].orEmpty()) }
        }
    }

    override suspend fun bookPage(verbId: String, category: VerbCategory): BookPage? = database.withTransaction {
        val entry = verbEntry(verbId)
        val verb = entry?.verb ?: dao.verbsEvenWithdrawn(listOf(verbId)).singleOrNull()?.toDomain()
            ?: return@withTransaction null
        val forms = entry?.forms.orEmpty().filter { it.slot.category == category }
        val builds = buildsOf(forms.map { it.id })
        BookPage.of(
            verb = verb,
            category = category,
            forms = forms,
            notApplicable = entry?.notApplicable.orEmpty(),
            builds = builds,
            note = note(category),
            others = similarCandidates(verbId, category, forms, builds),
        )
    }

    /** Only for persons whose form departs from the pattern: most forms are regular and need no comparing. */
    private suspend fun similarCandidates(
        verbId: String,
        category: VerbCategory,
        forms: List<VerbForm>,
        builds: List<FormBuild>,
    ): List<OtherBuild> {
        val slots = forms.associate { it.id to it.slot }
        val persons = builds.map { it to slots.getValue(it.formId) }
            .filter { (build, slot) -> FormChange.of(slot, build).kind != ChangeKind.REGULAR }
            .map { (_, slot) -> slot.person.code }.distinct()
        if (persons.isEmpty()) return emptyList()
        return dao.changedForms(category.code, persons, verbId)
            .groupBy { it.block.formId to it.block.answer }
            .map { (key, rows) ->
                val slot = slotOf(rows.first().verbId, category.code, rows.first().person)
                OtherBuild(slot, FormBuild(key.first, key.second, rulePl = "", rows.map { it.block.toDomain() }))
            }
    }

    override suspend fun formTitles(formIds: Collection<String>): Map<String, FormTitle> = database.withTransaction {
        val forms = formIds.distinct().chunked(MAX_VARIABLES).flatMap { dao.formsEvenWithdrawn(it) }
        val verbs = forms.map { it.verbId }.distinct().chunked(MAX_VARIABLES)
            .flatMap { dao.verbsEvenWithdrawn(it) }.associateBy { it.id }
        forms.associate {
            it.id to FormTitle(slotOf(it.verbId, it.category, it.person), verbs.getValue(it.verbId).toDomain())
        }
    }

    override suspend fun formsByAnswerKey(answerKey: String, excludingVerbId: String, limit: Int): List<FormTitle> =
        database.withTransaction {
            val ids = dao.activeFormIdsByAnswerKey(answerKey, excludingVerbId, limit).distinct()
            val titles = formTitles(ids)
            ids.map(titles::getValue)
        }

    override suspend fun formCandidates(filter: FormFilter): List<FormCandidate> = database.withTransaction {
        formCandidates(filter, practiceExclusions())
    }

    private suspend fun formCandidates(filter: FormFilter, exclusions: PracticeExclusions): List<FormCandidate> =
        dao.formCandidates(
            anyCategory = filter.askedCategories.isEmpty(),
            categories = filter.askedCategories.map { it.code },
            anyPerson = filter.persons.isEmpty(),
            persons = filter.persons.map { it.code },
            anyRegularity = filter.regularities.isEmpty(),
            regularities = filter.regularities.map { it?.code.orEmpty() },
            anyPronominal = filter.pronominal.isEmpty(),
            pronominal = filter.pronominal.map { if (it == null) -1 else if (it) 1 else 0 },
            maxRank = filter.maxRank,
            includeUnranked = filter.includeUnranked,
            anyEnding = filter.endings.isEmpty(),
            endings = filter.endings.toList(),
            favoritesOnly = filter.favoritesOnly,
            verbId = filter.verbId,
        ).map { FormCandidate(it.id, slotOf(it.verbId, it.category, it.person), it.revision) }
            .filter { filter.allowedPronouns(it.slot) != null && filter.allowsVerb(it.slot) && exclusions.allows(it.slot) }
            .withChangeKinds(filter.changeKinds) { it.slot }

    override suspend fun countFormPool(filter: FormFilter, ignoresExclusions: Boolean): PoolSize {
        // Only the registry knows which pronouns a tense uses, so SQL cannot tell what they leave out. Kinds of changes are
        // worked out here too, and a list of verbs may be longer than a query can take.
        if (filter.pronouns.isNotEmpty() || filter.verbIds.isNotEmpty() || filter.changeKinds.isNotEmpty()) {
            return PoolSize.of(if (ignoresExclusions) formCandidates(filter, PracticeExclusions()) else formCandidates(filter))
        }
        return dao.countFormPool(
            anyCategory = filter.askedCategories.isEmpty(),
            categories = filter.askedCategories.map { it.code },
            anyPerson = filter.persons.isEmpty(),
            persons = filter.persons.map { it.code },
            anyRegularity = filter.regularities.isEmpty(),
            regularities = filter.regularities.map { it?.code.orEmpty() },
            anyPronominal = filter.pronominal.isEmpty(),
            pronominal = filter.pronominal.map { if (it == null) -1 else if (it) 1 else 0 },
            maxRank = filter.maxRank,
            includeUnranked = filter.includeUnranked,
            anyEnding = filter.endings.isEmpty(),
            endings = filter.endings.toList(),
            favoritesOnly = filter.favoritesOnly,
            verbId = filter.verbId,
            ignoresExclusions = ignoresExclusions,
        )
    }

    override suspend fun exerciseCandidates(
        filter: FormFilter,
        levels: Set<Level>,
        topics: Set<String>,
    ): List<ExerciseCandidate> = database.withTransaction {
        val exclusions = practiceExclusions()
        dao.exerciseCandidates(
            anyCategory = filter.askedCategories.isEmpty(),
            categories = filter.askedCategories.map { it.code },
            anyPerson = filter.persons.isEmpty(),
            persons = filter.persons.map { it.code },
            anyRegularity = filter.regularities.isEmpty(),
            regularities = filter.regularities.map { it?.code.orEmpty() },
            anyPronominal = filter.pronominal.isEmpty(),
            pronominal = filter.pronominal.map { if (it == null) -1 else if (it) 1 else 0 },
            maxRank = filter.maxRank,
            includeUnranked = filter.includeUnranked,
            anyEnding = filter.endings.isEmpty(),
            endings = filter.endings.toList(),
            favoritesOnly = filter.favoritesOnly,
            verbId = filter.verbId,
            anyLevel = levels.isEmpty(),
            levels = levels.map { it.name },
            anyTopic = topics.isEmpty(),
            topics = topics.toList(),
        ).map { ExerciseCandidate(it.id, slotOf(it.verbId, it.category, it.person), it.revision) }
            .filter { filter.allowsSentence(it.target) && filter.allowsVerb(it.target) && exclusions.allows(it.target) }
            .withChangeKinds(filter.changeKinds) { it.target }
    }

    private fun FormFilter.allowsVerb(slot: FormSlot) = verbIds.isEmpty() || slot.verbId in verbIds

    /** Reads explanations only when [kinds] ask for them, and then only of the tenses left. Call it in a transaction. */
    private suspend fun <T> List<T>.withChangeKinds(kinds: Set<ChangeKind>, slotOf: (T) -> FormSlot): List<T> {
        if (kinds.isEmpty() || isEmpty()) return this
        val known = knownChanges()
        val byTense = map { slotOf(it).category }.distinct()
            .associateWith { tense -> known[tense] ?: changeKindsOf(tense).also { known[tense] = it } }
        return filter { item ->
            val slot = slotOf(item)
            byTense.getValue(slot.category)[slot].orEmpty().any { it in kinds }
        }
    }

    /**
     * Compared within the transaction that reads the candidates. An observer of the tables would be told of a change at the
     * same time as the screens that count again because of it, and they could still find the old kinds here.
     */
    private suspend fun knownChanges(): ConcurrentHashMap<VerbCategory, Map<FormSlot, Set<ChangeKind>>> {
        val stamp = dao.contentStamp()
        val kept = keptChanges
        return if (kept?.stamp == stamp) kept.kinds else KnownChanges(stamp).also { keptChanges = it }.kinds
    }

    /** A form with two answers has a kind for each of them. */
    private suspend fun changeKindsOf(category: VerbCategory): Map<FormSlot, Set<ChangeKind>> {
        val kinds = mutableMapOf<FormSlot, Set<ChangeKind>>()
        for ((key, rows) in dao.buildBlocksOf(category.code).groupBy { it.block.formId to it.block.answer }) {
            val slot = slotOf(rows.first().verbId, category.code, rows.first().person)
            val kind = FormChange.of(slot, FormBuild(key.first, key.second, rulePl = "", rows.map { it.block.toDomain() })).kind
            kinds[slot] = kinds[slot]?.plus(kind) ?: SINGLE_KINDS.getValue(kind)
        }
        return kinds
    }

    override suspend fun sudokuColumns(categories: Set<VerbCategory>, maxRank: Int?): List<SudokuColumnSource> =
        dao.sudokuForms(categories.map { it.code }, SUDOKU_PERSONS.map { it.code }, maxRank)
            .groupBy { it.verbId to it.category }.values
            .mapNotNull { rows ->
                val first = rows.first()
                val forms = rows.groupBy { it.formId }.values.associate { answers ->
                    val slot = slotOf(first.verbId, first.category, answers.first().person)
                    slot.person to SudokuForm(answers.first().formId, answers.map { it.answer })
                }
                if (forms.size < SUDOKU_PERSONS.size) return@mapNotNull null
                val category = slotOf(first.verbId, first.category, first.person).category
                SudokuColumnSource(first.verbId, category, first.lemma, first.rank, first.pronominal == true, forms)
            }

    override suspend fun crosswordForms(categories: Set<VerbCategory>): List<CrosswordForm> =
        dao.crosswordForms(categories.map { it.code }).mapNotNull { row ->
            val word = crosswordWord(listOf(row.answer)) ?: return@mapNotNull null
            val slot = slotOf(row.verbId, row.category, row.person)
            CrosswordForm(row.formId, row.verbId, row.lemma, row.pl, row.rank, slot.category, slot.person, word, row.isInPractice)
        }

    override suspend fun verbNames(): List<VerbName> = dao.verbNames()

    override suspend fun formsLike(slot: FormSlot, limit: Int): List<VerbForm> = database.withTransaction {
        val rows = dao.formsAt(slot.category.code, slot.person.code)
        val target = rows.find { it.verbId == slot.verbId } ?: return@withTransaction emptyList()
        val ids = VerbLikeness.nearest(target.toLikeness(), (rows - target).map { it.toLikeness() }, limit).map { it.formId }
        val forms = ids.chunked(MAX_VARIABLES).flatMap { dao.formsById(it) }.associateBy { it.form.id }
        ids.map { forms.getValue(it).toDomain() }
    }

    private fun VerbFormRow.toLikeness() = VerbLikeness(id, lemma, rank)

    override suspend fun practiceChoices(): PracticeChoices = database.withTransaction {
        val ranks = dao.ranks()
        PracticeChoices(
            categories = dao.usedCategories().mapNotNull(VerbCategory::fromCode).sorted(),
            lastRank = ranks.maxOfOrNull { it ?: 0 }?.takeIf { it > 0 },
            unrankedVerbs = ranks.count { it == null },
            hasUnknownRegularity = dao.hasUnknownRegularity(),
            favorites = dao.countFavorites(),
        )
    }

    override suspend fun practiceExclusions(): PracticeExclusions {
        val ids = dao.practiceExclusions().groupBy({ it.kind }, { it.itemId })
        return PracticeExclusions(
            verbIds = ids[PracticeTarget.VERB].orEmpty().toSet(),
            formIds = ids[PracticeTarget.FORM].orEmpty().toSet(),
        )
    }

    override suspend fun setInPractice(target: PracticeTarget, id: String, isIn: Boolean) =
        if (isIn) dao.includeInPractice(target, id) else dao.excludeFromPractice(PracticeExclusionEntity(target, id))

    override suspend fun includeWholeVerb(verbId: String) = dao.includeWholeVerb(verbId)

    override suspend fun clearExclusions() = dao.clearExclusions()

    override suspend fun favorites(): Set<String> = dao.favorites().toSet()

    override suspend fun setFavorite(verbId: String, isFavorite: Boolean) =
        if (isFavorite) dao.addFavorite(FavoriteEntity(verbId, clock.millis())) else dao.removeFavorite(verbId)

    override suspend fun knownContent(references: PackReferences): KnownContent = database.withTransaction {
        KnownContent(
            verbs = references.verbIds.chunked(MAX_VARIABLES)
                .flatMap { dao.verbsById(it) }.associate { it.id to it.toDomain() },
            forms = references.formIds.chunked(MAX_VARIABLES)
                .flatMap { dao.formsById(it) }.associate { it.form.id to it.toDomain() },
        )
    }

    override suspend fun excerptFor(parsed: ParsedPack, draftBase: Long): LibraryExcerpt = database.withTransaction {
        ExcerptReader(database.excerptDao(), draftBase)
            .read(parsed.content, knownContent(PackValidator.missingFrom(parsed)))
    }

    /** Kinds of changes by tense, as they were when the content had this [stamp]. */
    private class KnownChanges(val stamp: String) {
        val kinds = ConcurrentHashMap<VerbCategory, Map<FormSlot, Set<ChangeKind>>>()
    }

    private companion object {
        /** Shared, because nearly every form has one kind. */
        val SINGLE_KINDS = ChangeKind.entries.associateWith { setOf(it) }

        /** Sorts after every letter, so `key..key + RANGE_END` covers all texts starting with `key`. */
        const val RANGE_END = "\uFFFF"
    }
}
