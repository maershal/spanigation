package io.github.maershal.spanigation.data.reminder

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import io.github.maershal.spanigation.MainActivity
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.reminder.Reminder
import io.github.maershal.spanigation.domain.reminder.ReminderAlarm
import java.time.Clock
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime

/** Uses an inexact alarm: it may come somewhat later, but needs no permission and spares the battery. */
class AndroidReminderAlarm(
    private val context: Context,
    private val clock: Clock,
    private val zone: () -> ZoneId,
) : ReminderAlarm {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val receiver = ComponentName(context, ReminderReceiver::class.java)

    override fun plan(reminder: Reminder) {
        // While the reminder is off, a restart of the phone must not start the app at all.
        context.packageManager.setComponentEnabledSetting(
            receiver,
            if (reminder.isOn) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
            PackageManager.DONT_KILL_APP,
        )
        val alarm = PendingIntent.getBroadcast(
            context, 0, Intent(ACTION_REMIND).setComponent(receiver),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (reminder.isOn) {
            createChannel()
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.next(now()).toInstant().toEpochMilli(), alarm)
        } else {
            alarms.cancel(alarm)
            hide()
        }
    }

    override fun show(answersToday: Int, dailyGoal: Int) {
        createChannel()
        val now = now()
        val text = if (answersToday == 0) {
            context.getString(R.string.reminder_no_answers, dailyGoal)
        } else {
            context.getString(R.string.goal_progress, answersToday, dailyGoal)
        }
        // The same intent as from the launcher, so an open round comes back instead of a second copy of the app.
        val open = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setClass(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        val notification: Notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_book)
            .setContentTitle(context.getString(R.string.reminder_notification))
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE))
            .setAutoCancel(true)
            // It speaks about today, so it must not stay until tomorrow.
            .setTimeoutAfter(Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay(now.zone)).toMillis())
            .build()
        notifications.notify(NOTIFICATION_ID, notification)
    }

    override fun hide() = notifications.cancel(NOTIFICATION_ID)

    override fun canNotify(): Boolean = notifications.areNotificationsEnabled() &&
        notifications.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

    /** Creating it again changes nothing that the owner has set in the system. */
    private fun createChannel() = notifications.createNotificationChannel(
        NotificationChannel(CHANNEL, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_DEFAULT),
    )

    private fun now(): ZonedDateTime = clock.instant().atZone(zone())

    companion object {
        const val ACTION_REMIND = "io.github.maershal.spanigation.REMIND"
        const val CHANNEL = "study_reminder"
        const val NOTIFICATION_ID = 1
    }
}
