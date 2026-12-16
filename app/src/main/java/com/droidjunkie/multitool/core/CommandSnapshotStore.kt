package com.droidjunkie.multitool.core

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.droidjunkie.multitool.shell.ShellRouteResult
import com.droidjunkie.multitool.shell.UnifiedShellRouter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import java.util.Locale

private val Context.commandSnapshotDataStore by preferencesDataStore(name = "amt_command_snapshots")

enum class SnapshotKind {
    SETTINGS,
    APPOPS,
    DEVICE_CONFIG
}

@Immutable
data class CommandSnapshotEntry(
    val snapshotKey: String,
    val kind: SnapshotKind,
    val namespaceOrPackage: String,
    val targetKeyOrOp: String,
    val priorValue: String,
    val capturedAtMs: Long = System.currentTimeMillis()
)

data class SnapshotParseSpec(
    val snapshotKey: String,
    val kind: SnapshotKind,
    val namespaceOrPackage: String,
    val targetKeyOrOp: String,
    val readCommand: String
)

/**
 * Automatically captures the exact prior value before executing `settings put`,
 * `cmd appops set`, or `cmd device_config put` commands, persists it in DataStore,
 * and builds exact one-tap rollback commands.
 */
object CommandSnapshotStore {
    private val KEY_SNAPSHOTS_JSON = stringPreferencesKey("command_snapshots_v1")
    private val _snapshots = MutableStateFlow<Map<String, CommandSnapshotEntry>>(emptyMap())
    val snapshots: StateFlow<Map<String, CommandSnapshotEntry>> = _snapshots.asStateFlow()

    suspend fun load(context: Context): Map<String, CommandSnapshotEntry> {
        val raw = runCatching {
            context.applicationContext.commandSnapshotDataStore.data.first()[KEY_SNAPSHOTS_JSON].orEmpty()
        }.getOrDefault("")
        val parsed = deserializeSnapshots(raw)
        _snapshots.value = parsed
        return parsed
    }

    /**
     * Parses one or more `&&`-joined commands for snapshot-eligible mutations.
     */
    fun extractSnapshotSpecs(command: String): List<SnapshotParseSpec> {
        val parts = command.split("&&", ";").map { it.trim() }.filter { it.isNotEmpty() }
        val specs = mutableListOf<SnapshotParseSpec>()
        for (part in parts) {
            parseSingleCommandSpec(part)?.let { specs += it }
        }
        return specs
    }

    internal fun parseSingleCommandSpec(singleCmd: String): SnapshotParseSpec? {
        val tokens = singleCmd.trim().split(Regex("\\s+"))
        if (tokens.size < 4) return null

        // settings put <global|system|secure> <key> <value>
        if (tokens[0] == "settings" && tokens[1] == "put" && tokens.size >= 5) {
            val ns = tokens[2].lowercase(Locale.US)
            val key = tokens[3]
            if (ns in setOf("global", "system", "secure")) {
                return SnapshotParseSpec(
                    snapshotKey = "settings:$ns:$key",
                    kind = SnapshotKind.SETTINGS,
                    namespaceOrPackage = ns,
                    targetKeyOrOp = key,
                    readCommand = "settings get $ns $key"
                )
            }
        }

        // cmd appops set <pkg> <op> <mode>
        if (tokens[0] == "cmd" && tokens[1] == "appops" && tokens[2] == "set" && tokens.size >= 6) {
            val pkg = tokens[3]
            val op = tokens[4].uppercase(Locale.US)
            return SnapshotParseSpec(
                snapshotKey = "appops:$pkg:$op",
                kind = SnapshotKind.APPOPS,
                namespaceOrPackage = pkg,
                targetKeyOrOp = op,
                readCommand = "cmd appops get $pkg $op"
            )
        }

        // cmd device_config put <namespace> <flag> <value>
        if (tokens[0] == "cmd" && tokens[1] == "device_config" && tokens[2] == "put" && tokens.size >= 6) {
            val ns = tokens[3]
            val flag = tokens[4]
            return SnapshotParseSpec(
                snapshotKey = "device_config:$ns:$flag",
                kind = SnapshotKind.DEVICE_CONFIG,
                namespaceOrPackage = ns,
                targetKeyOrOp = flag,
                readCommand = "cmd device_config get $ns $flag"
            )
        }

        return null
    }

