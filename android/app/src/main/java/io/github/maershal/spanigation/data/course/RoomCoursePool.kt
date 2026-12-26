package io.github.maershal.spanigation.data.course

import androidx.room.withTransaction
import io.github.maershal.spanigation.data.db.CategoryCountRow
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.data.db.slotOf
import io.github.maershal.spanigation.data.db.toDomain
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.course.CourseCatalog
import io.github.maershal.spanigation.domain.course.CourseContent
import io.github.maershal.spanigation.domain.course.CourseForm
import io.github.maershal.spanigation.domain.course.CourseItem
import io.github.maershal.spanigation.domain.course.CoursePool
import io.github.maershal.spanigation.domain.course.CourseStep
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.LibraryRepository
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext

/**
 * Working out the kind of every form takes the explanations of a whole tense, so the result is kept until the library
 * changes, which is watched in [scope]. [library] must read from the same [database].
 */
class RoomCoursePool(
    private val database: SpanigationDatabase,
    private val library: LibraryRepository,
    scope: CoroutineScope,
) : CoursePool {
    private val dao = database.libraryDao()

    /** By the tense, then by the ID of the form. */
    private val kept = ConcurrentHashMap<VerbCategory, Map<String, CourseForm>>()

    init {
        library.changes.onEach { kept.clear() }.catch { }.launchIn(scope)
    }

    override val content: Flow<CourseContent> =
        database.invalidationTracker.createFlow("verbs", "forms", "exercises", "exercise_forms").map {
            database.withTransaction {
                CourseContent(dao.countFormsByCategory().counts(), dao.countSentencesByCategory(CourseCatalog.OTHER_TOPICS).counts())
            }
        }.distinctUntilChanged()

    override suspend fun items(step: CourseStep): List<CourseItem> = when (step.itemKind) {
        ItemKind.EXERCISE -> {
            val sentences = library.exerciseCandidates(filterOf(step))
            val topics = library.exercisesById(sentences.map { it.exerciseId }).mapValues { it.value.exercise.topic }
            sentences.filter { topics[it.exerciseId] !in CourseCatalog.OTHER_TOPICS }.map { CourseItem(it.exerciseId, it.target) }
        }
        ItemKind.FORM -> {
            val candidates = library.formCandidates(filterOf(step))
            when (step) {
                is CourseStep.Milestone -> candidates
                is CourseStep.Level -> {
                    val forms = classified(step.category, candidates.map { it.formId })
                    candidates.filter { forms[it.formId]?.let(step.rule::accepts) == true }
                }
            }.map { CourseItem(it.formId, it.slot) }
        }
    }

    private fun filterOf(step: CourseStep) = FormFilter(categories = step.categories.toSet(), withAdvanced = true)

    /** Reads the tense again also when a form of [needed] has just been imported and the news has not come yet. */
    private suspend fun classified(category: VerbCategory, needed: List<String>): Map<String, CourseForm> =
        kept[category]?.takeIf { forms -> needed.all { it in forms } } ?: read(category).also { kept[category] = it }

    private suspend fun read(category: VerbCategory): Map<String, CourseForm> {
        val (forms, builds) = database.withTransaction {
            val blocks = dao.buildBlocksForCategory(category.code).groupBy { it.formId to it.answer }
            val builds = dao.buildsForCategory(category.code).map { it.toDomain(blocks[it.formId to it.answer].orEmpty()) }
            dao.courseForms(category.code) to builds.groupBy { it.formId }
        }
        return withContext(Dispatchers.Default) {
            forms.associate {
                val form = VerbForm(it.id, slotOf(it.verbId, category.code, it.person), listOf(it.answer))
                it.id to CourseForm.of(form, it.lemma, it.pronominal == true, it.rank, builds[it.id].orEmpty())
            }
        }
    }
}

private fun List<CategoryCountRow>.counts(): Map<VerbCategory, Int> =
    mapNotNull { row -> VerbCategory.fromCode(row.category)?.let { it to row.count } }.toMap()
