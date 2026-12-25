package io.github.maershal.spanigation.reminder

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.maershal.spanigation.MemorySettings
import io.github.maershal.spanigation.data.reminder.AndroidReminderAlarm
import io.github.maershal.spanigation.data.reminder.ReminderReceiver
import io.github.maershal.spanigation.db.TestDatabase
import io.github.maershal.spanigation.domain.AppInfo
import io.github.maershal.spanigation.domain.library.StarterDeckState
import io.github.maershal.spanigation.domain.reminder.Reminder
import io.github.maershal.spanigation.ui.settings.SettingsActions
import io.github.maershal.spanigation.ui.settings.SettingsScreen
import io.github.maershal.spanigation.ui.settings.SettingsViewModel
import io.github.maershal.spanigation.ui.settings.rememberNotificationAccess
import io.github.maershal.spanigation.ui.theme.SpanigationTheme
import java.time.Clock
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The card in the settings with its view model, and the alarm and notification of the real system. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ReminderFlowTest {
    @get:Rule(order = 0)
    val db = TestDatabase()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val alarm = AndroidReminderAlarm(context, Clock.systemUTC(), ZoneId::systemDefault)
    private val settings = MemorySettings()
    private var canNotify = true
    private var visitsToSystem = 0

    @After
    fun forgetTheReminder() = alarm.plan(Reminder())

    @Test
    fun reminderIsOffUntilSwitchedOnAndKeepsTheChosenTime() {
        show()
        compose.onNode(isToggleable()).performScrollTo().assertIsOff()
        compose.onNodeWithText("Pora:", substring = true).assertDoesNotExist()
        compose.onNode(isToggleable()).performClick()
        tap("Pora: 19:00")
        val fields = compose.onAllNodes(hasSetTextAction())
        fields[0].performTextReplacement("07")
        fields[1].performTextReplacement("45")
        tap("Zapisz", scrolls = false)
        waitFor("Pora: 07:45")
        val chosen = Reminder(isOn = true, time = LocalTime.of(7, 45))
        assertEquals(chosen, settings.settings.value.reminder)
        compose.onNode(isToggleable()).performScrollTo().performClick()
        compose.waitUntil(TIMEOUT) { settings.settings.value.reminder == chosen.copy(isOn = false) }
    }

    @Test
    fun cancelledTimeChangesNothing() {
        settings.settings.update { it.copy(reminder = Reminder(isOn = true)) }
        show()
        tap("Pora: 19:00")
        compose.onAllNodes(hasSetTextAction())[0].performTextReplacement("07")
        tap("Anuluj", scrolls = false)
        waitFor("Pora: 19:00")
        assertEquals(Reminder(isOn = true), settings.settings.value.reminder)
    }

    @Test
    fun blockedNotificationsAreNamedAndLeadToTheSystem() {
        canNotify = false
        show()
        compose.onNodeWithText("Otwórz ustawienia powiadomień").assertDoesNotExist()
        compose.onNode(isToggleable()).performScrollTo().performClick()
        tap("Otwórz ustawienia powiadomień")
        assertEquals(1, visitsToSystem)
        compose.onNodeWithText("wyłączone w telefonie", substring = true).assertIsDisplayed()
    }

    @Test
    fun everyReturnToTheScreenAsksTheSystemAgain() {
        settings.settings.update { it.copy(reminder = Reminder(isOn = true)) }
        canNotify = false
        val phone = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        compose.runOnUiThread { phone.lifecycle.currentState = Lifecycle.State.RESUMED }
        show(owner = phone)
        for (isAllowed in listOf(true, false, true)) {
            waitFor("Pora: 19:00")
            compose.runOnUiThread { phone.lifecycle.currentState = Lifecycle.State.CREATED }
            canNotify = isAllowed
            compose.runOnUiThread { phone.lifecycle.currentState = Lifecycle.State.RESUMED }
            compose.waitUntil(TIMEOUT) {
                compose.onAllNodes(hasText("Otwórz ustawienia powiadomień")).fetchSemanticsNodes().isEmpty() == isAllowed
            }
        }
    }

    @Test
    fun failedSaveIsSaidAndTheSwitchStaysOff() {
        settings.failWrites = true
        show()
        compose.onNode(isToggleable()).performScrollTo().performClick()
        waitFor("Nie udało się zapisać przypomnienia. Zostało poprzednie ustawienie.")
        compose.onNode(isToggleable()).assertIsOff()
        settings.failWrites = false
        compose.onNode(isToggleable()).performClick()
        waitFor("Pora: 19:00")
        compose.onNode(isToggleable()).assertIsOn()
        compose.onNodeWithText("Nie udało się", substring = true).assertDoesNotExist()
    }

    @Test
    fun everythingFitsASmallScreenWithLargeText() {
        canNotify = false
        settings.settings.update { it.copy(reminder = Reminder(isOn = true)) }
        show(DeviceConfigurationOverride.ForcedSize(DpSize(320.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(2f))
        compose.onNodeWithText("Otwórz ustawienia powiadomień").performScrollTo().assertIsDisplayed()
        tap("Pora: 19:00")
        waitFor("Pora przypomnienia")
        compose.onNodeWithText("Zapisz").assertIsDisplayed()
        compose.onNodeWithText("Anuluj").assertIsDisplayed()
        assertEquals(2, compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetText)).fetchSemanticsNodes().size)
    }

    @Test
    fun alarmExistsOnlyWhileTheReminderIsOn() {
        alarm.plan(Reminder(isOn = true))
        assertNotNull(plannedAlarm())
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, receiverState())
        alarm.plan(Reminder(isOn = false))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, receiverState())
    }

    @Test
    fun notificationSpeaksAboutTodayAndDisappearsWhenHidden() {
        allowNotifications()
        assertTrue(alarm.canNotify())
        alarm.show(answersToday = 0, dailyGoal = 20)
        waitForNotification("Dzisiaj jeszcze bez odpowiedzi. Cel dzienny: 20.")
        alarm.show(answersToday = 5, dailyGoal = 20)
        waitForNotification("Dzisiaj: 5 z 20 odpowiedzi")
        val shown = checkNotNull(shownNotification())
        assertEquals("Pora na hiszpański", shown.extras.getString(Notification.EXTRA_TITLE))
        assertTrue(shown.timeoutAfter in 1..25 * 60 * 60 * 1000L)
        assertNotNull(shown.contentIntent)
        alarm.hide()
        compose.waitUntil(TIMEOUT) { shownNotification() == null }
        assertNull(shownNotification())
    }

    private fun show(configuration: DeviceConfigurationOverride? = null, owner: LifecycleOwner? = null) = compose.setContent {
        CompositionLocalProvider(LocalLifecycleOwner provides (owner ?: LocalLifecycleOwner.current)) {
            val model = viewModel {
                SettingsViewModel(
                    AppInfo("test", isTrialBuild = true), db.repository, MutableStateFlow(StarterDeckState.Ready(loadedNow = false)),
                    flowOf(emptyList()), settings,
                ) { canNotify }
            }
            rememberNotificationAccess(model::checkNotifications)
            val state by model.state.collectAsStateWithLifecycle()
            val actions = SettingsActions(onReminderChange = model::setReminder, onNotificationSettings = { visitsToSystem++ })
            DeviceConfigurationOverride(configuration ?: DeviceConfigurationOverride.FontScale(1f)) {
                SpanigationTheme(darkTheme = false) { SettingsScreen(state, actions, onBack = {}) }
            }
        }
    }

    private fun waitFor(text: String) =
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun tap(text: String, scrolls: Boolean = true) {
        waitFor(text)
        val node = compose.onNodeWithText(text)
        if (scrolls) node.performScrollTo()
        node.performClick()
    }

    private fun plannedAlarm(): PendingIntent? = PendingIntent.getBroadcast(
        context, 0,
        Intent(AndroidReminderAlarm.ACTION_REMIND).setComponent(ComponentName(context, ReminderReceiver::class.java)),
        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun receiverState() =
        context.packageManager.getComponentEnabledSetting(ComponentName(context, ReminderReceiver::class.java))

    private fun allowNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        InstrumentationRegistry.getInstrumentation().uiAutomation
            .grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun shownNotification(): Notification? =
        notifications.activeNotifications.find { it.id == AndroidReminderAlarm.NOTIFICATION_ID }?.notification

    /** The system posts and replaces notifications in the background, so the previous text may still be there for a while. */
    private fun waitForNotification(text: String) = compose.waitUntil("a notification that says: $text", SYSTEM_TIMEOUT) {
        shownNotification()?.extras?.getString(Notification.EXTRA_TEXT) == text
    }

    private companion object {
        const val TIMEOUT = 5_000L

        /** A busy emulator has been seen to stand still for more than five seconds. */
        const val SYSTEM_TIMEOUT = 20_000L
    }
}
