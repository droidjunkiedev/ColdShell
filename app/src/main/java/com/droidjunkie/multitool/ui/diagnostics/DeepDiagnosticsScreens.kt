package com.droidjunkie.multitool.ui.diagnostics

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Choreographer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.droidjunkie.multitool.core.DeviceHardwareProfile
import com.droidjunkie.multitool.diagnostics.DeepDiagnosticsEngine
import com.droidjunkie.multitool.shell.PrivilegedBackend
import com.droidjunkie.multitool.shell.PrivilegedBridgeStatus
import com.droidjunkie.multitool.shell.PrivilegedShellBridge
import com.droidjunkie.multitool.ui.components.AnimatedFeatureInfoDrawer
import com.droidjunkie.multitool.ui.components.OledConsoleBox
import com.droidjunkie.multitool.ui.components.SemanticPostureBadge
import com.droidjunkie.multitool.ui.components.StatusPill
import com.droidjunkie.multitool.ui.screens.HeroWorkbenchCard
import com.droidjunkie.multitool.ui.screens.LocalShowFeatureGuides
import com.droidjunkie.multitool.ui.screens.copyToClipboard
import com.droidjunkie.multitool.ui.theme.BadgeCritical
import com.droidjunkie.multitool.ui.theme.BadgeHardened
import com.droidjunkie.multitool.ui.theme.BadgeKernelProtected
import com.droidjunkie.multitool.ui.theme.BadgeVerified
import com.droidjunkie.multitool.ui.theme.ElectricCyan
import com.droidjunkie.multitool.ui.theme.TelemetryTypography
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sqrt

