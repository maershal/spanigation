package io.github.maershal.spanigation.ui.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.Page
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.library.VerbMatch
import io.github.maershal.spanigation.domain.library.VerbSearchPage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** [query] is the latest one. [results] may still belong to the previous one for a moment. */
data class LibraryState(
    val query: String = "",
    val results: VerbResults = VerbResults.Loading,
    val deck: StarterDeckState = StarterDeckState.Preparing,
) {
    val isSearching: Boolean get() = results is VerbResults.Ready && results.query != query
}

sealed interface VerbResults {
    /** Only before the first answer. */
    data object Loading : VerbResults

    data object Failed : VerbResults

    /** [matches] are the first ones out of [total]. */
    data class Ready(val query: String, val total: Int, val matches: List<VerbMatch>) : VerbResults
}

/** [attempt] only makes a repeated request differ from the one that failed. */
data class VerbRequest(val query: String = "", val limit: Int = PAGE_SIZE, val attempt: Int = 0) {
    /** The request for one more page, or this one when [results] leave nothing to add or the page is on its way. */
    fun withNextPage(results: VerbResults): VerbRequest {
        val isDue = results is VerbResults.Ready && results.query == query &&
            results.matches.size in limit..<results.total
        return if (isDue) copy(limit = limit + PAGE_SIZE) else this
    }

    companion object {
        const val PAGE_SIZE = 50
    }
}

/**
 * Answers to the latest request only: a new one cancels the previous one together with its late answer.
 * Every request reads the list from the top, so a change of the content cannot repeat or skip a verb between pages.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun Flow<VerbRequest>.verbResults(search: (String, Page) -> Flow<VerbSearchPage>): Flow<VerbResults> =
    flatMapLatest { request ->
        search(request.query, Page(limit = request.limit))
            .map<VerbSearchPage, VerbResults> { VerbResults.Ready(request.query, it.total, it.matches) }
            .catch { emit(VerbResults.Failed) }
    }

interface LibraryActions {
    fun search(query: String)

    fun loadMore()

    fun retry()
}

/** The query and the number of loaded verbs outlive the process, so that the scroll position has where to return. */
class LibraryViewModel(
    library: LibraryRepository,
    starterDeck: StateFlow<StarterDeckState>,
    private val saved: SavedStateHandle,
) : ViewModel(), LibraryActions {
    private val request = MutableStateFlow(
        VerbRequest(saved[QUERY] ?: "", saved[LIMIT] ?: VerbRequest.PAGE_SIZE),
    )
    private val results = request.verbResults(library::search)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VerbResults.Loading)

    val state: StateFlow<LibraryState> =
        combine(request, results, starterDeck) { request, results, deck -> LibraryState(request.query, results, deck) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryState(request.value.query))

    override fun search(query: String) {
        if (query != request.value.query) send(VerbRequest(query))
    }

    override fun loadMore() = send(request.value.withNextPage(results.value))

    override fun retry() = send(request.value.let { it.copy(attempt = it.attempt + 1) })

    private fun send(next: VerbRequest) {
        saved[QUERY] = next.query
        saved[LIMIT] = next.limit
        request.value = next
    }

    private companion object {
        const val QUERY = "query"
        const val LIMIT = "limit"
    }
}
