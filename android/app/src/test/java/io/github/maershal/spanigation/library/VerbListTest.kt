package io.github.maershal.spanigation.library

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.MatchedForm
import io.github.maershal.spanigation.domain.library.Page
import io.github.maershal.spanigation.domain.library.VerbFilter
import io.github.maershal.spanigation.domain.library.VerbMatch
import io.github.maershal.spanigation.domain.library.VerbOrder
import io.github.maershal.spanigation.domain.library.VerbSearchPage
import io.github.maershal.spanigation.ui.library.FoundForms
import io.github.maershal.spanigation.ui.library.VerbRequest
import io.github.maershal.spanigation.ui.library.VerbResults
import io.github.maershal.spanigation.ui.library.foundForms
import io.github.maershal.spanigation.ui.library.verbResults
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** Rules of the list of verbs without a database or a screen. */
class VerbListTest {
    private fun verbs(count: Int) = (1..count).map { VerbMatch(Verb("v$it", "v$it", "x"), emptyList()) }

    private fun page(total: Int, page: Page) = VerbSearchPage(total, verbs(total).drop(page.offset).take(page.limit))

    private fun Flow<VerbRequest>.inOrder() = map { it to VerbOrder.ALPHABET }

    @Test
    fun lateAnswerNeverReplacesANewerOne() = runBlocking {
        val slowAnswer = CompletableDeferred<Unit>()
        val slowStarted = CompletableDeferred<Unit>()
        // Even a search that ignores being cancelled must not get through.
        val search = { query: String, page: Page, _: VerbOrder, _: VerbFilter ->
            flow {
                if (query == "s") withContext(NonCancellable) {
                    slowStarted.complete(Unit)
                    slowAnswer.await()
                }
                emit(page(query.length, page))
            }
        }
        val requests = MutableStateFlow(VerbRequest("s"))
        val seen = mutableListOf<VerbResults>()
        val job = launch(start = CoroutineStart.UNDISPATCHED) { requests.inOrder().verbResults(search).collect { seen += it } }
        withTimeout(5_000) { slowStarted.await() }
        requests.value = VerbRequest("sa")
        yield()
        requests.value = VerbRequest("sal")
        yield()
        slowAnswer.complete(Unit)
        val queries = { seen.map { (it as VerbResults.Ready).query } }
        withTimeout(5_000) { while (queries().lastOrNull() != "sal") yield() }
        repeat(10) { yield() }
        assertEquals("The newest stays", "sal", queries().last())
        assertFalse("The late answer is dropped", "s" in queries())
        job.cancel()
    }

    @Test
    fun failureIsShownAndRepeatingTheSameQueryWorks() = runBlocking {
        var isBroken = true
        val search = { _: String, page: Page, _: VerbOrder, _: VerbFilter ->
            flow {
                if (isBroken) throw IOException("test")
                emit(page(3, page))
            }
        }
        val requests = MutableStateFlow(VerbRequest("s"))
        val results = requests.inOrder().verbResults(search)
        assertEquals(VerbResults.Failed, results.first())
        isBroken = false
        requests.value = requests.value.copy(attempt = 1)
        assertEquals(VerbResults.Ready("s", 3, verbs(3)), results.first())
    }

    @Test
    fun pagesGrowUntilEverythingIsLoaded() = runBlocking {
        val search: (String, Page, VerbOrder, VerbFilter) -> Flow<VerbSearchPage> = { _, page, _, _ -> flowOf(page(120, page)) }
        var request = VerbRequest()
        val sizes = mutableListOf<Int>()
        while (true) {
            val results = MutableStateFlow(request).inOrder().verbResults(search).first() as VerbResults.Ready
            assertEquals(120, results.total)
            assertEquals("Every verb once", results.matches.size, results.matches.distinctBy { it.verb.id }.size)
            sizes += results.matches.size
            val next = request.withNextPage(results)
            if (next == request) break
            request = next
        }
        assertEquals(listOf(50, 100, 120), sizes)
    }

    @Test
    fun nextPageIsAskedForOnce() {
        val request = VerbRequest("s")
        val results = VerbResults.Ready("s", 120, verbs(50))
        val next = request.withNextPage(results)
        assertEquals(100, next.limit)
        assertSame("Already on its way", next, next.withNextPage(results))
        val other = VerbRequest("sa")
        assertSame("Results of another query", other, other.withNextPage(results))
        val favorites = VerbRequest("s", filter = VerbFilter.FAVORITES)
        assertSame("Results of another filter", favorites, favorites.withNextPage(results))
        assertSame(request, request.withNextPage(VerbResults.Loading))
        assertSame(request, request.withNextPage(VerbResults.Failed))
        assertSame("Exactly one page", request, request.withNextPage(VerbResults.Ready("s", 50, verbs(50))))
    }

