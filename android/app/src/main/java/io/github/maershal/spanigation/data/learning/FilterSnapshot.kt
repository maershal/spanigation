package io.github.maershal.spanigation.data.learning

import io.github.maershal.spanigation.domain.content.Level
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Regularity
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.library.ChangeKind
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.INFINITIVE_ENDINGS
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Filters of a stored round. Uses content codes instead of names of Kotlin constants, and every field has
 * a default, so old rounds stay readable after a constant is renamed or a filter is added.
 */
@Serializable
internal data class FilterSnapshot(
    val categories: List<String> = emptyList(),
    val persons: List<String> = emptyList(),
    val pronouns: List<String> = emptyList(),
    val regularities: List<String?> = emptyList(),
    val pronominal: List<Boolean?> = emptyList(),
    val maxRank: Int? = null,
    val includeUnranked: Boolean = false,
    val levels: List<String> = emptyList(),
    val topics: List<String> = emptyList(),
    val hideCategory: Boolean = false,
    val hidePerson: Boolean = false,
    val endings: List<String> = emptyList(),
    val favoritesOnly: Boolean = false,
    val withAdvanced: Boolean = false,
    val exerciseIds: List<String> = emptyList(),
    val verbChoice: List<String> = emptyList(),
    val verbId: String? = null,
    val formIds: List<String> = emptyList(),
    val verbIds: List<String> = emptyList(),
    val changeKinds: List<String> = emptyList(),
    val courseStepId: String? = null,
    val isCourseCheck: Boolean = false,
) {
    fun toDomain() = SessionFilter(
        forms = FormFilter(
            categories = categories.mapTo(mutableSetOf()) { known(it, VerbCategory.fromCode(it)) },
            persons = persons.mapTo(mutableSetOf()) { known(it, Person.fromCode(it)) },
            pronouns = pronouns.toSet(),
            regularities = regularities.mapTo(mutableSetOf()) { code -> code?.let { known(it, Regularity.fromCode(it)) } },
            pronominal = pronominal.toSet(),
            maxRank = maxRank,
            includeUnranked = includeUnranked,
            endings = endings.mapTo(mutableSetOf()) { ending -> known(ending, ending.takeIf { it in INFINITIVE_ENDINGS }) },
            favoritesOnly = favoritesOnly,
            withAdvanced = withAdvanced,
            verbId = verbId,
            verbIds = verbIds.toSet(),
            changeKinds = changeKinds.mapTo(mutableSetOf()) { code -> known(code, ChangeKind.entries.find { it.name == code }) },
        ),
        levels = levels.mapTo(mutableSetOf()) { Level.valueOf(it) },
        topics = topics.toSet(),
        hideCategory = hideCategory,
        hidePerson = hidePerson,
        exerciseIds = exerciseIds.toSet(),
        verbChoice = verbChoice.toSet(),
        formIds = formIds.toSet(),
        courseStepId = courseStepId,
        isCourseCheck = isCourseCheck,
    )

    private fun <T : Any> known(code: String, value: T?): T = checkNotNull(value) { "Unknown code in a stored filter: $code" }

    companion object {
        fun encode(filter: SessionFilter): String = Json.encodeToString(
            FilterSnapshot(
                categories = filter.forms.categories.map { it.code },
                persons = filter.forms.persons.map { it.code },
                pronouns = filter.forms.pronouns.toList(),
                regularities = filter.forms.regularities.map { it?.code },
                pronominal = filter.forms.pronominal.toList(),
                maxRank = filter.forms.maxRank,
                includeUnranked = filter.forms.includeUnranked,
                levels = filter.levels.map { it.name },
                topics = filter.topics.toList(),
                hideCategory = filter.hideCategory,
                hidePerson = filter.hidePerson,
                endings = filter.forms.endings.toList(),
                favoritesOnly = filter.forms.favoritesOnly,
                withAdvanced = filter.forms.withAdvanced,
                exerciseIds = filter.exerciseIds.toList(),
                verbChoice = filter.verbChoice.toList(),
                verbId = filter.forms.verbId,
                formIds = filter.formIds.toList(),
                verbIds = filter.forms.verbIds.sorted(),
                changeKinds = filter.forms.changeKinds.map { it.name }.sorted(),
                courseStepId = filter.courseStepId,
                isCourseCheck = filter.isCourseCheck,
            ),
        )

        /** Null for a text that cannot be read, e.g. one naming a tense this version does not know. */
        fun decodeOrNull(text: String): SessionFilter? = try {
            Json.decodeFromString<FilterSnapshot>(text).toDomain()
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: IllegalStateException) {
            null
        }
    }
}
