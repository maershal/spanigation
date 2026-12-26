package io.github.maershal.spanigation.domain.course

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.ItemKind
import kotlin.random.Random
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** A form or a sentence that a step may ask about. [slot] is the form itself, or the target of the sentence. */
data class CourseItem(val id: String, val slot: FormSlot)

/** How many active forms and sentences the library has in each tense. */
data class CourseContent(val forms: Map<VerbCategory, Int> = emptyMap(), val sentences: Map<VerbCategory, Int> = emptyMap()) {
    val hasForms: Boolean get() = forms.values.any { it > 0 }

    /**
     * Whether a pack has to be imported before [step] can be practised. Every tense has to be there, because
     * a milestone passed on one of its two tenses would say too much.
     */
    fun lacks(step: CourseStep): Boolean {
        val counts = when (step.itemKind) {
            ItemKind.FORM -> forms
            ItemKind.EXERCISE -> sentences
        }
        return step.categories.any { (counts[it] ?: 0) == 0 }
    }
}

/** Reads what the steps may ask about from the library. */
interface CoursePool {
    /** Cheap enough for a screen that shows every step. Emits again after every change of content. */
    val content: Flow<CourseContent>

    /** Active items of [step] that are not switched off in practice. Reads explanations of its own tense only. */
    suspend fun items(step: CourseStep): List<CourseItem>
}

/** What the card on "Dzisiaj" shows. No [current] step means that all of them have been passed. */
data class CourseSummary(val passedLevels: Int, val current: CourseStep?)

object CourseSelector {
    /** The first step not passed yet, or null after the last one. It is only a suggestion: every step can be opened. */
    fun current(progress: Map<String, CourseProgress>): CourseStep? =
        CourseCatalog.steps.find { progress[it.id]?.isPassed != true }

    fun passedLevels(progress: Map<String, CourseProgress>): Int =
        CourseCatalog.levels.count { progress[it.id]?.isPassed == true }

    /** Null while the library has no forms at all. */
    fun summary(progress: CourseProgressRepository, pool: CoursePool): Flow<CourseSummary?> =
        combine(progress.progress, pool.content) { steps, content ->
            if (content.hasForms) CourseSummary(passedLevels(steps), current(steps)) else null
        }

    /**
     * Draws up to [count] items: equally many of every tense as far as they go, then different verbs, then persons as even
     * as possible.
     */
    fun draw(items: List<CourseItem>, count: Int, random: Random): List<CourseItem> {
        val waiting = items.shuffled(random).toMutableList()
        val chosen = mutableListOf<CourseItem>()
        while (chosen.size < count && waiting.isNotEmpty()) {
            val next = waiting.minWith(
                compareBy(
                    { item -> chosen.count { it.slot.category == item.slot.category } },
                    { item -> chosen.count { it.slot.verbId == item.slot.verbId } },
                    { item -> chosen.count { it.slot.person == item.slot.person } },
                ),
            )
            waiting -= next
            chosen += next
        }
        return chosen
    }
}
