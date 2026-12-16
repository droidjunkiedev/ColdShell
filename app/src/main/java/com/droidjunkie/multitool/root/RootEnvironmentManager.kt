package com.droidjunkie.multitool.root

import com.droidjunkie.multitool.core.CrashLogger
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class RootProvider(val displayName: String) {
    MAGISK("Magisk"),
    KERNELSU("KernelSU"),
    APATCH("APatch"),
    LEGACY_SU("Legacy su"),
    UNROOTED("Unrooted")
}

enum class PowerAction(val label: String, val description: String, val shellCommand: String) {
    SYSTEM("System", "Normal OS reboot", "reboot"),
    RECOVERY("Recovery", "Reboot into Recovery mode", "reboot recovery"),
    BOOTLOADER("Bootloader", "Reboot into fastboot bootloader", "reboot bootloader"),
    FASTBOOTD("FastbootD", "Reboot into userspace fastbootd", "reboot fastboot"),
    SAFE_MODE("Safe Mode", "Reboot into Android Safe Mode", "setprop persist.sys.safemode 1 && reboot"),
    SOFT_REBOOT("Soft Reboot", "Restart Android Zygote userspace", "setprop ctl.restart zygote")
}

data class InstalledRootModule(
    val id: String,
    val name: String,
    val version: String,
    val author: String,
    val description: String,
    val isDisabled: Boolean,
    val isPendingRemoval: Boolean,
    val isPendingUpdate: Boolean
)

data class RootEnvironmentState(
    val isRooted: Boolean = false,
    val provider: RootProvider = RootProvider.UNROOTED,
    val providerVersion: String = "Read-Only Mode",
    val activeSlotSuffix: String = "",
    val selinuxMode: String = "Enforcing",
    val selinuxProtected: Boolean = false,
    val zygiskEnabled: Boolean = false,
    val zygiskEngine: String = "Off",
    val denyListEnforced: Boolean = false,
    val globalMountNamespace: Boolean = false,
    val supportsMagiskPolicy: Boolean = false,
    val blockDeviceAccessible: Boolean = false,
    val bootloopGuardInstalled: Boolean = false,
    val hardenedHint: String = "Unrooted"
)

data class ResetPropPreset(
    val label: String,
    val key: String,
    val value: String,
    val description: String
)

/**
 * Provider-agnostic root environment controller powered by libsu on Dispatchers.IO.
 * Guarantees zero-panic read-only fallbacks on unrooted devices and GrapheneOS.
 */
object RootEnvironmentManager {
    private val SAFE_MODULE_ID = Regex("^[A-Za-z0-9._-]+$")
    private val SAFE_PROP_KEY = Regex("^[A-Za-z0-9._-]+$")
    private val SAFE_PROP_VAL = Regex("^[A-Za-z0-9._:/ -]{0,128}$")

    const val BOOTLOOP_GUARD_POST_FS = "/data/adb/post-fs-data.d/amt_bootloop_guard.sh"
    const val BOOTLOOP_GUARD_SERVICE = "/data/adb/service.d/amt_bootloop_reset.sh"

    val carrierResetPropPresets: List<ResetPropPreset> = listOf(
        ResetPropPreset("Enable VoLTE Override", "persist.dbg.volte_avail_ovr", "1", "Forces IMS VoLTE flag via resetprop"),
        ResetPropPreset("Enable VoWiFi Override", "persist.dbg.wfc_avail_ovr", "1", "Forces Wi-Fi Calling availability flag"),
        ResetPropPreset("Enable VT Calling", "persist.dbg.vt_avail_ovr", "1", "Enables IMS video-telephony flag"),
        ResetPropPreset("5G NR SA/NSA Mode", "persist.radio.5g_mode_pref", "1", "Prefers 5G NR where modem supports it")
    )

