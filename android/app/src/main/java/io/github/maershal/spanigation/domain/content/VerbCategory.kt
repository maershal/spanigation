package io.github.maershal.spanigation.domain.content

import io.github.maershal.spanigation.domain.content.CategoryGroup.IMPERATIVO
import io.github.maershal.spanigation.domain.content.CategoryGroup.INDICATIVO_FURTHER
import io.github.maershal.spanigation.domain.content.CategoryGroup.INDICATIVO_START
import io.github.maershal.spanigation.domain.content.CategoryGroup.NON_FINITE
import io.github.maershal.spanigation.domain.content.CategoryGroup.PERIPHRASIS
import io.github.maershal.spanigation.domain.content.CategoryGroup.SUBJUNTIVO

/** Grammatical person. [pronouns] are the cues used in Spain, in display order. */
enum class Person(val code: String, val pronouns: List<String>) {
    FIRST_SINGULAR("1sg", listOf("yo")),
    SECOND_SINGULAR("2sg", listOf("tú")),
    THIRD_SINGULAR("3sg", listOf("él", "ella", "usted")),
    FIRST_PLURAL("1pl", listOf("nosotros", "nosotras")),
    SECOND_PLURAL("2pl", listOf("vosotros", "vosotras")),
    THIRD_PLURAL("3pl", listOf("ellos", "ellas", "ustedes")),
    NONE("none", emptyList());

    companion object {
        fun fromCode(code: String): Person? = entries.find { it.code == code }
    }
}

enum class CategoryGroup { INDICATIVO_START, INDICATIVO_FURTHER, SUBJUNTIVO, IMPERATIVO, NON_FINITE, PERIPHRASIS }

private val ALL_PERSONS = Person.entries - Person.NONE
private val COMMAND_PERSONS = ALL_PERSONS - Person.FIRST_SINGULAR
private val NO_PERSON = listOf(Person.NONE)

/**
 * Registry of tenses and constructions. Declaration order is the display order.
 * Codes are stored in packs and in learning history, so an existing code must never change its meaning.
 */
enum class VerbCategory(
    val code: String,
    val nameEs: String,
    val group: CategoryGroup,
    val persons: List<Person> = ALL_PERSONS,
    val usesHaber: Boolean = false,
) {
    PRESENT("ind.pres", "Presente", INDICATIVO_START),
    PRETERITE("ind.pret", "Pretérito perfecto simple (indefinido)", INDICATIVO_START),
    IMPERFECT("ind.impf", "Pretérito imperfecto", INDICATIVO_START),
    PERFECT("ind.perf", "Pretérito perfecto compuesto", INDICATIVO_START, usesHaber = true),
    PLUPERFECT("ind.plup", "Pluscuamperfecto", INDICATIVO_FURTHER, usesHaber = true),
    FUTURE("ind.fut", "Futuro simple", INDICATIVO_FURTHER),
    FUTURE_PERFECT("ind.futperf", "Futuro compuesto", INDICATIVO_FURTHER, usesHaber = true),
    CONDITIONAL("ind.cond", "Condicional simple", INDICATIVO_FURTHER),
    CONDITIONAL_PERFECT("ind.condperf", "Condicional compuesto", INDICATIVO_FURTHER, usesHaber = true),
    SUBJUNCTIVE_PRESENT("subj.pres", "Presente de subjuntivo", SUBJUNTIVO),
    SUBJUNCTIVE_PERFECT("subj.perf", "Pretérito perfecto compuesto de subjuntivo", SUBJUNTIVO, usesHaber = true),
    SUBJUNCTIVE_IMPERFECT("subj.impf", "Imperfecto de subjuntivo", SUBJUNTIVO),
    SUBJUNCTIVE_PLUPERFECT("subj.plup", "Pluscuamperfecto de subjuntivo", SUBJUNTIVO, usesHaber = true),
    COMMAND("imp.aff", "Imperativo afirmativo", IMPERATIVO, COMMAND_PERSONS),
    PROHIBITION("imp.neg", "Imperativo negativo", IMPERATIVO, COMMAND_PERSONS),
    GERUND("nf.ger", "Gerundio", NON_FINITE, NO_PERSON),
    PARTICIPLE("nf.part", "Participio", NON_FINITE, NO_PERSON),
    GOING_TO("peri.ir_a", "Ir a + infinitivo", PERIPHRASIS),
    PROGRESSIVE("peri.estar_ger", "Estar + gerundio", PERIPHRASIS),
    JUST_DONE("peri.acabar_de", "Acabar de + infinitivo", PERIPHRASIS);

    /** The code as it appears inside a form ID. */
    val idCode: String = code.removePrefix("ind.")

    /** Rare in everyday talk, so a new set leaves it out and the lists fold it away until it is asked for. */
    val isAdvanced: Boolean get() = this in ADVANCED

    /** Pronoun cues for [person]. Commands address only *usted* and *ustedes* in the third person. */
    fun pronouns(person: Person): List<String> = when {
        person !in persons -> emptyList()
        group == IMPERATIVO && person == Person.THIRD_SINGULAR -> listOf("usted")
        group == IMPERATIVO && person == Person.THIRD_PLURAL -> listOf("ustedes")
        else -> person.pronouns
    }

    companion object {
        private val ADVANCED = setOf(FUTURE_PERFECT, CONDITIONAL_PERFECT, SUBJUNCTIVE_PERFECT, SUBJUNCTIVE_PLUPERFECT)

        fun fromCode(code: String): VerbCategory? = entries.find { it.code == code }

        /** The most forms one verb can have before `notApplicable` exceptions are subtracted. */
        val positionsPerVerb: Int = entries.sumOf { it.persons.size }
    }
}
