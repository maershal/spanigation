package io.github.maershal.spanigation.practiceset

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.then
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.MemorySettings
import io.github.maershal.spanigation.db.MIXED_PACK
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.PracticeChoices
import io.github.maershal.spanigation.domain.library.PracticeSetDraft
import io.github.maershal.spanigation.ui.SpanishLocale
import io.github.maershal.spanigation.ui.practiceset.PracticeSetScreen
import io.github.maershal.spanigation.ui.practiceset.PracticeSetViewModel
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The real screen, view model and database. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class PracticeSetFlowTest {
    @get:Rule(order = 0)
    val db = TestDatabase()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val settings = MemorySettings()
    private val stored get() = settings.settings.value.practiceSet
    private var closed = 0

    private fun open(set: FormFilter = FormFilter(), isNarrow: Boolean = false, withAdvanced: Boolean = false) {
        runBlocking {
            db.import(MIXED_PACK)
            if (withAdvanced) db.import(ADVANCED_PACK)
        }
        settings.settings.update { it.copy(practiceSet = set) }
        val viewModel = PracticeSetViewModel(db.repository, settings)
        compose.setContent {
            val content = @Composable {
                SpanigationTheme(darkTheme = isNarrow) {
                    val state by viewModel.state.collectAsStateWithLifecycle()
                    PracticeSetScreen(state, viewModel, onBack = { closed++ })
                }
            }
            if (isNarrow) {
                DeviceConfigurationOverride(
                    DeviceConfigurationOverride.ForcedSize(DpSize(320.dp, 640.dp)) then
                        DeviceConfigurationOverride.FontScale(2f),
                ) { content() }
            } else {
                content()
            }
        }
    }

    private fun waitFor(text: String) = compose.waitUntilAtLeastOneExists(hasText(text, substring = true), TIMEOUT)

    private fun row(text: String) = compose.onNode(hasText(text) and hasClickAction()).performScrollTo()

    @Test
    fun choicesComeFromTheLibraryWithoutWithdrawnContent() = runBlocking {
        db.import(MIXED_PACK)
        val tenses = listOf(
            VerbCategory.PRESENT, VerbCategory.PRETERITE, VerbCategory.IMPERFECT,
            VerbCategory.SUBJUNCTIVE_IMPERFECT, VerbCategory.GERUND,
        )
        val all = PracticeChoices(tenses, lastRank = 20, unrankedVerbs = 2, hasUnknownRegularity = true)
        assertEquals(all, db.repository.practiceChoices())
        db.execute("UPDATE verbs SET active = 0 WHERE id IN ('ir', 'oir')")
        val left = listOf(VerbCategory.PRESENT, VerbCategory.PRETERITE, VerbCategory.SUBJUNCTIVE_IMPERFECT)
        assertEquals(PracticeChoices(left, lastRank = 1, unrankedVerbs = 1), db.repository.practiceChoices())
    }

    @Test
    fun theCountFollowsEveryChoiceAndOnlyApplyingStoresIt() {
        open()
        waitFor("W zestawie: 6 kart · 4 czasowniki")
        row("Oznajmujący").assertIsOn().performClick().assertIsOff()
        waitFor("W zestawie: 2 karty · 2 czasowniki")
        row("Presente").assertIsOff().performClick().assertIsOn()
        row("Oznajmujący").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Indeterminate),
        )
        waitFor("W zestawie: 3 karty · 3 czasowniki")
        row("Wszystkie osoby").performClick()
        waitFor("Wybierz co najmniej jeden czas i jedną osobę.")
        compose.onNodeWithText("Zastosuj").assertDoesNotExist()
        row("vosotros/as").performClick()
        waitFor("W zestawie: 1 karta · 1 czasownik")
        assertEquals("Nothing is stored before applying", FormFilter(), stored)

        compose.onNodeWithText("Zastosuj").assertHeightIsAtLeast(48.dp).performClick()
        compose.waitUntil(TIMEOUT) { closed == 1 }
        val tenses = setOf(VerbCategory.PRESENT, VerbCategory.SUBJUNCTIVE_IMPERFECT, VerbCategory.GERUND)
        assertEquals(FormFilter(categories = tenses, persons = setOf(Person.SECOND_PLURAL)), stored)
    }

    /** MIXED_PACK: *ser* is irregular, *levantarse* regular and pronominal, and nothing is known about *ir* and *oír*. */
    @Test
    fun kindsOfVerbsNarrowTheSet() {
        open()
        waitFor("W zestawie: 6 kart · 4 czasowniki")
        row("Bez danych").assertIsOn().performClick().assertIsOff()
        waitFor("W zestawie: 3 karty · 2 czasowniki")
        row("Regularne").performClick()
        waitFor("W zestawie: 2 karty · 1 czasownik")
        row("Nieregularne").performClick()
        waitFor("Wybierz co najmniej jedną grupę w części „Regularność”.")
        compose.onNodeWithText("Zastosuj").assertDoesNotExist()
        row("Wyczyść ograniczenia").performClick()
        waitFor("W zestawie: 6 kart · 4 czasowniki")

        row("Tylko zwrotne (-se)").performClick().assertIsSelected()
        waitFor("W zestawie: 1 karta · 1 czasownik")
        row("Bez zwrotnych").performClick()
        waitFor("W zestawie: 5 kart · 3 czasowniki")
        row("-er").performClick()
        waitFor("W zestawie: 3 karty · 2 czasowniki")
        compose.onNodeWithText("Zastosuj").performClick()
        compose.waitUntil(TIMEOUT) { closed == 1 }
        assertEquals(
            FormFilter(pronominal = FormFilter.NON_PRONOMINAL_OR_UNKNOWN, endings = setOf("ar", "ir")), stored,
        )
    }

    @Test
    fun favouritesAloneCanBePractised() {
        runBlocking { db.repository.setFavorite("oir", true) }
        open()
        waitFor("W zestawie: 6 kart")
        row("Tylko ulubione (1)").assertIsOff().performClick().assertIsOn()
        waitFor("W zestawie: 1 karta · 1 czasownik")
        compose.onNodeWithText("Zastosuj").performClick()
        compose.waitUntil(TIMEOUT) { closed == 1 }
        assertEquals(FormFilter(favoritesOnly = true), stored)
    }

    @Test
    fun pronounsAndVosotrosCanBeLeftOut() {
        open()
        waitFor("W zestawie: 6 kart")
        row("Pomiń vosotros/as").assertIsOff().performClick().assertIsOn()
        row("vosotros/as").assertIsOff()
        row("Pomiń vosotros/as").performClick().assertIsOff()
        compose.onNodeWithText("ustedes").assertDoesNotExist()
        row("Wybierz pojedyncze zaimki").performClick()
        for (pronoun in listOf("ellos", "ellas")) row(pronoun).assertIsOn().performClick().assertIsOff()
        row("ellos / ellas / ustedes").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Indeterminate),
        )
        waitFor("W zestawie: 6 kart")
        compose.onNodeWithText("Zastosuj").performClick()
        compose.waitUntil(TIMEOUT) { closed == 1 }
        assertEquals(PracticeSetDraft.ALL_PERSONS.flatMap { it.pronouns }.toSet() - "ellos" - "ellas", stored.pronouns)
        assertEquals("Forms without a person stay", Person.entries.toSet(), stored.persons)
    }

    @Test
    fun everyTenseHasASentenceWithItsForm() {
        open()
        waitFor("W zestawie: 6 kart")
        val sentence = "Ellos hablan despacio en clase."
        compose.onNode(hasText("Presente") and hasText(sentence) and hasClickAction()).performScrollTo().assertIsOn()
        val text = compose.onNodeWithText(sentence, useUnmergedTree = true).fetchSemanticsNode().config[SemanticsProperties.Text].single()
        val bold = text.spanStyles.single { it.item.fontWeight == FontWeight.Bold }
        assertEquals("hablan", text.substring(bold.start, bold.end))
        assertEquals(SpanishLocale, text.spanStyles.single { it.item.localeList != null }.item.localeList)
        compose.onNodeWithText("Pokaż czasy zaawansowane").assertDoesNotExist()
    }

    @Test
    fun advancedTensesJoinTheSetOnlyWhenChosen() {
        open(withAdvanced = true)
        waitFor("W zestawie: 6 kart · 4 czasowniki")
        compose.onNodeWithText("Futuro compuesto").assertDoesNotExist()
        row("Pokaż czasy zaawansowane").assertIsOff().performClick().assertIsOn()
        waitFor("W zestawie: 6 kart · 4 czasowniki")
        row("Futuro compuesto").assertIsOff().performClick().assertIsOn()
        waitFor("W zestawie: 7 kart · 4 czasowniki")
        row("Pokaż czasy zaawansowane").performClick()
        waitFor("W zestawie: 6 kart · 4 czasowniki")
        row("Pokaż czasy zaawansowane").performClick()
        row("Futuro compuesto").assertIsOff().performClick()
        compose.onNodeWithText("Zastosuj").performClick()
        compose.waitUntil(TIMEOUT) { closed == 1 }
        assertEquals(FormFilter(withAdvanced = true), stored)
    }

    /** MIXED_PACK has one gerund. */
    @Test
    fun formsWithoutAPersonCanBeKeptWithSomePersons() {
        open()
        waitFor("W zestawie: 6 kart")
        val include = "Dołącz formy nieosobowe"
        compose.onNodeWithText(include).assertDoesNotExist()
        row("Wszystkie osoby").performClick()
        waitFor("Wybierz co najmniej jeden czas i jedną osobę.")
        row(include).assertIsOff().performClick().assertIsOn()
        waitFor("W zestawie: 1 karta · 1 czasownik")
        compose.onNodeWithText("Zastosuj").performClick()
        compose.waitUntil(TIMEOUT) { closed == 1 }
        assertEquals(FormFilter(persons = setOf(Person.NONE)), stored)
    }

    @Test
    fun aStoredSetIsShownAndCanBeCleared() {
        open(FormFilter(categories = setOf(VerbCategory.PRESENT), maxRank = 50))
        // Neither verb with a place in the ranking has a form in this tense.
        waitFor("Brak pasujących kart.")
        row("Miejsca 1–50 w rankingu").assertIsSelected()
        row("Pretérito imperfecto").assertIsOff()
        row("Także czasowniki spoza rankingu (2)").assertIsOff().performClick()
        waitFor("W zestawie: 1 karta · 1 czasownik")
        row("Wyczyść ograniczenia").performClick()
        waitFor("W zestawie: 6 kart · 4 czasowniki")
        compose.onNodeWithText("Wyczyść ograniczenia").assertDoesNotExist()
        compose.onNodeWithText("Zastosuj").performClick()
        compose.waitUntil(TIMEOUT) { closed == 1 }
        assertEquals(FormFilter(), stored)
    }

    @Test
    fun aFailedSaveKeepsTheScreenAndCanBeRepeated() {
        settings.failWrites = true
        open()
        waitFor("W zestawie: 6 kart")
        row("tú").performClick()
        compose.onNodeWithText("Zastosuj").performClick()
        waitFor("Nie udało się zapisać zestawu. Został poprzedni.")
        assertEquals(0, closed)
        settings.failWrites = false
        compose.onNodeWithText("Zastosuj").performClick()
        compose.waitUntil(TIMEOUT) { closed == 1 }
        assertEquals(5, stored.persons.size)
    }

    @Test
    fun narrowScreenWithLargeTextReachesEverything() {
        open(FormFilter(maxRank = 50), isNarrow = true)
        waitFor("W zestawie: 4 karty")
        for (text in listOf("Presente", "ellos / ellas / ustedes", "Miejsca 1–50 w rankingu", "Pomiń vosotros/as", "Tylko zwrotne (-se)", "Tylko ulubione (0)", "Wyczyść ograniczenia")) {
            row(text).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
        compose.onNodeWithText("Zastosuj").assertIsDisplayed()
        // The bar must leave most of the screen to the choices.
        val list = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy))
        list.assertHeightIsAtLeast(320.dp)
    }

    private companion object {
        const val TIMEOUT = 15_000L

        const val ADVANCED_PACK = """{"schemaVersion": 1, "packId": "advanced-01", "titlePl": "Rzadsze", "locale": "es-ES",
            "source": "test", "verbs": [], "exercises": [],
            "forms": [{"id": "ser.futperf.1sg", "verbId": "ser", "category": "ind.futperf", "person": "1sg", "answers": ["habré sido"]}]}"""
    }
}
