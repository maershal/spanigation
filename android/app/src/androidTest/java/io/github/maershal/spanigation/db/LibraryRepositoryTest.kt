package io.github.maershal.spanigation.db

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.domain.content.BuildBlock
import io.github.maershal.spanigation.domain.content.Level
import io.github.maershal.spanigation.domain.content.PackReferences
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Regularity
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.BookRow
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.Page
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryRepositoryTest {
    @get:Rule
    val db = TestDatabase()

    @Test
    fun verbsAreFoundWithoutAccentsAndLoadedInPages() = runBlocking {
        db.import(MIXED_PACK)
        assertEquals(listOf("ir", "levantarse", "oir", "ser"), db.repository.verbs().map { it.id })
        assertEquals(listOf("oír"), db.repository.verbs("OI").map { it.lemma })
        assertEquals(listOf("levantarse", "oir"), db.repository.verbs(page = Page(limit = 2, offset = 1)).map { it.id })
        assertEquals(emptyList<Any>(), db.repository.verbs("%"))
    }

    @Test
    fun oneAnswerFindsFormsOfEveryVerb() = runBlocking {
        db.import(MIXED_PACK)
        assertEquals(listOf("ir" to "fui", "ser" to "fui"), db.repository.formsByAnswer("fui").map { it.lemma to it.answer })
        assertEquals(listOf("os levantáis"), db.repository.formsByAnswer("os levantais").map { it.answer })
    }

    @Test
    fun orderOfAnswersBlocksAndExamplesIsKept() = runBlocking {
        db.import(MIXED_PACK)
        val ser = checkNotNull(db.repository.verbEntry("ser"))
        assertEquals(listOf("ser.pret.1sg", "ser.subj.impf.1sg"), ser.forms.map { it.id })
        assertEquals(listOf("fuera", "fuese"), ser.forms.last().answers)

        val builds = db.repository.builds("ser.subj.impf.1sg").associateBy { it.answer }
        assertEquals(setOf("fuera", "fuese"), builds.keys)
        assertEquals(
            listOf(BuildBlock.Remove("ser"), BuildBlock.Add("fue"), BuildBlock.Add("ra")),
            builds.getValue("fuera").blocks,
        )
        assertEquals(listOf(BuildBlock.Replace("ser", "fuese")), builds.getValue("fuese").blocks)
        assertEquals(listOf("Iba.", "Era."), db.repository.note(VerbCategory.IMPERFECT)?.examples?.map { it.es })
        assertEquals("Przykład", db.repository.verbEntry("oir")?.notApplicable?.single()?.reasonPl)
    }

    @Test
    fun candidatesFollowFilters() = runBlocking {
        db.import(MIXED_PACK)
        suspend fun ids(filter: FormFilter) = db.repository.formCandidates(filter).map { it.formId }

        assertEquals(6, ids(FormFilter()).size)
        assertEquals(
            listOf("ir.pret.1sg", "ser.pret.1sg"),
            ids(FormFilter(categories = setOf(VerbCategory.PRETERITE), persons = setOf(Person.FIRST_SINGULAR))),
        )
        assertEquals(listOf("levantarse.pres.2pl"), ids(FormFilter(persons = setOf(Person.SECOND_PLURAL))))
        assertEquals(listOf("levantarse.pres.2pl"), ids(FormFilter(regularities = setOf(Regularity.REGULAR))))
        val unknownRegularity = listOf("ir.impf.1sg", "ir.pret.1sg", "oir.nf.ger.none")
        assertEquals(unknownRegularity, ids(FormFilter(regularities = setOf(null))))
        assertEquals(unknownRegularity, ids(FormFilter(pronominal = setOf(null))))
        assertEquals(listOf("levantarse.pres.2pl"), ids(FormFilter(pronominal = setOf(true))))
        assertEquals(listOf("ser.pret.1sg", "ser.subj.impf.1sg"), ids(FormFilter(maxRank = 10)))
        assertEquals(
            listOf("levantarse.pres.2pl", "oir.nf.ger.none", "ser.pret.1sg", "ser.subj.impf.1sg"),
            ids(FormFilter(maxRank = 10, includeUnranked = true)),
        )
    }

    @Test
    fun pronounsNarrowCandidates() = runBlocking {
        db.import(MIXED_PACK)
        suspend fun ids(filter: FormFilter) = db.repository.formCandidates(filter).map { it.formId }
        assertEquals(listOf("levantarse.pres.2pl"), ids(FormFilter(pronouns = setOf("vosotros", "usted"))))
        assertEquals(
            listOf("levantarse.pres.2pl", "oir.nf.ger.none"),
            ids(FormFilter(persons = setOf(Person.SECOND_PLURAL, Person.NONE), pronouns = setOf("vosotros"))),
        )
    }

    @Test
    fun exerciseCandidatesFollowTheTargetForm() = runBlocking {
        db.import(TestDatabase.sample("madryt-demo.json"))
        suspend fun ids(filter: FormFilter = FormFilter(), levels: Set<Level> = emptySet(), topics: Set<String> = emptySet()) =
            db.repository.exerciseCandidates(filter, levels, topics).map { it.exerciseId.removePrefix("madryt-demo-01.") }

        assertEquals(10, ids().size)
        assertEquals(listOf("01", "02", "03", "04"), ids(levels = setOf(Level.A1)))
        assertEquals(listOf("06", "07"), ids(topics = setOf("transport")))
        assertEquals(listOf("06"), ids(FormFilter(categories = setOf(VerbCategory.IMPERFECT)), topics = setOf("transport")))
        // A sentence for the third person plural does not say whether it is about ustedes.
        val plural = FormFilter(persons = setOf(Person.THIRD_PLURAL))
        assertEquals(listOf("02"), ids(plural))
        assertEquals(emptyList<String>(), ids(plural.copy(pronouns = setOf("ustedes"))))

        db.execute("UPDATE verbs SET active = 0 WHERE id = 'ir'")
        db.execute("UPDATE exercises SET active = 0 WHERE id = 'madryt-demo-01.01'")
        assertEquals(listOf("02", "03", "04", "05", "08", "09", "10"), ids())
    }

    @Test
    fun withdrawnContentIsHiddenButKept() = runBlocking {
        db.import(MIXED_PACK)
        db.execute("UPDATE verbs SET active = 0 WHERE id = 'ir'")
        db.execute("UPDATE forms SET active = 0 WHERE id = 'ser.pret.1sg'")

        assertNull(db.repository.verbEntry("ir"))
        assertEquals(emptyList<Any>(), db.repository.formsByAnswer("fui"))
        assertEquals(
            listOf("levantarse.pres.2pl", "oir.nf.ger.none", "ser.subj.impf.1sg"),
            db.repository.formCandidates().map { it.formId },
        )
        assertEquals(6, db.long("SELECT COUNT(*) FROM forms"))
    }

    @Test
    fun bookPagesComeFromStoredContent() = runBlocking {
        db.loadStarterDeck()
        db.reopen()
        val pages = db.repository.verbs().map { db.repository.bookPage(it.id, VerbCategory.PRETERITE) }
        val builds = pages.flatMap { page ->
            page.rows.flatMap { (it as BookRow.Form).answers }.map { answer ->
                val build = checkNotNull(answer.build)
                assertEquals(page.verb.lemma to answer.answer, build.input to build.output)
                build.formId
            }
        }
        assertEquals(72, builds.toSet().size)
        assertTrue(pages.all { it.note?.examples?.size == 4 })

        db.execute("UPDATE verbs SET active = 0 WHERE id = 'hacer'")
        val withdrawn = db.repository.bookPage("hacer", VerbCategory.PRETERITE)
        assertTrue(withdrawn.rows.size == 6 && withdrawn.rows.all { it is BookRow.NoData })
    }

    @Test
    fun packsMayReferToStoredContent() = runBlocking {
        db.import(TestDatabase.sample("madryt-demo.json"))
        val missing = PackReferences(setOf("tener", "xyz"), setOf("tener.pres.2pl"))
        val known = db.repository.knownContent(missing)
        assertEquals(setOf("tener"), known.verbs.keys)
        assertEquals(listOf("tenéis"), known.forms.getValue("tener.pres.2pl").answers)

        db.import(TestDatabase.sample("walencja-01.json"))
        val summary = db.repository.summary.first()
        assertEquals(listOf(6, 8, 18), summary.run { listOf(verbs, forms, exercises) })
    }
}
