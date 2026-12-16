package com.droidjunkie.multitool.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.droidjunkie.multitool.core.DeviceHardwareProfile
import com.droidjunkie.multitool.core.HomeTelemetryPoller
import com.droidjunkie.multitool.core.SectionCollapseStore
import com.droidjunkie.multitool.data.ToolDestination
import com.droidjunkie.multitool.ui.components.StatusPill
import com.droidjunkie.multitool.ui.theme.BadgeHardened
import com.droidjunkie.multitool.ui.theme.BadgeVerified
import com.droidjunkie.multitool.ui.theme.ElectricCyan
import com.droidjunkie.multitool.ui.theme.TelemetryTypography
import kotlinx.coroutines.launch
import java.util.Locale

private val LabHairline = Color(0xFF1E1E24)

private data class LabActionItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

/**
 * Tab 3: System & Lab (Engineering, Non-Root & Diagnostics)
 * Pinned Live Telemetry Strip + 3 DataStore-persisted collapsible sections:
 * A. Wireless ADB Command Console & Workbench (First — zero-dependency UID 2000)
 * B. Hardware, Radio & Diagnostics (Read-Only Telemetry)
 * C. Root, Kernel & Boot (Root-Gated & Bring-Your-Own-Files)
 */
@Composable
fun SystemLabHubScreen(
    hardwareProfile: DeviceHardwareProfile,
    onOpenNonRootTab: (Int) -> Unit,
    onNavigate: (ToolDestination) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val telemetry by HomeTelemetryPoller.state.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { HomeTelemetryPoller.start(context) }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { HomeTelemetryPoller.stop() }
    DisposableEffect(Unit) {
        HomeTelemetryPoller.start(context)
        onDispose { }
    }

    val nonRootExpanded by remember(context) {
        SectionCollapseStore.observeSectionExpanded(context, SectionCollapseStore.SEC_WIRELESS_ADB, true)
    }.collectAsStateWithLifecycle(initialValue = true)

    val hardwareExpanded by remember(context) {
        SectionCollapseStore.observeSectionExpanded(context, SectionCollapseStore.SEC_HARDWARE_RADIO, true)
    }.collectAsStateWithLifecycle(initialValue = true)

    val rootExpanded by remember(context) {
        SectionCollapseStore.observeSectionExpanded(context, SectionCollapseStore.SEC_ROOT_KERNEL, false)
    }.collectAsStateWithLifecycle(initialValue = false)

    val batt = telemetry.battery
    val cpuLabel = if (telemetry.topCpuMhz > 0) "${telemetry.topCpuMhz} MHz" else "Protected"
    val ramLabel = if (telemetry.totalRamMb > 0) "${telemetry.usedRamMb}/${telemetry.totalRamMb} MB" else "—"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Pinned Compact Live Telemetry Strip
        item(key = "live_telemetry_strip") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, LabHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TelemetryMiniMetric("CPU PEAK", cpuLabel, ElectricCyan)
                    TelemetryMiniMetric("DISPLAY", "${hardwareProfile.maxRefreshRateHz.toInt()} Hz", BadgeVerified)
                    TelemetryMiniMetric("BATTERY", String.format(Locale.US, "%dmA %.1f°C", batt.currentMa.toInt(), batt.tempCelsius), MaterialTheme.colorScheme.primary)
                    TelemetryMiniMetric("RAM", ramLabel, MaterialTheme.colorScheme.onSurface)
                }
            }
        }

        // Section A: Wireless ADB Command Console & Workbench (First)
        item(key = "section_nonroot") {
            LabCollapsibleSection(
                title = "Wireless ADB Command Console & Workbench",
                badgeText = "Zero-Dependency UID 2000 • 6 Decks",
                badgeColor = BadgeVerified,
                expanded = nonRootExpanded,
                onToggle = {
                    scope.launch {
                        SectionCollapseStore.setSectionExpanded(context, SectionCollapseStore.SEC_WIRELESS_ADB, !nonRootExpanded)
                    }
                },
                items = listOf(
                    LabActionItem(
                        "Deck 1: UI, Display & Speed",
                        "0.0x–1.0x animations, 60–144Hz lock, 15s DPI/resolution guard, status bar blacklist & force dark",
                        Icons.Filled.Speed
                    ) { onOpenNonRootTab(0) },
                    LabActionItem(
                        "Deck 2: App Debloater & Package Manager",
                        "OEM presets, Disable/Uninstall/Restore/Suspend, cache trim, ART speed-profile & split-APK export",
                        Icons.Filled.CleaningServices
                    ) { onOpenNonRootTab(1) },
                    LabActionItem(
                        "Deck 3: Battery, Doze & Background AppOps",
                        "Force/Unforce Doze, AppOps wakelock silencer, Standby buckets, Game Mode & max cached processes",
                        Icons.Filled.BatteryChargingFull
                    ) { onOpenNonRootTab(2) },
                    LabActionItem(
                        "Deck 4: Privacy, Private DNS & Permissions",
                        "Cloudflare/Quad9/Mullvad/AdGuard DNS, Wi-Fi/BLE scan kill-switches, pm grant & Restricted Settings",
                        Icons.Filled.Dns
                    ) { onOpenNonRootTab(3) },
                    LabActionItem(
                        "Deck 5: Live Diagnostics, Logcat & Shell Macros",
                        "Filtered logcat export/email, dumpsys battery/thermal/meminfo & multi-line .amtprofile Macro Runner",
                        Icons.Filled.Storage
                    ) { onOpenNonRootTab(4) },
                    LabActionItem(
                        "Deck 6: Feature Flags & Hidden System Menus",
                        "Freeform/Desktop/Predictive Back, SystemUI Tuner, *#*#4636#*#*, OEM scanner & DeviceConfig GMS Lock",
                        Icons.Filled.Flag
                    ) { onOpenNonRootTab(5) }
                )
            )
        }

        // Section B: Hardware, Radio & Diagnostics (Read-Only Telemetry)
        item(key = "section_hardware") {
            LabCollapsibleSection(
                title = "Hardware, Radio & Diagnostics",
                badgeText = "Read-Only Telemetry",
                badgeColor = ElectricCyan,
                expanded = hardwareExpanded,
                onToggle = {
                    scope.launch {
                        SectionCollapseStore.setSectionExpanded(context, SectionCollapseStore.SEC_HARDWARE_RADIO, !hardwareExpanded)
                    }
                },
                items = listOf(
                    LabActionItem(
                        "CPU, Display & Sensors",
                        "SoC topology, display/HDR capabilities, OLED uniformity & raw sensor readouts",
                        Icons.Filled.DeveloperBoard
                    ) { onNavigate(ToolDestination.HARDWARE_SENSORS) },
                    LabActionItem(
                        "Network & Cellular Lab",
                        "Wi-Fi 6E/7 congestion, 5G NR / LTE band info, local ping/DNS & Permission Auditor",
                        Icons.Filled.Router
                    ) { onNavigate(ToolDestination.NETWORK_DEV_LAB) },
                    LabActionItem(
                        "Field Reference & OBD-II",
                        "Hardware pinouts, 12V wire gauges & offline OBD-II diagnostic tables",
                        Icons.AutoMirrored.Filled.MenuBook
                    ) { onNavigate(ToolDestination.FIELD_REFERENCE) }
                )
            )
        }

        // Section C: Root, Kernel & Boot (Root-Gated & Bring-Your-Own-Files)
        item(key = "section_root") {
            val rootItems = buildList {
                if (hardwareProfile.isGoogleTensor) {
                    add(
                        LabActionItem(
                            "Pixel & Tensor Lab",
                            "Tensor thermal ceilings, charging bypass/guard & hardware-specific controls",
                            Icons.Filled.Memory
                        ) { onNavigate(ToolDestination.PIXEL_TENSOR_LAB) }
                    )
                }
                add(
                    LabActionItem(
                        "Kernel & Module Workbench",
                        if (com.droidjunkie.multitool.BuildConfig.ENABLE_FULL_ROOT_FLASHING) {
                            "Magisk/KernelSU module manager, CPU/GPU governors, ZRAM/I/O & service.d scripts"
                        } else {
                            "Read-only kernel telemetry, CPU/GPU governors & hardware inspection"
                        },
                        Icons.Filled.Terminal
                    ) { onNavigate(ToolDestination.ROOT_WORKBENCH) }
                )
                if (com.droidjunkie.multitool.BuildConfig.ENABLE_FULL_ROOT_FLASHING) {
                    add(
                        LabActionItem(
                            "USB-C OTG Rescue",
                            "Phone-to-phone ADB & Fastboot recovery bridge over USB-C OTG",
                            Icons.Filled.Usb
                        ) { onNavigate(ToolDestination.USB_OTG_RESCUE) }
                    )
                }
            }
            LabCollapsibleSection(
                title = "Root, Kernel & Boot",
                badgeText = "Root-Gated • BYOF",
                badgeColor = BadgeHardened,
                expanded = rootExpanded,
                onToggle = {
                    scope.launch {
                        SectionCollapseStore.setSectionExpanded(context, SectionCollapseStore.SEC_ROOT_KERNEL, !rootExpanded)
                    }
                },
                items = rootItems
            )
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun TelemetryMiniMetric(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(label, style = TelemetryTypography.metricSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(value, style = TelemetryTypography.metricSmall, color = color, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun LabCollapsibleSection(
    title: String,
    badgeText: String,
    badgeColor: Color,
    expanded: Boolean,
    onToggle: () -> Unit,
    items: List<LabActionItem>
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, LabHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    StatusPill(text = badgeText, color = badgeColor)
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = "Toggle $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items.forEach { item ->
                        Surface(
                            onClick = item.onClick,
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(0.75.dp, LabHairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(badgeColor.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(item.icon, contentDescription = null, tint = badgeColor, modifier = Modifier.size(20.dp))
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
