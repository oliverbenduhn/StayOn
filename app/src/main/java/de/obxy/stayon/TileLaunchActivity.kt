package de.obxy.stayon

import android.app.Activity
import android.os.Bundle
import android.util.Log

/** One explicit tile click when Android 14 requires a foreground caller. */
class TileLaunchActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) finish()
    }

    override fun onResume() {
        super.onResume()
        if (isFinishing) return
        try {
            // Let the service resolve even rapid successive toggles in delivery order.
            startForegroundService(StayOnService.toggleIntent(this))
        } catch (problem: IllegalStateException) {
            Log.w("StayOnTile", "Foreground start still unavailable", problem)
            StayOnService.reportStartFailure()
        } catch (problem: SecurityException) {
            Log.w("StayOnTile", "Android rejected foreground start", problem)
            StayOnService.reportStartFailure()
        } finally {
            finish()
        }
    }
}
