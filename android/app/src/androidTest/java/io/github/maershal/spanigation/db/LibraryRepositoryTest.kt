package io.github.maershal.spanigation.db

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.data.content.JsonContentPackReader
import io.github.maershal.spanigation.domain.content.BuildBlock
import io.github.maershal.spanigation.domain.content.IssueCode
import io.github.maershal.spanigation.domain.content.Level
import io.github.maershal.spanigation.domain.content.PackReferences
import io.github.maershal.spanigation.domain.content.PackResult
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Regularity
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.AffectedExercise
import io.github.maershal.spanigation.domain.library.BookRow
import io.github.maershal.spanigation.domain.library.Conflict
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.PackComparer
import io.github.maershal.spanigation.domain.library.PackComparison
import io.github.maershal.spanigation.domain.library.Page
import io.github.maershal.spanigation.domain.library.RecordCounts
import io.github.maershal.spanigation.domain.library.RecordStatus
import io.github.maershal.spanigation.domain.library.RecordType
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

    // Comparing a pack with the library

    private suspend fun compare(text: String): PackResult<PackComparison> {
        val parsed = TestDatabase.accepted(JsonContentPackReader().read(text))
        return PackComparer.compare(parsed, db.repository.excerptFor(parsed))
    }

    /** Fails if comparing has written anything, also after the file has been opened again. */
    private suspend fun compared(text: String): PackComparison {
        val before = db.dump()
        val result = TestDatabase.accepted(compare(text))
        assertTrue("Comparing must not change the library", before == db.dump())
        db.reopen()
        assertTrue("Comparing must not change the file", before == db.dump())
        assertEquals("The same after a restart", result, TestDatabase.accepted(compare(text)))
        return result
    }

    @Test
    fun madridIsComparedWithTheStarterDeck() = runBlocking {
        db.loadStarterDeck()
        val result = compared(TestDatabase.sample("madryt-demo.json"))
        assertEquals(RecordCounts(added = 3, identical = 3), result.counts(RecordType.VERB))
        assertEquals(RecordCounts(added = 7, identical = 1), result.counts(RecordType.FORM))
        assertEquals(RecordCounts(added = 10), result.counts(RecordType.EXERCISE))
        assertEquals(1L, result.baseBatchId)
        assertEquals(Regularity.IRREGULAR, result.verbs.single { it.key == "hacer" }.after.regularity)
        assertEquals("hacer.pret.2pl", result.forms.single { it.status == RecordStatus.IDENTICAL }.key)
    }

    @Test
    fun valenciaIsComparedOnlyOnceMadridIsStored() = runBlocking {
        val valencia = TestDatabase.sample("walencja-01.json")
        val empty = db.dump()
        val refused = compare(valencia) as PackResult.Rejected
        assertEquals(setOf(IssueCode.MISSING_REFERENCE), refused.issues.map { it.code }.toSet())
        assertTrue(empty == db.dump())

        db.import(TestDatabase.sample("madryt-demo.json"))
        val result = compared(valencia)
        assertEquals(RecordCounts(added = 8), result.counts(RecordType.EXERCISE))
        assertTrue(result.exercises.all { it.after.sentences.isNotEmpty() && it.after.sentences.none { "___" in it } })
        db.import(valencia)
        assertEquals(RecordCounts(identical = 8), compared(valencia).counts(RecordType.EXERCISE))
    }

    @Test
    fun everyKindOfStoredRecordIsRecognised() = runBlocking {
        db.import(MIXED_PACK)
        val same = compared(MIXED_PACK)
        for (type in RecordType.entries) assertEquals(type.name, same.records(type).size, same.counts(type).identical)

        // Fewer answers, one build and nothing else in the pack: the rest has to come from the library.
        val changed = compared(
            pack("""{"id": "ser.subj.impf.1sg", "verbId": "ser", "category": "subj.impf", "person": "1sg", "answers": ["fuese"]},
                {"id": "ir.impf.1sg", "verbId": "ir", "category": "ind.impf", "person": "1sg", "answers": ["iba yo"]},
                {"id": "oir.imp.aff.1pl", "verbId": "oir", "category": "imp.aff", "person": "1pl", "answers": ["oigamos"]}"""),
        ).forms.associateBy { it.key }
        val ser = changed.getValue("ser.subj.impf.1sg")
        assertEquals(listOf(Conflict.AnswersChanged(listOf("fuera", "fuese"), listOf("fuese"))), ser.conflicts)
        assertEquals(listOf("fuera"), ser.affected.builds.map { it.answer })
        assertEquals(
            listOf(
                AffectedExercise(
                    "mixed-01.01", listOf("Ayer fui a Toledo.", "Ayer iba a Toledo."),
                    listOf("Ayer fui a Toledo.", "Ayer iba yo a Toledo."),
                ),
            ),
            changed.getValue("ir.impf.1sg").affected.exercises,
        )
        assertEquals("Przykład", (changed.getValue("oir.imp.aff.1pl").conflicts.single() as Conflict.FormMeetsException).exception.reasonPl)

        val exception = compared(
            pack(notApplicable = """{"verbId": "ir", "category": "ind.pret", "person": "1sg", "reasonPl": "Test"}"""),
        ).notApplicable.single()
        assertEquals("ir.pret.1sg", (exception.conflicts.single() as Conflict.ExceptionMeetsForm).form.id)
        assertEquals(listOf("Ayer iba a Toledo."), exception.affected.exercises.single().after)

        val renamed = compared(pack(verbs = """{"id": "ser", "lemma": "serse", "pl": "być"}""")).verbs.single()
        assertEquals(listOf("fuera", "fuese"), renamed.affected.builds.map { it.answer }.sorted())

        val copy = compared(
            pack(exercises = """{"id": "test-01.01", "level": "A2", "topic": "podróż", "formIds": ["ir.pret.1sg"],
                "es": "Ayer ___ a Toledo.", "pl": "Test", "whyPl": "Test"}"""),
        ).exercises.single()
        assertEquals(listOf(Conflict.PossibleCopy(listOf("mixed-01.01"))), copy.conflicts)
    }

    @Test
    fun withdrawnRecordsAreFoundByTheComparison() = runBlocking {
        db.import(MIXED_PACK)
        db.execute("UPDATE exercises SET active = 0")
        db.execute("UPDATE not_applicable SET active = 0")
        db.execute("UPDATE forms SET active = 0 WHERE id = 'ser.pret.1sg'")
        val result = compared(MIXED_PACK)
        val restored = RecordType.entries.flatMap { result.records(it) }.filter { it.restores }
        assertEquals(setOf("mixed-01.01", "oir.imp.aff.1pl", "ser.pret.1sg"), restored.map { it.key }.toSet())
        assertTrue(restored.all { it.status == RecordStatus.CHANGED && it.before == it.after })
    }

    /** More records than SQLite in Android 8 can bind in one query. */
    @Test
    fun largePackIsComparedInChunks() = runBlocking {
        val ids = (1..1000).map { "v$it" }
        val large = pack(
            verbs = ids.joinToString { """{"id": "$it", "lemma": "$it", "pl": "test"}""" },
            forms = ids.joinToString { """{"id": "$it.pret.1sg", "verbId": "$it", "category": "ind.pret", "person": "1sg", "answers": ["$it"]}""" },
        )
        db.import(large)
        val result = compared(large)
        assertEquals(RecordCounts(identical = 1000), result.counts(RecordType.VERB))
        assertEquals(RecordCounts(identical = 1000), result.counts(RecordType.FORM))
        val changed = compared(large.replace("\"]}", " x\"]}"))
        assertEquals(RecordCounts(conflicting = 1000), changed.counts(RecordType.FORM))
    }

    private fun pack(forms: String = "", verbs: String = "", exercises: String = "", notApplicable: String = "") = """
        {"schemaVersion": 1, "packId": "test-01", "titlePl": "Test", "locale": "es-ES", "source": "test",
         "verbs": [$verbs], "forms": [$forms], "exercises": [$exercises], "notApplicable": [$notApplicable]}
    """.trimIndent()
}