    suspend fun probeEnvironment(isGrapheneOS: Boolean = false): RootEnvironmentState =
        withContext(Dispatchers.IO) {
            try {
                val rooted = runCatching { Shell.getShell().isRoot }.getOrDefault(false)
                val slotSuffix = readPropFallback("ro.boot.slot_suffix")

                if (!rooted) {
                    val seResult = readUnprivilegedSelinux(isGrapheneOS)
                    return@withContext RootEnvironmentState(
                        isRooted = false,
                        provider = RootProvider.UNROOTED,
                        providerVersion = if (isGrapheneOS) "Hardened" else "Unrooted",
                        activeSlotSuffix = slotSuffix,
                        selinuxMode = seResult.first,
                        selinuxProtected = seResult.second,
                        zygiskEnabled = false,
                        zygiskEngine = "Off",
                        denyListEnforced = false,
                        globalMountNamespace = false,
                        supportsMagiskPolicy = false,
                        blockDeviceAccessible = false,
                        bootloopGuardInstalled = false,
                        hardenedHint = if (isGrapheneOS) "Hardened" else "Unrooted"
                    )
                }

                // Dynamically probe active root provider without assuming Magisk or SuperSU
                val magiskVer = execSingleLine("magisk -v 2>/dev/null")
                val ksuVer = if (magiskVer.isBlank()) execSingleLine("ksud -V 2>/dev/null") else ""
                val apatchVer = if (magiskVer.isBlank() && ksuVer.isBlank()) execSingleLine("apd -V 2>/dev/null") else ""
                val suVer = execSingleLine("su -v 2>/dev/null")

                val (provider, versionLabel) = classifyProvider(magiskVer, ksuVer, apatchVer, suVer)
                val activeSlot = execSingleLine("getprop ro.boot.slot_suffix").ifBlank { slotSuffix }
                val selinuxRaw = execSingleLine("getenforce 2>/dev/null")
                val selinuxMode = selinuxRaw.ifBlank { "Kernel Protected" }
                val selinuxProtected = selinuxRaw.isBlank()

                val isMagisk = provider == RootProvider.MAGISK
                val zygiskVal = if (isMagisk) {
                    parseSqliteInt(execSingleLine("magisk --sqlite \"SELECT value FROM settings WHERE key='zygisk'\" 2>/dev/null"))
                } else {
                    null
                }
                val hasZygiskNext = Shell.cmd("test -d /data/adb/modules/zygisksu && ! test -f /data/adb/modules/zygisksu/disable").exec().isSuccess
                val hasReZygisk = Shell.cmd("test -d /data/adb/modules/rezygisk && ! test -f /data/adb/modules/rezygisk/disable").exec().isSuccess
                val zygiskEngine = detectZygiskEngine(
                    builtInEnabled = zygiskVal == 1,
                    hasZygiskNext = hasZygiskNext,
                    hasReZygisk = hasReZygisk
                )

                val denyVal = if (isMagisk) {
                    val statusRes = Shell.cmd("magisk --denylist status 2>&1").exec()
                    val combined = (statusRes.out + statusRes.err).joinToString(" ").lowercase()
                    when {
                        combined.contains("enforced") || combined.contains("enabled") -> 1
                        combined.contains("disabled") -> 0
                        else -> parseSqliteInt(execSingleLine("magisk --sqlite \"SELECT value FROM settings WHERE key='denylist'\" 2>/dev/null"))
                    }
                } else {
                    null
                }
                val mntNsVal = if (isMagisk) {
                    parseSqliteInt(execSingleLine("magisk --sqlite \"SELECT value FROM settings WHERE key='mnt_ns'\" 2>/dev/null"))
                } else {
                    null
                }

                val blockOk = runCatching {
                    Shell.cmd("test -d /dev/block/by-name").exec().isSuccess
                }.getOrDefault(false)

                val bootloopGuard = runCatching {
                    Shell.cmd("test -f \"$BOOTLOOP_GUARD_POST_FS\"").exec().isSuccess
                }.getOrDefault(false)

                RootEnvironmentState(
                    isRooted = true,
                    provider = provider,
                    providerVersion = versionLabel,
                    activeSlotSuffix = activeSlot,
                    selinuxMode = selinuxMode,
                    selinuxProtected = selinuxProtected,
                    zygiskEnabled = zygiskEngine != "Off",
                    zygiskEngine = zygiskEngine,
                    denyListEnforced = denyVal == 1,
                    // In Magisk settings, mnt_ns == 0 means Global Mount Namespace
                    globalMountNamespace = mntNsVal == 0,
                    supportsMagiskPolicy = isMagisk,
                    blockDeviceAccessible = blockOk,
                    bootloopGuardInstalled = bootloopGuard,
                    hardenedHint = if (blockOk) provider.displayName else "Kernel Protected"
                )
            } catch (e: Exception) {
                CrashLogger.logError("RootEnvironment", "Root environment probe failed", e)
                RootEnvironmentState(
                    isRooted = false,
                    provider = RootProvider.UNROOTED,
                    providerVersion = if (isGrapheneOS) "Hardened" else "Unavailable",
                    hardenedHint = if (isGrapheneOS) "Hardened" else "Kernel Protected"
                )
            }
        }

