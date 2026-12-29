package io.github.maershal.spanigation.domain.story

import io.github.maershal.spanigation.domain.content.Person

private const val WRONG_OPTIONS = 2

/**
 * Forms to choose from for the gap of [line]: the right one and two of other persons, in the order of persons, so that
 * the place says nothing. [forms] are the forms of the same verb and tense. Empty when the library lacks what is needed;
 * such a gap is read as an ordinary line. [turn] only makes other persons come up in other gaps.
 */
fun storyOptions(line: StoryLine, forms: Map<Person, String>, turn: Int): List<String> {
    val gap = line.gap ?: return emptyList()
    val right = forms[gap.slot.person]?.takeIf { it.equals(gap.answer, ignoreCase = true) } ?: return emptyList()
    val others = forms.filterValues { it != right }.toSortedMap().values.distinct()
    if (others.size < WRONG_OPTIONS) return emptyList()
    val wrong = List(WRONG_OPTIONS) { others[(turn + it) % others.size] }
    return forms.toSortedMap().values.distinct().filter { it == right || it in wrong }
}

/**
 * Reading one story. It stores no attempts and changes no reviews. Pages are its scenes, then its questions, then the
 * summary. [options] belong to lines with a gap, by the ID of the line.
 */
data class StoryRun(
    val story: Story,
    val options: Map<String, List<String>>,
    val page: Int = 0,
    val choices: Map<String, String> = emptyMap(),
    val replies: Map<String, Int> = emptyMap(),
) {
    val scene: StoryScene? get() = story.scenes.getOrNull(page)
    val question: StoryQuestion? get() = story.questions.getOrNull(page - story.scenes.size)
    val isFinished: Boolean get() = page >= story.scenes.size + story.questions.size

    /** The first line of the scene that waits for its form. Nothing below it is shown yet. */
    val openLine: StoryLine? get() = scene?.lines?.firstOrNull { it.isAsked && it.id !in choices }

    val shownLines: List<StoryLine>
        get() {
            val lines = scene?.lines.orEmpty()
            val open = openLine ?: return lines
            return lines.take(lines.indexOf(open) + 1)
        }

    val canGoOn: Boolean get() = !isFinished && openLine == null && question?.let { it.id in replies } != false

    val askedLines: List<StoryLine> get() = story.scenes.flatMap { it.lines }.filter { it.isAsked }
    val missedLines: List<StoryLine> get() = askedLines.filter { isRight(it) != true }
    val rightReplies: Int get() = story.questions.count { replies[it.id] == it.correctIndex }

    /** Null before the choice, and for a line that asks about nothing. */
    fun isRight(line: StoryLine): Boolean? = choices[line.id]?.equals(line.gap?.answer, ignoreCase = true)

    fun choose(lineId: String, option: String): StoryRun =
        if (openLine?.id != lineId || option !in options.getValue(lineId)) this else copy(choices = choices + (lineId to option))

    fun reply(questionId: String, index: Int): StoryRun {
        val asked = question?.takeIf { it.id == questionId && it.id !in replies && index in it.options.indices } ?: return this
        return copy(replies = replies + (asked.id to index))
    }

    fun next(): StoryRun = if (canGoOn) copy(page = page + 1) else this

    fun again(): StoryRun = StoryRun(story, options)

    private val StoryLine.isAsked: Boolean get() = !options[id].isNullOrEmpty()
}
