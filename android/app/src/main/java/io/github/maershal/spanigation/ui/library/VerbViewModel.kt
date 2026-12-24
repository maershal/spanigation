package io.github.maershal.spanigation.ui.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.content.CategoryNote
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.BookPage
import io.github.maershal.spanigation.domain.library.BookRow
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.library.PracticeTarget
import io.github.maershal.spanigation.domain.library.ShownExample
import io.github.maershal.spanigation.domain.library.VerbEntry
import io.github.maershal.spanigation.domain.library.VerbMarks
import io.github.maershal.spanigation.domain.library.VerbPractice
import io.github.maershal.spanigation.domain.library.verbMarks
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.ui.practice.spoken
import io.github.maershal.spanigation.ui.tenses.audibleIn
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

/** What the user has chosen in the table. Any number of tenses and forms may be unfolded, in every tab. */
data class VerbPlace(
    val tab: TenseTab = TenseTab.INDICATIVE,
    val openTenses: Set<VerbCategory> = emptySet(),
    val openForms: Set<String> = emptySet(),
    val areExamplesOpen: Boolean = false,
    /** Null shows sentences of every tense. */
    val exampleTense: VerbCategory? = null,
    /** How many sentences at most are on the screen. */
    val exampleLimit: Int = EXAMPLES_AT_ONCE,
    /** The tense whose page "O czasie" covers the table. */
    val note: VerbCategory? = null,
    val showsAdvanced: Boolean = false,
) {
    companion object {
        /** A verb may have hundreds of sentences, far more than anyone reads at once. */
        const val EXAMPLES_AT_ONCE = 20
    }
}

data class VerbState(
    val place: VerbPlace = VerbPlace(),
    val content: VerbContent = VerbContent.Loading,
    /** The phone has a suitable voice. */
    val canListen: Boolean = false,
    /** The last change of a switch or of the star could not be stored, so they are as they were. */
    val saveFailed: Boolean = false,
) {
    /** The tense of the page "O czasie". Null also when the tense has left the library since. */
    val openNote: VerbCategory?
        get() = place.note?.takeIf { tense -> content is VerbContent.Ready && content.entry.coverage(TenseTab.of(tense)).any { it.tense == tense } }

    /** Tenses that the current tab lists, without the advanced ones until they are asked for. */
    fun listed(coverage: List<TenseCoverage>): List<TenseCoverage> =
        coverage.filter { place.showsAdvanced || !it.tense.isAdvanced }

    /** The tense chosen among the examples. Null also when its last sentence has left the library since. */
    val exampleTense: VerbCategory?
        get() = place.exampleTense?.takeIf { content is VerbContent.Ready && it in content.exampleTenses }

    /** Sentences of the chosen tense, also those that still wait for "Pokaż więcej". */
    val chosenExamples: List<ShownExample>
        get() {
            val all = (content as? VerbContent.Ready)?.examples.orEmpty()
            return exampleTense?.let { tense -> all.filter { it.slot.category == tense } } ?: all
        }

    /** The only texts that may be read aloud now. All of them are on the screen. */
    val audible: Set<String>
        get() {
            if (content !is VerbContent.Ready) return emptySet()
            openNote?.let { return audibleIn(it, content.notes[it]) }
            return buildSet {
                add(content.entry.verb.lemma)
                for (tense in listed(content.entry.coverage(place.tab)).map { it.tense }.filter { it in place.openTenses }) {
                    for (row in content.pages[tense]?.rows.orEmpty()) {
                        if (row is BookRow.Form) addAll(row.spoken(isOpen = row.slot.formId in place.openForms))
                    }
                }
                if (place.areExamplesOpen) addAll(chosenExamples.take(place.exampleLimit).map { it.es })
            }
        }
}

sealed interface VerbContent {
    data object Loading : VerbContent

    data object Failed : VerbContent

    /** The verb has been withdrawn. */
    data object Gone : VerbContent

