package io.github.maershal.spanigation.domain.reminder

import io.github.maershal.spanigation.domain.settings.Settings
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** The chosen [time] is kept while the reminder is off. */
data class Reminder(val isOn: Boolean = false, val time: LocalTime = LocalTime.of(19, 0)) {
    /**
     * Always later than [now], so a reminder that has just been shown leads to the next day. A time that a day
     * skips when the clocks go forward moves by the length of the gap.
     */
    fun next(now: ZonedDateTime): ZonedDateTime =
        generateSequence(now.toLocalDate()) { it.plusDays(1) }.map { it.atTime(time).atZone(now.zone) }.first { it > now }
}

/** What the phone does for the reminder. */
interface ReminderAlarm {
    /** Replaces the previous plan. A [reminder] that is off leaves none. */
    fun plan(reminder: Reminder)

    fun show(answersToday: Int, dailyGoal: Int)

    fun hide()

    /** False when the owner has not allowed notifications or has switched them off in the system. */
    fun canNotify(): Boolean
}

/** Decides whether the owner is reminded. [isInUse] says whether the app is on the screen right now. */
class DailyReminder(
    private val settings: Flow<Settings>,
    private val answersToday: Flow<Int>,
    private val alarm: ReminderAlarm,
    private val isInUse: () -> Boolean,
) {
    /** Plans again after every change of the choice, and once at the start, because the system may have lost the plan. */
    suspend fun keepPlanned() = settings.map { it.reminder }.distinctUntilChanged().collect(alarm::plan)

    /** After a restart of the phone or a change of its clock. */
    suspend fun planAgain() = alarm.plan(settings.first().reminder)

    /** Call it when the planned moment comes. The next day is planned first, so no trouble with today can stop it. */
    suspend fun onTime() {
        val stored = settings.first()
        alarm.plan(stored.reminder)
        if (!stored.reminder.isOn || isInUse()) return
        val answers = answersToday.first()
        if (answers < stored.dailyGoal) alarm.show(answers, stored.dailyGoal)
    }
}
