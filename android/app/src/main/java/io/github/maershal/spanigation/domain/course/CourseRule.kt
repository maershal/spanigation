package io.github.maershal.spanigation.domain.course

import io.github.maershal.spanigation.domain.content.FormBuild
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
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
    /** The verb changes in this tense for *él*, but not for *nosotros* or *vosotros*: *demuestra, demostramos*. */
    val alternates: Boolean = false,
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

        /** Fills in [alternates], which takes all [forms] of a tense and not a single one. */
        fun withAlternations(forms: List<CourseForm>): List<CourseForm> {
            fun CourseForm.belongsTo(vararg persons: Person) = slot.person in persons
            val alternating = forms.groupBy { it.slot.verbId to it.slot.category }.filterValues { all ->
                all.any { it.belongsTo(Person.THIRD_SINGULAR) && (it.kind == ChangeKind.STEM || it.kind == ChangeKind.ACCENT) } &&
                    all.any { it.belongsTo(Person.FIRST_PLURAL, Person.SECOND_PLURAL) && it.kind == ChangeKind.REGULAR }
            }.keys
            return forms.map { if (it.slot.verbId to it.slot.category in alternating) it.copy(alternates = true) else it }
        }
    }
}

/**
 * Chooses forms of one tense. It looks at the form and not at the regularity of its verb, because regular verbs have forms
 * with another spelling and irregular ones are mostly regular. Only a level of regular forms alone leaves out verbs that
 * alternate: the explanation of *demostramos* speaks of *o → ue*. An empty [endings] and a null limit exclude nothing.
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
        if (kind !in kinds || (form.alternates && kinds == REGULAR_ONLY)) return false
        return kind != ChangeKind.STEM || stemTags == null || form.stemTags.any { it in stemTags }
    }

    private companion object {
        val REGULAR_ONLY = setOf(ChangeKind.REGULAR)
    }
}
