package com.droidjunkie.multitool.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HideImage
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.droidjunkie.multitool.adb.LocalAdbClient
import com.droidjunkie.multitool.adb.WirelessAdbPairingDialog
import com.droidjunkie.multitool.core.BundleExecutionReport
import com.droidjunkie.multitool.core.DeviceHardwareProfile
import com.droidjunkie.multitool.core.GoalBundle
import com.droidjunkie.multitool.core.GoalBundlesAndHealthEngine
import com.droidjunkie.multitool.core.HomeTelemetryPoller
import com.droidjunkie.multitool.core.ProfilePackAndEncyclopedia
import com.droidjunkie.multitool.core.SectionCollapseStore
import com.droidjunkie.multitool.core.ShowcaseMasker
import com.droidjunkie.multitool.core.StorageManager
import com.droidjunkie.multitool.core.VaultSemanticIndexer
import com.droidjunkie.multitool.data.AppPreferences
import com.droidjunkie.multitool.data.PreferencesManager
import com.droidjunkie.multitool.data.ToolDestination
import com.droidjunkie.multitool.shell.PrivilegedShellBridge
import com.droidjunkie.multitool.shell.ShellBackend
import com.droidjunkie.multitool.shell.UnifiedShellRouter
import com.droidjunkie.multitool.ui.components.OledConsoleBox
import com.droidjunkie.multitool.ui.theme.BadgeHardened
import com.droidjunkie.multitool.ui.theme.BadgeVerified
import com.droidjunkie.multitool.ui.theme.ElectricCyan
import com.droidjunkie.multitool.ui.theme.TelemetryTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val HairlineOled = Color(0xFF1E1E24)

