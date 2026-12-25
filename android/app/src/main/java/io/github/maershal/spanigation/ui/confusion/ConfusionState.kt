package io.github.maershal.spanigation.ui.confusion

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.ConfusionHistory
import io.github.maershal.spanigation.domain.learning.ConfusionMatrix
import io.github.maershal.spanigation.domain.learning.FormConfusion
import io.github.maershal.spanigation.domain.learning.MistakenForm
import io.github.maershal.spanigation.domain.learning.ProgressPeriod
import io.github.maershal.spanigation.domain.learning.SniperRound

data class ConfusionState(
    val content: ConfusionContent = ConfusionContent.Loading,
    val period: ProgressPeriod = ProgressPeriod.MONTH,
    val start: SniperStart = SniperStart.READY,
) {
    companion object {
        val PERIODS = listOf(ProgressPeriod.MONTH, ProgressPeriod.ALL)
    }
}

sealed interface ConfusionContent {
    data object Loading : ConfusionContent

    data object Failed : ConfusionContent

    /** No answer has ever been another form. */
    data object Empty : ConfusionContent

    data class Ready(
        val matrix: ConfusionMatrix,
        /** By form ID. */
        val forms: Map<String, MistakenForm>,
        /** Forms of the round with the most frequent pairs. Empty when no pair can be asked. */
        val round: List<String>,
    ) : ConfusionContent {
        /** Forms of a round with this pair alone, or null when one of them is withdrawn. A switched off one may be asked. */
        fun pairOf(confusion: FormConfusion): List<String>? =
            SniperRound.pair(confusion, ::isInLibrary)

        /** Forms of a round with this pair of tenses alone. Empty when all of them are withdrawn. */
        fun roundOf(expected: VerbCategory, typed: VerbCategory): List<String> =
            SniperRound.ofTenses(matrix, expected, typed, ::isInLibrary)

        /** Choosing one pair is a wish to practise it, so a form switched off in practice may be asked too. */
        private fun isInLibrary(slot: FormSlot): Boolean = forms[slot.formId]?.isActive == true
    }

    companion object {
        fun of(history: ConfusionHistory, period: ProgressPeriod): ConfusionContent {
            if (history.mistakes.isEmpty()) return Empty
            val matrix = ConfusionMatrix.of(history.mistakes, period, history.today)
            fun canAsk(slot: FormSlot) = history.forms[slot.formId]?.let { it.isActive && it.isSwitchedOn } == true
            return Ready(matrix, history.forms, SniperRound.choose(matrix.forms, canAsk = ::canAsk))
        }
    }
}

/** Where the start of a round has got to. */
enum class SniperStart {
    READY,

    /** Asks the screen to navigate once. */
    OPENED,

    /** Another round is open. Only the user may end it. */
    BLOCKED,

    /** The forms have been withdrawn in the meantime. */
    NOTHING,
    FAILED,
}
