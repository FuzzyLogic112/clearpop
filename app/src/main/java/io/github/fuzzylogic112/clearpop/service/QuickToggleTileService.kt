package io.github.fuzzylogic112.clearpop.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import io.github.fuzzylogic112.clearpop.ClearPopApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class QuickToggleTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            val repo = (application as ClearPopApp).repository
            val current = repo.settingsFlow.first()
            val nextEnabled = !current.masterEnabled || current.isPausedAt(System.currentTimeMillis())
            repo.setMasterEnabled(nextEnabled)
            updateTileState(nextEnabled)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun refreshTile() {
        scope.launch {
            val repo = (application as ClearPopApp).repository
            val settings = repo.settingsFlow.first()
            val active = settings.masterEnabled && !settings.isPausedAt(System.currentTimeMillis())
            updateTileState(active)
        }
    }

    private fun updateTileState(active: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (active) "守护中" else "已暂停"
        }
        tile.updateTile()
    }
}