@Composable
fun CommandBentoHome(
    preferencesManager: PreferencesManager,
    preferences: AppPreferences,
    hardwareProfile: DeviceHardwareProfile,
    onNavigate: (ToolDestination) -> Unit,
    onShowMessage: (String) -> Unit,
    onShowUndoableMessage: (String, () -> Unit) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val telemetry by HomeTelemetryPoller.state.collectAsStateWithLifecycle()
    val routerStatus by UnifiedShellRouter.status.collectAsStateWithLifecycle()
    val adbState by LocalAdbClient.state.collectAsStateWithLifecycle()
    val dismissedChargingSession by remember(context) {
        SectionCollapseStore.observeBatteryBarDismissedSession(context)
    }.collectAsStateWithLifecycle(initialValue = 0L)

    var searchQuery by remember { mutableStateOf("") }
    var quickConnectExpanded by rememberSaveable { mutableStateOf(false) }
    var showAdbPairingOverlay by remember { mutableStateOf(false) }
    var lastBundleReport by remember { mutableStateOf<BundleExecutionReport?>(null) }
    var lastAppliedBundle by remember { mutableStateOf<GoalBundle?>(null) }
    var dryRunBundle by remember { mutableStateOf<GoalBundle?>(null) }
    var showPinEditor by remember { mutableStateOf(false) }

    // Stable token for the current charging session so dismissal resets when unplugged/replugged
    var activeChargingToken by rememberSaveable { mutableStateOf(0L) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        HomeTelemetryPoller.start(context)
        LocalAdbClient.loadSavedStateOnly(context)
        scope.launch { UnifiedShellRouter.probe(context) }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        HomeTelemetryPoller.stop()
        LocalAdbClient.stopDiscovery(context)
    }
    DisposableEffect(Unit) {
        HomeTelemetryPoller.start(context)
        LocalAdbClient.loadSavedStateOnly(context)
        scope.launch { UnifiedShellRouter.probe(context) }
        onDispose {
            LocalAdbClient.stopDiscovery(context)
        }
    }

    val batt = telemetry.battery
    val isCharging = batt.statusLabel.contains("Charging", ignoreCase = true)
    if (isCharging && activeChargingToken == 0L) {
        activeChargingToken = System.currentTimeMillis() / 60_000L
    } else if (!isCharging && activeChargingToken != 0L) {
        activeChargingToken = 0L
    }

    val intentHits = remember(searchQuery) { GoalBundlesAndHealthEngine.searchNaturalIntents(searchQuery) }
    val encyclopediaHits = remember(searchQuery) {
        if (searchQuery.trim().length < 2) emptyList()
        else ProfilePackAndEncyclopedia.searchEncyclopedia(searchQuery).take(3)
    }
    val inlineCalcHit = remember(searchQuery) {
        if (searchQuery.trim().length < 2) null
        else VaultSemanticIndexer.resolveInlineQuery(searchQuery)
    }

    val pinnedDestinations = remember(preferences.pinnedFavoriteIds) {
        preferences.pinnedFavoriteIds
            .map { ToolDestination.fromIdOrDefault(it, ToolDestination.NON_ROOT_WORKBENCH) }
            .distinct()
            .take(4)
            .ifEmpty {
                listOf(
                    ToolDestination.NON_ROOT_WORKBENCH,
                    ToolDestination.MEDIA_SCRUBBER,
                    ToolDestination.RECEIPTS_DOCS,
                    ToolDestination.ROOT_WORKBENCH
                )
            }
    }

    val displayModel = ShowcaseMasker.maskDeviceName(hardwareProfile.deviceDisplayName, preferences.showcaseDemoMode)
    val battTemp = if (preferences.showcaseDemoMode) 31.4f else batt.tempCelsius
    val battPct = if (preferences.showcaseDemoMode) 84 else batt.levelPercent

    val isBridgeConnected = routerStatus.activeBackend != ShellBackend.UNPRIVILEGED
    val shellStateLabel = when (routerStatus.activeBackend) {
        ShellBackend.ROOT -> "Rooted (UID 0)"
        ShellBackend.LOCAL_ADB -> if (adbState.isConnected) "ADB Active (UID 2000)" else "Wireless ADB Ready"
        ShellBackend.UNPRIVILEGED -> if (adbState.isPaired) "Wireless ADB Ready" else "Standard Mode"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Global Search Bar ("What do you want to do?")
        item(key = "command_search") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, HairlineOled),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                "What do you want to do?",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(19.dp)) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                                }
                            }
                        },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                AnimatedVisibility(visible = intentHits.isNotEmpty() || inlineCalcHit != null || encyclopediaHits.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, HairlineOled),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            inlineCalcHit?.let { calc ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(calc.title, style = TelemetryTypography.metricMedium, color = MaterialTheme.colorScheme.primary)
                                        Text(calc.subtitle, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            intentHits.forEach { hit ->
                                Surface(
                                    onClick = {
                                        searchQuery = ""
                                        onNavigate(hit.destination)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text(hit.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(hit.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            encyclopediaHits.forEach { enc ->
                                Surface(
                                    onClick = {
                                        searchQuery = ""
                                        onNavigate(ToolDestination.PROFILES_ENCYCLOPEDIA)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text("Encyclopedia • ${enc.term}", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                                        Text(enc.plainEnglish, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Unified Device & Privilege Pill + On-Demand Quick-Connect Drawer
        item(key = "unified_device_privilege_pill") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, HairlineOled),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "$displayModel • ${hardwareProfile.socFamily.displayName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%d%% • %.1f°C • %dHz • %s",
                                    battPct,
                                    battTemp,
                                    hardwareProfile.maxRefreshRateHz.toInt(),
                                    shellStateLabel
                                ),
                                style = TelemetryTypography.metricSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        val chipColor = if (isBridgeConnected) BadgeVerified else BadgeHardened
                        Surface(
                            onClick = {
                                if (isBridgeConnected) {
                                    onNavigate(ToolDestination.NON_ROOT_WORKBENCH)
                                } else {
                                    quickConnectExpanded = !quickConnectExpanded
                                }
                            },
                            shape = CircleShape,
                            color = chipColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, chipColor.copy(alpha = 0.65f))
                        ) {
                            Text(
                                text = if (isBridgeConnected) "Active" else "Connect",
                                style = TelemetryTypography.metricSmall,
                                color = chipColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = quickConnectExpanded && !isBridgeConnected) {
                        Column(
                            modifier = Modifier.padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Built-In Wireless ADB runs 100% self-contained over 127.0.0.1 loopback (zero external apps required). Saved RSA keys reconnect in one tap after reboot.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        showAdbPairingOverlay = true
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Launch Pairing Helper", style = MaterialTheme.typography.labelSmall, maxLines = 1) }

                                FilledTonalButton(
                                    onClick = {
                                        scope.launch {
                                            val res = LocalAdbClient.reconnect(context)
                                            UnifiedShellRouter.probe(context)
                                            onShowMessage(res.output)
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Reconnect Local ADB", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { PrivilegedShellBridge.openWirelessDebuggingSettings(context) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Wireless Debugging", style = MaterialTheme.typography.labelSmall, maxLines = 1) }

                                OutlinedButton(
                                    onClick = { onNavigate(ToolDestination.NON_ROOT_WORKBENCH) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Command Console", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                            }
                        }
                    }
                }
            }
        }

        // 3. Dismissible Smart Battery Bar (single-line, persisted per charging session)
        val showBatteryBar = isCharging && battPct >= 80 && dismissedChargingSession != activeChargingToken
        if (showBatteryBar) {
            item(key = "smart_battery_bar") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = BadgeHardened.copy(alpha = 0.11f),
                    border = BorderStroke(1.dp, BadgeHardened.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.BatteryChargingFull, contentDescription = null, tint = BadgeHardened, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Charging at $battPct% • Set an 80% Charge-Stop Guard",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { onNavigate(ToolDestination.ROOT_WORKBENCH) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) { Text("Tune", style = MaterialTheme.typography.labelSmall, color = BadgeHardened) }
                        IconButton(
                            onClick = {
                                val tok = activeChargingToken
                                scope.launch { SectionCollapseStore.dismissBatteryBarForSession(context, tok) }
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss", modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }

        // 4. Custom Bento Grid: 4 Quick Toggles + 2 One-Tap Profiles
        item(key = "quick_toggles_and_profiles") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionPill(
                        label = "0.75x Speed",
                        icon = Icons.Filled.Speed,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (!isBridgeConnected) {
                                quickConnectExpanded = true
                                onShowMessage("Connect Built-In Wireless ADB above to apply 0.75x Speed")
                                return@QuickActionPill
                            }
                            scope.launch {
                                val res = UnifiedShellRouter.execute(
                                    context,
                                    "settings put global window_animation_scale 0.75 && settings put global transition_animation_scale 0.75 && settings put global animator_duration_scale 0.75"
                                )
                                if (res.success) {
                                    onShowUndoableMessage("Set 0.75x tactile animations") {
                                        scope.launch {
                                            UnifiedShellRouter.execute(
                                                context,
                                                "settings put global window_animation_scale 1.00 && settings put global transition_animation_scale 1.00 && settings put global animator_duration_scale 1.00"
                                            )
                                        }
                                    }
                                } else {
                                    quickConnectExpanded = true
                                    onShowMessage("Bridge needed for animation scale write")
                                }
                            }
                        }
                    )
                    QuickActionPill(
                        label = "Debloat",
                        icon = Icons.Filled.CleaningServices,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(ToolDestination.NON_ROOT_WORKBENCH) }
                    )
                    QuickActionPill(
                        label = "Clean Cache",
                        icon = Icons.Filled.FolderOpen,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            scope.launch {
                                val freed = withContext(Dispatchers.IO) { StorageManager.clearTempCache(context) }
                                onShowMessage("Cleaned ${StorageManager.formatBytes(freed)} temp cache")
                            }
                        }
                    )
                    QuickActionPill(
                        label = "6-Way Power",
                        icon = Icons.Filled.PowerSettingsNew,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(ToolDestination.ROOT_WORKBENCH) }
                    )
                }

                // 2 One-Tap Profiles (Snappy Stock Setup, Max Battery Saver)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(GoalBundlesAndHealthEngine.goalBundles, key = { it.id }) { bundle ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, HairlineOled),
                            modifier = Modifier.width(248.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(bundle.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text(
                                    bundle.outcomeSubtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            if (!isBridgeConnected) {
                                                quickConnectExpanded = true
                                                onShowMessage("Connect Built-In Wireless ADB to apply '${bundle.title}'")
                                                return@Button
                                            }
                                            scope.launch {
                                                val report = GoalBundlesAndHealthEngine.applyGoalBundle(context, bundle)
                                                lastBundleReport = report
                                                lastAppliedBundle = bundle
                                                onShowUndoableMessage("${bundle.title}: ${report.impactPill}") {
                                                    scope.launch {
                                                        val (_, msg) = GoalBundlesAndHealthEngine.undoGoalBundle(context, bundle)
                                                        onShowMessage(msg)
                                                    }
                                                }
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.weight(1f).height(34.dp)
                                    ) { Text("Apply", style = MaterialTheme.typography.labelSmall) }

                                    OutlinedButton(
                                        onClick = { dryRunBundle = bundle },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.height(34.dp)
                                    ) { Text("Dry-Run", style = MaterialTheme.typography.labelSmall) }
                                }
                            }
                        }
                    }
                }

                val report = lastBundleReport
                val applied = lastAppliedBundle
                if (report != null && applied != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = BadgeVerified.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, BadgeVerified.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${report.bundleTitle}: ${report.impactPill}", style = TelemetryTypography.metricSmall, modifier = Modifier.weight(1f))
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        val (_, msg) = GoalBundlesAndHealthEngine.undoGoalBundle(context, applied)
                                        lastBundleReport = null
                                        lastAppliedBundle = null
                                        onShowMessage(msg)
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) { Text("Undo", style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                }
            }
        }

        // 5. Pinned Favorites (2x2 Grid — Visible Above the Fold)
        item(key = "pinned_favorites_block") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pinned Favorites", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { showPinEditor = true }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Edit 4 Pins", style = MaterialTheme.typography.labelSmall)
                    }
                }

                pinnedDestinations.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { dest ->
                            PinnedFavoriteCard(
                                destination = dest,
                                engineerMode = preferences.engineerMode,
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigate(dest) }
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }

    if (showAdbPairingOverlay) {
        WirelessAdbPairingDialog(
            onDismiss = { showAdbPairingOverlay = false },
            onResultMessage = onShowMessage
        )
    }

    val previewBundle = dryRunBundle
    if (previewBundle != null) {
        AlertDialog(
            onDismissRequest = { dryRunBundle = null },
            title = { Text("Dry-Run Preview: ${previewBundle.title}", fontWeight = FontWeight.Bold) },
            text = {
                OledConsoleBox(
                    logs = previewBundle.steps.flatMap { step ->
                        listOf("# ${step.description}", "> ${step.shellCommand}")
                    },
                    title = "EXACT COMMANDS BEFORE EXECUTION",
                    minHeight = 110.dp,
                    maxHeight = 220.dp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = previewBundle
                        dryRunBundle = null
                        scope.launch {
                            val report = GoalBundlesAndHealthEngine.applyGoalBundle(context, target)
                            lastBundleReport = report
                            lastAppliedBundle = target
                            onShowMessage("${target.title}: ${report.impactPill}")
                        }
                    }
                ) { Text("Execute Now") }
            },
            dismissButton = {
                TextButton(onClick = { dryRunBundle = null }) { Text("Cancel") }
            }
        )
    }

    if (showPinEditor) {
        val candidates = remember {
            listOf(
                ToolDestination.NON_ROOT_WORKBENCH,
                ToolDestination.ROOT_WORKBENCH,
                ToolDestination.MEDIA_SCRUBBER,
                ToolDestination.CLEANLINK_QR,
                ToolDestination.RECEIPTS_DOCS,
                ToolDestination.PRIVACY_TEXT_LAB,
                ToolDestination.ALERT_CLIP_CATCHER,
                ToolDestination.SYSTEM_FILES,
                ToolDestination.HARDWARE_SENSORS,
                ToolDestination.NETWORK_DEV_LAB,
                ToolDestination.USB_OTG_RESCUE,
                ToolDestination.PROFILES_ENCYCLOPEDIA,
                ToolDestination.INTERVALS_BENCH,
                ToolDestination.TORCH_BEACON
            )
        }
        var picked by remember { mutableStateOf(pinnedDestinations.map { it.id }.toSet()) }
        AlertDialog(
            onDismissRequest = { showPinEditor = false },
            title = { Text("Choose Up to 4 Pinned Tools") },
            text = {
                LazyColumn(modifier = Modifier.height(320.dp)) {
                    items(candidates, key = { it.id }) { dest ->
                        val checked = dest.id in picked
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { want ->
                                    picked = if (want) {
                                        if (picked.size < 4) picked + dest.id else picked
                                    } else {
                                        picked - dest.id
                                    }
                                }
                            )
                            Text(dest.title, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = picked.isNotEmpty(),
                    onClick = {
                        preferencesManager.update { it.copy(pinnedFavoriteIds = picked.toList().take(4)) }
                        showPinEditor = false
                    }
                ) { Text("Save Pins") }
            },
            dismissButton = {
                TextButton(onClick = { showPinEditor = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun QuickActionPill(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, HairlineOled),
        modifier = modifier.height(58.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
            Spacer(Modifier.height(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PinnedFavoriteCard(
    destination: ToolDestination,
    engineerMode: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val (icon, cleanHint, engineerHint) = when (destination) {
        ToolDestination.NON_ROOT_WORKBENCH -> Triple(Icons.Filled.DeveloperBoard, "Wireless ADB console", "UID 2000 • 127.0.0.1")
        ToolDestination.ROOT_WORKBENCH -> Triple(Icons.Filled.Terminal, "Modules, kernel & boot", "libsu:nio • /data/adb")
        ToolDestination.MEDIA_SCRUBBER -> Triple(Icons.Filled.Shield, "Strip EXIF & GPS", "ExifInterface • Ed25519")
        ToolDestination.CLEANLINK_QR -> Triple(Icons.Filled.Link, "Strip URLs & QR", "Regex • ZXing")
        ToolDestination.RECEIPTS_DOCS -> Triple(Icons.AutoMirrored.Filled.ReceiptLong, "OCR, PDF & viewer", "ML Kit • PdfDocument")
        ToolDestination.PRIVACY_TEXT_LAB -> Triple(Icons.Filled.HideImage, "2FA & encryption", "RFC 6238 • AES-GCM")
        ToolDestination.ALERT_CLIP_CATCHER -> Triple(Icons.Filled.Notifications, "Alerts & clipboard", "Listener • Room")
        ToolDestination.SYSTEM_FILES -> Triple(Icons.Filled.FolderOpen, "Files, APKs & hash", "StatFs • SHA-256")
        ToolDestination.USB_OTG_RESCUE -> Triple(Icons.Filled.Usb, "Phone-to-phone OTG", "UsbManager • 0xFF/0x42")
        ToolDestination.PROFILES_ENCYCLOPEDIA -> Triple(Icons.AutoMirrored.Filled.MenuBook, ".amtprofile & docs", "JSON v1 • sysfs ref")
        ToolDestination.HARDWARE_SENSORS -> Triple(Icons.Filled.BatteryChargingFull, "CPU, display & sensors", "sysfs • SensorManager")
        ToolDestination.INTERVALS_BENCH -> Triple(Icons.Filled.Timer, "Timers & stopwatch", "Local counters")
        ToolDestination.GPS_COMPASS -> Triple(Icons.Filled.Explore, "Compass & field kit", "Sensors • dB")
        ToolDestination.TORCH_BEACON -> Triple(Icons.Filled.FlashlightOn, "Torch & SOS strobe", "CameraManager")
        else -> Triple(Icons.Filled.Memory, destination.group.title, destination.id)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, HairlineOled),
        modifier = modifier.height(98.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(destination.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = if (engineerMode) engineerHint else cleanHint,
                    style = if (engineerMode) TelemetryTypography.metricSmall else MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