    suspend fun setBootloopGuardEnabled(enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            if (!Shell.getShell().isRoot) return@runCatching false
            if (!enabled) {
                Shell.cmd("rm -f \"$BOOTLOOP_GUARD_POST_FS\" \"$BOOTLOOP_GUARD_SERVICE\" /data/adb/.amt_boot_count").exec().isSuccess
            } else {
                val postFsScript = """
                    #!/system/bin/sh
                    # ColdShell Anti-Bootloop Guard
                    COUNT_FILE="/data/adb/.amt_boot_count"
                    COUNT=0
                    [ -f "${'$'}COUNT_FILE" ] && COUNT=${'$'}(cat "${'$'}COUNT_FILE" 2>/dev/null || echo 0)
                    COUNT=${'$'}((COUNT + 1))
                    echo "${'$'}COUNT" > "${'$'}COUNT_FILE"
                    if [ "${'$'}COUNT" -ge 3 ]; then
                      for mod in /data/adb/modules/*; do
                        [ -d "${'$'}mod" ] && touch "${'$'}mod/disable"
                      done
                      echo "0" > "${'$'}COUNT_FILE"
                    fi
                """.trimIndent()
                val serviceScript = """
                    #!/system/bin/sh
                    # Reset bootloop counter once Android finishes booting cleanly
                    until [ "${'$'}(getprop sys.boot_completed)" = "1" ]; do sleep 2; done
                    echo "0" > /data/adb/.amt_boot_count
                """.trimIndent()
                val cmd = """
                    mkdir -p /data/adb/post-fs-data.d /data/adb/service.d && \
                    cat <<'EOF' > "$BOOTLOOP_GUARD_POST_FS"
                    $postFsScript
                    EOF
                    chmod 755 "$BOOTLOOP_GUARD_POST_FS" && \
                    cat <<'EOF' > "$BOOTLOOP_GUARD_SERVICE"
                    $serviceScript
                    EOF
                    chmod 755 "$BOOTLOOP_GUARD_SERVICE"
                """.trimIndent()
                Shell.cmd(cmd).exec().isSuccess
            }
        }.onFailure {
            CrashLogger.logError("RootEnvironment", "Failed updating bootloop guard", it)
        }.getOrDefault(false)
    }

    suspend fun getResetProp(key: String): String = withContext(Dispatchers.IO) {
        val k = key.trim()
        if (!SAFE_PROP_KEY.matches(k)) return@withContext ""
        runCatching {
            if (Shell.getShell().isRoot) {
                val res = execSingleLine("resetprop \"$k\" 2>/dev/null")
                res.ifBlank { execSingleLine("getprop \"$k\" 2>/dev/null") }
            } else {
                readPropFallback(k)
            }
        }.getOrDefault("")
    }

    suspend fun setResetProp(key: String, value: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val k = key.trim()
        val v = value.trim()
        if (!SAFE_PROP_KEY.matches(k) || !SAFE_PROP_VAL.matches(v)) {
            return@withContext false to "Invalid property key or value characters."
        }
        runCatching {
            if (!Shell.getShell().isRoot) return@runCatching false to "Root required for resetprop."
            val hasResetprop = Shell.cmd("command -v resetprop >/dev/null 2>&1").exec().isSuccess
            val cmd = if (hasResetprop) {
                "resetprop -n \"$k\" \"$v\""
            } else {
                "setprop \"$k\" \"$v\""
            }
            val r = Shell.cmd(cmd).exec()
            if (r.isSuccess) true to "Set $k = $v"
            else false to (r.err.joinToString(" ").ifBlank { "Command failed (exit ${r.code})" })
        }.onFailure {
            CrashLogger.logError("RootEnvironment", "resetprop $k failed", it)
        }.getOrDefault(false to "resetprop failed")
    }

    suspend fun listInstalledModules(): List<InstalledRootModule> = withContext(Dispatchers.IO) {
        try {
            if (!runCatching { Shell.getShell().isRoot }.getOrDefault(false)) {
                return@withContext emptyList()
            }
            val dirs = Shell.cmd("ls -1 /data/adb/modules 2>/dev/null").exec().out
                .map { it.trim() }
                .filter { it.isNotBlank() && SAFE_MODULE_ID.matches(it) }

            dirs.mapNotNull { id ->
                val base = "/data/adb/modules/$id"
                val propLines = Shell.cmd("cat \"$base/module.prop\" 2>/dev/null").exec().out
                if (propLines.isEmpty()) return@mapNotNull null
                val hasDisable = Shell.cmd("test -f \"$base/disable\"").exec().isSuccess
                val hasRemove = Shell.cmd("test -f \"$base/remove\"").exec().isSuccess
                val hasUpdate = Shell.cmd("test -f \"$base/update\"").exec().isSuccess
                parseModuleProp(
                    fallbackId = id,
                    propText = propLines.joinToString("\n"),
                    isDisabled = hasDisable,
                    isPendingRemoval = hasRemove,
                    isPendingUpdate = hasUpdate
                )
            }.sortedBy { it.name.lowercase() }
        } catch (e: Exception) {
            CrashLogger.logError("RootEnvironment", "Failed listing /data/adb/modules", e)
            emptyList()
        }
    }

    suspend fun setModuleEnabled(moduleId: String, enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (!SAFE_MODULE_ID.matches(moduleId)) return@withContext false
        runCatching {
            val cmd = if (enabled) {
                "rm -f \"/data/adb/modules/$moduleId/disable\""
            } else {
                "touch \"/data/adb/modules/$moduleId/disable\""
            }
            Shell.cmd(cmd).exec().isSuccess
        }.onFailure {
            CrashLogger.logError("RootEnvironment", "Toggle module $moduleId failed", it)
        }.getOrDefault(false)
    }

    suspend fun setModulePendingRemoval(moduleId: String, pendingRemoval: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            if (!SAFE_MODULE_ID.matches(moduleId)) return@withContext false
            runCatching {
                val cmd = if (pendingRemoval) {
                    "touch \"/data/adb/modules/$moduleId/remove\""
                } else {
                    "rm -f \"/data/adb/modules/$moduleId/remove\""
                }
                Shell.cmd(cmd).exec().isSuccess
            }.onFailure {
                CrashLogger.logError("RootEnvironment", "Flag remove module $moduleId failed", it)
            }.getOrDefault(false)
        }

    suspend fun setSelinuxEnforcing(enforcing: Boolean): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            Shell.cmd(if (enforcing) "setenforce 1" else "setenforce 0").exec().isSuccess
        }.onFailure {
            CrashLogger.logError("RootEnvironment", "setenforce toggle failed", it)
        }.getOrDefault(false)
    }

    suspend fun setZygiskEnabled(enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val v = if (enabled) 1 else 0
            Shell.cmd("magisk --sqlite \"REPLACE INTO settings (key,value) VALUES('zygisk',$v);\"").exec().isSuccess
        }.onFailure {
            CrashLogger.logError("RootEnvironment", "Failed toggling Zygisk", it)
        }.getOrDefault(false)
    }

    suspend fun setDenyListEnforced(enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val v = if (enabled) 1 else 0
            val cliOk = Shell.cmd(if (enabled) "magisk --denylist enable" else "magisk --denylist disable").exec().isSuccess
            val dbOk = Shell.cmd("magisk --sqlite \"REPLACE INTO settings (key,value) VALUES('denylist',$v);\"").exec().isSuccess
            cliOk || dbOk
        }.onFailure {
            CrashLogger.logError("RootEnvironment", "Failed toggling DenyList", it)
        }.getOrDefault(false)
    }

    suspend fun setGlobalMountNamespace(enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            // Magisk mnt_ns: 0 = Global, 1 = Inherited
            val v = if (enabled) 0 else 1
            Shell.cmd("magisk --sqlite \"REPLACE INTO settings (key,value) VALUES('mnt_ns',$v);\"").exec().isSuccess
        }.onFailure {
            CrashLogger.logError("RootEnvironment", "Failed updating mnt_ns", it)
        }.getOrDefault(false)
    }

    suspend fun executePowerAction(action: PowerAction): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            if (!Shell.getShell().isRoot) return@runCatching false
            Shell.cmd(action.shellCommand).exec().isSuccess
        }.onFailure {
            CrashLogger.logError("RootEnvironment", "Power action ${action.name} failed", it)
        }.getOrDefault(false)
    }

    internal fun detectZygiskEngine(
        builtInEnabled: Boolean,
        hasZygiskNext: Boolean,
        hasReZygisk: Boolean
    ): String = when {
        hasReZygisk -> "ReZygisk"
        hasZygiskNext -> "Zygisk Next"
        builtInEnabled -> "Built-in"
        else -> "Off"
    }

    internal fun classifyProvider(
        magiskVer: String,
        ksuVer: String,
        apatchVer: String,
        suVer: String
    ): Pair<RootProvider, String> {
        val m = magiskVer.trim()
        val k = ksuVer.trim()
        val a = apatchVer.trim()
        val s = suVer.trim()
        return when {
            m.isNotEmpty() -> RootProvider.MAGISK to m
            k.isNotEmpty() -> RootProvider.KERNELSU to k
            a.isNotEmpty() -> RootProvider.APATCH to a
            s.contains("magisk", ignoreCase = true) -> RootProvider.MAGISK to s
            s.contains("kernelsu", ignoreCase = true) || s.contains("ksu", ignoreCase = true) -> RootProvider.KERNELSU to s
            s.contains("apatch", ignoreCase = true) -> RootProvider.APATCH to s
            s.isNotEmpty() -> RootProvider.LEGACY_SU to s
            else -> RootProvider.LEGACY_SU to "Root Active"
        }
    }

    internal fun parseModuleProp(
        fallbackId: String,
        propText: String,
        isDisabled: Boolean,
        isPendingRemoval: Boolean,
        isPendingUpdate: Boolean
    ): InstalledRootModule {
        val map = mutableMapOf<String, String>()
        propText.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEach
            val eq = trimmed.indexOf('=')
            if (eq > 0) {
                val key = trimmed.substring(0, eq).trim()
                val value = trimmed.substring(eq + 1).trim()
                map[key] = value
            }
        }
        return InstalledRootModule(
            id = map["id"]?.ifBlank { fallbackId } ?: fallbackId,
            name = map["name"]?.ifBlank { fallbackId } ?: fallbackId,
            version = map["version"]?.ifBlank { "1.0" } ?: "1.0",
            author = map["author"]?.ifBlank { "Unknown" } ?: "Unknown",
            description = map["description"].orEmpty(),
            isDisabled = isDisabled,
            isPendingRemoval = isPendingRemoval,
            isPendingUpdate = isPendingUpdate
        )
    }

    internal fun parseSqliteInt(raw: String): Int? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return null
        val afterEq = cleaned.substringAfterLast('=', cleaned).trim()
        return afterEq.toIntOrNull()
    }

    private fun execSingleLine(cmd: String): String = runCatching {
        Shell.cmd(cmd).exec().out.firstOrNull()?.trim().orEmpty()
    }.getOrDefault("")

    private fun readPropFallback(key: String): String = runCatching {
        val cls = Class.forName("android.os.SystemProperties")
        (cls.getMethod("get", String::class.java).invoke(null, key) as? String)?.trim().orEmpty()
    }.getOrDefault("")

    private fun readUnprivilegedSelinux(isGrapheneOS: Boolean): Pair<String, Boolean> {
        val f = File("/sys/fs/selinux/enforce")
        val content = runCatching {
            if (f.exists() && f.canRead()) f.readText().trim() else null
        }.getOrNull()
        return when (content) {
            "1" -> "Enforcing" to false
            "0" -> "Permissive" to false
            else -> (if (isGrapheneOS) "Hardened" else "Kernel Protected") to true
        }
    }
}
