package com.droidjunkie.multitool.ui.tools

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidjunkie.multitool.core.AmtProfilePack
import com.droidjunkie.multitool.core.DeviceHardwareProfile
import com.droidjunkie.multitool.core.ProfilePackAndEncyclopedia
import com.droidjunkie.multitool.debloat.OemDebloatManager
import com.droidjunkie.multitool.shell.PrivilegedShellBridge
import com.droidjunkie.multitool.shell.UnifiedShellRouter
import com.droidjunkie.multitool.tools.UsbAndroidInterfaceMode
import com.droidjunkie.multitool.tools.UsbOtgHostRescueEngine
import com.droidjunkie.multitool.tools.UsbRescueTarget
import com.droidjunkie.multitool.ui.components.OledConsoleBox
import com.droidjunkie.multitool.ui.components.RiskLevelBadge
import com.droidjunkie.multitool.ui.components.StatusPill
import com.droidjunkie.multitool.ui.screens.HeroWorkbenchCard
import com.droidjunkie.multitool.ui.theme.BadgeHardened
import com.droidjunkie.multitool.ui.theme.BadgeVerified
import com.droidjunkie.multitool.ui.theme.ElectricCyan
import com.droidjunkie.multitool.ui.theme.TelemetryTypography
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UsbOtgRescueScreen(onShowMessage: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var targets by remember { mutableStateOf<List<UsbRescueTarget>>(emptyList()) }
    var selectedDeviceName by remember { mutableStateOf<String?>(null) }
    var adbCmdInput by rememberSaveable { mutableStateOf("pm uninstall -k --user 0 com.google.android.youtube") }
    val logs = remember { mutableStateListOf<String>() }

    fun scanBus() {
        targets = UsbOtgHostRescueEngine.scanConnectedTargets(context)
        if (selectedDeviceName == null) {
            selectedDeviceName = targets.firstOrNull()?.deviceName
        }
    }

    LaunchedEffect(Unit) { scanBus() }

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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Usb, contentDescription = null, tint = ElectricCyan)
                        Column {
                            Text("USB-C Phone-to-Phone Rescue", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Host-mode ADB & Fastboot over USB-C OTG without a PC", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = { scanBus() }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Scan USB Bus")
                    }
                }

                if (targets.isEmpty()) {
                    StatusPill("No USB-C Target Connected", BadgeHardened)
                    Text(
                        "Connect a secondary Android phone via USB-C to USB-C cable (with USB Debugging or Fastboot Bootloader open) and tap Refresh.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    targets.forEach { target ->
                        val active = target.deviceName == selectedDeviceName
                        Surface(
                            onClick = { selectedDeviceName = target.deviceName },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                width = if (active) 1.5.dp else 0.75.dp,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(target.productLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${target.mode.label} • VID ${target.vendorIdHex} PID ${target.productIdHex}",
                                        style = TelemetryTypography.metricSmall,
                                        color = ElectricCyan
                                    )
                                }
                                if (!target.hasPermission) {
                                    FilledTonalButton(
                                        onClick = {
                                            UsbOtgHostRescueEngine.requestUsbPermission(context, target.deviceName)
                                            onShowMessage("Requested Android USB Host permission")
                                        }
                                    ) { Text("Grant USB") }
                                } else {
                                    StatusPill("Authorized", BadgeVerified)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Fastboot Bulk Commands
        item {
            HeroWorkbenchCard {
                Text("Fastboot Bootloader Commands", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                val activeDev = selectedDeviceName
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "getvar all" to "getvar:all",
                        "Current Slot" to "getvar:current-slot",
                        "Reboot System" to "reboot",
                        "Reboot Bootloader" to "reboot-bootloader"
                    ).forEach { (label, cmd) ->
                        FilledTonalButton(
                            enabled = activeDev != null,
                            onClick = {
                                val dev = activeDev ?: return@FilledTonalButton
                                scope.launch {
                                    val (ok, out) = UsbOtgHostRescueEngine.sendFastbootCommand(context, dev, cmd)
                                    logs.addAll(out)
                                    onShowMessage(if (ok) "Fastboot '$label' succeeded" else "See rescue console")
                                }
                            }
                        ) { Text(label, style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
        }

        // ADB Bulk Commands over USB-C
        item {
            HeroWorkbenchCard {
                Text("Secondary Phone ADB Shell (USB-C)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = adbCmdInput,
                    onValueChange = { adbCmdInput = it },
                    label = { Text("ADB Shell Command for Target Phone") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = selectedDeviceName != null && adbCmdInput.isNotBlank(),
                    onClick = {
                        val dev = selectedDeviceName ?: return@Button
                        scope.launch {
                            val (ok, out) = UsbOtgHostRescueEngine.sendAdbShellOverUsb(context, dev, adbCmdInput)
                            logs.addAll(out)
                            onShowMessage(if (ok) "Sent USB ADB command" else "See rescue console")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Run on Connected Phone") }

                OledConsoleBox(
                    logs = logs,
                    title = "USB-C OTG RESCUE CONSOLE",
                    emptyPlaceholder = "> Ready. Connect a secondary phone via USB-C OTG to stream ADB/Fastboot replies."
                )
            }
        }
    }
}

@Composable
fun ProfilesAndEncyclopediaScreen(
    hardwareProfile: DeviceHardwareProfile,
    engineerMode: Boolean,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var packNameInput by rememberSaveable { mutableStateOf("${hardwareProfile.deviceSkin.displayName} Custom Pack") }
    var importedPack by remember { mutableStateOf<AmtProfilePack?>(null) }
    var encyclopediaQuery by rememberSaveable { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val curAnim = PrivilegedShellBridge.readAnimationScales(context).animatorScale
        val removed = OemDebloatManager.listRemovedVault(context)
        val pack = AmtProfilePack(
            name = packNameInput.ifBlank { "AMT Profile" },
            targetSkin = hardwareProfile.deviceSkin.name,
            animationScale = curAnim,
            debloatPackages = removed
        )
        val ok = ProfilePackAndEncyclopedia.exportPackToUri(context, uri, pack)
        onShowMessage(if (ok) "Exported .amtprofile pack" else "Failed exporting .amtprofile")
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val parsed = ProfilePackAndEncyclopedia.importPackFromUri(context, uri)
        if (parsed != null) {
            importedPack = parsed
        } else {
            onShowMessage("Invalid or unreadable .amtprofile JSON file")
        }
    }

    val entries = remember(encyclopediaQuery) {
        ProfilePackAndEncyclopedia.searchEncyclopedia(encyclopediaQuery)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Shareable .amtprofile JSON Packs
        item {
            HeroWorkbenchCard {
                Text("Shareable .amtprofile JSON Packs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Export or import versioned setup packs (animation scales, DPI, debloat lists, and charge limits) with full Dry-Run Preview before executing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = packNameInput,
                    onValueChange = { packNameInput = it },
                    label = { Text("Export Pack Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { exportLauncher.launch("android_multitool_pack.amtprofile") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export .amtprofile")
                    }
                    FilledTonalButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import Pack")
                    }
                }
            }
        }

        // Offline Tweak Encyclopedia Search Header
        item {
            HeroWorkbenchCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = ElectricCyan)
                    Text("Offline Tweak Encyclopedia", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(
                    value = encyclopediaQuery,
                    onValueChange = { encyclopediaQuery = it },
                    label = { Text("Search sysfs nodes, AppOps, governors...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        items(entries, key = { it.term }) { entry ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(entry.term, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        RiskLevelBadge(entry.riskLevel)
                    }
                    Text(entry.plainEnglish, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (engineerMode) {
                        Text(entry.pathOrKey, style = TelemetryTypography.metricSmall, color = ElectricCyan)
                    } else {
                        Text(entry.category, style = TelemetryTypography.metricSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }

    // Dry-Run Preview Modal for Imported .amtprofile Pack
    val packToPreview = importedPack
    if (packToPreview != null) {
        val dryCommands = remember(packToPreview) { ProfilePackAndEncyclopedia.buildDryRunCommands(packToPreview) }
        AlertDialog(
            onDismissRequest = { importedPack = null },
            title = { Text("Dry-Run Preview: ${packToPreview.name}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Schema v${packToPreview.schemaVersion} • Author: ${packToPreview.author} • Target: ${packToPreview.targetSkin}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OledConsoleBox(
                        logs = dryCommands.map { "> $it" },
                        title = "EXACT COMMANDS (${dryCommands.size})",
                        minHeight = 110.dp,
                        maxHeight = 200.dp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cmds = dryCommands
                        importedPack = null
                        scope.launch {
                            var ok = 0
                            for (c in cmds) {
                                if (UnifiedShellRouter.execute(context, c).success) ok++
                            }
                            onShowMessage("Applied $ok/${cmds.size} commands from '${packToPreview.name}'")
                        }
                    }
                ) { Text("Apply Pack") }
            },
            dismissButton = {
                TextButton(onClick = { importedPack = null }) { Text("Cancel") }
            }
        )
    }
}
