package com.droidjunkie.multitool.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Usb
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.droidjunkie.multitool.BuildConfig
import com.droidjunkie.multitool.adb.LocalAdbClient
import com.droidjunkie.multitool.adb.WirelessAdbPairingDialog
import com.droidjunkie.multitool.core.DeviceHardwareProfile
import com.droidjunkie.multitool.core.HomeTelemetryPoller
import com.droidjunkie.multitool.data.ToolDestination
import com.droidjunkie.multitool.shell.ShellBackend
import com.droidjunkie.multitool.shell.UnifiedShellRouter
import com.droidjunkie.multitool.ui.components.GlobalToolSearchEntry
import com.droidjunkie.multitool.ui.components.GlobalToolSearchRegistry
import com.droidjunkie.multitool.ui.components.PixelAmber
import com.droidjunkie.multitool.ui.components.PixelBlue
import com.droidjunkie.multitool.ui.components.PixelEmerald
import com.droidjunkie.multitool.ui.components.PixelFlatToolRow
import com.droidjunkie.multitool.ui.components.PixelGlobalSearchBar
import com.droidjunkie.multitool.ui.components.PixelIndigo
import com.droidjunkie.multitool.ui.components.PixelOrange
import com.droidjunkie.multitool.ui.components.PixelPurple
import com.droidjunkie.multitool.ui.components.PixelRose
import com.droidjunkie.multitool.ui.components.PixelSectionHeader
import com.droidjunkie.multitool.ui.components.PixelTeal
import com.droidjunkie.multitool.ui.components.PixelTelemetryPill
import com.droidjunkie.multitool.ui.components.PixelUnlockBanner
import com.droidjunkie.multitool.ui.theme.ElectricCyan
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun SystemLabHubScreen(
    hardwareProfile: DeviceHardwareProfile,
    onOpenNonRootTab: (Int) -> Unit,
    onNavigate: (ToolDestination) -> Unit,
    onSearchNavigate: (GlobalToolSearchEntry) -> Unit = { hit ->
        val nr = hit.nonRootSubTab
        if (nr != null) onOpenNonRootTab(nr) else onNavigate(hit.destination)
    },
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val telemetry by HomeTelemetryPoller.state.collectAsStateWithLifecycle()
    val routerStatus by UnifiedShellRouter.status.collectAsStateWithLifecycle()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showPairingDialog by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        HomeTelemetryPoller.start(context)
        scope.launch { UnifiedShellRouter.probe(context) }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { HomeTelemetryPoller.stop() }
    DisposableEffect(Unit) {
        HomeTelemetryPoller.start(context)
        scope.launch { UnifiedShellRouter.probe(context) }
        onDispose { }
    }

    val batt = telemetry.battery
    val cpuLabel = if (telemetry.topCpuMhz > 0) "${telemetry.topCpuMhz} MHz" else "Protected"
    val displayLabel = "${hardwareProfile.maxRefreshRateHz.toInt()} Hz"
    val battTempLabel = String.format(Locale.US, "%.1f°C", batt.tempCelsius)
    val ramLabel = if (telemetry.totalRamMb > 0L) {
        val usedGb = telemetry.usedRamMb / 1024f
        val totalGb = telemetry.totalRamMb / 1024f
        String.format(Locale.US, "%.1f / %.1f GB", usedGb, totalGb)
    } else {
        "—"
    }

    val searchHits = remember(searchQuery) { GlobalToolSearchRegistry.search(searchQuery) }
    val isConnected = routerStatus.activeBackend != ShellBackend.UNPRIVILEGED
    val statusPillText = when (routerStatus.activeBackend) {
        ShellBackend.ROOT -> "Root Active"
        ShellBackend.LOCAL_ADB -> "ADB Active"
        ShellBackend.UNPRIVILEGED -> "Offline"
    }
    val statusPillColor = when (routerStatus.activeBackend) {
        ShellBackend.ROOT -> PixelEmerald
        ShellBackend.LOCAL_ADB -> ElectricCyan
        ShellBackend.UNPRIVILEGED -> PixelAmber
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "sys_global_search") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PixelGlobalSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search DNS, cache, DPI, EXIF, logcat…"
                )
                AnimatedVisibility(visible = searchHits.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        searchHits.forEach { hit ->
                            PixelFlatToolRow(
                                title = hit.title,
                                subtitle = hit.subtitle,
                                icon = Icons.Filled.Tune,
                                badgeColor = ElectricCyan,
                                onClick = {
                                    searchQuery = ""
                                    onSearchNavigate(hit)
                                }
                            )
                        }
                    }
                }
            }
        }

        if (!isConnected) {
            item(key = "sys_unlock_banner") {
                PixelUnlockBanner(
                    onConnect = { showPairingDialog = true },
                    onResync = {
                        scope.launch {
                            val res = LocalAdbClient.reconnect(context)
                            UnifiedShellRouter.probe(context)
                            onShowMessage(res.output)
                        }
                    }
                )
            }
        }

        // 2x2 Flat Tonal Telemetry Pills
        item(key = "sys_telemetry_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PixelTelemetryPill(
                        label = "CPU Peak",
                        value = cpuLabel,
                        accentColor = ElectricCyan,
                        icon = Icons.Filled.Memory,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(ToolDestination.HARDWARE_SENSORS) }
                    )
                    PixelTelemetryPill(
                        label = "Display",
                        value = displayLabel,
                        accentColor = PixelEmerald,
                        icon = Icons.Filled.Speed,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenNonRootTab(0) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PixelTelemetryPill(
                        label = "Battery",
                        value = battTempLabel,
                        accentColor = PixelAmber,
                        icon = Icons.Filled.BatteryChargingFull,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenNonRootTab(2) }
                    )
                    PixelTelemetryPill(
                        label = "RAM",
                        value = ramLabel,
                        accentColor = PixelPurple,
                        icon = Icons.Filled.DeveloperBoard,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenNonRootTab(1) }
                    )
                }
            }
        }

        // Section: System Controls
        item(key = "sec_system_controls_header") {
            PixelSectionHeader(
                title = "System Controls",
                pillText = statusPillText,
                pillColor = statusPillColor
            )
        }

        item(key = "row_display_motion") {
            PixelFlatToolRow(
                title = "Display & Motion",
                subtitle = "Animations, refresh rate, DPI & dark mode",
                icon = Icons.Filled.Speed,
                badgeColor = PixelBlue,
                onClick = { onOpenNonRootTab(0) }
            )
        }
        item(key = "row_apps_debloat") {
            PixelFlatToolRow(
                title = "Apps & Debloat",
                subtitle = "Disable bloatware, trim cache & export APKs",
                icon = Icons.Filled.Apps,
                badgeColor = PixelEmerald,
                onClick = { onOpenNonRootTab(1) }
            )
        }
        item(key = "row_battery_bg") {
            PixelFlatToolRow(
                title = "Battery & Background",
                subtitle = "Doze mode, wakelocks, standby & Game Mode",
                icon = Icons.Filled.BatteryChargingFull,
                badgeColor = PixelAmber,
                onClick = { onOpenNonRootTab(2) }
            )
        }
        item(key = "row_privacy_dns") {
            PixelFlatToolRow(
                title = "Privacy & DNS",
                subtitle = "Private DNS, scan limits & permissions",
                icon = Icons.Filled.Dns,
                badgeColor = PixelTeal,
                onClick = { onOpenNonRootTab(3) }
            )
        }
        item(key = "row_logs_macros") {
            PixelFlatToolRow(
                title = "Logs & Macros",
                subtitle = "Logcat export, dumpsys & .amtprofile runner",
                icon = Icons.Filled.Terminal,
                badgeColor = PixelPurple,
                onClick = { onOpenNonRootTab(4) }
            )
        }
        item(key = "row_hidden_flags") {
            PixelFlatToolRow(
                title = "Hidden Menus & Flags",
                subtitle = "Desktop mode, SystemUI Tuner & feature flags",
                icon = Icons.Filled.Flag,
                badgeColor = PixelOrange,
                onClick = { onOpenNonRootTab(5) }
            )
        }

        // Section: Hardware Info
        item(key = "sec_hw_info_header") {
            PixelSectionHeader(title = "Hardware Info")
        }

        item(key = "row_system_specs") {
            PixelFlatToolRow(
                title = "System Specs",
                subtitle = "SoC, display capabilities & sensor health",
                icon = Icons.Filled.DeveloperBoard,
                badgeColor = ElectricCyan,
                onClick = { onNavigate(ToolDestination.HARDWARE_SENSORS) }
            )
        }
        item(key = "row_network_auditor") {
            PixelFlatToolRow(
                title = "Network & App Auditor",
                subtitle = "5G/Wi-Fi diagnostics, permissions & trackers",
                icon = Icons.Filled.Router,
                badgeColor = PixelIndigo,
                onClick = { onNavigate(ToolDestination.NETWORK_DEV_LAB) }
            )
        }
        item(key = "row_field_ref") {
            PixelFlatToolRow(
                title = "Field Reference & OBD-II",
                subtitle = "Pinouts, wire gauges & fault code lookup",
                icon = Icons.AutoMirrored.Filled.MenuBook,
                badgeColor = PixelTeal,
                onClick = { onNavigate(ToolDestination.FIELD_REFERENCE) }
            )
        }

        // Progressive disclosure: Root & Recovery (FOSS or rooted devices)
        if (BuildConfig.ENABLE_FULL_ROOT_FLASHING || routerStatus.rootReady) {
            item(key = "sec_root_header") {
                PixelSectionHeader(
                    title = "Root & Recovery",
                    pillText = if (routerStatus.rootReady) "Rooted" else "Optional",
                    pillColor = if (routerStatus.rootReady) PixelEmerald else PixelRose
                )
            }
            if (hardwareProfile.isGoogleTensor) {
                item(key = "row_tensor_lab") {
                    PixelFlatToolRow(
                        title = "Pixel & Tensor Lab",
                        subtitle = "Thermal limits, charge guard & boost clocks",
                        icon = Icons.Filled.Memory,
                        badgeColor = PixelRose,
                        onClick = { onNavigate(ToolDestination.PIXEL_TENSOR_LAB) }
                    )
                }
            }
            item(key = "row_root_workbench") {
                PixelFlatToolRow(
                    title = "Kernel & Module Workbench",
                    subtitle = "Modules, governors, ZRAM & boot scripts",
                    icon = Icons.Filled.Terminal,
                    badgeColor = PixelAmber,
                    onClick = { onNavigate(ToolDestination.ROOT_WORKBENCH) }
                )
            }
            if (BuildConfig.ENABLE_FULL_ROOT_FLASHING) {
                item(key = "row_usb_rescue") {
                    PixelFlatToolRow(
                        title = "USB-C OTG Rescue",
                        subtitle = "Phone-to-phone ADB & Fastboot recovery",
                        icon = Icons.Filled.Usb,
                        badgeColor = PixelBlue,
                        onClick = { onNavigate(ToolDestination.USB_OTG_RESCUE) }
                    )
                }
            }
        }

        item { Spacer(Modifier.height(14.dp)) }
    }

    if (showPairingDialog) {
        WirelessAdbPairingDialog(
            onDismiss = { showPairingDialog = false },
            onResultMessage = onShowMessage
        )
    }
}
