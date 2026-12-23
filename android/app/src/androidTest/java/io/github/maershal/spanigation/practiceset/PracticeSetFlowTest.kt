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
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.db.MIXED_PACK
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.VerbOrder
import io.github.maershal.spanigation.domain.library.PracticeChoices
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.domain.settings.Settings
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import io.github.maershal.spanigation.domain.settings.ThemeChoice
import io.github.maershal.spanigation.ui.practiceset.PracticeSetScreen
import io.github.maershal.spanigation.ui.practiceset.PracticeSetViewModel
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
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

    private class MemorySettings : SettingsRepository {
        override val settings = MutableStateFlow(Settings())
        var failWrites = false
        override suspend fun setTheme(theme: ThemeChoice) = Unit
        override suspend fun setAnswerMethod(method: AnswerMethod) = Unit
        override suspend fun setPracticeSet(set: FormFilter) {
            if (failWrites) throw IOException("test")
            settings.update { it.copy(practiceSet = set) }
        }
        override suspend fun setVerbOrder(order: VerbOrder) = Unit
    }

    private val settings = MemorySettings()
    private val stored get() = settings.settings.value.practiceSet
    private var closed = 0

    private fun open(set: FormFilter = FormFilter(), isNarrow: Boolean = false) {
        runBlocking { db.import(MIXED_PACK) }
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
        assertEquals(PracticeChoices(tenses, lastRank = 20, unrankedVerbs = 2), db.repository.practiceChoices())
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
        for (text in listOf("Presente", "ellos / ellas / ustedes", "Miejsca 1–50 w rankingu", "Wyczyść ograniczenia")) {
            row(text).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
        compose.onNodeWithText("Zastosuj").assertIsDisplayed()
        // The bar must leave most of the screen to the choices.
        val list = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy))
        list.assertHeightIsAtLeast(320.dp)
    }

    private companion object {
        const val TIMEOUT = 15_000L
    }
}
