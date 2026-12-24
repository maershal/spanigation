package io.github.maershal.spanigation.reminder

import io.github.maershal.spanigation.domain.reminder.DailyReminder
import io.github.maershal.spanigation.domain.reminder.Reminder
import io.github.maershal.spanigation.domain.reminder.ReminderAlarm
import io.github.maershal.spanigation.domain.settings.Settings
import java.io.IOException
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DailyReminderTest {
    private val evening = Reminder(isOn = true, time = LocalTime.of(19, 0))
    private val alarm = FakeAlarm()

    @Test
    fun nextReminderIsTodayOnlyBeforeItsTime() {
        assertEquals(at("2026-12-24T19:00+01:00"), evening.next(at("2026-12-24T18:59:59+01:00")))
        assertEquals(at("2026-12-25T19:00+01:00"), evening.next(at("2026-12-24T19:00+01:00")))
        assertEquals(at("2027-01-01T19:00+01:00"), evening.next(at("2026-12-31T23:30+01:00")))
    }

    @Test
    fun reminderKeepsItsLocalTimeWhenTheClocksChange() {
        assertEquals(at("2027-03-28T19:00+02:00"), evening.next(at("2027-03-27T20:00+01:00")))
        assertEquals(at("2027-10-31T19:00+01:00"), evening.next(at("2027-10-30T20:00+02:00")))
    }

    @Test
    fun hourSkippedOrRepeatedInTheNightGivesOneReminder() {
        val night = Reminder(isOn = true, time = LocalTime.of(2, 30))
        val spring = night.next(at("2027-03-27T12:00+01:00"))
        assertEquals(at("2027-03-28T03:30+02:00"), spring)
        assertEquals(at("2027-03-29T02:30+02:00"), night.next(spring))
        val autumn = night.next(at("2027-10-30T12:00+02:00"))
        assertEquals(at("2027-10-31T02:30+02:00"), autumn)
        assertEquals(at("2027-11-01T02:30+01:00"), night.next(autumn))
    }

    @Test
    fun remindsUntilTheDailyGoalIsReached() {
        assertEquals(listOf(0 to 20), shownWith(answers = flowOf(0)))
        assertEquals(listOf(19 to 20), shownWith(answers = flowOf(19)))
        assertEquals(emptyList<Pair<Int, Int>>(), shownWith(answers = flowOf(20)))
    }

    @Test
    fun staysQuietWhenSwitchedOffOrWhenTheAppIsInUse() {
        assertEquals(emptyList<Pair<Int, Int>>(), shownWith(reminder = evening.copy(isOn = false)))
        assertEquals(emptyList<Pair<Int, Int>>(), shownWith(isInUse = true))
    }

    @Test
    fun nextDayIsPlannedEvenWhenAnswersCannotBeRead() {
        assertThrows(IOException::class.java) { shownWith(answers = flow { throw IOException("test") }) }
        assertEquals(listOf(evening), alarm.plans)
    }

    @Test
    fun onlyAChangeOfTheReminderPlansItAgain() = runBlocking {
        val later = evening.copy(time = LocalTime.of(21, 15))
        val stored = flowOf(
            Settings(reminder = evening), Settings(reminder = evening, dailyGoal = 50), Settings(reminder = later), Settings(),
        )
        DailyReminder(stored, flowOf(0), alarm) { false }.keepPlanned()
        assertEquals(listOf(evening, later, Reminder()), alarm.plans)
    }

    private fun shownWith(
        answers: Flow<Int> = flowOf(0),
        reminder: Reminder = evening,
        isInUse: Boolean = false,
    ): List<Pair<Int, Int>> = runBlocking {
        alarm.shown.clear()
        DailyReminder(flowOf(Settings(reminder = reminder)), answers, alarm) { isInUse }.onTime()
        alarm.shown.toList()
    }

    /** In Poland, which has the same rules for summer time as Spain. */
    private fun at(time: String): ZonedDateTime =
        ZonedDateTime.parse(time).withZoneSameInstant(ZoneId.of("Europe/Warsaw"))

    private class FakeAlarm : ReminderAlarm {
        val plans = mutableListOf<Reminder>()
        val shown = mutableListOf<Pair<Int, Int>>()

        override fun plan(reminder: Reminder) {
            plans += reminder
        }

        override fun show(answersToday: Int, dailyGoal: Int) {
            shown += answersToday to dailyGoal
        }

        override fun hide() = Unit

        override fun canNotify() = true
    }
}
