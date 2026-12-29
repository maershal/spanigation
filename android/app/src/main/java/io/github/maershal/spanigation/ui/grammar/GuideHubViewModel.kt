package io.github.maershal.spanigation.ui.grammar

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.gapquiz.GrammarOverview
import io.github.maershal.spanigation.domain.gapquiz.GrammarReviewRepository
import io.github.maershal.spanigation.domain.gapquiz.NoGrammarReviews
import io.github.maershal.spanigation.domain.grammar.GuideGrouping
import io.github.maershal.spanigation.domain.grammar.GuideLevelBand
import io.github.maershal.spanigation.domain.grammar.GuideProgressRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

/** What the owner has chosen in "Poradnik". The guides themselves come from elsewhere, because all screens share them. */
data class GuideHubState(
    val query: String = "",
    val grouping: GuideGrouping = GuideGrouping.BY_TOPIC,
    val levelBand: GuideLevelBand = GuideLevelBand.ALL,
    val readIds: Set<String> = emptySet(),
    /** Asked for by the owner. It works only while some guides are read and some are not. */
    val onlyUnread: Boolean = false,
    /** Until then [readIds] are empty only because they are still being read. */
    val hasLoadedReadIds: Boolean = false,
    val grammar: GrammarOverview = GrammarOverview(),
)

interface GuideHubActions {
    fun search(query: String)

    fun chooseGrouping(grouping: GuideGrouping)

    fun chooseLevel(band: GuideLevelBand)

    fun setOnlyUnread(isOnly: Boolean)
}

/** The query and the choices live in [saved], so they outlast another section, a turn of the phone and the process. */
class GuideHubViewModel(
    progress: GuideProgressRepository,
    private val saved: SavedStateHandle,
    reviews: GrammarReviewRepository = NoGrammarReviews,
) : ViewModel(), GuideHubActions {
    private val query = saved.getStateFlow(QUERY, "")
    private val grouping = saved.getStateFlow(GROUPING, GuideGrouping.BY_TOPIC.name)
    private val levelBand = saved.getStateFlow(LEVEL_BAND, GuideLevelBand.ALL.name)
    private val onlyUnread = saved.getStateFlow(ONLY_UNREAD, false)

    val state: StateFlow<GuideHubState> = combine(query, grouping, levelBand, onlyUnread, progress.readIds, ::stateOf)
        // The guides are shown before it is known what waits, and also when it cannot be.
        .combine(reviews.overview.onStart { emit(GrammarOverview()) }.catch { emit(GrammarOverview()) }) { state, grammar ->
            state.copy(grammar = grammar)
        }
        // The field takes its text from the first state, so that one must already have the query.
        .stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000),
            stateOf(query.value, grouping.value, levelBand.value, onlyUnread.value, readIds = null),
        )

    override fun search(query: String) {
        saved[QUERY] = query
    }

    override fun chooseGrouping(grouping: GuideGrouping) {
        saved[GROUPING] = grouping.name
    }

    override fun chooseLevel(band: GuideLevelBand) {
        saved[LEVEL_BAND] = band.name
    }

    override fun setOnlyUnread(isOnly: Boolean) {
        saved[ONLY_UNREAD] = isOnly
    }

    private companion object {
        const val QUERY = "query"
        const val GROUPING = "grouping"
        const val LEVEL_BAND = "levelBand"
        const val ONLY_UNREAD = "onlyUnread"

        /** No [readIds] means that they are still being read. */
        fun stateOf(query: String, grouping: String, levelBand: String, onlyUnread: Boolean, readIds: Set<String>?) = GuideHubState(
            query, GuideGrouping.valueOf(grouping), GuideLevelBand.valueOf(levelBand), readIds.orEmpty(), onlyUnread,
            hasLoadedReadIds = readIds != null,
        )
    }
}
