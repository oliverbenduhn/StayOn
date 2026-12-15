package de.obxy.stayon

import android.app.StatusBarManager
import android.content.ComponentName
import android.graphics.drawable.Icon
import android.view.View
import android.widget.TextView
import java.util.concurrent.Executor
import java.util.function.Consumer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], shadows = [TileSetupTest.TileDialog::class], qualifiers = "en")
class TileSetupTest {
    @Implements(StatusBarManager::class)
    class TileDialog {
        var reply: Consumer<Int>? = null

        @Implementation
        fun requestAddTileService(
            service: ComponentName, label: CharSequence, icon: Icon,
            executor: Executor, result: Consumer<Int>,
        ) {
            reply = result
        }
    }

    private fun SettingsActivity.tileDialog(): TileDialog =
        org.robolectric.shadow.api.Shadow.extract(getSystemService(StatusBarManager::class.java))

    private fun SettingsActivity.addTile(result: Int) {
        findViewById<View>(R.id.add_tile).performClick()
        requireNotNull(tileDialog().reply).accept(result)
    }

    @Test
    fun skipAfterSuccessfulAdditionSurvivesRemovalAndReopening() {
        Robolectric.buildActivity(SettingsActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            assertNull(activity.tileDialog().reply)
            activity.addTile(StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED)
            assertNull(shadowOf(activity).lastRequestedPermission)
            val skip = activity.findViewById<View>(R.id.skip_notifications)
            assertEquals(View.VISIBLE, skip.visibility)
            skip.performClick()
            assertEquals("Ready", activity.findViewById<TextView>(R.id.tile_confirmation).text)
            assertFalse(StayOnService.isActive())
            StayOnSettings(activity).tileAdditionConfirmed = false
        }
        Robolectric.buildActivity(SettingsActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            activity.addTile(StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED)
            assertEquals(View.GONE, activity.findViewById<View>(R.id.skip_notifications).visibility)
            assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.notification_permission).visibility)
        }
    }

    @Test
    fun cancellationAllowsRetryAndErrorsShowManualHelpUntilTheTileIsPresent() {
        Robolectric.buildActivity(SettingsActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            activity.addTile(StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED)
            val help = activity.findViewById<View>(R.id.tile_feedback)
            assertEquals(View.GONE, help.visibility)
            assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.add_tile).visibility)
            activity.addTile(StatusBarManager.TILE_ADD_REQUEST_ERROR_REQUEST_IN_PROGRESS)
            assertEquals(View.VISIBLE, help.visibility)
            activity.addTile(StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED)
            assertEquals(View.GONE, help.visibility)
            assertEquals("Ready", activity.findViewById<TextView>(R.id.tile_confirmation).text)
            assertEquals(View.GONE, activity.findViewById<View>(R.id.skip_notifications).visibility)
        }
    }

    @Test
    fun grantingNotificationsInAndroidSettingsDismissesTheOffer() {
        Robolectric.buildActivity(SettingsActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            activity.addTile(StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED)
            controller.pause().stop()
            shadowOf(activity.application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
            controller.restart().start().resume()
            assertEquals(View.GONE, activity.findViewById<View>(R.id.allow_notifications).visibility)
            assertEquals("Ready", activity.findViewById<TextView>(R.id.tile_confirmation).text)
        }
    }

    @Test
    fun newTileStartFailureReplacesTheNotificationOffer() {
        Robolectric.buildActivity(SettingsActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            activity.addTile(StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED)
            val offer = activity.findViewById<View>(R.id.allow_notifications)
            assertEquals(View.VISIBLE, offer.visibility)
            controller.pause().stop()
            StayOnService.reportStartFailure()
            controller.restart().start().resume()
            assertEquals(View.GONE, offer.visibility)
            val status = activity.findViewById<TextView>(R.id.session_state)
            assertEquals(View.VISIBLE, status.visibility)
            assertEquals(activity.getString(R.string.session_failed), status.text)
        }
    }
}
