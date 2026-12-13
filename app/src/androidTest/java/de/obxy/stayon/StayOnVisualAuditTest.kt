package de.obxy.stayon

import android.content.Intent
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.UiScrollable
import androidx.test.uiautomator.UiSelector
import androidx.test.uiautomator.Until
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.io.File

class StayOnVisualAuditTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val device = UiDevice.getInstance(instrumentation)
    private val app = context.packageName

    @get:Rule
    val failureCapture = object : TestWatcher() {
        override fun failed(error: Throwable, description: Description) {
            runCatching { capture("${description.methodName}-failure") }
            runCatching {
                device.dumpWindowHierarchy(File(artifacts(), "${description.methodName}-failure.xml"))
            }
        }
    }

    @Test
    fun durationRowsHaveUsableTouchTargetsAndSelectionStaysInPlace() {
        openSettings()
        device.waitForIdle(3_000)
        capture("settings")
        val labels = listOf("Unbegrenzt", "15 Minuten", "30 Minuten", "60 Minuten", "2 Stunden")
        val dpPerPixel = 1f / context.resources.displayMetrics.density
        val issues = labels.mapNotNull { label ->
            val item = durationRow(label)
            val bounds = item.visibleBounds
            val width = bounds.width() * dpPerPixel
            val height = bounds.height() * dpPerPixel
            if (width < 47.5f || height < 47.5f) "$label: ${width} × ${height} dp" else null
        }
        val option = durationRow("30 Minuten")
        val before = option.visibleBounds
        option.click()
        val checked = requireNotNull(device.wait(Until.findObject(durationOption("30 Minuten").checked(true)), TIMEOUT))
        assertEquals("Die Zeile springt bei Auswahl", before, checked.visibleBounds)
        capture("duration-options")
        assertTrue("Dauerzeilen unter 48 dp: ${issues.joinToString()}", issues.isEmpty())
    }

    @Test
    fun activeSessionKeepsDifferentAppAwakeAcrossSystemTimeout() {
        val timeout = setting("system", "screen_off_timeout")
        val charging = setting("global", "stay_on_while_plugged_in")
        val component = "$app/.StayOnTileService"
        val tileWasPresent = setting("secure", "sysui_qs_tiles").split(",").contains("custom($component)")
        try {
            openSettings()
            durationRow("15 Minuten").click()
            device.wakeUp()
            device.executeShellCommand("wm dismiss-keyguard")
            device.executeShellCommand("settings put system screen_off_timeout 15000")
            device.executeShellCommand("settings put global stay_on_while_plugged_in 0")
            openAndroidSettings()
            awaitDisplaySleep("Das Display erreicht den System-Timeout bereits vor Sitzungsstart nicht")
            device.wakeUp()
            device.executeShellCommand("wm dismiss-keyguard")
            if (!tileWasPresent) device.executeShellCommand("cmd statusbar add-tile $component")
            clickTile(checked = false)
            requireTile(checked = true)
            capture("tile-active")
            device.executeShellCommand("cmd statusbar collapse")
            openSettings()
            assertTrue(device.wait(Until.hasObject(By.res(app, "session_state").text("Aktiv")), TIMEOUT))
            assertTrue(device.wait(Until.hasObject(By.res(app, "session_detail").textContains("verbleibend")), TIMEOUT))
            capture("session-active")
            openAndroidSettings()
            SystemClock.sleep(17_000)
            assertTrue("Display nach App-Wechsel und Ablauf des normalen Timeouts aus", device.isScreenOn)
            assertTrue(device.hasObject(By.pkg("com.android.settings")))
            capture("other-app-awake")

            clickTile(checked = true)
            requireTile(checked = false)
            device.executeShellCommand("cmd statusbar collapse")
            assertTrue(device.wait(Until.hasObject(By.pkg("com.android.settings")), TIMEOUT))
            awaitDisplaySleep("Display blieb nach Sitzungsende über den System-Timeout hinaus an")
            openSettings()
            assertTrue(device.wait(Until.hasObject(By.res(app, "session_state").text("Aus")), TIMEOUT))
            assertFalse(device.hasObject(By.res(app, "session_detail")))
        } finally {
            restore("system", "screen_off_timeout", timeout)
            restore("global", "stay_on_while_plugged_in", charging)
            if (!tileWasPresent) device.executeShellCommand("cmd statusbar remove-tile $component")
            device.wakeUp()
            device.executeShellCommand("wm dismiss-keyguard")
        }
    }

    private fun openAndroidSettings() {
        device.executeShellCommand("am start -W -a android.settings.SETTINGS")
        assertTrue(device.wait(Until.hasObject(By.pkg("com.android.settings")), TIMEOUT))
    }

    private fun awaitDisplaySleep(message: String) {
        val deadline = SystemClock.elapsedRealtime() + 30_000
        while (device.isScreenOn && SystemClock.elapsedRealtime() < deadline) {
            SystemClock.sleep(500)
        }
        if (device.isScreenOn) {
            runCatching {
                File(artifacts(), "power-timeout.txt").writeText(device.executeShellCommand("dumpsys power"))
            }
        }
        assertFalse(message, device.isScreenOn)
    }

    private fun openSettings() {
        device.wakeUp()
        device.executeShellCommand("cmd statusbar collapse")
        device.executeShellCommand("wm dismiss-keyguard")
        val launch = requireNotNull(context.packageManager.getLaunchIntentForPackage(app)?.component)
        val flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        val result = device.executeShellCommand("am start -W -f $flags -n ${launch.flattenToShortString()}")
        check(device.wait(Until.hasObject(By.res(app, "sheet_title")), TIMEOUT)) {
            "Die Einstellungsseite ist nicht sichtbar: $result"
        }
    }

    private fun durationOption(label: String) = By.text(label).pkg(app).clazz(RADIO_BUTTON)

    private fun durationRow(label: String): UiObject2 {
        val selector = durationOption(label)
        val scroll = requireNotNull(device.findObject(By.res(app, "settings_content")))
        if (!device.hasObject(selector)) {
            UiScrollable(UiSelector().resourceId("$app:id/settings_content"))
                .scrollIntoView(UiSelector().text(label).className(RADIO_BUTTON))
        }
        val option = requireNotNull(device.findObject(selector)) { "Sichtbare Option fehlt: $label" }
        val bounds = option.visibleBounds
        if (bounds.height() / context.resources.displayMetrics.density >= 47.5f) return option
        val direction = if (bounds.centerY() > scroll.visibleBounds.centerY()) Direction.DOWN else Direction.UP
        scroll.scroll(direction, 0.22f)
        return requireNotNull(device.findObject(selector)) { "Sichtbare Option fehlt: $label" }
    }

    private fun clickTile(checked: Boolean) {
        openTile(checked)
        clickQuickSettingsTile(instrumentation.uiAutomation, context.getString(R.string.tile_label), checked)
    }

    private fun openTile(checked: Boolean): UiObject2 {
        device.executeShellCommand("cmd statusbar collapse")
        device.waitForIdle(3_000)
        device.executeShellCommand("cmd statusbar expand-settings")
        val label = context.getString(R.string.tile_label)
        if (device.wait(Until.hasObject(By.text(label).pkg(SYSTEM_UI)), 1_000)) return requireTile(checked)
        val pager = requireNotNull(device.wait(Until.findObject(By.res(SYSTEM_UI, "qs_pager")), TIMEOUT))
        repeat(3) {
            if (device.wait(Until.hasObject(By.text(label).pkg(SYSTEM_UI)), 1_000)) return requireTile(checked)
            pager.swipe(Direction.LEFT, 0.8f)
        }
        return requireTile(checked)
    }

    private fun requireTile(checked: Boolean): UiObject2 {
        val label = context.getString(R.string.tile_label)
        val selector = By.pkg(SYSTEM_UI).checkable(true).checked(checked).hasDescendant(By.text(label))
        return requireNotNull(device.wait(Until.findObject(selector), TIMEOUT)) {
            "Kachel $label mit Status checked=$checked fehlt"
        }
    }

    private fun setting(scope: String, key: String): String =
        device.executeShellCommand("settings get $scope $key").trim()

    private fun restore(scope: String, key: String, value: String) {
        val operation = if (value == "null") "delete $scope $key" else "put $scope $key $value"
        device.executeShellCommand("settings $operation")
    }

    private fun artifacts(): File =
        File(context.filesDir, "qa")
            .apply { mkdirs() }

    private fun capture(name: String) {
        check(device.takeScreenshot(File(artifacts(), "$name.png"))) { "Screenshot $name fehlgeschlagen" }
    }

    private companion object {
        const val RADIO_BUTTON = "android.widget.RadioButton"
        const val TIMEOUT = 10_000L
        const val SYSTEM_UI = "com.android.systemui"
    }
}
