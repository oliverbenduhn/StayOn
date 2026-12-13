package de.obxy.stayon

import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

private const val SYSTEM_UI = "com.android.systemui"

internal fun findSetting(
    device: UiDevice,
    app: String,
    selector: BySelector,
    minimumHeight: Int,
): UiObject2 {
    val page = By.res(app, "settings_content")
    for (direction in listOf(Direction.DOWN, Direction.UP)) {
        for (pageIndex in 0 until 12) {
            device.findObject(selector)?.let { option ->
                if (option.visibleBounds.height() >= minimumHeight) return option
            }
            val viewport = requireNotNull(device.wait(Until.findObject(page), 3_000))
            if (!viewport.scroll(direction, 0.55f)) {
                device.findObject(selector)?.let { option ->
                    if (option.visibleBounds.height() >= minimumHeight) return option
                }
                break
            }
        }
    }
    error("Setting not fully visible: $selector")
}

internal fun openQuickSettings(device: UiDevice, label: String, component: String) {
    val customTile = "custom($component)"
    val tiles = requireNotNull(device.wait({ current ->
        current.executeShellCommand("settings get secure sysui_qs_tiles")
            .trim().split(',').takeIf { customTile in it }
    }, 5_000)) { "Android did not register the tile $component" }
    // Keep an already added tile on the first page of the dedicated test device.
    if (tiles.first() != customTile) {
        val ordered = (listOf(customTile) + tiles.filterNot { it == customTile }).joinToString(",")
        // UiAutomation passes quotes literally to settings, corrupting the first and last tile.
        device.executeShellCommand("settings put secure sysui_qs_tiles $ordered")
        check(device.executeShellCommand("settings get secure sysui_qs_tiles").trim() == ordered) {
            "Android did not preserve the requested tile order: $ordered"
        }
        device.waitForIdle(2_000)
    }
    val tile = By.pkg(SYSTEM_UI).text(label)
    val pager = By.res(SYSTEM_UI, "qs_pager")
    for (useGesture in listOf(false, true)) {
        device.executeShellCommand("cmd statusbar collapse")
        device.waitForIdle(3_000)
        if (useGesture) {
            swipeDown(device, 5)
        } else {
            device.executeShellCommand("cmd statusbar expand-settings")
        }
        if (device.wait(Until.hasObject(tile), 2_000)) return
        if (!device.hasObject(pager)) {
            swipeDown(device, if (useGesture) device.displayHeight / 10 else 5)
            if (device.wait(Until.hasObject(tile), 2_000)) return
        }
        // Android can remember the page visible before the tile was moved.
        repeat(5) {
            val pages = device.findObject(pager) ?: return@repeat
            pages.swipe(Direction.RIGHT, 0.8f)
            if (device.wait(Until.hasObject(tile), 1_000)) return
        }
    }
    error("Quick Settings tile not visible on the first page: $label")
}

internal fun openNotificationShade(device: UiDevice) {
    device.executeShellCommand("cmd statusbar collapse")
    device.waitForIdle(3_000)
    device.executeShellCommand("cmd statusbar expand-notifications")
    val shade = By.res(SYSTEM_UI, "notification_stack_scroller")
    if (!device.wait(Until.hasObject(shade), 1_000)) swipeDown(device, 5)
}

private fun swipeDown(device: UiDevice, startY: Int) {
    val x = device.displayWidth / 2
    device.swipe(x, startY, x, device.displayHeight * 3 / 4, 25)
    device.waitForIdle(2_000)
}
