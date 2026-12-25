package io.github.maershal.spanigation.ui.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.maershal.spanigation.domain.learning.PatternPool
import io.github.maershal.spanigation.domain.learning.ProgressRepository
import io.github.maershal.spanigation.domain.learning.SessionRepository
import io.github.maershal.spanigation.domain.learning.SmartPattern
import io.github.maershal.spanigation.domain.learning.SmartPracticeSummary
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import io.github.maershal.spanigation.ui.library.RoundStart
import io.github.maershal.spanigation.ui.library.RoundStarter
import io.github.maershal.spanigation.ui.library.RoundTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

data class SmartPracticeState(val content: SmartContent = SmartContent.Loading, val start: RoundStart = RoundStart())

sealed interface SmartContent {
    data object Loading : SmartContent

    data object Failed : SmartContent

    /** [patterns] take longer to find. They are empty until then, and when they cannot be read. */
    data class Ready(val summary: SmartPracticeSummary, val patterns: List<PatternPool>) : SmartContent
}

/** "Mądre powtórki": rounds with mistakes, with tenses left alone for long and with one kind of change. */
class SmartPracticeViewModel(
    private val progress: ProgressRepository,
    private val library: LibraryRepository,
    sessions: SessionRepository,
    settings: SettingsRepository,
) : ViewModel() {
    private val rounds = RoundStarter(viewModelScope, sessions, settings)

    /** Looked for again whenever the screen comes back, because forms may have been switched off in the meantime. */
    private val patterns: Flow<List<PatternPool>> = flow { emit(findPatterns()) }
        .flowOn(Dispatchers.Default).onStart { emit(emptyList()) }.catch { emit(emptyList()) }

    private val content: Flow<SmartContent> = combine(progress.smartSummary, patterns) { summary, patterns ->
        SmartContent.Ready(summary, patterns) as SmartContent
    }.catch { emit(SmartContent.Failed) }

    val state: StateFlow<SmartPracticeState> = combine(content, rounds.start, ::SmartPracticeState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SmartPracticeState())

    fun practise(target: RoundTarget) = rounds.practise(target)

    fun replaceOpenRound() = rounds.replaceOpen()

    fun settle() = rounds.settle()

    private suspend fun findPatterns(): List<PatternPool> =
        SmartPattern.entries.groupBy { it.tense }.flatMap { (tense, patterns) ->
            val changed = progress.changedForms(tense)
            // The changed forms may be switched off in practice; these are not.
            val practised = library.formCandidates(FormFilter(setOf(tense), withAdvanced = true)).associateBy { it.formId }
            patterns.mapNotNull { pattern ->
                val ids = pattern.formsAmong(changed) intersect practised.keys
                val verbs = ids.map { practised.getValue(it).slot.verbId }.distinct().size
                if (ids.isEmpty()) null else PatternPool(pattern, ids, verbs)
            }
        }
}
