package de.obxy.stayon

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class StayOnSettingsTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Test
    fun firstLaunchUsesSpecifiedDefaultsAndOffersAllDurations() {
        val settings = StayOnSettings(context)
        assertEquals(0, settings.durationMinutes)
        assertTrue(settings.stopOnScreenOff)
        assertTrue(settings.notificationAction)
        assertEquals(listOf(0, 15, 30, 60, 120), StayOnSettings.durationChoices)
    }

    @Test
    fun readsValuesWrittenByAnEarlierInstallation() {
        assertTrue(context.getSharedPreferences("stay_on", Context.MODE_PRIVATE).edit()
            .putInt("duration_minutes", 60)
            .putBoolean("stop_on_screen_off", false)
            .putBoolean("notification_action", false)
            .commit())

        val settings = StayOnSettings(context)
        assertEquals(60, settings.durationMinutes)
        assertFalse(settings.stopOnScreenOff)
        assertFalse(settings.notificationAction)
    }

    @Test
    fun oldTileConfirmationDoesNotHideTheAddActionUntilAndroidConfirmsPresenceAgain() {
        val settings = StayOnSettings(context)
        settings.preferences.edit().putBoolean("tile_addition_confirmed", true).apply()
        assertFalse(settings.tileAdditionConfirmed)

        settings.tileAdditionConfirmed = true
        assertTrue(StayOnSettings(context).tileAdditionConfirmed)
        settings.tileAdditionConfirmed = false
        assertFalse(StayOnSettings(context).tileAdditionConfirmed)
    }

    @Test
    fun changesAreVisibleToNewInstancesAndKeepTheExistingPreferenceContract() {
        StayOnSettings(context).apply {
            durationMinutes = 120
            stopOnScreenOff = false
            notificationAction = false
        }

        val reopened = StayOnSettings(context)
        assertEquals(120, reopened.durationMinutes)
        assertFalse(reopened.stopOnScreenOff)
        assertFalse(reopened.notificationAction)
        assertEquals(
            mapOf("duration_minutes" to 120, "stop_on_screen_off" to false, "notification_action" to false),
            context.getSharedPreferences("stay_on", Context.MODE_PRIVATE).all,
        )
    }
}
