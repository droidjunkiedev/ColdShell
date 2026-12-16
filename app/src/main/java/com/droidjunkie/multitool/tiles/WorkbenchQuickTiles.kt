package com.droidjunkie.multitool.tiles

import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.droidjunkie.multitool.adb.LocalAdbClient
import com.droidjunkie.multitool.core.CrashLogger
import com.droidjunkie.multitool.root.PrivacyAndIntegrityManager
import com.droidjunkie.multitool.root.RootEnvironmentManager
import com.droidjunkie.multitool.shell.PrivilegedShellBridge
import com.droidjunkie.multitool.shell.UnifiedShellRouter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 1. SELinux Toggle Quick Settings Tile (Enforcing <-> Permissive when rooted; Hardened read-only otherwise).
 */
class SelinuxToggleTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            val env = RootEnvironmentManager.probeEnvironment()
            if (!env.isRooted || env.selinuxProtected) {
                Toast.makeText(applicationContext, "Root required for SELinux toggle", Toast.LENGTH_SHORT).show()
                syncTile()
                return@launch
            }
            val nextEnforcing = !env.selinuxMode.equals("Enforcing", ignoreCase = true)
            val ok = RootEnvironmentManager.setSelinuxEnforcing(nextEnforcing)
            Toast.makeText(
                applicationContext,
                if (ok) "SELinux: ${if (nextEnforcing) "Enforcing" else "Permissive"}" else "SELinux toggle blocked",
                Toast.LENGTH_SHORT
            ).show()
            syncTile()
        }
    }

    private fun syncTile() {
        val tile = qsTile ?: return
        scope.launch {
            val env = RootEnvironmentManager.probeEnvironment()
            tile.label = "SELinux"
            if (!env.isRooted) {
                tile.state = Tile.STATE_UNAVAILABLE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tile.subtitle = "Unrooted"
            } else {
                val enforcing = env.selinuxMode.equals("Enforcing", ignoreCase = true)
                tile.state = if (enforcing) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tile.subtitle = env.selinuxMode
            }
            tile.updateTile()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

/**
 * 2. 0.75x / 1.0x Speed Quick Settings Tile (instant animation scale toggle via Built-In Wireless ADB or Root).
 */
class FastAnimationsTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            val cur = PrivilegedShellBridge.readAnimationScales(applicationContext)
            val enableFast = cur.animatorScale >= 0.9f
            val target = if (enableFast) 0.75f else 1.0f
            val tStr = String.format(java.util.Locale.US, "%.2f", target)
            val res = UnifiedShellRouter.execute(
                applicationContext,
                "settings put global window_animation_scale $tStr && " +
                    "settings put global transition_animation_scale $tStr && " +
                    "settings put global animator_duration_scale $tStr"
            )
            Toast.makeText(
                applicationContext,
                if (res.success) "Animations set to ${tStr}x (${res.backendUsed.badgeLabel})"
                else "Pair Built-In Wireless ADB or Root to toggle animations",
                Toast.LENGTH_SHORT
            ).show()
            updateTileState()
        }
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        val cur = PrivilegedShellBridge.readAnimationScales(applicationContext)
        val fast = cur.animatorScale <= 0.8f
        tile.label = "0.75x / 1.0x Speed"
        tile.state = if (fast) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = "${cur.animatorScale}x"
        }
        tile.updateTile()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

/**
 * 3. Caffeine Quick Settings Tile (keeps screen awake up to 30 minutes).
 */
class CaffeineTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        try {
            if (wakeLock?.isHeld == true) {
                runCatching { wakeLock?.release() }
                wakeLock = null
                Toast.makeText(applicationContext, "Caffeine OFF", Toast.LENGTH_SHORT).show()
            } else {
                val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
                @Suppress("DEPRECATION")
                val wl = pm?.newWakeLock(
                    PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ON_AFTER_RELEASE,
                    "AndroidMultiTool:CaffeineTile"
                )
                wl?.acquire(30L * 60L * 1000L)
                wakeLock = wl
                Toast.makeText(applicationContext, "Caffeine ON (30 min)", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            CrashLogger.logError("CaffeineTile", "WakeLock toggle failed", e)
        }
        syncTile()
    }

