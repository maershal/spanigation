package io.github.maershal.spanigation.ui.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.library.LetterStart
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.Page
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.library.SwitchedOff
import io.github.maershal.spanigation.domain.library.VerbFilter
import io.github.maershal.spanigation.domain.library.VerbMatch
import io.github.maershal.spanigation.domain.library.VerbOrder
import io.github.maershal.spanigation.domain.library.VerbSearchPage
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import io.github.maershal.spanigation.domain.settings.VerbLayout
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [query], [filter] and [order] are the latest ones. [results] may still belong to the previous ones for a moment. */
data class LibraryState(
    val query: String = "",
    val order: VerbOrder = VerbOrder.ALPHABET,
    val results: VerbResults = VerbResults.Loading,
    val deck: StarterDeckState = StarterDeckState.Preparing,
    val filter: VerbFilter = VerbFilter.ALL,
    /** The last attempt to switch everything on has failed. */
    val saveFailed: Boolean = false,
    val layout: VerbLayout = VerbLayout.LIST,
    /** The last change of [order] or [layout] could not be stored, so they are as they were. */
    val choiceFailed: Boolean = false,
) {
    val isSearching: Boolean
        get() = results is VerbResults.Ready && (results.query != query || results.filter != filter)
}

sealed interface VerbResults {
    /** Only before the first answer. */
    data object Loading : VerbResults

    data object Failed : VerbResults

    /** [matches] are the first ones out of [total]. */
    data class Ready(
        val query: String,
        val total: Int,
        val matches: List<VerbMatch>,
        val order: VerbOrder = VerbOrder.ALPHABET,
        /** Another order than the alphabet makes sense only then. */
        val hasRanks: Boolean = false,
        val filter: VerbFilter = VerbFilter.ALL,
        val switchedOff: SwitchedOff = SwitchedOff(),
        /** Where the letters begin, also beyond [matches]. Empty when there is no need to jump. */
        val letters: List<LetterStart> = emptyList(),
    ) : VerbResults
}

/** [attempt] only makes a repeated request differ from the one that failed. */
data class VerbRequest(
    val query: String = "",
    val limit: Int = PAGE_SIZE,
    val attempt: Int = 0,
    val filter: VerbFilter = VerbFilter.ALL,
) {
    /** The request for one more page, or this one when [results] leave nothing to add or the page is on its way. */
    fun withNextPage(results: VerbResults): VerbRequest {
        val isDue = results is VerbResults.Ready && results.query == query && results.filter == filter &&
            results.matches.size in limit..<results.total
        return if (isDue) copy(limit = limit + PAGE_SIZE) else this
    }

    /** The request that also loads the verb at [index] and what fits on the screen below it. */
    fun reaching(index: Int): VerbRequest = copy(limit = maxOf(limit, (index / PAGE_SIZE + 2) * PAGE_SIZE))

    companion object {
        const val PAGE_SIZE = 50
    }
}

/**
 * Answers to the latest request only: a new one cancels the previous one together with its late answer.
 * Every request reads the list from the top, so a change of the content cannot repeat or skip a verb between pages.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun Flow<Pair<VerbRequest, VerbOrder>>.verbResults(
    search: (String, Page, VerbOrder, VerbFilter) -> Flow<VerbSearchPage>,
): Flow<VerbResults> =
    flatMapLatest { (request, order) ->
        search(request.query, Page(limit = request.limit), order, request.filter)
            .map<VerbSearchPage, VerbResults> {
                VerbResults.Ready(
                    request.query, it.total, it.matches, order, it.hasRanks, request.filter, it.switchedOff, it.letters,
                )
            }
            .catch { emit(VerbResults.Failed) }
    }

interface LibraryActions {
    fun search(query: String)

    fun sortBy(order: VerbOrder)

    fun arrange(layout: VerbLayout)

    fun filterBy(filter: VerbFilter)

    /** Puts every verb and form back into practice. */
    fun switchEverythingOn()

    fun loadMore()

    /** Loads the list at least as far as the verb at [index]. */
    fun loadUpTo(index: Int)

    fun retry()
}

/**
 * The query, the filter and the number of loaded verbs outlive the process, so that the scroll position has where to
 * return. The order and the layout are settings: they stay until they are changed. [startFilter] counts only when nothing has been saved.
 */
class LibraryViewModel(
    private val library: LibraryRepository,
    private val settings: SettingsRepository,
    starterDeck: StateFlow<StarterDeckState>,
    private val saved: SavedStateHandle,
    startFilter: VerbFilter? = null,
) : ViewModel(), LibraryActions {
    private val request = MutableStateFlow(
        VerbRequest(
            query = saved[QUERY] ?: "",
            limit = saved[LIMIT] ?: VerbRequest.PAGE_SIZE,
            filter = saved.get<String>(FILTER)?.let(VerbFilter::valueOf) ?: startFilter ?: VerbFilter.ALL,
        ),
    )
    private enum class Failure { SWITCHING_ON, CHOICE }

    private val failure = MutableStateFlow<Failure?>(null)
    private val choices = settings.settings.map { it.verbOrder to it.verbLayout }.distinctUntilChanged()
    private val order = choices.map { it.first }.distinctUntilChanged()
    private val results = combine(request, order, ::Pair).verbResults(library::search)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VerbResults.Loading)

    val state: StateFlow<LibraryState> =
        combine(request, choices, results, starterDeck, failure) { request, (order, layout), results, deck, failure ->
            LibraryState(
                request.query, order, results, deck, request.filter,
                saveFailed = failure == Failure.SWITCHING_ON,
                layout = layout,
                choiceFailed = failure == Failure.CHOICE,
            )
        }.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000),
            LibraryState(request.value.query, filter = request.value.filter),
        )

    init {
        // Kept also when the process ends before anything else is chosen.
        send(request.value)
    }

    override fun search(query: String) {
        if (query != request.value.query) send(VerbRequest(query, filter = request.value.filter))
    }

    override fun filterBy(filter: VerbFilter) {
        failure.value = null
        if (filter != request.value.filter) send(VerbRequest(request.value.query, filter = filter))
    }

    override fun switchEverythingOn() {
        viewModelScope.launch {
            failure.value = try {
                library.clearExclusions()
                null
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Failure.SWITCHING_ON
            }
        }
    }

    /** The other order starts from its top with the first page. */
    override fun sortBy(order: VerbOrder) = choose {
        setVerbOrder(order)
        send(VerbRequest(request.value.query, filter = request.value.filter))
    }

    override fun arrange(layout: VerbLayout) = choose { setVerbLayout(layout) }

    /** The choice on the screen comes from the stored one, so after a failure everything simply stays as it was. */
    private fun choose(change: suspend SettingsRepository.() -> Unit) {
        viewModelScope.launch {
            failure.value = try {
                settings.change()
                null
            } catch (_: IOException) {
                Failure.CHOICE
            }
        }
    }

    override fun loadMore() = send(request.value.withNextPage(results.value))

    override fun loadUpTo(index: Int) = send(request.value.reaching(index))

    override fun retry() = send(request.value.let { it.copy(attempt = it.attempt + 1) })

    private fun send(next: VerbRequest) {
        saved[QUERY] = next.query
        saved[LIMIT] = next.limit
        saved[FILTER] = next.filter.name
        request.value = next
    }

    private companion object {
        const val QUERY = "query"
        const val LIMIT = "limit"
        const val FILTER = "filter"
    }
}
