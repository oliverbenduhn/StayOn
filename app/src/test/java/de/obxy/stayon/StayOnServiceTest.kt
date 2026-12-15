package de.obxy.stayon

import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.pm.ServiceInfo
import android.graphics.Insets
import android.graphics.Rect
import android.os.Build
import android.os.Looper
import android.os.PowerManager
import android.service.quicksettings.Tile
import android.view.View
import android.view.WindowInsets
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowPowerManager
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "de-rDE")
@LooperMode(LooperMode.Mode.PAUSED)
class StayOnServiceTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()
    private val mainLooper get() = shadowOf(Looper.getMainLooper())
    private val alarms get() = shadowOf(app.getSystemService(AlarmManager::class.java))
    private val notifications get() = app.getSystemService(NotificationManager::class.java)
    private lateinit var settings: StayOnSettings
    private lateinit var serviceController: ServiceController<StayOnService>
    private lateinit var tile: StayOnTileService
    private val service get() = serviceController.get()

    @Before
    fun setUp() {
        settings = StayOnSettings(app)
        serviceController = Robolectric.buildService(StayOnService::class.java).create()
        tile = Robolectric.buildService(StayOnTileService::class.java).create().get()
        tile.onStartListening()
    }

    @After
    fun tearDown() {
        tile.onStopListening()
        serviceController.destroy()
        mainLooper.idle()
    }

    @Test
    @Config(qualifiers = "en-w360dp-h800dp-mdpi")
    fun keyboardFocusWrappingFromPrivacyRevealsEndSessionAboveSystemBars() {
        settings.tileAdditionConfirmed = true
        settings.durationMinutes = 15
        startSession()
        Robolectric.buildActivity(SettingsActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            val page = activity.findViewById<ScrollView>(R.id.settings_content)
            // Model a display cutout and three-button navigation in the edge-to-edge window.
            page.dispatchApplyWindowInsets(
                WindowInsets.Builder().setInsets(WindowInsets.Type.systemBars(), Insets.of(0, 68, 0, 48)).build()
            )
            mainLooper.idleFor(Duration.ofMillis(100))
            val privacy = activity.findViewById<View>(R.id.privacy)
            val end = activity.findViewById<View>(R.id.end_session)
            assertTrue(privacy.requestFocus())
            page.scrollTo(0, page.getChildAt(0).height)
            assertTrue(end.requestFocus(View.FOCUS_FORWARD))
            mainLooper.idleFor(Duration.ofSeconds(2))
            assertTrue(end.isFocused)
            val visible = Rect()
            assertTrue(end.getLocalVisibleRect(visible))
            assertEquals(end.height, visible.height())
        }
    }

    @Test
    fun restoringLimitAfterSleepCountsFromOriginalStart() {
        startSession()
        assertNull(requireNotNull(StayOnService.currentSession()).remainingMillis)
        ShadowSystemClock.simulateDeepSleep(Duration.ofMinutes(10))
        settings.durationMinutes = 15
        val session = requireNotNull(StayOnService.currentSession())
        assertEquals(900_000L, session.totalMillis)
        assertEquals(300_000L, session.remainingMillis)
    }

    @Test
    fun expiredSessionHasNoDeadlineOrAlarm() {
        startSession()
        assertNull(requireNotNull(StayOnService.currentSession()).deadline)
        settings.durationMinutes = 15
        assertNotNull(StayOnService.currentSession()?.deadline)
        ShadowSystemClock.simulateDeepSleep(Duration.ofMinutes(15))
        assertNull(StayOnService.currentSession())
        assertNull(alarms.peekNextScheduledAlarm())
        mainLooper.idle()
        assertEquals(Tile.STATE_INACTIVE, tile.qsTile.state)
        assertEquals(StayOnService.EndReason.EXPIRED, StayOnService.lastEndReason)
    }

    @Test
    fun destroyingAnActiveServiceStillReleasesSessionResources() {
        settings.durationMinutes = 15
        startSession()
        val lock = requireNotNull(ShadowPowerManager.getLatestWakeLock())
        serviceController.destroy()
        serviceController = Robolectric.buildService(StayOnService::class.java).create()
        mainLooper.idle()
        assertFalse(lock.isHeld)
        assertNull(StayOnService.currentSession())
        assertNull(alarms.peekNextScheduledAlarm())
        assertNull(currentNotification())
        assertEquals(Tile.STATE_INACTIVE, tile.qsTile.state)
        assertEquals(StayOnService.EndReason.SYSTEM, StayOnService.lastEndReason)
    }

    @Test
    fun durationSelectionUpdatesVisibleSessionAndHandlesImmediateExpiry() {
        startSession()
        mainLooper.idle()
        Robolectric.buildActivity(SettingsActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            val detail = activity.findViewById<TextView>(R.id.session_detail)
            val group = activity.findViewById<RadioGroup>(R.id.duration_value)
            assertEquals("Unbegrenzt", detail.text.toString())
            assertEquals(View.GONE, activity.findViewById<View>(R.id.session_progress).visibility)
            group.findViewWithTag<View>(30).performClick()
            mainLooper.idle()
            assertEquals("30:00", detail.text.toString())
            ShadowSystemClock.simulateDeepSleep(Duration.ofMinutes(16))
            group.findViewWithTag<View>(15).performClick()
            mainLooper.idle()
            assertEquals("Zeit abgelaufen", activity.findViewById<TextView>(R.id.session_state).text.toString())
            assertEquals(View.GONE, detail.visibility)
            assertEquals(View.GONE, activity.findViewById<View>(R.id.end_session).visibility)
        }
    }

    @Test
    fun wakingShowsFractionSinceStartAndReportsHowSessionEnded() {
        settings.durationMinutes = 120
        settings.stopOnScreenOff = false
        startSession()
        mainLooper.idle()
        Robolectric.buildActivity(SettingsActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            val detail = activity.findViewById<TextView>(R.id.session_detail)
            val state = activity.findViewById<TextView>(R.id.session_state)
            val progress = activity.findViewById<android.widget.ProgressBar>(R.id.session_progress)
            assertEquals("02:00:00", detail.text.toString())
            controller.pause()
            ShadowSystemClock.simulateDeepSleep(Duration.ofHours(1))
            controller.resume()
            assertEquals("01:00:00", detail.text.toString())
            assertEquals(0.5, progress.progress.toDouble() / progress.max, 0.001)
            val spoken = activity.findViewById<View>(R.id.session_time_accessibility)
            assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO, detail.importantForAccessibility)
            assertEquals("1 Stunde verbleibend", spoken.createAccessibilityNodeInfo().contentDescription)
            shadowOf(activity.getSystemService(android.view.accessibility.AccessibilityManager::class.java)).setEnabled(true)
            spoken.accessibilityDelegate.sendAccessibilityEventUnchecked(spoken, android.view.accessibility.AccessibilityEvent(
                android.view.accessibility.AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED
            ))
            mainLooper.idleFor(Duration.ofSeconds(1))
            assertEquals("59:59", detail.text.toString())
            assertEquals("1 Stunde verbleibend", spoken.createAccessibilityNodeInfo().contentDescription)
            spoken.accessibilityDelegate.sendAccessibilityEventUnchecked(spoken, android.view.accessibility.AccessibilityEvent(
                android.view.accessibility.AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED
            ))
            val refreshedLabel = spoken.createAccessibilityNodeInfo().contentDescription.toString()
            assertTrue(refreshedLabel.contains("59 Minuten"))
            assertTrue(refreshedLabel.contains("59 Sekunden"))
            activity.findViewById<View>(R.id.end_session).performClick()
            mainLooper.idle()
            assertEquals(View.GONE, progress.visibility)
            assertEquals("In der App beendet", state.text.toString())
            StayOnService.reportStartFailure()
            assertTrue(state.text.contains("Kachel"))
            assertEquals(View.GONE, activity.findViewById<View>(R.id.end_session).visibility)
        }
    }

    @Test
    fun cupChangesWithSessionAndOnlyExplicitAppEndRequestsFeedback() {
        startSession()
        mainLooper.idle()
        Robolectric.buildActivity(SettingsActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            val cup = activity.findViewById<android.widget.ImageView>(R.id.mascot)
            val end = activity.findViewById<View>(R.id.end_session)
            val activeCup = cup.drawable
            end.performClick()
            mainLooper.idle()
            assertEquals(android.view.HapticFeedbackConstants.CONFIRM, shadowOf(end).lastHapticFeedbackPerformed())
            assertTrue(cup.drawable !== activeCup)
            assertEquals(R.drawable.mascot_inactive, shadowOf(cup.drawable).createdFromResId)
            StayOnService.reportStartFailure()
            assertEquals(R.drawable.mascot_error, shadowOf(cup.drawable).createdFromResId)
        }
    }

    @Test
    fun tileShowsCoffeeAndSessionStatus() {
        assertEquals("Bildschirm an", tile.qsTile.label)
        assertEquals("Inaktiv", tile.qsTile.subtitle)
        assertEquals(R.drawable.ic_coffee_cold, tile.qsTile.icon.resId)

        startSession()
        assertEquals("Aktiv", tile.qsTile.subtitle)
        assertEquals(R.drawable.ic_coffee_hot, tile.qsTile.icon.resId)

        tile.onClick()
        mainLooper.idle()
        assertEquals("Inaktiv", tile.qsTile.subtitle)
        assertEquals(R.drawable.ic_coffee_cold, tile.qsTile.icon.resId)
        assertEquals(StayOnService.EndReason.TILE, StayOnService.lastEndReason)
    }

    @Test
    fun twoTileTapsQueuedBeforeDeliveryStartAndThenEndTheSession() {
        settings.durationMinutes = 15
        tile.onClick()
        tile.onClick()

        val firstTap = requireNotNull(shadowOf(app).nextStartedService)
        val secondTap = requireNotNull(shadowOf(app).nextStartedService)
        assertEquals(Tile.STATE_INACTIVE, tile.qsTile.state)
        assertEquals(Service.START_NOT_STICKY, service.onStartCommand(firstTap, 0, 1))
        assertEquals(Tile.STATE_ACTIVE, tile.qsTile.state)
        val wakeLock = requireNotNull(ShadowPowerManager.getLatestWakeLock())
        assertTrue(wakeLock.isHeld)
        assertNotNull(alarms.peekNextScheduledAlarm())
        assertNotNull(currentNotification())

        service.onStartCommand(secondTap, 0, 2)
        mainLooper.idle()

        assertEquals(Tile.STATE_INACTIVE, tile.qsTile.state)
        assertFalse(wakeLock.isHeld)
        assertNull(alarms.peekNextScheduledAlarm())
        assertNull(currentNotification())
        assertEquals(StayOnService.EndReason.TILE, StayOnService.lastEndReason)
    }

    @Test
    fun stateQueryAtDeadlineEndsSessionBeforeDeferredAlarmAndRefreshesTileAsynchronously() {
        settings.durationMinutes = 15
        startSession()
        ShadowSystemClock.simulateDeepSleep(Duration.ofMinutes(15).minusMillis(1))

        assertTrue(StayOnService.isActive())
        assertEquals(Tile.STATE_ACTIVE, tile.qsTile.state)
        ShadowSystemClock.simulateDeepSleep(Duration.ofMillis(1))

        assertFalse(StayOnService.isActive())
        assertEquals(Tile.STATE_ACTIVE, tile.qsTile.state)
        mainLooper.idle()
        assertEquals(Tile.STATE_INACTIVE, tile.qsTile.state)
        assertNull(alarms.peekNextScheduledAlarm())
        assertEquals(StayOnService.EndReason.EXPIRED, StayOnService.lastEndReason)
    }

    @Test
    fun tileTapAtDeadlineReleasesOldLockAndQueuesANewSession() {
        settings.durationMinutes = 15
        startSession()
        val oldLock = requireNotNull(ShadowPowerManager.getLatestWakeLock())
        ShadowSystemClock.simulateDeepSleep(Duration.ofMinutes(15))

        tile.onClick()

        assertFalse(oldLock.isHeld)
        assertNull(currentNotification())
        val toggle = requireNotNull(shadowOf(app).nextStartedService)
        service.onStartCommand(toggle, 0, 2)
        mainLooper.idle()
        assertEquals(Tile.STATE_ACTIVE, tile.qsTile.state)
        assertTrue(requireNotNull(ShadowPowerManager.getLatestWakeLock()).isHeld)
        assertNull(StayOnService.lastEndReason)
    }

    @Test
    fun appCanRestartAfterScreenOffOnceTileIsReady() {
        settings.tileAdditionConfirmed = false
        Robolectric.buildActivity(SettingsActivity::class.java).setup().use { controller ->
            val start = controller.get().findViewById<View>(R.id.start_session)
            assertEquals(View.GONE, start.visibility)
            settings.tileAdditionConfirmed = true
            mainLooper.idle()
            assertEquals(View.VISIBLE, start.visibility)

            repeat(2) { start.performClick() }
            repeat(2) { index ->
                service.onStartCommand(requireNotNull(shadowOf(app).nextStartedService), 0, index + 1)
            }
            mainLooper.idle()
            assertTrue(StayOnService.isActive())
            assertEquals(View.GONE, start.visibility)
            changeScreenState(false)
            assertFalse(StayOnService.isActive())
            assertEquals(StayOnService.EndReason.SCREEN_OFF, StayOnService.lastEndReason)
            changeScreenState(true)
            assertEquals(View.VISIBLE, start.visibility)
            start.performClick()
            service.onStartCommand(requireNotNull(shadowOf(app).nextStartedService), 0, 3)
            assertTrue(StayOnService.isActive())
        }
    }

    @Test
    fun countdownShowsSecondsAndDisappearsAtExpiry() {
        settings.durationMinutes = 15
        startSession()
        mainLooper.idle()
        ShadowSystemClock.simulateDeepSleep(Duration.ofMinutes(14).minusSeconds(1))

        Robolectric.buildActivity(SettingsActivity::class.java).setup().use { controller ->
            val detail = controller.get().findViewById<TextView>(R.id.session_detail)
            assertEquals("01:01", detail.text.toString())
            mainLooper.idleFor(Duration.ofSeconds(1))
            assertEquals("01:00", detail.text.toString())
            mainLooper.idleFor(Duration.ofMinutes(1))
            assertEquals(View.GONE, detail.visibility)
        }
    }

    @Test
    fun reopeningQuickSettingsAfterDeadlineDisplaysAnInactiveTile() {
        settings.durationMinutes = 15
        startSession()
        tile.onStopListening()
        ShadowSystemClock.simulateDeepSleep(Duration.ofMinutes(16))

        tile.onStartListening()

        assertEquals(Tile.STATE_INACTIVE, tile.qsTile.state)
        assertNull(currentNotification())
    }

    @Test
    fun shorteningTheDurationCountsFromTheOriginalStart() {
        settings.durationMinutes = 30
        startSession()
        mainLooper.idleFor(Duration.ofMinutes(10))

        settings.durationMinutes = 15
        mainLooper.idleFor(Duration.ofMinutes(5).minusMillis(1))
        assertEquals(Tile.STATE_ACTIVE, tile.qsTile.state)

        mainLooper.idleFor(Duration.ofMillis(1))
        assertEquals(Tile.STATE_INACTIVE, tile.qsTile.state)
    }

    @Test
    fun shorteningToAnAlreadyReachedDeadlineStopsTheSessionImmediately() {
        settings.durationMinutes = 30
        startSession()
        mainLooper.idleFor(Duration.ofMinutes(15))

        settings.durationMinutes = 15

        assertNull(currentNotification())
        assertNull(alarms.peekNextScheduledAlarm())
        assertEquals(StayOnService.EndReason.EXPIRED, StayOnService.lastEndReason)
    }

    @Test
    fun extendingTheDurationReplacesThePreviousDeadline() {
        settings.durationMinutes = 15
        startSession()
        mainLooper.idleFor(Duration.ofMinutes(10))

        settings.durationMinutes = 30
        mainLooper.idleFor(Duration.ofMinutes(5))
        assertEquals(Tile.STATE_ACTIVE, tile.qsTile.state)

        mainLooper.idleFor(Duration.ofMinutes(15))
        assertEquals(Tile.STATE_INACTIVE, tile.qsTile.state)
    }

    @Test
    fun switchingToUnlimitedCancelsExpiryAndRestoringALimitUsesTheOriginalStart() {
        settings.durationMinutes = 15
        startSession()
        mainLooper.idleFor(Duration.ofMinutes(10))

        settings.durationMinutes = 0
        assertNull(alarms.peekNextScheduledAlarm())
        mainLooper.idleFor(Duration.ofMinutes(10))
        assertEquals(Tile.STATE_ACTIVE, tile.qsTile.state)

        settings.durationMinutes = 15
        assertNull(currentNotification())
    }

    @Test
    fun screenOffEndsTheSessionWhenStopOnScreenOffIsEnabled() {
        startSession()

        changeScreenState(interactive = false)

        assertEquals(Tile.STATE_INACTIVE, tile.qsTile.state)
        assertNull(currentNotification())
        assertEquals(StayOnService.EndReason.SCREEN_OFF, StayOnService.lastEndReason)
    }

    @Test
    fun screenOffKeepsTheSessionWhenStopOnScreenOffIsDisabled() {
        settings.stopOnScreenOff = false
        startSession()

        changeScreenState(interactive = false)
        changeScreenState(interactive = true)

        assertEquals(Tile.STATE_ACTIVE, tile.qsTile.state)
    }

    @Test
    fun screenOnEndsAnExpiredSessionWhenTheAlarmWasDeferred() {
        settings.durationMinutes = 15
        settings.stopOnScreenOff = false
        startSession()
        changeScreenState(interactive = false)
        ShadowSystemClock.simulateDeepSleep(Duration.ofMinutes(15))

        changeScreenState(interactive = true)

        // Reading the tile itself must suffice here; isActive() would also process expiry.
        assertEquals(Tile.STATE_INACTIVE, tile.qsTile.state)
        assertNull(currentNotification())
    }

    @Test
    fun wakingBeforeDeadlineReschedulesTheHandlerEvenWhenTheAlarmIsDeferred() {
        settings.durationMinutes = 15
        settings.stopOnScreenOff = false
        startSession()
        val alarm = requireNotNull(alarms.peekNextScheduledAlarm())
        val wakeLock = requireNotNull(ShadowPowerManager.getLatestWakeLock())
        mainLooper.idleFor(Duration.ofMinutes(1))
        changeScreenState(interactive = false)
        ShadowSystemClock.simulateDeepSleep(Duration.ofMinutes(10))

        changeScreenState(interactive = true)

        assertEquals(alarm, alarms.peekNextScheduledAlarm())
        mainLooper.idleFor(Duration.ofMinutes(4).minusMillis(1))
        assertTrue(wakeLock.isHeld)
        mainLooper.idleFor(Duration.ofMillis(1))
        assertEquals(Tile.STATE_INACTIVE, tile.qsTile.state)
        assertFalse(wakeLock.isHeld)
        assertNull(currentNotification())
        assertNull(alarms.peekNextScheduledAlarm())
    }

    @Test
    fun settingsCanEndAnActiveSessionWithoutNotificationPermission() {
        startSession()
        val wakeLock = requireNotNull(ShadowPowerManager.getLatestWakeLock())

        Robolectric.buildActivity(SettingsActivity::class.java).setup().use { controller ->
            val endSession = controller.get().findViewById<View>(R.id.end_session)
            assertEquals(View.VISIBLE, endSession.visibility)
            assertTrue(endSession.performClick())
            mainLooper.idle()

            assertEquals(View.GONE, endSession.visibility)
            assertEquals(Tile.STATE_INACTIVE, tile.qsTile.state)
            assertFalse(wakeLock.isHeld)
            assertNull(currentNotification())
        }
        assertEquals(StayOnService.EndReason.APP, StayOnService.lastEndReason)
    }

    @Test
    fun activeSessionReflectsLanguageChangesWithoutRestart() {
        startSession()
        assertEquals("Bildschirm an", tile.qsTile.label)
        RuntimeEnvironment.setQualifiers("en-rUS")
        service.onConfigurationChanged(app.resources.configuration)
        tile.onConfigurationChanged(app.resources.configuration)
        assertEquals("Keep screen on", tile.qsTile.label)
        assertEquals("Turn off", requireNotNull(currentNotification()).actions.single().title.toString())
        assertEquals(Tile.STATE_ACTIVE, tile.qsTile.state)
    }

    @Test
    fun notificationCountsDownFromOriginalStartAndShowsUnlimitedWithoutClock() {
        settings.durationMinutes = 30
        val start = System.currentTimeMillis()
        startSession()
        fun notification() = requireNotNull(currentNotification())
        assertTrue(notification().extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertTrue(notification().extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
        assertTrue(kotlin.math.abs(start + 30 * 60_000 - notification().`when`) < 1_000)

        ShadowSystemClock.advanceBy(Duration.ofMinutes(10))
        settings.durationMinutes = 15
        mainLooper.idle()
        assertTrue(kotlin.math.abs(System.currentTimeMillis() + 5 * 60_000 - notification().`when`) < 1_000)

        settings.durationMinutes = 0
        mainLooper.idle()
        assertFalse(notification().extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertEquals("Unbegrenzt", notification().extras.getCharSequence(Notification.EXTRA_TEXT).toString())
    }

    @Test
    fun notificationActionCanBeHiddenAndRestoredAndItsIntentStopsTheSession() {
        startSession()
        assertEquals(R.drawable.ic_coffee_hot, requireNotNull(currentNotification()).smallIcon.resId)

        settings.notificationAction = false
        assertTrue(currentNotification()?.actions.isNullOrEmpty())
        assertEquals(Tile.STATE_ACTIVE, tile.qsTile.state)

        settings.notificationAction = true
        val stop = requireNotNull(currentNotification()).actions.single()
        assertEquals("Deaktivieren", stop.title.toString())
        stop.actionIntent.send()
        val stopIntent = requireNotNull(shadowOf(app).nextStartedService)
        service.onStartCommand(stopIntent, 0, 2)
        mainLooper.idle()

        assertEquals(Tile.STATE_INACTIVE, tile.qsTile.state)
        assertNull(currentNotification())
        assertEquals(StayOnService.EndReason.NOTIFICATION, StayOnService.lastEndReason)
    }

    @Test
    @Config(sdk = [33, 34])
    @Suppress("DEPRECATION") // Android 13 reports NONE for the overload without a type.
    fun foregroundServiceUsesTheStartModeForTheAndroidVersion() {
        startSession()

        val expectedType = if (Build.VERSION.SDK_INT == 33) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_NONE
        } else {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        }
        assertEquals(expectedType, service.foregroundServiceType)
        assertTrue(requireNotNull(ShadowPowerManager.getLatestWakeLock()).isHeld)
        assertNull(StayOnService.lastEndReason)
        assertEquals(Tile.STATE_ACTIVE, tile.qsTile.state)
    }

    @Test
    fun rejectedForegroundStartLeavesNoActiveSessionOrWakeLock() {
        shadowOf(service).setThrowInStartForeground(SecurityException("Foreground start rejected"))

        startSession()

        assertEquals(Tile.STATE_INACTIVE, tile.qsTile.state)
        assertNull(ShadowPowerManager.getLatestWakeLock())
        assertNull(currentNotification())
        assertEquals(StayOnService.EndReason.START_FAILED, StayOnService.lastEndReason)
    }

    private fun startSession() {
        tile.onClick()
        val intent = requireNotNull(shadowOf(app).nextStartedService)
        service.onStartCommand(intent, 0, 1)
    }

    private fun currentNotification(): Notification? =
        notifications.activeNotifications.singleOrNull()?.notification

    private fun changeScreenState(interactive: Boolean) {
        shadowOf(app.getSystemService(PowerManager::class.java)).turnScreenOn(interactive)
        mainLooper.idle()
    }
}
