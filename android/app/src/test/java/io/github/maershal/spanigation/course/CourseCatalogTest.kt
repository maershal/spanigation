package io.github.maershal.spanigation.course

import io.github.maershal.spanigation.content.Packs
import io.github.maershal.spanigation.content.valid
import io.github.maershal.spanigation.domain.content.ContentPack
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.mixedParts
import io.github.maershal.spanigation.domain.course.CourseCatalog
import io.github.maershal.spanigation.domain.course.CourseForm
import io.github.maershal.spanigation.domain.course.CourseStep
import io.github.maershal.spanigation.domain.library.APPROVED_LIBRARY
import io.github.maershal.spanigation.domain.library.PackJoiner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Runs on the whole library that comes with the app. */
class CourseCatalogTest {
    @Test
    fun thereAre46LevelsAnd9MilestonesWithTheirOwnIds() {
        assertEquals((1..46).toList(), CourseCatalog.levels.map { it.number })
        assertEquals((1..9).toList(), CourseCatalog.milestones.map { it.number })
        assertEquals(55, CourseCatalog.steps.map { it.id }.toSet().size)
        assertEquals("L01", CourseCatalog.steps.first().id)
        assertEquals("M9", CourseCatalog.steps.last().id)
        assertEquals(
            listOf("L09" to "M1", "L16" to "M2", "L18" to "M3", "L20" to "M4", "L23" to "M5", "L27" to "M6", "L32" to "M7", "L43" to "M8", "L46" to "M9"),
            CourseCatalog.milestones.map { CourseCatalog.steps[CourseCatalog.steps.indexOf(it) - 1].id to it.id },
        )
    }

    /** An older library without the later tenses has no gap before them. */
    @Test
    fun laterTensesStandAtTheEnd() {
        val second = setOf(
            VerbCategory.GOING_TO, VerbCategory.JUST_DONE, VerbCategory.GERUND, VerbCategory.PROGRESSIVE, VerbCategory.PARTICIPLE,
            VerbCategory.SUBJUNCTIVE_IMPERFECT,
        )
        val first = setOf(VerbCategory.CONDITIONAL, VerbCategory.PROHIBITION, VerbCategory.SUBJUNCTIVE_PRESENT, VerbCategory.PLUPERFECT)
        for ((later, start) in listOf(first + second to "L24", second to "L33")) {
            val index = CourseCatalog.steps.indexOfFirst { step -> step.categories.any { it in later } }
            assertEquals(start, CourseCatalog.steps[index].id)
            assertTrue(CourseCatalog.steps.drop(index).all { step -> step.categories.all { it in later } })
        }
    }

    @Test
    fun everyGuideExists() {
        val named = CourseCatalog.steps.mapNotNull { it.guideId }.toSet()
        assertEquals(emptySet<String>(), named - Packs.guideIds)
    }

    @Test
    fun everyLevelHasItsForms() {
        val expected = listOf(
            526, 355, 280, 213, 28, 46, 180, 123, 159, 1120, 180, 657, 313, 120, 58, 204,
            1216, 24, 1132, 168, 456, 225, 563, 1132, 168, 470, 881, 634, 748, 492, 1120, 180,
            1108, 330, 1084, 167, 40, 54, 886, 252, 264, 188, 30, 988, 204, 252,
        )
        val verbs = listOf(
            88, 67, 49, 36, 9, 46, 48, 32, 50, 188, 30, 113, 58, 82, 29, 34,
            204, 4, 190, 28, 105, 45, 172, 190, 28, 94, 197, 107, 130, 106, 188, 30,
            186, 55, 182, 167, 40, 54, 149, 42, 44, 188, 30, 166, 34, 42,
        )
        val found = CourseCatalog.levels.associateWith { formsOf(it) }
        assertEquals(expected, found.values.map { it.size })
        assertEquals(verbs, found.values.map { forms -> forms.distinctBy { it.slot.verbId }.size })
        assertTrue(found.values.all { it.size >= 24 })
    }

