package com.airwave.gestures.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.airwave.gestures.data.TrackingStateBus

/**
 * Quick Settings Tile letting the user pause, resume, or start AirWave from anywhere.
 */
class GestureTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileState()
    }

    override fun onClick() {
        super.onClick()
        if (TrackingStateBus.isTracking.value) {
            HandTrackingService.togglePause(this)
        } else {
            runCatching { HandTrackingService.start(this) }
        }
        syncTileState()
    }

    private fun syncTileState() {
        val tile = qsTile ?: return
        val tracking = TrackingStateBus.isTracking.value
        val paused = TrackingStateBus.isPaused.value
        tile.state = if (tracking && !paused) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = when {
            tracking && !paused -> "Tracking"
            tracking && paused -> "Paused"
            else -> "Off"
        }
        tile.updateTile()
    }
}
