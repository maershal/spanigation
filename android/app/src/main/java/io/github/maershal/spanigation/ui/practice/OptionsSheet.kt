package io.github.maershal.spanigation.ui.practice

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.settings.AccentPolicy
import io.github.maershal.spanigation.domain.settings.Settings
import io.github.maershal.spanigation.domain.speech.SpeechSupport
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.polishPlural

/** Preferences within reach of the card. Every change is stored at once, so there is nothing to confirm. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OptionsSheet(state: PracticeState, actions: OptionActions, onClose: () -> Unit) {
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        PracticeOptions(state, actions, Modifier.verticalScroll(rememberScrollState()))
    }
}

@Composable
private fun PracticeOptions(state: PracticeState, actions: OptionActions, modifier: Modifier = Modifier) {
    val options = state.options
    Column(
        modifier = modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.options_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        if (state.optionFailed) {
            Text(
                text = stringResource(R.string.options_failed),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        SwitchRow(R.string.options_hide_meaning, options.hideTranslation, actions::setHideTranslation)
        Accents(options.accentPolicy, actions::setAccentPolicy)
        Listening(options, state.canListen, actions)
        Speaking(state.speech.support, actions::downloadSpeech)
        RoundSize(options.roundSize, actions::setRoundSize)
        NewPerDay(options.newPerDay, actions::setNewPerDay)
    }
}

@Composable
private fun Accents(selected: AccentPolicy, onSelect: (AccentPolicy) -> Unit) {
    Section(R.string.options_accents) {
        Column(Modifier.selectableGroup()) {
            for (policy in AccentPolicy.entries) {
                val (name, description) = when (policy) {
                    AccentPolicy.STRICT -> R.string.accents_strict to R.string.accents_strict_about
                    AccentPolicy.RETRY_ONCE -> R.string.accents_retry to R.string.accents_retry_about
                    AccentPolicy.LENIENT -> R.string.accents_lenient to R.string.accents_lenient_about
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(policy == selected, role = Role.RadioButton) { onSelect(policy) }
                        .heightIn(min = 48.dp)
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(policy == selected, onClick = null)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(name))
                        Secondary(AnnotatedString(stringResource(description)))
                    }
                }
            }
        }
        Secondary(spanishInPolish(R.string.accents_scope, "comi", "comí", "hablo", "habló"))
    }
}

/** Without a voice nothing here would work, so there is only advice on how to get one. */
@Composable
private fun Listening(options: Settings, canListen: Boolean, actions: OptionActions) {
    Section(R.string.options_listening) {
        if (!canListen) {
            Text(stringResource(R.string.options_no_voice))
            return@Section
        }
        SwitchRow(R.string.options_auto_play, options.autoPlayTts, actions::setAutoPlayTts)
        Text(stringResource(R.string.options_rate))
        Choices(Settings.SPEECH_RATES, options.speechRate, actions::setSpeechRate) { rate ->
            stringResource(
                when {
                    rate < 1f -> R.string.rate_slow
                    rate > 1f -> R.string.rate_fast
                    else -> R.string.rate_normal
                },
            )
        }
    }
}

/** Says what stands in the way of spoken answers, because without them their method is not on the list at all. */
@Composable
private fun Speaking(support: SpeechSupport, onDownload: () -> Unit) {
    if (support == SpeechSupport.CHECKING) return
    Section(R.string.options_speaking) {
        Text(
            stringResource(
                when (support) {
                    SpeechSupport.READY -> R.string.options_speech_ready
                    SpeechSupport.LANGUAGE_MISSING -> R.string.options_speech_missing
                    SpeechSupport.LANGUAGE_PENDING -> R.string.options_speech_pending
                    SpeechSupport.UNAVAILABLE, SpeechSupport.CHECKING -> R.string.options_speech_unavailable
                },
            ),
        )
        if (support == SpeechSupport.LANGUAGE_MISSING) SideButton(stringResource(R.string.options_speech_download), onDownload)
    }
}

@Composable
private fun RoundSize(selected: Int, onSelect: (Int) -> Unit) {
    Section(R.string.options_round_size) {
        Choices(Settings.ROUND_SIZES, selected, onSelect) { size ->
            stringResource(polishPlural(size, R.string.cards_one, R.string.cards_few, R.string.cards_many), size)
        }
        Secondary(AnnotatedString(stringResource(R.string.options_round_size_later)))
    }
}

@Composable
private fun NewPerDay(selected: Int?, onSelect: (Int?) -> Unit) {
    Section(R.string.options_new_per_day) {
        Choices(Settings.NEW_PER_DAY, selected, onSelect) { limit ->
            if (limit == null) stringResource(R.string.options_new_no_limit) else stringResource(R.string.options_new_limit, limit)
        }
        Secondary(AnnotatedString(stringResource(R.string.options_new_about)))
    }
}

@Composable
internal fun Section(@StringRes title: Int, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        content()
    }
}

@Composable
internal fun <T> Choices(all: List<T>, selected: T, onSelect: (T) -> Unit, label: @Composable (T) -> String) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (choice in all) ChoiceButton(AnnotatedString(label(choice)), choice == selected, onSelect = { onSelect(choice) })
    }
}

@Composable
internal fun SwitchRow(@StringRes label: Int, isOn: Boolean, onChange: (Boolean) -> Unit) =
    SwitchRow(AnnotatedString(stringResource(label)), isOn, onChange)

@Composable
internal fun SwitchRow(label: AnnotatedString, isOn: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(isOn, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f))
        Switch(isOn, onCheckedChange = null)
    }
}

@Composable
private fun Secondary(text: AnnotatedString) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