    @Test
    fun jumpLoadsTheVerbAndWhatFollowsIt() {
        assertEquals(100, VerbRequest().reaching(0).limit)
        assertEquals(100, VerbRequest().reaching(49).limit)
        assertEquals(450, VerbRequest().reaching(399).limit)
        assertEquals("Nothing is unloaded", 450, VerbRequest().reaching(399).reaching(3).limit)
    }

    private fun form(person: Person, vararg answers: String, category: VerbCategory = VerbCategory.PRETERITE) =
        MatchedForm(FormSlot("x", category, person), answers.toList())

    private fun match(lemma: String, vararg forms: MatchedForm) = VerbMatch(Verb(lemma, lemma, "x"), forms.toList())

    @Test
    fun wholeFormHidesLongerOnes() {
        val fui = form(Person.FIRST_SINGULAR, "fui")
        val ir = match("ir", fui, form(Person.SECOND_SINGULAR, "fuiste"), form(Person.FIRST_PLURAL, "fuimos"))
        assertEquals(FoundForms(listOf(fui), 2, VerbCategory.PRETERITE), foundForms(ir, " FUI "))
        assertEquals("Only a beginning", FoundForms(listOf(fui), 2, VerbCategory.PRETERITE), foundForms(ir, "fu"))
    }

    @Test
    fun formsThatDifferOnlyByAnAccentAreBothShown() {
        val now = form(Person.FIRST_SINGULAR, "hablo", category = VerbCategory.PRESENT)
        val then = form(Person.THIRD_SINGULAR, "habló")
        assertEquals(FoundForms(listOf(now, then), 0), foundForms(match("hablar", now, then), "hablo"))
    }

    @Test
    fun formsStayHiddenWhileTheInfinitiveExplainsTheResult() {
        val sali = form(Person.FIRST_SINGULAR, "salí")
        val salir = match("salir", sali, form(Person.THIRD_SINGULAR, "salió"))
        assertEquals(FoundForms(emptyList(), 0), foundForms(salir, "sal"))
        assertEquals("A whole form is shown anyway", FoundForms(listOf(sali), 1, VerbCategory.PRETERITE), foundForms(salir, "sali"))
        assertEquals(FoundForms(emptyList(), 0), foundForms(match("salir"), "wychodzić"))
    }

    @Test
    fun middleOfAFormIsShownOnlyWhenNothingElseExplainsTheResult() {
        val puedo = form(Person.FIRST_SINGULAR, "puedo", category = VerbCategory.PRESENT)
        assertEquals(FoundForms(listOf(puedo), 0, VerbCategory.PRESENT), foundForms(match("poder", puedo), "ued"))
        val como = form(Person.FIRST_SINGULAR, "como", category = VerbCategory.PRESENT)
        assertEquals(FoundForms(emptyList(), 0), foundForms(match("comer", como), "om"))
    }

    @Test
    fun formOpensOnlyWhenThereIsNoDoubtWhichOne() {
        val now = form(Person.FIRST_SINGULAR, "hablo", category = VerbCategory.PRESENT)
        val then = form(Person.THIRD_SINGULAR, "habló")
        with(foundForms(match("hablar", now), "hablo")) {
            assertEquals(VerbCategory.PRESENT, tense)
            assertEquals(now, form)
        }
        with(foundForms(match("hablar", now, then), "hablo")) {
            assertNull("Two tenses", tense)
            assertNull(form)
        }
        val first = form(Person.FIRST_SINGULAR, "hable", category = VerbCategory.SUBJUNCTIVE_PRESENT)
        val third = form(Person.THIRD_SINGULAR, "hable", category = VerbCategory.SUBJUNCTIVE_PRESENT)
        with(foundForms(match("hablar", first, third), "hable")) {
            assertEquals(VerbCategory.SUBJUNCTIVE_PRESENT, tense)
            assertNull("Two persons", form)
        }
    }

    @Test
    fun onlyTheMatchingVariantIsShown() {
        val both = form(Person.FIRST_SINGULAR, "fuera", "fuese", category = VerbCategory.SUBJUNCTIVE_IMPERFECT)
        assertEquals(listOf(both.copy(answers = listOf("fuese"))), foundForms(match("ser", both), "fuese").shown)
    }
}
