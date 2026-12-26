package io.github.maershal.spanigation.domain.learning

import io.github.maershal.spanigation.domain.content.Level
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.VerbCategory.COMMAND
import io.github.maershal.spanigation.domain.content.VerbCategory.CONDITIONAL
import io.github.maershal.spanigation.domain.content.VerbCategory.CONDITIONAL_PERFECT
import io.github.maershal.spanigation.domain.content.VerbCategory.FUTURE
import io.github.maershal.spanigation.domain.content.VerbCategory.FUTURE_PERFECT
import io.github.maershal.spanigation.domain.content.VerbCategory.IMPERFECT
import io.github.maershal.spanigation.domain.content.VerbCategory.PERFECT
import io.github.maershal.spanigation.domain.content.VerbCategory.PLUPERFECT
import io.github.maershal.spanigation.domain.content.VerbCategory.PRESENT
import io.github.maershal.spanigation.domain.content.VerbCategory.PRETERITE
import io.github.maershal.spanigation.domain.content.VerbCategory.PROHIBITION
import io.github.maershal.spanigation.domain.content.VerbCategory.SUBJUNCTIVE_IMPERFECT
import io.github.maershal.spanigation.domain.content.VerbCategory.SUBJUNCTIVE_PERFECT
import io.github.maershal.spanigation.domain.content.VerbCategory.SUBJUNCTIVE_PLUPERFECT
import io.github.maershal.spanigation.domain.content.VerbCategory.SUBJUNCTIVE_PRESENT

/** How much of the material of a level the app has at all. */
enum class Availability { FULL, PARTIAL, OUTSIDE_BASE }

/** [fraction] runs from 0 to 1 and is always 0 [Availability.OUTSIDE_BASE]. */
data class CefrBandProgress(val level: Level, val fraction: Float, val availability: Availability)

/**
 * A rough share of the material of each level that is known already, counted from forms and guides alone. It is no exam
 * and says nothing about speaking or understanding.
 */
data class CefrEstimate(
    /** One for every [Level], in order. */
    val bands: List<CefrBandProgress>,
    /** The highest band that is mostly covered, at least A1 once anything counts, null before that. */
    val estimatedLevel: Level?,
) {
    /** The tenses of a level, asked about verbs up to one place in the ranking. */
    private class Scope(val maxRank: Int, val tenses: Set<VerbCategory>)

    companion object {
        const val REACHED = 0.70f
        private const val GUIDES_SHARE = 0.2f

        private val A2_TENSES = setOf(PRETERITE, IMPERFECT, PERFECT, COMMAND)
        private val B1_TENSES = setOf(FUTURE, CONDITIONAL, SUBJUNCTIVE_PRESENT, PROHIBITION, PLUPERFECT)

        /** Those that the library does not have yet count as unknown, so that B2 never looks complete without them. */
        private val LATER_TENSES =
            setOf(SUBJUNCTIVE_IMPERFECT, FUTURE_PERFECT, CONDITIONAL_PERFECT, SUBJUNCTIVE_PERFECT, SUBJUNCTIVE_PLUPERFECT)

        private val SCOPES = mapOf(
            Level.A1 to Scope(100, setOf(PRESENT)),
            Level.A2 to Scope(100, A2_TENSES),
            Level.B1 to Scope(200, B1_TENSES),
            Level.B2 to Scope(400, setOf(PRESENT) + A2_TENSES + B1_TENSES + LATER_TENSES),
        )

        /** [guideLevels] names the level of every guide in the app. Levels without any guide are told from forms alone. */
        fun of(rows: List<TenseBandStep>, readGuideIds: Set<String>, guideLevels: Map<String, Level>): CefrEstimate {
            val bands = Level.entries.map { level ->
                val scope = SCOPES[level] ?: return@map CefrBandProgress(level, 0f, Availability.OUTSIDE_BASE)
                val forms = scope.tenses.map { tense -> known(rows.filter { it.tense == tense && it.band <= scope.maxRank }) }
                    .average().toFloat()
                val guides = guideLevels.filterValues { it == level }.keys
                val fraction = if (guides.isEmpty()) {
                    forms
                } else {
                    forms * (1 - GUIDES_SHARE) + GUIDES_SHARE * guides.count { it in readGuideIds } / guides.size
                }
                CefrBandProgress(level, fraction, if (level == Level.B2) Availability.PARTIAL else Availability.FULL)
            }
            val reached = bands.lastOrNull { it.fraction >= REACHED }?.level
            return CefrEstimate(bands, reached ?: Level.A1.takeIf { bands.any { it.fraction > 0f } })
        }

        /** Every tense counts the same, however many persons it has, and one without any form counts as unknown. */
        private fun known(rows: List<TenseBandStep>): Double {
            val all = rows.sumOf { it.forms }
            return if (all == 0) 0.0 else rows.sumOf { it.forms * weight(Mastery.of(it.step)) } / all
        }

        private fun weight(mastery: Mastery): Double = when (mastery) {
            Mastery.NEW -> 0.0
            Mastery.LEARNING -> 0.35
            Mastery.SURE -> 1.0
        }
    }
}
