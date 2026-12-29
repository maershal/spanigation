package io.github.maershal.spanigation.domain.library

import io.github.maershal.spanigation.domain.content.CategoryNote
import io.github.maershal.spanigation.domain.content.Exercise
import io.github.maershal.spanigation.domain.content.FormBuild
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.KnownContent
import io.github.maershal.spanigation.domain.content.Level
import io.github.maershal.spanigation.domain.content.NotApplicable
import io.github.maershal.spanigation.domain.content.PackReferences
import io.github.maershal.spanigation.domain.content.ParsedPack
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Regularity
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.VerbExample
import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.exercises.CrosswordForm
import io.github.maershal.spanigation.domain.exercises.SudokuColumnSource
import kotlinx.coroutines.flow.Flow

/**
 * Reads active content only, except for [formTitles], [exercisesById] and [excerptFor].
 * Withdrawn entries stay stored for the sake of learning history.
 */
interface LibraryRepository {
    val summary: Flow<LibrarySummary>

    /** Emits at once and then after every change of verbs, forms, explanations, notes, sentences, their hints, switches of practice or favourites. */
    val changes: Flow<Unit>

    /**
     * Verbs whose infinitive, any answer or Polish meaning has [query] in it, e.g. both *ir* and *ser* for *fui*. The
     * best matches come first: a whole word, then the beginning of one, then any part of it. A single letter is looked
     * for only at the beginning.
     * Case and marks do not matter. A blank query gives the whole list. Equal places in [order] follow the Spanish
     * alphabet, then the ID.
     * Every change of the content gives a new page, also after an import or undoing it.
     *
     * Only withdrawn content and what [filter] rules out is left out. Without a filter, content switched off in practice
     * has to stay here.
     */
    fun search(
        query: String = "",
        page: Page = Page(),
        order: VerbOrder = VerbOrder.ALPHABET,
        filter: VerbFilter = VerbFilter.ALL,
    ): Flow<VerbSearchPage>

    suspend fun verbEntry(verbId: String): VerbEntry?

    /**
     * Example sentences and sentences of quizzes whose target is a form of this verb, in the order of tenses and
     * persons. A sentence that is both comes once.
     */
    suspend fun examples(verbId: String): List<ShownExample>

    /** Example sentences alone, in the order of their IDs. Quizzes ask about the other ones, so they are left out. */
    suspend fun examplesForForm(formId: String): List<VerbExample>

    suspend fun exercise(id: String): LibraryExercise?

    /** Sentences by ID. Withdrawn ones too, because past grades refer to them. */
    suspend fun exercisesById(ids: Collection<String>): Map<String, LibraryExercise>

    /** What a quiz about sentences can be chosen from. Content switched off in practice counts too. */
    suspend fun exerciseChoices(): ExerciseChoices

    /** Every hint has to be shown unless the owner has decided otherwise about this very [revision]. */
    suspend fun hintPermission(exerciseId: String, revision: Int): HintPermission

    /** Replaces the earlier decision about the same revision. The sentence itself does not change. */
    suspend fun setHintPermission(exerciseId: String, revision: Int, permission: HintPermission)

    suspend fun note(category: VerbCategory): CategoryNote?

    suspend fun builds(formId: String): List<FormBuild>

    /** Null for a verb that the library has never had. Once withdrawn, a verb gives a page without any forms. */
    suspend fun bookPage(verbId: String, category: VerbCategory): BookPage?

    /** Names of forms by form ID, without their answers. Withdrawn ones too, because past grades refer to them. */
    suspend fun formTitles(formIds: Collection<String>): Map<String, FormTitle>

    /**
     * Forms of verbs other than [excludingVerbId] that are spelled exactly like [answerKey], those of the most frequent
     * verbs first. At most [limit].
     */
    suspend fun formsByAnswerKey(answerKey: String, excludingVerbId: String, limit: Int = 5): List<FormTitle>

