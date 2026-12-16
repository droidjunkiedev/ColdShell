package com.droidjunkie.multitool.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.droidjunkie.multitool.MainActivity
import com.droidjunkie.multitool.data.PreferencesManager

object QuickTileActions {
    const val EXTRA_TILE_ACTION = "com.droidjunkie.multitool.EXTRA_TILE_ACTION"
    const val ACTION_SNAP_CLIPBOARD = "snap_clipboard"
    const val ACTION_QUICK_RECEIPT = "quick_receipt"
    const val ACTION_SCRUB_MEDIA = "scrub_media"
    const val ACTION_FILE_EXPLORER = "file_explorer"
    const val ACTION_TORCH_BEACON = "torch_beacon"
    const val ACTION_CLEAN_LINK = "clean_link"
    const val ACTION_TERMINAL = "terminal"
    const val ACTION_TOTP_2FA = "totp_2fa"

    val allOptions: List<Pair<String, String>> = listOf(
        ACTION_SNAP_CLIPBOARD to "Snap Clipboard",
        ACTION_QUICK_RECEIPT to "Quick Receipt Scan",
        ACTION_SCRUB_MEDIA to "Scrub Media / EXIF",
        ACTION_FILE_EXPLORER to "File Explorer",
        ACTION_TORCH_BEACON to "Torch / Morse SOS",
        ACTION_CLEAN_LINK to "CleanLink & QR",
        ACTION_TERMINAL to "Local Terminal",
        ACTION_TOTP_2FA to "2FA & Passwords"
    )

    fun labelFor(action: String): String =
        allOptions.firstOrNull { it.first == action }?.second ?: "Quick Action"
}

@SuppressLint("StartActivityAndCollapseDeprecated")
private fun TileService.launchWorkbenchAction(action: String, requestCode: Int) {
    val intent = Intent(this, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        putExtra(QuickTileActions.EXTRA_TILE_ACTION, action)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        val pi = PendingIntent.getActivity(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        startActivityAndCollapse(pi)
    } else {
        @Suppress("DEPRECATION")
        startActivityAndCollapse(intent)
    }
}

class SnapClipboardTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        val action = PreferencesManager.getInstance(this).current.quickTile1Action
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            label = QuickTileActions.labelFor(action)
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val action = PreferencesManager.getInstance(this).current.quickTile1Action
        launchWorkbenchAction(action, requestCode = 1001)
    }
}

class QuickReceiptTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        val action = PreferencesManager.getInstance(this).current.quickTile2Action
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            label = QuickTileActions.labelFor(action)
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val action = PreferencesManager.getInstance(this).current.quickTile2Action
        launchWorkbenchAction(action, requestCode = 1002)
    }
}

class CustomActionTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        val action = PreferencesManager.getInstance(this).current.quickTile3Action
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            label = QuickTileActions.labelFor(action)
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val action = PreferencesManager.getInstance(this).current.quickTile3Action
        launchWorkbenchAction(action, requestCode = 1003)
    }
}
