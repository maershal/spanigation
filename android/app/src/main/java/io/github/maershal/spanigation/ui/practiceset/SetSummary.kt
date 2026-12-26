package io.github.maershal.spanigation.ui.practiceset

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Regularity
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.ChangeKind
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.INFINITIVE_ENDINGS
import io.github.maershal.spanigation.domain.library.VerbList
import io.github.maershal.spanigation.domain.library.pronounsIn
import io.github.maershal.spanigation.ui.polishPlural
import io.github.maershal.spanigation.ui.pronounsLabel
import io.github.maershal.spanigation.ui.spanish

/** A longer list of tenses would push everything else off the screen. */
private const val NAMED_TENSES = 4

@Composable
internal fun namesOf(tenses: List<VerbCategory>): AnnotatedString {
    // One tense is never hidden behind "1 more": its name takes no more room than that.
    val named = if (tenses.size > NAMED_TENSES + 1) tenses.take(NAMED_TENSES) else tenses
    return buildAnnotatedString {
        append(spanish(named.joinToString(", ") { it.nameEs }))
        if (named.size < tenses.size) append(stringResource(R.string.today_more_tenses, tenses.size - named.size))
    }
}

@Composable
internal fun personsOf(set: FormFilter, tenses: List<VerbCategory>): AnnotatedString {
    if (set.persons.isEmpty() && set.pronouns.isEmpty()) return AnnotatedString(stringResource(R.string.set_all_persons))
    if (set.persons == setOf(Person.NONE)) return AnnotatedString(stringResource(R.string.set_non_finite))
    val asked = set.persons.ifEmpty { Person.entries.toSet() }.sorted()
        .map { person -> pronounsIn(tenses, person).filter { set.pronouns.isEmpty() || it in set.pronouns } }
    return spanish(asked.filter { it.isNotEmpty() }.joinToString(", ") { pronounsLabel(it) })
}

/** What else narrows the verbs and their forms besides the place in the ranking, or null when nothing does. */
@Composable
internal fun kindsOf(set: FormFilter): AnnotatedString? = joined(
    changesOf(set) + listOfNotNull(
        AnnotatedString(stringResource(R.string.favorites)).takeIf { set.favoritesOnly },
        if (set.verbIds.isEmpty()) null else AnnotatedString(chosenVerbs(set.verbIds.size)),
    ),
)

/** Which verbs [set] asks about, or null for every verb. A list of [lists] is named when the set holds exactly its verbs. */
@Composable
internal fun verbsOf(set: FormFilter, lists: List<VerbList>): AnnotatedString? {
    val list = lists.find { it.verbIds == set.verbIds }
    val rank = set.maxRank
    return joined(
        listOfNotNull(
            when {
                set.verbIds.isEmpty() -> null
                list != null -> stringResource(R.string.set_list_chosen, list.name, list.verbIds.size)
                else -> chosenVerbs(set.verbIds.size)
            },
            if (set.favoritesOnly) stringResource(R.string.favorites) else null,
            when {
                rank == null -> null
                set.includeUnranked -> stringResource(R.string.set_rank_and_unranked, rank)
                else -> stringResource(R.string.set_rank, rank)
            },
        ).map { AnnotatedString(it) },
    )
}

/** Regularity, kinds of changes, pronominal verbs and endings, each only when it leaves something out. */
@Composable
internal fun changesOf(set: FormFilter): List<AnnotatedString> {
    val regularity = when (set.regularities) {
        emptySet<Regularity?>() -> null
        setOf(Regularity.REGULAR) -> R.string.today_only_regular
        setOf(Regularity.IRREGULAR) -> R.string.today_only_irregular
        setOf(null) -> R.string.today_only_unknown
        setOf(Regularity.REGULAR, null) -> R.string.today_no_irregular
        setOf(Regularity.IRREGULAR, null) -> R.string.today_no_regular
        else -> R.string.today_no_unknown
    }
    val pronominal = when (set.pronominal) {
        setOf(true) -> R.string.today_only_pronominal
        FormFilter.NON_PRONOMINAL_OR_UNKNOWN -> R.string.set_pronominal_none
        // The app stores no other choice.
        else -> null
    }
    val changes = set.changeKinds.sorted().map { stringResource(it.label) }.joinToString(", ")
    val endings = INFINITIVE_ENDINGS.filter { it in set.endings }.joinToString("/") { "-$it" }
    return listOfNotNull(
        regularity?.let { AnnotatedString(stringResource(it)) },
        AnnotatedString(changes).takeIf { changes.isNotEmpty() },
        pronominal?.let { AnnotatedString(stringResource(it)) },
        spanish(endings).takeIf { endings.isNotEmpty() },
    )
}

@get:StringRes
internal val ChangeKind.label: Int
    get() = when (this) {
        ChangeKind.REGULAR -> R.string.change_regular
        ChangeKind.ACCENT -> R.string.change_accent
        ChangeKind.SPELLING -> R.string.change_spelling
        ChangeKind.STEM -> R.string.change_stem
        ChangeKind.IRREGULAR -> R.string.change_irregular
    }

@Composable
internal fun chosenVerbs(count: Int): String = stringResource(
    polishPlural(count, R.string.set_selected_verbs_one, R.string.set_selected_verbs_few, R.string.set_selected_verbs_many),
    count,
)

/** Null when there is nothing to join. */
internal fun joined(parts: List<AnnotatedString>): AnnotatedString? {
    if (parts.isEmpty()) return null
    return buildAnnotatedString {
        parts.forEachIndexed { index, part ->
            if (index > 0) append(" · ")
            append(part)
        }
    }
}
