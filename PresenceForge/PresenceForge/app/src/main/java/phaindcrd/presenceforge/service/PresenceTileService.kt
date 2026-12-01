package phaindcrd.presenceforge.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class PresenceTileService : TileService() {
    override fun onStartListening() { super.onStartListening(); syncTile() }
    override fun onClick() {
        super.onClick()
        val snap = PresenceKeeperService.snapshot.value
        val next = if (snap.status == KeeperPublishStatus.LIVE) PresenceKeeperService.ACTION_PAUSE else PresenceKeeperService.ACTION_RESUME
        PresenceKeeperService.sendAction(applicationContext, next)
        syncTile()
    }
    private fun syncTile() {
        val tile = qsTile ?: return
        val snap = PresenceKeeperService.snapshot.value
        tile.state = if (snap.status == KeeperPublishStatus.LIVE) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "PresenceForge"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tile.subtitle = snap.activeTitle
        tile.updateTile()
    }
}
