package de.obxy.stayon

import android.Manifest
import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Condition
import androidx.test.uiautomator.Configurator
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class StayOnJourneyTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val device = UiDevice.getInstance(instrumentation)
    private val appPackage = context.packageName
    private val tileComponent = "$appPackage/.StayOnTileService"
    private val tileLabel = context.getString(R.string.tile_label)
    private val notificationTitle = context.getString(R.string.notification_title)
    private var previousIdleTimeout = 0L

    @Before
    fun openDevice() {
        val configurator = Configurator.getInstance()
        previousIdleTimeout = configurator.waitForIdleTimeout
        configurator.waitForIdleTimeout = 3_000L
        unlockDevice()
        collapseShade()
        goHome()
    }

    @After
    fun returnToHomeScreen() {
        collapseShade()
        device.pressHome()
        Configurator.getInstance().waitForIdleTimeout = previousIdleTimeout
    }

    @Test
    fun addTileAndUseSessionWithDeniedAndGrantedNotifications() {
        device.executeShellCommand("cmd statusbar remove-tile $tileComponent")
        openSettings()
        assertEquals(
            "Start this journey with POST_NOTIFICATIONS unset on a dedicated test device",
            PackageManager.PERMISSION_DENIED,
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS),
        )
        val addTile = findSetting("add_tile")
        val actionTop = addTile.visibleBounds.top
        addTile.click()
        performAccessibilityAction(find(By.res("android", "button1").pkg(SYSTEM_UI)), AccessibilityAction.ACTION_CLICK)
        val confirmation = find(inApp("tile_confirmation").text(context.getString(R.string.tile_added)))
        assertEquals("The confirmation should stay in the original action slot", actionTop, confirmation.visibleBounds.top)
        assertFalse(device.hasObject(inApp("add_tile")))
        capture("tile-added")
        findSetting("allow_notifications").click()
        answerPermission("permission_deny_button")
        find(inApp("tile_confirmation").text(context.getString(R.string.tile_ready)))
        setSwitch("notification_action", checked = true)

        closeSettings()
        toggleTileAndCheckSession(active = true)
        openNotificationShade()
        assertFalse(context.getSystemService(NotificationManager::class.java).areNotificationsEnabled())
        assertFalse(device.wait(Until.hasObject(By.text(notificationTitle)), PAGE_TIMEOUT_MS))
        toggleTileAndCheckSession(active = false)

        findSetting("notification_permission").click()
        answerPermission("permission_allow_button")
        assertTrue(device.wait(Until.gone(inApp("notification_permission")), TIMEOUT_MS))
        closeSettings()

        toggleTileAndCheckSession(active = true)
        openNotificationShade()
        val notification = find(By.text(notificationTitle))
        val deactivate = By.text(context.getString(R.string.deactivate)).pkg(SYSTEM_UI)
        if (!device.hasObject(deactivate)) {
            val bounds = notification.visibleBounds
            val endY = (bounds.centerY() + device.displayHeight / 5).coerceAtMost(device.displayHeight - 1)
            device.swipe(bounds.centerX(), bounds.centerY(), bounds.centerX(), endY, 25)
        }
        val deactivateAction = find(deactivate)
        capture("notification-action")
        deactivateAction.click()

        openSettings()
        find(inApp("session_state").text(context.getString(R.string.session_notification)))

        device.executeShellCommand("cmd statusbar remove-tile $tileComponent")
        findSetting("add_tile")
        assertFalse(device.hasObject(inApp("tile_confirmation")))
    }

    @Test
    fun maximumDurationAndSwitchesPersistAfterClosingSettings() {
        openSettings()
        selectDuration(context.getString(R.string.duration_unlimited))
        setSwitch("stop_on_screen_off", checked = true)
        setSwitch("notification_action", checked = true)
        context.durationLabels().forEach {
            findDuration(it)
        }
        selectDuration(context.resources.getQuantityString(R.plurals.duration_minutes, 30, 30))
        setSwitch("stop_on_screen_off", checked = false)
        setSwitch("notification_action", checked = false)
        closeSettings()

        openSettings()
        assertTrue(findDuration(context.resources.getQuantityString(R.plurals.duration_minutes, 30, 30)).isChecked)
        assertFalse(findSetting("stop_on_screen_off").isChecked)
        findSetting("notification_action")
        find(inApp("notification_action").checked(false))
    }

    @Test
    fun powerButtonTurnsOffDisplayAndHonorsBothScreenOffModes() {
        device.executeShellCommand("cmd statusbar add-tile $tileComponent")
        openSettings()
        setSwitch("stop_on_screen_off", checked = true)
        closeSettings()
        openTile()
        clickTile(checked = false)
        awaitTile(checked = true)

        sleepAndUnlock()
        openTile()
        awaitTile(checked = false)

        openSettings()
        setSwitch("stop_on_screen_off", checked = false)
        closeSettings()
        openTile()
        clickTile(checked = false)
        awaitTile(checked = true)

        sleepAndUnlock()
        openTile()
        clickTile(checked = true)
        awaitTile(checked = false)
    }

    private fun openSettings() {
        collapseShade()
        val launch = requireNotNull(context.packageManager.getLaunchIntentForPackage(appPackage)?.component)
        val flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        val result = device.executeShellCommand("am start -W -f $flags -n ${launch.flattenToShortString()}")
        check(device.wait(Until.hasObject(inApp("sheet_title")), TIMEOUT_MS)) { result }
    }

    private fun closeSettings() {
        device.pressBack()
        assertTrue("StayOn settings should close", device.wait(Until.gone(inApp("settings_content")), TIMEOUT_MS))
    }

    private fun goHome() {
        val result = device.executeShellCommand(
            "am start -W -a android.intent.action.MAIN -c android.intent.category.HOME",
        )
        check(result.contains("Status: ok")) { result }
    }

    private fun selectDuration(label: String) {
        findDuration(label).click()
    }

    private fun setSwitch(resource: String, checked: Boolean) {
        val toggle = findSetting(resource)
        if (toggle.isChecked != checked) toggle.click()
        find(inApp(resource).checked(checked))
    }

    private fun findSetting(resource: String): UiObject2 =
        findSetting(device, appPackage, inApp(resource), minimumTouchHeight())

    private fun findDuration(label: String): UiObject2 =
        findSetting(device, appPackage, By.text(label).pkg(appPackage).clazz(RADIO_BUTTON), minimumTouchHeight())

    private fun minimumTouchHeight(): Int = (40 * context.resources.displayMetrics.density).toInt()

    private fun sleepAndUnlock() {
        collapseShade()
        device.sleep()
        assertTrue(
            "The display should switch off with an active session",
            device.wait(Condition<UiDevice, Boolean> { !it.isScreenOn }, TIMEOUT_MS),
        )
        unlockDevice()
        goHome()
    }

    private fun unlockDevice() {
        device.wakeUp()
        assertTrue(device.wait(Condition<UiDevice, Boolean> { it.isScreenOn }, TIMEOUT_MS))
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        if (keyguard.isKeyguardLocked) {
            device.executeShellCommand("wm dismiss-keyguard")
            if (!device.wait(Condition<UiDevice, Boolean> { !keyguard.isKeyguardLocked }, PAGE_TIMEOUT_MS)) {
                val x = device.displayWidth / 2
                device.swipe(x, device.displayHeight * 4 / 5, x, device.displayHeight / 3, 25)
            }
        }
        assertTrue(
            "The test device must unlock without a PIN",
            device.wait(Condition<UiDevice, Boolean> { !keyguard.isKeyguardLocked }, TIMEOUT_MS),
        )
    }

    private fun openTile() = openQuickSettings(device, tileLabel, tileComponent)

    private fun toggleTileAndCheckSession(active: Boolean) {
        device.executeShellCommand("cmd statusbar expand-settings")
        device.waitForIdle(3_000)
        device.executeShellCommand("cmd statusbar click-tile $tileComponent")
        openSettings()
        checkSession(active)
    }

    private fun checkSession(active: Boolean) {
        val state = context.getString(if (active) R.string.tile_active else R.string.session_tile)
        find(inApp("session_state").text(state))
    }

    private fun clickTile(checked: Boolean) {
        awaitTile(checked)
        clickQuickSettingsTile(instrumentation.uiAutomation, tileLabel, checked)
    }

    private fun awaitTile(checked: Boolean): UiObject2 {
        val selector = By.pkg(SYSTEM_UI).checkable(true).checked(checked).hasDescendant(By.text(tileLabel))
        val tile = device.wait(Until.findObject(selector), TIMEOUT_MS)
        if (tile == null) capture("tile-state-failure")
        return requireNotNull(tile) { "Missing UI element: $selector" }
    }

    private fun openNotificationShade() = openNotificationShade(device)

    private fun collapseShade() {
        device.executeShellCommand("cmd statusbar collapse")
    }

    private fun inApp(resource: String): BySelector = By.res(appPackage, resource)

    private fun capture(name: String) {
        runCatching {
            val directory = File(context.filesDir, "qa").apply { mkdirs() }
            device.takeScreenshot(File(directory, "$name.png"))
        }
    }

    private fun find(selector: BySelector): UiObject2 =
        requireNotNull(device.wait(Until.findObject(selector), TIMEOUT_MS)) { "Missing UI element: $selector" }

    private fun answerPermission(resource: String) {
        val selector = By.res(Regex("com\\.(android|google\\.android)\\.permissioncontroller:id/$resource").toPattern())
        performAccessibilityAction(find(selector), AccessibilityAction.ACTION_CLICK)
        assertTrue("The Android permission dialog should close", device.wait(Until.gone(selector), TIMEOUT_MS))
    }

    private fun performAccessibilityAction(element: UiObject2, action: AccessibilityAction) {
        val resource = requireNotNull(element.resourceName)
        val node = instrumentation.uiAutomation.rootInActiveWindow
            ?.findAccessibilityNodeInfosByViewId(resource)?.firstOrNull()
        check(node?.performAction(action.id) == true) { "Could not perform ${action.id} on $resource" }
    }

    private companion object {
        const val SYSTEM_UI = "com.android.systemui"
        const val RADIO_BUTTON = "android.widget.RadioButton"
        const val TIMEOUT_MS = 15_000L
        const val PAGE_TIMEOUT_MS = 1_000L
    }
}

internal fun Context.durationLabels() = listOf(
    getString(R.string.duration_unlimited),
    resources.getQuantityString(R.plurals.duration_minutes, 15, 15),
    resources.getQuantityString(R.plurals.duration_minutes, 30, 30),
    resources.getQuantityString(R.plurals.duration_minutes, 60, 60),
    getString(R.string.duration_hours),
)
