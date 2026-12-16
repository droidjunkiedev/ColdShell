package com.droidjunkie.multitool.core

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import com.droidjunkie.multitool.shell.ShellRouteResult
import com.droidjunkie.multitool.shell.UnifiedShellRouter
import java.util.Locale

@Immutable
data class HiddenFeatureItem(
    val id: String,
    val title: String,
    val beginnerHint: String,
    val riskLevel: RiskLevel,
    val runCommand: String,
    val fallbackCommand: String? = null,
    val revertCommand: String? = null,
    val isLauncher: Boolean = false
)

@Immutable
data class ExportedDiagnosticActivity(
    val packageName: String,
    val className: String,
    val componentName: String,
    val labelHint: String
)

@Immutable
data class DeviceConfigFlagEntry(
    val namespace: String,
    val key: String,
    val value: String
)

@Immutable
data class ShellMacroItem(
    val id: String,
    val name: String,
    val description: String,
    val commands: List<String>
)

/**
 * Curated Hidden System Menus & Feature Flags, OEM Exported Diagnostic Activity Scanner,
 * raw `DeviceConfig` namespace explorer with GMS sync lock, and `.amtprofile` flag/macro codec.
 */
object FeatureFlagsAndDeviceConfigEngine {

    val supportedNamespaces: List<String> = listOf(
        "systemui",
        "privacy",
        "window_manager",
        "telephony",
        "intelligence"
    )

    val curatedHiddenFeatures: List<HiddenFeatureItem> = listOf(
        HiddenFeatureItem(
            id = "freeform_multiwindow",
            title = "Freeform Multi-Window Mode",
            beginnerHint = "Lets any app open in resizable floating desktop-style windows from Recents. Takes effect on next app launch or reboot.",
            riskLevel = RiskLevel.SAFE,
            runCommand = "settings put global enable_freeform_support 1 && settings put global force_resizable_activities 1",
            revertCommand = "settings put global enable_freeform_support 0 && settings put global force_resizable_activities 0"
        ),
        HiddenFeatureItem(
            id = "external_desktop_mode",
            title = "Experimental External Desktop Mode",
            beginnerHint = "Enables Android's built-in desktop windowing environment when connecting a USB-C external display.",
            riskLevel = RiskLevel.CAUTION,
            runCommand = "settings put global force_desktop_mode_on_external_displays 1",
            revertCommand = "settings put global force_desktop_mode_on_external_displays 0"
        ),
        HiddenFeatureItem(
            id = "predictive_back",
            title = "Predictive Back Gesture Animation",
            beginnerHint = "Pre-enables Android's peek-behind predictive back animation across supported apps and system screens.",
            riskLevel = RiskLevel.SAFE,
            runCommand = "settings put global enable_back_animation 1",
            revertCommand = "settings put global enable_back_animation 0"
        ),
        HiddenFeatureItem(
            id = "systemui_tuner",
            title = "SystemUI Tuner Launcher",
            beginnerHint = "Opens Android's hidden status bar & clock seconds customization menu (falls back to Demo Mode if OEM removed TunerActivity).",
            riskLevel = RiskLevel.SAFE,
            runCommand = "am start -n com.android.systemui/.tuner.TunerActivity",
            fallbackCommand = "am start -n com.android.systemui/.DemoMode",
            isLauncher = true
        ),
        HiddenFeatureItem(
            id = "radio_info_4636",
            title = "Cellular Radio & Band Info (*#*#4636#*#*)",
            beginnerHint = "Opens Android's hidden Phone Info testing screen for 5G NR / LTE preferred network type, signal dBm, and IMS status.",
            riskLevel = RiskLevel.CAUTION,
            runCommand = "am start -n com.android.phone/.settings.RadioInfo",
            fallbackCommand = "am start -n com.android.settings/.RadioInfo",
            isLauncher = true
        )
    )

