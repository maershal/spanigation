package io.github.maershal.spanigation.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.library.SavedSetsRepository
import io.github.maershal.spanigation.domain.library.VerbList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [failed] means that the lists could not be read or that the last change of them was not stored. */
data class VerbListsState(val lists: List<VerbList> = emptyList(), val failed: Boolean = false)

/** Which lists of the owner hold one verb. */
class VerbListsViewModel(private val verbId: String, private val saved: SavedSetsRepository) : ViewModel() {
    private val failed = MutableStateFlow(false)

    val state: StateFlow<VerbListsState> = combine(
        saved.lists.catch {
            failed.value = true
            emit(emptyList())
        },
        failed, ::VerbListsState,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VerbListsState())

    fun setInList(listId: String, isIn: Boolean) = store { saved.setInList(listId, verbId, isIn) }

    /** The new list holds this verb. */
    fun create(name: String) = store { saved.saveList(name, setOf(verbId)) }

    private fun store(change: suspend () -> Unit) {
        viewModelScope.launch {
            failed.value = try {
                change()
                false
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                true
            }
        }
    }
}
