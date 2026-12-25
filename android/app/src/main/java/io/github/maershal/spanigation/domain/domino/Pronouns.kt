package io.github.maershal.spanigation.domain.domino

import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbForm

/** *Me, te, se, nos, os* for a subject. */
fun reflexivePronoun(person: Person): String = when (person) {
    Person.FIRST_SINGULAR -> "me"
    Person.SECOND_SINGULAR -> "te"
    Person.THIRD_SINGULAR, Person.THIRD_PLURAL -> "se"
    Person.FIRST_PLURAL -> "nos"
    Person.SECOND_PLURAL -> "os"
    Person.NONE -> error("Nobody is the subject")
}

/** What belongs to [owner] in the Spanish of Spain. Only *nuestro* and *vuestro* follow the gender of the thing owned. */
fun possessivePronoun(owner: Person, gender: PossessedGender, number: PossessedNumber): String {
    val vowel = if (gender == PossessedGender.F) "a" else "o"
    val singular = when (owner) {
        Person.FIRST_SINGULAR -> "mi"
        Person.SECOND_SINGULAR -> "tu"
        Person.THIRD_SINGULAR, Person.THIRD_PLURAL -> "su"
        Person.FIRST_PLURAL -> "nuestr$vowel"
        Person.SECOND_PLURAL -> "vuestr$vowel"
        Person.NONE -> error("Nobody is the owner")
    }
    return if (number == PossessedNumber.PL) "${singular}s" else singular
}

/** The same form without the reflexive pronoun in front, e.g. *despedís* from *os despedís*. Other forms stay as they are. */
internal fun VerbForm.withoutReflexive(): VerbForm {
    if (slot.person == Person.NONE) return this
    val pronoun = "${reflexivePronoun(slot.person)} "
    return copy(answers = answers.map { it.removePrefix(pronoun) })
}
