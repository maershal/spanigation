package io.github.maershal.spanigation.db

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.data.content.JsonContentPackReader
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.data.library.RoomChangeHistory
import io.github.maershal.spanigation.data.library.RoomLibraryRepository
import io.github.maershal.spanigation.data.library.RoomPackImport
import io.github.maershal.spanigation.domain.content.BuildBlock
import io.github.maershal.spanigation.domain.content.ExampleRegister
import io.github.maershal.spanigation.domain.content.Exercise
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.IssueCode
import io.github.maershal.spanigation.domain.content.Level
import io.github.maershal.spanigation.domain.content.PackReferences
import io.github.maershal.spanigation.domain.content.PackResult
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Regularity
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.exercises.CROSSWORD_TENSES
import io.github.maershal.spanigation.domain.exercises.SUDOKU_PERSONS
import io.github.maershal.spanigation.domain.library.AffectedExercise
import io.github.maershal.spanigation.domain.library.ApprovalResult
import io.github.maershal.spanigation.domain.library.BookRow
import io.github.maershal.spanigation.domain.library.ChangeKind
import io.github.maershal.spanigation.domain.library.Conflict
import io.github.maershal.spanigation.domain.library.ExerciseChoices
import io.github.maershal.spanigation.domain.library.ExplainedAnswer
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.HintPermission
import io.github.maershal.spanigation.domain.library.INFINITIVE_ENDINGS
import io.github.maershal.spanigation.domain.library.LibraryExercise
import io.github.maershal.spanigation.domain.library.PackComparer
import io.github.maershal.spanigation.domain.library.PackComparison
import io.github.maershal.spanigation.domain.library.Page
import io.github.maershal.spanigation.domain.library.PoolSize
import io.github.maershal.spanigation.domain.library.PracticeExclusions
import io.github.maershal.spanigation.domain.library.PracticeTarget
import io.github.maershal.spanigation.domain.library.RecordCounts
import io.github.maershal.spanigation.domain.library.RecordStatus
import io.github.maershal.spanigation.domain.library.RecordType
import io.github.maershal.spanigation.domain.library.SwitchedOff
import io.github.maershal.spanigation.domain.library.VerbFilter
import io.github.maershal.spanigation.domain.library.VerbName
import io.github.maershal.spanigation.domain.library.VerbPractice
import io.github.maershal.spanigation.domain.library.VerbSearchPage
import io.github.maershal.spanigation.domain.library.infinitiveEnding
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryRepositoryTest {
    @get:Rule
    val db = TestDatabase()

    private suspend fun search(query: String = "", page: Page = Page()): VerbSearchPage =
        db.repository.search(query, page).first()

    private suspend fun found(query: String = "", page: Page = Page()): List<String> =
        search(query, page).matches.map { it.verb.id }

    /** Matching answers as `form ID: answers`. */
    private suspend fun foundForms(query: String): List<String> = search(query).matches.flatMap { it.forms }
        .map { "${it.slot.formId}: ${it.answers.joinToString()}" }

    @Test
    fun examplesAreActiveSentencesAboutFormsOfTheVerb() = runBlocking {
        db.loadStarterDeck()
        fun sentence(id: String, es: String, vararg forms: String) =
            """{"id": "$id", "level": "A2", "topic": "t", "formIds": [${forms.joinToString { "\"$it\"" }}],
                "es": "$es", "pl": "pl $id", "whyPl": "why $id"}"""
        db.import(
            """{"schemaVersion": 1, "packId": "s-01", "titlePl": "Zdania", "locale": "es-ES", "source": "test",
                "verbs": [], "forms": [], "exercises": [
                ${sentence("s.1", "Ayer ellos ___ tarde.", "salir.pret.3pl")},
                ${sentence("s.2", "___ de casa y cerré la puerta.", "salir.pret.1sg")},
                ${sentence("s.3", "¿Dónde ___ ella?", "vivir.pret.3sg")},
                ${sentence("s.4", "Anoche ___ tarde.", "salir.pret.2sg")}]}""",
        )
        suspend fun texts() = db.repository.examples("salir").map { it.es }
        val all = listOf("Salí de casa y cerré la puerta.", "Anoche saliste tarde.", "Ayer ellos salieron tarde.")
        assertEquals("In the order of persons", all, texts())
        val first = db.repository.examples("salir").first()
        assertEquals(listOf("s.2", "salir.pret.1sg", "pl s.2", "why s.2"), first.run { listOf(id, slot.formId, pl, whyPl) })
        db.execute("UPDATE exercises SET active = 0 WHERE id = 's.4'")
        db.execute("UPDATE forms SET active = 0 WHERE id = 'salir.pret.3pl'")
        assertEquals("Withdrawn sentences and forms are left out", all.take(1), texts())
        assertEquals(emptyList<String>(), db.repository.examples("comer").map { it.id })
    }

    @Test
    fun examplesStandNextToSentencesOfQuizzesButNeverTwice() = runBlocking {
        db.loadStarterDeck()
        db.import(EXAMPLES_PACK)
        db.import(
            """{"schemaVersion": 1, "packId": "s-01", "titlePl": "Zdania", "locale": "es-ES", "source": "test",
                "verbs": [], "forms": [], "exercises": [
                {"id": "a.1", "level": "A2", "topic": "t", "formIds": ["conseguir.pret.1sg"],
                 "es": "___ dos entradas.", "pl": "Test", "whyPl": "Test"},
                {"id": "a.2", "level": "A2", "topic": "t", "formIds": ["conseguir.pret.1sg"],
                 "es": "Ayer ___ trabajo.", "pl": "Test", "whyPl": "Test"}]}""",
        )
        assertEquals(listOf("ex-01.1", "ex-01.2", "a.2"), db.repository.examples("conseguir").map { it.id })
        val salir = db.repository.examples("salir").single()
        assertEquals(ExampleRegister.COLLOQUIAL to "Skończona czynność.", salir.register to salir.whyPl)
        assertEquals("salí", salir.es.substring(checkNotNull(salir.marked)))
        assertEquals("Quizzes keep their sentences", 2, db.repository.examplesForForm("conseguir.pret.1sg").size)

        db.execute("UPDATE verb_examples SET active = 0 WHERE id = 'ex-01.2'")
        assertEquals(listOf("ex-01.1"), db.repository.examplesForForm("conseguir.pret.1sg").map { it.id })
        db.execute("UPDATE forms SET active = 0 WHERE id = 'salir.pret.1sg'")
        assertEquals(emptyList<Any>(), db.repository.examples("salir") + db.repository.examplesForForm("salir.pret.1sg"))
    }

    @Test
    fun exerciseKeepsTheOrderOfItsForms() = runBlocking {
        db.import(MIXED_PACK)
        val expected = Exercise(
            id = "mixed-01.01", level = Level.A2, topic = "podróż", formIds = listOf("ir.pret.1sg", "ir.impf.1sg"),
            sentenceEs = "Ayer ___ a Toledo.", pl = "Wczoraj pojechałem do Toledo.", whyPl = "Jednorazowa podróż.",
        )
        assertEquals(LibraryExercise(expected, revision = 1), db.repository.exercise("mixed-01.01"))
        assertNull(db.repository.exercise("mixed-01.99"))
        db.execute("UPDATE exercises SET active = 0")
        assertNull("Withdrawn", db.repository.exercise("mixed-01.01"))
        assertEquals("Still readable for a finished question", expected, db.repository.exercisesById(listOf("mixed-01.01")).values.single().exercise)
    }

    @Test
    fun choicesComeFromSentencesThatCanBeAsked() = runBlocking {
        assertEquals(ExerciseChoices(emptyList(), emptyList(), 0, false, false), db.repository.exerciseChoices())
        db.import(TestDatabase.sample("madryt-demo.json"))
        val all = db.repository.exerciseChoices()
        assertEquals(listOf(Level.A1, Level.A2), all.levels)
        assertEquals(10, all.sentences)
        assertEquals(setOf("hotel", "poranek", "muzeum", "zwiedzanie", "transport", "wieczór", "restauracja"), all.topics.toSet())
        assertFalse(all.canHideCategory || all.canHidePerson)
        db.execute("UPDATE exercises SET active = 0 WHERE level = 'A1'")
        db.execute("UPDATE forms SET active = 0 WHERE id = 'salir.impf.2pl'")
        val rest = db.repository.exerciseChoices()
        assertEquals(listOf(Level.A2), rest.levels)
        assertEquals(setOf("zwiedzanie", "transport", "restauracja"), rest.topics.toSet())
    }

    @Test
    fun hintPermissionBelongsToOneRevision() = runBlocking {
        db.import(MIXED_PACK)
        val id = "mixed-01.01"
        assertEquals("Nothing is hidden unless allowed", HintPermission(), db.repository.hintPermission(id, 1))
        db.repository.setHintPermission(id, 1, HintPermission(canHideCategory = true))
        assertEquals(HintPermission(canHideCategory = true), db.repository.hintPermission(id, 1))
        assertTrue(db.repository.exerciseChoices().canHideCategory)
        db.repository.setHintPermission(id, 1, HintPermission(canHidePerson = true))
        assertEquals("Replaced", HintPermission(canHidePerson = true), db.repository.hintPermission(id, 1))
        db.execute("UPDATE exercises SET revision = 2")
        assertEquals(HintPermission(), db.repository.hintPermission(id, 2))
        assertFalse("The sentence has changed since", db.repository.exerciseChoices().canHidePerson)
    }

    @Test
    fun infinitiveFormAndMeaningLeadToTheSameVerb() = runBlocking {
        db.loadStarterDeck()
        for (query in listOf("salir", "salió", "salio", "SALIÓ", "wychodzić", "wychodzic")) {
            assertEquals(query, listOf("salir"), found(query))
        }
        assertEquals(listOf("salir.pret.3sg: salió"), foundForms("salio"))
        assertEquals("A meaning matches no form", emptyList<String>(), foundForms("wychodzić"))
        assertEquals("The second meaning, then the middle of uczyć się", listOf("vivir", "aprender"), found("żyć"))
        assertEquals(listOf("vivir", "aprender"), found("zyc"))
    }

    @Test
    fun oneAnswerFindsEveryVerbAndShowsMatchingFormsOnly() = runBlocking {
        db.import(MIXED_PACK)
        assertEquals(listOf("ir", "ser"), found("fui"))
        assertEquals(listOf("ir.pret.1sg: fui", "ser.pret.1sg: fui"), foundForms("fui"))
        assertEquals(listOf("ir.pret.1sg: fui", "ser.pret.1sg: fui", "ser.subj.impf.1sg: fuera, fuese"), foundForms("fu"))
        assertEquals(listOf("ser.subj.impf.1sg: fuese"), foundForms("fues"))
        assertEquals(listOf("levantarse.pres.2pl: os levantáis"), foundForms("os levantais"))
        assertEquals("Polish ł", listOf("oir"), found("slysz"))
    }

    @Test
    fun formsOfOtherVerbsAreFoundByTheirExactAnswer() = runBlocking {
        db.import(MIXED_PACK)
        suspend fun ids(key: String, verb: String, limit: Int = 5) =
            db.repository.formsByAnswerKey(key, verb, limit).map { it.slot.formId }
        assertEquals("The more frequent verb first", listOf("ser.pret.1sg", "ir.pret.1sg"), ids("fui", "oir"))
        assertEquals(listOf("ser.pret.1sg"), ids("fui", "oir", limit = 1))
        assertEquals(listOf("ir.pret.1sg"), ids("fui", "ser"))
        assertEquals("Accents matter", emptyList<String>(), ids("os levantais", "ser"))
        db.execute("UPDATE forms SET active = 0 WHERE id = 'ir.pret.1sg'")
        assertEquals(emptyList<String>(), ids("fui", "ser"))
    }

    @Test
    fun wholeFormsComeFirstAndTheMiddleOfAFormLast() = runBlocking {
        db.import(
            pack(
                verbs = """{"id": "comer", "lemma": "comer", "pl": "jeść"}, {"id": "abrir", "lemma": "abrir", "pl": "x"},
                    {"id": "zz", "lemma": "zz", "pl": "x"}, {"id": "ama", "lemma": "ama", "pl": "x"}""",
                forms = """
                    {"id": "comer.pres.1sg", "verbId": "comer", "category": "ind.pres", "person": "1sg", "answers": ["como"]},
                    {"id": "comer.pres.3sg", "verbId": "comer", "category": "ind.pres", "person": "3sg", "answers": ["come"]},
                    {"id": "abrir.pres.1sg", "verbId": "abrir", "category": "ind.pres", "person": "1sg", "answers": ["xcomo"]},
                    {"id": "zz.pres.1sg", "verbId": "zz", "category": "ind.pres", "person": "1sg", "answers": ["como"]},
                    {"id": "ama.pres.1sg", "verbId": "ama", "category": "ind.pres", "person": "1sg", "answers": ["comox"]}""",
            ),
        )
        assertEquals(listOf("comer", "zz", "ama", "abrir"), found("como"))
        assertEquals(listOf("abrir.pres.1sg: xcomo"), foundForms("xcom"))
        assertEquals("Forms that begin with it are enough", listOf("comer.pres.1sg: como"), search("como").matches.first().forms.map { "${it.slot.formId}: ${it.answers.single()}" })
        assertEquals("Signs of LIKE are ordinary", emptyList<String>(), found("%o") + found("c_mo") + found("%%"))
        assertEquals("One letter is not looked for inside", emptyList<String>(), found("m"))
    }

    @Test
    fun blankQueryListsEveryVerbWithoutForms() = runBlocking {
        db.import(MIXED_PACK)
        for (query in listOf("", "  ")) {
            val all = search(query)
            assertEquals(listOf("ir", "levantarse", "oir", "ser"), all.matches.map { it.verb.id })
            assertEquals(4, all.total)
            assertTrue(all.matches.all { it.forms.isEmpty() })
        }
    }

    @Test
    fun nothingFoundIsAnEmptyPage() = runBlocking {
        assertEquals("Empty library", VerbSearchPage(0, emptyList()), search())
        db.import(MIXED_PACK)
        for (query in listOf("xyz", "%", "_", "'")) {
            assertEquals(query, VerbSearchPage(0, emptyList(), hasRanks = true), search(query))
        }
    }

    /** *sal* finds *salir* by its infinitive, by two forms and by its meaning, which must not use up the page. */
    @Test
    fun verbsAreMergedBeforeThePageIsCut() = runBlocking {
        db.import(
            pack(
                verbs = """{"id": "salir", "lemma": "salir", "pl": "salutować, salwować"},
                    {"id": "saltar", "lemma": "saltar", "pl": "skakać"}, {"id": "zz", "lemma": "zz", "pl": "salto"}""",
                forms = """
                    {"id": "salir.pret.1sg", "verbId": "salir", "category": "ind.pret", "person": "1sg", "answers": ["salí"]},
                    {"id": "salir.pret.3sg", "verbId": "salir", "category": "ind.pret", "person": "3sg", "answers": ["salió"]}""",
            ),
        )
        val pages = (0..3).map { search("sal", Page(limit = 1, offset = it)) }
        assertEquals(listOf("salir", "saltar", "zz", null), pages.map { it.matches.singleOrNull()?.verb?.id })
        assertTrue("The same total on every page", pages.all { it.total == 3 })
        assertEquals(listOf("salí", "salió"), pages.first().matches.single().forms.flatMap { it.answers })
        assertEquals(listOf("saltar", "zz"), found("sal", Page(limit = 2, offset = 1)))
    }

    /** The same open search all the time, the way a screen would keep it. */
    @Test
    fun openSearchFollowsImportUndoAndWithdrawal() = runBlocking {
        db.loadStarterDeck()
        val pages = Channel<List<String>>(Channel.UNLIMITED)
        val open = launch(Dispatchers.Default) {
            db.repository.search("wracać").collect { page -> pages.send(page.matches.map { it.verb.id }) }
        }
        suspend fun next() = withTimeout(10_000) { pages.receive() }
        assertEquals(emptyList<String>(), next())

        val imports = RoomPackImport(db.database, db.repository, JsonContentPackReader(), TestDatabase.clock)
        val checked = TestDatabase.accepted(imports.check(TestDatabase.sample("madryt-demo.json")))
        assertEquals(ApprovalResult.Approved(20, 0), imports.approve(imports.save(checked).id, checked, emptyMap()))
        assertEquals(listOf("volver"), next())

        val history = RoomChangeHistory(db.database, TestDatabase.clock)
        history.undo(checkNotNull(history.preview(history.undoable.first().first().batchId)))
        assertEquals(emptyList<String>(), next())

        db.execute("UPDATE verbs SET active = 1 WHERE id = 'volver'")
        db.database.invalidationTracker.refreshAsync()
        assertEquals(listOf("volver"), next())
        open.cancelAndJoin()
    }

    /** Synthetic data: it checks how much is read, not how fast. */
    @Test
    fun numberOfReadsDoesNotGrowWithTheLibrary() = runBlocking {
        db.import(MIXED_PACK)
        val small = readsOf("fu") to readsOf("")
        val ids = (1..2000).map { "v${it.toString().padStart(4, '0')}" }
        db.import(
            pack(
                verbs = ids.joinToString { """{"id": "$it", "lemma": "$it", "pl": "test, próba $it"}""" },
                forms = ids.joinToString { """{"id": "$it.pret.1sg", "verbId": "$it", "category": "ind.pret", "person": "1sg", "answers": ["fu$it"]}""" },
            ),
        )
        assertEquals(2004, search().total)
        assertEquals(ids.subList(1000, 1050), found("proba", Page(limit = 50, offset = 1000)))
        assertEquals("ir, ser and 2000 synthetic verbs", 2002, search("fu").total)
        assertEquals("One query for keys, one for verbs, one for forms", 3 to 2, small)
        assertEquals(small, readsOf("fu") to readsOf(""))
    }

    /** Number of queries that read the content during one search. */
    private suspend fun readsOf(query: String): Int {
        val reads = AtomicInteger()
        val watched = Room.databaseBuilder(db.context, SpanigationDatabase::class.java, TestDatabase.FILE_NAME)
            .setQueryCallback(
                { sql, _ -> if (Regex("""\b(FROM|JOIN) (verbs|forms|answers)\b""").containsMatchIn(sql)) reads.incrementAndGet() },
                { it.run() },
            )
            .build()
        try {
            RoomLibraryRepository(watched).search(query).first()
        } finally {
            watched.close()
        }
        return reads.get()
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
        assertEquals(listOf("ir.impf.1sg", "ir.pret.1sg"), ids(FormFilter(verbId = "ir")))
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
    fun poolIsCountedLikeItsCandidates() = runBlocking {
        db.import(MIXED_PACK)
        val filters = listOf(
            FormFilter(),
            FormFilter(categories = setOf(VerbCategory.PRETERITE, VerbCategory.GERUND)),
            FormFilter(persons = setOf(Person.FIRST_SINGULAR)),
            FormFilter(persons = setOf(Person.SECOND_PLURAL, Person.NONE), pronouns = setOf("vosotros")),
            FormFilter(pronouns = setOf("usted")),
            FormFilter(regularities = setOf(null, Regularity.REGULAR)),
            FormFilter(pronominal = setOf(false)),
            FormFilter(pronominal = setOf(null)),
            FormFilter(pronominal = FormFilter.NON_PRONOMINAL_OR_UNKNOWN),
            FormFilter(maxRank = 10),
            FormFilter(maxRank = 10, includeUnranked = true),
            FormFilter(endings = setOf("ir")),
            FormFilter(endings = setOf("ar", "er"), regularities = setOf(Regularity.REGULAR)),
            FormFilter(favoritesOnly = true),
            FormFilter(withAdvanced = true),
            FormFilter(verbId = "ser"),
            FormFilter(verbIds = setOf("ser", "oir", "gone")),
            FormFilter(verbIds = setOf("ser", "oir"), favoritesOnly = true),
            FormFilter(changeKinds = ChangeKind.entries.toSet()),
        )
        db.repository.setFavorite("oir", true)
        suspend fun assertSame() {
            for (filter in filters) {
                assertEquals("$filter", PoolSize.of(db.repository.formCandidates(filter)), db.repository.countFormPool(filter))
            }
        }
        assertSame()
        assertEquals(PoolSize(6, 4), db.repository.countFormPool())
        assertEquals("ser, ir, oír, but not levantarse", PoolSize(5, 3), db.repository.countFormPool(filters[8]))
        db.repository.setInPractice(PracticeTarget.FORM, "ser.pret.1sg", false)
        db.repository.setInPractice(PracticeTarget.VERB, "ir", false)
        assertSame()
        assertEquals(PoolSize(3, 3), db.repository.countFormPool())
        assertEquals(PoolSize(6, 4), db.repository.countFormPool(ignoresExclusions = true))
        val withPronouns = FormFilter(persons = setOf(Person.FIRST_SINGULAR), pronouns = setOf("yo"))
        assertEquals(PoolSize(1, 1), db.repository.countFormPool(withPronouns))
        assertEquals(PoolSize(4, 2), db.repository.countFormPool(withPronouns, ignoresExclusions = true))
        db.execute("UPDATE verbs SET active = 0 WHERE id = 'oir'")
        assertSame()
    }

    @Test
    fun severalVerbsNarrowBothKindsOfQuestions() = runBlocking {
        db.import(MIXED_PACK)
        val chosen = FormFilter(verbIds = setOf("oir", "ser", "gone"))
        assertEquals(
            listOf("oir.nf.ger.none", "ser.pret.1sg", "ser.subj.impf.1sg"), db.repository.formCandidates(chosen).map { it.formId },
        )
        assertEquals(PoolSize(3, 2), db.repository.countFormPool(chosen))
        assertEquals(emptyList<Any>(), db.repository.exerciseCandidates(chosen))
        assertEquals(listOf("mixed-01.01"), db.repository.exerciseCandidates(FormFilter(verbIds = setOf("ir"))).map { it.exerciseId })
        // More than SQLite takes in one query.
        val many = FormFilter(verbIds = List(1_200) { "none-$it" }.toSet() + "oir")
        assertEquals(PoolSize(1, 1), db.repository.countFormPool(many))
        assertEquals(0, db.repository.exerciseCandidates(many).size)
        assertEquals(PoolSize(0, 0), db.repository.countFormPool(FormFilter(verbIds = setOf("gone"))))
    }

    @Test
    fun namesOfVerbsAreInOrderAndWithoutWithdrawnOnes() = runBlocking {
        db.import(MIXED_PACK)
        db.execute("UPDATE verbs SET active = 0 WHERE id = 'ir'")
        assertEquals(
            listOf(
                VerbName("levantarse", "levantarse", "levantarse", "wstawać"), VerbName("oir", "oír", "oir", "słyszeć"),
                VerbName("ser", "ser", "ser", "być"),
            ),
            db.repository.verbNames(),
        )
    }

    /** *Estoy*, *ven* and *leyó* change only one part or none, which must not make them look regular. */
    @Test
    fun kindsOfChangesFollowExplanations() = runBlocking {
        db.wholeLibraryLoader().load()
        val repository = db.repository
        suspend fun ids(vararg kinds: ChangeKind) =
            repository.formCandidates(FormFilter(changeKinds = kinds.toSet(), withAdvanced = true)).mapTo(mutableSetOf()) { it.formId }
        val irregular = ids(ChangeKind.IRREGULAR)
        assertTrue(irregular.containsAll(listOf("estar.pres.1sg", "venir.imp.aff.2sg", "tener.pret.1sg")))
        assertTrue("leer.pret.3sg" in ids(ChangeKind.SPELLING))
        assertTrue("hablar.pres.1sg" in ids(ChangeKind.REGULAR))
        assertFalse("hablar.pres.1sg" in irregular)

        // One of two answers is enough, so the same form may have two kinds.
        val each = ChangeKind.entries.map { ids(it) }
        val all = ids(*ChangeKind.entries.toTypedArray())
        assertEquals(all, each.flatten().toSet())
        val unexplained = repository.formCandidates(FormFilter(withAdvanced = true)).map { it.formId } - all
        assertEquals(94, unexplained.size)
        assertEquals(setOf("dar", "estar", "haber", "ir", "irse", "poder", "ser"), unexplained.map { it.substringBefore('.') }.toSet())
        assertEquals(all.size, repository.countFormPool(FormFilter(changeKinds = ChangeKind.entries.toSet(), withAdvanced = true)).cards)
    }

    @Test
    fun withdrawnExplanationsGiveNoKind() = runBlocking {
        db.import(MIXED_PACK)
        val kinds = FormFilter(changeKinds = ChangeKind.entries.toSet())
        assertEquals(listOf("ser.subj.impf.1sg"), db.repository.formCandidates(kinds).map { it.formId })
        db.execute("UPDATE builds SET active = 0")
        assertEquals(emptyList<Any>(), db.repository.formCandidates(kinds))
        assertEquals("Without the choice they do not matter", 6, db.repository.formCandidates().size)
    }

    /** The same repository all the time, because it remembers kinds that it has worked out. */
    @Test
    fun kindsAreWorkedOutAgainAfterAnImport() = runBlocking {
        db.import(MIXED_PACK)
        val repository = db.repository
        val kinds = FormFilter(changeKinds = ChangeKind.entries.toSet())
        assertEquals(1, repository.countFormPool(kinds).cards)
        db.import(
            """{"schemaVersion": 1, "packId": "later", "titlePl": "Później", "locale": "es-ES", "source": "test",
               "verbs": [{"id": "dar", "lemma": "dar", "pl": "dawać"}], "exercises": [],
               "forms": [{"id": "dar.subj.impf.1sg", "verbId": "dar", "category": "subj.impf", "person": "1sg", "answers": ["diera"]}],
               "builds": [{"formId": "dar.subj.impf.1sg", "answer": "diera", "rulePl": "Reguła",
                 "blocks": [{"op": "keep", "text": "d"}, {"op": "remove", "text": "ar"}, {"op": "add", "text": "iera"}]}]}""",
        )
        assertEquals(2, repository.countFormPool(kinds).cards)
    }

    /** The numbers given by the owner for the first 400 verbs, and those of the whole library. */
    @Test
    fun advancedTensesAreAskedForOnlyOnPurpose() = runBlocking {
        db.import(MIXED_PACK)
        db.import(
            """{"schemaVersion": 1, "packId": "advanced", "titlePl": "Rzadsze", "locale": "es-ES", "source": "test",
               "verbs": [], "exercises": [],
               "forms": [{"id": "ser.futperf.1sg", "verbId": "ser", "category": "ind.futperf", "person": "1sg", "answers": ["habré sido"]}]}""",
        )
        suspend fun asked(filter: FormFilter): Boolean {
            val ids = db.repository.formCandidates(filter).map { it.formId }
            assertEquals("$filter", ids.size, db.repository.countFormPool(filter).cards)
            return "ser.futperf.1sg" in ids
        }
        assertFalse(asked(FormFilter()))
        assertTrue(asked(FormFilter(withAdvanced = true)))
        assertTrue(asked(FormFilter(categories = setOf(VerbCategory.FUTURE_PERFECT))))
        assertFalse(asked(FormFilter(categories = setOf(VerbCategory.PRETERITE), withAdvanced = true)))
    }

    @Test
    fun kindsOfVerbsAreCountedInTheRealLibrary() = runBlocking {
        db.wholeLibraryLoader().load()
        suspend fun verbs(filter: FormFilter) = db.repository.countFormPool(filter).verbs
        suspend fun counts() = listOf(
            verbs(FormFilter()),
            verbs(FormFilter(pronominal = FormFilter.NON_PRONOMINAL_OR_UNKNOWN)),
            verbs(FormFilter(pronominal = setOf(true))),
        ) + INFINITIVE_ENDINGS.map { verbs(FormFilter(endings = setOf(it))) }
        assertEquals(listOf(550, 495, 55, 358, 96, 96), counts())
        assertFalse(db.repository.practiceChoices().hasUnknownRegularity)

        val endings = db.repository.search(page = Page(limit = 1000)).first().matches.groupBy({ infinitiveEnding(it.verb.lemma) }, { it.verb.id })
        for (ending in INFINITIVE_ENDINGS) {
            val found = db.repository.formCandidates(FormFilter(endings = setOf(ending))).map { it.slot.verbId }.toSet()
            assertEquals("SQL agrees with the domain about -$ending", endings.getValue(ending).toSet(), found)
        }

        db.execute("UPDATE verbs SET active = 0 WHERE batchId IN (SELECT id FROM import_batches WHERE packId = 'czasowniki-401-430')")
        assertEquals(listOf(520, 465, 55, 339, 88, 93), counts())
    }

    @Test
    fun verbIsSwitchedOnTogetherWithItsForms() = runBlocking {
        db.loadStarterDeck()
        val repository = db.repository
        repository.setInPractice(PracticeTarget.VERB, "hacer", false)
        for (form in listOf("hacer.pret.1sg", "hacer.pret.2sg", "salir.pret.1sg")) repository.setInPractice(PracticeTarget.FORM, form, false)
        repository.setInPractice(PracticeTarget.VERB, "tener", false)
        repository.includeWholeVerb("hacer")
        assertEquals("Only this verb", PracticeExclusions(setOf("tener"), setOf("salir.pret.1sg")), repository.practiceExclusions())
        repository.clearExclusions()
        assertEquals(PracticeExclusions(), repository.practiceExclusions())
        assertEquals(72, repository.formCandidates().size)
    }

    @Test
    fun filtersOfTheListFollowTheSwitches() = runBlocking {
        db.loadStarterDeck()
        val repository = db.repository
        suspend fun page(filter: VerbFilter) = repository.search(filter = filter).first()
        suspend fun ids(filter: VerbFilter) = page(filter).matches.map { it.verb.id }
        assertEquals(12, ids(VerbFilter.IN_PRACTICE).size)
        assertEquals(emptyList<String>(), ids(VerbFilter.SWITCHED_OFF))

        repository.setInPractice(PracticeTarget.VERB, "hacer", false)
        for (person in listOf("1sg", "2sg", "3sg", "1pl", "2pl", "3pl")) {
            repository.setInPractice(PracticeTarget.FORM, "salir.pret.$person", false)
        }
        repository.setInPractice(PracticeTarget.FORM, "tener.pret.1sg", false)
        assertEquals(listOf("hacer", "salir"), ids(VerbFilter.SWITCHED_OFF))
        assertEquals(10, ids(VerbFilter.IN_PRACTICE).size)
        assertEquals("Nothing leaves the list", 12, ids(VerbFilter.ALL).size)
        val all = page(VerbFilter.ALL)
        assertEquals(SwitchedOff(verbs = 1, forms = 7), all.switchedOff)
        val practice = all.matches.associate { it.verb.id to it.practice }
        assertEquals(VerbPractice(isOn = false, formsOn = 6, forms = 6), practice["hacer"])
        assertEquals(VerbPractice(isOn = true, formsOn = 5, forms = 6), practice["tener"])
        assertEquals("Found by a form that is off", listOf("hacer"), found("hiciste"))
    }

    @Test
    fun favouritesOutliveTheirVerbAndAreNoContent() = runBlocking {
        db.loadStarterDeck()
        val content = db.dump() - "favorites"
        repeat(2) { db.repository.setFavorite("hacer", true) }
        db.repository.setFavorite("salir", true)
        db.reopen()
        val repository = db.repository
        assertEquals(setOf("hacer", "salir"), repository.favorites())
        assertEquals("Only the stars were written", content, db.dump() - "favorites")
        val favorites = FormFilter(favoritesOnly = true)
        assertEquals(PoolSize(12, 2), repository.countFormPool(favorites))
        assertEquals(2, repository.practiceChoices().favorites)

        db.execute("UPDATE verbs SET active = 0 WHERE id = 'hacer'")
        assertEquals("Kept for its return", setOf("hacer", "salir"), repository.favorites())
        assertEquals(1, repository.practiceChoices().favorites)
        assertEquals(PoolSize(6, 1), repository.countFormPool(favorites))
        assertEquals(listOf("salir"), repository.search(filter = VerbFilter.FAVORITES).first().matches.map { it.verb.id })
        db.execute("UPDATE verbs SET active = 1 WHERE id = 'hacer'")
        assertEquals(PoolSize(12, 2), repository.countFormPool(favorites))

        repeat(2) { repository.setFavorite("hacer", false) }
        assertEquals(setOf("salir"), repository.favorites())
    }

    @Test
    fun switchesOfPracticeAreChangesOfTheLibrary() = runBlocking {
        db.loadStarterDeck()
        val changes = Channel<Unit>(Channel.UNLIMITED)
        val open = launch(Dispatchers.Default) { db.repository.changes.collect { changes.send(it) } }
        suspend fun next() = withTimeout(10_000) { changes.receive() }
        next()
        db.repository.setInPractice(PracticeTarget.FORM, "hacer.pret.2sg", false)
        next()
        db.repository.setInPractice(PracticeTarget.FORM, "hacer.pret.2sg", true)
        next()
        db.repository.setFavorite("hacer", true)
        next()
        open.cancelAndJoin()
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
    fun verbAndFormsAreSwitchedOffInPracticeIndependently() = runBlocking {
        db.loadStarterDeck()
        val repository = db.repository
        suspend fun hacer() = repository.formCandidates().map { it.formId }.filter { it.startsWith("hacer.") }
        val content = db.dump() - EXCLUSIONS
        val entry = repository.verbEntry("hacer")
        val all = hacer()
        assertEquals(6, all.size)

        // Every command may be repeated without changing the result.
        repeat(2) { repository.setInPractice(PracticeTarget.FORM, "hacer.pret.2sg", false) }
        assertEquals(all - "hacer.pret.2sg", hacer())
        repeat(2) { repository.setInPractice(PracticeTarget.VERB, "hacer", false) }
        assertEquals(2, db.long("SELECT COUNT(*) FROM practice_exclusions"))
        db.reopen()
        assertEquals(PracticeExclusions(setOf("hacer"), setOf("hacer.pret.2sg")), db.repository.practiceExclusions())
        assertEquals(66, db.repository.formCandidates().size)
        assertEquals("Still in the dictionary", listOf("hacer"), found("hiciste"))
        assertEquals(entry, db.repository.verbEntry("hacer"))

        repeat(2) { db.repository.setInPractice(PracticeTarget.VERB, "hacer", true) }
        assertEquals("Its own switch still holds", 5, db.repository.formCandidates().count { it.slot.verbId == "hacer" })
        repeat(2) { db.repository.setInPractice(PracticeTarget.FORM, "hacer.pret.2sg", true) }
        assertEquals(72, db.repository.formCandidates().size)
        assertEquals("Only the switches were written", content, db.dump() - EXCLUSIONS)
        assertEquals(0, db.long("SELECT COUNT(*) FROM practice_exclusions"))
    }

    @Test
    fun onlyTheTargetFormDecidesAboutASentence() = runBlocking {
        db.import(MIXED_PACK)
        val repository = db.repository
        suspend fun sentences() = repository.exerciseCandidates().map { it.exerciseId }

        repository.setInPractice(PracticeTarget.FORM, "ir.impf.1sg", false)
        assertEquals("Only another accepted form", listOf("mixed-01.01"), sentences())
        repository.setInPractice(PracticeTarget.FORM, "ir.pret.1sg", false)
        assertEquals(emptyList<String>(), sentences())
        repository.setInPractice(PracticeTarget.FORM, "ir.pret.1sg", true)
        repository.setInPractice(PracticeTarget.VERB, "ir", false)
        assertEquals(emptyList<String>(), sentences())
        repository.setInPractice(PracticeTarget.VERB, "ir", true)
        assertEquals(listOf("mixed-01.01"), sentences())
    }

    @Test
    fun importCorrectionAndUndoKeepTheSwitches() = runBlocking {
        db.loadStarterDeck()
        val repository = db.repository
        val imports = RoomPackImport(db.database, repository, JsonContentPackReader(), TestDatabase.clock)
        val history = RoomChangeHistory(db.database, TestDatabase.clock)
        suspend fun approve(text: String) {
            val checked = TestDatabase.accepted(imports.check(text))
            assertTrue(imports.approve(imports.save(checked).id, checked, emptyMap()) is ApprovalResult.Approved)
        }
        suspend fun undoLatest() = history.undo(checkNotNull(history.preview(history.undoable.first().first().batchId)))
        val off = PracticeExclusions(setOf("hacer", "volver"), setOf("tener.pres.2pl"))
        repository.setInPractice(PracticeTarget.VERB, "hacer", false)
        approve(TestDatabase.sample("madryt-demo.json"))
        repository.setInPractice(PracticeTarget.VERB, "volver", false)
        repository.setInPractice(PracticeTarget.FORM, "tener.pres.2pl", false)
        suspend fun assertStillOff() {
            assertEquals(off, repository.practiceExclusions())
            val candidates = repository.formCandidates().map { it.slot } + repository.exerciseCandidates().map { it.target }
            assertTrue(candidates.isNotEmpty() && candidates.all(off::allows))
        }
        assertStillOff()

        approve(
            pack(
                verbs = """{"id": "volver", "lemma": "volver", "pl": "wracać, powracać"}""",
                forms = """{"id": "hacer.pres.1sg", "verbId": "hacer", "category": "ind.pres", "person": "1sg", "answers": ["hago"]}""",
            ),
        )
        assertEquals("A new form of a verb that is off", listOf("hacer"), found("hago"))
        assertStillOff()
        undoLatest()
        assertStillOff()
        undoLatest()
        assertNull("Withdrawn", repository.verbEntry("volver"))
        assertStillOff()
        approve(TestDatabase.sample("madryt-demo.json"))
        assertStillOff()
    }

    @Test
    fun withdrawnContentIsHiddenButKept() = runBlocking {
        db.import(MIXED_PACK)
        db.execute("UPDATE verbs SET active = 0 WHERE id = 'ir'")
        db.execute("UPDATE forms SET active = 0 WHERE id = 'ser.pret.1sg'")

        assertNull(db.repository.verbEntry("ir"))
        assertEquals("Neither the infinitive nor the meaning", listOf("oir"), found("ir") + found("iść"))
        assertEquals("Only the form is withdrawn", listOf("ser"), found("być"))
        assertEquals(emptyList<String>(), found("fui"))
        assertEquals(
            listOf("levantarse.pres.2pl", "oir.nf.ger.none", "ser.subj.impf.1sg"),
            db.repository.formCandidates().map { it.formId },
        )
        assertEquals(6, db.long("SELECT COUNT(*) FROM forms"))

        db.execute("UPDATE verbs SET active = 1 WHERE id = 'ir'")
        db.execute("UPDATE forms SET active = 1 WHERE id = 'ser.pret.1sg'")
        assertEquals(listOf("ir", "ser"), found("fui"))
    }

    @Test
    fun bookPagesComeFromStoredContent() = runBlocking {
        db.loadStarterDeck()
        db.reopen()
        val pages = found().map { checkNotNull(db.repository.bookPage(it, VerbCategory.PRETERITE)) }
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
        val withdrawn = checkNotNull(db.repository.bookPage("hacer", VerbCategory.PRETERITE))
        assertTrue(withdrawn.rows.size == 6 && withdrawn.rows.all { it is BookRow.NoData })
        assertNull("A verb that was never there", db.repository.bookPage("nikt", VerbCategory.PRETERITE))
    }

    @Test
    fun similarFormsComeFromTheWholeLibraryByFrequency() = runBlocking {
        db.import(TestDatabase.sample("czasowniki-25-presente.json"))
        db.import(TestDatabase.sample("czasowniki-36-105-presente.json"))
        suspend fun yo(verbId: String): ExplainedAnswer {
            val page = checkNotNull(db.repository.bookPage(verbId, VerbCategory.PRESENT))
            return (page.rows.first() as BookRow.Form).answers.single()
        }
        val tengo = yo("tener")
        assertEquals(ChangeKind.STEM, tengo.change?.kind)
        assertEquals("Verbs with a place in the ranking come first", SIMILAR_TO_TENGO, tengo.similar)
        assertEquals("Regular forms are not compared", emptyList<String>(), yo("hablar").similar)

        db.execute("UPDATE verbs SET active = 0 WHERE id = 'mantener'")
        assertEquals(SIMILAR_TO_TENGO - "mantengo", yo("tener").similar)
    }

    @Test
    fun sudokuTakesOnlyTensesWithEveryPerson() = runBlocking {
        fun forms(verb: String, words: String) = SUDOKU_PERSONS.zip(words.split(' ')) { person, answers ->
            val id = FormSlot(verb, VerbCategory.PRESENT, person).formId
            """{"id": "$id", "verbId": "$verb", "category": "${VerbCategory.PRESENT.code}", "person": "${person.code}",
                "answers": [${answers.split('/').joinToString { "\"$it\"" }}]}"""
        }
        fun verb(id: String, rank: Int) = """{"id": "$id", "lemma": "$id", "pl": "$id", "rank": $rank}"""
        val all = forms("hablar", "hablo hablas habla hablamos habláis hablan") + forms("comer", "como comes come comemos/comidos coméis comen") +
            forms("vivir", "vivo vives vive vivimos vivís viven").dropLast(1)
        db.import(pack(verbs = listOf(verb("hablar", 5), verb("comer", 150), verb("vivir", 6)).joinToString(), forms = all.joinToString()))
        suspend fun columns(maxRank: Int? = null) = db.repository.sudokuColumns(setOf(VerbCategory.PRESENT), maxRank)
        assertEquals("The sixth person of vivir is missing", setOf("hablar", "comer"), columns().map { it.verbId }.toSet())
        assertEquals(listOf("hablar"), columns(maxRank = 100).map { it.verbId })
        assertEquals(listOf("comemos", "comidos"), columns().first { it.verbId == "comer" }.forms.getValue(Person.FIRST_PLURAL).answers)
        assertEquals(emptyList<String>(), db.repository.sudokuColumns(setOf(VerbCategory.FUTURE)).map { it.verbId })
        db.execute("UPDATE forms SET active = 0 WHERE id = 'hablar.pres.1sg'")
        assertEquals("Withdrawn forms do not count", listOf("comer"), columns().map { it.verbId })
    }

    @Test
    fun crosswordTakesOneAnswerOfOneWordAndMarksWhatIsSwitchedOff() = runBlocking {
        fun form(verb: String, category: VerbCategory, person: Person, vararg answers: String) =
            """{"id": "${FormSlot(verb, category, person).formId}", "verbId": "$verb", "category": "${category.code}", "person": "${person.code}",
                "answers": [${answers.joinToString { "\"$it\"" }}]}"""
        val forms = listOf(
            form("hablar", VerbCategory.PRESENT, Person.FIRST_SINGULAR, "hablo"),
            form("hablar", VerbCategory.PRESENT, Person.SECOND_SINGULAR, "hablas"),
            form("hablar", VerbCategory.PRESENT, Person.THIRD_SINGULAR, "habla", "hable"),
            form("hablar", VerbCategory.FUTURE, Person.FIRST_PLURAL, "hablaremos"),
            form("hablar", VerbCategory.PERFECT, Person.FIRST_SINGULAR, "he hablado"),
            form("ir", VerbCategory.PRESENT, Person.THIRD_SINGULAR, "va"),
            form("ir", VerbCategory.PRESENT, Person.FIRST_SINGULAR, "voy"),
        ).joinToString()
        db.import(pack(verbs = """{"id": "hablar", "lemma": "hablar", "pl": "mówić", "rank": 5}, {"id": "ir", "lemma": "ir", "pl": "iść"}""", forms = forms))
        suspend fun read() = db.repository.crosswordForms(CROSSWORD_TENSES.toSet()).sortedBy { it.formId }
        assertEquals(listOf("hablo", "hablas", "voy"), read().map { it.word })
        assertEquals(listOf(5, 5, null), read().map { it.rank })
        assertEquals("mówić", read().first().pl)
        assertTrue(read().all { it.isInPractice })
        db.repository.setInPractice(PracticeTarget.VERB, "ir", isIn = false)
        db.repository.setInPractice(PracticeTarget.FORM, "hablar.pres.1sg", isIn = false)
        assertEquals(listOf("hablas"), read().filter { it.isInPractice }.map { it.word })
        db.execute("UPDATE forms SET active = 0 WHERE id = 'hablar.pres.2sg'")
        assertEquals("Withdrawn", listOf("hablo", "voy"), read().map { it.word })
    }

    @Test
    fun formsLikeOneAreOtherVerbsInTheSamePlace() = runBlocking {
        db.import(TestDatabase.sample("czasowniki-25-presente.json"))
        db.import(TestDatabase.sample("czasowniki-36-105-presente.json"))
        val slot = FormSlot("hablar", VerbCategory.PRESENT, Person.FIRST_SINGULAR)
        val forms = db.repository.formsLike(slot, limit = 8)
        assertEquals(8, forms.map { it.slot.verbId }.toSet().size)
        assertFalse(forms.any { it.slot.verbId == "hablar" })
        assertTrue(forms.all { it.slot.category == slot.category && it.slot.person == slot.person })
        assertTrue("The same ending first", forms.all { it.slot.verbId.removeSuffix("se").endsWith("ar") })

        val nearest = forms.first().slot.verbId
        db.execute("UPDATE verbs SET active = 0 WHERE id = '$nearest'")
        assertFalse(db.repository.formsLike(slot, limit = 8).any { it.slot.verbId == nearest })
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
            examples = ids.joinToString {
                """{"id": "e.$it", "verbId": "$it", "formId": "$it.pret.1sg", "answer": "$it", "es": "$it", "pl": "test",
                    "targetStart": 0, "targetEnd": ${it.length}}"""
            },
        )
        db.import(large)
        val result = compared(large)
        assertEquals(RecordCounts(identical = 1000), result.counts(RecordType.VERB))
        assertEquals(RecordCounts(identical = 1000), result.counts(RecordType.FORM))
        assertEquals(RecordCounts(identical = 1000), result.counts(RecordType.EXAMPLE))
        val changed = compared(large.substringBefore(""", "examples"""").replace("\"]}", " x\"]}") + "}")
        assertEquals(RecordCounts(conflicting = 1000), changed.counts(RecordType.FORM))
        assertTrue(changed.forms.all { it.affected.examples.size == 1 })
    }

    private companion object {
        const val EXCLUSIONS = "practice_exclusions"
        val SIMILAR_TO_TENGO = listOf("valgo", "supongo", "mantengo", "me pongo", "salgo")
    }

    private fun pack(forms: String = "", verbs: String = "", exercises: String = "", notApplicable: String = "", examples: String = "") = """
        {"schemaVersion": 1, "packId": "test-01", "titlePl": "Test", "locale": "es-ES", "source": "test",
         "verbs": [$verbs], "forms": [$forms], "exercises": [$exercises], "notApplicable": [$notApplicable], "examples": [$examples]}
    """.trimIndent()
}
