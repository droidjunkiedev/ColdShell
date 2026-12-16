package com.droidjunkie.multitool.shell

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import com.droidjunkie.multitool.adb.LocalAdbClient
import com.droidjunkie.multitool.core.CrashLogger
import com.droidjunkie.multitool.core.FaultIsolatedScope
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

enum class ShellBackend(val badgeLabel: String) {
    ROOT("Root (UID 0)"),
    LOCAL_ADB("ADB Active (UID 2000)"),
    UNPRIVILEGED("Standard Mode")
}

@Immutable
data class ShellRouterStatus(
    val activeBackend: ShellBackend = ShellBackend.UNPRIVILEGED,
    val hasWriteSecureSettings: Boolean = false,
    val rootReady: Boolean = false,
    val localAdbReady: Boolean = false
)

@Immutable
data class ShellRouteResult(
    val executed: Boolean,
    val success: Boolean,
    val backendUsed: ShellBackend,
    val command: String,
    val output: String
)

/**
 * Self-contained 3-tier privileged command router:
 * Root (UID 0) -> Built-In Wireless ADB (UID 2000 on 127.0.0.1) -> Unprivileged Standard Mode.
 */
object UnifiedShellRouter {
    private const val SUBSYSTEM = "UnifiedShellRouter"
    private val selfGrantAttempted = AtomicBoolean(false)

    private val _status = MutableStateFlow(ShellRouterStatus())
    val status: StateFlow<ShellRouterStatus> = _status.asStateFlow()

    internal fun resolveBackendPriority(
        rootReady: Boolean,
        localAdbReady: Boolean
    ): ShellBackend = when {
        rootReady -> ShellBackend.ROOT
        localAdbReady -> ShellBackend.LOCAL_ADB
        else -> ShellBackend.UNPRIVILEGED
    }

    suspend fun probe(context: Context): ShellRouterStatus =
        FaultIsolatedScope.runIsolated(SUBSYSTEM, fallback = _status.value) {
            val rootOk = runCatching { Shell.getShell().isRoot }.getOrDefault(false)
            val adbState = LocalAdbClient.state.value
            val localAdbOk = adbState.isConnected || (adbState.isPaired && adbState.connectPort != null)

            val backend = resolveBackendPriority(rootOk, localAdbOk)
            val hasWss = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_SECURE_SETTINGS
            ) == PackageManager.PERMISSION_GRANTED

            val snapshot = ShellRouterStatus(
                activeBackend = backend,
                hasWriteSecureSettings = hasWss,
                rootReady = rootOk,
                localAdbReady = localAdbOk
            )
            _status.value = snapshot

            if (!hasWss && backend != ShellBackend.UNPRIVILEGED && selfGrantAttempted.compareAndSet(false, true)) {
                attemptSelfGrantWriteSecureSettings(context, backend)
            }
            snapshot
        }

    suspend fun execute(context: Context, command: String): ShellRouteResult {
        return FaultIsolatedScope.runIsolated(
            subsystem = SUBSYSTEM,
            fallback = ShellRouteResult(
                executed = false,
                success = false,
                backendUsed = ShellBackend.UNPRIVILEGED,
                command = "adb shell \"$command\"",
                output = "[!] Command timed out after 8s."
            )
        ) {
            // 1. Root (UID 0 via libsu)
            if (runCatching { Shell.getShell().isRoot }.getOrDefault(false)) {
                ensureWriteSecureSettingsOnce(context, ShellBackend.ROOT)
                val res = Shell.cmd(command).exec()
                val text = (res.out + res.err).joinToString("\n").ifBlank {
                    if (res.isSuccess) "[OK] Executed via Root (UID 0)." else "[!] Exit code ${res.code}"
                }
                return@runIsolated ShellRouteResult(true, res.isSuccess, ShellBackend.ROOT, command, text)
            }

            // 2. Built-In Local Wireless ADB (UID 2000 on 127.0.0.1 persistent shell)
            val adbState = LocalAdbClient.state.value
            if (adbState.connectPort != null && (adbState.isPaired || adbState.isConnected)) {
                val res = LocalAdbClient.executeShell(context, command, adbState.connectPort)
                if (res.success || res.exitCode >= 0) {
                    ensureWriteSecureSettingsOnce(context, ShellBackend.LOCAL_ADB)
                    return@runIsolated ShellRouteResult(
                        executed = true,
                        success = res.success,
                        backendUsed = ShellBackend.LOCAL_ADB,
                        command = command,
                        output = res.output.ifBlank {
                            if (res.success) "[OK] Executed via Built-In Wireless ADB (UID 2000)."
                            else "[!] Exit code ${res.exitCode}"
                        }
                    )
                }
            }

            // 3. Unprivileged Standard Mode fallback
            ShellRouteResult(
                executed = false,
                success = false,
                backendUsed = ShellBackend.UNPRIVILEGED,
                command = "adb shell \"$command\"",
                output = "[WARN] Pair Built-In Wireless ADB (127.0.0.1) to run directly, or execute:\n> adb shell \"$command\""
            )
        }
    }

    private suspend fun ensureWriteSecureSettingsOnce(context: Context, backend: ShellBackend) {
        val alreadyGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED
        if (!alreadyGranted && selfGrantAttempted.compareAndSet(false, true)) {
            attemptSelfGrantWriteSecureSettings(context, backend)
        }
    }

    private suspend fun attemptSelfGrantWriteSecureSettings(context: Context, backend: ShellBackend) {
        val grantCmd = "pm grant ${context.packageName} android.permission.WRITE_SECURE_SETTINGS"
        runCatching {
            when (backend) {
                ShellBackend.ROOT -> Shell.cmd(grantCmd).exec()
                ShellBackend.LOCAL_ADB -> LocalAdbClient.executeShell(context, grantCmd)
                ShellBackend.UNPRIVILEGED -> Unit
            }
            val nowGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_SECURE_SETTINGS
            ) == PackageManager.PERMISSION_GRANTED
            _status.value = _status.value.copy(hasWriteSecureSettings = nowGranted)
        }.onFailure {
            CrashLogger.logError(SUBSYSTEM, "Self-grant WRITE_SECURE_SETTINGS failed", it)
        }
    }
}
