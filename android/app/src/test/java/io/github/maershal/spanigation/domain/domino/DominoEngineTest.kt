package io.github.maershal.spanigation.domain.domino

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Verb
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.content.answerKey
import io.github.maershal.spanigation.domain.library.VerbEntry
import java.util.Random
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DominoEngineTest {
    private val persons = Person.entries - Person.NONE

    private fun entry(id: String, vararg tenses: Pair<VerbCategory, List<String>>) = VerbEntry(
        Verb(id, id, "znaczenie"),
        tenses.flatMap { (tense, answers) ->
            persons.zip(answers) { person, answer -> FormSlot(id, tense, person).let { VerbForm(it.formId, it, listOf(answer)) } }
        },
        emptyList(),
    )

    private val verbs = listOf(
        entry(
            "despedirse",
            VerbCategory.PRESENT to listOf("me despido", "te despides", "se despide", "nos despedimos", "os despedís", "se despiden"),
            VerbCategory.PRETERITE to
                listOf("me despedí", "te despediste", "se despidió", "nos despedimos", "os despedisteis", "se despidieron"),
        ),
        entry("volver", VerbCategory.PRESENT to listOf("vuelvo", "vuelves", "vuelve", "volvemos", "volvéis", "vuelven")),
        entry("decir", VerbCategory.PRESENT to listOf("digo", "dices", "dice", "decimos", "decís", "dicen")),
        entry("vivir", VerbCategory.IMPERFECT to listOf("vivía", "vivías", "vivía", "vivíamos", "vivíais", "vivían")),
    ).associateBy { it.verb.id }

    private fun fixed(text: String, vararg choices: String, prefix: String = "", suffix: String = "", first: Boolean = false) =
        DominoToken.Fixed(text, choices.toList(), prefix, suffix, first)

    private fun verb(id: String, tense: VerbCategory = VerbCategory.PRESENT, strips: Boolean = false, first: Boolean = false) =
        DominoToken.Verb(id, tense, strips, "", "", first)

    private fun mine(number: PossessedNumber, suffix: String = "") = DominoToken.Possessive(PossessedGender.M, number, "", suffix, false)

    private fun pair(from: Person, to: Person, fromLabel: String = from.pronouns.first(), toLabel: String = to.pronouns.first()) =
        DominoPair(from, fromLabel, to, toLabel, "Przed.", "Po.", "Bo tak.")

    private val friends = DominoTemplate(
        "friends",
        listOf(
            DominoToken.Reflexive("", "", true), verb("despedirse", strips = true), fixed("de"), mine(PossessedNumber.PL),
            fixed("amigos"), fixed("y"), verb("volver"), fixed("a"), mine(PossessedNumber.SG), fixed("hotel", suffix = "."),
        ),
        listOf(pair(Person.FIRST_SINGULAR, Person.SECOND_PLURAL)),
    )

    private val name = DominoTemplate(
        "name",
        listOf(
            fixed("me", "me", "te", "se", prefix = "¿", first = true), verb("decir"), mine(PossessedNumber.SG), fixed("nombre", suffix = "?"),
        ),
        listOf(pair(Person.SECOND_SINGULAR, Person.THIRD_SINGULAR, toLabel = "usted")),
    )

    private fun build(template: DominoTemplate, pair: DominoPair = template.pairs.first(), seed: Long = 1) =
        buildDominoTask(template, pair, verbs, Random(seed))

    private val task = checkNotNull(build(friends))
    private val right = mapOf(0 to "os", 1 to "despedís", 3 to "vuestros", 6 to "volvéis", 8 to "vuestro")

    @Test
    fun pronounsFollowTheSubjectAndTheThingOwned() {
        assertEquals(listOf("me", "te", "se", "nos", "os", "se"), persons.map(::reflexivePronoun))
        fun row(gender: PossessedGender, number: PossessedNumber) = persons.map { possessivePronoun(it, gender, number) }
        assertEquals(listOf("mi", "tu", "su", "nuestro", "vuestro", "su"), row(PossessedGender.M, PossessedNumber.SG))
        assertEquals(listOf("mi", "tu", "su", "nuestra", "vuestra", "su"), row(PossessedGender.F, PossessedNumber.SG))
        assertEquals(listOf("mis", "tus", "sus", "nuestros", "vuestros", "sus"), row(PossessedGender.M, PossessedNumber.PL))
        assertEquals(listOf("mis", "tus", "sus", "nuestras", "vuestras", "sus"), row(PossessedGender.F, PossessedNumber.PL))
    }

    @Test
    fun wholeSentenceChangesItsSubject() {
        assertEquals("Me despido de mis amigos y vuelvo a mi hotel.", task.tiles.joinToString(" ") { it.shown(it.from) })
        assertEquals("Os despedís de vuestros amigos y volvéis a vuestro hotel.", task.targetEs)
        assertEquals(right.keys, task.tiles.indices.filter { task.tiles[it].mustChange }.toSet())
    }

    @Test
    fun trapStaysAndTheCapitalComesAfterThePunctuation() {
        val question = checkNotNull(build(name))
        val trap = question.tiles.first()
        assertEquals("¿Me", trap.shown(trap.from))
        assertEquals("¿Me dice su nombre?", question.targetEs)
        assertTrue(!trap.mustChange)
        assertEquals(setOf("me", "te", "se"), trap.options.toSet())
    }

    @Test
    fun everyTileOffersThreeWordsWithTheOldAndTheNewOne() {
        val past = DominoTemplate(
            "past", listOf(verb("vivir", VerbCategory.IMPERFECT, first = true), fixed("con"), mine(PossessedNumber.PL), fixed("primos")),
            listOf(pair(Person.FIRST_SINGULAR, Person.THIRD_SINGULAR)),
        )
        for (seed in 0L..50) {
            val pairs = persons.flatMap { from -> (persons - from).map { pair(from, it) } }
            val tasks = pairs.flatMap { pair -> listOf(friends, name, past).mapNotNull { build(it, pair, seed) } }
            assertTrue(tasks.isNotEmpty())
            for (tile in tasks.flatMap { it.tiles }.filter { it.token !is DominoToken.Fixed || it.options.isNotEmpty() }) {
                assertEquals("$tile", 3, tile.options.map(::answerKey).distinct().size)
                assertEquals(3, tile.options.size)
                assertTrue(tile.from in tile.options && tile.to in tile.options)
                assertTrue("$tile", tile.options.none { " " in it })
            }
        }
        val same = checkNotNull(build(past)).tiles.first()
        assertEquals("vivía", same.from)
        assertTrue("The same form for two persons", !same.mustChange)
    }

    @Test
    fun sameSeedGivesTheSameOptions() {
        assertEquals(build(friends, seed = 5), build(friends, seed = 5))
        assertNotEquals(
            "The old word has no fixed place", 1,
            (0L..20).map { seed -> checkNotNull(build(friends, seed = seed)).tiles[1].run { options.indexOf(from) } }.distinct().size,
        )
    }

    @Test
    fun checkNamesOnlyThePlaces() {
        assertEquals(DominoCheck.AllCorrect, task.check(right))
        assertEquals(DominoCheck.NeedsWork(listOf(8), emptyList()), task.check(right - 8))
        assertEquals(DominoCheck.NeedsWork(emptyList(), listOf(6)), task.check(right + (6 to "vuelven")))
        assertEquals(DominoCheck.NeedsWork(right.keys.toList(), emptyList()), task.check(emptyMap()))
        val question = checkNotNull(build(name))
        val changed = mapOf(1 to "dice", 2 to "su")
        assertEquals(DominoCheck.AllCorrect, question.check(changed))
        assertEquals("A touched trap", DominoCheck.NeedsWork(emptyList(), listOf(0)), question.check(changed + (0 to "se")))
    }

    @Test
    fun typedFormsAreGradedWithoutThePronoun() {
        assertEquals(DominoCheck.AllCorrect, task.check(right + (1 to " DESPEDÍS ")))
        assertEquals(DominoCheck.NeedsWork(emptyList(), listOf(1), listOf(1)), task.check(right + (1 to "despedis")))
        // *Despedí* lacks no accent: it is a form of its own, which only the forms without the pronoun can tell.
        val toTheyDid = DominoTemplate(
            "i-did", listOf(DominoToken.Reflexive("", "", true), verb("despedirse", VerbCategory.PRETERITE, strips = true)),
            listOf(pair(Person.THIRD_PLURAL, Person.FIRST_PLURAL)),
        )
        val past = checkNotNull(build(toTheyDid))
        assertEquals(DominoCheck.AllCorrect, past.check(mapOf(0 to "nos", 1 to "despedimos")))
        assertEquals(DominoCheck.NeedsWork(emptyList(), listOf(1)), past.check(mapOf(0 to "nos", 1 to "despedí")))
        assertEquals("The pronoun has its own tile", DominoCheck.NeedsWork(emptyList(), listOf(1)), task.check(right + (1 to "os despedís")))
    }

    @Test
    fun hintPointsAtOneTileAndPrefersANewOne() {
        assertEquals(0, task.hint(emptyMap()))
        assertEquals(1, task.hint(emptyMap(), marked = setOf(0)))
        assertEquals(8, task.hint(right - 8, marked = setOf(8)))
        assertEquals(6, task.hint(right + (6 to "vuelven")))
        assertNull(task.hint(right))
    }

    @Test
    fun sentenceWithoutAVerbOrAFormIsLeftOut() {
        assertNull(buildDominoTask(friends, friends.pairs[0], verbs - "volver", Random(1)))
        val withoutYou = verbs.getValue("volver").run { copy(forms = forms.filter { it.slot.person != Person.SECOND_PLURAL }) }
        assertNull(buildDominoTask(friends, friends.pairs[0], verbs + ("volver" to withoutYou), Random(1)))
        val otherTense = DominoTemplate("x", listOf(verb("volver", VerbCategory.FUTURE, first = true)), friends.pairs)
        assertNull(build(otherTense))
        val noPronoun = DominoTemplate("y", listOf(verb("volver", strips = true, first = true)), friends.pairs)
        assertNull("Nothing to strip", build(noPronoun))
        val nothingChanges = DominoTemplate("z", listOf(verb("vivir", VerbCategory.IMPERFECT, first = true)), listOf(pair(Person.FIRST_SINGULAR, Person.THIRD_SINGULAR)))
        assertNull(build(nothingChanges))

        runBlocking {
            val planned = planDominoRound(listOf(friends, name), 3) { id -> verbs[id].takeIf { id != "volver" } }
            assertEquals(listOf("name"), planned.map { it.templateId })
            assertEquals(emptyList<DominoTask>(), planDominoRound(listOf(friends, name), 3) { null })
        }
    }

    @Test
    fun roundHasDifferentSentencesAndTheSameSeedRepeatsIt() = runBlocking {
        val many = List(8) { friends.copy(id = "s$it") }
        val asked = mutableListOf<String>()
        val planned = planDominoRound(many, 9) { asked += it; verbs[it] }
        assertEquals(DOMINO_ROUND_SIZE, planned.map { it.templateId }.distinct().size)
        assertEquals("Each verb is read once", asked.distinct(), asked)
        assertEquals(planned, planDominoRound(many, 9) { verbs[it] })
    }

    @Test
    fun withoutPrioritySentencesComeInTheOrderFromBefore() = runBlocking {
        val many = List(8) { friends.copy(id = "s$it") }
        for (seed in 0L..20) {
            val planned = planDominoRound(many, seed) { verbs[it] }
            assertEquals(many.shuffled(Random(seed)).take(DOMINO_ROUND_SIZE).map { it.id }, planned.map { it.templateId })
            assertEquals(planned, planDominoRound(many, seed, priorityTemplates = emptySet(), preferUsted = false) { verbs[it] })
        }
    }

    @Test
    fun prioritySentencesComeFirstAndTheRestFillsTheRoundUp() = runBlocking {
        val many = List(8) { friends.copy(id = "s$it") }
        val fillers = mutableSetOf<String>()
        for (seed in 0L..50) {
            val ids = planDominoRound(many, seed, priorityTemplates = setOf("s3", "s6")) { verbs[it] }.map { it.templateId }
            assertEquals(DOMINO_ROUND_SIZE, ids.distinct().size)
            assertEquals(setOf("s3", "s6"), ids.take(2).toSet())
            fillers += ids.drop(2)
        }
        assertEquals(many.map { it.id }.toSet() - setOf("s3", "s6"), fillers)
    }

    @Test
    fun prioritySentenceWithoutItsVerbGivesWayToOthers() = runBlocking {
        val planned = planDominoRound(listOf(friends, name), 3, priorityTemplates = setOf("friends")) { id -> verbs[id].takeIf { id != "volver" } }
        assertEquals(listOf("name"), planned.map { it.templateId })
    }

    @Test
    fun ustedIsPreferredOnlyWhereThereIsOne() = runBlocking {
        val plural = pair(Person.SECOND_SINGULAR, Person.SECOND_PLURAL)
        val asked = name.copy(pairs = listOf(plural, pair(Person.SECOND_PLURAL, Person.SECOND_SINGULAR)) + name.pairs)
        suspend fun labels(template: DominoTemplate, prefers: Boolean) = (0L..30).map { seed ->
            planDominoRound(listOf(template), seed, preferUsted = prefers) { verbs[it] }.single().pair.toLabel
        }.toSet()
        assertEquals(setOf("usted"), labels(asked, prefers = true))
        assertTrue(labels(asked, prefers = false).size > 1)
        assertEquals(setOf("vosotros"), labels(friends, prefers = true))
    }

    @Test
    fun roundGoesThroughEverySentence() {
        val start = DominoRound(listOf(task, checkNotNull(build(name))))
        assertSame("A word without other forms", start, start.put(2, "a"))
        val changed = start.put(1, "despedís").put(0, "os")
        assertEquals(2, changed.changes.size)
        assertEquals("The old word takes the change back", mapOf(1 to "despedís"), changed.put(0, "Me").changes)

        val (checked, _) = changed.check()
        assertEquals(setOf(3, 6, 8), checked.marked)
        assertNull(checked.outcome)
        assertEquals("A touched tile is no longer marked", setOf(6, 8), checked.put(3, "vuestros").marked)
        assertSame(checked, checked.next())

        val (solved, check) = right.entries.fold(checked) { round, (tile, word) -> round.put(tile, word) }.check()
        assertEquals(DominoCheck.AllCorrect, check)
        assertEquals(DominoOutcome.SOLVED, solved.outcome)
        assertSame(solved, solved.put(0, "te"))

        val second = solved.next()
        assertEquals(1, second.position)
        assertEquals(emptyMap<Int, String>(), second.changes)
        val shown = second.showAll()
        assertEquals(mapOf(1 to "dice", 2 to "su"), shown.changes)
        assertEquals(listOf(DominoOutcome.SOLVED, DominoOutcome.SHOWN), shown.outcomes)
        assertSame(shown, shown.next())
    }

    @Test
    fun brokenTemplatesAreRefused() {
        assertThrows(IllegalArgumentException::class.java) { fixed("me", "me", "te") }
        assertThrows(IllegalArgumentException::class.java) { fixed("me", "te", "se", "os") }
        assertThrows(IllegalArgumentException::class.java) { fixed("me", "me", "Me", "os") }
        assertThrows(IllegalArgumentException::class.java) { pair(Person.FIRST_SINGULAR, Person.THIRD_SINGULAR, toLabel = "ellos") }
        assertThrows(IllegalArgumentException::class.java) { friends.copy(tokens = friends.tokens.drop(1)) }
    }
}
