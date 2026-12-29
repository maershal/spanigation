package io.github.maershal.spanigation.story

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.maershal.spanigation.MainActivity
import io.github.maershal.spanigation.waitForFirstLoad
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The way to a story in the installed app. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class StoryNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun waitForTheLibrary() = compose.activity.waitForFirstLoad()

    @Test
    fun milestoneLeadsToItsStoryAndBack() {
        tap("Ścieżka nauki")
        waitFor(hasText("Ukończone: 0 z 46 poziomów"))
        val milestone = hasText("Kamień 1:", substring = true) and hasClickAction()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(milestone)
        compose.waitUntilExactlyOneExists(milestone and hasText("historia", substring = true), TIMEOUT)
        compose.onNode(milestone).performClick()
        waitFor(hasText("La llave azul de Segovia"))
        tap("Czytaj odcinek")
        waitFor(hasText("Scena 1 z 4"))
        compose.onNode(hasContentDescription("Wróć do opisu kamienia")).performClick()
        waitFor(hasText("Czytaj odcinek"))
        openNext("Kamień 2:")
        waitFor(hasText("Los molinos de Consuegra"))
        tap("Czytaj odcinek")
        waitFor(hasText("Scena 1 z 4"))
        compose.onNode(hasContentDescription("Wróć do opisu kamienia")).performClick()
        waitFor(hasText("Czytaj odcinek"))
        openNext("Kamień 3:")
        waitFor(hasText("La farera de A Coruña"))
        waitFor(hasText("Czytaj odcinek"))
        openNext("Kamień 4:")
        waitFor(hasText("Una frase nueva en Granada"))
        waitFor(hasText("Czytaj odcinek"))
        openNext("Kamień 5:")
        waitFor(hasText("El mapa perdido en Cuenca"))
        waitFor(hasText("Czytaj odcinek"))
        openNext("Kamień 6:")
        waitFor(hasText("El secreto de Salamanca"))
        waitFor(hasText("Czytaj odcinek"))
        openNext("Kamień 7:")
        waitFor(hasText("La carta de Girona"))
        waitFor(hasText("Czytaj odcinek"))
        // A milestone without an episode has no link to one.
        openNext("Kamień 9:")
        waitFor(hasText("Rozpocznij kamień", substring = true))
        compose.onNode(hasText("Czytaj odcinek")).assertDoesNotExist()
    }

    /** From the description of one milestone to another. */
    private fun openNext(title: String) {
        compose.onNode(hasContentDescription("Wróć do ścieżki nauki")).performClick()
        val milestone = hasText(title, substring = true) and hasClickAction()
        waitFor(hasScrollToNodeAction())
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(milestone)
        compose.onNode(milestone).performClick()
    }

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntilExactlyOneExists(matcher, TIMEOUT)

    private fun tap(text: String) {
        val button = hasText(text, substring = true) and hasClickAction()
        waitFor(button)
        compose.onNode(button).performScrollTo().performClick()
    }

    private companion object {
        const val TIMEOUT = 30_000L
    }
}
