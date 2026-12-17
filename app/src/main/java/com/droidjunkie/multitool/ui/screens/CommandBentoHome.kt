package com.droidjunkie.multitool.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPasteOff
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HideImage
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Wifi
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
import com.droidjunkie.multitool.core.CommandSnapshotStore
import com.droidjunkie.multitool.core.DeviceHardwareProfile
import com.droidjunkie.multitool.core.HomeTelemetryPoller
import com.droidjunkie.multitool.core.LinkSanitizer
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
import com.droidjunkie.multitool.ui.theme.ElectricCyan
import com.droidjunkie.multitool.ui.theme.TelemetryTypography
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun CommandBentoHome(
    preferencesManager: PreferencesManager,
    preferences: AppPreferences,
    hardwareProfile: DeviceHardwareProfile,
    onNavigate: (ToolDestination) -> Unit,
    onSearchNavigate: (GlobalToolSearchEntry) -> Unit = { hit -> onNavigate(hit.destination) },
    onShowMessage: (String) -> Unit,
    onShowUndoableMessage: (String, () -> Unit) -> Unit,
    searchExpandedSignal: Int = 0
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
    var showPinEditor by remember { mutableStateOf(false) }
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

    val toolSearchHits = remember(searchQuery) { GlobalToolSearchRegistry.search(searchQuery) }
    val encyclopediaHits = remember(searchQuery) {
        if (searchQuery.trim().length < 2) emptyList()
        else ProfilePackAndEncyclopedia.searchEncyclopedia(searchQuery).take(2)
    }
    val inlineCalcHit = remember(searchQuery) {
        if (searchQuery.trim().length < 2) null
        else VaultSemanticIndexer.resolveInlineQuery(searchQuery)
    }

    val pinnedDestinations = remember(preferences.pinnedFavoriteIds) {
        preferences.pinnedFavoriteIds
            .map { ToolDestination.fromIdOrDefault(it, ToolDestination.NON_ROOT_WORKBENCH) }
            .distinct()
            .take(6)
            .ifEmpty {
                listOf(
                    ToolDestination.NON_ROOT_WORKBENCH,
                    ToolDestination.MEDIA_SCRUBBER,
                    ToolDestination.CLEANLINK_QR,
                    ToolDestination.RECEIPTS_DOCS
                )
            }
    }

    val displayModel = ShowcaseMasker.maskDeviceName(hardwareProfile.deviceDisplayName, preferences.showcaseDemoMode)
    val battTemp = if (preferences.showcaseDemoMode) 31.4f else batt.tempCelsius
    val battPct = if (preferences.showcaseDemoMode) 84 else batt.levelPercent
    val freeStorage = if (telemetry.storage.freeBytes > 0L) {
        StorageManager.formatBytes(telemetry.storage.freeBytes)
    } else {
        "—"
    }

    val isBridgeConnected = routerStatus.activeBackend != ShellBackend.UNPRIVILEGED
    val connectionBadgeText = when (routerStatus.activeBackend) {
        ShellBackend.ROOT -> "Root Active"
        ShellBackend.LOCAL_ADB -> if (adbState.isConnected) "ADB Ready" else "ADB Saved"
        ShellBackend.UNPRIVILEGED -> if (adbState.isPaired) "ADB Saved" else "Offline"
    }
    val connectionBadgeColor = when (routerStatus.activeBackend) {
        ShellBackend.ROOT -> PixelEmerald
        ShellBackend.LOCAL_ADB -> ElectricCyan
        ShellBackend.UNPRIVILEGED -> if (adbState.isPaired) PixelAmber else MaterialTheme.colorScheme.onSurfaceVariant
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Global Search Bar
        item(key = "command_search_$searchExpandedSignal") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PixelGlobalSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search DNS, cache, EXIF, math, P0300…"
                )
                AnimatedVisibility(visible = toolSearchHits.isNotEmpty() || inlineCalcHit != null || encyclopediaHits.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        inlineCalcHit?.let { calc ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(calc.title, style = TelemetryTypography.metricMedium, color = MaterialTheme.colorScheme.primary)
                                    Text(calc.subtitle, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        toolSearchHits.forEach { hit ->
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
                        encyclopediaHits.forEach { enc ->
                            PixelFlatToolRow(
                                title = enc.term,
                                subtitle = enc.plainEnglish,
                                icon = Icons.AutoMirrored.Filled.MenuBook,
                                badgeColor = PixelTeal,
                                onClick = {
                                    searchQuery = ""
                                    onNavigate(ToolDestination.PROFILES_ENCYCLOPEDIA)
                                }
                            )
                        }
                    }
                }
            }
        }

        // 2. Compact Live Connection Status Pill + On-Demand Connect / Re-Sync Drawer
        item(key = "compact_connection_pill") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "$displayModel • ${hardwareProfile.socFamily.displayName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (hardwareProfile.isGrapheneOS) "GrapheneOS • Local Vault Active" else "Zero-Cloud Sandbox • Local Only",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            onClick = { quickConnectExpanded = !quickConnectExpanded },
                            shape = CircleShape,
                            color = connectionBadgeColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = connectionBadgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = connectionBadgeColor,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = quickConnectExpanded) {
                        Column(
                            modifier = Modifier.padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = adbState.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { showAdbPairingOverlay = true },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Pair ADB", style = MaterialTheme.typography.labelSmall, maxLines = 1) }

                                FilledTonalButton(
                                    onClick = {
                                        scope.launch {
                                            val res = LocalAdbClient.reconnect(context)
                                            UnifiedShellRouter.probe(context)
                                            onShowMessage(res.output)
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Re-Sync Port", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                }
                            }
                            OutlinedButton(
                                onClick = { PrivilegedShellBridge.openWirelessDebuggingSettings(context) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Open Wireless Debugging", style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                }
            }
        }

        // Optional dismissible charging reminder
        val showBatteryBar = isCharging && battPct >= 80 && dismissedChargingSession != activeChargingToken
        if (showBatteryBar) {
            item(key = "smart_battery_bar") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = PixelAmber.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.BatteryChargingFull, contentDescription = null, tint = PixelAmber, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Charging at $battPct% • Consider 80% Charge-Stop",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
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

        // 3. 2x2 Quick-Status Strip (Flat Tonal Pills)
        item(key = "home_quick_status_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PixelTelemetryPill(
                        label = "Battery",
                        value = String.format(Locale.US, "%d%% · %.1f°C", battPct, battTemp),
                        accentColor = PixelAmber,
                        icon = Icons.Filled.BatteryChargingFull,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(ToolDestination.HARDWARE_SENSORS) }
                    )
                    PixelTelemetryPill(
                        label = "Free Storage",
                        value = freeStorage,
                        accentColor = ElectricCyan,
                        icon = Icons.Filled.Storage,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(ToolDestination.SYSTEM_FILES) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PixelTelemetryPill(
                        label = "Display",
                        value = "${hardwareProfile.maxRefreshRateHz.toInt()} Hz",
                        accentColor = PixelEmerald,
                        icon = Icons.Filled.Speed,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(ToolDestination.NON_ROOT_WORKBENCH) }
                    )
                    PixelTelemetryPill(
                        label = "Clipboard Guard",
                        value = if (preferences.clipboardPrivacyGuardEnabled) "Active" else "Tap to Clean",
                        accentColor = PixelTeal,
                        icon = Icons.Filled.ContentPasteOff,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            cleanOrWipeClipboard(context, onShowMessage)
                        }
                    )
                }
            }
        }

        // 4. One-Tap Mode Presets (Public Wi-Fi Mode, Overnight / Standby Mode)
        item(key = "sec_mode_presets") {
            PixelSectionHeader(
                title = "Mode Presets",
                pillText = "1-Tap + Undo",
                pillColor = ElectricCyan
            )
        }

        item(key = "mode_presets_rows") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PixelFlatToolRow(
                    title = "Public Wi-Fi Mode",
                    subtitle = "Enable Quad9 Private DNS & stop passive scans",
                    icon = Icons.Filled.Wifi,
                    badgeColor = PixelTeal,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        preferencesManager.update { it.copy(clipboardPrivacyGuardEnabled = true) }
                        if (!isBridgeConnected) {
                            quickConnectExpanded = true
                            onShowMessage("Clipboard Guard enabled — connect Wireless ADB to apply DNS & scan locks")
                            return@PixelFlatToolRow
                        }
                        val cmd = "settings put global private_dns_mode hostname && " +
                            "settings put global private_dns_specifier dns.quad9.net && " +
                            "settings put global wifi_scan_always_enabled 0 && " +
                            "settings put global ble_scan_always_enabled 0"
                        val revert = "settings put global private_dns_mode opportunistic && " +
                            "settings put global wifi_scan_always_enabled 1 && " +
                            "settings put global ble_scan_always_enabled 1"
                        scope.launch {
                            val (res, _) = CommandSnapshotStore.executeWithAutoSnapshot(context, cmd)
                            if (res.success) {
                                onShowUndoableMessage("Public Wi-Fi Mode active (Quad9 DNS + Scan Off)") {
                                    scope.launch {
                                        val r = CommandSnapshotStore.revertForCommand(context, cmd, revert)
                                        onShowMessage(if (r.success) "Public Wi-Fi Mode reverted" else r.output)
                                    }
                                }
                            } else {
                                onShowMessage(res.output)
                            }
                        }
                    }
                )

                PixelFlatToolRow(
                    title = "Overnight / Standby Mode",
                    subtitle = "Lock 60Hz, 0.5x motion & trigger Deep Doze",
                    icon = Icons.Filled.NightlightRound,
                    badgeColor = PixelIndigo,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (!isBridgeConnected) {
                            quickConnectExpanded = true
                            onShowMessage("Connect Wireless ADB above to activate Overnight / Standby Mode")
                            return@PixelFlatToolRow
                        }
                        val cmd = "settings put system min_refresh_rate 60.0 && " +
                            "settings put system peak_refresh_rate 60.0 && " +
                            "settings put global animator_duration_scale 0.50 && " +
                            "dumpsys deviceidle force-idle"
                        val revert = "settings delete system min_refresh_rate && " +
                            "settings delete system peak_refresh_rate && " +
                            "settings put global animator_duration_scale 1.00 && " +
                            "dumpsys deviceidle unforce"
                        scope.launch {
                            val (res, _) = CommandSnapshotStore.executeWithAutoSnapshot(context, cmd)
                            if (res.success) {
                                onShowUndoableMessage("Overnight Standby active (60Hz + Deep Doze)") {
                                    scope.launch {
                                        val r = CommandSnapshotStore.revertForCommand(context, cmd, revert)
                                        onShowMessage(if (r.success) "Standby Mode reverted" else r.output)
                                    }
                                }
                            } else {
                                onShowMessage(res.output)
                            }
                        }
                    }
                )
            }
        }

        // 5. Pinned Favorites (4–6 max, customizable flat tonal pills)
        item(key = "sec_pinned_favorites") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pinned Shortcuts",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = { showPinEditor = true },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit (${pinnedDestinations.size})", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        item(key = "pinned_favorites_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                pinnedDestinations.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { dest ->
                            FlatPinnedFavoriteTile(
                                destination = dest,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onNavigate(dest)
                                }
                            )
                        }
                        if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        item { Spacer(Modifier.height(14.dp)) }
    }

    if (showAdbPairingOverlay) {
        WirelessAdbPairingDialog(
            onDismiss = { showAdbPairingOverlay = false },
            onResultMessage = onShowMessage
        )
    }

    if (showPinEditor) {
        val candidates = remember {
            listOf(
                ToolDestination.NON_ROOT_WORKBENCH,
                ToolDestination.MEDIA_SCRUBBER,
                ToolDestination.CLEANLINK_QR,
                ToolDestination.RECEIPTS_DOCS,
                ToolDestination.ALERT_CLIP_CATCHER,
                ToolDestination.SYSTEM_FILES,
                ToolDestination.PRIVACY_TEXT_LAB,
                ToolDestination.INTERVALS_BENCH,
                ToolDestination.HARDWARE_SENSORS,
                ToolDestination.NETWORK_DEV_LAB,
                ToolDestination.ROOT_WORKBENCH,
                ToolDestination.GPS_COMPASS
            )
        }
        var picked by remember(preferences.pinnedFavoriteIds) {
            mutableStateOf(preferences.pinnedFavoriteIds.toSet())
        }
        AlertDialog(
            onDismissRequest = { showPinEditor = false },
            title = { Text("Pin 4 to 6 Shortcuts", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    candidates.forEach { dest ->
                        val checked = dest.id in picked
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    picked = if (checked) picked - dest.id
                                    else if (picked.size < 6) picked + dest.id
                                    else picked
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    picked = if (isChecked && picked.size < 6) picked + dest.id
                                    else if (!isChecked) picked - dest.id
                                    else picked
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
                        preferencesManager.update { it.copy(pinnedFavoriteIds = picked.toList().take(6)) }
                        showPinEditor = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showPinEditor = false }) { Text("Cancel") }
            }
        )
    }
}

