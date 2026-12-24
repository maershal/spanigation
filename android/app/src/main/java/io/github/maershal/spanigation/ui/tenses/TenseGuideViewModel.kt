package io.github.maershal.spanigation.ui.tenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.content.CategoryNote
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.formation
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.speech.Speaker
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

/** What the library adds to a guide. The table, the groups and the cues never depend on it. */
sealed interface GuideContent {
    data object Loading : GuideContent

    data object Failed : GuideContent

    /** [verbIds] are those verbs of the irregular groups that can be opened. */
    data class Ready(val note: CategoryNote?, val hasForms: Boolean, val verbIds: Set<String>) : GuideContent
}

data class TenseGuideState(
    val tense: VerbCategory,
    val content: GuideContent = GuideContent.Loading,
    /** The phone has a suitable voice. */
    val canListen: Boolean = false,
) {
    val note: CategoryNote? get() = (content as? GuideContent.Ready)?.note

    /** The only texts that may be read aloud. */
    val audible: Set<String> get() = audibleIn(tense, note)
}

/** Spanish sentences on a page about [tense]. */
internal fun audibleIn(tense: VerbCategory, note: CategoryNote?): Set<String> =
    setOf(tense.formation.anchor.es) + note?.examples.orEmpty().map { it.es }

interface TenseGuideActions {
    fun listen(text: String)

    fun retry()
}

/** One tense without any verb. Only reads the library, so it cannot change rounds or grades. */
@OptIn(ExperimentalCoroutinesApi::class)
class TenseGuideViewModel(
    private val tense: VerbCategory,
    private val library: LibraryRepository,
    private val speaker: Speaker,
) : ViewModel(), TenseGuideActions {
    private val attempt = MutableStateFlow(0)

    private val content: Flow<GuideContent> = attempt.flatMapLatest {
        library.changes.map { read() }.catch { emit(GuideContent.Failed) }
    }

    val state: StateFlow<TenseGuideState> = combine(content, speaker.isAvailable) { content, canListen ->
        TenseGuideState(tense, content, canListen)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TenseGuideState(tense))

    private suspend fun read(): GuideContent = GuideContent.Ready(
        note = library.note(tense),
        hasForms = tense in library.practiceChoices().categories,
        verbIds = tense.formation.groups.flatMap { it.examples }.map { it.verbId }.distinct()
            .filterTo(mutableSetOf()) { library.verbEntry(it) != null },
    )

    /** A late tap may still carry a text that is not shown any more. */
    override fun listen(text: String) {
        if (text in state.value.audible) speaker.toggle(text)
    }

    override fun retry() {
        attempt.value++
    }

    override fun onCleared() = speaker.stop()
}
