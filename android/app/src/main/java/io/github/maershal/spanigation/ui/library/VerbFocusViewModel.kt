package io.github.maershal.spanigation.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.Mastery
import io.github.maershal.spanigation.domain.learning.ProgressRepository
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.learning.SessionRepository
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [mastery] is null until it has been read, or when it cannot be read. */
data class VerbFocusState(val mastery: Map<String, Mastery>? = null, val start: FocusStart = FocusStart.Ready)

/** Where the start of a round with one verb has got to. */
sealed interface FocusStart {
    data object Ready : FocusStart

    /** Another round is open, and only the user may end it. */
    data object AsksToReplace : FocusStart

    /** Asks the screen to navigate once. */
    data object Opened : FocusStart

    /** Every form within the chosen tenses waits for a later day, or there is none when [nextDueDay] is null. */
    data class NothingToAsk(val nextDueDay: LocalDate?) : FocusStart

    data object Failed : FocusStart
}

/** How well the forms of one verb are known, and a round with this verb alone. */
class VerbFocusViewModel(
    private val verbId: String,
    progress: ProgressRepository,
    private val sessions: SessionRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    private val mastery: Flow<Map<String, Mastery>?> =
        progress.mastery(verbId).map<Map<String, Mastery>, Map<String, Mastery>?> { it }.onStart { emit(null) }.catch { emit(null) }

    private val start = MutableStateFlow<FocusStart>(FocusStart.Ready)
    private var busy = false

    val state: StateFlow<VerbFocusState> =
        combine(mastery, start, ::VerbFocusState).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VerbFocusState())

    /** An open round with this very verb is resumed. Any other one is ended only when the user agreed to [replaceOpen]. */
    fun practise(replaceOpen: Boolean = false) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            start.value = try {
                startRound(replaceOpen)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                FocusStart.Failed
            } finally {
                busy = false
            }
        }
    }

    /** The navigation or the question has been dealt with. */
    fun settle() = start.update { FocusStart.Ready }

    private suspend fun startRound(replaceOpen: Boolean): FocusStart {
        val open = sessions.resume(ItemKind.FORM)?.takeIf { it.current != null }
        if (open?.filter?.forms?.verbId == verbId) return FocusStart.Opened
        val chosen = settings.settings.first()
        // Tenses and persons that the user does not learn yet are left out here too.
        val set = chosen.practiceSet
        val filter = SessionFilter(
            FormFilter(set.categories, set.persons, set.pronouns, withAdvanced = set.withAdvanced, verbId = verbId),
        )
        // Checked first, so that no open round is ended in vain.
        val overview = sessions.overview(ItemKind.FORM, filter, chosen.roundSize).first()
        if (overview.available == 0) return FocusStart.NothingToAsk(overview.nextDueDay)
        if (open != null) {
            if (!replaceOpen) return FocusStart.AsksToReplace
            sessions.close(open.id)
        }
        val request = SessionRequest(
            ItemKind.FORM, filter, answerMethod = chosen.answerMethod, maxQuestions = chosen.roundSize,
        )
        return when (val result = sessions.start(request)) {
            is StartResult.NothingToAsk -> FocusStart.NothingToAsk(result.nextDueDay)
            else -> FocusStart.Opened
        }
    }
}
