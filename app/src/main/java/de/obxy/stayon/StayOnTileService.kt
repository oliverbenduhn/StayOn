package de.obxy.stayon

import android.app.ForegroundServiceStartNotAllowedException
import android.app.PendingIntent
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log

class StayOnTileService : TileService() {
    override fun onTileAdded() {
        super.onTileAdded()
        StayOnSettings(this).tileAdditionConfirmed = true
    }

    override fun onTileRemoved() {
        super.onTileRemoved()
        StayOnSettings(this).tileAdditionConfirmed = false
    }

    override fun onStartListening() {
        super.onStartListening()
        if (qsTile != null) {
            val settings = StayOnSettings(this)
            if (!settings.tileAdditionConfirmed) settings.tileAdditionConfirmed = true
        }
        listeningService = this
        updateTile()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (listeningService === this) updateTile()
    }

    override fun onStopListening() {
        if (listeningService === this) listeningService = null
        super.onStopListening()
    }

    override fun onDestroy() {
        if (listeningService === this) listeningService = null
        super.onDestroy()
    }

    override fun onClick() {
        super.onClick()
        if (StayOnService.endActiveSession(StayOnService.EndReason.TILE)) return

        try {
            // Taps before the service starts can queue up. Resolve each toggle when it is delivered.
            try {
                startForegroundService(StayOnService.toggleIntent(this))
            } catch (denied: ForegroundServiceStartNotAllowedException) {
                if (Build.VERSION.SDK_INT != Build.VERSION_CODES.UPSIDE_DOWN_CAKE) throw denied
                val launch = Intent(this, TileLaunchActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                startActivityAndCollapse(PendingIntent.getActivity(this, 0, launch, PendingIntent.FLAG_IMMUTABLE))
            }
        } catch (problem: IllegalStateException) {
            Log.w(TAG, "Unable to start StayOn from the tile", problem)
            StayOnService.reportStartFailure()
            updateTile()
        } catch (problem: SecurityException) {
            Log.w(TAG, "Android rejected the StayOn tile start", problem)
            StayOnService.reportStartFailure()
            updateTile()
        }
    }

    private fun updateTile() {
        val active = StayOnService.isActive()
        qsTile?.apply {
            state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            val coffee = if (active) R.drawable.ic_coffee_hot else R.drawable.ic_coffee_cold
            icon = Icon.createWithResource(this@StayOnTileService, coffee)
            label = getString(R.string.tile_label)
            subtitle = getString(if (active) R.string.tile_active else R.string.tile_inactive)
            updateTile()
        }
    }

    companion object {
        private const val TAG = "StayOnTile"
        private var listeningService: StayOnTileService? = null

        // Android binds the tile when Quick Settings open, including after process death.
        internal fun refresh() {
            listeningService?.updateTile()
        }
    }
}
