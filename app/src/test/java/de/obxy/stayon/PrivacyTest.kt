package de.obxy.stayon

import android.widget.Button
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PrivacyTest {
    @Test
    @Config(qualifiers = "de-rDE")
    fun germanNotice() = checkNotice("Datenschutz", "Keine Internetberechtigung")

    @Test
    @Config(qualifiers = "en-rUS")
    fun englishNotice() = checkNotice("Privacy", "No internet permission")

    @Test
    fun settingsShowInstalledVersion() {
        Robolectric.buildActivity(SettingsActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            val flags = android.content.pm.PackageManager.PackageInfoFlags.of(0)
            val version = requireNotNull(activity.packageManager.getPackageInfo(activity.packageName, flags).versionName)
            assertEquals("Version $version", activity.findViewById<TextView>(R.id.app_version).text.toString())
        }
    }

    private fun checkNotice(label: String, statement: String) {
        Robolectric.buildActivity(SettingsActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            val button = activity.findViewById<Button>(R.id.privacy)
            assertEquals(label, button.text.toString())
            button.performClick()
            val dialog = requireNotNull(ShadowAlertDialog.getLatestAlertDialog())
            assertTrue(dialog.findViewById<TextView>(android.R.id.message).text.contains(statement))
            @Suppress("DEPRECATION")
            dialog.onBackPressed()
            assertFalse(dialog.isShowing)
            assertFalse(activity.isFinishing)
        }
    }
}
