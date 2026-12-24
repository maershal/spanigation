package io.github.maershal.spanigation.ui.practice

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

/**
 * Keys of a hardware keyboard. A shortcut runs when its key is released, once however long it was held, and only if the
 * key was pressed on the same screen: Enter that has just checked a typed answer must not also leave the result.
 */
internal class Shortcuts {
    /** The field takes every key then. */
    var isFieldFocused = false

    /** The book was left with a key, so the focus belongs to the question and not to a button nobody has pressed. */
    var hasClosedBook = false

    /** The key held now, with the card and its stage at that moment. */
    private var pressed: Any? = null

    /** True when the key has been used up. */
    fun handle(event: KeyEvent, state: PracticeState, actions: PracticeActions): Boolean {
        val step = state.step
        val stage = (step as? PracticeStep.Card)?.stage
        if (stage is CardStage.Typing && isFieldFocused) return false
        if (event.isAltPressed || event.isCtrlPressed || event.isMetaPressed) return false
        val action = actionOf(event.key, step, state.canListen, actions) ?: return false
        val press = Triple(event.key, (step as? PracticeStep.Card)?.key, stage?.let { it::class })
        when (event.type) {
            KeyEventType.KeyDown -> if (event.nativeKeyEvent.repeatCount == 0) pressed = press
            KeyEventType.KeyUp -> {
                val isWhole = pressed == press
                pressed = null
                if (isWhole) action()
            }
        }
        return true
    }

    private fun actionOf(key: Key, step: PracticeStep, canListen: Boolean, actions: PracticeActions): (() -> Unit)? =
        when (step) {
            is PracticeStep.Card -> cardAction(key, step, canListen, actions)
            is PracticeStep.Book -> if (key == Key.B) {
                {
                    hasClosedBook = true
                    actions.closeBook(step.key)
                }
            } else {
                null
            }
            else -> null
        }

    private fun cardAction(key: Key, card: PracticeStep.Card, canListen: Boolean, actions: PracticeActions): (() -> Unit)? {
        val question = card.key
        when (key) {
            Key.R -> return if (canListen) ({ actions.listen(card.spoken) }) else null
            Key.U -> return card.undoable?.let { undoable -> { actions.undo(undoable) } }
            Key.B -> return { actions.openBook(question) }
        }
        return when (val stage = card.stage) {
            CardStage.InMind, CardStage.AudioOnly, CardStage.Speaking -> if (key.isActivation) ({ actions.reveal(question) }) else null
            is CardStage.Choosing -> DIGITS.indexOfFirst { key in it }.let(stage.options::getOrNull)
                ?.let { option -> { actions.choose(question, option) } }
            is CardStage.Typing -> null
            is CardStage.Revealed -> when (key) {
                in DIGITS[0], Key.DirectionLeft -> ({ actions.rate(question, knewIt = false) })
                in DIGITS[1], Key.DirectionRight -> ({ actions.rate(question, knewIt = true) })
                else -> null
            }
            is CardStage.Checked -> if (key.isActivation) ({ actions.next(question) }) else null
        }
    }

    private companion object {
        val DIGITS = listOf(
            setOf(Key.One, Key.NumPad1), setOf(Key.Two, Key.NumPad2), setOf(Key.Three, Key.NumPad3), setOf(Key.Four, Key.NumPad4),
        )
    }
}

private val Key.isActivation get() = this == Key.Enter || this == Key.NumPadEnter || this == Key.Spacebar

/**
 * Enter and the space bar come only after the focused element has declined them. Taken earlier, they would no longer
 * press a button reached with Tab.
 */
internal fun Modifier.shortcuts(shortcuts: Shortcuts, state: PracticeState, actions: PracticeActions): Modifier =
    onPreviewKeyEvent { !it.key.isActivation && shortcuts.handle(it, state, actions) }
        .onKeyEvent { it.key.isActivation && shortcuts.handle(it, state, actions) }
