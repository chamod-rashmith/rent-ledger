package com.example

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppPreferences
import com.example.data.AppPreferencesRepository
import com.example.domain.CurrencyConfig
import com.example.domain.CurrencyFormat
import com.example.domain.LedgerDate
import com.example.notifications.LedgerNotificationHelper
import com.example.notifications.NotificationDigestBuilder
import com.example.notifications.RentReminderScheduler
import com.example.testutil.TestFixtures
import com.example.ui.ROUTE_ALERTS
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.RentLedgerTheme
import java.io.File
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Unit, Integration, and Robolectric Compose UI Test Suite for RentLedger's notification system:
 * [NotificationDigestBuilder], [RentReminderScheduler], [LedgerNotificationHelper],
 * DataStore notification preferences, and [SettingsScreen] notification controls.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class RentLedgerNotificationsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    @After
    fun tearDown() {
        CurrencyFormat.activeCurrency = CurrencyConfig.USD
    }

    private fun scrollLazyListToTag(tag: String) {
        composeTestRule.onAllNodes(hasScrollToNodeAction())
            .onFirst()
            .performScrollToNode(hasTestTag(tag))
        composeTestRule.waitForIdle()
    }

    /**
     * **What is tested:** [NotificationDigestBuilder.build] formatting of overdue/due-soon rent
     * alerts and expiring lease reminders with active currency (`LKR`) and category filters.
     *
     * **How it is tested:** Builds a seeded portfolio [com.example.ui.RentLedgerUiState] containing
     * both overdue rent and an expiring lease, invokes [NotificationDigestBuilder.build] with
     * `CurrencyConfig.LKR` and both categories enabled, then repeats with both category switches
     * disabled.
     *
     * **Expected result:** Enabled digest contains both `rentAlert` (formatted with `Rs.` and
     * tenant details) and `leaseAlert` (with expiring tenant name); disabling both category flags
     * returns an empty digest (`hasAny == false`).
     */
    @Test
    fun notificationDigestBuilder_formatsOverdueDueSoonAndLeaseAlertsWithActiveCurrency() {
        val today = LedgerDate(2026, 6, 15)
        val uiState = TestFixtures.buildUiState(
            today = today,
            preferences = AppPreferences(
                currency = CurrencyConfig.LKR,
                notificationsEnabled = true,
                notifyOverdueRent = true,
                notifyExpiringLeases = true,
            ),
        )

        val digest = NotificationDigestBuilder.build(
            overdueAlerts = uiState.overdueAlerts,
            expiringLeaseAlerts = uiState.expiringLeaseAlerts,
            preferences = uiState.preferences,
            locale = Locale.US,
        )

        assertTrue(digest.hasAny)
        val rentAlert = digest.rentAlert
        val leaseAlert = digest.leaseAlert
        assertNotNull(rentAlert)
        assertNotNull(leaseAlert)
        assertTrue(rentAlert!!.summary.contains("Rs."))
        assertTrue(rentAlert.lines.isNotEmpty())
        assertTrue(leaseAlert!!.title.contains("lease", ignoreCase = true))
        assertTrue(leaseAlert.lines.any { it.contains("Nimal Perera") })

        val muted = NotificationDigestBuilder.build(
            overdueAlerts = uiState.overdueAlerts,
            expiringLeaseAlerts = uiState.expiringLeaseAlerts,
            preferences = uiState.preferences.copy(
                notifyOverdueRent = false,
                notifyExpiringLeases = false,
            ),
            locale = Locale.US,
        )
        assertFalse(muted.hasAny)
        assertNull(muted.rentAlert)
        assertNull(muted.leaseAlert)
    }

    /**
     * **What is tested:** [RentReminderScheduler.computeInitialDelayMillis] daily schedule delay
     * computation for same-day future targets and next-day rollovers.
     *
     * **How it is tested:** Constructs deterministic UTC timestamps at `07:30` and `10:00` and
     * computes delays to `09:00` using [TimeZone.getTimeZone] (`UTC`).
     *
     * **Expected result:** At `07:30`, delay is exactly `90 minutes`; at `10:00`, delay rolls over
     * cleanly to tomorrow's `09:00` (`23 hours`).
     */
    @Test
    fun rentReminderScheduler_computesPositiveDelayForSameDayAndNextDayRollover() {
        val utc = TimeZone.getTimeZone("UTC")
        val morning0730 = Calendar.getInstance(utc).apply {
            set(2026, Calendar.JUNE, 15, 7, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val morning1000 = Calendar.getInstance(utc).apply {
            set(2026, Calendar.JUNE, 15, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val sameDayDelay = RentReminderScheduler.computeInitialDelayMillis(
            nowMillis = morning0730,
            targetHour = 9,
            timeZone = utc,
        )
        val nextDayDelay = RentReminderScheduler.computeInitialDelayMillis(
            nowMillis = morning1000,
            targetHour = 9,
            timeZone = utc,
        )

        assertEquals(TimeUnit.MINUTES.toMillis(90), sameDayDelay)
        assertEquals(TimeUnit.HOURS.toMillis(23), nextDayDelay)
    }

    /**
     * **What is tested:** [LedgerNotificationHelper] channel registration, notification posting,
     * and deep-link `PendingIntent` routing to `ROUTE_ALERTS` under Robolectric.
     *
     * **How it is tested:** Grants `POST_NOTIFICATIONS` on the Robolectric [Application], ensures
     * notification channels are registered, posts a seeded [com.example.notifications.LedgerNotificationDigest]
     * and sample test notification, and inspects [NotificationManager] shadows and intent extras.
     *
     * **Expected result:** Both `CHANNEL_RENT_ALERTS` and `CHANNEL_LEASE_ALERTS` channels exist,
     * 2 digest notifications plus 1 test notification are posted, and the notification tap intent
     * targets [MainActivity] with `EXTRA_START_DESTINATION == ROUTE_ALERTS`.
     */
    @Test
    fun notificationHelper_createsChannelsPostsDigestAndRoutesTapToAlerts() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        LedgerNotificationHelper.ensureNotificationChannels(app)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelIds = nm.notificationChannels.map { it.id }
        assertTrue(LedgerNotificationHelper.CHANNEL_RENT_ALERTS in channelIds)
        assertTrue(LedgerNotificationHelper.CHANNEL_LEASE_ALERTS in channelIds)

        val uiState = TestFixtures.buildUiState(
            today = LedgerDate(2026, 6, 15),
            preferences = AppPreferences(notificationsEnabled = true),
        )
        val digest = NotificationDigestBuilder.build(
            overdueAlerts = uiState.overdueAlerts,
            expiringLeaseAlerts = uiState.expiringLeaseAlerts,
            preferences = uiState.preferences,
            locale = Locale.US,
        )

        val posted = LedgerNotificationHelper.postLedgerDigest(app, digest)
        assertEquals(2, posted)

        val testPosted = LedgerNotificationHelper.postTestNotification(app, CurrencyConfig.LKR)
        assertTrue(testPosted)

        val shadowNm = shadowOf(nm)
        val rentNotif = shadowNm.getNotification(LedgerNotificationHelper.NOTIFICATION_ID_RENT)
        val leaseNotif = shadowNm.getNotification(LedgerNotificationHelper.NOTIFICATION_ID_LEASE)
        val testNotif = shadowNm.getNotification(LedgerNotificationHelper.NOTIFICATION_ID_TEST)
        assertNotNull(rentNotif)
        assertNotNull(leaseNotif)
        assertNotNull(testNotif)

        val savedIntent = shadowOf(rentNotif.contentIntent).savedIntent
        assertEquals(MainActivity::class.java.name, savedIntent.component?.className)
        assertEquals(
            ROUTE_ALERTS,
            savedIntent.getStringExtra(LedgerNotificationHelper.EXTRA_START_DESTINATION),
        )
    }

    /**
     * **What is tested:** Real Jetpack DataStore persistence, validation clamping, and reset of
     * notification preferences in [AppPreferencesRepository].
     *
     * **How it is tested:** Creates an isolated DataStore file in [tempFolder], writes all 4
     * notification preferences including an out-of-range reminder hour (`25`), reads them back,
     * and calls `resetDefaults()`.
     *
     * **Expected result:** Valid flags and `reminderHour = 18` persist accurately, invalid hour
     * `25` clamps safely to `9` (`DEFAULT_REMINDER_HOUR`), and `resetDefaults()` restores
     * `notificationsEnabled = false`.
     */
    @Test
    fun notificationPreferences_persistRoundTripAndClampInvalidReminderHour() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempFolder.root, "notif_prefs.preferences_pb") },
        )
        val repo = AppPreferencesRepository(dataStore)

        val initial = repo.preferencesFlow.first()
        assertFalse(initial.notificationsEnabled)
        assertTrue(initial.notifyOverdueRent)
        assertTrue(initial.notifyExpiringLeases)
        assertEquals(9, initial.reminderHour)

        repo.setNotificationsEnabled(true)
        repo.setNotifyOverdueRent(false)
        repo.setNotifyExpiringLeases(true)
        repo.setReminderHour(18)

        val updated = repo.preferencesFlow.first()
        assertTrue(updated.notificationsEnabled)
        assertFalse(updated.notifyOverdueRent)
        assertTrue(updated.notifyExpiringLeases)
        assertEquals(18, updated.reminderHour)

        repo.setReminderHour(25)
        assertEquals(AppPreferences.DEFAULT_REMINDER_HOUR, repo.preferencesFlow.first().reminderHour)

        repo.resetDefaults()
        val reset = repo.preferencesFlow.first()
        assertFalse(reset.notificationsEnabled)
        assertTrue(reset.notifyOverdueRent)
        assertEquals(9, reset.reminderHour)
    }

    /**
     * **What is tested:** [SettingsScreen] Notifications & Reminders card interactive controls
     * (master toggle, category switches, daily reminder time buttons, and test notification CTA).
     *
     * **How it is tested:** Grants `POST_NOTIFICATIONS` in Robolectric, renders [SettingsScreen]
     * with stateful [AppPreferences], scrolls to `settings_notifications_switch`, enables daily
     * reminders, toggles the overdue rent switch, selects `6:00 PM` (`18`), and taps
     * `settings_send_test_notification_button`.
     *
     * **Expected result:** `notificationsEnabled` becomes `true`, sub-controls reveal and update
     * `notifyOverdueRent = false` and `reminderHour = 18`, and tapping the test notification button
     * emits `"Test notification sent"` and posts `NOTIFICATION_ID_TEST`.
     */
    @Test
    fun settingsScreen_notificationControlsUpdateSwitchesReminderTimeAndSendTest() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        var prefs by mutableStateOf(AppPreferences())
        val messages = mutableListOf<String>()

        composeTestRule.setContent {
            RentLedgerTheme {
                SettingsScreen(
                    preferences = prefs,
                    onBack = {},
                    onSelectThemeMode = {},
                    onToggleDynamicColor = {},
                    onSelectCurrency = {},
                    onSelectDefaultPaymentMethod = {},
                    onSelectDueSoonDays = {},
                    onSelectLeaseExpiryDays = {},
                    onSelectDefaultExportFormat = {},
                    onToggleNotificationsEnabled = { prefs = prefs.copy(notificationsEnabled = it) },
                    onToggleNotifyOverdueRent = { prefs = prefs.copy(notifyOverdueRent = it) },
                    onToggleNotifyExpiringLeases = { prefs = prefs.copy(notifyExpiringLeases = it) },
                    onSelectReminderHour = { prefs = prefs.copy(reminderHour = it) },
                    onResetDefaults = { prefs = AppPreferences() },
                    onShowMessage = { messages.add(it) },
                )
            }
        }
        composeTestRule.waitForIdle()

        scrollLazyListToTag("settings_notifications_switch")
        composeTestRule.onNodeWithTag("settings_notifications_switch").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(prefs.notificationsEnabled)

        scrollLazyListToTag("settings_notify_overdue_switch")
        composeTestRule.onNodeWithTag("settings_notify_overdue_switch").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertFalse(prefs.notifyOverdueRent)

        scrollLazyListToTag("settings_reminder_hour_18")
        composeTestRule.onNodeWithTag("settings_reminder_hour_18").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(18, prefs.reminderHour)

        scrollLazyListToTag("settings_send_test_notification_button")
        composeTestRule.onNodeWithTag("settings_send_test_notification_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertTrue(messages.any { it.contains("Test notification sent", ignoreCase = true) })
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertNotNull(shadowOf(nm).getNotification(LedgerNotificationHelper.NOTIFICATION_ID_TEST))
    }
}