// =================================================================================================
// 1. BUILT-IN WIRELESS ADB PRIVILEGED ENGINE TAB
// =================================================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WirelessAdbBridgeTab(onShowMessage: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val showGuides = LocalShowFeatureGuides.current

    var status by remember {
        mutableStateOf(
            PrivilegedBridgeStatus(
                backend = PrivilegedBackend.UNPRIVILEGED,
                wirelessAdbEnabled = false,
                adbEnabled = false,
                canExecuteDirect = false,
                statusDetail = "Probing Built-In Wireless ADB status..."
            )
        )
    }

    val initialScales = remember(context) { PrivilegedShellBridge.readAnimationScales(context) }
    var winScale by remember { mutableFloatStateOf(initialScales.windowScale) }
    var transScale by remember { mutableFloatStateOf(initialScales.transitionScale) }
    var animScale by remember { mutableFloatStateOf(initialScales.animatorScale) }

    var debloatPkg by rememberSaveable { mutableStateOf("") }
    var wmWidth by rememberSaveable { mutableStateOf("1080") }
    var wmHeight by rememberSaveable { mutableStateOf("2400") }
    var wmDensity by rememberSaveable { mutableStateOf("420") }
    var appOpPkg by rememberSaveable { mutableStateOf("") }
    var selectedAppOp by rememberSaveable { mutableStateOf("RUN_ANY_IN_BACKGROUND") }

    val logs = remember { mutableStateListOf<String>() }

    fun pushLogs(cmd: String, out: String) {
        if (cmd.isNotBlank()) logs.add("> $cmd")
        out.lines().filter { it.isNotBlank() }.forEach { logs.add(it) }
    }

    LaunchedEffect(Unit) {
        status = PrivilegedShellBridge.probeStatus(context)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.DeveloperMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Built-In Wireless ADB Bridge", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = { scope.launch { status = PrivilegedShellBridge.probeStatus(context) } }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh status")
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SemanticPostureBadge(status.backend.badgeLabel)
                    StatusPill(
                        text = if (status.wirelessAdbEnabled) "Wireless ADB ON" else "Wireless ADB OFF",
                        color = if (status.wirelessAdbEnabled) BadgeVerified else BadgeHardened
                    )
                    StatusPill(
                        text = if (status.adbEnabled) "USB ADB ON" else "USB ADB OFF",
                        color = if (status.adbEnabled) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(status.statusDetail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(
                    onClick = {
                        if (!PrivilegedShellBridge.openWirelessDebuggingSettings(context)) {
                            onShowMessage("Enable Developer Options in Android Settings > About Phone first.")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Open Developer Options / Wireless Debugging")
                }
                AnimatedFeatureInfoDrawer(
                    visible = showGuides,
                    description = "Runs non-root privileged actions via Built-In Wireless ADB (127.0.0.1) with automatic libsu fallback when rooted. When unprivileged, every action outputs the exact ready-to-paste `adb shell` command."
                )
            }
        }

        // Instant Animation Scale Sliders (0.0x - 1.5x + 0.75x preset)
        item {
            HeroWorkbenchCard {
                Text("Instant Animation Scale Tuner", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.0f to "0.0x Off", 0.5f to "0.5x Fast", 0.75f to "0.75x Tactile", 1.0f to "1.0x Stock").forEach { (v, label) ->
                        FilterChip(
                            selected = (winScale == v && transScale == v && animScale == v),
                            onClick = {
                                winScale = v
                                transScale = v
                                animScale = v
                            },
                            label = { Text(label, style = TelemetryTypography.metricSmall) }
                        )
                    }
                }
                ScaleSliderRow("Window Scale", winScale) { winScale = it }
                ScaleSliderRow("Transition Scale", transScale) { transScale = it }
                ScaleSliderRow("Animator Duration", animScale) { animScale = it }
                Button(
                    onClick = {
                        scope.launch {
                            val res = PrivilegedShellBridge.setAnimationScales(winScale, transScale, animScale)
                            pushLogs(res.command, res.output)
                            if (!res.executed) {
                                copyToClipboard(context, "ADB Command", res.command)
                                onShowMessage("Copied ADB command to clipboard (Wireless ADB or Root required for direct apply)")
                            } else {
                                onShowMessage(if (res.success) "Applied animation scales!" else "Scale update failed")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Apply Animation Scales") }
            }
        }

        // Non-Root System App Debloater (pm uninstall -k --user 0)
        item {
            HeroWorkbenchCard {
                Text("Non-Root System App Debloater (user 0)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = debloatPkg,
                    onValueChange = { debloatPkg = it },
                    label = { Text("Package Name (e.g. com.vendor.bloatware)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = debloatPkg.isNotBlank(),
                        onClick = {
                            scope.launch {
                                val res = PrivilegedShellBridge.debloatPackageUser0(debloatPkg)
                                pushLogs(res.command, res.output)
                                onShowMessage(if (res.success) "Removed $debloatPkg for user 0" else "See console / ADB command")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Uninstall (User 0)") }
                    OutlinedButton(
                        enabled = debloatPkg.isNotBlank(),
                        onClick = {
                            scope.launch {
                                val res = PrivilegedShellBridge.restorePackageUser0(debloatPkg)
                                pushLogs(res.command, res.output)
                                onShowMessage(if (res.success) "Restored $debloatPkg" else "See console / ADB command")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Restore") }
                }
            }
        }

        // wm size / wm density overrides
        item {
            HeroWorkbenchCard {
                Text("Display Resolution & Density Overrides (wm)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = wmWidth,
                        onValueChange = { wmWidth = it.filter { c -> c.isDigit() } },
                        label = { Text("Width px") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = wmHeight,
                        onValueChange = { wmHeight = it.filter { c -> c.isDigit() } },
                        label = { Text("Height px") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = wmDensity,
                        onValueChange = { wmDensity = it.filter { c -> c.isDigit() } },
                        label = { Text("DPI") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = {
                            val w = wmWidth.toIntOrNull() ?: 0
                            val h = wmHeight.toIntOrNull() ?: 0
                            scope.launch {
                                val res = PrivilegedShellBridge.setWindowSizeOverride(w, h)
                                pushLogs(res.command, res.output)
                                onShowMessage(if (res.success) "Applied wm size ${w}x${h}" else "See console")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Set Size") }
                    FilledTonalButton(
                        onClick = {
                            val d = wmDensity.toIntOrNull() ?: 0
                            scope.launch {
                                val res = PrivilegedShellBridge.setWindowDensityOverride(d)
                                pushLogs(res.command, res.output)
                                onShowMessage(if (res.success) "Applied wm density $d" else "See console")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Set DPI") }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val r1 = PrivilegedShellBridge.resetWindowSize()
                                val r2 = PrivilegedShellBridge.resetWindowDensity()
                                pushLogs(r1.command, r1.output)
                                pushLogs(r2.command, r2.output)
                                onShowMessage("Sent wm size/density reset")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Reset") }
                }
            }
        }

        // Hidden AppOps Revoker
        item {
            HeroWorkbenchCard {
                Text("Hidden AppOps Revoker", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = appOpPkg,
                    onValueChange = { appOpPkg = it },
                    label = { Text("Target Package Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("RUN_ANY_IN_BACKGROUND", "WAKE_LOCK", "READ_CLIPBOARD").forEach { op ->
                        FilterChip(
                            selected = selectedAppOp == op,
                            onClick = { selectedAppOp = op },
                            label = { Text(op, style = TelemetryTypography.metricSmall) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = appOpPkg.isNotBlank(),
                        onClick = {
                            scope.launch {
                                val res = PrivilegedShellBridge.setAppOpMode(appOpPkg, selectedAppOp, revoke = true)
                                pushLogs(res.command, res.output)
                                onShowMessage(if (res.success) "Revoked $selectedAppOp" else "See console / ADB command")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Revoke (ignore)") }
                    OutlinedButton(
                        enabled = appOpPkg.isNotBlank(),
                        onClick = {
                            scope.launch {
                                val res = PrivilegedShellBridge.setAppOpMode(appOpPkg, selectedAppOp, revoke = false)
                                pushLogs(res.command, res.output)
                                onShowMessage(if (res.success) "Allowed $selectedAppOp" else "See console / ADB command")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Restore (allow)") }
                }
            }
        }

        // Live Console Box
        item {
            OledConsoleBox(
                logs = logs,
                title = "WIRELESS ADB CONSOLE",
                emptyPlaceholder = "> Ready. Direct execution via Built-In Wireless ADB / Root or copyable `adb shell` commands."
            )
            if (logs.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        copyToClipboard(context, "ADB Console", logs.joinToString("\n"))
                        onShowMessage("Copied console output")
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Console Output")
                }
            }
        }
    }
}

@Composable
private fun ScaleSliderRow(label: String, value: Float, onChange: (Float) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(String.format(Locale.US, "%.2fx", value), style = TelemetryTypography.metricSmall, color = ElectricCyan)
        }
        Slider(
            value = value,
            onValueChange = { onChange((it * 20f).roundToInt() / 20f) },
            valueRange = 0f..1.5f
        )
    }
}

// =================================================================================================
// 2. DEEP BATTERY ANALYTICS + 5G NR / LTE & WI-FI 6E/7 ANALYZER TAB
// =================================================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeepBatteryAndRadioTab(onShowMessage: (String) -> Unit) {
    val context = LocalContext.current
    val showGuides = LocalShowFeatureGuides.current

    var battery by remember { mutableStateOf(DeepDiagnosticsEngine.readBatteryAnalytics(context)) }
    var radio by remember { mutableStateOf(DeepDiagnosticsEngine.readCellularRadioSnapshot(context)) }
    var wifiChannels by remember { mutableStateOf(DeepDiagnosticsEngine.scanWifiChannelCongestion(context)) }
    val wattHistory = remember { mutableStateListOf<Float>() }

    LaunchedEffect(Unit) {
        while (isActive) {
            val snap = DeepDiagnosticsEngine.readBatteryAnalytics(context)
            battery = snap
            wattHistory.add(snap.wattageW)
            if (wattHistory.size > 24) wattHistory.removeAt(0)
            radio = DeepDiagnosticsEngine.readCellularRadioSnapshot(context)
            delay(1500L)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Battery Analytics Card
        item {
            HeroWorkbenchCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.BatteryChargingFull, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Deep Battery Analytics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    StatusPill(
                        text = battery.thermalAlertLabel,
                        color = when {
                            battery.tempC >= 43f -> BadgeCritical
                            battery.tempC >= 38.5f -> BadgeHardened
                            else -> BadgeVerified
                        }
                    )
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricChip("LEVEL", "${battery.levelPct}%")
                    MetricChip("POWER", String.format(Locale.US, "%.2f W", battery.wattageW))
                    MetricChip("CURRENT", "${battery.currentMa.toInt()} mA")
                    MetricChip("VOLTAGE", "${battery.voltageMv} mV")
                    MetricChip("CYCLES", battery.cycleCount?.toString() ?: "Protected")
                    MetricChip("HEALTH", battery.healthPct?.let { "$it%" } ?: "Estimated")
                }

                if (battery.designCapacityMah != null || battery.estimatedFullMah != null) {
                    Text(
                        text = "Design: ${battery.designCapacityMah ?: "—"} mAh  •  Estimated Actual: ${battery.estimatedFullMah ?: "—"} mAh",
                        style = TelemetryTypography.metricSmall,
                        color = ElectricCyan
                    )
                } else if (battery.sysfsProtected) {
                    SemanticPostureBadge("Kernel Protected")
                }

                // Live Wattage Chart
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Live Wattage Curve (W)", style = TelemetryTypography.metricSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val lineColor = MaterialTheme.colorScheme.primary
                        Canvas(modifier = Modifier.fillMaxWidth().height(64.dp)) {
                            if (wattHistory.size >= 2) {
                                val maxW = wattHistory.maxOrNull()?.coerceAtLeast(5f) ?: 5f
                                val stepX = size.width / (wattHistory.size - 1)
                                val path = Path()
                                wattHistory.forEachIndexed { idx, w ->
                                    val x = idx * stepX
                                    val y = size.height * (1f - (w / maxW).coerceIn(0f, 1f) * 0.85f) - 4f
                                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                }
                                drawPath(path, color = lineColor, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
                            }
                        }
                    }
                }
            }
        }

        // 5G NR / LTE Analyzer Card
        item {
            HeroWorkbenchCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.CellTower, contentDescription = null, tint = ElectricCyan)
                        Text("5G NR / LTE Signal Analyzer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    StatusPill(
                        text = radio.signalQualityLabel,
                        color = if (radio.rsrpDbm != null && radio.rsrpDbm!! >= -100) BadgeVerified else BadgeHardened
                    )
                }
                Text(
                    "${radio.networkType} • ${radio.bandInfo}",
                    style = TelemetryTypography.metricSmall,
                    color = ElectricCyan
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricChip("RSRP", radio.rsrpDbm?.let { "$it dBm" } ?: "—")
                    MetricChip("RSRQ", radio.rsrqDb?.let { "$it dB" } ?: "—")
                    MetricChip("SINR", radio.sinrDb?.let { "$it dB" } ?: "—")
                }
                FilledTonalButton(
                    onClick = {
                        if (!DeepDiagnosticsEngine.launchRadioInfoActivity(context)) {
                            onShowMessage("Dial *#*#4636#*#* manually on this ROM.")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Launch *#*#4636#*#* Radio Info")
                }
                AnimatedFeatureInfoDrawer(
                    visible = showGuides,
                    description = "Monitors registered 5G NR & 4G LTE tower metrics (RSRP, RSRQ, SINR, ARFCN) completely offline using Android TelephonyManager."
                )
            }
        }

        // Wi-Fi 6E/7 Channel Congestion Scanner
        item {
            HeroWorkbenchCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Wifi, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Wi-Fi 6E/7 Channel Congestion", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = { wifiChannels = DeepDiagnosticsEngine.scanWifiChannelCongestion(context) }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Rescan Wi-Fi channels")
                    }
                }
                if (wifiChannels.isEmpty()) {
                    Text(
                        "Grant Location permission and enable Wi-Fi to inspect 2.4 / 5 / 6 GHz channel congestion.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        wifiChannels.take(10).forEach { ch ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${ch.bandLabel} • Ch ${ch.channel} (${ch.frequencyMhz} MHz)",
                                        style = TelemetryTypography.metricSmall
                                    )
                                    Text(
                                        "${ch.networkCount} APs • ${ch.strongestDbm} dBm",
                                        style = TelemetryTypography.metricSmall,
                                        color = if (ch.networkCount >= 4) BadgeHardened else BadgeVerified
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 3. OLED BURN-IN, MULTI-TOUCH DIGITIZER, LTPO REFRESH & SENSOR CALIBRATION SUITE
// =================================================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OledAndSensorBenchTab(
    hardwareProfile: DeviceHardwareProfile,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val presence = remember(context) { DeepDiagnosticsEngine.probeSensorPresence(context) }

    var showOledPatternDialog by remember { mutableStateOf(false) }
    var oledPatternIndex by remember { mutableIntStateOf(0) }
    var showTouchDialog by remember { mutableStateOf(false) }

    var liveFps by remember { mutableIntStateOf(0) }
    var gyroBias by remember { mutableFloatStateOf(0f) }
    var magFieldUt by remember { mutableFloatStateOf(0f) }

    // Live Choreographer FPS monitor
    DisposableEffect(Unit) {
        var frames = 0
        var windowStart = 0L
        val cb = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (windowStart == 0L) windowStart = frameTimeNanos
                frames++
                val elapsed = frameTimeNanos - windowStart
                if (elapsed >= 500_000_000L) {
                    liveFps = ((frames * 1_000_000_000L) / elapsed).toInt()
                    frames = 0
                    windowStart = frameTimeNanos
                }
                Choreographer.getInstance().postFrameCallback(this)
            }
        }
        Choreographer.getInstance().postFrameCallback(cb)
        onDispose { Choreographer.getInstance().removeFrameCallback(cb) }
    }

    // Live Gyroscope & Magnetometer calibration listener (only if sensor is present!)
    DisposableEffect(presence) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_GYROSCOPE -> {
                        val mag = sqrt(event.values[0] * event.values[0] + event.values[1] * event.values[1] + event.values[2] * event.values[2])
                        gyroBias = mag
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        val ut = sqrt(event.values[0] * event.values[0] + event.values[1] * event.values[1] + event.values[2] * event.values[2])
                        magFieldUt = ut
                    }
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (presence.hasGyroscope) {
            sm?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)?.let {
                sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI)
            }
        }
        if (presence.hasMagnetometer) {
            sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)?.let {
                sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI)
            }
        }
        onDispose { sm?.unregisterListener(listener) }
    }

    val oledPatterns = remember {
        listOf(
            "Pure Red (#FF0000)" to Color(0xFFFF0000),
            "Pure Green (#00FF00)" to Color(0xFF00FF00),
            "Pure Blue (#0000FF)" to Color(0xFF0000FF),
            "Pure White (#FFFFFF)" to Color(0xFFFFFFFF),
            "50% Uniformity Gray" to Color(0xFF808080),
            "5% OLED Near-Black" to Color(0xFF0D0D0D),
            "True OLED Black (#000000)" to Color.Black
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Real-Time LTPO Refresh Monitor + OLED & Digitizer Launchers
        item {
            HeroWorkbenchCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.DisplaySettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("OLED Uniformity, Digitizer & LTPO Suite", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricChip("LIVE FPS", "$liveFps Hz")
                    MetricChip("MAX PANEL", "${hardwareProfile.maxRefreshRateHz.roundToInt()} Hz")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            oledPatternIndex = 0
                            showOledPatternDialog = true
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("OLED Patterns")
                    }
                    FilledTonalButton(
                        onClick = { showTouchDialog = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Touch Canvas")
                    }
                }
            }
        }

        // Gyroscope & Magnetometer Calibration Check
        item {
            HeroWorkbenchCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Sensors, contentDescription = null, tint = ElectricCyan)
                    Text("Gyroscope & Magnetometer Calibration", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }

                // Gyroscope
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Gyroscope Zero-Drift", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (presence.hasGyroscope) String.format(Locale.US, "Resting drift: %.4f rad/s", gyroBias)
                            else "Hardware sensor unavailable",
                            style = TelemetryTypography.metricSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!presence.hasGyroscope) {
                        StatusPill("Sensor Not Present", BadgeKernelProtected)
                    } else {
                        StatusPill(
                            text = if (gyroBias < 0.05f) "Calibrated" else "Motion / Drift",
                            color = if (gyroBias < 0.05f) BadgeVerified else BadgeHardened
                        )
                    }
                }

                HorizontalDivider()

                // Magnetometer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Magnetometer Field (µT)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (presence.hasMagnetometer) String.format(Locale.US, "Ambient field: %.1f µT (Earth nominal 25–65 µT)", magFieldUt)
                            else "Hardware sensor unavailable",
                            style = TelemetryTypography.metricSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!presence.hasMagnetometer) {
                        StatusPill("Sensor Not Present", BadgeKernelProtected)
                    } else {
                        val nominal = magFieldUt in 20f..70f
                        StatusPill(
                            text = if (nominal) "Nominal" else "Wave Figure-8",
                            color = if (nominal) BadgeVerified else BadgeHardened
                        )
                    }
                }

                if (!presence.hasBarometer) {
                    StatusPill("Barometer: Sensor Not Present", BadgeKernelProtected)
                }
            }
        }
    }

    // Full-screen OLED Burn-In & Uniformity Pattern Dialog
    if (showOledPatternDialog) {
        val (label, bg) = oledPatterns[oledPatternIndex % oledPatterns.size]
        Dialog(
            onDismissRequest = { showOledPatternDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bg)
                    .clickable {
                        if (oledPatternIndex + 1 < oledPatterns.size) oledPatternIndex++
                        else {
                            showOledPatternDialog = false
                            onShowMessage("OLED uniformity cycle complete")
                        }
                    }
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 42.dp)
                ) {
                    Text(
                        text = "$label — Tap screen for next (${oledPatternIndex + 1}/${oledPatterns.size})",
                        style = TelemetryTypography.metricSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }

    // Full-screen Multi-Touch Digitizer Canvas Dialog
    if (showTouchDialog) {
        val activePointers = remember { mutableStateMapOf<Long, Offset>() }
        Dialog(
            onDismissRequest = { showTouchDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                activePointers.clear()
                                event.changes.forEach { change ->
                                    if (change.pressed) {
                                        activePointers[change.id.value] = change.position
                                    }
                                }
                            }
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    activePointers.values.forEach { pt ->
                        drawLine(ElectricCyan.copy(alpha = 0.5f), Offset(0f, pt.y), Offset(size.width, pt.y), strokeWidth = 2f)
                        drawLine(ElectricCyan.copy(alpha = 0.5f), Offset(pt.x, 0f), Offset(pt.x, size.height), strokeWidth = 2f)
                        drawCircle(BadgeVerified, radius = 54f, center = pt, style = Stroke(width = 5f))
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(top = 44.dp, start = 16.dp, end = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill("Active Fingers: ${activePointers.size}", BadgeVerified, pulsing = activePointers.isNotEmpty())
                    IconButton(onClick = { showTouchDialog = false }) {
                        Icon(Icons.Filled.Close, contentDescription = "Close touch test", tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricChip(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(label, style = TelemetryTypography.metricSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = TelemetryTypography.metricMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
