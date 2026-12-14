package de.obxy.stayon

import android.app.Application
import android.service.quicksettings.Tile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowPowerManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TileLaunchTest {
    @Test
    fun twoForegroundHandoffsDeliverExactlyTwoTogglesAndReleaseTheLock() {
        val app: Application = RuntimeEnvironment.getApplication()
        val tile = Robolectric.buildService(StayOnTileService::class.java).create()
        tile.get().onStartListening()
        val service = Robolectric.buildService(StayOnService::class.java).create()
        try {
            repeat(2) {
                val activity = Robolectric.buildActivity(TileLaunchActivity::class.java).create().start().resume()
                assertTrue(activity.get().isFinishing)
                activity.pause().stop().destroy()
            }
            service.get().onStartCommand(requireNotNull(shadowOf(app).nextStartedService), 0, 1)
            assertEquals(Tile.STATE_ACTIVE, tile.get().qsTile.state)
            val lock = requireNotNull(ShadowPowerManager.getLatestWakeLock())
            assertTrue(lock.isHeld)
            service.get().onStartCommand(requireNotNull(shadowOf(app).nextStartedService), 0, 2)
            assertFalse(StayOnService.isActive())
            assertFalse(lock.isHeld)
            assertNull(shadowOf(app).nextStartedService)
        } finally {
            service.destroy()
            tile.get().onStopListening()
        }
    }
}
