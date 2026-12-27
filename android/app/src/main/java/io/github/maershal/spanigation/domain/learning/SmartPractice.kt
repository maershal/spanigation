package io.github.maershal.spanigation.domain.learning

import io.github.maershal.spanigation.domain.content.BuildBlock
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.FormChange
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** What is worth practising today. Forms switched off in practice are in none of the numbers. */
data class SmartPracticeSummary(
    val today: LocalDate,
    /** Forms waiting for correction. No form is in more than one of the first three maps. */
    val toClearByTense: Map<VerbCategory, Int> = emptyMap(),
    /** Corrected in the last 7 days and remembered once since the latest mistake or help. */
    val freshlyClearedByTense: Map<VerbCategory, Int> = emptyMap(),
    /** Corrected in the last 7 days and remembered at least twice since the latest mistake or help. */
    val steadyClearedByTense: Map<VerbCategory, Int> = emptyMap(),
    val lastDayByTense: Map<VerbCategory, LocalDate> = emptyMap(),
    /** Forms learned before whose day has come. */
    val dueByTense: Map<VerbCategory, Int> = emptyMap(),
    /** Tenses with any form to practise. */
    val practisedTenses: Set<VerbCategory> = emptySet(),
    /** Forms of the 100 most frequent verbs. */
    val top100Count: Int = 0,
) {
    val toClear: Int get() = toClearByTense.values.sum()
    val freshlyCleared: Int get() = freshlyClearedByTense.values.sum()
    val steadyCleared: Int get() = steadyClearedByTense.values.sum()
    val cleared: Int get() = freshlyCleared + steadyCleared

    /** Tenses answered before that have had a week off or have repetitions waiting, the longest unpractised first. */
    val fading: List<FadingTense>
        get() = lastDayByTense.filterKeys { it in practisedTenses }
            .map { (tense, day) -> FadingTense(tense, daysSince(day, today), dueByTense[tense] ?: 0) }
            .filter { it.daysAgo >= FADING_DAYS || it.due > 0 }
            .sortedWith(compareByDescending<FadingTense> { it.daysAgo }.thenBy { it.tense })

    companion object {
        const val FADING_DAYS = 7
    }
}

data class FadingTense(val tense: VerbCategory, val daysAgo: Int, val due: Int)

/** Never below zero, even when a changed clock has put [day] in the future. */
fun daysSince(day: LocalDate, today: LocalDate): Int = ChronoUnit.DAYS.between(day, today).toInt().coerceAtLeast(0)

/** A form that changes something besides its ending, with the blocks that explain it. */
data class ChangedForm(val slot: FormSlot, val blocks: List<BuildBlock>)

/** A change shared by many verbs of one [tense], worth practising on its own. */
enum class SmartPattern(val tense: VerbCategory, private val fits: (BuildBlock) -> Boolean) {
    E_IE(VerbCategory.PRESENT, replaces("e" to "ie")),
    O_UE(VerbCategory.PRESENT, replaces("o" to "ue")),

    /** With *e → í*, as in *río*. */
    E_I(VerbCategory.PRESENT, replaces("e" to "i")),
    C_ZC(VerbCategory.PRESENT, replaces("c" to "zc")),
    PLUS_G(VerbCategory.PRESENT, { it is BuildBlock.Add && it.text == "g" }),
    CAR_GAR_ZAR(VerbCategory.PRETERITE, replaces("c" to "qu", "g" to "gu", "z" to "c")),
    ;

    /** The IDs of those of [forms] that change in this way. All of them have to be of [tense]. */
    fun formsAmong(forms: List<ChangedForm>): Set<String> =
        forms.filter { form -> form.blocks.flatMap(FormChange::narrowed).any(fits) }.mapTo(mutableSetOf()) { it.slot.formId }
}

private fun replaces(vararg changes: Pair<String, String>): (BuildBlock) -> Boolean =
    { it is BuildBlock.Replace && FormChange.plain(it.from) to FormChange.plain(it.to) in changes }

/** The forms of [pattern] that can be practised. Never empty. */
data class PatternPool(val pattern: SmartPattern, val formIds: Set<String>, val verbs: Int)
