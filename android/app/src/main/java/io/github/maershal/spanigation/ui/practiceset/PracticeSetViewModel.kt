package io.github.maershal.spanigation.ui.practiceset

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.learning.SessionRepository
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.PoolSize
import io.github.maershal.spanigation.domain.library.PracticeSetDraft
import io.github.maershal.spanigation.domain.library.SavedSet
import io.github.maershal.spanigation.domain.library.SavedSetsRepository
import io.github.maershal.spanigation.domain.library.VerbList
import io.github.maershal.spanigation.domain.library.VerbName
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.domain.settings.Settings
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import io.github.maershal.spanigation.ui.library.FocusStart
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PracticeSetState(
    /** Null until the library and the stored set have been read. */
    val draft: PracticeSetDraft? = null,
    /** Null until counted for the first time. After a change it shows the previous numbers for a moment. */
    val size: PoolSize? = null,
    val readFailed: Boolean = false,
    val saveFailed: Boolean = false,
    /** Stored, so the screen may close. */
    val isApplied: Boolean = false,
    /** Chosen for one round only. Null means the one from the settings. */
    val method: AnswerMethod? = null,
    /** Chosen for one round only. Null means the one from the settings. */
    val questionCount: Int? = null,
    val settings: Settings = Settings(),
    val start: FocusStart = FocusStart.Ready,
    val savedSets: List<SavedSet> = emptyList(),
    val verbLists: List<VerbList> = emptyList(),
    /** Every verb that can be picked. */
    val verbs: List<VerbName> = emptyList(),
    /** The saved set that the choices were taken from, as long as it exists. Only this one can be overwritten. */
    val loadedSetId: String? = null,
    /** A list being made or changed. */
    val editor: ListEditor? = null,
    /** The last change of saved sets or lists could not be stored. */
    val listsFailed: Boolean = false,
) {
    val loadedSet: SavedSet? get() = savedSets.find { it.id == loadedSetId }
}

/** [before] are the verbs of the list as it is stored. Without an [id] the list is new. */
data class ListEditor(
    val id: String? = null,
    val name: String = "",
    val verbIds: Set<String> = emptySet(),
    val before: Set<String> = emptySet(),
)

interface PracticeSetActions {
    fun change(change: (PracticeSetDraft) -> PracticeSetDraft)
    fun apply()
    fun chooseMethod(method: AnswerMethod)

    /** Null goes back to the length of a round from the settings. */
    fun chooseCount(count: Int?)

    /** Another open round is ended only when the user agreed to [replaceOpen]. */
    fun start(replaceOpen: Boolean = false)

    /** The navigation or the question about an open round has been dealt with. */
    fun settle()

    /** Puts a saved set in place of the current choices and with [starts] also begins a round with it. */
    fun load(set: SavedSet, starts: Boolean = false)

    /** Under a name that has been checked. With [overwrites] in place of the set that was loaded. */
    fun save(name: String, overwrites: Boolean = false)
    fun rename(setId: String, name: String)
    fun deleteSet(setId: String)

    /** Null makes a new list out of the verbs chosen now. */
    fun editList(list: VerbList?)
    fun changeEditor(change: (ListEditor) -> ListEditor)
    fun saveEditor()
    fun closeEditor()
    fun deleteList(listId: String)
}

/**
 * Edits a copy of the stored set. Leaving without [apply] or [start] changes nothing. An open round never changes, and only
 * [start] can end it, after asking.
 */
