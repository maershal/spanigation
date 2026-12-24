package io.github.maershal.spanigation.ui.grammar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.grammar.GrammarGuide
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.ScreenColumn
import io.github.maershal.spanigation.ui.ScreenHeader

/** The guides that come with the app. [guides] are null while they are being read, and [failed] says they cannot be. */
@Composable
fun GrammarIndexScreen(guides: List<GrammarGuide>?, failed: Boolean, onOpen: (guideId: String) -> Unit, onBack: () -> Unit) {
    ScreenColumn {
        ScreenHeader(stringResource(R.string.grammar_title), R.string.guides_back_to_library, onBack)
        if (failed) Text(stringResource(R.string.grammar_failed), color = MaterialTheme.colorScheme.error)
        if (guides != null) {
            InfoCard {
                guides.forEachIndexed { index, guide ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    GuideRow(guide) { onOpen(guide.id) }
                }
            }
        }
    }
}

@Composable
private fun GuideRow(guide: GrammarGuide, onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onOpen)
            .heightIn(min = 56.dp)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("${guide.titlePl} · ${guide.level.name}", fontWeight = FontWeight.Bold)
            Text(
                text = guide.summaryPl,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (guide.trust != ContentTrust.APPROVED) DraftLabel()
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
