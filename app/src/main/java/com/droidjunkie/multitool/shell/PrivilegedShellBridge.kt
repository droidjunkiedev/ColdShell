package com.droidjunkie.multitool.shell

import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.droidjunkie.multitool.adb.LocalAdbClient
import com.droidjunkie.multitool.core.CrashLogger
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

enum class PrivilegedBackend(val badgeLabel: String) {
    ROOT_LIBSU("Root (UID 0)"),
    LOCAL_ADB_ACTIVE("ADB Active (UID 2000)"),
    LOCAL_ADB_PAIRED("Wireless ADB Ready"),
    UNPRIVILEGED("Standard Mode")
}

data class PrivilegedBridgeStatus(
    val backend: PrivilegedBackend,
    val wirelessAdbEnabled: Boolean,
    val adbEnabled: Boolean,
    val canExecuteDirect: Boolean,
    val statusDetail: String
)

data class AnimationScales(
    val windowScale: Float = 1.0f,
    val transitionScale: Float = 1.0f,
    val animatorScale: Float = 1.0f
)

data class BridgeCommandResult(
    val executed: Boolean,
    val success: Boolean,
    val command: String,
    val output: String
)

/**
 * Built-in Wireless ADB (UID 2000) and Root (UID 0) execution bridge with graceful
 * copyable `adb shell` fallback on unprivileged or hardened GrapheneOS devices.
 */
object PrivilegedShellBridge {
    private val SAFE_PKG = Regex("^[A-Za-z0-9._]{3,128}$")
    private val ALLOWED_APPOPS = setOf(
        "RUN_IN_BACKGROUND",
        "RUN_ANY_IN_BACKGROUND",
        "WAKE_LOCK",
        "BOOT_COMPLETED",
        "READ_CLIPBOARD"
    )

    suspend fun probeStatus(context: Context): PrivilegedBridgeStatus = withContext(Dispatchers.IO) {
        val adbEnabled = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        }.getOrDefault(false)

        val wirelessAdb = runCatching {
            Settings.Global.getInt(context.contentResolver, "adb_wifi_enabled", 0) == 1
        }.getOrDefault(false)

        val rooted = runCatching { Shell.getShell().isRoot }.getOrDefault(false)
        val adbState = LocalAdbClient.state.value

        val backend = when {
            rooted -> PrivilegedBackend.ROOT_LIBSU
            adbState.isConnected -> PrivilegedBackend.LOCAL_ADB_ACTIVE
            adbState.isPaired -> PrivilegedBackend.LOCAL_ADB_PAIRED
            else -> PrivilegedBackend.UNPRIVILEGED
        }

        val detail = when (backend) {
            PrivilegedBackend.ROOT_LIBSU -> "Active Root shell (UID 0) — all tweaks execute directly."
            PrivilegedBackend.LOCAL_ADB_ACTIVE -> "Built-In Wireless ADB persistent shell active (UID 2000)."
            PrivilegedBackend.LOCAL_ADB_PAIRED -> "RSA keys saved locally — tap Reconnect for one-tap UID 2000 access."
            PrivilegedBackend.UNPRIVILEGED -> "Pair Built-In Wireless ADB (127.0.0.1) or copy generated `adb shell` commands."
        }

