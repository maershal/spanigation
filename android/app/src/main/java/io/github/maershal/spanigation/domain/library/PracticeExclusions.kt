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