    /** [pages] holds only unfolded tenses, [notes] every tense of the verb that has one. */
    data class Ready(
        val entry: VerbEntry,
        val pages: Map<VerbCategory, BookPage>,
        val notes: Map<VerbCategory, CategoryNote>,
        val examples: List<ShownExample> = emptyList(),
        val marks: VerbMarks = VerbMarks(),
    ) : VerbContent {
        val practice: VerbPractice get() = marks.practiceOf(entry)
        val isFavorite: Boolean get() = entry.verb.id in marks.favorites

        /** Tenses that have a sentence, in display order. */
        val exampleTenses: List<VerbCategory> get() = examples.map { it.slot.category }.distinct().sorted()
    }
}

/**
 * Reads the availability of all tenses, but the forms and explanations only of [openTenses]. Pages found in [loaded]
 * are not read again and new ones are added there, so it must not outlive a change of the library.
 */
suspend fun LibraryRepository.verbContent(
    verbId: String,
    openTenses: Set<VerbCategory>,
    loaded: MutableMap<VerbCategory, BookPage> = mutableMapOf(),
): VerbContent {
    val entry = verbEntry(verbId) ?: return VerbContent.Gone
    val known = TenseTab.entries.flatMap { entry.coverage(it) }.map { it.tense }
    return VerbContent.Ready(
        entry = entry,
        pages = buildMap {
            for (tense in known.filter { it in openTenses }) {
                val page = loaded[tense] ?: bookPage(verbId, tense)?.also { loaded[tense] = it } ?: continue
                put(tense, page)
            }
        },
        notes = known.mapNotNull { note(it) }.associateBy { it.category },
        examples = examples(verbId),
        marks = verbMarks(),
    )
}

interface VerbActions {
    fun select(tab: TenseTab)

    fun setUnfolded(tense: VerbCategory, isUnfolded: Boolean)

    fun setUnfolded(formId: String, isUnfolded: Boolean)

    fun setExamplesUnfolded(isUnfolded: Boolean)

    /** Null chooses every tense. */
    fun chooseExamples(tense: VerbCategory?)

    fun showMoreExamples()

    fun setAdvancedShown(isShown: Boolean)

    fun openNote(tense: VerbCategory)

    fun closeNote()

    /** Counts from the next round on. The switches of forms keep their places while the verb is off. */
    fun setVerbInPractice(isIn: Boolean)

    fun setFormInPractice(formId: String, isIn: Boolean)

    /** Switches on the verb and all its forms. */
    fun switchEverythingOn()

    fun setFavorite(isFavorite: Boolean)

    fun listen(text: String)

    fun retry()
}