        PrivilegedBridgeStatus(
            backend = backend,
            wirelessAdbEnabled = wirelessAdb,
            adbEnabled = adbEnabled,
            canExecuteDirect = backend == PrivilegedBackend.ROOT_LIBSU || backend == PrivilegedBackend.LOCAL_ADB_ACTIVE,
            statusDetail = detail
        )
    }

    fun readAnimationScales(context: Context): AnimationScales {
        val resolver = context.contentResolver
        val w = runCatching { Settings.Global.getFloat(resolver, Settings.Global.WINDOW_ANIMATION_SCALE, 1.0f) }.getOrDefault(1.0f)
        val t = runCatching { Settings.Global.getFloat(resolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1.0f) }.getOrDefault(1.0f)
        val a = runCatching { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f) }.getOrDefault(1.0f)
        return AnimationScales(w, t, a)
    }

    suspend fun setAnimationScales(
        windowScale: Float,
        transitionScale: Float,
        animatorScale: Float
    ): BridgeCommandResult {
        val w = String.format(Locale.US, "%.2f", windowScale.coerceIn(0f, 1.5f))
        val t = String.format(Locale.US, "%.2f", transitionScale.coerceIn(0f, 1.5f))
        val a = String.format(Locale.US, "%.2f", animatorScale.coerceIn(0f, 1.5f))
        val cmd = "settings put global window_animation_scale $w && " +
            "settings put global transition_animation_scale $t && " +
            "settings put global animator_duration_scale $a"
        return executePrivileged(cmd)
    }

    suspend fun debloatPackageUser0(packageName: String): BridgeCommandResult {
        val pkg = packageName.trim()
        if (!SAFE_PKG.matches(pkg)) {
            return BridgeCommandResult(false, false, "", "Invalid package name format.")
        }
        return executePrivileged("pm uninstall -k --user 0 $pkg")
    }

    suspend fun restorePackageUser0(packageName: String): BridgeCommandResult {
        val pkg = packageName.trim()
        if (!SAFE_PKG.matches(pkg)) {
            return BridgeCommandResult(false, false, "", "Invalid package name format.")
        }
        return executePrivileged("cmd package install-existing $pkg")
    }

    suspend fun setWindowSizeOverride(widthPx: Int, heightPx: Int): BridgeCommandResult {
        if (widthPx !in 480..4320 || heightPx !in 800..7680) {
            return BridgeCommandResult(false, false, "", "Resolution out of safe bounds (480x800..4320x7680).")
        }
        return executePrivileged("wm size ${widthPx}x${heightPx}")
    }

    suspend fun resetWindowSize(): BridgeCommandResult = executePrivileged("wm size reset")

    suspend fun setWindowDensityOverride(dpi: Int): BridgeCommandResult {
        if (dpi !in 160..840) {
            return BridgeCommandResult(false, false, "", "Density DPI out of safe bounds (160..840).")
        }
        return executePrivileged("wm density $dpi")
    }

    suspend fun resetWindowDensity(): BridgeCommandResult = executePrivileged("wm density reset")

    suspend fun setAppOpMode(packageName: String, opName: String, revoke: Boolean): BridgeCommandResult {
        val pkg = packageName.trim()
        val op = opName.trim().uppercase(Locale.US)
        if (!SAFE_PKG.matches(pkg) || op !in ALLOWED_APPOPS) {
            return BridgeCommandResult(false, false, "", "Invalid package or AppOp ($op).")
        }
        val mode = if (revoke) "ignore" else "allow"
        return executePrivileged("cmd appops set $pkg $op $mode")
    }

    fun openWirelessDebuggingSettings(context: Context): Boolean {
        return runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    suspend fun executePrivileged(shellCmd: String, context: Context? = null): BridgeCommandResult =
        withContext(Dispatchers.IO) {
            try {
                if (context != null) {
                    val routed = UnifiedShellRouter.execute(context, shellCmd)
                    return@withContext BridgeCommandResult(
                        executed = routed.executed,
                        success = routed.success,
                        command = routed.command,
                        output = routed.output
                    )
                }

                if (runCatching { Shell.getShell().isRoot }.getOrDefault(false)) {
                    val res = Shell.cmd(shellCmd).exec()
                    val out = (res.out + res.err).joinToString("\n").ifBlank {
                        if (res.isSuccess) "[OK] Executed cleanly." else "[!] Exit code ${res.code}"
                    }
                    return@withContext BridgeCommandResult(
                        executed = true,
                        success = res.isSuccess,
                        command = shellCmd,
                        output = out
                    )
                }

                BridgeCommandResult(
                    executed = false,
                    success = false,
                    command = "adb shell \"$shellCmd\"",
                    output = "[WARN] Built-In Wireless ADB / Root not active. Pair Local ADB or run:\n> adb shell \"$shellCmd\""
                )
            } catch (e: Exception) {
                CrashLogger.logError("PrivilegedShellBridge", "Command failed: $shellCmd", e)
                BridgeCommandResult(
                    executed = false,
                    success = false,
                    command = shellCmd,
                    output = "[!] ${e.message ?: "Execution blocked"}"
                )
            }
        }
}