    /**
     * Light keys for planning a round, ordered by form ID. Answers and explanations are not loaded.
     * Leaves out what is switched off in practice.
     */
    suspend fun formCandidates(filter: FormFilter = FormFilter()): List<FormCandidate>

    /**
     * The size of [formCandidates], counted without reading them unless [FormFilter.pronouns], [FormFilter.verbIds] or
     * [FormFilter.changeKinds] narrow the set.
     * With [ignoresExclusions] also what is switched off in practice counts.
     */
    suspend fun countFormPool(filter: FormFilter = FormFilter(), ignoresExclusions: Boolean = false): PoolSize

    /** The same as [formCandidates] for exercises. [filter] applies to the target form; empty [levels] or [topics] mean any. */
    suspend fun exerciseCandidates(
        filter: FormFilter = FormFilter(),
        levels: Set<Level> = emptySet(),
        topics: Set<String> = emptySet(),
    ): List<ExerciseCandidate>

    /**
     * Forms of other verbs in the tense and person of [slot], those most like its verb first, see [VerbLikeness].
     * At most [limit].
     */
    suspend fun formsLike(slot: FormSlot, limit: Int): List<VerbForm>

    /**
     * Verbs in [categories] that have all six persons there, of at most [maxRank] in the ranking if it is given. Only their
     * answers are read, no explanations.
     */
    suspend fun sudokuColumns(categories: Set<VerbCategory>, maxRank: Int? = null): List<SudokuColumnSource>

    /**
     * Forms in [categories] that can stand in a crossword: one answer of one word that fits. Only their answers are read, no
     * explanations. Those switched off in practice are among them and say so, because a board laid before still needs them.
     */
    suspend fun crosswordForms(categories: Set<VerbCategory>): List<CrosswordForm>

    /** Every verb by its infinitive, in the order of the alphabet, without its forms. */
    suspend fun verbNames(): List<VerbName>

    /** What a practice set can be chosen from. Content switched off in practice counts too. */
    suspend fun practiceChoices(): PracticeChoices

    suspend fun practiceExclusions(): PracticeExclusions

    /**
     * Switches one verb or one form on or off for rounds planned from now on. Repeating it changes nothing. The open
     * round, grades, due days and the content stay as they are, and so do the separate switches of a verb's forms.
     */
    suspend fun setInPractice(target: PracticeTarget, id: String, isIn: Boolean)

    /** Switches on this verb and every form of it that is off on its own. */
    suspend fun includeWholeVerb(verbId: String)

    /** Switches on everything, also what has been withdrawn since. */
    suspend fun clearExclusions()

    /** IDs of verbs marked by the owner. A withdrawn verb stays among them and is back with its star once it returns. */
    suspend fun favorites(): Set<String>

    /** Repeating it changes nothing. */
    suspend fun setFavorite(verbId: String, isFavorite: Boolean)

    /** What the validator needs in order to check a pack that refers to existing content. */
    suspend fun knownContent(references: PackReferences): KnownContent

    /**
     * Everything needed to compare [parsed] with the library, withdrawn records included, read in one go.
     * Records changed by batches newer than [draftBase] count as corrections of the pack; so do manual edits, always.
     */
    suspend fun excerptFor(parsed: ParsedPack, draftBase: Long = Long.MAX_VALUE): LibraryExcerpt
}

/**
 * [hasExamples] means that some content is a trial sample whose language nobody has approved.
 * [canUndo] means that [ChangeHistory] has a change to undo.
 */
data class LibrarySummary(
    val verbs: Int,
    val forms: Int,
    val builds: Int,
    val notes: Int,
    val exercises: Int,
    val hasExamples: Boolean,
    val canUndo: Boolean = false,
    /** Example sentences, which are not questions. */
    val examples: Int = 0,
)

data class Page(val limit: Int = 50, val offset: Int = 0)

data class VerbEntry(val verb: Verb, val forms: List<VerbForm>, val notApplicable: List<NotApplicable>) {
    /** In display order. A tense known only from its confirmed gaps does not count. */
    val tensesWithForms: List<VerbCategory> get() = forms.map { it.slot.category }.distinct().sorted()
}

