package com.droidjunkie.multitool.root

import com.droidjunkie.multitool.core.CrashLogger
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class CpuClusterControlState(
    val policyName: String,
    val roleLabel: String,
    val currentGovernor: String,
    val availableGovernors: List<String>,
    val currentFreqMhz: Int,
    val maxFreqMhz: Int
)

data class HardwareTuneState(
    val isRooted: Boolean = false,
    val clusters: List<CpuClusterControlState> = emptyList(),
    val chargeStopNode: String? = null,
    val chargeStopLevelPct: Int = 100,
    val inputSuspended: Boolean = false,
    val zramAlgorithm: String = "Kernel Protected",
    val availableZramAlgorithms: List<String> = emptyList(),
    val tcpCongestion: String = "Kernel Protected",
    val availableTcpAlgorithms: List<String> = emptyList(),
    val persistScriptInstalled: Boolean = false
)

/**
 * Root hardware, thermal, battery charge-stop, ZRAM, and TCP congestion controller.
 * Safely probes sysfs nodes with zero-panic hardened fallbacks and optional boot persistence
 * at /data/adb/service.d/amt_hardware_tune.sh.
 */
object HardwareAndThermalController {
    const val PERSIST_SCRIPT_PATH = "/data/adb/service.d/amt_hardware_tune.sh"

    private val SAFE_TOKEN = Regex("^[A-Za-z0-9_-]{1,32}$")
    private val CHARGE_STOP_NODES = listOf(
        "/sys/devices/platform/google,charger/charge_stop_level",
        "/sys/class/power_supply/battery/charge_control_limit",
        "/sys/class/power_supply/battery/charge_stop_level"
    )
    private val INPUT_SUSPEND_NODES = listOf(
        "/sys/class/power_supply/battery/input_suspend",
        "/sys/class/power_supply/usb/input_suspend"
    )

    suspend fun probeHardwareState(): HardwareTuneState = withContext(Dispatchers.IO) {
        try {
            val rooted = runCatching { Shell.getShell().isRoot }.getOrDefault(false)
            if (!rooted) {
                return@withContext HardwareTuneState(isRooted = false)
            }

            val policyDirs = Shell.cmd("ls -1d /sys/devices/system/cpu/cpufreq/policy* 2>/dev/null").exec().out
                .map { it.trim() }
                .filter { it.isNotBlank() }

            val clusters = policyDirs.mapIndexed { idx, path ->
                val name = path.substringAfterLast('/')
                val role = when (name) {
                    "policy0" -> "Efficiency Cluster"
                    "policy4" -> "Performance Cluster"
                    "policy7", "policy6", "policy8" -> "Prime Cluster"
                    else -> "Cluster ${idx + 1}"
                }
                val gov = readSingle("$path/scaling_governor").ifBlank { "Kernel Protected" }
                val avail = readSingle("$path/scaling_available_governors")
                    .split(Regex("\\s+"))
                    .filter { it.isNotBlank() }
                val curMhz = (readSingle("$path/scaling_cur_freq").toIntOrNull() ?: 0) / 1000
                val maxMhz = (readSingle("$path/cpuinfo_max_freq").toIntOrNull() ?: 0) / 1000
                CpuClusterControlState(name, role, gov, avail, curMhz, maxMhz)
            }

            val stopNode = CHARGE_STOP_NODES.firstOrNull { Shell.cmd("test -e \"$it\"").exec().isSuccess }
            val stopLevel = stopNode?.let { readSingle(it).toIntOrNull()?.coerceIn(70, 100) } ?: 100

            val suspendNode = INPUT_SUSPEND_NODES.firstOrNull { Shell.cmd("test -e \"$it\"").exec().isSuccess }
            val inputSuspended = suspendNode?.let { readSingle(it) == "1" } ?: false

            val zramRaw = readSingle("/sys/block/zram0/comp_algorithm")
            val (activeZram, availZram) = parseBracketedOptions(zramRaw)

            val tcpActive = readSingle("/proc/sys/net/ipv4/tcp_congestion_control").ifBlank { "Kernel Protected" }
            val tcpAvail = readSingle("/proc/sys/net/ipv4/tcp_available_congestion_control")
                .split(Regex("\\s+"))
                .filter { it.isNotBlank() }

            val persistInstalled = Shell.cmd("test -f \"$PERSIST_SCRIPT_PATH\"").exec().isSuccess

            HardwareTuneState(
                isRooted = true,
                clusters = clusters,
                chargeStopNode = stopNode,
                chargeStopLevelPct = stopLevel,
                inputSuspended = inputSuspended,
                zramAlgorithm = activeZram.ifBlank { "Kernel Protected" },
                availableZramAlgorithms = availZram,
                tcpCongestion = tcpActive,
                availableTcpAlgorithms = tcpAvail,
                persistScriptInstalled = persistInstalled
            )
        } catch (e: Exception) {
            CrashLogger.logError("HardwareController", "Hardware probe failed", e)
            HardwareTuneState(isRooted = false)
        }
    }

    suspend fun setClusterGovernor(policyName: String, governor: String): Boolean = withContext(Dispatchers.IO) {
        if (!SAFE_TOKEN.matches(policyName) || !SAFE_TOKEN.matches(governor)) return@withContext false
        runCatching {
            Shell.cmd("echo \"$governor\" > \"/sys/devices/system/cpu/cpufreq/$policyName/scaling_governor\"").exec().isSuccess
        }.onFailure {
            CrashLogger.logError("HardwareController", "Failed setting governor $governor on $policyName", it)
        }.getOrDefault(false)
    }

