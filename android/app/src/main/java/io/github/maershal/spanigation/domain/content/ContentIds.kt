package io.github.maershal.spanigation.domain.content

/**
 * One cell of a verb's conjugation table. Its [formId] depends only on these three values,
 * so correcting an answer, a translation or a lemma never changes the ID or the learning history.
 */
data class FormSlot(val verbId: String, val category: VerbCategory, val person: Person) {
    val formId: String get() = "$verbId.${category.idCode}.${person.code}"

    companion object {
        private val tails: Map<String, Pair<VerbCategory, Person>> = buildMap {
            for (category in VerbCategory.entries) {
                for (person in category.persons) put("${category.idCode}.${person.code}", category to person)
            }
        }

        /** Returns null when [formId] has a wrong shape, an unknown category or a disallowed person. */
        fun parse(formId: String): FormSlot? {
            val verbId = formId.substringBefore('.', missingDelimiterValue = "")
            if (!ContentIds.isShortId(verbId)) return null
            val (category, person) = tails[formId.substring(verbId.length + 1)] ?: return null
            return FormSlot(verbId, category, person)
        }
    }
}

object ContentIds {
    const val MAX_SHORT_ID = 64
    const val MAX_LONG_ID = 96

    private val shortId = Regex("[a-z0-9][a-z0-9_-]*")
    private val exerciseId = Regex("[a-z0-9][a-z0-9_-]*(\\.[a-z0-9][a-z0-9_-]*)*")

    /** Shape of `packId` and `verbs[].id`. */
    fun isShortId(value: String): Boolean = value.length <= MAX_SHORT_ID && shortId.matches(value)

    fun isExerciseId(value: String): Boolean = value.length <= MAX_LONG_ID && exerciseId.matches(value)
}