    val builtInMacros: List<ShellMacroItem> = listOf(
        ShellMacroItem(
            id = "macro_privacy_radio_sweep",
            name = "Privacy & Background Radio Sweep",
            description = "Disables passive Wi-Fi/BLE background scanning and forces Doze idle.",
            commands = listOf(
                "settings put global wifi_scan_always_enabled 0",
                "settings put global ble_scan_always_enabled 0",
                "dumpsys deviceidle force-idle"
            )
        ),
        ShellMacroItem(
            id = "macro_snappy_ui_trim",
            name = "0.75x Tactile UI + Cache Trim",
            description = "Applies 0.75x animation scales across all three axes and requests Android cache trim.",
            commands = listOf(
                "settings put global window_animation_scale 0.75",
                "settings put global transition_animation_scale 0.75",
                "settings put global animator_duration_scale 0.75",
                "pm trim-caches 999999999999"
            )
        )
    )

    suspend fun runHiddenFeature(context: Context, feature: HiddenFeatureItem): ShellRouteResult {
        val primary = if (feature.isLauncher) {
            UnifiedShellRouter.execute(context, feature.runCommand)
        } else {
            CommandSnapshotStore.executeWithAutoSnapshot(context, feature.runCommand).first
        }
        if (primary.success || feature.fallbackCommand.isNullOrBlank()) return primary
        return UnifiedShellRouter.execute(context, feature.fallbackCommand)
    }

    /**
     * Queries `dumpsys package` (with local PackageManager fallback) and parses exported
     * diagnostic, engineering, radio, and service activities available on this device.
     */
    suspend fun scanExportedDiagnosticActivities(context: Context): Pair<List<ExportedDiagnosticActivity>, String> {
        val shellRes = UnifiedShellRouter.execute(context, "dumpsys package")
        if (shellRes.success && shellRes.output.length > 100) {
            val parsed = parseDiagnosticActivities(shellRes.output)
            if (parsed.isNotEmpty()) {
                return parsed to "Scanned ${parsed.size} launchable OEM/diagnostic activities via ${shellRes.backendUsed.badgeLabel}."
            }
        }

        // Unprivileged fallback via PackageManager exported activity probe on known diagnostic namespaces
        val candidates = listOf(
            "com.android.settings",
            "com.android.phone",
            "com.android.systemui",
            "com.google.android.apps.diagnosticstool",
            "com.google.pixel.livewallpaper",
            "com.sec.android.app.servicemodeapp",
            "com.oneplus.factorymode"
        )
        val pm = context.packageManager
        val discovered = mutableListOf<ExportedDiagnosticActivity>()
        val keywords = listOf("diag", "radio", "tuner", "engineer", "service", "test", "debug", "hidden", "factory", "field")
        for (pkg in candidates) {
            runCatching {
                @Suppress("DEPRECATION")
                val info = pm.getPackageInfo(pkg, android.content.pm.PackageManager.GET_ACTIVITIES)
                info.activities?.forEach { act ->
                    val nameLower = act.name.lowercase(Locale.US)
                    if (act.exported && keywords.any { nameLower.contains(it) }) {
                        val shortName = act.name.substringAfterLast('.')
                        val comp = "$pkg/${act.name}"
                        discovered += ExportedDiagnosticActivity(
                            packageName = pkg,
                            className = act.name,
                            componentName = comp,
                            labelHint = shortName
                        )
                    }
                }
            }
        }
        val unique = discovered.distinctBy { it.componentName }.take(40)
        return unique to if (unique.isNotEmpty()) {
            "Found ${unique.size} exported diagnostic activities via PackageManager."
        } else {
            "Connect Built-In Wireless ADB to scan full system `dumpsys package` diagnostic screens."
        }
    }

