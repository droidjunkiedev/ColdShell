package com.droidjunkie.multitool.ui.nonroot

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidjunkie.multitool.adb.LocalAdbClient
import com.droidjunkie.multitool.core.CommandSnapshotEntry
import com.droidjunkie.multitool.core.CommandSnapshotStore
import com.droidjunkie.multitool.core.CrashLogger
import com.droidjunkie.multitool.core.DeviceConfigFlagEntry
import com.droidjunkie.multitool.core.ExportedDiagnosticActivity
import com.droidjunkie.multitool.core.FeatureFlagsAndDeviceConfigEngine
import com.droidjunkie.multitool.core.RiskLevel
import com.droidjunkie.multitool.shell.UnifiedShellRouter
import com.droidjunkie.multitool.ui.components.OledConsoleBox
import com.droidjunkie.multitool.ui.components.RiskLevelBadge
import com.droidjunkie.multitool.ui.components.StatusPill
import com.droidjunkie.multitool.ui.theme.BadgeHardened
import com.droidjunkie.multitool.ui.theme.BadgeVerified
import com.droidjunkie.multitool.ui.theme.ElectricCyan
import com.droidjunkie.multitool.ui.theme.TelemetryTypography
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private val DeckHairline = Color(0xFF1E1E24)

/**
 * Deck 5 — Live Diagnostics, Filtered `logcat` & Multi-Line Shell Macro Runner.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WirelessAdbDiagnosticsMacrosDeck(
    onAppendLog: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Live filtered logcat state
    var logcatFilter by rememberSaveable { mutableStateOf("*:E") }
    var logcatOutput by remember { mutableStateOf("") }
    val logcatLines = remember(logcatOutput) {
        logcatOutput.lines().filter { it.isNotBlank() }.takeLast(120)
    }

    // Formatted dumpsys inspector state
    var dumpsysTitle by remember { mutableStateOf("dumpsys battery") }
    var dumpsysOutput by remember { mutableStateOf("") }

    // Multi-line Shell Macro Runner state
    var macroScript by rememberSaveable {
        mutableStateOf(
            FeatureFlagsAndDeviceConfigEngine.builtInMacros.first().commands.joinToString("\n")
        )
    }
    var showMacroDryRun by remember { mutableStateOf(false) }

    val logcatExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri != null && logcatOutput.isNotBlank()) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(logcatOutput.toByteArray(Charsets.UTF_8))
                } != null
            }.getOrDefault(false)
            onShowMessage(if (ok) "Exported filtered logcat to .txt" else "Failed exporting logcat")
        }
    }

    val macroExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            val cmds = macroScript.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
            val ok = FeatureFlagsAndDeviceConfigEngine.exportProfileToUri(
                context = context,
                uri = uri,
                name = "AMT Shell Macro",
                flags = emptyList(),
                macroCommands = cmds
            )
            onShowMessage(if (ok) "Exported macro to .amtprofile JSON" else "Macro export failed")
        }
    }

    val macroImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val parsed = FeatureFlagsAndDeviceConfigEngine.importProfileFromUri(context, uri)
            if (parsed != null && parsed.second.isNotEmpty()) {
                macroScript = parsed.second.joinToString("\n")
                onShowMessage("Imported ${parsed.second.size} macro commands")
            } else {
                onShowMessage("No macroCommands found in selected .amtprofile")
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Live Filtered Logcat Viewer
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, DeckHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Live Filtered Logcat Viewer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    RiskLevelBadge(RiskLevel.SAFE)
                }
                Text(
                    "Captures crash stack traces (`*:E`) or package/tag logs over the persistent Wireless ADB stream. Export to `.txt` or email directly to support.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        "*:E" to "Crash Logs (*:E)",
                        "AndroidRuntime:E *:S" to "Java Crashes",
                        "ActivityManager:I *:S" to "App Launches",
                        "com.droidjunkie.multitool" to "AMT Logs"
                    ).forEach { (spec, lbl) ->
                        FilterChip(
                            selected = logcatFilter == spec,
                            onClick = { logcatFilter = spec },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = logcatFilter,
                    onValueChange = { logcatFilter = it },
                    label = { Text("Filter (package, Tag:Level, or *:E)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            scope.launch {
                                val f = logcatFilter.trim()
                                val res = if (f.contains('.') && !f.contains(':')) {
                                    UnifiedShellRouter.execute(context, "logcat -d -t 250 | grep -F $f")
                                } else {
                                    val local = LocalAdbClient.captureFilteredLogcat(context, f, 250)
                                    if (local.success) {
                                        com.droidjunkie.multitool.shell.ShellRouteResult(
                                            true, true, com.droidjunkie.multitool.shell.ShellBackend.LOCAL_ADB, "logcat -d $f", local.output
                                        )
                                    } else {
                                        UnifiedShellRouter.execute(context, "logcat -d -t 250 $f")
                                    }
                                }
                                logcatOutput = res.output
                                onAppendLog("> logcat ($f): ${res.output.lines().size} lines")
                                if (!res.success) onShowMessage("Connect Wireless ADB to capture full system logcat")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.BugReport, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Capture", style = MaterialTheme.typography.labelSmall)
                    }

                    OutlinedButton(
                        enabled = logcatOutput.isNotBlank(),
                        onClick = { logcatExportLauncher.launch("amt_logcat_${System.currentTimeMillis()}.txt") }
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(".txt", style = MaterialTheme.typography.labelSmall)
                    }

                    OutlinedButton(
                        enabled = logcatOutput.isNotBlank(),
                        onClick = {
                            runCatching {
                                val dir = File(context.filesDir, "logs").apply { mkdirs() }
                                val tmp = File(dir, "logcat_${System.currentTimeMillis()}.txt").apply {
                                    writeText(logcatOutput.take(18_000))
                                }
                                val intent = CrashLogger.buildEmailIntent(tmp)
                                context.startActivity(Intent.createChooser(intent, "Send Logcat to ${CrashLogger.SUPPORT_EMAIL}"))
                            }.onFailure {
                                onShowMessage("No email app available to send to ${CrashLogger.SUPPORT_EMAIL}")
                            }
                        }
                    ) {
                        Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Email", style = MaterialTheme.typography.labelSmall)
                    }
                }

                OledConsoleBox(
                    logs = logcatLines,
                    title = "FILTERED LOGCAT ($logcatFilter)",
                    emptyPlaceholder = "> Tap Capture to read filtered system logs."
                )
            }
        }

        // 2. Formatted dumpsys Inspectors
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, DeckHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Formatted `dumpsys` System Inspectors", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Reads real-time battery charge counters, thermal throttle zones, and RAM pressure directly from Android system services.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "dumpsys battery" to "Battery",
                        "dumpsys thermalservice" to "Thermal",
                        "dumpsys meminfo" to "Memory (RAM)"
                    ).forEach { (cmd, lbl) ->
                        FilledTonalButton(
                            onClick = {
                                dumpsysTitle = cmd
                                scope.launch {
                                    val res = UnifiedShellRouter.execute(context, cmd)
                                    dumpsysOutput = res.output.lines().take(60).joinToString("\n")
                                    onAppendLog("> $cmd (${res.output.lines().size} lines)")
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                    }
                }
                if (dumpsysOutput.isNotBlank()) {
                    OledConsoleBox(
                        logs = dumpsysOutput.lines(),
                        title = dumpsysTitle.uppercase(Locale.US),
                        emptyPlaceholder = ""
                    )
                }
            }
        }

        // 3. Custom Multi-Line Shell Macro Runner
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, DeckHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Multi-Line Shell Macro Runner", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    RiskLevelBadge(RiskLevel.CAUTION)
                }
                Text(
                    "Chains multiple UID 2000 commands sequentially over the persistent Wireless ADB stream with automatic before-value snapshots and `.amtprofile` import/export.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FeatureFlagsAndDeviceConfigEngine.builtInMacros.forEach { macro ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                macroScript = macro.commands.joinToString("\n")
                                onShowMessage("Loaded macro '${macro.name}'")
                            },
                            label = { Text(macro.name, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = macroScript,
                    onValueChange = { macroScript = it },
                    label = { Text("Shell Commands (one per line)") },
                    minLines = 4,
                    maxLines = 8,
                    textStyle = TelemetryTypography.metricSmall,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showMacroDryRun = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Dry-Run & Execute", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(onClick = { macroExportLauncher.launch("amt_macro.amtprofile") }) {
                        Text("Export", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(onClick = { macroImportLauncher.launch(arrayOf("application/json", "*/*")) }) {
                        Text("Import", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }

    if (showMacroDryRun) {
        val cmds = macroScript.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
        AlertDialog(
            onDismissRequest = { showMacroDryRun = false },
            title = { Text("Macro Dry-Run Preview (${cmds.size} steps)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Each `settings put`, `cmd appops set`, and `cmd device_config put` line will capture a rollback snapshot automatically.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    cmds.forEachIndexed { idx, line ->
                        Text("${idx + 1}. $line", style = TelemetryTypography.metricSmall, color = ElectricCyan)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showMacroDryRun = false
                    scope.launch {
                        var ok = 0
                        for (c in cmds) {
                            onAppendLog("> [MACRO] $c")
                            val (res, _) = CommandSnapshotStore.executeWithAutoSnapshot(context, c)
                            onAppendLog(res.output)
                            if (res.success) ok++
                        }
                        onShowMessage("Macro complete: $ok/${cmds.size} succeeded")
                    }
                }) { Text("Run Macro") }
            },
            dismissButton = {
                TextButton(onClick = { showMacroDryRun = false }) { Text("Cancel") }
            }
        )
    }
}