internal fun cleanOrWipeClipboard(context: Context, onShowMessage: (String) -> Unit) {
    runCatching {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val raw = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
        if (raw.contains("http://") || raw.contains("https://")) {
            val res = LinkSanitizer.sanitize(raw)
            cm?.setPrimaryClip(ClipData.newPlainText("CleanLink", res.cleanedUrl))
            if (res.removedParams.isNotEmpty()) {
                onShowMessage("Stripped ${res.removedParams.size} tracker(s) from clipboard URL")
            } else {
                onShowMessage("Clipboard URL is already clean")
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            cm?.clearPrimaryClip()
            onShowMessage("Clipboard cleared")
        } else {
            cm?.setPrimaryClip(ClipData.newPlainText("", ""))
            onShowMessage("Clipboard cleared")
        }
    }.onFailure {
        onShowMessage("Unable to access clipboard")
    }
}

@Composable
private fun FlatPinnedFavoriteTile(
    destination: ToolDestination,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val (icon, subtitle, tint) = when (destination) {
        ToolDestination.NON_ROOT_WORKBENCH -> Triple(Icons.Filled.DeveloperBoard, "System controls", PixelBlue)
        ToolDestination.ROOT_WORKBENCH -> Triple(Icons.Filled.Terminal, "Kernel & modules", PixelAmber)
        ToolDestination.MEDIA_SCRUBBER -> Triple(Icons.Filled.HideImage, "Strip photo EXIF", PixelEmerald)
        ToolDestination.CLEANLINK_QR -> Triple(Icons.Filled.Link, "Clean URLs & QR", PixelTeal)
        ToolDestination.RECEIPTS_DOCS -> Triple(Icons.AutoMirrored.Filled.ReceiptLong, "OCR & PDF vault", PixelPurple)
        ToolDestination.PRIVACY_TEXT_LAB -> Triple(Icons.Filled.Shield, "2FA & crypto", PixelIndigo)
        ToolDestination.ALERT_CLIP_CATCHER -> Triple(Icons.Filled.Notifications, "Alert history", PixelAmber)
        ToolDestination.SYSTEM_FILES -> Triple(Icons.Filled.FolderOpen, "Files & cache", ElectricCyan)
        ToolDestination.USB_OTG_RESCUE -> Triple(Icons.Filled.Usb, "OTG recovery", PixelBlue)
        ToolDestination.HARDWARE_SENSORS -> Triple(Icons.Filled.Memory, "System specs", ElectricCyan)
        ToolDestination.INTERVALS_BENCH -> Triple(Icons.Filled.Timer, "Timers & alerts", PixelOrange)
        ToolDestination.GPS_COMPASS -> Triple(Icons.Filled.Explore, "Field sensors", PixelRose)
        ToolDestination.TORCH_BEACON -> Triple(Icons.Filled.FlashlightOn, "Torch & SOS", PixelAmber)
        ToolDestination.NETWORK_DEV_LAB -> Triple(Icons.Filled.CleaningServices, "Auditor & radio", PixelIndigo)
        else -> Triple(Icons.Filled.Tune, destination.group.title, ElectricCyan)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.height(92.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = destination.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
