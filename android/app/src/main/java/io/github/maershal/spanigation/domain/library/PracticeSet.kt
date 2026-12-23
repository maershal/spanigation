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
)

/** How much one set holds, whether due today or not. */
data class PoolSize(val cards: Int, val verbs: Int) {
    companion object {
        fun of(candidates: List<FormCandidate>) =
            PoolSize(candidates.size, candidates.distinctBy { it.slot.verbId }.size)
    }
}

/**
 * A set being chosen. Unlike in [FormFilter], every selected tense and person is listed, so nothing selected is
 * different from everything selected. Restrictions that the screen does not show yet are only carried over, so that
 * applying a set never drops them; [cleared] does.
 */
data class PracticeSetDraft(
    val choices: PracticeChoices,
    val categories: Set<VerbCategory>,
    val persons: Set<Person>,
    val maxRank: Int?,
    val includeUnranked: Boolean,
    val pronouns: Set<String> = emptySet(),
    val regularities: Set<Regularity?> = emptySet(),
    val pronominal: Set<Boolean?> = emptySet(),
    /** The stored set names [Person.NONE], which is never a part of [persons]. */
    val includeNoPerson: Boolean = false,
) {
    /** Also tenses of the stored set that have left the library, so that they can be switched off. */
    val offeredCategories: List<VerbCategory> = (choices.categories + categories).distinct().sorted()

    /** Null means every verb. Places that would not leave out any ranked verb are not offered. */
    val offeredRanks: List<Int?> =
        listOf(null) + (RANKS.filter { it < (choices.lastRank ?: 0) } + listOfNotNull(maxRank)).distinct().sorted()

    val isUnrestricted: Boolean get() = toFilter() == FormFilter()

    /** Commands alone never ask for *yo*. */
    val isWithoutFirstPerson: Boolean
        get() = categories.any { it.group == CategoryGroup.IMPERATIVO } &&
            categories.none { Person.FIRST_SINGULAR in it.persons }

    fun withCategories(changed: Collection<VerbCategory>, isSelected: Boolean) =
        copy(categories = if (isSelected) categories + changed else categories - changed.toSet())

    fun withPersons(changed: Collection<Person>, isSelected: Boolean) =
        copy(persons = if (isSelected) persons + changed else persons - changed.toSet())

    fun cleared() = of(FormFilter(), choices)

    /**
     * Null when no tense or nobody at all is selected. Everything selected gives no restriction, so that a tense imported
     * later joins the set by itself.
     */
    fun toFilter(): FormFilter? {
        val allPersons = if (includeNoPerson) persons + Person.NONE else persons
        if (categories.isEmpty() && choices.categories.isNotEmpty() || allPersons.isEmpty()) return null
        return FormFilter(
            categories = if (categories.containsAll(choices.categories)) emptySet() else categories,
            // With Person.NONE the list stays explicit, because it matters together with pronouns.
            persons = if (!includeNoPerson && persons.containsAll(ALL_PERSONS)) emptySet() else allPersons,
            pronouns = pronouns,
            regularities = regularities,
            pronominal = pronominal,
            maxRank = maxRank,
            includeUnranked = maxRank != null && includeUnranked,
        )
    }

    companion object {
        val ALL_PERSONS: List<Person> = Person.entries - Person.NONE
        private val RANKS = listOf(50, 100, 200, 300, 500, 1000)

        fun of(filter: FormFilter, choices: PracticeChoices) = PracticeSetDraft(
            choices = choices,
            categories = filter.categories.ifEmpty { choices.categories.toSet() },
            persons = filter.persons.ifEmpty { ALL_PERSONS.toSet() } - Person.NONE,
            maxRank = filter.maxRank,
            includeUnranked = filter.includeUnranked,
            pronouns = filter.pronouns,
            regularities = filter.regularities,
            pronominal = filter.pronominal,
            includeNoPerson = Person.NONE in filter.persons,
        )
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
