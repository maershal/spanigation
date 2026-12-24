package io.github.maershal.spanigation.ui.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.reminder.Reminder
import io.github.maershal.spanigation.ui.InfoCard
import io.github.maershal.spanigation.ui.SideButton
import io.github.maershal.spanigation.ui.practice.SwitchRow
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
internal fun ReminderCard(state: ReminderState, onChange: (Reminder) -> Unit, onNotificationSettings: () -> Unit) {
    val reminder = state.reminder
    var isChoosingTime by rememberSaveable { mutableStateOf(false) }
    InfoCard(title = stringResource(R.string.reminder_title)) {
        SwitchRow(R.string.reminder_switch, reminder.isOn) { onChange(reminder.copy(isOn = it)) }
        Text(
            text = stringResource(R.string.reminder_about),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.saveFailed) Problem(R.string.reminder_save_failed)
        if (reminder.isOn) {
            SideButton(
                text = stringResource(R.string.reminder_time, reminder.time.format(TIME)),
                onClick = { isChoosingTime = true },
            )
            if (state.isBlocked) {
                Problem(R.string.reminder_blocked)
                SideButton(stringResource(R.string.reminder_system), onNotificationSettings)
            }
        }
    }
    if (isChoosingTime) {
        TimeDialog(
            initial = reminder.time,
            onChoose = {
                isChoosingTime = false
                onChange(reminder.copy(time = it))
            },
            onClose = { isChoosingTime = false },
        )
    }
}

@Composable
private fun Problem(text: Int) = Text(
    text = stringResource(text),
    color = MaterialTheme.colorScheme.error,
    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
)

/** Two fields instead of a clock face, which would not fit a small screen with large text. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initial: LocalTime, onChoose: (LocalTime) -> Unit, onClose: () -> Unit) {
    val time = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.reminder_time_title)) },
        text = {
            Box(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), Alignment.Center) {
                // The usual colour of the other field is the same as the dialog here.
                TimeInput(time, colors = TimePickerDefaults.colors(timeSelectorUnselectedContainerColor = MaterialTheme.colorScheme.background))
            }
        },
        confirmButton = {
            TextButton({ onChoose(LocalTime.of(time.hour, time.minute)) }) { Text(stringResource(R.string.reminder_time_save)) }
        },
        dismissButton = { TextButton(onClose) { Text(stringResource(R.string.reminder_time_cancel)) } },
    )
}

private val TIME = DateTimeFormatter.ofPattern("HH:mm")

/** The two ways to let the app show notifications. */
internal class NotificationAccess(val ask: () -> Unit, val openSettings: () -> Unit)

/** [onReturn] runs after every return to the screen, also from the question of the system or from its settings. */
@Composable
internal fun rememberNotificationAccess(onReturn: () -> Unit): NotificationAccess {
    val context = LocalContext.current
    val question = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onReturn() }
    LifecycleResumeEffect(Unit) {
        onReturn()
        onPauseOrDispose { }
    }
    return remember(context, question) {
        NotificationAccess(
            // Older phones allow notifications from the start and have nothing to ask about.
            ask = { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) question.launch(Manifest.permission.POST_NOTIFICATIONS) },
            openSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                )
            },
        )
    }
}