    /**
     * Parses raw output from `settings get`, `cmd appops get`, or `cmd device_config get`
     * into a normalized prior value string (`"null"` if unset).
     */
    internal fun normalizePriorValue(kind: SnapshotKind, rawOutput: String): String {
        val clean = rawOutput.lines().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
        if (clean.isBlank() || clean.equals("null", ignoreCase = true) || clean.startsWith("[WARN]")) {
            return "null"
        }
        return when (kind) {
            SnapshotKind.APPOPS -> {
                val lower = clean.lowercase(Locale.US)
                when {
                    lower.contains("ignore") -> "ignore"
                    lower.contains("deny") -> "deny"
                    lower.contains("foreground") -> "foreground"
                    lower.contains("allow") -> "allow"
                    else -> "default"
                }
            }
            SnapshotKind.SETTINGS, SnapshotKind.DEVICE_CONFIG -> clean
        }
    }

    /**
     * Builds the exact shell command required to restore a captured snapshot entry.
     */
    fun buildRevertCommand(entry: CommandSnapshotEntry): String {
        val isUnset = entry.priorValue.isBlank() || entry.priorValue.equals("null", ignoreCase = true)
        return when (entry.kind) {
            SnapshotKind.SETTINGS -> {
                if (isUnset) "settings delete ${entry.namespaceOrPackage} ${entry.targetKeyOrOp}"
                else "settings put ${entry.namespaceOrPackage} ${entry.targetKeyOrOp} ${entry.priorValue}"
            }
            SnapshotKind.APPOPS -> {
                val mode = if (isUnset) "default" else entry.priorValue
                "cmd appops set ${entry.namespaceOrPackage} ${entry.targetKeyOrOp} $mode"
            }
            SnapshotKind.DEVICE_CONFIG -> {
                if (isUnset) "cmd device_config delete ${entry.namespaceOrPackage} ${entry.targetKeyOrOp}"
                else "cmd device_config put ${entry.namespaceOrPackage} ${entry.targetKeyOrOp} ${entry.priorValue}"
            }
        }
    }

    /**
     * Captures prior values for any `settings put` / `cmd appops set` / `cmd device_config put`
     * statements inside [command] (without overwriting an earlier baseline snapshot if one already
     * exists for the same key), then executes [command] via [UnifiedShellRouter].
     */
    suspend fun executeWithAutoSnapshot(
        context: Context,
        command: String
    ): Pair<ShellRouteResult, List<CommandSnapshotEntry>> {
        if (_snapshots.value.isEmpty()) load(context)
        val specs = extractSnapshotSpecs(command)
        val captured = mutableListOf<CommandSnapshotEntry>()
        val updatedMap = _snapshots.value.toMutableMap()

        for (spec in specs) {
            if (!updatedMap.containsKey(spec.snapshotKey)) {
                val probe = UnifiedShellRouter.execute(context, spec.readCommand)
                if (probe.executed) {
                    val prior = normalizePriorValue(spec.kind, probe.output)
                    val entry = CommandSnapshotEntry(
                        snapshotKey = spec.snapshotKey,
                        kind = spec.kind,
                        namespaceOrPackage = spec.namespaceOrPackage,
                        targetKeyOrOp = spec.targetKeyOrOp,
                        priorValue = prior
                    )
                    updatedMap[spec.snapshotKey] = entry
                    captured += entry
                }
            }
        }

        if (captured.isNotEmpty()) {
            persist(context, updatedMap)
        }

        val execRes = UnifiedShellRouter.execute(context, command)
        return execRes to captured
    }

