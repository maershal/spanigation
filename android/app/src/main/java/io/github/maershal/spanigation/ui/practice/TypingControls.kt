package io.github.maershal.spanigation.ui.practice

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.TypedPiece
import io.github.maershal.spanigation.domain.content.typedPieces
import io.github.maershal.spanigation.ui.MainButton
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.spanish
import io.github.maershal.spanigation.ui.textWidth
import io.github.maershal.spanigation.ui.theme.LocalPalette

/**
 * Both ways of ending a typed answer, next to each other so that they fit above the keyboard. With enlarged text they
 * stand one under another, the main one first.
 */
@Composable
internal fun TypingButtons(onDontKnow: () -> Unit, onCheck: () -> Unit) {
    val dontKnow = stringResource(R.string.practice_dont_know)
    val check = stringResource(R.string.practice_check)
    if (LocalDensity.current.fontScale > STACKING_SCALE) {
        Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            MainButton(check, onCheck)
            SideButton(dontKnow, onDontKnow)
        }
    } else {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            // Never narrower than its text, which would otherwise break into two lines.
            SideButton(dontKnow, onDontKnow, Modifier.widthIn(min = 132.dp).width(IntrinsicSize.Max).heightIn(min = 56.dp))
            MainButton(check, onCheck, Modifier.weight(1f))
        }
    }
}

/**
 * The typed [text] with a button in place of every vowel, which puts the acute accent on it or takes it off. All vowels
 * look the same, so the bar never suggests which one needs an accent. *ñ* and *ü* always stay at hand next to it.
 */
@Composable
internal fun AccentBar(text: String, onToggleAccent: (index: Int) -> Unit, onInsert: (Char) -> Unit) {
    val pieces = remember(text) { typedPieces(text) }
    val keys = @Composable {
        Row {
            for (char in "ñü") {
                Box(Modifier.clip(KeyTouch).clickable(role = Role.Button) { onInsert(char) }) {
                    KeyFace(spanish(char.toString()), MaterialTheme.colorScheme.onSurface, Color.Transparent)
                }
            }
        }
    }
    if (LocalDensity.current.fontScale > STACKING_SCALE) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            TypedWord(pieces, onToggleAccent, Modifier.fillMaxWidth())
            keys()
        }
    } else {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            TypedWord(pieces, onToggleAccent, Modifier.weight(1f))
            keys()
        }
    }
}

@Composable
private fun TypedWord(pieces: List<TypedPiece>, onToggleAccent: (index: Int) -> Unit, modifier: Modifier) {
    if (pieces.none { it.toggled != null }) {
        Box(modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
            Text(
                text = stringResource(R.string.accent_bar_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    BoxWithConstraints(modifier) {
        val label = stringResource(R.string.accent_bar_label)
        val words = MaterialTheme.typography.titleMedium
        val lettersWidth = textWidth(pieces.filter { it.toggled == null }.joinToString("") { it.text }, words)
        val labelWidth = textWidth(label, MaterialTheme.typography.bodyMedium) + LABEL_GAP
        // A long word needs the place more than its label does.
        val hasLabel = labelWidth + lettersWidth + KEY * pieces.count { it.toggled != null } <= maxWidth - 8.dp
        Letters(pieces, label.takeIf { hasLabel }, onToggleAccent)
    }
}

@Composable
private fun Letters(pieces: List<TypedPiece>, label: String?, onToggleAccent: (index: Int) -> Unit) {
    val scroll = rememberScrollState()
    // Shows the newest letters of a word that does not fit.
    LaunchedEffect(scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
    Row(Modifier.fillMaxWidth().horizontalScroll(scroll), verticalAlignment = Alignment.CenterVertically) {
        if (label != null) {
            Text(
                text = label,
                modifier = Modifier.padding(end = LABEL_GAP),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val letters = pieces.sumOf { it.letters }
        var letter = 0
        for (piece in pieces) {
            letter += piece.letters
            if (piece.toggled == null) {
                // The field itself reads the whole text.
                Text(spanish(piece.text), Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleMedium)
            } else {
                VowelKey(piece, letter, letters, onToggle = { onToggleAccent(piece.start) })
            }
        }
    }
}

private val TypedPiece.letters: Int get() = text.count { it.isLetter() }

/** The place among all letters tells apart two equal vowels, which a screen reader could not do otherwise. */
@Composable
private fun VowelKey(vowel: TypedPiece, letter: Int, letters: Int, onToggle: () -> Unit) {
    val change = if (vowel.isAccented) R.string.accent_remove else R.string.accent_put
    val name = spanishInPolish(change, vowel.text, vowel.toggled.toString()) +
        AnnotatedString(stringResource(R.string.accent_place, letter, letters))
    val state = stringResource(if (vowel.isAccented) R.string.accent_on else R.string.accent_off)
    Box(
        Modifier
            .clip(KeyTouch)
            .toggleable(vowel.isAccented, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { stateDescription = state },
    ) {
        KeyFace(
            text = spanish(vowel.text),
            color = LocalPalette.current.vowel,
            background = if (vowel.isAccented) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
            modifier = Modifier.clearAndSetSemantics { this.text = name },
        )
    }
}

private val KEY = 48.dp
private val LABEL_GAP = 8.dp
private val KeyTouch = RoundedCornerShape(12.dp)

/** Takes the full 48 dp for touch but looks smaller, so that neighbours need no gap. */
@Composable
private fun KeyFace(text: AnnotatedString, color: Color, background: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .sizeIn(minWidth = KEY, minHeight = KEY)
            .padding(3.dp)
            .clip(shape)
            .background(background)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape),
        contentAlignment = Alignment.Center,
    ) { Text(text, modifier, color, style = MaterialTheme.typography.titleMedium) }
}
