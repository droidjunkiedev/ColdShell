package com.droidjunkie.multitool.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.droidjunkie.multitool.core.CatcherStateManager
import com.droidjunkie.multitool.core.CatcherToggleResult

class CatcherTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileUi()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        super.onClick()
        when (CatcherStateManager.toggleCatcher(this)) {
            CatcherToggleResult.NeedsSystemPermission -> {
                val settingsIntent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val pi = PendingIntent.getActivity(
                        this,
                        2001,
                        settingsIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    startActivityAndCollapse(pi)
                } else {
                    @Suppress("DEPRECATION")
                    startActivityAndCollapse(settingsIntent)
                }
            }

            is CatcherToggleResult.Toggled -> {
                syncTileUi()
            }
        }
    }

    private fun syncTileUi() {
        val tile = qsTile ?: return
        val granted = CatcherStateManager.isSystemPermissionGranted(this)
        val armed = CatcherStateManager.isCatcherArmed(this)

        when {
            !granted -> {
                tile.state = Tile.STATE_INACTIVE
                tile.label = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) "Alert Catcher" else "Grant Access"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "Grant Access"
                }
            }

            armed -> {
                tile.state = Tile.STATE_ACTIVE
                tile.label = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) "Alert Catcher" else "Armed"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "Armed"
                }
            }

            else -> {
                tile.state = Tile.STATE_INACTIVE
                tile.label = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) "Alert Catcher" else "Paused"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "Paused"
                }
            }
        }
        tile.updateTile()
    }
}
