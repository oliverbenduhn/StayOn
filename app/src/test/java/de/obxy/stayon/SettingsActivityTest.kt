package de.obxy.stayon

import android.Manifest
import android.content.pm.PackageManager
import android.provider.Settings
import android.view.View
import android.widget.Switch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SettingsActivityTest {
    @Test
    fun switchStateChangesWithoutClickArePersistedAndRestored() {
        val controller = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        val activity = controller.get()
        val settings = StayOnSettings(activity)
        activity.findViewById<Switch>(R.id.stop_on_screen_off).isChecked = false
        activity.findViewById<Switch>(R.id.notification_action).isChecked = false

        assertFalse(settings.stopOnScreenOff)
        assertFalse(settings.notificationAction)
        controller.pause().stop().destroy()
        Robolectric.buildActivity(SettingsActivity::class.java).setup().use { reopened ->
            assertFalse(reopened.get().findViewById<Switch>(R.id.stop_on_screen_off).isChecked)
            assertFalse(reopened.get().findViewById<Switch>(R.id.notification_action).isChecked)
        }
    }

    @Test
    fun rejectedPermissionRedirectsToSystemSettingsWhenAndroidWillNotAskAgain() {
        Robolectric.buildActivity(SettingsActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            val request = activity.findViewById<View>(R.id.notification_permission)
            assertTrue(request.performClick())
            val requestCode = shadowOf(activity).lastRequestedPermission.requestCode
            activity.onRequestPermissionsResult(
                requestCode,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                intArrayOf(PackageManager.PERMISSION_DENIED),
            )

            assertEquals(View.GONE, request.visibility)
            activity.findViewById<View>(R.id.notification_settings).performClick()
            assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, shadowOf(activity).nextStartedActivity.action)
        }
    }

    @Test
    fun cancellingTheNotificationRequestKeepsTheRequestAvailable() {
        Robolectric.buildActivity(SettingsActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            val request = activity.findViewById<View>(R.id.notification_permission)
            assertTrue(request.performClick())
            val requestCode = shadowOf(activity).lastRequestedPermission.requestCode

            activity.onWindowFocusChanged(false)
            activity.onRequestPermissionsResult(
                requestCode,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                intArrayOf(PackageManager.PERMISSION_DENIED),
            )

            assertEquals(View.VISIBLE, request.visibility)
            assertFalse(StayOnSettings(activity).notificationPermissionDenied)
        }
    }

    @Test
    fun tileConfirmationTracksPreferenceChangesWhileTheActivityIsVisible() {
        Robolectric.buildActivity(SettingsActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            val settings = StayOnSettings(activity)
            val confirmation = activity.findViewById<View>(R.id.tile_confirmation)
            val addTile = activity.findViewById<View>(R.id.add_tile)

            settings.tileAdditionConfirmed = true
            assertEquals(View.VISIBLE, confirmation.visibility)
            settings.tileAdditionConfirmed = false
            assertEquals(View.VISIBLE, addTile.visibility)
            assertEquals(View.GONE, confirmation.visibility)
        }
    }
}