/**
 * Deck 6 — Feature Flags & Hidden System Menus Explorer.
 * Includes curated hidden menus, OEM exported diagnostic activity scanner,
 * searchable raw `DeviceConfig` explorer, and GMS Sync Lock toggle.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeatureFlagsAndHiddenMenusDeck(
    snapshots: Map<String, CommandSnapshotEntry>,
    onAppendLog: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    onShowUndoableMessage: (String, () -> Unit) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // OEM Diagnostic Activity Scanner state
    var scannedActivities by remember { mutableStateOf<List<ExportedDiagnosticActivity>>(emptyList()) }
    var scannerStatus by remember { mutableStateOf("Tap Scan Device to discover hidden OEM & Pixel engineering screens.") }

    // Raw DeviceConfig Explorer state
    var selectedNamespace by rememberSaveable { mutableStateOf("systemui") }
    var flagSearchQuery by rememberSaveable { mutableStateOf("") }
    var loadedFlags by remember { mutableStateOf<List<DeviceConfigFlagEntry>>(emptyList()) }
    val modifiedFlags = remember { mutableStateListOf<DeviceConfigFlagEntry>() }
    var gmsSyncLocked by rememberSaveable { mutableStateOf(false) }
    var editingFlag by remember { mutableStateOf<DeviceConfigFlagEntry?>(null) }
    var customFlagName by rememberSaveable { mutableStateOf("") }
    var customFlagValue by rememberSaveable { mutableStateOf("true") }

    val exportFlagsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            val ok = FeatureFlagsAndDeviceConfigEngine.exportProfileToUri(
                context = context,
                uri = uri,
                name = "AMT DeviceConfig Flags ($selectedNamespace)",
                flags = modifiedFlags.toList(),
                macroCommands = emptyList()
            )
            onShowMessage(if (ok) "Exported ${modifiedFlags.size} DeviceConfig overrides" else "Export failed")
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Curated Hidden Feature Cards
        Text(
            "Curated Hidden Features & System Menus",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        FeatureFlagsAndDeviceConfigEngine.curatedHiddenFeatures.forEach { feat ->
            val priorSummary = CommandSnapshotStore.getCapturedSummary(feat.runCommand)
                ?: snapshots.values.firstOrNull { feat.runCommand.contains(it.targetKeyOrOp) }?.priorValue
            CommandTweakCard(
                title = feat.title,
                beginnerHint = feat.beginnerHint,
                riskLevel = feat.riskLevel,
                command = feat.runCommand,
                priorSummary = priorSummary,
                runLabel = if (feat.isLauncher) "Launch" else "Run",
                onRun = {
                    scope.launch {
                        onAppendLog("> ${feat.runCommand}")
                        val res = FeatureFlagsAndDeviceConfigEngine.runHiddenFeature(context, feat)
                        onAppendLog(res.output)
                        if (res.success) {
                            if (feat.revertCommand != null) {
                                onShowUndoableMessage("${feat.title} applied") {
                                    scope.launch {
                                        val rev = CommandSnapshotStore.revertForCommand(context, feat.runCommand, feat.revertCommand)
                                        onAppendLog("> [REVERT] ${rev.output}")
                                        onShowMessage(if (rev.success) "Reverted ${feat.title}" else rev.output)
                                    }
                                }
                            } else {
                                onShowMessage("Launched ${feat.title}")
                            }
                        } else {
                            onShowMessage(res.output)
                        }
                    }
                },
                onRevert = feat.revertCommand?.let { revCmd ->
                    {
                        scope.launch {
                            val rev = CommandSnapshotStore.revertForCommand(context, feat.runCommand, revCmd)
                            onAppendLog("> [REVERT] ${rev.output}")
                            onShowMessage(if (rev.success) "Reverted ${feat.title}" else rev.output)
                        }
                    }
                },
                onCopy = { copyToClipboard(context, feat.runCommand, onShowMessage) }
            )
        }

        // 2. Hidden OEM Engineering / Diagnostic Activity Scanner
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, DeckHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("OEM Diagnostic Activity Scanner", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    RiskLevelBadge(RiskLevel.CAUTION)
                }
                Text(
                    "Parses `dumpsys package` on this device to discover exported Pixel, Samsung, OnePlus, and AOSP engineering or service menus.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(scannerStatus, style = TelemetryTypography.metricSmall, color = ElectricCyan)
                Button(
                    onClick = {
                        scope.launch {
                            val (found, status) = FeatureFlagsAndDeviceConfigEngine.scanExportedDiagnosticActivities(context)
                            scannedActivities = found
                            scannerStatus = status
                            onAppendLog("> Diagnostic Activity Scan: $status")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Scan Device Diagnostic Screens")
                }

                scannedActivities.take(12).forEach { act ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(0.75.dp, DeckHairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(act.labelHint, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Text(act.componentName, style = TelemetryTypography.metricSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            FilledTonalButton(
                                onClick = {
                                    scope.launch {
                                        val cmd = "am start -n ${act.componentName}"
                                        onAppendLog("> $cmd")
                                        val res = UnifiedShellRouter.execute(context, cmd)
                                        onAppendLog(res.output)
                                        onShowMessage(if (res.success) "Launched ${act.labelHint}" else res.output)
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Launch, contentDescription = null, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Launch", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // 3. Raw DeviceConfig Flag Explorer & GMS Sync Lock
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, DeckHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Raw `DeviceConfig` Flag Explorer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    RiskLevelBadge(RiskLevel.CAUTION)
                }
                Text(
                    "Inspects live AOSP feature flags across core namespaces (`systemui`, `privacy`, `window_manager`, `telephony`, `intelligence`). Every override saves a rollback snapshot.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Lock Custom Flags Against GMS Sync toggle
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.75.dp, if (gmsSyncLocked) BadgeVerified.copy(alpha = 0.5f) else DeckHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Lock Custom Flags Against GMS Sync", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                StatusPill(
                                    text = if (gmsSyncLocked) "persistent" else "none",
                                    color = if (gmsSyncLocked) BadgeVerified else BadgeHardened
                                )
                            }
                            Text(
                                "Runs `cmd device_config set_sync_disabled_for_tests persistent` so Google Play Services cannot silently revert your custom flag overrides.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = gmsSyncLocked,
                            onCheckedChange = { locked ->
                                scope.launch {
                                    val res = FeatureFlagsAndDeviceConfigEngine.setGmsSyncLock(context, locked)
                                    onAppendLog("> cmd device_config set_sync_disabled_for_tests ${if (locked) "persistent" else "none"}\n${res.output}")
                                    if (res.success) {
                                        gmsSyncLocked = locked
                                        onShowMessage(if (locked) "GMS DeviceConfig sync locked (persistent)" else "GMS DeviceConfig sync restored (none)")
                                    } else {
                                        onShowMessage(res.output)
                                    }
                                }
                            }
                        )
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FeatureFlagsAndDeviceConfigEngine.supportedNamespaces.forEach { ns ->
                        FilterChip(
                            selected = selectedNamespace == ns,
                            onClick = { selectedNamespace = ns },
                            label = { Text(ns, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            scope.launch {
                                val (flags, status) = FeatureFlagsAndDeviceConfigEngine.fetchDeviceConfigFlags(context, selectedNamespace)
                                loadedFlags = flags
                                onAppendLog("> DeviceConfig [$selectedNamespace]: $status")
                                onShowMessage(status)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Load $selectedNamespace Flags", style = MaterialTheme.typography.labelSmall) }

                    OutlinedButton(
                        enabled = modifiedFlags.isNotEmpty(),
                        onClick = { exportFlagsLauncher.launch("amt_flags_${selectedNamespace}.amtprofile") }
                    ) { Text("Export (${modifiedFlags.size})", style = MaterialTheme.typography.labelSmall) }
                }

                // Quick manual override row
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customFlagName,
                        onValueChange = { customFlagName = it },
                        label = { Text("Flag Key") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                    OutlinedTextField(
                        value = customFlagValue,
                        onValueChange = { customFlagValue = it },
                        label = { Text("Value") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }
                FilledTonalButton(
                    enabled = customFlagName.isNotBlank(),
                    onClick = {
                        scope.launch {
                            val key = customFlagName.trim()
                            val value = customFlagValue.trim()
                            val res = FeatureFlagsAndDeviceConfigEngine.overrideDeviceConfigFlag(context, selectedNamespace, key, value)
                            onAppendLog("> cmd device_config put $selectedNamespace $key $value\n${res.output}")
                            if (res.success) {
                                modifiedFlags.removeAll { it.namespace == selectedNamespace && it.key == key }
                                modifiedFlags.add(DeviceConfigFlagEntry(selectedNamespace, key, value))
                                onShowMessage("Updated $selectedNamespace/$key = $value")
                            } else {
                                onShowMessage(res.output)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Put Flag Override (With Auto-Snapshot)") }

                if (loadedFlags.isNotEmpty()) {
                    OutlinedTextField(
                        value = flagSearchQuery,
                        onValueChange = { flagSearchQuery = it },
                        label = { Text("Search ${loadedFlags.size} loaded flags...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    val filtered = remember(loadedFlags, flagSearchQuery) {
                        val q = flagSearchQuery.trim().lowercase(Locale.US)
                        if (q.isBlank()) loadedFlags.take(25)
                        else loadedFlags.filter {
                            it.key.lowercase(Locale.US).contains(q) || it.value.lowercase(Locale.US).contains(q)
                        }.take(25)
                    }

                    filtered.forEach { flag ->
                        Surface(
                            onClick = { editingFlag = flag },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(0.75.dp, DeckHairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(flag.key, style = TelemetryTypography.metricSmall, fontWeight = FontWeight.Bold)
                                    Text("${flag.namespace} = ${flag.value}", style = TelemetryTypography.metricSmall, color = ElectricCyan)
                                }
                                Text("Edit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }

    editingFlag?.let { flag ->
        var editVal by remember(flag) { mutableStateOf(flag.value) }
        val snapKey = "device_config:${flag.namespace}:${flag.key}"
        val prior = snapshots[snapKey]
        AlertDialog(
            onDismissRequest = { editingFlag = null },
            title = { Text("Override ${flag.namespace}/${flag.key}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Current: ${flag.value}", style = TelemetryTypography.metricSmall, color = ElectricCyan)
                    if (prior != null) {
                        Text("Snapshot before-value: ${prior.priorValue}", style = TelemetryTypography.metricSmall, color = BadgeVerified)
                    }
                    OutlinedTextField(
                        value = editVal,
                        onValueChange = { editVal = it },
                        label = { Text("New Value") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val v = editVal.trim()
                    editingFlag = null
                    scope.launch {
                        val res = FeatureFlagsAndDeviceConfigEngine.overrideDeviceConfigFlag(context, flag.namespace, flag.key, v)
                        onAppendLog("> cmd device_config put ${flag.namespace} ${flag.key} $v\n${res.output}")
                        if (res.success) {
                            modifiedFlags.removeAll { it.namespace == flag.namespace && it.key == flag.key }
                            modifiedFlags.add(flag.copy(value = v))
                            onShowMessage("Flag updated (snapshot saved)")
                        } else onShowMessage(res.output)
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (prior != null) {
                        TextButton(onClick = {
                            editingFlag = null
                            scope.launch {
                                val rev = CommandSnapshotStore.revertSnapshotKey(context, snapKey)
                                onAppendLog("> [REVERT] ${rev.output}")
                                onShowMessage(if (rev.success) "Restored ${flag.key} to ${prior.priorValue}" else rev.output)
                            }
                        }) { Text("Revert") }
                    }
                    TextButton(onClick = { editingFlag = null }) { Text("Cancel") }
                }
            }
        )
    }
}
