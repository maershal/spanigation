package io.github.maershal.spanigation.domain.library

import io.github.maershal.spanigation.domain.content.FormSlot

/** What the owner can switch off in practice. The names are stored in the database. */
enum class PracticeTarget { VERB, FORM }

/**
 * Content the owner has switched off in practice. Everything else is on, new content too. Verbs and forms are
 * independent: a form switched off on its own stays off after its verb has been switched on again.
 */
data class PracticeExclusions(
    val verbIds: Set<String> = emptySet(),
    val formIds: Set<String> = emptySet(),
) {
    /** Whether a new round may ask for [slot], in a card or as the target of a sentence. */
    fun allows(slot: FormSlot): Boolean = slot.verbId !in verbIds && slot.formId !in formIds
}

/** How much of one verb is practised. [formsOn] counts forms not switched off on their own, whether or not the verb [isOn]. */
data class VerbPractice(val isOn: Boolean, val formsOn: Int, val forms: Int) {
    /** Forms that a new round may ask for. */
    val practised: Int get() = if (isOn) formsOn else 0

    /** Something can be practised here, but nothing is. A verb without forms has no data, which is not the same. */
    val isSwitchedOff: Boolean get() = forms > 0 && practised == 0

    val isWhole: Boolean get() = isOn && formsOn == forms
}

/** What the owner has decided about verbs and forms. No import or undoing it ever changes that. */
data class VerbMarks(val exclusions: PracticeExclusions = PracticeExclusions(), val favorites: Set<String> = emptySet()) {
    fun practiceOf(entry: VerbEntry) = VerbPractice(
        isOn = entry.verb.id !in exclusions.verbIds,
        formsOn = entry.forms.count { it.id !in exclusions.formIds },
        forms = entry.forms.size,
    )
}

suspend fun LibraryRepository.verbMarks() = VerbMarks(practiceExclusions(), favorites())
