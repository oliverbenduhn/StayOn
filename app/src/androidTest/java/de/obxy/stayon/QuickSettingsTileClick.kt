package de.obxy.stayon

import android.app.UiAutomation
import android.view.accessibility.AccessibilityNodeInfo

internal fun clickQuickSettingsTile(automation: UiAutomation, label: String, checked: Boolean) {
    val root = requireNotNull(automation.rootInActiveWindow)
    val tile = root.findAccessibilityNodeInfosByText(label)
        .asSequence()
        .filter { it.text?.toString() == label }
        .flatMap { generateSequence(it) { node -> node.parent } }
        .firstOrNull { it.isVisibleToUser && it.isClickable && it.isCheckable && it.isChecked == checked }
    // A coordinate tap on a busy emulator can arrive as a long press and open App info.
    check(tile?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) {
        "Could not click the visible tile $label (checked=$checked)"
    }
}
