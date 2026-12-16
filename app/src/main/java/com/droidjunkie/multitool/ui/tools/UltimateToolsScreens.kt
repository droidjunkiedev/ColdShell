package com.droidjunkie.multitool.ui.tools

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidjunkie.multitool.automation.LocalAutomationRule
import com.droidjunkie.multitool.automation.LocalRuleEngine
import com.droidjunkie.multitool.automation.RuleDeviceSnapshot
import com.droidjunkie.multitool.automation.RuleTriggerType
import com.droidjunkie.multitool.core.DeviceDiagnostics
import com.droidjunkie.multitool.core.NetworkDevInspector
import com.droidjunkie.multitool.core.StorageManager
import com.droidjunkie.multitool.tools.ApkPreInstallAudit
import com.droidjunkie.multitool.tools.BinaryHeaderInspection
import com.droidjunkie.multitool.tools.BundleInstallerAndAuditor
import com.droidjunkie.multitool.tools.StorageBenchmarkResult
import com.droidjunkie.multitool.tools.StorageTreemapBucket
import com.droidjunkie.multitool.ui.components.AnimatedFeatureInfoDrawer
import com.droidjunkie.multitool.ui.components.StatusPill
import com.droidjunkie.multitool.ui.screens.HeroWorkbenchCard
import com.droidjunkie.multitool.ui.screens.LocalShowFeatureGuides
import com.droidjunkie.multitool.ui.theme.BadgeCritical
import com.droidjunkie.multitool.ui.theme.BadgeHardened
import com.droidjunkie.multitool.ui.theme.BadgeVerified
import com.droidjunkie.multitool.ui.theme.ElectricCyan
import com.droidjunkie.multitool.ui.theme.TelemetryTypography
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