data class LibraryExercise(val exercise: Exercise, val revision: Int)

/** Only sentences whose target form can be practised count. */
data class ExerciseChoices(
    val levels: List<Level>,
    val topics: List<String>,
    val sentences: Int,
    /** At least one sentence may be asked without its tense, or without its person. */
    val canHideCategory: Boolean = false,
    val canHidePerson: Boolean = false,
)

/** Which hints of a sentence may be left out, because every answer that then makes sense is accepted. */
data class HintPermission(val canHideCategory: Boolean = false, val canHidePerson: Boolean = false)

/** What a question may show before it is answered. */
data class FormTitle(val slot: FormSlot, val verb: Verb)

/** Just enough to find a verb and tick it on a list. */
data class VerbName(val id: String, val lemma: String, val searchKey: String, val pl: String)

data class FormCandidate(val formId: String, val slot: FormSlot, val revision: Int)

/** [target] is the slot of the first form of the exercise. */
data class ExerciseCandidate(val exerciseId: String, val target: FormSlot, val revision: Int)

/**
 * An empty set or a null [maxRank] means no restriction, but no [categories] leave out the advanced ones, see
 * [withAdvanced].
 * In [regularities] and [pronominal] a null element selects verbs with no data, which are never guessed.
 * To leave out pronominal verbs use [NON_PRONOMINAL_OR_UNKNOWN], not false alone.
 */
data class FormFilter(
    val categories: Set<VerbCategory> = emptySet(),
    val persons: Set<Person> = emptySet(),
    /** Narrows persons further, e.g. *usted* without *él*. Forms without a person then need [Person.NONE] in [persons]. */
    val pronouns: Set<String> = emptySet(),
    val regularities: Set<Regularity?> = emptySet(),
    val pronominal: Set<Boolean?> = emptySet(),
    val maxRank: Int? = null,
    /** Only matters together with [maxRank]. */
    val includeUnranked: Boolean = false,
    /** Endings of the infinitive out of [INFINITIVE_ENDINGS], see [infinitiveEnding]. */
    val endings: Set<String> = emptySet(),
    val favoritesOnly: Boolean = false,
    /** Only matters while [categories] are empty: true means every tense, false every tense but [VerbCategory.isAdvanced]. */
    val withAdvanced: Boolean = false,
    /** Only this verb. Rounds started from its screen use it; the set of the user never does. */
    val verbId: String? = null,
    /** Only these verbs, however many. IDs that the library does not have now simply match nothing. */
    val verbIds: Set<String> = emptySet(),
    /** How a form departs from the regular pattern, see [FormChange.of]. A form without an explanation then never matches. */
    val changeKinds: Set<ChangeKind> = emptySet(),
) {
    /** Tenses to ask about. Empty when there is no restriction at all. */
    val askedCategories: Set<VerbCategory>
        get() = if (categories.isNotEmpty() || withAdvanced) categories else BASIC_CATEGORIES

    /** Cues that may be shown for [slot], or null when [pronouns] rule the form out. */
    fun allowedPronouns(slot: FormSlot): List<String>? {
        val all = slot.category.pronouns(slot.person)
        return when {
            pronouns.isEmpty() -> all
            slot.person == Person.NONE -> all.takeIf { Person.NONE in persons }
            else -> all.filter { it in pronouns }.ifEmpty { null }
        }
    }

    /** A pack does not say which pronoun a sentence implies, so every cue of its person has to be allowed. */
    fun allowsSentence(target: FormSlot): Boolean =
        allowedPronouns(target) == target.category.pronouns(target.person)

    companion object {
        private val BASIC_CATEGORIES = VerbCategory.entries.filterNot { it.isAdvanced }.toSet()

        /**
         * For [pronominal]: every verb that is not known to be pronominal. The bundled packs state only true and leave
         * the field out otherwise, so false alone would match none of their verbs.
         */
        val NON_PRONOMINAL_OR_UNKNOWN: Set<Boolean?> = setOf(false, null)
    }
}