@OptIn(FlowPreview::class)
class PracticeSetViewModel(
    private val library: LibraryRepository,
    private val settings: SettingsRepository,
    private val sessions: SessionRepository,
    private val saved: SavedSetsRepository,
) : ViewModel(), PracticeSetActions {
    private val mutableState = MutableStateFlow(PracticeSetState())
    val state: StateFlow<PracticeSetState> = mutableState.asStateFlow()
    private var isBusy = false

    init {
        reading {
            val stored = settings.settings.first()
            val draft = PracticeSetDraft.of(stored.practiceSet, library.practiceChoices())
            mutableState.update { it.copy(draft = draft, settings = stored) }
            mutableState.map { it.draft }.filterNotNull().distinctUntilChanged().debounce(QUICK_TAPS)
                .collectLatest { current ->
                    val size = current.toFilter()?.let { library.countFormPool(it) } ?: PoolSize(0, 0)
                    mutableState.update { it.copy(size = size) }
                }
        }
        reading {
            val verbs = library.verbNames()
            mutableState.update { it.copy(verbs = verbs) }
        }
        following(settings.settings) { copy(settings = it) }
        following(saved.sets) { copy(savedSets = it) }
        following(saved.lists) { copy(verbLists = it) }
    }

    private fun <T> following(flow: Flow<T>, put: PracticeSetState.(T) -> PracticeSetState) =
        reading { flow.collect { value -> mutableState.update { it.put(value) } } }

    private fun reading(read: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                read()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mutableState.update { it.copy(readFailed = true) }
            }
        }
    }

    override fun change(change: (PracticeSetDraft) -> PracticeSetDraft) =
        choose { it.copy(draft = it.draft?.let(change)) }

    override fun chooseMethod(method: AnswerMethod) = choose { it.copy(method = method) }

    override fun chooseCount(count: Int?) = choose { it.copy(questionCount = count) }

    /** What the last start or save said is no longer about the present choices. */
    private fun choose(change: (PracticeSetState) -> PracticeSetState) =
        mutableState.update { change(it).copy(saveFailed = false, start = FocusStart.Ready) }

    override fun apply() {
        val set = mutableState.value.draft?.toFilter() ?: return
        command {
            try {
                settings.setPracticeSet(set)
                mutableState.update { it.copy(isApplied = true) }
            } catch (_: IOException) {
                mutableState.update { it.copy(saveFailed = true) }
            }
        }
    }

    override fun start(replaceOpen: Boolean) = command {
        mutableState.update { it.copy(saveFailed = false, start = FocusStart.Ready) }
        val start = try {
            startRound(mutableState.value, replaceOpen)
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            mutableState.update { it.copy(saveFailed = true) }
            FocusStart.Ready
        } catch (_: Exception) {
            FocusStart.Failed
        }
        mutableState.update { it.copy(start = start) }
    }

    private suspend fun startRound(chosen: PracticeSetState, replaceOpen: Boolean): FocusStart {
        val set = chosen.draft?.toFilter() ?: return FocusStart.Ready
        val defaults = settings.settings.first()
        val request = SessionRequest(
            ItemKind.FORM, SessionFilter(set),
            answerMethod = chosen.method ?: defaults.answerMethod,
            maxQuestions = chosen.questionCount ?: defaults.roundSize,
        )
        // Checked first, so that no open round is ended and no set is replaced in vain.
        val overview = sessions.overview(ItemKind.FORM, request.filter, request.maxQuestions).first()
        if (overview.available == 0) return FocusStart.NothingToAsk(overview.nextDueDay)
        val open = sessions.resume(ItemKind.FORM)?.takeIf { it.current != null }
        if (open != null && !replaceOpen) return FocusStart.AsksToReplace
        // Before the open round is ended, because this is the step that a full disk stops.
        settings.setPracticeSet(set)
        if (open != null) sessions.close(open.id)
        return when (val result = sessions.start(request)) {
            is StartResult.NothingToAsk -> FocusStart.NothingToAsk(result.nextDueDay)
            else -> FocusStart.Opened
        }
    }

    override fun settle() = mutableState.update { it.copy(start = FocusStart.Ready) }

    override fun load(set: SavedSet, starts: Boolean) {
        val filter = set.filter ?: return
        choose {
            it.copy(
                draft = it.draft?.let { draft -> PracticeSetDraft.of(filter, draft.choices) },
                method = set.answerMethod,
                questionCount = set.questionCount,
                loadedSetId = set.id,
            )
        }
        if (starts) start()
    }

    override fun save(name: String, overwrites: Boolean) {
        val chosen = mutableState.value
        val set = chosen.draft?.toFilter() ?: return
        changeLists {
            val id = saved.saveSet(name, set, chosen.method, chosen.questionCount, chosen.loadedSet?.id.takeIf { overwrites })
            if (id != null) mutableState.update { it.copy(loadedSetId = id) }
        }
    }

    override fun rename(setId: String, name: String) = changeLists { saved.renameSet(setId, name) }

    override fun deleteSet(setId: String) = changeLists { saved.deleteSet(setId) }

    override fun editList(list: VerbList?) = mutableState.update {
        val editor = if (list == null) {
            ListEditor(verbIds = it.draft?.verbIds.orEmpty())
        } else {
            ListEditor(list.id, list.name, list.verbIds, before = list.verbIds)
        }
        it.copy(editor = editor, listsFailed = false)
    }

    override fun changeEditor(change: (ListEditor) -> ListEditor) =
        mutableState.update { it.copy(editor = it.editor?.let(change)) }

    override fun saveEditor() {
        val editor = mutableState.value.editor ?: return
        changeLists {
            saved.saveList(editor.name, editor.verbIds, editor.id) ?: return@changeLists
            // A new list is chosen at once, and a chosen one stays chosen with its new verbs.
            val isChosen = mutableState.value.draft?.verbIds.orEmpty().let { ids ->
                editor.id == null || editor.before.isNotEmpty() && ids.containsAll(editor.before)
            }
            if (isChosen) change { it.copy(verbIds = it.verbIds - editor.before + editor.verbIds) }
            closeEditor()
        }
    }

    override fun closeEditor() = mutableState.update { it.copy(editor = null) }

    override fun deleteList(listId: String) = changeLists { saved.deleteList(listId) }

    private fun changeLists(change: suspend () -> Unit) = command {
        val hasFailed = try {
            change()
            false
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            true
        }
        mutableState.update { it.copy(listsFailed = hasFailed) }
    }

    /** One after another, so that a double tap does nothing twice. */
    private fun command(run: suspend () -> Unit) {
        if (isBusy) return
        isBusy = true
        viewModelScope.launch {
            try {
                run()
            } finally {
                isBusy = false
            }
        }
    }

    private companion object {
        /** Several choices made one after another are counted once. */
        val QUICK_TAPS = 100.milliseconds
    }
}
