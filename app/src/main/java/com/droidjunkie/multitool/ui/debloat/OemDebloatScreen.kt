package com.droidjunkie.multitool.ui.debloat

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.droidjunkie.multitool.adb.LocalAdbClient
import com.droidjunkie.multitool.adb.PairingNotificationService
import com.droidjunkie.multitool.core.DeviceHardwareProfile
import com.droidjunkie.multitool.core.DeviceSkin
import com.droidjunkie.multitool.core.RiskLevel
import com.droidjunkie.multitool.core.SystemActionRisk
import com.droidjunkie.multitool.core.SystemRiskGuard
import com.droidjunkie.multitool.debloat.DebloatPackageSpec
import com.droidjunkie.multitool.debloat.ExportedSystemActivity
import com.droidjunkie.multitool.debloat.OemDebloatManager
import com.droidjunkie.multitool.debloat.OemDebloatProfile
import com.droidjunkie.multitool.diagnostics.DeepDiagnosticsEngine
import com.droidjunkie.multitool.shell.PrivilegedShellBridge
import com.droidjunkie.multitool.shell.UnifiedShellRouter
import com.droidjunkie.multitool.ui.components.AnimatedFeatureInfoDrawer
import com.droidjunkie.multitool.ui.components.CriticalActionDialog
import com.droidjunkie.multitool.ui.components.DisplayOverrideCountdownDialog
import com.droidjunkie.multitool.ui.components.OledConsoleBox
import com.droidjunkie.multitool.ui.components.RiskLevelBadge
import com.droidjunkie.multitool.ui.components.SemanticPostureBadge
import com.droidjunkie.multitool.ui.components.StatusPill
import com.droidjunkie.multitool.ui.components.SystemWarningBanner
import com.droidjunkie.multitool.ui.screens.HeroWorkbenchCard
import com.droidjunkie.multitool.ui.screens.LocalShowFeatureGuides
import com.droidjunkie.multitool.ui.screens.WorkbenchSubTabs
import com.droidjunkie.multitool.ui.screens.copyToClipboard
import com.droidjunkie.multitool.ui.theme.BadgeHardened
import com.droidjunkie.multitool.ui.theme.BadgeVerified
import com.droidjunkie.multitool.ui.theme.ElectricCyan
import com.droidjunkie.multitool.ui.theme.TelemetryTypography
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OemDebloatAndPowerSuiteTab(
    hardwareProfile: DeviceHardwareProfile,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val showGuides = LocalShowFeatureGuides.current

    val routerStatus by UnifiedShellRouter.status.collectAsStateWithLifecycle()
    val adbState by LocalAdbClient.state.collectAsStateWithLifecycle()

    var sectionTab by rememberSaveable { mutableIntStateOf(0) }
    var removedVault by remember { mutableStateOf(OemDebloatManager.listRemovedVault(context)) }
    var latestSnapshot by remember { mutableStateOf(OemDebloatManager.loadLatestSnapshot(context)) }

    // Pre-flight profile diff modal state
    var activeProfileForModal by remember { mutableStateOf<OemDebloatProfile?>(null) }
    var installedInProfile by remember { mutableStateOf<List<DebloatPackageSpec>>(emptyList()) }
    val selectedPkgsMap = remember { mutableStateMapOf<String, Boolean>() }

    // Single package action & 3-tier risk modal
    var singlePkgInput by rememberSaveable { mutableStateOf("com.google.android.youtube") }
    var pendingRiskConfirm by remember { mutableStateOf<Pair<SystemActionRisk, () -> Unit>?>(null) }

    // Display override 15s auto-revert dialog state
    var pendingDisplayCountdown by remember { mutableStateOf<String?>(null) }
    var wmWidth by rememberSaveable { mutableStateOf("1080") }
    var wmHeight by rememberSaveable { mutableStateOf("2400") }
    var wmDensity by rememberSaveable { mutableStateOf("420") }

    // Local ADB pairing code fallback state & notification permission launcher
    var pairCodeInput by rememberSaveable { mutableStateOf("") }
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            PairingNotificationService.start(context)
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            onShowMessage("Pairing Helper active — open Wireless Debugging > Pair with code")
        } else {
            onShowMessage("Notification permission required for inline pairing code entry")
        }
    }

    // AppOps & Standby bucket inputs
    var appOpPkg by rememberSaveable { mutableStateOf("") }
    var selectedAppOp by rememberSaveable { mutableStateOf("RUN_ANY_IN_BACKGROUND") }
    var selectedBucket by rememberSaveable { mutableStateOf("rare") }

    // Hidden activity scanner state
    var activitySearch by rememberSaveable { mutableStateOf("") }
    var exportedActivities by remember { mutableStateOf<List<ExportedSystemActivity>>(emptyList()) }
    var blacklistIcons by remember { mutableStateOf(setOf<String>()) }

    val consoleLogs = remember { mutableStateListOf<String>() }

    fun logExec(cmd: String, out: String) {
        if (cmd.isNotBlank()) consoleLogs.add("> $cmd")
        out.lines().filter { it.isNotBlank() }.forEach { consoleLogs.add(it) }
    }

    fun refreshVault() {
        removedVault = OemDebloatManager.listRemovedVault(context)
        latestSnapshot = OemDebloatManager.loadLatestSnapshot(context)
    }

    LaunchedEffect(Unit) {
        LocalAdbClient.ensureRsaKeyPair(context)
        UnifiedShellRouter.probe(context)
    }

    LaunchedEffect(sectionTab, activitySearch) {
        if (sectionTab == 2) {
            exportedActivities = OemDebloatManager.scanExportedSystemActivities(context, activitySearch)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        WorkbenchSubTabs(
            tabs = listOf("OEM Debloat & Vault", "Power Tweaks & DPI", "Activity Launcher", "Shell & Local ADB"),
            selectedIndex = sectionTab,
            onSelect = { sectionTab = it }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Unified Shell Router posture header
            item(key = "router_posture_header") {
                HeroWorkbenchCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.DeveloperMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Unified Shell & Debloat Suite", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "${hardwareProfile.deviceSkin.displayName} • ${hardwareProfile.socFamily.displayName}",
                                    style = TelemetryTypography.metricSmall,
                                    color = ElectricCyan
                                )
                            }
                        }
                        IconButton(onClick = { scope.launch { UnifiedShellRouter.probe(context) } }) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Re-probe shell router")
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SemanticPostureBadge(routerStatus.activeBackend.badgeLabel)
                        StatusPill(
                            text = if (routerStatus.hasWriteSecureSettings) "WRITE_SECURE_SETTINGS ✓" else "Settings Grant Pending",
                            color = if (routerStatus.hasWriteSecureSettings) BadgeVerified else BadgeHardened
                        )
                    }
                    AnimatedFeatureInfoDrawer(
                        visible = showGuides,
                        description = "Routes every command through the fastest active engine (Root -> Built-In Wireless ADB UID 2000) and auto-grants WRITE_SECURE_SETTINGS so animation, refresh rate, and status bar tweaks survive reboots."
                    )
                }
            }

            when (sectionTab) {
                // =========================================================================
                // TAB 0: HARDWARE & SKIN-GATED OEM DEBLOAT PROFILES + REMOVED APPS VAULT
                // =========================================================================
                0 -> {
                    item(key = "oem_profiles_card") {
                        val matchingProfiles = remember(hardwareProfile.deviceSkin) {
                            OemDebloatManager.profilesForSkin(hardwareProfile.deviceSkin)
                        }

                        HeroWorkbenchCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.CleaningServices, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text("OEM Debloat Profiles", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                StatusPill(hardwareProfile.deviceSkin.displayName, ElectricCyan)
                            }

                            if (hardwareProfile.deviceSkin == DeviceSkin.GRAPHENE_OS || matchingProfiles.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = BadgeVerified.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, BadgeVerified.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Filled.Shield, contentDescription = null, tint = BadgeVerified)
                                        Column {
                                            Text("GrapheneOS Clean Base", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = BadgeVerified)
                                            Text(
                                                "No vendor OEM bloatware profiles needed. Use individual package controls or AppOps restrictions below.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            } else {
                                matchingProfiles.forEach { profile ->
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(profile.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                                RiskLevelBadge(profile.riskLevel)
                                            }
                                            Text(profile.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            FilledTonalButton(
                                                onClick = {
                                                    val installed = OemDebloatManager.filterInstalledPackages(context, profile)
                                                    installedInProfile = installed
                                                    selectedPkgsMap.clear()
                                                    installed.forEach { selectedPkgsMap[it.packageName] = true }
                                                    activeProfileForModal = profile
                                                },
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text("Review Installed Packages (${profile.packages.size} rules)")
                                            }
                                        }
                                    }
                                }
                            }

                            if (latestSnapshot != null) {
                                HorizontalDivider()
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val (_, msg) = OemDebloatManager.revertLastSnapshot(context)
                                            refreshVault()
                                            onShowMessage(msg)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Revert Last Profile (${latestSnapshot?.profileTitle})")
                                }
                            }
                        }
                    }

                    // Individual Package Control (3-Tier Risk Guarded)
                    item(key = "single_pkg_control") {
                        val assessed = remember(singlePkgInput) { SystemRiskGuard.assessPackageAction(singlePkgInput) }
                        HeroWorkbenchCard {
                            Text("Single-App Disable / Uninstall", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = singlePkgInput,
                                onValueChange = { singlePkgInput = it },
                                label = { Text("Package Name (e.g. com.google.android.youtube)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            SystemWarningBanner(risk = assessed)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    enabled = singlePkgInput.isNotBlank(),
                                    onClick = {
                                        val action = {
                                            scope.launch {
                                                val res = OemDebloatManager.disableSingle(context, singlePkgInput)
                                                logExec(res.command, res.output)
                                                refreshVault()
                                                onShowMessage(if (res.success) "Disabled $singlePkgInput" else "See console")
                                            }
                                            Unit
                                        }
                                        if (assessed.level == RiskLevel.SAFE) action()
                                        else pendingRiskConfirm = assessed to action
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Disable") }

                                Button(
                                    enabled = singlePkgInput.isNotBlank(),
                                    onClick = {
                                        val action = {
                                            scope.launch {
                                                val res = OemDebloatManager.uninstallSingle(context, singlePkgInput)
                                                logExec(res.command, res.output)
                                                refreshVault()
                                                onShowMessage(if (res.success) "Uninstalled $singlePkgInput (user 0)" else "See console")
                                            }
                                            Unit
                                        }
                                        if (assessed.level == RiskLevel.SAFE) action()
                                        else pendingRiskConfirm = assessed to action
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Uninstall (User 0)") }
                            }
                        }
                    }

                    // Removed Apps Vault
                    item(key = "removed_apps_vault") {
                        HeroWorkbenchCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.Restore, contentDescription = null, tint = ElectricCyan)
                                    Text("Removed Apps Vault (${removedVault.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (removedVault.isEmpty()) {
                                Text(
                                    "Packages removed or disabled via ColdShell appear here for one-tap restoration via `cmd package install-existing`.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                removedVault.forEach { pkg ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(pkg, style = TelemetryTypography.metricSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                        TextButton(
                                            onClick = {
                                                scope.launch {
                                                    val res = OemDebloatManager.restoreSingle(context, pkg)
                                                    logExec(res.command, res.output)
                                                    refreshVault()
                                                    onShowMessage(if (res.success) "Restored $pkg" else "Restore requires active shell")
                                                }
                                            }
                                        ) { Text("Restore") }
                                    }
                                }
                            }
                        }
                    }
                }

                // =========================================================================
                // TAB 1: SINGLE-TAP POWER TWEAKS, REFRESH LOCK, STATUS BAR, APPOPS & 15S DPI
                // =========================================================================
                1 -> {
                    item(key = "anim_refresh_tweaks") {
                        HeroWorkbenchCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Animation Scales & Refresh Rate Lock", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(0.0f to "0.0x Instant", 0.5f to "0.5x Snappy", 0.75f to "0.75x Tactile", 1.0f to "1.0x Stock").forEach { (scale, label) ->
                                    FilledTonalButton(
                                        onClick = {
                                            val s = String.format(Locale.US, "%.2f", scale)
                                            scope.launch {
                                                val res = UnifiedShellRouter.execute(
                                                    context,
                                                    "settings put global window_animation_scale $s && settings put global transition_animation_scale $s && settings put global animator_duration_scale $s"
                                                )
                                                logExec(res.command, res.output)
                                                onShowMessage(if (res.success) "Set animations to ${s}x" else "Copied/logged ADB command")
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) { Text(label, style = MaterialTheme.typography.labelSmall) }
                                }
                            }
                            HorizontalDivider()
                            Text("System Refresh Rate Lock (min / peak Hz)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(60 to "60Hz Saver", 90 to "90Hz Smooth", 120 to "120Hz Peak").forEach { (hz, label) ->
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                val res = UnifiedShellRouter.execute(
                                                    context,
                                                    "settings put system min_refresh_rate $hz.0 && settings put system peak_refresh_rate $hz.0"
                                                )
                                                logExec(res.command, res.output)
                                                onShowMessage(if (res.success) "Locked refresh rate to ${hz}Hz" else "Requires active shell")
                                            }
                                        }
                                    ) { Text(label, style = MaterialTheme.typography.labelSmall) }
                                }
                            }
                        }
                    }

                    // Status Bar Icon Declutter (icon_blacklist)
                    item(key = "statusbar_declutter") {
                        HeroWorkbenchCard {
                            Text("Status Bar Icon Declutter (icon_blacklist)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("alarm_clock", "bluetooth", "nfc", "volume", "zen", "hotspot", "headset").forEach { key ->
                                    val hidden = key in blacklistIcons
                                    FilterChip(
                                        selected = hidden,
                                        onClick = {
                                            blacklistIcons = if (hidden) blacklistIcons - key else blacklistIcons + key
                                        },
                                        label = { Text(key, style = TelemetryTypography.metricSmall) }
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    val joined = blacklistIcons.joinToString(",")
                                    scope.launch {
                                        val res = UnifiedShellRouter.execute(context, "settings put secure icon_blacklist \"$joined\"")
                                        logExec(res.command, res.output)
                                        onShowMessage(if (res.success) "Updated status bar icons" else "Requires active shell")
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Apply Status Bar Filter") }
                        }
                    }

                    // Safe Display Size / DPI Override with mandatory 15-Second Auto-Revert Countdown
                    item(key = "safe_dpi_tuner") {
                        HeroWorkbenchCard {
                            Text("Safe Display Size & DPI Tuner (15s Auto-Revert)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            SystemWarningBanner(risk = SystemRiskGuard.assessDisplayOverride())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = wmWidth, onValueChange = { wmWidth = it.filter { c -> c.isDigit() } }, label = { Text("Width") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = wmHeight, onValueChange = { wmHeight = it.filter { c -> c.isDigit() } }, label = { Text("Height") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = wmDensity, onValueChange = { wmDensity = it.filter { c -> c.isDigit() } }, label = { Text("DPI") }, singleLine = true, modifier = Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        val d = wmDensity.toIntOrNull() ?: 420
                                        if (d !in 160..840) {
                                            onShowMessage("DPI must be 160–840")
                                            return@Button
                                        }
                                        scope.launch {
                                            val res = UnifiedShellRouter.execute(context, "wm density $d")
                                            logExec(res.command, res.output)
                                            if (res.success) {
                                                pendingDisplayCountdown = "Applied display density $d DPI."
                                            } else {
                                                onShowMessage("Requires active shell")
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Apply DPI") }
                                FilledTonalButton(
                                    onClick = {
                                        val w = wmWidth.toIntOrNull() ?: 1080
                                        val h = wmHeight.toIntOrNull() ?: 2400
                                        if (w !in 480..4320 || h !in 800..7680) {
                                            onShowMessage("Resolution out of safe bounds")
                                            return@FilledTonalButton
                                        }
                                        scope.launch {
                                            val res = UnifiedShellRouter.execute(context, "wm size ${w}x${h}")
                                            logExec(res.command, res.output)
                                            if (res.success) {
                                                pendingDisplayCountdown = "Applied display resolution ${w}x${h}."
                                            } else {
                                                onShowMessage("Requires active shell")
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Apply Size") }
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val res = UnifiedShellRouter.execute(context, "wm size reset && wm density reset")
                                            logExec(res.command, res.output)
                                            onShowMessage("Sent display reset")
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Reset") }
                            }
                        }
                    }

                    // AppOps & App Standby Buckets
                    item(key = "appops_standby_card") {
                        HeroWorkbenchCard {
                            Text("AppOps Restrictions & Standby Buckets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = appOpPkg,
                                onValueChange = { appOpPkg = it },
                                label = { Text("Target Package Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("RUN_ANY_IN_BACKGROUND", "WAKE_LOCK", "READ_CLIPBOARD").forEach { op ->
                                    FilterChip(selected = selectedAppOp == op, onClick = { selectedAppOp = op }, label = { Text(op, style = TelemetryTypography.metricSmall) })
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    enabled = appOpPkg.isNotBlank(),
                                    onClick = {
                                        scope.launch {
                                            val res = UnifiedShellRouter.execute(context, "cmd appops set ${appOpPkg.trim()} $selectedAppOp ignore")
                                            logExec(res.command, res.output)
                                            onShowMessage(if (res.success) "Revoked $selectedAppOp" else "See console")
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Revoke Op") }
                                OutlinedButton(
                                    enabled = appOpPkg.isNotBlank(),
                                    onClick = {
                                        scope.launch {
                                            val res = UnifiedShellRouter.execute(context, "cmd appops set ${appOpPkg.trim()} $selectedAppOp allow")
                                            logExec(res.command, res.output)
                                            onShowMessage(if (res.success) "Restored $selectedAppOp" else "See console")
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Allow Op") }
                            }
                            HorizontalDivider()
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("active", "working_set", "frequent", "rare", "restricted").forEach { b ->
                                    FilterChip(selected = selectedBucket == b, onClick = { selectedBucket = b }, label = { Text(b, style = TelemetryTypography.metricSmall) })
                                }
                            }
                            FilledTonalButton(
                                enabled = appOpPkg.isNotBlank(),
                                onClick = {
                                    scope.launch {
                                        val res = UnifiedShellRouter.execute(context, "am set-standby-bucket ${appOpPkg.trim()} $selectedBucket")
                                        logExec(res.command, res.output)
                                        onShowMessage(if (res.success) "Standby bucket -> $selectedBucket" else "See console")
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Apply Standby Bucket ($selectedBucket)") }
                        }
                    }
                }

                // =========================================================================
                // TAB 2: DEEP SETTINGS & HIDDEN ACTIVITY LAUNCHER
                // =========================================================================
                2 -> {
                    item(key = "curated_hidden_activities") {
                        HeroWorkbenchCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.AutoMirrored.Filled.Launch, contentDescription = null, tint = ElectricCyan)
                                Text("Deep Settings & Hidden Activity Launcher", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilledTonalButton(onClick = {
                                    if (!DeepDiagnosticsEngine.launchRadioInfoActivity(context)) {
                                        onShowMessage("Dial *#*#4636#*#* manually on this ROM.")
                                    }
                                }) { Text("Radio Info (*#*#4636#*#*)") }

                                FilledTonalButton(onClick = {
                                    scope.launch {
                                        val res = UnifiedShellRouter.execute(context, "am start -n com.android.settings/.Settings\$NotificationStationActivity")
                                        logExec(res.command, res.output)
                                        onShowMessage(if (res.success) "Launched Notification Log" else "Requires active shell")
                                    }
                                }) { Text("Notification Log") }

                                FilledTonalButton(onClick = {
                                    scope.launch {
                                        val res = UnifiedShellRouter.execute(context, "am start -n com.android.systemui/.DemoMode")
                                        logExec(res.command, res.output)
                                        onShowMessage(if (res.success) "Launched System UI Tuner" else "Requires active shell")
                                    }
                                }) { Text("System UI Tuner") }

                                FilledTonalButton(onClick = {
                                    scope.launch {
                                        val res = UnifiedShellRouter.execute(context, "am start -n com.android.settings/.Settings\$PowerUsageSummaryActivity")
                                        logExec(res.command, res.output)
                                        onShowMessage(if (res.success) "Launched Battery Stats" else "Requires active shell")
                                    }
                                }) { Text("Battery Cycle Stats") }
                            }
                            OutlinedTextField(
                                value = activitySearch,
                                onValueChange = { activitySearch = it },
                                label = { Text("Filter Exported System Activities (${exportedActivities.size})") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            exportedActivities.take(15).forEach { act ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(act.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${act.packageName}/${act.activityName}", style = TelemetryTypography.metricSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                val res = UnifiedShellRouter.execute(context, "am start -n ${act.packageName}/${act.activityName}")
                                                logExec(res.command, res.output)
                                                onShowMessage(if (res.success) "Launched ${act.label}" else "See console")
                                            }
                                        }
                                    ) { Text("Start") }
                                }
                            }
                        }
                    }
                }

                // =========================================================================
                // TAB 3: BUILT-IN WIRELESS ADB PAIRING
                // =========================================================================
                else -> {
                    item(key = "local_adb_card") {
                        HeroWorkbenchCard {
                            Text("Built-In Local Wireless ADB (127.0.0.1)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(adbState.statusMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Local RSA Identity: ${adbState.rsaKeyFingerprint}", style = TelemetryTypography.metricSmall, color = ElectricCyan)

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            val res = LocalAdbClient.reconnect(context)
                                            UnifiedShellRouter.probe(context)
                                            logExec("adb reconnect 127.0.0.1", res.output)
                                            onShowMessage(res.output)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Reconnect Local ADB") }
                                FilledTonalButton(
                                    onClick = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.POST_NOTIFICATIONS
                                            ) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            PairingNotificationService.start(context)
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                )
                                            }
                                            onShowMessage("Pairing Helper active — open Wireless Debugging > Pair with code")
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Pairing Helper")
                                }
                            }

                            HorizontalDivider()
                            val autoPairPort = PairingNotificationService.currentPairingPort ?: adbState.pairingPort
                            Text(
                                "Auto-Discovered Pairing Port: ${autoPairPort ?: "Waiting for Wireless Debugging pairing dialog..."}",
                                style = TelemetryTypography.metricSmall,
                                color = ElectricCyan
                            )
                            OutlinedTextField(
                                value = pairCodeInput,
                                onValueChange = { pairCodeInput = it.filter { c -> c.isDigit() }.take(6) },
                                label = { Text("6-Digit Code (Split-Screen Fallback)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            FilledTonalButton(
                                enabled = autoPairPort != null && pairCodeInput.length == 6,
                                onClick = {
                                    val p = autoPairPort ?: return@FilledTonalButton
                                    scope.launch {
                                        val res = LocalAdbClient.pairWithCode(context, p, pairCodeInput)
                                        logExec("adb pair 127.0.0.1:$p", res.output)
                                        UnifiedShellRouter.probe(context)
                                        onShowMessage(res.output)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Pair Local Wireless ADB (127.0.0.1)") }
                        }
                    }
                }
            }

            // Shared Live OLED Console
            item(key = "debloat_console_box") {
                OledConsoleBox(
                    logs = consoleLogs,
                    title = "UNIFIED SHELL ROUTER CONSOLE",
                    emptyPlaceholder = "> Ready. Commands route automatically via Root -> Built-In Wireless ADB (127.0.0.1)."
                )
                if (consoleLogs.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            copyToClipboard(context, "Shell Output", consoleLogs.joinToString("\n"))
                            onShowMessage("Copied console output")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Copy Shell Output") }
                }
            }
        }
    }

    // Pre-Flight Profile Diff Modal (shows ONLY installed packages)
    val modalProfile = activeProfileForModal
    if (modalProfile != null) {
        AlertDialog(
            onDismissRequest = { activeProfileForModal = null },
            title = { Text(modalProfile.title, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (modalProfile.riskLevel != RiskLevel.SAFE) {
                        SystemWarningBanner(
                            risk = SystemRiskGuard.assessPackageAction(
                                installedInProfile.firstOrNull()?.packageName ?: modalProfile.packages.first().packageName
                            )
                        )
                    }
                    if (installedInProfile.isEmpty()) {
                        Text("None of the packages in this profile are currently installed on this device.")
                    } else {
                        Text("Installed packages detected (${installedInProfile.size}):", style = MaterialTheme.typography.labelMedium)
                        installedInProfile.forEach { spec ->
                            val checked = selectedPkgsMap[spec.packageName] ?: false
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { selectedPkgsMap[spec.packageName] = it }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(spec.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    Text(spec.packageName, style = TelemetryTypography.metricSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (installedInProfile.isNotEmpty()) {
                    Button(
                        onClick = {
                            val chosen = selectedPkgsMap.filterValues { it }.keys.toList()
                            val title = modalProfile.title
                            activeProfileForModal = null
                            scope.launch {
                                val (_, msg) = OemDebloatManager.applyProfileSelection(context, title, chosen)
                                refreshVault()
                                onShowMessage(msg)
                            }
                        }
                    ) { Text("Apply & Save Snapshot") }
                }
            },
            dismissButton = {
                TextButton(onClick = { activeProfileForModal = null }) { Text("Close") }
            }
        )
    }

    // 3-Tier Risk Confirmation Modal for CAUTION / CRITICAL actions
    val pendingRisk = pendingRiskConfirm
    if (pendingRisk != null) {
        CriticalActionDialog(
            risk = pendingRisk.first,
            onConfirm = {
                val cb = pendingRisk.second
                pendingRiskConfirm = null
                cb()
            },
            onDismiss = { pendingRiskConfirm = null }
        )
    }

    // 15-Second Auto-Revert Display Override Countdown Dialog
    val displayDesc = pendingDisplayCountdown
    if (displayDesc != null) {
        DisplayOverrideCountdownDialog(
            description = displayDesc,
            countdownSeconds = 15,
            onKeep = {
                pendingDisplayCountdown = null
                onShowMessage("Display override confirmed.")
            },
            onRevert = {
                pendingDisplayCountdown = null
                scope.launch {
                    val res = UnifiedShellRouter.execute(context, "wm size reset && wm density reset")
                    logExec(res.command, res.output)
                    onShowMessage("Auto-reverted display size & density.")
                }
            }
        )
    }
}