    /**
     * Pure parser extracting exported diagnostic/OEM engineering activity components
     * from `dumpsys package` text output.
     */
    internal fun parseDiagnosticActivities(dumpsysOutput: String): List<ExportedDiagnosticActivity> {
        val compRegex = Regex("([a-zA-Z0-9_]+(?:\\.[a-zA-Z0-9_]+)+)/([a-zA-Z0-9_.$]+)")
        val diagKeywords = listOf(
            "radioinfo", "tuner", "demomode", "diagnostic", "servicemode",
            "engineering", "factorymode", "hardwaretest", "fieldtest", "bandmode", "hiddenmenu"
        )
        val results = linkedMapOf<String, ExportedDiagnosticActivity>()
        for (line in dumpsysOutput.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.contains("exported=false", ignoreCase = true)) continue
            val match = compRegex.find(trimmed) ?: continue
            val pkg = match.groupValues[1]
            val cls = match.groupValues[2]
            val lower = cls.lowercase(Locale.US)
            if (diagKeywords.any { lower.contains(it) }) {
                val comp = "$pkg/$cls"
                if (!results.containsKey(comp)) {
                    results[comp] = ExportedDiagnosticActivity(
                        packageName = pkg,
                        className = cls,
                        componentName = comp,
                        labelHint = cls.substringAfterLast('.')
                    )
                }
            }
        }
        return results.values.take(60)
    }

    /**
     * Loads `DeviceConfig` flags for [namespace] (or all 5 core namespaces when blank).
     */
    suspend fun fetchDeviceConfigFlags(
        context: Context,
        namespace: String
    ): Pair<List<DeviceConfigFlagEntry>, String> {
        val ns = namespace.trim().lowercase(Locale.US)
        val cmd = if (ns.isBlank() || ns == "all") {
            "dumpsys device_config"
        } else {
            "cmd device_config list $ns"
        }
        val res = UnifiedShellRouter.execute(context, cmd)
        if (!res.success) {
            return emptyList<DeviceConfigFlagEntry>() to res.output
        }
        val flags = parseDeviceConfigOutput(res.output, ns.takeIf { it.isNotBlank() && it != "all" })
        return flags to "Loaded ${flags.size} flags from ${ns.ifBlank { "device_config" }}."
    }

    /**
     * Pure parser supporting both `cmd device_config list <ns>` (`flag=value` lines)
     * and `dumpsys device_config` (`namespace/flag=value` or section-grouped lines).
     */
    internal fun parseDeviceConfigOutput(
        rawOutput: String,
        namespaceFilter: String? = null
    ): List<DeviceConfigFlagEntry> {
        val results = mutableListOf<DeviceConfigFlagEntry>()
        var currentNamespace = namespaceFilter?.lowercase(Locale.US).orEmpty()

        for (rawLine in rawOutput.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("[")) continue

            // Section header format in some dumpsys outputs: "namespace:" or "Namespace: systemui"
            if (line.endsWith(":") && !line.contains("=")) {
                val candidate = line.removeSuffix(":").substringAfterLast(' ').trim().lowercase(Locale.US)
                if (candidate.matches(Regex("^[a-z0-9_]+$"))) {
                    currentNamespace = candidate
                }
                continue
            }

            val eqIdx = line.indexOf('=')
            if (eqIdx <= 0) continue
            val left = line.substring(0, eqIdx).trim()
            val value = line.substring(eqIdx + 1).trim()

            val (ns, key) = if (left.contains('/')) {
                val p = left.split('/', limit = 2)
                p[0].trim().lowercase(Locale.US) to p[1].trim()
            } else {
                currentNamespace.ifBlank { "global" } to left
            }

            if (namespaceFilter != null && !ns.equals(namespaceFilter, ignoreCase = true)) continue
            if (key.isNotEmpty()) {
                results += DeviceConfigFlagEntry(namespace = ns, key = key, value = value)
            }
        }
        return results
    }

    suspend fun overrideDeviceConfigFlag(
        context: Context,
        namespace: String,
        flagKey: String,
        newValue: String
    ): ShellRouteResult {
        val ns = namespace.trim().replace(Regex("[^A-Za-z0-9_.-]"), "")
        val key = flagKey.trim().replace(Regex("[^A-Za-z0-9_.-]"), "")
        val value = newValue.trim().replace(Regex("[\\r\\n;&|`]"), "")
        if (ns.isBlank() || key.isBlank()) {
            return ShellRouteResult(false, false, UnifiedShellRouter.status.value.activeBackend, "", "Invalid namespace or flag key.")
        }
        val cmd = "cmd device_config put $ns $key $value"
        return CommandSnapshotStore.executeWithAutoSnapshot(context, cmd).first
    }

    suspend fun setGmsSyncLock(context: Context, lockPersistent: Boolean): ShellRouteResult {
        val mode = if (lockPersistent) "persistent" else "none"
        return UnifiedShellRouter.execute(
            context,
            "cmd device_config set_sync_disabled_for_tests $mode"
        )
    }

    /**
     * Exports modified DeviceConfig overrides or custom Shell Macros to an `.amtprofile` JSON file.
     */
    fun serializeFlagsAndMacrosProfile(
        name: String,
        flags: List<DeviceConfigFlagEntry>,
        macroCommands: List<String>
    ): String {
        fun esc(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"")
        val flagsJson = flags.joinToString(",\n    ") { f ->
            "\"${esc(f.namespace)}/${esc(f.key)}\": \"${esc(f.value)}\""
        }
        val cmdsJson = macroCommands.joinToString(",\n    ") { "\"${esc(it)}\"" }
        return buildString {
            appendLine("{")
            appendLine("  \"schemaVersion\": 2,")
            appendLine("  \"name\": \"${esc(name)}\",")
            appendLine("  \"author\": \"DroidJunkie User\",")
            appendLine("  \"deviceConfigFlags\": {")
            if (flagsJson.isNotBlank()) appendLine("    $flagsJson")
            appendLine("  },")
            appendLine("  \"macroCommands\": [")
            if (cmdsJson.isNotBlank()) appendLine("    $cmdsJson")
            appendLine("  ]")
            append("}")
        }
    }

    fun parseFlagsAndMacrosProfile(rawJson: String): Pair<List<DeviceConfigFlagEntry>, List<String>> {
        val flags = mutableListOf<DeviceConfigFlagEntry>()
        val macros = mutableListOf<String>()
        val flagBlock = Regex("\"deviceConfigFlags\"\\s*:\\s*\\{(.*?)}", RegexOption.DOT_MATCHES_ALL)
            .find(rawJson)?.groupValues?.get(1).orEmpty()
        Regex("\"([^\"]+)/([^\"]+)\"\\s*:\\s*\"((?:\\\\.|[^\"])*)\"").findAll(flagBlock).forEach { m ->
            flags += DeviceConfigFlagEntry(
                namespace = m.groupValues[1],
                key = m.groupValues[2],
                value = m.groupValues[3].replace("\\\"", "\"")
            )
        }
        val cmdBlock = Regex("\"macroCommands\"\\s*:\\s*\\[(.*?)]", RegexOption.DOT_MATCHES_ALL)
            .find(rawJson)?.groupValues?.get(1).orEmpty()
        Regex("\"((?:\\\\.|[^\"])*)\"").findAll(cmdBlock).forEach { m ->
            val cmd = m.groupValues[1].replace("\\\"", "\"").trim()
            if (cmd.isNotEmpty()) macros += cmd
        }
        return flags to macros
    }

    fun exportProfileToUri(
        context: Context,
        uri: Uri,
        name: String,
        flags: List<DeviceConfigFlagEntry>,
        macroCommands: List<String>
    ): Boolean = runCatching {
        val json = serializeFlagsAndMacrosProfile(name, flags, macroCommands)
        context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) } != null
    }.onFailure {
        CrashLogger.logError("FeatureFlagsEngine", "Failed exporting .amtprofile", it)
    }.getOrDefault(false)

    fun importProfileFromUri(context: Context, uri: Uri): Pair<List<DeviceConfigFlagEntry>, List<String>>? =
        runCatching {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: return@runCatching null
            parseFlagsAndMacrosProfile(text)
        }.onFailure {
            CrashLogger.logError("FeatureFlagsEngine", "Failed importing .amtprofile", it)
        }.getOrNull()
}
