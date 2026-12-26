package io.github.maershal.spanigation.domain.course

import io.github.maershal.spanigation.domain.content.FormBuild
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.content.searchKey
import io.github.maershal.spanigation.domain.library.ChangeKind
import io.github.maershal.spanigation.domain.library.FormChange

/** What decides about the level of a form. [kind] is null when the library does not explain how the form is built. */
data class CourseForm(
    val slot: FormSlot,
    val lemma: String,
    val isPronominal: Boolean,
    val rank: Int?,
    val kind: ChangeKind?,
    val stemTags: Set<String> = emptySet(),
) {
    val hasBuild: Boolean get() = kind != null

    /** *ar*, *er* or *ir*, also for *oír* and *levantarse*. */
    val ending: String get() = searchKey(lemma).removeSuffix("se").takeLast(2)

    companion object {
        /** Of several explained variants the first answer decides, so that a form always has the same level. */
        fun of(form: VerbForm, lemma: String, isPronominal: Boolean, rank: Int?, builds: List<FormBuild>): CourseForm {
            val build = builds.firstOrNull { it.answer == form.answers.first() } ?: builds.firstOrNull()
            val change = build?.let { FormChange.of(form.slot, it) }
            return CourseForm(form.slot, lemma, isPronominal, rank, change?.kind, change?.stemTags.orEmpty())
        }
    }
}

/**
 * Chooses forms of one tense. It looks at the form alone and never at the regularity of its verb, because regular verbs have
 * forms with another spelling and irregular ones are mostly regular. An empty [endings] and a null limit exclude nothing.
 */
data class CourseRule(
    val kinds: Set<ChangeKind>,
    val endings: Set<String> = emptySet(),
    val isPronominal: Boolean? = null,
    /** A verb without a place in the ranking does not pass any limit. */
    val maxRank: Int? = null,
    /** Changes of the stem, of which a form of the kind [ChangeKind.STEM] needs at least one. Null takes them all. */
    val stemTags: Set<String>? = null,
    /** Takes also forms without an explanation, e.g. *vaya*, which have to be learned one by one. */
    val withUnexplained: Boolean = false,
) {
    fun accepts(form: CourseForm): Boolean {
        if (endings.isNotEmpty() && form.ending !in endings) return false
        if (isPronominal != null && form.isPronominal != isPronominal) return false
        if (maxRank != null && (form.rank == null || form.rank > maxRank)) return false
        val kind = form.kind ?: return withUnexplained
        if (kind !in kinds) return false
        return kind != ChangeKind.STEM || stemTags == null || form.stemTags.any { it in stemTags }
    }
}
