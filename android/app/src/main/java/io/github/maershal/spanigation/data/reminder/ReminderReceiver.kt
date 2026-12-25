package io.github.maershal.spanigation.data.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import io.github.maershal.spanigation.SpanigationApplication
import io.github.maershal.spanigation.domain.backup.StartupRestoreState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Hears the alarm, and the system events after which it has to be planned again. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as SpanigationApplication).container
        val isTime = intent.action == AndroidReminderAlarm.ACTION_REMIND
        val pending = goAsync()
        container.storageScope.launch {
            try {
                // The stored reminder may still be the one from before a restore. The next start plans it again.
                if (container.awaitStartupRestore() == StartupRestoreState.FAILED) return@launch
                if (isTime) container.reminder.onTime() else container.reminder.planAgain()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // One missed reminder is better than a crash in the background.
                Log.e("Reminder", "Not shown: ${e.javaClass.simpleName}")
            } finally {
                pending.finish()
            }
        }
    }
}