    /** Their explanations speak of a change that a beginner has not met yet. Those of *hacemos* and *leí* do not. */
    @Test
    fun regularLevelsLeaveOutVerbsThatAlternate() {
        fun levelsOf(vararg forms: String) = forms.map { id ->
            CourseCatalog.levels.filter { level -> formsOf(level).any { it.slot.formId == id } }.map { it.id }
        }
        val left = levelsOf("demostrar.pres.1pl", "enviar.pres.1pl", "acostarse.pres.1pl", "pedir.pret.1sg", "poder.subj.pres.1pl")
        assertEquals(List(5) { emptyList<String>() }, left)
        assertEquals(listOf("L08", "L02", "L02", "L13").map(::listOf), levelsOf("demostrar.pres.3sg", "hacer.pres.1pl", "coger.pres.1pl", "leer.pret.1sg"))
    }

    @Test
    fun noFormBelongsToTwoLevels() {
        val all = CourseCatalog.levels.flatMap { formsOf(it) }
        assertEquals(all.size, all.distinctBy { it.slot }.size)
    }

    @Test
    fun formsWithoutAnExplanationAreNotLost() {
        val categories = CourseCatalog.steps.flatMap { it.categories }.toSet()
        val unexplained = library.filter { !it.hasBuild && it.slot.category in categories }
        assertEquals(94, unexplained.size)
        val byLevel = CourseCatalog.levels.associate { level -> level.id to formsOf(level).count { !it.hasBuild } }.filterValues { it > 0 }
        assertEquals(mapOf("L27" to 25, "L30" to 36, "L37" to 3, "L41" to 12, "L45" to 18), byLevel)
    }

    @Test
    fun milestonesHaveTheirSentences() {
        val categoryOf = library.associate { it.slot.formId to it.slot.category }
        val sentences = CourseCatalog.milestones.map { step ->
            packs.flatMap { it.exercises }
                .count { categoryOf[it.formIds.first()] in step.categories && it.topic !in CourseCatalog.OTHER_TOPICS }
        }
        assertEquals(listOf(30, 34, 17, 8, 13, 61, 68, 103, 22), sentences)
    }

    /** What the path shows under the name of a level is asked for in that level. */
    @Test
    fun examplesBelongToTheirLevels() {
        for (level in CourseCatalog.levels) {
            val answers = formsOf(level).flatMap { answers.getValue(it.slot.formId) }.toSet()
            assertEquals(level.id, emptyList<String>(), level.examplesEs.split(", ") - answers)
        }
    }

    @Test
    fun lessonsAreShortAndMarkTheirSpanish() {
        for (step in CourseCatalog.steps) {
            assertEquals(step.id, 0, step.lessonPl.count { it == '*' } % 2)
            assertTrue(step.id, mixedParts(step.lessonPl).any { it.isSpanish } && step.lessonPl.length in 60..330)
        }
    }

    private fun formsOf(level: CourseStep.Level) = library.filter { it.slot.category == level.category && level.rule.accepts(it) }

    private companion object {
        lateinit var verbs: Map<String, Verb>

        val packs: List<ContentPack> = PackJoiner().let { joiner ->
            joiner.add(valid(Packs.starter))
            // Places in the ranking of the first verbs come from a later pack.
            val additions = APPROVED_LIBRARY.map { joiner.add(valid(Packs.bundled(it.packId), joiner.known)).content }
            verbs = joiner.known.verbs
            listOf(valid(Packs.starter)) + additions
        }

        val answers: Map<String, List<String>> = packs.flatMap { it.forms }.associate { it.id to it.answers }

        val library: List<CourseForm> = packs.flatMap { it.builds }.groupBy { it.formId }.let { builds ->
            packs.flatMap { it.forms }.map { form ->
                val verb = verbs.getValue(form.slot.verbId)
                CourseForm.of(form, verb.lemma, verb.pronominal == true, verb.rank, builds[form.id].orEmpty())
            }
        }.let(CourseForm::withAlternations)
    }
}
