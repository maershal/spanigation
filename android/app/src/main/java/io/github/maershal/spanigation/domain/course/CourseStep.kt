package io.github.maershal.spanigation.domain.course

import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.ItemKind

/**
 * One step of the optional path. Steps are defined in [CourseCatalog] and never lock each other. [id] is stored with
 * the progress, so it must never change its meaning. Polish texts mark Spanish words with asterisks.
 */
sealed interface CourseStep {
    val id: String
    val number: Int
    val titlePl: String

    /** The tenses it asks for. The first one is explained before the round. */
    val categories: List<VerbCategory>

    /** Two or three short sentences read before the first round. */
    val lessonPl: String

    /** An approved guide about the same topic. */
    val guideId: String?

    /** Levels ask for forms, milestones ask in sentences. */
    val itemKind: ItemKind

    /** Forms of one tense that share a pattern. */
    data class Level(
        override val number: Int,
        override val titlePl: String,
        val category: VerbCategory,
        val rule: CourseRule,
        /** Forms shown on the path, e.g. *puedo, vuelvo*. */
        val examplesEs: String,
        override val lessonPl: String,
        override val guideId: String? = null,
    ) : CourseStep {
        override val id: String = "L%02d".format(java.util.Locale.ROOT, number)
        override val categories: List<VerbCategory> get() = listOf(category)
        override val itemKind: ItemKind get() = ItemKind.FORM
    }

    /** Joins what the levels before it have taught, in sentences. */
    data class Milestone(
        override val number: Int,
        override val titlePl: String,
        override val categories: List<VerbCategory>,
        override val lessonPl: String,
        override val guideId: String? = null,
    ) : CourseStep {
        override val id: String = "M$number"
        override val itemKind: ItemKind get() = ItemKind.EXERCISE
    }
}

/** How a step is practised. [code] stands in the address of the screen. */
enum class CourseMode(val code: String, val questions: Int) {
    /** A short round that only counts as done. */
    QUIZ("quiz", 5),

    /** Passes a level. */
    CHECK("check", 10),

    /** Passes a milestone. */
    MILESTONE("milestone", 10);

    val canPass: Boolean get() = this != QUIZ

    companion object {
        fun fromCode(code: String?): CourseMode? = entries.find { it.code == code }
    }
}
