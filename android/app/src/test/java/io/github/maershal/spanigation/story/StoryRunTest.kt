package io.github.maershal.spanigation.story

import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.story.Story
import io.github.maershal.spanigation.domain.story.StoryGap
import io.github.maershal.spanigation.domain.story.StoryLine
import io.github.maershal.spanigation.domain.story.StoryQuestion
import io.github.maershal.spanigation.domain.story.StoryRun
import io.github.maershal.spanigation.domain.story.StoryScene
import io.github.maershal.spanigation.domain.story.storyOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryRunTest {
    private val gap = StoryGap(checkNotNull(FormSlot.parse("estar.pres.2sg")), "Estás", "Pyta ją.")
    private val asked = StoryLine("s1.02", "Diego", "¿___ cansada?", "Jesteś zmęczona?", gap)
    private val plain = StoryLine("s1.01", null, "Ola llega.", "Ola przyjeżdża.", null)
    private val last = StoryLine("s1.03", "Ola", "Un poco.", "Trochę.", null)
    private val question = StoryQuestion("q1", "¿Quién llega?", "Kto przyjeżdża?", listOf("Diego", "Ola"), 1, "s1.01", "Ola.")
    private val story =
        Story("test", 1, "Título", "Tytuł", listOf(StoryScene("s1", "Plac", listOf(plain, asked, last))), listOf(question), ContentTrust.EXAMPLE)
    private val forms = mapOf(
        Person.FIRST_SINGULAR to "estoy", Person.SECOND_SINGULAR to "estás", Person.THIRD_SINGULAR to "está",
        Person.FIRST_PLURAL to "estamos", Person.SECOND_PLURAL to "estáis", Person.THIRD_PLURAL to "están",
    )
    private val run = StoryRun(story, mapOf(asked.id to storyOptions(asked, forms, 0)))

    @Test
    fun optionsStandInTheOrderOfPersonsAndChangeWithTheTurn() {
        assertEquals(listOf("estoy", "estás", "está"), storyOptions(asked, forms, 0))
        assertEquals(listOf("estoy", "estás", "están"), storyOptions(asked, forms, 4))
        assertEquals(emptyList<String>(), storyOptions(plain, forms, 0))
        assertEquals("Without the verb", emptyList<String>(), storyOptions(asked, emptyMap(), 0))
        assertEquals("Another form in the library", emptyList<String>(), storyOptions(asked, forms + (Person.SECOND_SINGULAR to "vas"), 0))
    }

    @Test
    fun linesBelowAGapWaitForTheChoice() {
        assertEquals(listOf(plain, asked), run.shownLines)
        assertFalse(run.canGoOn)
        assertSame(run, run.next())
        assertSame("Not an option", run, run.choose(asked.id, "vas"))
        assertSame("Not the open line", run, run.choose(last.id, "estás"))
        assertNull(run.isRight(asked))

        val chosen = run.choose(asked.id, "estás")
        assertEquals("The capital does not matter", true, chosen.isRight(asked))
        assertEquals(story.scenes.single().lines, chosen.shownLines)
        assertTrue(chosen.canGoOn)
        assertSame("The first choice counts", chosen, chosen.choose(asked.id, "está"))
    }

    @Test
    fun summaryCountsChoicesAndReplies() {
        val asking = run.choose(asked.id, "está").next()
        assertEquals(question, asking.question)
        assertFalse(asking.canGoOn)
        val replied = asking.reply("q1", 1)
        assertSame(replied, replied.reply("q1", 0))
        val end = replied.next()
        assertTrue(end.isFinished)
        assertFalse(end.canGoOn)
        assertEquals(listOf(asked), end.missedLines)
        assertEquals(1, end.rightReplies)
        assertEquals(run, end.again())
    }

    @Test
    fun gapWithoutOptionsIsReadAsAnOrdinaryLine() {
        val reading = StoryRun(story, mapOf(asked.id to emptyList()))
        assertEquals(3, reading.shownLines.size)
        assertEquals("¿Estás cansada?", asked.wholeEs)
        assertTrue(reading.canGoOn)
        assertEquals(emptyList<StoryLine>(), reading.askedLines)
    }

    @Test
    fun brokenTextIsRefused() {
        assertThrows(IllegalArgumentException::class.java) { asked.copy(gap = null) }
        assertThrows(IllegalArgumentException::class.java) { plain.copy(gap = gap) }
        assertThrows(IllegalArgumentException::class.java) { question.copy(correctIndex = 2) }
        assertThrows(IllegalArgumentException::class.java) { story.copy(questions = listOf(question.copy(lineId = "s9.01"))) }
    }
}
