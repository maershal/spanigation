package io.github.maershal.spanigation.library

import io.github.maershal.spanigation.domain.content.BuildBlock.Add
import io.github.maershal.spanigation.domain.content.BuildBlock.Keep
import io.github.maershal.spanigation.domain.content.BuildBlock.Remove
import io.github.maershal.spanigation.domain.content.BuildBlock.Replace
import io.github.maershal.spanigation.domain.content.FormBuild
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.library.ChangeKind
import io.github.maershal.spanigation.domain.library.FormChange
import io.github.maershal.spanigation.domain.library.FormHint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormHintTest {
    private val change = FormChange.of(
        checkNotNull(FormSlot.parse("conseguir.pret.3sg")),
        FormBuild("conseguir.pret.3sg", "consiguió", "x", listOf(Keep("cons"), Replace("e", "i"), Keep("gu"), Remove("ir"), Add("ió"))),
    )

    @Test
    fun firstStepSaysOnlyHowTheFormIsBuilt() {
        val hint = FormHint.of("conseguir", "consiguió", change, withOpening = false)
        assertEquals(FormHint("ir", ChangeKind.STEM), hint)
        assertNull(hint.opening)
    }

    @Test
    fun secondStepGivesTheBeginningButNoLetterOfTheResult() {
        val opening = checkNotNull(FormHint.of("conseguir", "consiguió", change, withOpening = true).opening)
        assertEquals("co…", opening.mask)
        assertEquals(listOf(Keep("cons"), Replace("e", "?"), Keep("gu"), Remove("ir"), Add("?")), opening.way?.parts)
        assertEquals("The marks stay where they were", change.changed, opening.way?.changed)
    }

    @Test
    fun formWithoutAnExplanationStillHasItsBeginning() {
        assertEquals(FormHint("er", null), FormHint.of("ser", "fui", null, withOpening = false))
        assertEquals(FormHint("er", null, FormHint.Opening("f…", isLastWord = false, null)), FormHint.of("ser", "fui", null, withOpening = true))
    }

    @Test
    fun beginningBelongsToTheVerbAndHidesTheLength() {
        val masks = mapOf(
            "fui" to "f…", "hizo" to "h…", "hablo" to "ha…", "consiguieron" to "co…",
            "he comido" to "c…", "me he levantado" to "l…", "no te levantes" to "l…",
            // The accent would give the hard part away.
            "fíjate" to "f…", "vámonos" to "v…", "oímos" to "o…", "bañaos" to "ba…",
        )
        assertEquals(masks, masks.mapValues { (answer, _) -> FormHint.maskOf(answer) })
        fun isLastWord(answer: String) = FormHint.of("comer", answer, null, withOpening = true).opening?.isLastWord
        assertEquals(listOf(true, false), listOf(isLastWord("he comido"), isLastWord("comí")))
    }

    @Test
    fun groupIsReadFromReflexiveAndAccentedInfinitives() {
        val endings = mapOf("levantarse" to "ar", "oír" to "ir", "irse" to "ir", "hacer" to "er", "x" to null)
        assertEquals(endings, endings.mapValues { (verb, _) -> FormHint.of(verb, "a", null, withOpening = false).infinitiveEnding })
    }
}
