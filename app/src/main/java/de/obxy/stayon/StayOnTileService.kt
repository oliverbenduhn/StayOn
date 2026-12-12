package de.obxy.stayon

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log

class StayOnTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        listeningService = this
        updateTile()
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
        if (StayOnService.endActiveSession()) return

        try {
            // Taps before the service starts can queue up. Resolve each toggle when it is delivered.
            startForegroundService(StayOnService.toggleIntent(this))
        } catch (problem: IllegalStateException) {
            Log.w(TAG, "Unable to start StayOn from the tile", problem)
            updateTile()
        } catch (problem: SecurityException) {
            Log.w(TAG, "Android rejected the StayOn tile start", problem)
            updateTile()
        }
    }

    private fun updateTile() {
        val active = StayOnService.isActive()
        qsTile?.apply {
            state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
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
