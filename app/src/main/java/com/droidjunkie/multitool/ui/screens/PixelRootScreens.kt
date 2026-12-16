package com.droidjunkie.multitool.ui.screens

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.droidjunkie.multitool.core.ApkInspector
import com.droidjunkie.multitool.core.CoreClockInfo
import com.droidjunkie.multitool.core.CpuMemoryLab
import com.droidjunkie.multitool.core.DeviceDiagnostics
import com.droidjunkie.multitool.core.DeviceHardwareProfile
import com.droidjunkie.multitool.core.DeviceProfileManager
import com.droidjunkie.multitool.core.InstalledAppSummary
import com.droidjunkie.multitool.core.RootShell
import com.droidjunkie.multitool.core.RootStatus
import com.droidjunkie.multitool.core.StorageManager
import com.droidjunkie.multitool.core.ThermalZoneReading
import com.droidjunkie.multitool.data.AppPreferences
import com.droidjunkie.multitool.data.MultiToolDatabase
import com.droidjunkie.multitool.data.PreferencesManager
import com.droidjunkie.multitool.data.RootSnippetEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

// =================================================================================================
// 1. PIXEL & TENSOR LAB
// =================================================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PixelTensorLabScreen(
    hardwareProfile: DeviceHardwareProfile,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var clocks by remember { mutableStateOf<List<CoreClockInfo>>(emptyList()) }
    var thermals by remember { mutableStateOf<List<ThermalZoneReading>>(emptyList()) }
    var rootStatus by remember { mutableStateOf<RootStatus?>(null) }
    var hbmEnabled by remember { mutableStateOf(false) }
    var chargeStopPct by remember { mutableFloatStateOf(80f) }

    val batTelemetry = remember(context) { DeviceDiagnostics.readBatteryTelemetry(context) }
    val cycleSysfs = remember { DeviceProfileManager.readSysfsText("/sys/class/power_supply/battery/cycle_count") }
    val mfgDateSysfs = remember { DeviceProfileManager.readSysfsText("/sys/class/power_supply/battery/manufacturing_date") }
    val chargeStopSysfs = remember {
        DeviceProfileManager.findFirstExistingPath(DeviceProfileManager.chargeStopCandidatePaths)
            ?.let { DeviceProfileManager.readSysfsText(it) }
    }

    val pixelPackages = remember {
        listOf(
            "com.google.android.aicore" to "Android AICore (On-Device ML)",
            "com.google.android.as" to "Android System Intelligence",
            "com.google.android.apps.scone" to "Adaptive Connectivity Services"
        )
    }

    var isResumed by remember { mutableStateOf(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { isResumed = true }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { isResumed = false }

    LaunchedEffect(isResumed) {
        if (!isResumed) return@LaunchedEffect
        while (isActive) {
            val (c, t) = withContext(Dispatchers.IO) {
                CpuMemoryLab.readPerCoreClocks() to CpuMemoryLab.readThermalZones(10)
            }
            clocks = c
            thermals = t
            delay(1500L)
        }
    }

    fun openAppInfo(pkg: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
        runCatching { context.startActivity(intent) }
            .onFailure { onShowMessage("Package $pkg not installed") }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.DeveloperBoard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Pixel & Tensor Hardware Lab", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${hardwareProfile.socFamily.displayName} • ${hardwareProfile.socModelLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (!hardwareProfile.isGoogleTensor) {
                    Text(
                        "Non-Tensor device detected (${hardwareProfile.socFamily.displayName}). Tensor-specific sysfs writes are safely locked.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                KeyValueRow("Active Boot Partition", "/dev/block/by-name/${hardwareProfile.activeBootPartitionName}${hardwareProfile.abSlotSuffix}")
                KeyValueRow("CPU Policy Clusters", hardwareProfile.cpuPolicies.joinToString(", ").ifBlank { "Auto" })
                KeyValueRow("Battery Cycles (HW)", cycleSysfs ?: batTelemetry.cycleCount?.toString() ?: "Restricted")
                KeyValueRow("Battery Mfg Date", mfgDateSysfs ?: "Restricted on non-root")
                KeyValueRow("80% / Charge Stop Node", chargeStopSysfs ?: "System Managed")
            }
        }

        // Live Cluster Clocks & Thermal Zones
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Tensor Cluster Roles & Boost Clocks", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    HorizontalDivider()
                    clocks.forEach { core ->
                        val role = when {
                            core.coreIndex >= clocks.size - 1 -> "Prime (Cortex-X)"
                            core.coreIndex >= clocks.size / 2 -> "Mid Performance"
                            else -> "Efficiency"
                        }
                        KeyValueRow("Core ${core.coreIndex} • $role", "${core.currentMhz} / ${core.maxMhz} MHz")
                    }
                    if (thermals.isNotEmpty()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text("SoC / EdgeTPU / GPU Thermal Zones", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        thermals.take(8).forEach { z ->
                            KeyValueRow(z.name, String.format(Locale.US, "%.1f °C", z.tempCelsius))
                        }
                    }
                }
            }
        }

        // AICore & Pixel Storage Reclaimer
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("AICore & Pixel Storage Reclaimer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Inspect heavy Pixel on-device AI/system packages and jump straight to Clear Storage/Cache (or freeze with root).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    pixelPackages.forEach { (pkg, title) ->
                        val apkSize = remember(pkg) {
                            runCatching {
                                val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    context.packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
                                } else {
                                    @Suppress("DEPRECATION")
                                    context.packageManager.getApplicationInfo(pkg, 0)
                                }
                                File(info.sourceDir).length()
                            }.getOrNull()
                        }
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        if (apkSize != null) "$pkg • Base APK ${StorageManager.formatBytes(apkSize)}"
                                        else "$pkg • Not installed",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (apkSize != null) {
                                    TextButton(onClick = { openAppInfo(pkg) }) { Text("App Info") }
                                    if (rootStatus?.isRooted == true) {
                                        TextButton(onClick = {
                                            scope.launch {
                                                val res = RootShell.exec("pm disable-user --user 0 $pkg")
                                                onShowMessage(if (res.isSuccess) "Frozen $pkg" else "Freeze failed: ${res.stderr}")
                                            }
                                        }) { Text("Freeze") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Shannon Modem & Radio Diagnostics
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Shannon Modem & Radio Diagnostics", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    KeyValueRow("Modem Board", hardwareProfile.modemBoard)
                    KeyValueRow("Baseband", hardwareProfile.basebandVersion)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = {
                            runCatching {
                                val intent = Intent().setClassName("com.android.phone", "com.android.phone.settings.RadioInfo")
                                context.startActivity(intent)
                            }.onFailure {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode("*#*#4636#*#*")}")))
                                }.onFailure { onShowMessage("RadioInfo launcher unavailable on this ROM") }
                            }
                        }) { Text("Radio Info (*#*#4636#*#*)") }

                        OutlinedButton(onClick = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
                                .onFailure { onShowMessage("Unable to open Connectivity settings") }
                        }) { Text("Connectivity Settings") }
                    }
                }
            }
        }

        // Root Tensor Controls
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Root Tensor Controls", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        FilledTonalButton(onClick = {
                            scope.launch {
                                rootStatus = RootShell.probeRoot()
                                onShowMessage(
                                    if (rootStatus?.isRooted == true) "Root active (${rootStatus?.managerName})"
                                    else "Device unrooted — read-only mode"
                                )
                            }
                        }) { Text(if (rootStatus?.isRooted == true) rootStatus!!.managerName else "Check Root") }
                    }

                    val rooted = rootStatus?.isRooted == true
                    val hbmPath = remember { DeviceProfileManager.findFirstExistingPath(DeviceProfileManager.hbmCandidatePaths) }
                    val stopPath = remember { DeviceProfileManager.findFirstExistingPath(DeviceProfileManager.chargeStopCandidatePaths) }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Outdoor High-Brightness Mode (HBM)", style = MaterialTheme.typography.bodyMedium)
                            Text(hbmPath ?: "Unsupported on this panel", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = hbmEnabled,
                            enabled = rooted && hbmPath != null,
                            onCheckedChange = { enable ->
                                scope.launch {
                                    val res = RootShell.exec("echo ${if (enable) 1 else 0} > $hbmPath")
                                    if (res.isSuccess) hbmEnabled = enable
                                    onShowMessage(if (res.isSuccess) "HBM ${if (enable) "enabled" else "disabled"}" else "HBM write failed")
                                }
                            }
                        )
                    }

                    HorizontalDivider()
                    Text("Bypass / Charge Stop Level: ${chargeStopPct.toInt()}%", style = MaterialTheme.typography.labelMedium)
                    Text(stopPath ?: "No supported charge-stop sysfs node detected", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(
                        value = chargeStopPct,
                        enabled = rooted && stopPath != null,
                        onValueChange = { chargeStopPct = it },
                        valueRange = 70f..100f
                    )
                    Button(
                        enabled = rooted && stopPath != null,
                        onClick = {
                            scope.launch {
                                val res = RootShell.exec("echo ${chargeStopPct.toInt()} > $stopPath")
                                onShowMessage(if (res.isSuccess) "Applied charge stop limit ${chargeStopPct.toInt()}%" else "Failed: ${res.stderr}")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Apply Charge Stop Level") }
                }
            }
        }
    }
}