    /**
     * Reverts all snapshot-backed keys touched by [command] (or falls back to [fallbackRevertCommand]).
     */
    suspend fun revertForCommand(
        context: Context,
        command: String,
        fallbackRevertCommand: String? = null
    ): ShellRouteResult {
        if (_snapshots.value.isEmpty()) load(context)
        val specs = extractSnapshotSpecs(command)
        val currentMap = _snapshots.value.toMutableMap()
        val revertCmds = mutableListOf<String>()

        for (spec in specs) {
            val entry = currentMap[spec.snapshotKey]
            if (entry != null) {
                revertCmds += buildRevertCommand(entry)
            }
        }

        val effectiveCmd = when {
            revertCmds.isNotEmpty() -> revertCmds.joinToString(" && ")
            !fallbackRevertCommand.isNullOrBlank() -> fallbackRevertCommand
            else -> return ShellRouteResult(
                executed = false,
                success = false,
                backendUsed = UnifiedShellRouter.status.value.activeBackend,
                command = "",
                output = "[WARN] No prior snapshot or fallback revert command available."
            )
        }

        val res = UnifiedShellRouter.execute(context, effectiveCmd)
        if (res.success && revertCmds.isNotEmpty()) {
            specs.forEach { currentMap.remove(it.snapshotKey) }
            persist(context, currentMap)
        }
        return res
    }

    suspend fun revertSnapshotKey(context: Context, snapshotKey: String): ShellRouteResult {
        if (_snapshots.value.isEmpty()) load(context)
        val currentMap = _snapshots.value.toMutableMap()
        val entry = currentMap[snapshotKey]
            ?: return ShellRouteResult(
                executed = false,
                success = false,
                backendUsed = UnifiedShellRouter.status.value.activeBackend,
                command = "",
                output = "[WARN] Snapshot not found for $snapshotKey."
            )
        val cmd = buildRevertCommand(entry)
        val res = UnifiedShellRouter.execute(context, cmd)
        if (res.success) {
            currentMap.remove(snapshotKey)
            persist(context, currentMap)
        }
        return res
    }

    fun getCapturedSummary(command: String): String? {
        val specs = extractSnapshotSpecs(command)
        if (specs.isEmpty()) return null
        val matched = specs.mapNotNull { _snapshots.value[it.snapshotKey] }
        if (matched.isEmpty()) return null
        return matched.joinToString(", ") { "${it.targetKeyOrOp}=${it.priorValue}" }
    }

    private suspend fun persist(context: Context, map: Map<String, CommandSnapshotEntry>) {
        _snapshots.value = map
        runCatching {
            context.applicationContext.commandSnapshotDataStore.edit { prefs ->
                prefs[KEY_SNAPSHOTS_JSON] = serializeSnapshots(map)
            }
        }.onFailure {
            CrashLogger.logError("CommandSnapshotStore", "Failed persisting snapshots", it)
        }
    }

    internal fun serializeSnapshots(map: Map<String, CommandSnapshotEntry>): String {
        fun esc(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
        return map.values.joinToString("\n") { e ->
            listOf(
                esc(e.snapshotKey),
                e.kind.name,
                esc(e.namespaceOrPackage),
                esc(e.targetKeyOrOp),
                esc(e.priorValue),
                e.capturedAtMs.toString()
            ).joinToString("|")
        }
    }

    internal fun deserializeSnapshots(raw: String): Map<String, CommandSnapshotEntry> {
        if (raw.isBlank()) return emptyMap()
        val out = linkedMapOf<String, CommandSnapshotEntry>()
        raw.lines().forEach { line ->
            val parts = line.split("|")
            if (parts.size >= 6) {
                val kind = runCatching { SnapshotKind.valueOf(parts[1]) }.getOrNull() ?: return@forEach
                val entry = CommandSnapshotEntry(
                    snapshotKey = parts[0],
                    kind = kind,
                    namespaceOrPackage = parts[2],
                    targetKeyOrOp = parts[3],
                    priorValue = parts[4],
                    capturedAtMs = parts[5].toLongOrNull() ?: 0L
                )
                out[entry.snapshotKey] = entry
            }
        }
        return out
    }
}
