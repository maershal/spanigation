package io.github.maershal.spanigation.ui.practice

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.text.TextRange
import io.github.maershal.spanigation.domain.content.typedPieces
import io.github.maershal.spanigation.domain.learning.Draft
import io.github.maershal.spanigation.domain.learning.DraftKeeper
import io.github.maershal.spanigation.domain.learning.OccurrenceKey
import io.github.maershal.spanigation.domain.learning.SessionQuestion

/** The field of the question on the screen. Whatever is typed there goes to [drafts], which stores it. */
internal class AnswerEditor(private val drafts: DraftKeeper) {
    /** Kept while the same question is open, so switching to self-assessment and back loses nothing. */
    private class Typed(val question: OccurrenceKey, draft: Draft) {
        val field = TextFieldState(draft.text, TextRange(draft.cursor.coerceIn(0, draft.text.length)))

        /** The newest version handed over to [drafts], which knows whether it has been stored. */
        var edited = draft
    }

    private var current: Typed? = null

    fun fieldFor(question: SessionQuestion): TextFieldState {
        val typed = current?.takeIf { it.question == question.key }
            ?: Typed(question.key, unsavedDraft(question) ?: question.draft).also { current = it }
        return typed.field
    }

    /** Left by an earlier screen that could not store it. */
    private fun unsavedDraft(question: SessionQuestion): Draft? =
        drafts.unsaved.value?.takeIf { it.question == question.key }?.draft

    /** Null when [question] has no field any more. */
    fun fieldOf(question: OccurrenceKey): TextFieldState? = current?.takeIf { it.question == question }?.field

    /** Puts [char] in place of the selection. Returns false when the answer would become too long. */
    fun insert(char: Char): Boolean {
        val field = current?.field ?: return true
        var fits = true
        field.edit {
            val start = selection.min
            replace(start, selection.max, char.toString())
            selection = TextRange(start + 1)
            fits = keepWithinLimit()
        }
        return fits
    }

    /**
     * Puts the acute accent on the vowel at [index] of the text, or takes it off. The cursor and the selection stay
     * between the same letters. Any other character is left alone. Returns false when nothing stands at [index], or when
     * the answer would become too long.
     */
    fun toggleAccent(index: Int): Boolean {
        val field = current?.field ?: return true
        val text = field.text.toString()
        if (index !in text.indices) return false
        val vowel = typedPieces(text).firstOrNull { it.start == index } ?: return true
        val toggled = vowel.toggled ?: return true
        var fits = true
        field.edit {
            val end = index + vowel.length
            // A vowel with a separate accent becomes one character, so what follows moves back.
            fun moved(place: Int) = if (place >= end) place - vowel.length + 1 else minOf(place, index + 1)
            val kept = TextRange(moved(selection.start), moved(selection.end))
            replace(index, end, toggled.toString())
            selection = kept
            fits = keepWithinLimit()
        }
        return fits
    }

    /** Hands over whatever has changed since the last time. Returns whether the text itself is different. */
    fun keep(): Boolean {
        val typed = current ?: return false
        val before = typed.edited
        val text = typed.field.text.toString()
        val cursor = typed.field.selection.end
        if (text == before.text && cursor == before.cursor) return false
        typed.edited = Draft(text, cursor, before.version + 1)
        drafts.edit(typed.question, typed.edited)
        return text != before.text
    }

    /** Drops the text of every question except [question], which is the one that can be answered now. */
    fun forgetOthers(question: OccurrenceKey?) {
        if (current?.question != question) current = null
        drafts.forgetOthers(question)
    }
}
