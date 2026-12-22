package io.github.maershal.spanigation.ui.library

import androidx.annotation.StringRes
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.CategoryGroup
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.VerbEntry

/** Polish names for groups of the registry. Only a way of showing them: codes, names and persons stay there. */
enum class TenseTab(@param:StringRes val label: Int, private vararg val groups: CategoryGroup) {
    INDICATIVE(R.string.tenses_indicative, CategoryGroup.INDICATIVO_START, CategoryGroup.INDICATIVO_FURTHER),
    SUBJUNCTIVE(R.string.tenses_subjunctive, CategoryGroup.SUBJUNTIVO),
    OTHER(R.string.tenses_other, CategoryGroup.IMPERATIVO, CategoryGroup.NON_FINITE, CategoryGroup.PERIPHRASIS);

    val tenses: List<VerbCategory> get() = VerbCategory.entries.filter { it.group in groups }

    companion object {
        fun of(tense: VerbCategory): TenseTab = entries.first { tense.group in it.groups }
    }
}

/** The library has [forms] out of [possible], which leaves out confirmed gaps. */
data class TenseCoverage(val tense: VerbCategory, val forms: Int, val possible: Int)

/** Tenses of [tab] with anything to unfold: a form or a confirmed gap with its reason. The others have no data. */
fun VerbEntry.coverage(tab: TenseTab): List<TenseCoverage> = tab.tenses.mapNotNull { tense ->
    val known = forms.map { it.slot }.filter { it.category == tense }.toSet()
    val gaps = notApplicable.map { it.slot }.filter { it.category == tense }.toSet() - known
    TenseCoverage(tense, known.size, tense.persons.size - gaps.size).takeIf { known.isNotEmpty() || gaps.isNotEmpty() }
}
