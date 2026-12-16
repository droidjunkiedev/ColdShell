package com.droidjunkie.multitool.ui.root

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.droidjunkie.multitool.core.DeviceHardwareProfile
import com.droidjunkie.multitool.core.SetupChecklistStore
import com.droidjunkie.multitool.core.SystemRiskGuard
import com.droidjunkie.multitool.root.FastRootEngine
import com.droidjunkie.multitool.root.HardwareAndThermalController
import com.droidjunkie.multitool.root.HardwareTuneState
import com.droidjunkie.multitool.root.InstalledRootModule
import com.droidjunkie.multitool.root.IntegrityModulesState
import com.droidjunkie.multitool.root.LiveTcpSocketEntry
import com.droidjunkie.multitool.root.MagiskFlasherEngine
import com.droidjunkie.multitool.root.PowerAction
import com.droidjunkie.multitool.root.PrivacyAndIntegrityManager
import com.droidjunkie.multitool.root.RootEnvironmentManager
import com.droidjunkie.multitool.root.RootEnvironmentState
import com.droidjunkie.multitool.service.FloatingOverlayService
import com.droidjunkie.multitool.ui.components.AnimatedFeatureInfoDrawer
import com.droidjunkie.multitool.ui.components.CriticalActionDialog
import com.droidjunkie.multitool.ui.components.OledConsoleBox
import com.droidjunkie.multitool.ui.components.SemanticPostureBadge
import com.droidjunkie.multitool.ui.components.StatusPill
import com.droidjunkie.multitool.ui.screens.LocalShowFeatureGuides
import com.droidjunkie.multitool.ui.screens.SystemDebloaterTab
import com.droidjunkie.multitool.ui.screens.WorkbenchSubTabs
import com.droidjunkie.multitool.ui.theme.BadgeCritical
import com.droidjunkie.multitool.ui.theme.BadgeHardened
import com.droidjunkie.multitool.ui.theme.BadgeKernelProtected
import com.droidjunkie.multitool.ui.theme.BadgeVerified
import com.droidjunkie.multitool.ui.theme.ElectricCyan
import com.droidjunkie.multitool.ui.theme.TelemetryTypography
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Unified 0.6.0-beta Root & Boot Workbench + Hardware/Privacy Suite:
 * 1. Live Telemetry Header Card (provider, A/B slot, SELinux toggle, Zygisk engine, (i) toggle)
 * 2. Flasher, On-Device Boot Patcher, Critical Partition Vault & OledConsoleBox
 * 3. Live Module Manager & Anti-Bootloop Guard
 * 4. Silicon, Battery Charge-Stop, ZRAM, TCP & resetprop Kernel Tuner
 * 5. Integrity (TrickyStore/PIF/Shamiko), Per-UID Firewall, Live Sockets, Systemless Hosts & Whiteout
 * 6. Superuser Policy, 6-Way Power Matrix & Broken-Button Rescue Floating Overlay
 *
 * Strictly zero-panic read-only fallback on unrooted devices and GrapheneOS.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RootWorkbenchScreen(
    hardwareProfile: DeviceHardwareProfile,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val showGuides = LocalShowFeatureGuides.current
    val overlayRunning by FloatingOverlayService.runningFlow.collectAsStateWithLifecycle()

    var selectedSubTab by rememberSaveable { mutableIntStateOf(0) }
    var env by remember { mutableStateOf(RootEnvironmentState()) }
    var modules by remember { mutableStateOf<List<InstalledRootModule>>(emptyList()) }
    var hwState by remember { mutableStateOf(HardwareTuneState()) }
    var integrityState by remember { mutableStateOf(IntegrityModulesState()) }
    var liveSockets by remember { mutableStateOf<List<LiveTcpSocketEntry>>(emptyList()) }
    var loadingEnv by remember { mutableStateOf(true) }

    var selectedPartition by rememberSaveable {
        mutableStateOf(if (hardwareProfile.usesInitBoot) "init_boot" else "boot")
    }
    var pendingFlashUri by remember { mutableStateOf<Uri?>(null) }
    var showFlashConfirmDialog by remember { mutableStateOf(false) }
    var pendingPowerAction by remember { mutableStateOf<PowerAction?>(null) }
    var showDebloaterSheet by remember { mutableStateOf(false) }

    var isBusy by remember { mutableStateOf(false) }
    var consoleExpanded by rememberSaveable { mutableStateOf(true) }
    var operationFinishedSuccess by remember { mutableStateOf(false) }
    val consoleLogs = remember { mutableStateListOf<String>() }

    // Hardware & resetprop inputs
    var chargeStopSlider by remember { mutableFloatStateOf(80f) }
    var propKeyInput by rememberSaveable { mutableStateOf("") }
    var propValInput by rememberSaveable { mutableStateOf("") }

    // Integrity / Firewall / Whiteout inputs
    var targetTxtDraft by rememberSaveable { mutableStateOf("") }
    var firewallUidInput by rememberSaveable { mutableStateOf("") }
    var firewallBlockWifi by rememberSaveable { mutableStateOf(true) }
    var firewallBlockCell by rememberSaveable { mutableStateOf(true) }
    var whiteoutPathInput by rememberSaveable { mutableStateOf("") }

    fun appendLog(line: String) {
        scope.launch {
            consoleLogs.add(line)
            if (consoleLogs.size > 400) {
                consoleLogs.removeAt(0)
            }
        }
    }

    fun refreshAll() {
        scope.launch {
            loadingEnv = true
            val probed = RootEnvironmentManager.probeEnvironment(hardwareProfile.isGrapheneOS)
            env = probed
            if (probed.isRooted) {
                FastRootEngine.probeSinglePass(context)
                modules = RootEnvironmentManager.listInstalledModules()
                hwState = HardwareAndThermalController.probeHardwareState()
                chargeStopSlider = hwState.chargeStopLevelPct.toFloat().coerceIn(70f, 100f)
                integrityState = PrivacyAndIntegrityManager.probeIntegrityState()
                targetTxtDraft = integrityState.targetTxtEntries.joinToString("\n")
            } else {
                modules = emptyList()
                hwState = HardwareTuneState(isRooted = false)
                integrityState = IntegrityModulesState()
            }
            liveSockets = PrivacyAndIntegrityManager.readLiveTcpSockets(25)
            loadingEnv = false
        }
    }

    LaunchedEffect(Unit) { refreshAll() }

    val moduleZipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        consoleExpanded = true
        operationFinishedSuccess = false
        isBusy = true
        consoleLogs.clear()
        appendLog("> Initiating module archive flash...")
        scope.launch {
            val res = MagiskFlasherEngine.installModuleZip(context, uri) { appendLog(it) }
            isBusy = false
            operationFinishedSuccess = res.success
            onShowMessage(res.summary)
            if (res.success) modules = RootEnvironmentManager.listInstalledModules()
        }
    }

    val bootPatchPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        consoleExpanded = true
        operationFinishedSuccess = false
        isBusy = true
        consoleLogs.clear()
        appendLog("> Launching on-device boot image patcher...")
        scope.launch {
            val res = MagiskFlasherEngine.patchBootImage(context, uri) { appendLog(it) }
            isBusy = false
            operationFinishedSuccess = res.success
            onShowMessage(res.summary)
        }
    }

    val partitionImgPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingFlashUri = uri
            showFlashConfirmDialog = true
        }
    }

    val keyboxXmlPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val (ok, msg) = PrivacyAndIntegrityManager.importKeyboxXml(context, uri)
            onShowMessage(msg)
            if (ok) integrityState = PrivacyAndIntegrityManager.probeIntegrityState()
        }
    }

    val effectiveSlot = env.activeSlotSuffix.ifBlank { hardwareProfile.abSlotSuffix }
    val targetBlockDisplay = "$selectedPartition$effectiveSlot"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        WorkbenchSubTabs(
            tabs = listOf(
                "Flash & Modules",
                "Silicon & Kernel",
                "Integrity & Firewall",
                "Policy & Power"
            ),
            selectedIndex = selectedSubTab,
            onSelect = { selectedSubTab = it }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // =========================================================================
            // SECTION 1: LIVE TELEMETRY HEADER CARD (Always visible at top)
            // =========================================================================
            item(key = "root_telemetry_header") {
                WorkbenchCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Terminal,
                                contentDescription = null,
                                tint = if (env.isRooted) BadgeVerified else BadgeHardened
                            )
                            Column {
                                Text(
                                    text = "Root & Boot Workbench",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (loadingEnv) "Probing root & kernel posture..."
                                    else "${env.provider.displayName} • ${env.providerVersion}",
                                    style = TelemetryTypography.metricSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row {
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        SetupChecklistStore.setShowFeatureGuides(context, !showGuides)
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = "Toggle feature explanations",
                                    tint = if (showGuides) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { refreshAll() }, enabled = !isBusy) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Refresh root telemetry")
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SemanticPostureBadge(
                            label = if (env.isRooted) env.provider.displayName else env.hardenedHint
                        )
                        StatusPill(
                            text = "Slot: ${effectiveSlot.ifBlank { "Single" }}",
                            color = ElectricCyan
                        )
                        val seColor = when {
                            env.selinuxProtected -> BadgeKernelProtected
                            env.selinuxMode.equals("Permissive", ignoreCase = true) -> BadgeHardened
                            else -> BadgeVerified
                        }
                        StatusPill(
                            text = "SELinux: ${env.selinuxMode}",
                            color = seColor,
                            onClick = if (env.isRooted && !env.selinuxProtected) {
                                {
                                    scope.launch {
                                        val nextEnforcing = !env.selinuxMode.equals("Enforcing", ignoreCase = true)
                                        val ok = RootEnvironmentManager.setSelinuxEnforcing(nextEnforcing)
                                        if (ok) {
                                            onShowMessage("SELinux set to ${if (nextEnforcing) "Enforcing" else "Permissive"}")
                                            refreshAll()
                                        } else {
                                            onShowMessage("Kernel blocked SELinux toggle (Kernel Protected)")
                                        }
                                    }
                                }
                            } else null
                        )
                        StatusPill(
                            text = "Zygisk: ${env.zygiskEngine}",
                            color = if (env.zygiskEnabled) BadgeVerified else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (!env.isRooted && !loadingEnv) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(0.75.dp, BadgeHardened.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = BadgeHardened,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (hardwareProfile.isGrapheneOS) {
                                        "GrapheneOS Hardened Mode active. Destructive flash & root writes are safely locked in read-only mode."
                                    } else {
                                        "Device is unrooted. Telemetry runs in read-only mode; root flashing, patching, and firewall writes are disabled."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    AnimatedFeatureInfoDrawer(
                        visible = showGuides,
                        description = "Provider-agnostic workbench supporting Magisk, KernelSU, APatch, and legacy su via libsu. Every sysfs, block device, and shell call degrades gracefully without crashing on unrooted or hardened kernels."
                    )
                }
            }

            when (selectedSubTab) {
                // =========================================================================
                // SUB-TAB 0: FLASHER, BOOT PATCHER, CRITICAL VAULT & MODULE MANAGER
                // =========================================================================
                0 -> {
                    item(key = "flasher_patcher_vault_card") {
                        WorkbenchCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.UploadFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    "Flasher, Boot Patcher & Partition Vault",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            AnimatedFeatureInfoDrawer(
                                visible = showGuides,
                                description = "Install Magisk/KernelSU module ZIPs, patch stock boot/init_boot images on-device, flash raw .img partitions to the active A/B slot, or dump all critical partitions (init_boot, boot, vbmeta, dtbo, persist/efs) into /sdcard/Download/AMT_Backups/."
                            )

                            Text(
                                "Active Target: /dev/block/by-name/$targetBlockDisplay",
                                style = TelemetryTypography.metricSmall,
                                color = ElectricCyan
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("init_boot", "boot", "vendor_boot", "dtbo").forEach { part ->
                                    FilterChip(
                                        selected = selectedPartition == part,
                                        onClick = { selectedPartition = part },
                                        label = { Text("$part$effectiveSlot", style = TelemetryTypography.metricSmall) }
                                    )
                                }
                            }

                            val flashReady = com.droidjunkie.multitool.BuildConfig.ENABLE_FULL_ROOT_FLASHING &&
                                env.isRooted && !isBusy
                            if (!com.droidjunkie.multitool.BuildConfig.ENABLE_FULL_ROOT_FLASHING) {
                                StatusPill(
                                    text = "Google Play Edition • Flashing Disabled",
                                    color = BadgeHardened
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { moduleZipPicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                                        enabled = flashReady,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Extension, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Flash Module", maxLines = 1)
                                    }
                                    FilledTonalButton(
                                        onClick = { bootPatchPicker.launch(arrayOf("application/octet-stream", "*/*")) },
                                        enabled = flashReady,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Patch Boot .img", maxLines = 1)
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = { partitionImgPicker.launch(arrayOf("application/octet-stream", "*/*")) },
                                    enabled = flashReady && env.blockDeviceAccessible,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Flash .img", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        consoleExpanded = true
                                        operationFinishedSuccess = false
                                        isBusy = true
                                        consoleLogs.clear()
                                        appendLog("> Backing up $targetBlockDisplay ...")
                                        scope.launch {
                                            val res = MagiskFlasherEngine.backupPartitionImage(
                                                partitionBaseName = selectedPartition,
                                                slotSuffix = effectiveSlot
                                            ) { appendLog(it) }
                                            isBusy = false
                                            operationFinishedSuccess = res.success
                                            onShowMessage(res.summary)
                                        }
                                    },
                                    enabled = flashReady && env.blockDeviceAccessible,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Backup $selectedPartition", maxLines = 1)
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    consoleExpanded = true
                                    operationFinishedSuccess = false
                                    isBusy = true
                                    consoleLogs.clear()
                                    scope.launch {
                                        val res = MagiskFlasherEngine.backupCriticalPartitionVault(effectiveSlot) {
                                            appendLog(it)
                                        }
                                        isBusy = false
                                        operationFinishedSuccess = res.success
                                        onShowMessage(res.summary)
                                    }
                                },
                                enabled = flashReady && env.blockDeviceAccessible,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Backup Critical Partition Vault (All)")
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { consoleExpanded = !consoleExpanded }
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        "OLED Terminal Console",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (isBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp
                                        )
                                    }
                                }
                                Text(
                                    if (consoleExpanded) "Hide" else "Show (${consoleLogs.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            if (consoleExpanded) {
                                OledConsoleBox(
                                    logs = consoleLogs,
                                    title = "FLASHER & DD LIVE STREAM",
                                    emptyPlaceholder = "> Ready. Flash module, patch stock boot, or dump partition vault."
                                )
                            }

                            if (operationFinishedSuccess && env.isRooted && !isBusy) {
                                Button(
                                    onClick = { pendingPowerAction = PowerAction.SYSTEM },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Reboot Now to Activate Changes")
                                }
                            }
                        }
                    }

                    // Module Manager + Anti-Bootloop Guard
                    item(key = "module_manager_card") {
                        WorkbenchCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.Extension, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text("Live Module Manager", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                }
                                Text("${modules.size} installed", style = TelemetryTypography.metricSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }

                            // Anti-Bootloop Guard Row
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "Anti-Bootloop Guard (post-fs-data.d)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            "Auto-disables all modules after 3 consecutive failed boots.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = env.bootloopGuardInstalled,
                                        enabled = env.isRooted && !isBusy,
                                        onCheckedChange = { enable ->
                                            scope.launch {
                                                val ok = RootEnvironmentManager.setBootloopGuardEnabled(enable)
                                                onShowMessage(
                                                    if (ok) if (enable) "Anti-Bootloop Guard installed" else "Anti-Bootloop Guard removed"
                                                    else "Failed updating Anti-Bootloop Guard"
                                                )
                                                refreshAll()
                                            }
                                        }
                                    )
                                }
                            }

                            if (modules.isEmpty()) {
                                Text(
                                    text = if (env.isRooted) "No modules detected in /data/adb/modules."
                                    else "Module directory /data/adb/modules requires root access.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    modules.forEach { mod ->
                                        ModuleEntryRow(
                                            module = mod,
                                            enabledControls = env.isRooted && !isBusy,
                                            onToggleEnabled = { enable ->
                                                scope.launch {
                                                    val ok = RootEnvironmentManager.setModuleEnabled(mod.id, enable)
                                                    if (ok) {
                                                        modules = RootEnvironmentManager.listInstalledModules()
                                                        onShowMessage("${mod.name}: ${if (enable) "Enabled" else "Disabled"} (reboot required)")
                                                    } else {
                                                        onShowMessage("Failed updating ${mod.name}")
                                                    }
                                                }
                                            },
                                            onToggleRemove = {
                                                scope.launch {
                                                    val next = !mod.isPendingRemoval
                                                    val ok = RootEnvironmentManager.setModulePendingRemoval(mod.id, next)
                                                    if (ok) {
                                                        modules = RootEnvironmentManager.listInstalledModules()
                                                        onShowMessage(
                                                            if (next) "${mod.name} flagged for removal on reboot"
                                                            else "Canceled removal of ${mod.name}"
                                                        )
                                                    } else {
                                                        onShowMessage("Failed updating removal flag for ${mod.name}")
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // =========================================================================
                // SUB-TAB 1: SILICON, BATTERY CHARGE-STOP, ZRAM, TCP & RESETPROP TUNER
                // =========================================================================
                1 -> {
                    item(key = "hw_governors_card") {
                        WorkbenchCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("CPU Cluster Governors", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            }
                            AnimatedFeatureInfoDrawer(
                                visible = showGuides,
                                description = "Adjust per-cluster cpufreq governors (policy0, policy4, policy7). Writes are applied live and can be persisted across reboots via /data/adb/service.d/amt_hardware_tune.sh."
                            )
                            if (hwState.clusters.isEmpty()) {
                                SemanticPostureBadge(if (env.isRooted) "Kernel Protected" else "Unrooted")
                                Text(
                                    "CPU governor controls require root access to /sys/devices/system/cpu/cpufreq/policy*.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                hwState.clusters.forEach { cluster ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text("${cluster.policyName} • ${cluster.roleLabel}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                Text(
                                                    "${cluster.currentFreqMhz}/${cluster.maxFreqMhz} MHz",
                                                    style = TelemetryTypography.metricSmall,
                                                    color = ElectricCyan
                                                )
                                            }
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                cluster.availableGovernors.forEach { gov ->
                                                    FilterChip(
                                                        selected = cluster.currentGovernor == gov,
                                                        onClick = {
                                                            scope.launch {
                                                                val ok = HardwareAndThermalController.setClusterGovernor(cluster.policyName, gov)
                                                                onShowMessage(if (ok) "${cluster.policyName} -> $gov" else "Kernel rejected $gov")
                                                                hwState = HardwareAndThermalController.probeHardwareState()
                                                            }
                                                        },
                                                        label = { Text(gov, style = TelemetryTypography.metricSmall) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "battery_zram_tcp_card") {
                        WorkbenchCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Battery Charge-Stop, ZRAM & TCP", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            }

                            // Charge stop slider (70-100%)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Charge Stop Limit", style = MaterialTheme.typography.titleSmall)
                                    Text("${chargeStopSlider.roundToInt()}%", style = TelemetryTypography.metricMedium, color = MaterialTheme.colorScheme.primary)
                                }
                                Slider(
                                    value = chargeStopSlider,
                                    onValueChange = { chargeStopSlider = it },
                                    valueRange = 70f..100f,
                                    steps = 5,
                                    enabled = env.isRooted && hwState.chargeStopNode != null
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilledTonalButton(
                                        onClick = {
                                            scope.launch {
                                                val (_, msg) = HardwareAndThermalController.setChargeStopLevel(chargeStopSlider.roundToInt())
                                                onShowMessage(msg)
                                                hwState = HardwareAndThermalController.probeHardwareState()
                                            }
                                        },
                                        enabled = env.isRooted && hwState.chargeStopNode != null,
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Apply Limit") }
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                val (_, msg) = HardwareAndThermalController.setInputSuspend(!hwState.inputSuspended)
                                                onShowMessage(msg)
                                                hwState = HardwareAndThermalController.probeHardwareState()
                                            }
                                        },
                                        enabled = env.isRooted,
                                        modifier = Modifier.weight(1f)
                                    ) { Text(if (hwState.inputSuspended) "Resume Charge" else "Bypass Charge") }
                                }
                            }

                            HorizontalDivider()

                            // ZRAM & TCP
                            Text("ZRAM Compression: ${hwState.zramAlgorithm}", style = TelemetryTypography.metricSmall, color = ElectricCyan)
                            if (hwState.availableZramAlgorithms.isNotEmpty()) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    hwState.availableZramAlgorithms.forEach { alg ->
                                        FilterChip(
                                            selected = hwState.zramAlgorithm == alg,
                                            enabled = env.isRooted,
                                            onClick = {
                                                scope.launch {
                                                    val (_, msg) = HardwareAndThermalController.setZramCompression(alg)
                                                    onShowMessage(msg)
                                                    hwState = HardwareAndThermalController.probeHardwareState()
                                                }
                                            },
                                            label = { Text(alg, style = TelemetryTypography.metricSmall) }
                                        )
                                    }
                                }
                            }

                            Text("TCP Congestion: ${hwState.tcpCongestion}", style = TelemetryTypography.metricSmall, color = ElectricCyan)
                            if (hwState.availableTcpAlgorithms.isNotEmpty()) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    hwState.availableTcpAlgorithms.forEach { alg ->
                                        FilterChip(
                                            selected = hwState.tcpCongestion == alg,
                                            enabled = env.isRooted,
                                            onClick = {
                                                scope.launch {
                                                    val (_, msg) = HardwareAndThermalController.setTcpCongestion(alg)
                                                    onShowMessage(msg)
                                                    hwState = HardwareAndThermalController.probeHardwareState()
                                                }
                                            },
                                            label = { Text(alg, style = TelemetryTypography.metricSmall) }
                                        )
                                    }
                                }
                            }

                            HorizontalDivider()

                            // Boot Persistence script
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Persist on Boot (service.d)", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        if (hwState.persistScriptInstalled) "Installed at amt_hardware_tune.sh"
                                        else "Not persisted across reboots",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                FilledTonalButton(
                                    enabled = env.isRooted,
                                    onClick = {
                                        scope.launch {
                                            if (hwState.persistScriptInstalled) {
                                                HardwareAndThermalController.removeBootPersistenceScript()
                                                onShowMessage("Removed boot persistence script")
                                            } else {
                                                val (_, msg) = HardwareAndThermalController.saveBootPersistenceScript(hwState)
                                                onShowMessage(msg)
                                            }
                                            hwState = HardwareAndThermalController.probeHardwareState()
                                        }
                                    }
                                ) {
                                    Text(if (hwState.persistScriptInstalled) "Remove" else "Save Script")
                                }
                            }
                        }
                    }

                    // Systemless resetprop editor & carrier presets
                    item(key = "resetprop_card") {
                        WorkbenchCard {
                            Text("Systemless resetprop & Carrier Tweaks", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                RootEnvironmentManager.carrierResetPropPresets.forEach { preset ->
                                    FilledTonalButton(
                                        enabled = env.isRooted,
                                        onClick = {
                                            scope.launch {
                                                val (_, msg) = RootEnvironmentManager.setResetProp(preset.key, preset.value)
                                                onShowMessage(msg)
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(preset.label, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = propKeyInput,
                                onValueChange = { propKeyInput = it },
                                label = { Text("Property Key (e.g. persist.dbg.volte_avail_ovr)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = propValInput,
                                onValueChange = { propValInput = it },
                                label = { Text("Property Value") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val v = RootEnvironmentManager.getResetProp(propKeyInput)
                                            propValInput = v
                                            onShowMessage(if (v.isBlank()) "Property empty or protected" else "$propKeyInput = $v")
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Read Prop") }
                                Button(
                                    enabled = env.isRooted && propKeyInput.isNotBlank(),
                                    onClick = {
                                        scope.launch {
                                            val (_, msg) = RootEnvironmentManager.setResetProp(propKeyInput, propValInput)
                                            onShowMessage(msg)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Write resetprop") }
                            }
                        }
                    }
                }

                // =========================================================================
                // SUB-TAB 2: INTEGRITY, FIREWALL, LIVE SOCKETS & SYSTEMLESS CONTROL
                // =========================================================================
                2 -> {
                    item(key = "integrity_modules_card") {
                        WorkbenchCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Integrity & Attestation Suite", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            }
                            AnimatedFeatureInfoDrawer(
                                visible = showGuides,
                                description = "Detects TrickyStore, PlayIntegrityFix, Shamiko, and Zygisk Assistant. Edit /data/adb/tricky_store/target.txt with `?` (leaf hack) or `!` (cert generation) suffixes and import keybox.xml locally via SAF."
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusPill("TrickyStore", if (integrityState.trickyStoreInstalled) BadgeVerified else MaterialTheme.colorScheme.onSurfaceVariant)
                                StatusPill("PlayIntegrityFix", if (integrityState.playIntegrityFixInstalled) BadgeVerified else MaterialTheme.colorScheme.onSurfaceVariant)
                                StatusPill("Shamiko", if (integrityState.shamikoInstalled) BadgeVerified else MaterialTheme.colorScheme.onSurfaceVariant)
                                StatusPill("Zygisk Assistant", if (integrityState.zygiskAssistantInstalled) BadgeVerified else MaterialTheme.colorScheme.onSurfaceVariant)
                                StatusPill(
                                    if (integrityState.hasKeyboxXml) "keybox.xml Present" else "No keybox.xml",
                                    if (integrityState.hasKeyboxXml) ElectricCyan else BadgeHardened
                                )
                            }

                            OutlinedTextField(
                                value = targetTxtDraft,
                                onValueChange = { targetTxtDraft = it },
                                label = { Text("TrickyStore target.txt (one package per line, ? / ! suffix)") },
                                minLines = 3,
                                maxLines = 6,
                                enabled = env.isRooted,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    enabled = env.isRooted,
                                    onClick = {
                                        scope.launch {
                                            val lines = targetTxtDraft.lines().filter { it.isNotBlank() }
                                            val (_, msg) = PrivacyAndIntegrityManager.saveTrickyTargetTxt(lines)
                                            onShowMessage(msg)
                                            integrityState = PrivacyAndIntegrityManager.probeIntegrityState()
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Save target.txt") }
                                FilledTonalButton(
                                    enabled = env.isRooted,
                                    onClick = { keyboxXmlPicker.launch(arrayOf("text/xml", "application/xml", "*/*")) },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Import keybox.xml") }
                            }
                        }
                    }

                    item(key = "firewall_hosts_whiteout_card") {
                        WorkbenchCard {
                            Text("Per-UID Firewall, Systemless Hosts & Whiteout", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

                            // Systemless /etc/hosts toggle
                            PolicySwitchRow(
                                title = "Systemless /etc/hosts Ad & Telemetry Block",
                                subtitle = "Magic Mount hosts overlay (reboot required to activate)",
                                checked = integrityState.systemlessHostsActive,
                                enabled = env.isRooted,
                                onCheckedChange = { enable ->
                                    scope.launch {
                                        val (_, msg) = PrivacyAndIntegrityManager.setSystemlessHostsEnabled(enable)
                                        onShowMessage(msg)
                                        integrityState = PrivacyAndIntegrityManager.probeIntegrityState()
                                    }
                                }
                            )

                            HorizontalDivider()

                            // Per-UID iptables firewall
                            Text("Per-UID iptables Firewall", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            OutlinedTextField(
                                value = firewallUidInput,
                                onValueChange = { firewallUidInput = it.filter { ch -> ch.isDigit() } },
                                label = { Text("App UID (>= 10000)") },
                                singleLine = true,
                                enabled = env.isRooted,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = firewallBlockWifi,
                                    onClick = { firewallBlockWifi = !firewallBlockWifi },
                                    label = { Text("Block Wi-Fi") }
                                )
                                FilterChip(
                                    selected = firewallBlockCell,
                                    onClick = { firewallBlockCell = !firewallBlockCell },
                                    label = { Text("Block Cellular") }
                                )
                                Button(
                                    enabled = env.isRooted && (firewallUidInput.toIntOrNull() ?: 0) >= 10000,
                                    onClick = {
                                        val uid = firewallUidInput.toIntOrNull() ?: return@Button
                                        scope.launch {
                                            val (_, msg) = PrivacyAndIntegrityManager.setUidFirewallRule(
                                                uid = uid,
                                                blockWifi = firewallBlockWifi,
                                                blockCellular = firewallBlockCell
                                            )
                                            onShowMessage(msg)
                                        }
                                    }
                                ) { Text("Apply") }
                            }

                            HorizontalDivider()

                            // Magic Mount Whiteout Debloat
                            Text(
                                "Magic Mount Whiteout Debloat (${integrityState.whiteoutCount} active)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            OutlinedTextField(
                                value = whiteoutPathInput,
                                onValueChange = { whiteoutPathInput = it },
                                label = { Text("System App Path (e.g. /system/priv-app/BloatApp)") },
                                singleLine = true,
                                enabled = env.isRooted,
                                modifier = Modifier.fillMaxWidth()
                            )
                            FilledTonalButton(
                                enabled = env.isRooted && whiteoutPathInput.isNotBlank(),
                                onClick = {
                                    scope.launch {
                                        val (_, msg) = PrivacyAndIntegrityManager.whiteoutSystemAppPath(whiteoutPathInput)
                                        onShowMessage(msg)
                                        integrityState = PrivacyAndIntegrityManager.probeIntegrityState()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Create OverlayFS Whiteout Mask") }
                        }
                    }

                    // Live /proc/net/tcp Socket Inspector
                    item(key = "live_sockets_card") {
                        WorkbenchCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Live /proc/net/tcp Sockets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            liveSockets = PrivacyAndIntegrityManager.readLiveTcpSockets(25)
                                        }
                                    }
                                ) { Text("Refresh") }
                            }
                            if (liveSockets.isEmpty()) {
                                SemanticPostureBadge("Kernel Protected")
                                Text(
                                    "No readable IPv4 sockets (procfs may restrict /proc/net/tcp without root).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    liveSockets.take(12).forEach { sock ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        "${sock.localEndpoint} -> ${sock.remoteEndpoint}",
                                                        style = TelemetryTypography.metricSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        "UID ${sock.uid}",
                                                        style = TelemetryTypography.metricSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Text(
                                                    sock.stateLabel,
                                                    style = TelemetryTypography.metricSmall,
                                                    color = if (sock.stateLabel == "ESTABLISHED") BadgeVerified else ElectricCyan
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // =========================================================================
                // SUB-TAB 3: SUPERUSER POLICY, 6-WAY POWER MATRIX & RESCUE OVERLAY
                // =========================================================================
                else -> {
                    item(key = "superuser_policy_card") {
                        WorkbenchCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Superuser & Daemon Policy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            }
                            val policyEnabled = env.isRooted && env.supportsMagiskPolicy && !isBusy

                            PolicySwitchRow(
                                title = "Zygisk (${env.zygiskEngine})",
                                subtitle = "Run modules inside the Zygote process (reboot required)",
                                checked = env.zygiskEnabled,
                                enabled = policyEnabled,
                                onCheckedChange = { enable ->
                                    scope.launch {
                                        val ok = RootEnvironmentManager.setZygiskEnabled(enable)
                                        onShowMessage(if (ok) "Zygisk ${if (enable) "enabled" else "disabled"} (reboot required)" else "Failed updating Zygisk")
                                        refreshAll()
                                    }
                                }
                            )
                            HorizontalDivider()
                            PolicySwitchRow(
                                title = "Enforce DenyList",
                                subtitle = "Revert root mounts for apps on the DenyList",
                                checked = env.denyListEnforced,
                                enabled = policyEnabled,
                                onCheckedChange = { enable ->
                                    scope.launch {
                                        val ok = RootEnvironmentManager.setDenyListEnforced(enable)
                                        onShowMessage(if (ok) "DenyList ${if (enable) "enforced" else "disabled"}" else "Failed updating DenyList")
                                        refreshAll()
                                    }
                                }
                            )
                            HorizontalDivider()
                            PolicySwitchRow(
                                title = "Global Mount Namespace",
                                subtitle = "Share root mount changes across processes (mnt_ns=0)",
                                checked = env.globalMountNamespace,
                                enabled = policyEnabled,
                                onCheckedChange = { enable ->
                                    scope.launch {
                                        val ok = RootEnvironmentManager.setGlobalMountNamespace(enable)
                                        onShowMessage(if (ok) "Mount namespace set to ${if (enable) "Global" else "Inherited"}" else "Failed updating mount namespace")
                                        refreshAll()
                                    }
                                }
                            )
                            HorizontalDivider()
                            FilledTonalButton(
                                onClick = { showDebloaterSheet = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("System App Debloater & Freezer")
                            }
                        }
                    }

                    item(key = "power_matrix_card") {
                        WorkbenchCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("6-Way Power & Reboot Matrix", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            }
                            val actions = PowerAction.entries
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                actions.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        pair.forEach { action ->
                                            FilledTonalButton(
                                                onClick = { pendingPowerAction = action },
                                                enabled = env.isRooted && !isBusy,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(action.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                            }

                            HorizontalDivider()

                            // Broken-Button Rescue / Live Telemetry Floating Overlay
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Floating Rescue & FPS HUD", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "Optional draggable screen overlay for broken hardware buttons & live FPS/W.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = overlayRunning,
                                    onCheckedChange = { want ->
                                        if (want && !Settings.canDrawOverlays(context)) {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(
                                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                        Uri.parse("package:${context.packageName}")
                                                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                )
                                            }
                                            onShowMessage("Grant 'Display over other apps' permission to enable HUD")
                                        } else {
                                            val intent = Intent(context, FloatingOverlayService::class.java)
                                            if (want) context.startService(intent) else context.stopService(intent)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    // 3-Tier CRITICAL Confirmation Dialog for Raw Partition Flashing
    if (showFlashConfirmDialog && pendingFlashUri != null) {
        CriticalActionDialog(
            risk = SystemRiskGuard.assessPartitionFlash(targetBlockDisplay),
            confirmLabel = "Flash $targetBlockDisplay Now",
            onConfirm = {
                val uri = pendingFlashUri
                showFlashConfirmDialog = false
                pendingFlashUri = null
                if (uri != null) {
                    consoleExpanded = true
                    operationFinishedSuccess = false
                    isBusy = true
                    consoleLogs.clear()
                    appendLog("> Initiating raw partition write -> $targetBlockDisplay")
                    scope.launch {
                        val res = MagiskFlasherEngine.flashPartitionImage(
                            context = context,
                            imageUri = uri,
                            partitionBaseName = selectedPartition,
                            slotSuffix = effectiveSlot
                        ) { appendLog(it) }
                        isBusy = false
                        operationFinishedSuccess = res.success
                        onShowMessage(res.summary)
                    }
                }
            },
            onDismiss = {
                showFlashConfirmDialog = false
                pendingFlashUri = null
            }
        )
    }

    // Confirmation Dialog for 6-Way Power Actions
    val powerToConfirm = pendingPowerAction
    if (powerToConfirm != null) {
        AlertDialog(
            onDismissRequest = { pendingPowerAction = null },
            icon = { Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Execute ${powerToConfirm.label}?") },
            text = { Text("${powerToConfirm.description}\n\nCommand: ${powerToConfirm.shellCommand}") },
            confirmButton = {
                Button(
                    onClick = {
                        pendingPowerAction = null
                        scope.launch {
                            val ok = RootEnvironmentManager.executePowerAction(powerToConfirm)
                            if (!ok) onShowMessage("Power action failed or root denied.")
                        }
                    }
                ) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { pendingPowerAction = null }) { Text("Cancel") }
            }
        )
    }

    // Integrated System App Debloater & Freezer Bottom Sheet
    if (showDebloaterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDebloaterSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(600.dp)
            ) {
                Text(
                    "System App Debloater & Freezer",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                SystemDebloaterTab(
                    isRooted = env.isRooted,
                    onShowMessage = onShowMessage
                )
            }
        }
    }
}

@Composable
private fun WorkbenchCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun ModuleEntryRow(
    module: InstalledRootModule,
    enabledControls: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = module.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${module.version} • ${module.author}",
                        style = TelemetryTypography.metricSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(
                        checked = !module.isDisabled,
                        onCheckedChange = onToggleEnabled,
                        enabled = enabledControls && !module.isPendingRemoval
                    )
                    IconButton(onClick = onToggleRemove, enabled = enabledControls) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Toggle remove on reboot",
                            tint = if (module.isPendingRemoval) BadgeCritical else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (module.description.isNotBlank()) {
                Text(
                    text = module.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (module.isPendingRemoval) {
                StatusPill("Pending removal on reboot", BadgeCritical)
            } else if (module.isPendingUpdate) {
                StatusPill("Update staged — reboot required", ElectricCyan)
            }
        }
    }
}

@Composable
private fun PolicySwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}
