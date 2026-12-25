package io.github.maershal.spanigation.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.ui.theme.LocalPalette

/** Singular on the left, plural on the right. A person has the same place in every tense. */
internal val PERSON_COLUMNS = listOf(
    listOf(Person.FIRST_SINGULAR, Person.SECOND_SINGULAR, Person.THIRD_SINGULAR),
    listOf(Person.FIRST_PLURAL, Person.SECOND_PLURAL, Person.THIRD_PLURAL),
)

/** One [cell] for every person, always in its place. The caller leaves an empty one where a person is missing. */
@Composable
internal fun PersonCells(gap: Dp, modifier: Modifier = Modifier, cell: @Composable (Person) -> Unit) {
    Row(modifier, Arrangement.spacedBy(gap)) {
        for (column in PERSON_COLUMNS) {
            Column(verticalArrangement = Arrangement.spacedBy(gap)) { for (person in column) cell(person) }
        }
    }
}

/** Where [active] stands among the persons, on the main card. The pronoun next to it says the same to a screen reader. */
@Composable
fun PersonGrid(active: Person, category: VerbCategory, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    PersonCells(gap = 3.dp, modifier.clearAndSetSemantics {}) { person ->
        val place = Modifier.size(11.dp)
        when (person) {
            !in category.persons -> Box(place)
            active -> Box(place.background(palette.accent, CellShape))
            else -> Box(place.background(palette.onHero.copy(alpha = 0.28f), CellShape))
        }
    }
}

private val CellShape = RoundedCornerShape(3.dp)