// =================================================================================================
// 1. APK / BUNDLE INSTALLER, PRE-INSTALL AUDITOR & BOOT/PAYLOAD.BIN/AVB INSPECTOR TAB
// =================================================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ApkBundleAndBinaryAuditTab(onShowMessage: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val showGuides = LocalShowFeatureGuides.current

    var auditResult by remember { mutableStateOf<ApkPreInstallAudit?>(null) }
    var binaryResult by remember { mutableStateOf<BinaryHeaderInspection?>(null) }
    var exportPkgInput by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    val auditApkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            auditResult = BundleInstallerAndAuditor.auditApkUri(context, uri)
            busy = false
            if (auditResult == null) onShowMessage("Could not parse selected APK.")
        }
    }

    val splitBundlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            val (_, msg) = BundleInstallerAndAuditor.installSplitBundle(context, uri)
            busy = false
            onShowMessage(msg)
        }
    }

    val binaryHeaderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            binaryResult = BundleInstallerAndAuditor.inspectBinaryUri(context, uri)
            busy = false
            if (binaryResult == null) onShowMessage("Unable to inspect selected binary file.")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Pre-Install APK Auditor
        item {
            HeroWorkbenchCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Pre-Install APK Security Auditor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                AnimatedFeatureInfoDrawer(
                    visible = showGuides,
                    description = "Inspect any APK offline before installing: verifies SHA-256 signing fingerprint, min/target SDK, dangerous permissions, and embedded analytics/ad tracker SDK signatures."
                )
                Button(
                    enabled = !busy,
                    onClick = { auditApkPicker.launch(arrayOf("application/vnd.android.package-archive", "*/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("Pick APK to Audit Before Install")
                }

                auditResult?.let { audit ->
                    HorizontalDivider()
                    Text("${audit.packageName} (${audit.versionName})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("minSdk ${audit.minSdk} • targetSdk ${audit.targetSdk} • ${audit.totalPermissions} permissions", style = TelemetryTypography.metricSmall, color = ElectricCyan)
                    Text("SHA-256 Signing Cert:\n${audit.signingSha256}", style = TelemetryTypography.metricSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    Text("Embedded Trackers (${audit.detectedTrackers.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    if (audit.detectedTrackers.isEmpty()) {
                        StatusPill("Zero Known Trackers Detected", BadgeVerified)
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            audit.detectedTrackers.forEach { tr -> StatusPill(tr, BadgeHardened) }
                        }
                    }

                    Text("Dangerous Permissions (${audit.dangerousPermissions.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    if (audit.dangerousPermissions.isEmpty()) {
                        StatusPill("No High-Risk Permissions", BadgeVerified)
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            audit.dangerousPermissions.forEach { p -> StatusPill(p, BadgeCritical) }
                        }
                    }
                }
            }
        }

        // Multi-APK Split Bundle Installer (.apks / .xapk / .aab) & Installed Exporter
        item {
            HeroWorkbenchCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.FolderZip, contentDescription = null, tint = ElectricCyan)
                    Text("Multi-APK Bundle Installer & Exporter", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                FilledTonalButton(
                    enabled = !busy,
                    onClick = { splitBundlePicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Install Split Bundle (.apks / .xapk / .apk)")
                }
                HorizontalDivider()
                OutlinedTextField(
                    value = exportPkgInput,
                    onValueChange = { exportPkgInput = it },
                    label = { Text("Installed Package to Export as .apks") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    enabled = !busy && exportPkgInput.isNotBlank(),
                    onClick = {
                        scope.launch {
                            busy = true
                            val (_, msg) = BundleInstallerAndAuditor.exportInstalledBundle(context, exportPkgInput)
                            busy = false
                            onShowMessage(msg)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Export Split .apks Bundle to Vault") }
            }
        }

        // Local boot.img / payload.bin / vbmeta AVB0 Header Inspector
        item {
            HeroWorkbenchCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Build, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("boot.img, payload.bin & AVB0 Inspector", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                FilledTonalButton(
                    enabled = !busy,
                    onClick = { binaryHeaderPicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Inspect Binary / Firmware Image Header") }

                binaryResult?.let { bin ->
                    HorizontalDivider()
                    Text(bin.formatLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ElectricCyan)
                    Text("File: ${bin.fileName}  •  Magic: ${bin.magicHex}", style = TelemetryTypography.metricSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    bin.details.forEach { (k, v) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(k, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(v, style = TelemetryTypography.metricSmall)
                        }
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 2. STORAGE TREEMAP, FSTRIM, 4K BENCHMARK, ARCHIVE EXTRACTOR & NETWORK ENGINEERING TAB
// =================================================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StorageAndNetEngineeringTab(onShowMessage: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val showGuides = LocalShowFeatureGuides.current

    var buckets by remember { mutableStateOf<List<StorageTreemapBucket>>(emptyList()) }
    var benchmark by remember { mutableStateOf<StorageBenchmarkResult?>(null) }
    var runningBench by remember { mutableStateOf(false) }

    var wolMac by rememberSaveable { mutableStateOf("AA:BB:CC:DD:EE:FF") }
    var wolBroadcast by rememberSaveable { mutableStateOf("255.255.255.255") }
    var probeIp by rememberSaveable { mutableStateOf("192.168.1.1") }
    var probeStatus by remember { mutableStateOf("") }
    var customDns by rememberSaveable { mutableStateOf("one.one.one.one") }

    val zipExtractPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val (_, msg) = BundleInstallerAndAuditor.extractZipToVault(context, uri)
            onShowMessage(msg)
        }
    }

    LaunchedEffect(Unit) {
        buckets = BundleInstallerAndAuditor.scanStorageBreakdown(context)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Visual Storage Treemap & fstrim
        item {
            HeroWorkbenchCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Storage Treemap & Flash TRIM", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch { buckets = BundleInstallerAndAuditor.scanStorageBreakdown(context) }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) { Text("Rescan", style = MaterialTheme.typography.labelSmall) }
                }

                val maxBytes = buckets.maxOfOrNull { it.bytes }?.coerceAtLeast(1L) ?: 1L
                val primary = MaterialTheme.colorScheme.primary
                val track = MaterialTheme.colorScheme.surfaceContainerHighest

                buckets.forEach { b ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(b.label, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(
                                "${StorageManager.formatBytes(b.bytes)} (${b.fileCount})",
                                style = TelemetryTypography.metricSmall,
                                color = ElectricCyan
                            )
                        }
                        Canvas(modifier = Modifier.fillMaxWidth().height(6.dp)) {
                            val frac = (b.bytes.toFloat() / maxBytes.toFloat()).coerceIn(0.02f, 1f)
                            drawRoundRect(track, cornerRadius = CornerRadius(10f, 10f), size = size)
                            drawRoundRect(primary, cornerRadius = CornerRadius(10f, 10f), size = Size(size.width * frac, size.height))
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = {
                            scope.launch {
                                val (_, msg) = BundleInstallerAndAuditor.runManualFstrim()
                                onShowMessage(msg)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Run fstrim")
                    }
                    OutlinedButton(
                        onClick = { zipExtractPicker.launch(arrayOf("application/zip", "*/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Extract .zip")
                    }
                }
            }
        }

        // Sequential & 4K Storage Benchmark
        item {
            HeroWorkbenchCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Speed, contentDescription = null, tint = ElectricCyan)
                    Text("Sequential & 4K Storage Benchmark", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Button(
                    enabled = !runningBench,
                    onClick = {
                        scope.launch {
                            runningBench = true
                            benchmark = BundleInstallerAndAuditor.runStorageBenchmark(context)
                            runningBench = false
                            onShowMessage("Storage benchmark complete")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (runningBench) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Benchmarking UFS/NVMe Flash...")
                    } else {
                        Text("Run 16MB Seq + 4K Random Read Test")
                    }
                }
                benchmark?.let { bm ->
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(String.format(Locale.US, "Seq Write: %.1f MB/s", bm.sequentialWriteMbPerSec), BadgeVerified)
                        StatusPill(String.format(Locale.US, "Seq Read: %.1f MB/s", bm.sequentialReadMbPerSec), ElectricCyan)
                        StatusPill(String.format(Locale.US, "4K Read: %.0f IOPS", bm.random4kReadIops), MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Network Engineering: Private DNS (DoT/DoH), Wake-on-LAN & Local Port Probe
        item {
            HeroWorkbenchCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Dns, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Private DNS (DoT/DoH), WoL & Port Probe", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                AnimatedFeatureInfoDrawer(
                    visible = showGuides,
                    description = "Configure Android Private DNS via Built-In Wireless ADB / Root or generate Wake-on-LAN magic packets locally."
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BundleInstallerAndAuditor.privateDnsPresets.forEach { (label, host) ->
                        FilledTonalButton(
                            onClick = {
                                customDns = host
                                scope.launch {
                                    val res = BundleInstallerAndAuditor.setPrivateDnsHostname(host)
                                    onShowMessage(if (res.success) "Private DNS -> $host" else res.output.lines().first())
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) { Text(label, style = MaterialTheme.typography.labelSmall) }
                    }
                }

                HorizontalDivider()

                // Wake-on-LAN
                Text("Wake-on-LAN Magic Packet", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = wolMac,
                        onValueChange = { wolMac = it },
                        label = { Text("Target MAC") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = wolBroadcast,
                        onValueChange = { wolBroadcast = it },
                        label = { Text("Broadcast") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                FilledTonalButton(
                    onClick = {
                        scope.launch {
                            val (_, msg) = BundleInstallerAndAuditor.sendWakeOnLan(wolMac, wolBroadcast)
                            onShowMessage(msg)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Power, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Send WoL Magic Packet")
                }

                HorizontalDivider()

                // Local Subnet Port Probe
                Text("Local Host Port Probe (22, 80, 443, 5555, 8080)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = probeIp,
                        onValueChange = { probeIp = it },
                        label = { Text("LAN IP") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                val (ports, msg) = BundleInstallerAndAuditor.probeLocalHostPorts(
                                    probeIp,
                                    listOf(22, 53, 80, 443, 5555, 8080)
                                )
                                probeStatus = if (ports.isEmpty()) msg else "$msg -> Open: ${ports.joinToString(", ")}"
                                onShowMessage(msg)
                            }
                        }
                    ) {
                        Icon(Icons.Filled.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Probe")
                    }
                }
                if (probeStatus.isNotBlank()) {
                    Text(probeStatus, style = TelemetryTypography.metricSmall, color = ElectricCyan)
                }
            }
        }
    }
}

// =================================================================================================
// 3. LOCAL EVENT-DRIVEN AUTOMATION RULE ENGINE CARD
// =================================================================================================

@Composable
fun LocalRuleAutomationCard(onShowMessage: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rules by remember { mutableStateOf(LocalRuleEngine.loadRules(context)) }
    var lastEvalSummary by remember { mutableStateOf("") }

    HeroWorkbenchCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Event-Driven Local Rule Engine", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            FilledTonalButton(
                onClick = {
                    scope.launch {
                        val batt = DeviceDiagnostics.readBatteryTelemetry(context)
                        val wifi = NetworkDevInspector.readWifiVpnSnapshot(context)
                        val snap = RuleDeviceSnapshot(
                            batteryPercent = batt.levelPercent,
                            isCharging = batt.statusLabel.contains("Charging", ignoreCase = true),
                            tempCelsius = batt.tempCelsius,
                            wifiConnected = wifi.bandLabel != "Offline"
                        )
                        val triggered = LocalRuleEngine.evaluateAndExecute(context, snap)
                        lastEvalSummary = if (triggered.isEmpty()) {
                            "Evaluated ${rules.count { it.enabled }} active rule(s): all thresholds nominal."
                        } else {
                            triggered.joinToString("\n") { "• ${it.title}: ${it.message}" }
                        }
                        onShowMessage("Evaluated local rules (${triggered.size} triggered)")
                    }
                },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) { Text("Evaluate Now", style = MaterialTheme.typography.labelSmall) }
        }

        rules.forEach { rule ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rule.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(rule.actionSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { on ->
                                LocalRuleEngine.updateRule(context, rule.id, on, rule.thresholdValue)
                                rules = LocalRuleEngine.loadRules(context)
                            }
                        )
                    }
                    if (rule.triggerType == RuleTriggerType.BATTERY_CHARGE_STOP ||
                        rule.triggerType == RuleTriggerType.THERMAL_CPU_THROTTLE
                    ) {
                        val range = if (rule.triggerType == RuleTriggerType.BATTERY_CHARGE_STOP) 70f..95f else 38f..48f
                        val unit = if (rule.triggerType == RuleTriggerType.BATTERY_CHARGE_STOP) "%" else "°C"
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Threshold", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${rule.thresholdValue}$unit", style = TelemetryTypography.metricSmall, color = ElectricCyan)
                        }
                        Slider(
                            value = rule.thresholdValue.toFloat().coerceIn(range.start, range.endInclusive),
                            onValueChange = { v ->
                                LocalRuleEngine.updateRule(context, rule.id, rule.enabled, v.roundToInt())
                                rules = LocalRuleEngine.loadRules(context)
                            },
                            valueRange = range
                        )
                    }
                }
            }
        }

        if (lastEvalSummary.isNotBlank()) {
            Text(lastEvalSummary, style = TelemetryTypography.metricSmall, color = BadgeVerified)
        }
    }
}