// =================================================================================================
// 2. ROOT & KERNEL WORKBENCH (On-Demand su Probe, 4 Horizontal Sub-Tabs)
// =================================================================================================

@Composable
fun RootWorkbenchScreen(
    database: MultiToolDatabase,
    preferencesManager: PreferencesManager,
    preferences: AppPreferences,
    hardwareProfile: DeviceHardwareProfile,
    onShowMessage: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var rootStatus by remember { mutableStateOf<RootStatus?>(null) }
    var probing by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        probing = true
        rootStatus = RootShell.probeRoot()
        probing = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (probing) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text("Checking root access on demand...", style = MaterialTheme.typography.bodySmall)
            }
        } else {
            val status = rootStatus
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (status?.isRooted == true) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.errorContainer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (status?.isRooted == true) {
                            "${status.managerName} (${status.suVersion}) • SELinux: ${status.selinuxMode}"
                        } else {
                            "Unrooted Device — Read-Only Inspection Mode (su not granted)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        scope.launch {
                            probing = true
                            rootStatus = RootShell.probeRoot()
                            probing = false
                        }
                    }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Re-check root", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        WorkbenchSubTabs(
            tabs = listOf("Kernel & Partitions", "CPU, I/O & Sysctl", "System Debloater", "Props & Root Tools"),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it }
        )

        val isRooted = rootStatus?.isRooted == true
        when (selectedTab) {
            0 -> KernelPartitionsTab(hardwareProfile, isRooted, onShowMessage)
            1 -> CpuIoSysctlTab(preferencesManager, preferences, hardwareProfile, isRooted, onShowMessage)
            2 -> SystemDebloaterTab(isRooted, onShowMessage)
            else -> PropsRootToolsTab(database, rootStatus, isRooted, onShowMessage)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KernelPartitionsTab(
    profile: DeviceHardwareProfile,
    isRooted: Boolean,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var consoleLog by remember { mutableStateOf("") }
    var isFlashing by remember { mutableStateOf(false) }
    var pendingRebootCmd by remember { mutableStateOf<Pair<String, String>?>(null) }

    fun appendLog(line: String) {
        consoleLog = (consoleLog + "\n" + line).trimStart()
    }

    val flashFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                isFlashing = true
                consoleLog = "Staging selected flash package..."
                runCatching {
                    val isZip = uri.toString().endsWith(".zip", true) ||
                        context.contentResolver.getType(uri)?.contains("zip", true) == true
                    val staged = File(context.cacheDir, if (isZip) "flash_ak3.zip" else "flash_boot.img")
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(staged).use { output -> input.copyTo(output) }
                        } ?: throw IllegalStateException("Unable to read selected file")
                    }
                    val ok = if (isZip) {
                        RootShell.flashAnyKernelZip(context, profile.activeBootPartitionName, profile.abSlotSuffix, staged.absolutePath) { line ->
                            scope.launch { appendLog(line) }
                        }
                    } else {
                        RootShell.flashPartitionImage(context, profile.activeBootPartitionName, profile.abSlotSuffix, staged.absolutePath) { line ->
                            scope.launch { appendLog(line) }
                        }
                    }
                    staged.delete()
                    ok
                }.onSuccess { ok ->
                    onShowMessage(if (ok) "Flash finished cleanly" else "Flash failed — see console")
                }.onFailure {
                    appendLog("ERROR: ${it.message}")
                    onShowMessage("Flash error: ${it.message}")
                }
                isFlashing = false
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Text("A/B Slot & Partition Layout", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                KeyValueRow("Active A/B Slot", profile.abSlotSuffix.ifBlank { "A-only / Non-A/B" })
                KeyValueRow("Target Boot Partition", "${profile.activeBootPartitionName}${profile.abSlotSuffix}")
                KeyValueRow("Backup Vault", "filesDir/backups/partitions/")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = isRooted && !isFlashing,
                        onClick = {
                            scope.launch {
                                isFlashing = true
                                consoleLog = ""
                                val out = RootShell.backupActiveBootPartition(context, profile.activeBootPartitionName, profile.abSlotSuffix) { line ->
                                    scope.launch { appendLog(line) }
                                }
                                onShowMessage(if (out != null) "Backed up ${out.name}" else "Backup failed")
                                isFlashing = false
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Backup, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Backup Boot")
                    }
                    FilledTonalButton(
                        enabled = isRooted && !isFlashing,
                        onClick = { flashFilePicker.launch(arrayOf("*/*")) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Flash .img / AK3") }
                }
            }
        }

        if (consoleLog.isNotBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp)
                ) {
                    Text(
                        text = consoleLog,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.verticalScroll(rememberScrollState()).padding(12.dp)
                    )
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Power & Boot Modes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "Reboot" to "reboot",
                            "Recovery" to "reboot recovery",
                            "Bootloader" to "reboot bootloader",
                            "Fastbootd" to "reboot fastboot"
                        ).forEach { (label, cmd) ->
                            OutlinedButton(
                                enabled = isRooted,
                                onClick = { pendingRebootCmd = label to cmd }
                            ) {
                                Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(label)
                            }
                        }
                    }
                }
            }
        }
    }

    pendingRebootCmd?.let { (label, cmd) ->
        AlertDialog(
            onDismissRequest = { pendingRebootCmd = null },
            title = { Text("Confirm $label?") },
            text = { Text("Execute root command '$cmd' immediately?") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        pendingRebootCmd = null
                        scope.launch { RootShell.exec(cmd) }
                    }
                ) { Text(label) }
            },
            dismissButton = { TextButton(onClick = { pendingRebootCmd = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CpuIoSysctlTab(
    preferencesManager: PreferencesManager,
    preferences: AppPreferences,
    profile: DeviceHardwareProfile,
    isRooted: Boolean,
    onShowMessage: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedGov by rememberSaveable { mutableStateOf(preferences.rootBootGovernor.ifBlank { "schedutil" }) }
    var selectedIo by rememberSaveable { mutableStateOf(preferences.rootBootIoScheduler.ifBlank { "mq-deadline" }) }
    var readAheadKb by rememberSaveable { mutableFloatStateOf(512f) }
    var selectedTcp by rememberSaveable { mutableStateOf(preferences.rootBootTcpCongestion.ifBlank { "bbr" }) }
    var swappiness by rememberSaveable {
        mutableFloatStateOf((if (preferences.rootBootSwappiness >= 0) preferences.rootBootSwappiness else 60).toFloat())
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("CPU Cluster Governor (${profile.cpuPolicies.size} policies)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("schedutil", "performance", "powersave", "ondemand", "conservative").forEach { gov ->
                            FilterChip(selected = selectedGov == gov, onClick = { selectedGov = gov }, label = { Text(gov) })
                        }
                    }
                    Button(
                        enabled = isRooted,
                        onClick = {
                            scope.launch {
                                profile.cpuPolicies.forEach { pol ->
                                    RootShell.exec("echo $selectedGov > /sys/devices/system/cpu/cpufreq/$pol/scaling_governor")
                                }
                                preferencesManager.update { it.copy(rootBootGovernor = selectedGov) }
                                onShowMessage("Applied governor '$selectedGov'")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Apply Governor") }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Block I/O (${profile.primaryBlockDevice}) & Sysctl", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("mq-deadline", "kyber", "bfq", "none").forEach { sched ->
                            FilterChip(selected = selectedIo == sched, onClick = { selectedIo = sched }, label = { Text(sched) })
                        }
                    }
                    Text("Read-Ahead: ${readAheadKb.toInt()} KB", style = MaterialTheme.typography.labelMedium)
                    Slider(value = readAheadKb, onValueChange = { readAheadKb = it }, valueRange = 128f..2048f)

                    Text("TCP Congestion Control", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("bbr", "cubic", "westwood").forEach { tcp ->
                            FilterChip(selected = selectedTcp == tcp, onClick = { selectedTcp = tcp }, label = { Text(tcp) })
                        }
                    }

                    Text("vm.swappiness: ${swappiness.toInt()}", style = MaterialTheme.typography.labelMedium)
                    Slider(value = swappiness, onValueChange = { swappiness = it }, valueRange = 0f..160f)

                    Button(
                        enabled = isRooted,
                        onClick = {
                            scope.launch {
                                RootShell.exec("echo $selectedIo > /sys/block/${profile.primaryBlockDevice}/queue/scheduler")
                                RootShell.exec("echo ${readAheadKb.toInt()} > /sys/block/${profile.primaryBlockDevice}/queue/read_ahead_kb")
                                RootShell.exec("sysctl -w net.ipv4.tcp_congestion_control=$selectedTcp")
                                RootShell.exec("sysctl -w vm.swappiness=${swappiness.toInt()}")
                                preferencesManager.update {
                                    it.copy(
                                        rootBootIoScheduler = selectedIo,
                                        rootBootTcpCongestion = selectedTcp,
                                        rootBootSwappiness = swappiness.toInt()
                                    )
                                }
                                onShowMessage("Applied I/O & sysctl tunables")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Apply I/O & Sysctl") }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Apply Tunables on Boot (60s Safety Delay)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("Waits 60 seconds after BOOT_COMPLETED via WorkManager before applying saved tunables.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = preferences.rootApplyOnBoot,
                        enabled = isRooted || preferences.rootApplyOnBoot,
                        onCheckedChange = { enable ->
                            preferencesManager.update { it.copy(rootApplyOnBoot = enable) }
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SystemDebloaterTab(
    isRooted: Boolean,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var includeSystem by rememberSaveable { mutableStateOf(true) }
    var search by rememberSaveable { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<InstalledAppSummary>>(emptyList()) }

    LaunchedEffect(includeSystem) {
        apps = ApkInspector.loadInstalledApps(context, includeSystem = includeSystem)
    }

    val filtered = remember(apps, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) apps else apps.filter { it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }

    fun runPkgCmd(cmd: String, successMsg: String) {
        scope.launch {
            val res = RootShell.exec(cmd)
            onShowMessage(if (res.isSuccess) successMsg else "Failed: ${res.combinedOutput.take(80)}")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("Search packages (${filtered.size})") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                FilterChip(selected = includeSystem, onClick = { includeSystem = !includeSystem }, label = { Text("System") })
            }
        }

        items(filtered.take(80), key = { it.packageName }) { app ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(app.appName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AssistChip(enabled = isRooted, onClick = { runPkgCmd("pm disable-user --user 0 ${app.packageName}", "Frozen ${app.appName}") }, label = { Text("Freeze") })
                        AssistChip(enabled = isRooted, onClick = { runPkgCmd("pm enable ${app.packageName}", "Unfrozen ${app.appName}") }, label = { Text("Unfreeze") })
                        AssistChip(enabled = isRooted, onClick = { runPkgCmd("am force-stop ${app.packageName}", "Force stopped") }, label = { Text("Stop") })
                        AssistChip(enabled = isRooted, onClick = { runPkgCmd("cmd appops set ${app.packageName} RUN_ANY_IN_BACKGROUND ignore", "Restricted background") }, label = { Text("Deny BG") })
                        AssistChip(enabled = isRooted, onClick = { runPkgCmd("pm uninstall --user 0 ${app.packageName}", "Uninstalled for user 0") }, label = { Text("Uninstall u0") })
                    }
                }
            }
        }
    }
}

@Composable
private fun PropsRootToolsTab(
    database: MultiToolDatabase,
    rootStatus: RootStatus?,
    isRooted: Boolean,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snippetDao = remember(database) { database.rootSnippetDao() }
    val snippets by snippetDao.observeAll().collectAsStateWithLifecycle(emptyList())

    var propQuery by rememberSaveable { mutableStateOf("") }
    var propKey by rememberSaveable { mutableStateOf("") }
    var propVal by rememberSaveable { mutableStateOf("") }
    var propOutput by remember { mutableStateOf("") }

    var hostsDraft by remember { mutableStateOf("") }
    var hostsLoaded by remember { mutableStateOf(false) }

    var snippetTitle by rememberSaveable { mutableStateOf("") }
    var snippetCmd by rememberSaveable { mutableStateOf("") }
    var toolOutput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("SELinux & Storage Maintenance", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            enabled = isRooted,
                            onClick = {
                                scope.launch {
                                    val next = if (rootStatus?.selinuxMode.equals("Enforcing", true)) "0" else "1"
                                    val res = RootShell.exec("setenforce $next && getenforce")
                                    toolOutput = "SELinux: ${res.combinedOutput}"
                                    onShowMessage(toolOutput)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Toggle SELinux")
                        }
                        Button(
                            enabled = isRooted,
                            onClick = {
                                scope.launch {
                                    val res = RootShell.exec("fstrim -v /data")
                                    toolOutput = res.combinedOutput.ifBlank { "fstrim exit ${res.exitCode}" }
                                    onShowMessage("fstrim /data complete")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("fstrim /data") }
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("System Properties (getprop / resetprop)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = propQuery, onValueChange = { propQuery = it }, label = { Text("Filter getprop") }, modifier = Modifier.weight(1f), singleLine = true)
                        FilledTonalButton(onClick = {
                            scope.launch {
                                val cmd = if (propQuery.isBlank()) "getprop | head -n 40" else "getprop | grep -i \"${propQuery.replace("\"", "")}\" | head -n 40"
                                val res = if (isRooted) RootShell.exec(cmd) else withContext(Dispatchers.IO) {
                                    runCatching {
                                        val p = ProcessBuilder("sh", "-c", cmd).start()
                                        com.droidjunkie.multitool.core.ShellResult(p.waitFor(), p.inputStream.bufferedReader().readText(), "")
                                    }.getOrDefault(com.droidjunkie.multitool.core.ShellResult(-1, "", "Failed"))
                                }
                                propOutput = res.stdout.ifBlank { "(no matching props)" }
                            }
                        }) { Text("Query") }
                    }
                    if (propOutput.isNotBlank()) {
                        Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().heightIn(max = 150.dp)) {
                            Text(propOutput, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, modifier = Modifier.verticalScroll(rememberScrollState()).padding(8.dp))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = propKey, onValueChange = { propKey = it }, label = { Text("Prop Key") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = propVal, onValueChange = { propVal = it }, label = { Text("Value") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Button(
                        enabled = isRooted && propKey.isNotBlank(),
                        onClick = {
                            scope.launch {
                                val res = RootShell.exec("(resetprop \"$propKey\" \"$propVal\" 2>/dev/null || setprop \"$propKey\" \"$propVal\")")
                                onShowMessage(if (res.isSuccess) "Set $propKey" else "Failed: ${res.stderr}")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Override Property") }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("/system/etc/hosts Editor", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        TextButton(enabled = isRooted, onClick = {
                            scope.launch {
                                hostsDraft = RootShell.readHostsFile()
                                hostsLoaded = true
                            }
                        }) { Text("Load Hosts") }
                    }
                    if (hostsLoaded) {
                        OutlinedTextField(
                            value = hostsDraft,
                            onValueChange = { hostsDraft = it },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 3,
                            maxLines = 8
                        )
                        Button(
                            enabled = isRooted,
                            onClick = {
                                scope.launch {
                                    val res = RootShell.saveHostsFileWithBackup(context, hostsDraft)
                                    onShowMessage(if (res.isSuccess) "Saved hosts (backup created)" else "Save failed: ${res.stderr}")
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Save Hosts (Auto-Backup)") }
                    }
                }
            }
        }

        item {
            var dmesgOutput by remember { mutableStateOf("") }
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Kernel Ring Buffer (dmesg)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        TextButton(
                            enabled = isRooted,
                            onClick = {
                                scope.launch {
                                    val res = RootShell.exec("dmesg | tail -n 50")
                                    dmesgOutput = res.stdout.ifBlank { res.stderr.ifBlank { "No dmesg output" } }
                                }
                            }
                        ) { Text("Read dmesg") }
                    }
                    if (dmesgOutput.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 170.dp)
                        ) {
                            Text(
                                dmesgOutput,
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.verticalScroll(rememberScrollState()).padding(8.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Saved Root Shell Snippets", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(value = snippetTitle, onValueChange = { snippetTitle = it }, label = { Text("Snippet Title") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = snippetCmd, onValueChange = { snippetCmd = it }, label = { Text("Shell Command") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Button(
                        enabled = snippetTitle.isNotBlank() && snippetCmd.isNotBlank(),
                        onClick = {
                            scope.launch {
                                snippetDao.insert(RootSnippetEntity(title = snippetTitle.trim(), command = snippetCmd.trim()))
                                snippetTitle = ""
                                snippetCmd = ""
                                onShowMessage("Saved root snippet")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Save Snippet")
                    }
                }
            }
        }

        if (toolOutput.isNotBlank()) {
            item {
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                    Text(toolOutput, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(12.dp))
                }
            }
        }

        items(snippets, key = { it.id }) { snip ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Terminal, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(snip.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(snip.command, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(enabled = isRooted, onClick = {
                        scope.launch {
                            val res = RootShell.exec(snip.command)
                            toolOutput = "$ ${snip.command}\n${res.combinedOutput.ifBlank { "(exit ${res.exitCode})" }}"
                        }
                    }) { Icon(Icons.Filled.PlayArrow, contentDescription = "Run snippet") }
                    IconButton(onClick = { scope.launch { snippetDao.deleteById(snip.id) } }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete snippet")
                    }
                }
            }
        }
    }
}
