package io.github.maershal.spanigation.ui.library

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.Session
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.learning.SessionRepository
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import io.github.maershal.spanigation.ui.polishDay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** What a button starts a round with, whatever set the user has chosen for the others. */
data class RoundTarget(val filter: SessionFilter, val correctionsOnly: Boolean = false) {
    companion object {
        /** Forms of [tenses], or of every tense when there are none. */
        fun of(tenses: Set<VerbCategory>, correctionsOnly: Boolean = false) =
            RoundTarget(SessionFilter(FormFilter(tenses, withAdvanced = true)), correctionsOnly)
    }
}

/** Where the start of the round with [target] has got to. No target means that nothing has been asked for. */
data class RoundStart(val target: RoundTarget? = null, val state: FocusStart = FocusStart.Ready) {
    /** What to say next to the button of [other]. */
    fun of(other: RoundTarget): FocusStart = if (target == other) state else FocusStart.Ready
}

/** Starts rounds for one screen, one at a time, and never ends an open one without asking. */
class RoundStarter(
    private val scope: CoroutineScope,
    private val sessions: SessionRepository,
    private val settings: SettingsRepository,
) {
    private val mutableStart = MutableStateFlow(RoundStart())
    val start: StateFlow<RoundStart> = mutableStart.asStateFlow()
    private var busy = false

    fun practise(target: RoundTarget) = begin(target, replaceOpen = false)

    /** The user agreed to end the open round. */
    fun replaceOpen() {
        val asked = start.value
        if (asked.target != null && asked.state == FocusStart.AsksToReplace) begin(asked.target, replaceOpen = true)
    }

    /** The navigation, the question or the notice has been dealt with. */
    fun settle() {
        mutableStart.value = RoundStart()
    }

    private fun begin(target: RoundTarget, replaceOpen: Boolean) {
        if (busy) return
        busy = true
        scope.launch {
            val state = try {
                val chosen = settings.settings.first()
                val request = SessionRequest(
                    ItemKind.FORM, target.filter, target.correctionsOnly, chosen.answerMethod, chosen.roundSize,
                )
                sessions.startOrAsk(request, replaceOpen) {
                    it.filter == target.filter && it.correctionsOnly == target.correctionsOnly
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                FocusStart.Failed
            } finally {
                busy = false
            }
            mutableStart.value = RoundStart(target, state)
        }
    }
}

/** An open round that already [isAskedFor] is resumed. Any other one is ended only with [replaceOpen]. */
internal suspend fun SessionRepository.startOrAsk(
    request: SessionRequest,
    replaceOpen: Boolean,
    isAskedFor: (Session) -> Boolean,
): FocusStart {
    val open = resume(request.kind)?.takeIf { it.current != null }
    if (open != null && isAskedFor(open)) return FocusStart.Opened
    // Checked first, so that no open round is ended in vain.
    val overview = overview(request.kind, request.filter, request.maxQuestions).first()
    if (request.correctionsOnly && overview.toFix == 0) return FocusStart.NothingToAsk(null)
    if (overview.available == 0) return FocusStart.NothingToAsk(overview.nextDueDay)
    if (open != null) {
        if (!replaceOpen) return FocusStart.AsksToReplace
        close(open.id)
    }
    return when (val result = start(request)) {
        is StartResult.NothingToAsk -> FocusStart.NothingToAsk(result.nextDueDay)
        else -> FocusStart.Opened
    }
}

/** Why no round has started, or nothing at all. [nothing] is said when there is no form to wait for either. */
@Composable
internal fun StartNotice(start: FocusStart, nothing: Int) {
    val notice = when (start) {
        is FocusStart.NothingToAsk -> if (start.nextDueDay == null) {
            stringResource(nothing)
        } else {
            stringResource(R.string.focus_all_done, polishDay(start.nextDueDay))
        }
        FocusStart.Failed -> stringResource(R.string.today_save_failed)
        else -> return
    }
    Text(
        text = notice,
        color = if (start == FocusStart.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** Shown while [start] waits for the user's word about the open round. */
@Composable
internal fun ReplaceRoundDialog(start: FocusStart, onReplace: () -> Unit, onDismiss: () -> Unit) {
    if (start != FocusStart.AsksToReplace) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.focus_replace_question)) },
        text = { Text(stringResource(R.string.focus_replace_about)) },
        confirmButton = { TextButton(onReplace) { Text(stringResource(R.string.focus_replace_confirm)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.import_cancel)) } },
    )
}