    private fun syncTile() {
        val tile = qsTile ?: return
        val active = wakeLock?.isHeld == true
        tile.label = "Caffeine"
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (active) "Awake (30m)" else "Off"
        }
        tile.updateTile()
    }

    companion object {
        @Volatile
        private var wakeLock: PowerManager.WakeLock? = null
    }
}

/**
 * 4. AMT Wireless ADB Quick Settings Tile — one-tap reconnect to 127.0.0.1 after reboot
 * using saved RSA keys and NsdManager mDNS discovery.
 */
class WirelessAdbTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onStartListening() {
        super.onStartListening()
        LocalAdbClient.loadSavedStateOnly(applicationContext)
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            val res = LocalAdbClient.reconnect(applicationContext)
            UnifiedShellRouter.probe(applicationContext)
            if (res.success) {
                Toast.makeText(applicationContext, "ColdShell Wireless ADB Connected (UID 2000)", Toast.LENGTH_SHORT).show()
            } else {
                val wirelessOn = isWirelessAdbOn()
                if (!wirelessOn) {
                    PrivilegedShellBridge.openWirelessDebuggingSettings(applicationContext)
                    Toast.makeText(applicationContext, "Enable Wireless Debugging, then tap tile to reconnect", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(applicationContext, res.output, Toast.LENGTH_SHORT).show()
                }
            }
            syncTile()
        }
    }

    private fun isWirelessAdbOn(): Boolean = runCatching {
        Settings.Global.getInt(contentResolver, "adb_wifi_enabled", 0) == 1
    }.getOrDefault(false)

    private fun syncTile() {
        val tile = qsTile ?: return
        val adbState = LocalAdbClient.state.value
        val connected = adbState.isConnected
        tile.label = "ColdShell Wireless ADB"
        tile.state = if (connected) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                connected -> "UID 2000 Active"
                adbState.isPaired -> "Tap to Reconnect"
                isWirelessAdbOn() -> "Ready to Pair"
                else -> "Disconnected"
            }
        }
        tile.updateTile()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

/**
 * 5. Force Deep Doze Quick Settings Tile — triggers `dumpsys deviceidle force-idle` via
 * Built-In Wireless ADB (UID 2000) or Root (UID 0).
 */
class ForceDeepDozeTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            val nextForce = !isForcedDoze
            val cmd = if (nextForce) "dumpsys deviceidle force-idle" else "dumpsys deviceidle unforce"
            val res = UnifiedShellRouter.execute(applicationContext, cmd)
            if (res.success) {
                isForcedDoze = nextForce
                Toast.makeText(
                    applicationContext,
                    if (nextForce) "Deep Doze Forced (${res.backendUsed.badgeLabel})" else "Doze Restored to Normal",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                Toast.makeText(
                    applicationContext,
                    "Connect Built-In Wireless ADB or Root to force Deep Doze",
                    Toast.LENGTH_SHORT
                ).show()
            }
            syncTile()
        }
    }

    private fun syncTile() {
        val tile = qsTile ?: return
        tile.label = "Force Deep Doze"
        tile.state = if (isForcedDoze) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (isForcedDoze) "Idle Forced" else "Normal"
        }
        tile.updateTile()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var isForcedDoze: Boolean = false
    }
}

/**
 * 6. Systemless Hosts Quick Settings Tile (toggles AMT systemless /etc/hosts ad-block overlay).
 */
class SystemlessHostsTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            val state = PrivacyAndIntegrityManager.probeIntegrityState()
            val (_, msg) = PrivacyAndIntegrityManager.setSystemlessHostsEnabled(!state.systemlessHostsActive)
            Toast.makeText(applicationContext, msg, Toast.LENGTH_SHORT).show()
            syncTile()
        }
    }

    private fun syncTile() {
        val tile = qsTile ?: return
        scope.launch {
            val env = RootEnvironmentManager.probeEnvironment()
            val state = PrivacyAndIntegrityManager.probeIntegrityState()
            tile.label = "Hosts Shield"
            if (!env.isRooted) {
                tile.state = Tile.STATE_UNAVAILABLE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tile.subtitle = "Unrooted"
            } else {
                tile.state = if (state.systemlessHostsActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = if (state.systemlessHostsActive) "Active" else "Disabled"
                }
            }
            tile.updateTile()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
