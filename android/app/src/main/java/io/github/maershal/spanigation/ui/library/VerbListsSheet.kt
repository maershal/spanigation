package io.github.maershal.spanigation.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.practiceset.CheckRow
import io.github.maershal.spanigation.ui.practiceset.ListSheet
import io.github.maershal.spanigation.ui.practiceset.NameDialog
import io.github.maershal.spanigation.ui.practiceset.SheetTitle
import io.github.maershal.spanigation.ui.practiceset.StoringFailed
import io.github.maershal.spanigation.ui.practiceset.verbCount

/** The lists of the owner on the screen of a verb. Without [onChange] there is no button for them. */
class VerbLists(
    val state: VerbListsState = VerbListsState(),
    val onChange: ((listId: String, isIn: Boolean) -> Unit)? = null,
    val onCreate: (name: String) -> Unit = {},
)

/** Also for a verb without any forms, which can get them later. */
@Composable
internal fun VerbListsButton(verbId: String, lists: VerbLists) {
    val onChange = lists.onChange ?: return
    var isOpen by rememberSaveable { mutableStateOf(false) }
    var isNaming by rememberSaveable { mutableStateOf(false) }
    SideButton(stringResource(R.string.verb_lists_button), onClick = { isOpen = true })
    if (isOpen) {
        ListSheet(onClose = { isOpen = false }) {
            item(key = "top") {
                Column(Modifier.padding(bottom = 8.dp), Arrangement.spacedBy(8.dp)) {
                    SheetTitle(R.string.set_verb_lists_title)
                    if (lists.state.failed) StoringFailed()
                    if (lists.state.lists.isEmpty()) Text(stringResource(R.string.set_verb_lists_empty))
                }
            }
            items(lists.state.lists, key = { it.id }) { list ->
                CheckRow(
                    AnnotatedString(list.name), verbId in list.verbIds, detail = AnnotatedString(verbCount(list.verbIds.size)),
                ) { onChange(list.id, it) }
            }
            item(key = "new") {
                Column(Modifier.padding(top = 8.dp)) {
                    SideButton(stringResource(R.string.set_verb_lists_new), onClick = { isNaming = true })
                }
            }
        }
    }
    if (isNaming) {
        NameDialog(R.string.set_verb_lists_new, R.string.set_verb_lists_name, "", onClose = { isNaming = false }) {
            NameButton(R.string.set_save_button, lists.onCreate)
        }
    }
}
