package io.github.maershal.spanigation.ui.story

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.library.BookRow
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.speech.Speaker
import io.github.maershal.spanigation.domain.story.Story
import io.github.maershal.spanigation.domain.story.StoryGap
import io.github.maershal.spanigation.domain.story.StoryRepository
import io.github.maershal.spanigation.domain.story.StoryRun
import io.github.maershal.spanigation.domain.story.storyOptions
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StoryState(
    /** Null until the story has been read. */
    val run: StoryRun? = null,
    /** Infinitives by the ID of the verb. */
    val lemmas: Map<String, String> = emptyMap(),
    val failed: Boolean = false,
    /** The phone has a suitable voice. */
    val canListen: Boolean = false,
)

/** Commands name the line or the question they were meant for, so a late tap never reaches another one. */
interface StoryActions {
    fun choose(lineId: String, option: String)
    fun reply(questionId: String, index: Int)
    fun next(page: Int)
    fun again()
    fun listen(text: String)
    fun retry()
}

/** One story. The place in it lives only here and in [saved], so it never touches attempts, reviews or the daily goal. */
class StoryViewModel(
    private val milestone: Int,
    private val repository: StoryRepository,
    private val library: LibraryRepository,
    private val speaker: Speaker,
    private val saved: SavedStateHandle,
) : ViewModel(), StoryActions {
    private val content = MutableStateFlow(StoryState())
    private var shownAt = TimeSource.Monotonic.markNow()

    val state: StateFlow<StoryState> = combine(content, speaker.isAvailable) { content, canListen ->
        content.copy(canListen = canListen)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StoryState())

    init {
        load()
    }

    override fun choose(lineId: String, option: String) = change { it.choose(lineId, option) }

    override fun reply(questionId: String, index: Int) = change { it.reply(questionId, index) }

    override fun next(page: Int) = change { if (it.page == page) it.next() else it }

    override fun again() = change { if (it.isFinished) it.again() else it }

    override fun listen(text: String) = speaker.toggle(text)

    override fun retry() {
        if (content.value.failed) load()
    }

    suspend fun picture(storyId: String, sceneId: String): ByteArray = repository.picture(storyId, sceneId)

    override fun onCleared() = speaker.stop()

    private fun load() {
        content.value = StoryState()
        viewModelScope.launch {
            try {
                val story = repository.stories().first { it.milestone == milestone }
                content.value = read(story)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                content.value = StoryState(failed = true)
            }
        }
    }

    private suspend fun read(story: Story): StoryState {
        val lemmas = mutableMapOf<String, String>()
        val options = story.scenes.flatMap { it.lines }.filter { it.gap != null }.mapIndexed { index, line ->
            line.id to storyOptions(line, formsLike(checkNotNull(line.gap), lemmas), index)
        }.toMap()
        return StoryState(restore(StoryRun(story, options)), lemmas)
    }

    /** All persons of the verb in the tense of [gap]. Empty when the library does not have the verb. */
    private suspend fun formsLike(gap: StoryGap, lemmas: MutableMap<String, String>): Map<Person, String> {
        val page = library.bookPage(gap.slot.verbId, gap.slot.category) ?: return emptyMap()
        lemmas[page.verb.id] = page.verb.lemma
        return page.rows.filterIsInstance<BookRow.Form>().associate { it.slot.person to it.answers.first().answer }
    }

    private fun change(change: (StoryRun) -> StoryRun) {
        val old = content.value.run ?: return
        val new = change(old)
        // A tap that follows a change of screen too closely was aimed at what had been there before.
        if (new == old || shownAt.elapsedNow() < DOUBLE_TAP) return
        if (new.page != old.page) speaker.stop()
        shownAt = TimeSource.Monotonic.markNow()
        content.value = content.value.copy(run = new)
        saved[PAGE] = new.page
        saved[LINES] = ArrayList(new.choices.keys)
        saved[CHOICES] = ArrayList(new.choices.values)
        saved[QUESTIONS] = ArrayList(new.replies.keys)
        saved[REPLIES] = new.replies.values.toIntArray()
    }

    /** From the beginning when another version of the app has another text. */
    private fun restore(fresh: StoryRun): StoryRun {
        val page = saved.get<Int>(PAGE) ?: return fresh
        val choices = saved.get<ArrayList<String>>(LINES).orEmpty().zip(saved.get<ArrayList<String>>(CHOICES).orEmpty()).toMap()
        val replies = saved.get<ArrayList<String>>(QUESTIONS).orEmpty().zip(saved.get<IntArray>(REPLIES)?.toList().orEmpty()).toMap()
        val isKnown = choices.all { (line, choice) -> choice in fresh.options[line].orEmpty() } &&
            replies.all { (id, index) -> fresh.story.questions.any { it.id == id && index in it.options.indices } }
        return if (isKnown) fresh.copy(page = page, choices = choices, replies = replies) else fresh
    }

    private companion object {
        const val PAGE = "storyPage"
        const val LINES = "storyLines"
        const val CHOICES = "storyChoices"
        const val QUESTIONS = "storyQuestions"
        const val REPLIES = "storyReplies"

        /** The same limit Android uses to tell a double tap from two taps. */
        val DOUBLE_TAP = 300.milliseconds
    }
}