    suspend fun setChargeStopLevel(percent: Int): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val clamped = percent.coerceIn(70, 100)
        runCatching {
            val node = CHARGE_STOP_NODES.firstOrNull { Shell.cmd("test -e \"$it\"").exec().isSuccess }
                ?: return@runCatching false to "Charge-stop sysfs node not present on this kernel."
            val ok = Shell.cmd("echo \"$clamped\" > \"$node\"").exec().isSuccess
            if (ok) true to "Charge stop limit set to $clamped%"
            else false to "Kernel rejected write to $node"
        }.onFailure {
            CrashLogger.logError("HardwareController", "Charge stop write failed", it)
        }.getOrDefault(false to "Charge stop failed")
    }

    suspend fun setInputSuspend(suspend: Boolean): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        runCatching {
            val node = INPUT_SUSPEND_NODES.firstOrNull { Shell.cmd("test -e \"$it\"").exec().isSuccess }
                ?: return@runCatching false to "Bypass charging (input_suspend) node unavailable."
            val value = if (suspend) "1" else "0"
            val ok = Shell.cmd("echo \"$value\" > \"$node\"").exec().isSuccess
            if (ok) true to if (suspend) "Charging paused (bypass mode)" else "Charging resumed"
            else false to "Kernel rejected input_suspend write"
        }.onFailure {
            CrashLogger.logError("HardwareController", "input_suspend write failed", it)
        }.getOrDefault(false to "Bypass toggle failed")
    }

    suspend fun setZramCompression(algorithm: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (!SAFE_TOKEN.matches(algorithm)) return@withContext false to "Invalid ZRAM algorithm"
        runCatching {
            val ok = Shell.cmd("echo \"$algorithm\" > /sys/block/zram0/comp_algorithm").exec().isSuccess
            if (ok) true to "ZRAM compression set to $algorithm"
            else false to "ZRAM busy (requires swapoff/reset) or unsupported"
        }.onFailure {
            CrashLogger.logError("HardwareController", "ZRAM write failed", it)
        }.getOrDefault(false to "ZRAM update failed")
    }

    suspend fun setTcpCongestion(algorithm: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (!SAFE_TOKEN.matches(algorithm)) return@withContext false to "Invalid TCP algorithm"
        runCatching {
            val ok = Shell.cmd("echo \"$algorithm\" > /proc/sys/net/ipv4/tcp_congestion_control").exec().isSuccess
            if (ok) true to "TCP congestion set to $algorithm"
            else false to "Kernel rejected TCP congestion $algorithm"
        }.onFailure {
            CrashLogger.logError("HardwareController", "TCP congestion write failed", it)
        }.getOrDefault(false to "TCP congestion update failed")
    }

    suspend fun saveBootPersistenceScript(state: HardwareTuneState): Pair<Boolean, String> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!Shell.getShell().isRoot) return@runCatching false to "Root required"
                val lines = mutableListOf(
                    "#!/system/bin/sh",
                    "# ColdShell Hardware & Thermal Boot Persistence",
                    "until [ \"\$(getprop sys.boot_completed)\" = \"1\" ]; do sleep 2; done"
                )
                state.clusters.forEach { c ->
                    if (SAFE_TOKEN.matches(c.policyName) && SAFE_TOKEN.matches(c.currentGovernor)) {
                        lines += "echo \"${c.currentGovernor}\" > /sys/devices/system/cpu/cpufreq/${c.policyName}/scaling_governor 2>/dev/null"
                    }
                }
                if (state.chargeStopNode != null && state.chargeStopLevelPct in 70..100) {
                    lines += "echo \"${state.chargeStopLevelPct}\" > \"${state.chargeStopNode}\" 2>/dev/null"
                }
                if (SAFE_TOKEN.matches(state.tcpCongestion)) {
                    lines += "echo \"${state.tcpCongestion}\" > /proc/sys/net/ipv4/tcp_congestion_control 2>/dev/null"
                }
                val script = lines.joinToString("\n")
                val cmd = """
                    mkdir -p /data/adb/service.d && \
                    cat <<'EOF' > "$PERSIST_SCRIPT_PATH"
                    $script
                    EOF
                    chmod 755 "$PERSIST_SCRIPT_PATH"
                """.trimIndent()
                val ok = Shell.cmd(cmd).exec().isSuccess
                if (ok) true to "Saved boot script -> $PERSIST_SCRIPT_PATH"
                else false to "Failed writing boot persistence script"
            }.onFailure {
                CrashLogger.logError("HardwareController", "Persist script write failed", it)
            }.getOrDefault(false to "Persist script write failed")
        }

    suspend fun removeBootPersistenceScript(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            Shell.cmd("rm -f \"$PERSIST_SCRIPT_PATH\"").exec().isSuccess
        }.getOrDefault(false)
    }

    internal fun parseBracketedOptions(raw: String): Pair<String, List<String>> {
        if (raw.isBlank()) return "" to emptyList()
        var active = ""
        val options = mutableListOf<String>()
        raw.trim().split(Regex("\\s+")).forEach { tok ->
            if (tok.startsWith("[") && tok.endsWith("]") && tok.length > 2) {
                val clean = tok.substring(1, tok.length - 1)
                active = clean
                options += clean
            } else if (tok.isNotBlank()) {
                options += tok
            }
        }
        return active to options
    }

    private fun readSingle(path: String): String = runCatching {
        Shell.cmd("cat \"$path\" 2>/dev/null").exec().out.firstOrNull()?.trim().orEmpty()
    }.getOrDefault("")
}
