package io.github.maershal.spanigation.gapquiz

import io.github.maershal.spanigation.domain.gapquiz.GrammarOverview
import io.github.maershal.spanigation.domain.gapquiz.GrammarReviewRepository
import io.github.maershal.spanigation.domain.gapquiz.NoGrammarReviews
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Shows the given sums. With [failWrites] every change is refused, as on a full disk. */
class MemoryGrammarReviews(start: GrammarOverview = GrammarOverview()) : GrammarReviewRepository by NoGrammarReviews {
    override val overview = MutableStateFlow(start)
    var failWrites = false

    override suspend fun setTracked(guideId: String, isTracked: Boolean) {
        if (failWrites) throw IOException("test")
        overview.update { it.copy(tracked = if (isTracked) it.tracked + guideId else it.tracked - guideId) }
    }
}
