package io.github.maershal.spanigation.domain.library

import io.github.maershal.spanigation.domain.content.CategoryGroup
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Regularity
import io.github.maershal.spanigation.domain.content.VerbCategory

/** What the library offers for a practice set. Withdrawn content does not count. */
data class PracticeChoices(
    /** Tenses with at least one form, in display order. */
    val categories: List<VerbCategory>,
    /** The last place taken in the ranking, or null when no verb has a place. */
    val lastRank: Int?,
    val unrankedVerbs: Int,
    /** Nobody has said about some verb whether it is regular. */
    val hasUnknownRegularity: Boolean = false,
    val favorites: Int = 0,
)

/** How much one set holds, whether due today or not. */
data class PoolSize(val cards: Int, val verbs: Int) {
    companion object {
        fun of(candidates: List<FormCandidate>) =
            PoolSize(candidates.size, candidates.distinctBy { it.slot.verbId }.size)
    }
}

/** What is missing in a [PracticeSetDraft], so that no question could be asked. */
enum class MissingChoice { TENSE_OR_PERSON, REGULARITY, ENDING }

/**
 * A set being chosen. Unlike in [FormFilter], everything selected is listed, so nothing selected is different from
 * everything selected.
 */
data class PracticeSetDraft(
    val choices: PracticeChoices,
    val categories: Set<VerbCategory>,
    val persons: Set<Person>,
    val maxRank: Int?,
    val includeUnranked: Boolean,
    /** Pronouns of [persons] that no question may ask with, e.g. *usted*. At least one pronoun of every person is left. */
    val skippedPronouns: Set<String> = emptySet(),
    val regularities: Set<Regularity?>,
    val endings: Set<String> = INFINITIVE_ENDINGS.toSet(),
    /** One of [PRONOMINAL_CHOICES]. A stored set may hold another one, which is then only carried over. */
    val pronominal: Set<Boolean?> = emptySet(),
    val favoritesOnly: Boolean = false,
    /**
     * Whether gerunds and participles stay although some persons are left out. [Person.NONE] itself is never a part of
     * [persons], and it needs no choice while all of them are selected.
     */
    val includeNoPerson: Boolean = false,
    /** Empty means every verb. */
    val verbIds: Set<String> = emptySet(),
    /**
     * Empty means every form, also one without an explanation. All kinds together still leave such forms out, so unlike
     * other choices they are never the same as none.
     */
    val changeKinds: Set<ChangeKind> = emptySet(),
) {
    /** Also tenses of the stored set that have left the library, so that they can be switched off. */
    val offeredCategories: List<VerbCategory> = (choices.categories + categories).distinct().sorted()

    /** Some of the chosen tenses have no persons, so choosing persons would silently leave them out. */
    val canIncludeNoPerson: Boolean
        get() = categories.any { Person.NONE in it.persons } && !persons.containsAll(ALL_PERSONS)

    /** Null means every verb. Places that would not leave out any ranked verb are not offered. */
    val offeredRanks: List<Int?> =
        listOf(null) + (RANKS.filter { it < (choices.lastRank ?: 0) } + listOfNotNull(maxRank)).distinct().sorted()

    /** Null stands for verbs with no data. */
    val offeredRegularities: List<Regularity?> =
        regularitiesWith(unknown = choices.hasUnknownRegularity || null in regularities)

    val isUnrestricted: Boolean get() = toFilter() == FormFilter()

    /** Commands alone never ask for *yo*. */
    val isWithoutFirstPerson: Boolean
        get() = categories.any { it.group == CategoryGroup.IMPERATIVO } &&
            categories.none { Person.FIRST_SINGULAR in it.persons }

    /** Null when the set can be used. */
    val missing: MissingChoice?
        get() = when {
            categories.isEmpty() && choices.categories.isNotEmpty() || persons.isEmpty() && !includeNoPerson ->
                MissingChoice.TENSE_OR_PERSON
            regularities.isEmpty() -> MissingChoice.REGULARITY
            endings.isEmpty() -> MissingChoice.ENDING
            else -> null
        }

    /**
     * Pronouns of [person] that can be chosen one by one: *él*, *ella* and *usted*, but not both genders of one person.
     * Empty when the chosen tenses leave no choice.
     */
    fun offeredPronouns(person: Person): List<String> =
        if (person in PERSONS_WITH_USTED) pronounsIn(categories, person).takeIf { it.size > 1 }.orEmpty() else emptyList()

    fun isSelected(person: Person, pronoun: String): Boolean = person in persons && pronoun !in skippedPronouns

    fun withCategories(changed: Collection<VerbCategory>, isSelected: Boolean) =
        copy(categories = if (isSelected) categories + changed else categories - changed.toSet())

    /** A person comes back with all pronouns. */
    fun withPersons(changed: Collection<Person>, isSelected: Boolean) = copy(
        persons = if (isSelected) persons + changed else persons - changed.toSet(),
        skippedPronouns = skippedPronouns - changed.flatMap { it.pronouns }.toSet(),
    )

    /** The last pronoun switches the whole person off, and the first one switches it on for that pronoun alone. */
    fun withPronoun(person: Person, pronoun: String, isSelected: Boolean): PracticeSetDraft {
        val before = person.pronouns.filter { isSelected(person, it) }.toSet()
        val after = if (isSelected) before + pronoun else before - pronoun
        if (after.none { it in offeredPronouns(person) }) return withPersons(listOf(person), isSelected = false)
        return copy(
            persons = persons + person,
            skippedPronouns = skippedPronouns - person.pronouns.toSet() + (person.pronouns - after),
        )
    }

    fun withRegularity(changed: Regularity?, isSelected: Boolean) =
        copy(regularities = if (isSelected) regularities + changed else regularities - changed)

    fun withEnding(changed: String, isSelected: Boolean) =
        copy(endings = if (isSelected) endings + changed else endings - changed)

    fun withVerbs(changed: Collection<String>, isSelected: Boolean) =
        copy(verbIds = if (isSelected) verbIds + changed else verbIds - changed.toSet())

    fun withChangeKind(changed: ChangeKind, isSelected: Boolean) =
        copy(changeKinds = if (isSelected) changeKinds + changed else changeKinds - changed)

    fun cleared() = of(FormFilter(), choices)

    /**
     * Null when something is [missing]. Everything selected gives no restriction, so that a tense imported later joins
     * the set by itself. An advanced one joins only when all advanced ones offered now are selected too.
     */
    fun toFilter(): FormFilter? {
        if (missing != null) return null
        val asked = persons.flatMap { it.pronouns }
        val pronouns = if (asked.any { it in skippedPronouns }) asked.toSet() - skippedPronouns else emptySet()
        val areAllPersons = persons.containsAll(ALL_PERSONS)
        val (advanced, basic) = choices.categories.partition { it.isAdvanced }
        val areAllTenses = categories.containsAll(choices.categories)
        val areAllBasic = basic.isNotEmpty() && categories.containsAll(basic) && categories.none { it.isAdvanced }
        return FormFilter(
            categories = if (areAllTenses || areAllBasic) emptySet() else categories,
            persons = when {
                areAllPersons && pronouns.isEmpty() -> emptySet()
                // Leaving out one pronoun says nothing about forms without a person, and pronouns alone would drop them.
                areAllPersons || includeNoPerson -> persons + Person.NONE
                else -> persons
            },
            pronouns = pronouns,
            regularities = if (regularities.containsAll(offeredRegularities)) emptySet() else regularities,
            pronominal = pronominal,
            maxRank = maxRank,
            includeUnranked = maxRank != null && includeUnranked,
            endings = if (endings.containsAll(INFINITIVE_ENDINGS)) emptySet() else endings,
            favoritesOnly = favoritesOnly,
            withAdvanced = areAllTenses && advanced.isNotEmpty(),
            verbIds = verbIds,
            changeKinds = changeKinds,
        )
    }

    companion object {
        val ALL_PERSONS: List<Person> = Person.entries - Person.NONE

        /** Every verb, only pronominal ones, only the others. */
        val PRONOMINAL_CHOICES: List<Set<Boolean?>> =
            listOf(emptySet(), setOf(true), FormFilter.NON_PRONOMINAL_OR_UNKNOWN)
        private val PERSONS_WITH_USTED = setOf(Person.THIRD_SINGULAR, Person.THIRD_PLURAL)
        private val RANKS = listOf(50, 100, 200, 300, 500, 1000)

        private fun regularitiesWith(unknown: Boolean): List<Regularity?> =
            if (unknown) Regularity.entries + listOf(null) else Regularity.entries

        fun of(filter: FormFilter, choices: PracticeChoices): PracticeSetDraft {
            // A person whose pronouns are all ruled out is not asked for at all.
            val persons = (filter.persons.ifEmpty { ALL_PERSONS.toSet() } - Person.NONE)
                .filterTo(mutableSetOf()) { filter.pronouns.isEmpty() || it.pronouns.any(filter.pronouns::contains) }
            return PracticeSetDraft(
                choices = choices,
                categories = filter.categories.ifEmpty {
                    choices.categories.filterTo(mutableSetOf()) { filter.withAdvanced || !it.isAdvanced }
                },
                persons = persons,
                maxRank = filter.maxRank,
                includeUnranked = filter.includeUnranked,
                skippedPronouns = if (filter.pronouns.isEmpty()) {
                    emptySet()
                } else {
                    persons.flatMap { it.pronouns }.toSet() - filter.pronouns
                },
                regularities = filter.regularities.ifEmpty { regularitiesWith(choices.hasUnknownRegularity).toSet() },
                endings = filter.endings.ifEmpty { INFINITIVE_ENDINGS.toSet() },
                pronominal = filter.pronominal,
                favoritesOnly = filter.favoritesOnly,
                includeNoPerson = Person.NONE in filter.persons && !persons.containsAll(ALL_PERSONS),
                verbIds = filter.verbIds,
                changeKinds = filter.changeKinds,
            )
        }
    }
}

/** Pronouns that [categories] use for [person]: commands alone address only *usted*, not *él* or *ella*. */
fun pronounsIn(categories: Collection<VerbCategory>, person: Person): List<String> {
    val used = categories.flatMap { it.pronouns(person) }
    return person.pronouns.filter { it in used }.ifEmpty { person.pronouns }
}

/** Whether [slots] cover several verbs and several persons. */
fun isMixed(slots: List<FormSlot>): Boolean =
    slots.distinctBy { it.verbId }.size > 1 && slots.map { it.person }.filter { it != Person.NONE }.distinct().size > 1