/**
 * All tenses of one verb. Starts at [startTense], with [startForm] unfolded, when it was opened from the book or from a
 * form that was found. The place outlives the process.
 * Knows nothing about rounds and grades, so nothing done here can change them. Switches only tell later rounds what to
 * leave out.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class VerbViewModel(
    private val verbId: String,
    startTense: VerbCategory?,
    private val library: LibraryRepository,
    private val speaker: Speaker,
    private val saved: SavedStateHandle,
    startForm: String? = null,
) : ViewModel(), VerbActions {
    private val place = MutableStateFlow(
        restoredPlace()
            ?: startTense?.let { VerbPlace(TenseTab.of(it), setOf(it), setOfNotNull(startForm), showsAdvanced = it.isAdvanced) }
            ?: VerbPlace(),
    )
    private val attempt = MutableStateFlow(0)
    private val saveFailed = MutableStateFlow(false)

    private val content: Flow<VerbContent> = attempt.flatMapLatest {
        library.changes.flatMapLatest {
            // Lives until the next change, so unfolding a tense reads only that one.
            val loaded = mutableMapOf<VerbCategory, BookPage>()
            place.map { it.openTenses }.distinctUntilChanged().map { library.verbContent(verbId, it, loaded) }
        }.catch { emit(VerbContent.Failed) }
    }

    val state: StateFlow<VerbState> = combine(place, content, speaker.isAvailable, saveFailed, ::VerbState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VerbState(place.value))

    override fun select(tab: TenseTab) = move { it.copy(tab = tab) }

    override fun setUnfolded(tense: VerbCategory, isUnfolded: Boolean) =
        move { it.copy(openTenses = it.openTenses.with(tense, isUnfolded)) }

    override fun setUnfolded(formId: String, isUnfolded: Boolean) =
        move { it.copy(openForms = it.openForms.with(formId, isUnfolded)) }

    override fun setExamplesUnfolded(isUnfolded: Boolean) = move { it.copy(areExamplesOpen = isUnfolded) }

    override fun chooseExamples(tense: VerbCategory?) =
        move { it.copy(exampleTense = tense, exampleLimit = VerbPlace.EXAMPLES_AT_ONCE) }

    override fun showMoreExamples() = move { it.copy(exampleLimit = it.exampleLimit + VerbPlace.EXAMPLES_AT_ONCE) }

    override fun setAdvancedShown(isShown: Boolean) = move { it.copy(showsAdvanced = isShown) }

    override fun openNote(tense: VerbCategory) = move { it.copy(note = tense) }

    override fun closeNote() = move { it.copy(note = null) }

    override fun setVerbInPractice(isIn: Boolean) = store { setInPractice(PracticeTarget.VERB, verbId, isIn) }

    override fun setFormInPractice(formId: String, isIn: Boolean) = store { setInPractice(PracticeTarget.FORM, formId, isIn) }

    override fun switchEverythingOn() = store { includeWholeVerb(verbId) }

    override fun setFavorite(isFavorite: Boolean) = store { setFavorite(verbId, isFavorite) }

    /** The screen follows the stored state, so a failed change simply does not show. */
    private fun store(change: suspend LibraryRepository.() -> Unit) {
        viewModelScope.launch {
            saveFailed.value = try {
                library.change()
                false
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                true
            }
        }
    }

    /** A late tap may still carry a text that is not shown any more. */
    override fun listen(text: String) {
        if (text in state.value.audible) speaker.toggle(text)
    }

    override fun retry() {
        attempt.value++
    }

    override fun onCleared() = speaker.stop()

    private fun <T> Set<T>.with(element: T, isIncluded: Boolean) = if (isIncluded) this + element else this - element

    private fun move(change: (VerbPlace) -> VerbPlace) {
        val next = change(place.value)
        if (next == place.value) return
        speaker.stop()
        saved[TAB] = next.tab.name
        saved[TENSES] = ArrayList(next.openTenses.map { it.code })
        saved[FORMS] = ArrayList(next.openForms)
        saved[EXAMPLES] = next.areExamplesOpen
        saved[EXAMPLE_TENSE] = next.exampleTense?.code
        saved[EXAMPLE_LIMIT] = next.exampleLimit
        saved[NOTE] = next.note?.code
        saved[ADVANCED] = next.showsAdvanced
        place.value = next
    }

    private fun restoredPlace(): VerbPlace? {
        val tab = saved.get<String>(TAB) ?: return null
        return VerbPlace(
            tab = TenseTab.valueOf(tab),
            openTenses = saved.get<List<String>>(TENSES).orEmpty().mapNotNull(VerbCategory::fromCode).toSet(),
            openForms = saved.get<List<String>>(FORMS).orEmpty().toSet(),
            areExamplesOpen = saved[EXAMPLES] ?: false,
            exampleTense = saved.get<String>(EXAMPLE_TENSE)?.let(VerbCategory::fromCode),
            exampleLimit = saved[EXAMPLE_LIMIT] ?: VerbPlace.EXAMPLES_AT_ONCE,
            note = saved.get<String>(NOTE)?.let(VerbCategory::fromCode),
            showsAdvanced = saved[ADVANCED] ?: false,
        )
    }

    private companion object {
        const val TAB = "tab"
        const val TENSES = "openTenses"
        const val FORMS = "openForms"
        const val EXAMPLES = "openExamples"
        const val EXAMPLE_TENSE = "exampleTense"
        const val EXAMPLE_LIMIT = "exampleLimit"
        const val NOTE = "note"
        const val ADVANCED = "showsAdvanced"
    }
}
