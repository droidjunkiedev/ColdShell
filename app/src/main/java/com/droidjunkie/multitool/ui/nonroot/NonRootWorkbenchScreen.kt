package com.droidjunkie.multitool.ui.nonroot

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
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
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.droidjunkie.multitool.adb.LocalAdbClient
import com.droidjunkie.multitool.adb.LocalAdbState
import com.droidjunkie.multitool.adb.WirelessAdbPairingDialog
import com.droidjunkie.multitool.core.AmtProfilePack
import com.droidjunkie.multitool.core.CommandSnapshotEntry
import com.droidjunkie.multitool.core.CommandSnapshotStore
import com.droidjunkie.multitool.core.DeviceHardwareProfile
import com.droidjunkie.multitool.core.DeviceSkin
import com.droidjunkie.multitool.core.ProfilePackAndEncyclopedia
import com.droidjunkie.multitool.core.RiskLevel
import com.droidjunkie.multitool.core.SystemActionRisk
import com.droidjunkie.multitool.core.SystemRiskGuard
import com.droidjunkie.multitool.data.ToolDestination
import com.droidjunkie.multitool.debloat.OemDebloatManager
import com.droidjunkie.multitool.shell.PrivilegedShellBridge
import com.droidjunkie.multitool.shell.ShellBackend
import com.droidjunkie.multitool.shell.ShellRouterStatus
import com.droidjunkie.multitool.shell.UnifiedShellRouter
import com.droidjunkie.multitool.ui.components.CriticalActionDialog
import com.droidjunkie.multitool.ui.components.OledConsoleBox
import com.droidjunkie.multitool.ui.components.RiskLevelBadge
import com.droidjunkie.multitool.ui.components.StatusPill
import com.droidjunkie.multitool.ui.theme.BadgeHardened
import com.droidjunkie.multitool.ui.theme.BadgeVerified
import com.droidjunkie.multitool.ui.theme.ElectricCyan
import com.droidjunkie.multitool.ui.theme.TelemetryTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private val WorkbenchHairline = Color(0xFF1E1E24)

/**
 * Interactive Wireless ADB Command Console & Workbench (Zero-Dependency UID 2000).
 * Organized into 6 Decks with Beginner-Friendly Command Cards & Automatic Before-Value Snapshots:
 * 0. UI, Display & Speed
 * 1. App Debloater & Package Manager
 * 2. Battery, Doze & Background AppOps
 * 3. Privacy, Private DNS & Companion Permissions
 * 4. Live Diagnostics, Filtered Logcat & Shell Macros
 * 5. Feature Flags & Hidden System Menus
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NonRootWorkbenchScreen(
    hardwareProfile: DeviceHardwareProfile,
    engineerMode: Boolean,
    initialCategoryTab: Int = 0,
    onNavigate: (ToolDestination) -> Unit = {},
    onShowMessage: (String) -> Unit,
    onShowUndoableMessage: (message: String, undoAction: () -> Unit) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val routerStatus by UnifiedShellRouter.status.collectAsStateWithLifecycle()
    val adbState by LocalAdbClient.state.collectAsStateWithLifecycle()
    val snapshots by CommandSnapshotStore.snapshots.collectAsStateWithLifecycle()

    var selectedDeck by rememberSaveable(initialCategoryTab) {
        mutableIntStateOf(initialCategoryTab.coerceIn(0, 5))
    }
    var showPairingOverlay by remember { mutableStateOf(false) }

    // Deck 1: UI, Display & Speed state
    val initialScales = remember { PrivilegedShellBridge.readAnimationScales(context) }
    var winScale by remember { mutableFloatStateOf(initialScales.windowScale.coerceIn(0f, 1.5f)) }
    var transScale by remember { mutableFloatStateOf(initialScales.transitionScale.coerceIn(0f, 1.5f)) }
    var animScale by remember { mutableFloatStateOf(initialScales.animatorScale.coerceIn(0f, 1.5f)) }
    var dpiInput by rememberSaveable { mutableStateOf("420") }
    var sizeInput by rememberSaveable { mutableStateOf("1080x2400") }
    var pendingDisplayGuard by remember { mutableStateOf<Pair<String, String>?>(null) }

    // Deck 2: Debloater & Package Manager state
    val profiles = remember { OemDebloatManager.allProfiles }
    var selectedOemId by rememberSaveable {
        mutableStateOf(
            when {
                hardwareProfile.isGrapheneOS -> "aosp_light_strip"
                hardwareProfile.deviceSkin == DeviceSkin.PIXEL_UI || hardwareProfile.isGoogleTensor -> "pixel_reclaimer"
                hardwareProfile.deviceSkin == DeviceSkin.SAMSUNG_ONE_UI ||
                    android.os.Build.MANUFACTURER.contains("samsung", ignoreCase = true) -> "oneui_bloat_carrier"
                hardwareProfile.deviceSkin == DeviceSkin.ONEPLUS_OXYGEN_OS ||
                    android.os.Build.MANUFACTURER.contains("oneplus", ignoreCase = true) -> "oxygen_bloat_shelf"
                else -> "aosp_light_strip"
            }
        )
    }
    var presetStagingExpanded by rememberSaveable { mutableStateOf(true) }
    var presetDisableOnly by rememberSaveable { mutableStateOf(true) }
    var showPresetCmdPreview by rememberSaveable { mutableStateOf(false) }
    var showPresetDryRunDialog by remember { mutableStateOf(false) }
    var pendingOtherOemConfirm by remember { mutableStateOf<(() -> Unit)?>(null) }
    val presetPkgSelection = remember { mutableStateMapOf<String, Boolean>() }
    var targetPackage by rememberSaveable { mutableStateOf("com.google.android.youtube") }
    var removedVault by remember { mutableStateOf(OemDebloatManager.listRemovedVault(context)) }
    var criticalPrompt by remember { mutableStateOf<Pair<String, suspend () -> Unit>?>(null) }

    // Deck 3: Battery, Doze & AppOps state
    var appOpsPkg by rememberSaveable { mutableStateOf("com.google.android.apps.messaging") }
    var maxCachedInput by rememberSaveable { mutableStateOf("32") }

    // Deck 4: Privacy & Private DNS state
    var customDnsHost by rememberSaveable { mutableStateOf("dns.quad9.net") }

    // Shared Live Console Log
    val consoleLogs = remember { mutableStateListOf<String>() }
    fun appendLog(line: String) {
        consoleLogs.add(line)
        if (consoleLogs.size > 120) consoleLogs.removeAt(0)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        LocalAdbClient.loadSavedStateOnly(context)
        scope.launch {
            UnifiedShellRouter.probe(context)
            CommandSnapshotStore.load(context)
        }
    }
    DisposableEffect(Unit) {
        LocalAdbClient.loadSavedStateOnly(context)
        scope.launch {
            UnifiedShellRouter.probe(context)
            CommandSnapshotStore.load(context)
        }
        onDispose {
            LocalAdbClient.stopDiscovery(context)
        }
    }

    // SAF launchers for Deck 2 split-APK & .amtprofile export/import
    var pendingApkPaths by remember { mutableStateOf<List<String>>(emptyList()) }
    val apkExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri: Uri? ->
        val srcPath = pendingApkPaths.firstOrNull()
        if (uri != null && srcPath != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        File(srcPath).inputStream().use { input ->
                            context.contentResolver.openOutputStream(uri)?.use { out ->
                                input.copyTo(out)
                            }
                        } != null
                    }.getOrDefault(false)
                }
                val msg = if (ok) "Exported APK from $srcPath" else "Could not read $srcPath directly (copying path to console)"
                appendLog("> Export APK: $msg")
                onShowMessage(msg)
            }
        }
    }

    val debloatProfileExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            val pack = AmtProfilePack(
                name = "${selectedOemId.uppercase(Locale.US)} Debloat & Speed",
                targetSkin = hardwareProfile.osLabel,
                animationScale = animScale,
                densityDpi = dpiInput.toIntOrNull(),
                debloatPackages = removedVault
            )
            val ok = ProfilePackAndEncyclopedia.exportPackToUri(context, uri, pack)
            onShowMessage(if (ok) "Exported .amtprofile snapshot" else "Export cancelled")
        }
    }

    val debloatProfileImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val imported = ProfilePackAndEncyclopedia.importPackFromUri(context, uri)
            if (imported != null) {
                appendLog("> Imported .amtprofile '${imported.name}' (${imported.debloatPackages.size} pkgs)")
                onShowMessage("Loaded profile '${imported.name}' — see Console")
            } else {
                onShowMessage("Invalid .amtprofile JSON file")
            }
        }
    }

    fun runWithSnapshot(
        label: String,
        command: String,
        fallbackRevert: String? = null,
        requiresCriticalConfirm: Boolean = false
    ) {
        val action: suspend () -> Unit = {
            appendLog("> $command")
            val (res, captured) = CommandSnapshotStore.executeWithAutoSnapshot(context, command)
            if (captured.isNotEmpty()) {
                appendLog("[SNAPSHOT] Saved prior state: ${captured.joinToString { "${it.targetKeyOrOp}=${it.priorValue}" }}")
            }
            appendLog(res.output)
            if (res.success) {
                onShowUndoableMessage("$label applied") {
                    scope.launch {
                        val rev = CommandSnapshotStore.revertForCommand(context, command, fallbackRevert)
                        appendLog("> [REVERT] ${rev.command}")
                        appendLog(rev.output)
                        onShowMessage(if (rev.success) "Reverted $label" else rev.output)
                    }
                }
            } else {
                onShowMessage(res.output)
            }
        }
        if (requiresCriticalConfirm) {
            criticalPrompt = label to action
        } else {
            scope.launch { action() }
        }
    }

    fun revertCommand(label: String, command: String, fallbackRevert: String? = null) {
        scope.launch {
            val rev = CommandSnapshotStore.revertForCommand(context, command, fallbackRevert)
            appendLog("> [REVERT] ${rev.command.ifBlank { fallbackRevert.orEmpty() }}")
            appendLog(rev.output)
            onShowMessage(if (rev.success) "Reverted $label to prior value" else rev.output)
        }
    }

    val sectionTitles = listOf(
        "Display & Motion",
        "Apps & Debloat",
        "Battery & Background",
        "Privacy & DNS",
        "Logs & Macros",
        "Hidden Menus & Flags"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryScrollableTabRow(
            selectedTabIndex = selectedDeck,
            edgePadding = 12.dp,
            containerColor = MaterialTheme.colorScheme.background
        ) {
            sectionTitles.forEachIndexed { index, title ->
                Tab(
                    selected = selectedDeck == index,
                    onClick = { selectedDeck = index },
                    text = {
                        Text(
                            title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selectedDeck == index) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Persistent Self-Contained Wireless ADB Connection Header
            item(key = "wireless_adb_header") {
                WirelessAdbConnectionCard(
                    routerStatus = routerStatus,
                    adbState = adbState,
                    snapshotCount = snapshots.size,
                    onLaunchPairing = {
                        showPairingOverlay = true
                    },
                    onReconnect = {
                        scope.launch {
                            val res = LocalAdbClient.reconnect(context)
                            UnifiedShellRouter.probe(context)
                            appendLog("> Reconnect Local ADB: ${res.output}")
                            onShowMessage(res.output)
                        }
                    },
                    onOpenDevOptions = {
                        PrivilegedShellBridge.openWirelessDebuggingSettings(context)
                    }
                )
            }

            when (selectedDeck) {
                // =========================================================================
                // DECK 1: UI, DISPLAY & SPEED
                // =========================================================================
                0 -> {
                    item(key = "deck1_anim_sliders") {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, WorkbenchHairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Animation Speed Presets & Sliders", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    RiskLevelBadge(RiskLevel.SAFE)
                                }
                                Text(
                                    "Speeds up window transitions and UI gestures. 0.75x keeps smooth motion while cutting lag by 25%.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf(0.0f to "0.0x Off", 0.5f to "0.5x Fast", 0.75f to "0.75x Tactile", 1.0f to "1.0x Stock").forEach { (preset, lbl) ->
                                        FilterChip(
                                            selected = kotlin.math.abs(animScale - preset) < 0.03f,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                winScale = preset
                                                transScale = preset
                                                animScale = preset
                                                val v = String.format(Locale.US, "%.2f", preset)
                                                val cmd = "settings put global window_animation_scale $v && " +
                                                    "settings put global transition_animation_scale $v && " +
                                                    "settings put global animator_duration_scale $v"
                                                val rev = "settings put global window_animation_scale 1.00 && " +
                                                    "settings put global transition_animation_scale 1.00 && " +
                                                    "settings put global animator_duration_scale 1.00"
                                                runWithSnapshot("Animation ${v}x", cmd, rev)
                                            },
                                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }

                                AxisScaleSlider("Window Scale", winScale) { winScale = it }
                                AxisScaleSlider("Transition Scale", transScale) { transScale = it }
                                AxisScaleSlider("Animator Duration", animScale) { animScale = it }

                                val customCmd = String.format(
                                    Locale.US,
                                    "settings put global window_animation_scale %.2f && settings put global transition_animation_scale %.2f && settings put global animator_duration_scale %.2f",
                                    winScale, transScale, animScale
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            runWithSnapshot(
                                                "Custom Animations",
                                                customCmd,
                                                "settings put global window_animation_scale 1.00 && settings put global transition_animation_scale 1.00 && settings put global animator_duration_scale 1.00"
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Run Sliders") }
                                    OutlinedButton(
                                        onClick = {
                                            revertCommand(
                                                "Animations",
                                                customCmd,
                                                "settings put global window_animation_scale 1.00 && settings put global transition_animation_scale 1.00 && settings put global animator_duration_scale 1.00"
                                            )
                                        }
                                    ) { Text("Revert") }
                                }
                            }
                        }
                    }

                    item(key = "deck1_refresh_rate") {
                        val hzList = listOf(60, 90, 120, 144)
                        var selectedHz by rememberSaveable { mutableIntStateOf(hardwareProfile.maxRefreshRateHz.toInt().coerceIn(60, 144)) }
                        val hzCmd = "settings put system min_refresh_rate ${selectedHz}.0 && settings put system peak_refresh_rate ${selectedHz}.0"
                        val hzRev = "settings delete system min_refresh_rate && settings delete system peak_refresh_rate"
                        CommandTweakCard(
                            title = "Display Refresh Rate Lock (${selectedHz}Hz)",
                            beginnerHint = "Locks the screen between 60Hz (max battery) and 144Hz (zero LTPO drop). Reverting restores adaptive refresh.",
                            riskLevel = RiskLevel.SAFE,
                            command = hzCmd,
                            priorSummary = snapshots["settings:system:peak_refresh_rate"]?.priorValue,
                            onRun = { runWithSnapshot("${selectedHz}Hz Lock", hzCmd, hzRev) },
                            onRevert = { revertCommand("Refresh Rate", hzCmd, hzRev) },
                            onCopy = { copyToClipboard(context, hzCmd, onShowMessage) }
                        ) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                hzList.forEach { hz ->
                                    FilterChip(
                                        selected = selectedHz == hz,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedHz = hz
                                        },
                                        label = { Text("${hz}Hz", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }

                    item(key = "display_per_app_hz") {
                        var perAppPkg by rememberSaveable { mutableStateOf("com.google.android.youtube") }
                        var perAppFps by rememberSaveable { mutableIntStateOf(60) }
                        var perAppScale by rememberSaveable { mutableStateOf("1.0") }
                        val pkgClean = perAppPkg.trim().ifBlank { "com.google.android.youtube" }
                        val perAppCmd = "cmd device_config put game_overlay $pkgClean mode=2,fps=$perAppFps,downscaleFactor=$perAppScale && cmd game set --mode battery --fps $perAppFps $pkgClean"
                        val perAppRev = "cmd device_config delete game_overlay $pkgClean && cmd game set --mode standard $pkgClean"

                        CommandTweakCard(
                            title = "Per-App Refresh & Resolution Profile",
                            beginnerHint = "Drops a single app to 60Hz (or 0.8x render scale) while keeping your system UI at 120Hz via ADB Game Overlay.",
                            riskLevel = RiskLevel.SAFE,
                            command = perAppCmd,
                            priorSummary = snapshots["device_config:game_overlay:$pkgClean"]?.priorValue,
                            onRun = { runWithSnapshot("Per-App ${perAppFps}Hz ($pkgClean)", perAppCmd, perAppRev) },
                            onRevert = { revertCommand("Per-App Profile", perAppCmd, perAppRev) },
                            onCopy = { copyToClipboard(context, perAppCmd, onShowMessage) }
                        ) {
                            OutlinedTextField(
                                value = perAppPkg,
                                onValueChange = { perAppPkg = it },
                                label = { Text("Target App Package") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(60 to "60 Hz", 90 to "90 Hz", 120 to "120 Hz").forEach { (fps, lbl) ->
                                    FilterChip(
                                        selected = perAppFps == fps,
                                        onClick = { perAppFps = fps },
                                        label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                                listOf("1.0" to "Native 1.0x", "0.8" to "0.8x Scale", "0.7" to "0.7x Scale").forEach { (sc, lbl) ->
                                    FilterChip(
                                        selected = perAppScale == sc,
                                        onClick = { perAppScale = sc },
                                        label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }

                    item(key = "deck1_dpi_res") {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, WorkbenchHairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Custom DPI & Resolution (15s Safety Guard)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    RiskLevelBadge(RiskLevel.CAUTION)
                                }
                                Text(
                                    "Adjusts screen scaling (`wm density`) or virtual resolution (`wm size`). Auto-reverts after 15 seconds if you don't confirm.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = dpiInput,
                                        onValueChange = { dpiInput = it.filter { c -> c.isDigit() }.take(3) },
                                        label = { Text("DPI (160–840)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = sizeInput,
                                        onValueChange = { sizeInput = it.filter { c -> c.isDigit() || c == 'x' }.take(11) },
                                        label = { Text("WxH Resolution") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilledTonalButton(
                                        onClick = {
                                            val dpi = dpiInput.toIntOrNull()
                                            if (dpi == null || dpi !in 160..840) {
                                                onShowMessage("Enter DPI between 160 and 840")
                                                return@FilledTonalButton
                                            }
                                            scope.launch {
                                                val cmd = "wm density $dpi"
                                                appendLog("> $cmd")
                                                val res = UnifiedShellRouter.execute(context, cmd)
                                                appendLog(res.output)
                                                if (res.success) {
                                                    pendingDisplayGuard = "DPI set to $dpi" to "wm density reset"
                                                } else onShowMessage(res.output)
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Apply DPI") }

                                    FilledTonalButton(
                                        onClick = {
                                            val cleaned = sizeInput.trim().lowercase(Locale.US)
                                            if (!cleaned.matches(Regex("^\\d{3,4}x\\d{3,4}$"))) {
                                                onShowMessage("Use WxH format (e.g. 1080x2400)")
                                                return@FilledTonalButton
                                            }
                                            scope.launch {
                                                val cmd = "wm size $cleaned"
                                                appendLog("> $cmd")
                                                val res = UnifiedShellRouter.execute(context, cmd)
                                                appendLog(res.output)
                                                if (res.success) {
                                                    pendingDisplayGuard = "Resolution set to $cleaned" to "wm size reset"
                                                } else onShowMessage(res.output)
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Apply Size") }
                                }
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val res = UnifiedShellRouter.execute(context, "wm density reset && wm size reset")
                                            appendLog("> wm density reset && wm size reset")
                                            appendLog(res.output)
                                            onShowMessage(if (res.success) "Display DPI & resolution reset" else res.output)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Reset DPI & Size to Stock") }
                            }
                        }
                    }

                    item(key = "deck1_status_bar_blacklist") {
                        val cmd = "settings put secure icon_blacklist nfc,vpn,alarm_clock,headset,bluetooth"
                        val rev = "settings delete secure icon_blacklist"
                        CommandTweakCard(
                            title = "Clean Status Bar Icon Blacklist",
                            beginnerHint = "Hides clutter icons (NFC, VPN key, alarm, headset, Bluetooth) from the top status bar without disabling those radios.",
                            riskLevel = RiskLevel.SAFE,
                            command = cmd,
                            priorSummary = snapshots["settings:secure:icon_blacklist"]?.priorValue,
                            onRun = { runWithSnapshot("Status Bar Blacklist", cmd, rev) },
                            onRevert = { revertCommand("Status Bar Blacklist", cmd, rev) },
                            onCopy = { copyToClipboard(context, cmd, onShowMessage) }
                        )
                    }

                    item(key = "deck1_force_dark") {
                        val cmd = "setprop debug.hwui.force_dark true"
                        val rev = "setprop debug.hwui.force_dark false"
                        CommandTweakCard(
                            title = "Override Force Dark (OLED)",
                            beginnerHint = "Forces light-only third-party apps to invert into OLED dark rendering until next reboot (some apps may look inverted).",
                            riskLevel = RiskLevel.CAUTION,
                            command = cmd,
                            priorSummary = null,
                            onRun = { runWithSnapshot("Force Dark", cmd, rev) },
                            onRevert = { revertCommand("Force Dark", cmd, rev) },
                            onCopy = { copyToClipboard(context, cmd, onShowMessage) }
                        )
                    }

                    item(key = "deck1_screen_timeout") {
                        var timeoutMs by rememberSaveable { mutableIntStateOf(120_000) }
                        val cmd = "settings put system screen_off_timeout $timeoutMs"
                        val rev = "settings put system screen_off_timeout 60000"
                        CommandTweakCard(
                            title = "Custom Screen Timeout (${timeoutMs / 1000}s)",
                            beginnerHint = "Overrides how long the display stays awake before sleeping — helpful for diagnostics or reading.",
                            riskLevel = RiskLevel.SAFE,
                            command = cmd,
                            priorSummary = snapshots["settings:system:screen_off_timeout"]?.priorValue,
                            onRun = { runWithSnapshot("Screen Timeout", cmd, rev) },
                            onRevert = { revertCommand("Screen Timeout", cmd, rev) },
                            onCopy = { copyToClipboard(context, cmd, onShowMessage) }
                        ) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(30_000 to "30s", 60_000 to "1m", 120_000 to "2m", 300_000 to "5m", 600_000 to "10m").forEach { (ms, lbl) ->
                                    FilterChip(
                                        selected = timeoutMs == ms,
                                        onClick = { timeoutMs = ms },
                                        label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }
                }

                // =========================================================================
                // DECK 2: APP DEBLOATER & PACKAGE MANAGER
                // =========================================================================
                1 -> {
                    item(key = "deck2_oem_presets") {
                        val activeProfile = profiles.firstOrNull { it.id == selectedOemId } ?: profiles.first()
                        val detectedSkin = hardwareProfile.deviceSkin
                        fun isMatchingDeviceOem(skin: DeviceSkin): Boolean = when {
                            hardwareProfile.isGrapheneOS -> false
                            skin == DeviceSkin.STOCK_AOSP -> true
                            skin == detectedSkin -> true
                            skin == DeviceSkin.PIXEL_UI &&
                                (hardwareProfile.isGoogleTensor || android.os.Build.MANUFACTURER.equals("google", ignoreCase = true)) -> true
                            skin == DeviceSkin.SAMSUNG_ONE_UI &&
                                android.os.Build.MANUFACTURER.contains("samsung", ignoreCase = true) -> true
                            skin == DeviceSkin.ONEPLUS_OXYGEN_OS &&
                                (android.os.Build.MANUFACTURER.contains("oneplus", ignoreCase = true) ||
                                    android.os.Build.MANUFACTURER.contains("oppo", ignoreCase = true)) -> true
                            else -> false
                        }

                        LaunchedEffect(activeProfile.id) {
                            presetPkgSelection.clear()
                            activeProfile.packages.forEach { spec ->
                                presetPkgSelection[spec.packageName] = spec.riskLevel != RiskLevel.CRITICAL
                            }
                        }

                        val activeIsOtherOem = !isMatchingDeviceOem(activeProfile.targetSkin)
                        val checkedSpecs = activeProfile.packages.filter { spec ->
                            presetPkgSelection[spec.packageName] ?: (spec.riskLevel != RiskLevel.CRITICAL)
                        }
                        val presetCommands = checkedSpecs.map { spec ->
                            if (presetDisableOnly) "pm disable-user --user 0 ${spec.packageName}"
                            else "pm uninstall -k --user 0 ${spec.packageName}"
                        }

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, WorkbenchHairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("OEM & OS Debloat Presets", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            "Detected: ${hardwareProfile.osLabel} (${hardwareProfile.deviceSkin.displayName})",
                                            style = TelemetryTypography.metricSmall,
                                            color = ElectricCyan
                                        )
                                    }
                                    StatusPill(
                                        text = "${snapshots.size + removedVault.size} Snapshots",
                                        color = BadgeVerified
                                    )
                                }

                                Text(
                                    "Tap any preset below to stage packages, inspect exact shell commands, and run with an automatic pre-flight rollback snapshot.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    profiles.forEach { prof ->
                                        val isOther = !isMatchingDeviceOem(prof.targetSkin)
                                        val isSelected = selectedOemId == prof.id
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                selectedOemId = prof.id
                                                presetStagingExpanded = true
                                                showPresetCmdPreview = false
                                            },
                                            label = {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Text(prof.title, style = MaterialTheme.typography.labelSmall)
                                                    if (isOther) {
                                                        Text(
                                                            "• Other OEM",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = BadgeHardened
                                                        )
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }

                                // Inline Preset Staging & Execution Card
                                AnimatedVisibility(visible = presetStagingExpanded) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(
                                            1.dp,
                                            if (activeIsOtherOem || activeProfile.riskLevel == RiskLevel.CAUTION) {
                                                BadgeHardened.copy(alpha = 0.55f)
                                            } else {
                                                BadgeVerified.copy(alpha = 0.45f)
                                            }
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    activeProfile.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    if (activeIsOtherOem) {
                                                        StatusPill(text = "Other OEM", color = BadgeHardened)
                                                    }
                                                    RiskLevelBadge(activeProfile.riskLevel)
                                                }
                                            }

                                            Text(
                                                activeProfile.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )

                                            if (activeIsOtherOem) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = BadgeHardened.copy(alpha = 0.12f),
                                                    border = BorderStroke(0.75.dp, BadgeHardened.copy(alpha = 0.4f)),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = if (hardwareProfile.isGrapheneOS) {
                                                            "GrapheneOS detected: stock OEM bloatware is not preinstalled. Confirm only if you manually installed these packages."
                                                        } else {
                                                            "OEM mismatch: this preset targets ${activeProfile.targetSkin.displayName}, while this device is ${hardwareProfile.deviceSkin.displayName}. Uninstalled packages will safely no-op, but confirmation is required."
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = BadgeHardened,
                                                        modifier = Modifier.padding(8.dp)
                                                    )
                                                }
                                            }

                                            // Mode Selector: Disable vs Uninstall User 0
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                FilterChip(
                                                    selected = presetDisableOnly,
                                                    onClick = { presetDisableOnly = true },
                                                    label = { Text("Disable (pm disable-user)", style = MaterialTheme.typography.labelSmall) }
                                                )
                                                FilterChip(
                                                    selected = !presetDisableOnly,
                                                    onClick = { presetDisableOnly = false },
                                                    label = { Text("Uninstall User 0", style = MaterialTheme.typography.labelSmall) }
                                                )
                                            }

                                            HorizontalDivider()

                                            // Checkable Package Staging List
                                            activeProfile.packages.forEach { entry ->
                                                val checked = presetPkgSelection[entry.packageName]
                                                    ?: (entry.riskLevel != RiskLevel.CRITICAL)
                                                val impactText = when (entry.packageName) {
                                                    "com.google.android.aicore" -> "~4.2 GB storage / ~900 MB RAM • Pauses on-device AI inference until restored"
                                                    "com.google.android.as" -> "~350 MB RAM • Disables Live Caption, Smart Text Selection & Now Playing"
                                                    "com.google.android.as.oss" -> "Pauses Private Compute Services ML bridge"
                                                    else -> entry.description
                                                }
                                                Surface(
                                                    onClick = { presetPkgSelection[entry.packageName] = !checked },
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                    border = BorderStroke(0.75.dp, WorkbenchHairline),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Checkbox(
                                                            checked = checked,
                                                            onCheckedChange = { presetPkgSelection[entry.packageName] = it }
                                                        )
                                                        Column(
                                                            modifier = Modifier.weight(1f),
                                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                                        ) {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                            ) {
                                                                Text(entry.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                                                RiskLevelBadge(entry.riskLevel)
                                                            }
                                                            Text(entry.packageName, style = TelemetryTypography.metricSmall, color = ElectricCyan)
                                                            Text(impactText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        }
                                                        TextButton(onClick = { targetPackage = entry.packageName }) {
                                                            Text("Focus", style = MaterialTheme.typography.labelSmall)
                                                        }
                                                    }
                                                }
                                            }

                                            // Explicit Action Row: Command Preview, Dry-Run, Run Preset
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                OutlinedButton(
                                                    enabled = presetCommands.isNotEmpty(),
                                                    onClick = { showPresetCmdPreview = !showPresetCmdPreview },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Preview", style = MaterialTheme.typography.labelSmall)
                                                }

                                                OutlinedButton(
                                                    enabled = presetCommands.isNotEmpty(),
                                                    onClick = { showPresetDryRunDialog = true },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                                ) { Text("Dry-Run", style = MaterialTheme.typography.labelSmall) }

                                                Button(
                                                    enabled = checkedSpecs.isNotEmpty(),
                                                    onClick = {
                                                        val executePreset: () -> Unit = {
                                                            scope.launch {
                                                                val pkgs = checkedSpecs.map { it.packageName }
                                                                val (ok, msg) = OemDebloatManager.applyProfileSelection(
                                                                    context = context,
                                                                    profileTitle = activeProfile.title,
                                                                    selectedPackages = pkgs,
                                                                    disableOnly = presetDisableOnly
                                                                )
                                                                removedVault = OemDebloatManager.listRemovedVault(context)
                                                                appendLog("> Preset ${if (presetDisableOnly) "Disable" else "Uninstall"} (${activeProfile.title}): $msg")
                                                                if (ok > 0) {
                                                                    onShowUndoableMessage(msg) {
                                                                        scope.launch {
                                                                            val (_, revMsg) = OemDebloatManager.revertLastSnapshot(context)
                                                                            removedVault = OemDebloatManager.listRemovedVault(context)
                                                                            appendLog("> [REVERT] $revMsg")
                                                                            onShowMessage(revMsg)
                                                                        }
                                                                    }
                                                                } else {
                                                                    onShowMessage(msg)
                                                                }
                                                            }
                                                        }
                                                        if (activeIsOtherOem) {
                                                            pendingOtherOemConfirm = executePreset
                                                        } else {
                                                            executePreset()
                                                        }
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Run Preset (${checkedSpecs.size})", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                                }
                                            }

                                            AnimatedVisibility(visible = showPresetCmdPreview && presetCommands.isNotEmpty()) {
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = Color(0xFF05070A),
                                                    border = BorderStroke(0.75.dp, WorkbenchHairline),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        presetCommands.forEach { cmd ->
                                                            Text("> $cmd", style = TelemetryTypography.metricSmall, color = ElectricCyan)
                                                        }
                                                    }
                                                }
                                            }

                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedButton(
                                                    onClick = { debloatProfileExportLauncher.launch("amt_${selectedOemId}.amtprofile") },
                                                    modifier = Modifier.weight(1f)
                                                ) { Text("Export .amtprofile", style = MaterialTheme.typography.labelSmall) }

                                                OutlinedButton(
                                                    onClick = { debloatProfileImportLauncher.launch(arrayOf("application/json", "*/*")) },
                                                    modifier = Modifier.weight(1f)
                                                ) { Text("Import .amtprofile", style = MaterialTheme.typography.labelSmall) }
                                            }
                                        }
                                    }
                                }

                                if (showPresetDryRunDialog) {
                                    AlertDialog(
                                        onDismissRequest = { showPresetDryRunDialog = false },
                                        title = { Text("Dry-Run: ${activeProfile.title}", fontWeight = FontWeight.Bold) },
                                        text = {
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(
                                                    "Pre-flight JSON snapshot will be saved automatically before running these ${presetCommands.size} commands:",
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                                presetCommands.forEachIndexed { idx, cmd ->
                                                    Text("${idx + 1}. $cmd", style = TelemetryTypography.metricSmall, color = ElectricCyan)
                                                }
                                                HorizontalDivider()
                                                Text(
                                                    "Rollback: cmd package install-existing <pkg> && pm enable <pkg>",
                                                    style = TelemetryTypography.metricSmall,
                                                    color = BadgeVerified
                                                )
                                            }
                                        },
                                        confirmButton = {
                                            Button(onClick = {
                                                showPresetDryRunDialog = false
                                                copyToClipboard(context, presetCommands.joinToString("\n"), onShowMessage)
                                            }) { Text("Copy Script") }
                                        },
                                        dismissButton = {
                                            TextButton(onClick = { showPresetDryRunDialog = false }) { Text("Close") }
                                        }
                                    )
                                }

                                pendingOtherOemConfirm?.let { proceed ->
                                    AlertDialog(
                                        onDismissRequest = { pendingOtherOemConfirm = null },
                                        title = { Text("Other OEM Preset Warning", fontWeight = FontWeight.Bold, color = BadgeHardened) },
                                        text = {
                                            Text(
                                                "'${activeProfile.title}' targets ${activeProfile.targetSkin.displayName}, while this device is detected as ${hardwareProfile.osLabel}. Continue running ${checkedSpecs.size} package command(s) with rollback snapshot?",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        },
                                        confirmButton = {
                                            Button(onClick = {
                                                pendingOtherOemConfirm = null
                                                proceed()
                                            }) { Text("Run Anyway") }
                                        },
                                        dismissButton = {
                                            TextButton(onClick = { pendingOtherOemConfirm = null }) { Text("Cancel") }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    item(key = "deck2_single_pkg") {
                        val pkg = targetPackage.trim()
                        val risk = SystemRiskGuard.assessPackageAction(pkg).level
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, WorkbenchHairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Package Action Controls", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    RiskLevelBadge(risk)
                                }
                                Text(
                                    "Disable hides an app reversibly; Uninstall User 0 removes it from your user space; Suspend freezes launches until unsuspended.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = targetPackage,
                                    onValueChange = { targetPackage = it },
                                    label = { Text("Package Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilledTonalButton(onClick = {
                                        runWithSnapshot("Disable $pkg", "pm disable-user --user 0 $pkg", "pm enable $pkg", risk == RiskLevel.CRITICAL)
                                    }) { Text("Disable", style = MaterialTheme.typography.labelSmall) }

                                    FilledTonalButton(onClick = {
                                        runWithSnapshot("Uninstall $pkg", "pm uninstall -k --user 0 $pkg", "cmd package install-existing $pkg", risk == RiskLevel.CRITICAL)
                                    }) { Text("Uninstall User 0", style = MaterialTheme.typography.labelSmall) }

                                    OutlinedButton(onClick = {
                                        scope.launch {
                                            val r = OemDebloatManager.restoreSingle(context, pkg)
                                            removedVault = OemDebloatManager.listRemovedVault(context)
                                            appendLog("> Restore $pkg: ${r.output}")
                                            onShowMessage(if (r.success) "Restored $pkg" else r.output)
                                        }
                                    }) { Text("Restore", style = MaterialTheme.typography.labelSmall) }

                                    OutlinedButton(onClick = {
                                        runWithSnapshot("Suspend $pkg", "pm suspend $pkg", "pm unsuspend $pkg", risk == RiskLevel.CRITICAL)
                                    }) { Text("Suspend", style = MaterialTheme.typography.labelSmall) }

                                    OutlinedButton(onClick = {
                                        runWithSnapshot("Unsuspend $pkg", "pm unsuspend $pkg", null, false)
                                    }) { Text("Unsuspend", style = MaterialTheme.typography.labelSmall) }
                                }

                                if (removedVault.isNotEmpty()) {
                                    Text("Removed Apps Vault (${removedVault.size})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        removedVault.take(6).forEach { vPkg ->
                                            FilterChip(
                                                selected = false,
                                                onClick = {
                                                    scope.launch {
                                                        val r = OemDebloatManager.restoreSingle(context, vPkg)
                                                        removedVault = OemDebloatManager.listRemovedVault(context)
                                                        appendLog("> Restore $vPkg: ${r.output}")
                                                        onShowMessage(if (r.success) "Restored $vPkg" else r.output)
                                                    }
                                                },
                                                label = { Text("Restore ${vPkg.substringAfterLast('.')}", style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "deck2_cache_trim") {
                        var topCacheReport by remember { mutableStateOf<List<String>>(emptyList()) }
                        val trimCmd = "pm trim-caches 999999999999"
                        val bgKillCmd = "am kill-all"

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("RAM & Storage Reclaimer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    RiskLevelBadge(RiskLevel.SAFE)
                                }
                                Text(
                                    "Reclaims temporary app caches (`pm trim-caches`), lists top storage/cache hogs, and cleanly releases idle background processes (`am kill-all`).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(onClick = { runWithSnapshot("Trim App Caches", trimCmd) }) {
                                        Text("Trim Caches", style = MaterialTheme.typography.labelSmall)
                                    }
                                    FilledTonalButton(onClick = { runWithSnapshot("Clean Background RAM", bgKillCmd) }) {
                                        Text("Clean Background", style = MaterialTheme.typography.labelSmall)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                val res = UnifiedShellRouter.execute(context, "dumpsys diskstats")
                                                val parsed = res.output.lines()
                                                    .filter {
                                                        it.contains("Cache", ignoreCase = true) ||
                                                            it.contains("App Size", ignoreCase = true) ||
                                                            it.contains("Package Names", ignoreCase = true) ||
                                                            it.contains("Free:", ignoreCase = true)
                                                    }
                                                    .take(8)
                                                topCacheReport = if (parsed.isNotEmpty()) parsed else listOf(res.output.take(180))
                                                appendLog("> dumpsys diskstats (${parsed.size} summary lines)")
                                            }
                                        }
                                    ) { Text("Scan Cache Hogs", style = MaterialTheme.typography.labelSmall) }
                                }
                                if (topCacheReport.isNotEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF05070A),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            topCacheReport.forEach { line ->
                                                Text(line.trim(), style = TelemetryTypography.metricSmall, color = ElectricCyan)
                                            }
                                        }
                                    }
                                }
                                if (removedVault.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                val (_, revMsg) = OemDebloatManager.revertLastSnapshot(context)
                                                removedVault = OemDebloatManager.listRemovedVault(context)
                                                appendLog("> Restore Disabled List: $revMsg")
                                                onShowMessage(revMsg)
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text("1-Tap Restore Last Disabled Snapshot (${removedVault.size} in Vault)") }
                                }
                            }
                        }
                    }

                    item(key = "deck2_single_cache_art_apk") {
                        val pkg = targetPackage.trim().ifBlank { "com.android.chrome" }
                        val clearCmd = "pm clear --cache-only $pkg"
                        val artCmd = "cmd package compile -m speed-profile -f $pkg"
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CommandTweakCard(
                                title = "Single-App Cache Clear ($pkg)",
                                beginnerHint = "Clears only the cache directory of the selected package while keeping all app settings and accounts intact.",
                                riskLevel = RiskLevel.SAFE,
                                command = clearCmd,
                                priorSummary = null,
                                onRun = { runWithSnapshot("Clear Cache", clearCmd) },
                                onRevert = null,
                                onCopy = { copyToClipboard(context, clearCmd, onShowMessage) }
                            )
                            CommandTweakCard(
                                title = "ART Speed-Profile Dexopt ($pkg)",
                                beginnerHint = "Pre-compiles hot app methods ahead-of-time using ART profile guidance for faster cold launch and smoother scrolling.",
                                riskLevel = RiskLevel.SAFE,
                                command = artCmd,
                                priorSummary = null,
                                onRun = { runWithSnapshot("ART Dexopt", artCmd) },
                                onRevert = null,
                                onCopy = { copyToClipboard(context, artCmd, onShowMessage) }
                            )
                            CommandTweakCard(
                                title = "Split-APK Exporter (`pm path`)",
                                beginnerHint = "Resolves base & split APK paths for the selected package and saves the base APK cleanly through Android's file picker.",
                                riskLevel = RiskLevel.SAFE,
                                command = "pm path $pkg",
                                priorSummary = null,
                                onRun = {
                                    scope.launch {
                                        val res = UnifiedShellRouter.execute(context, "pm path $pkg")
                                        appendLog("> pm path $pkg\n${res.output}")
                                        val paths = res.output.lines()
                                            .filter { it.startsWith("package:") }
                                            .map { it.removePrefix("package:").trim() }
                                        if (paths.isNotEmpty()) {
                                            pendingApkPaths = paths
                                            apkExportLauncher.launch("${pkg.substringAfterLast('.')}_base.apk")
                                        } else {
                                            onShowMessage("No APK paths returned — connect Wireless ADB")
                                        }
                                    }
                                },
                                onRevert = null,
                                onCopy = { copyToClipboard(context, "pm path $pkg", onShowMessage) }
                            )
                        }
                    }
                }

                // =========================================================================
                // DECK 3: BATTERY, DOZE & BACKGROUND APPOPS
                // =========================================================================
                2 -> {
                    item(key = "deck3_doze") {
                        val forceCmd = "dumpsys deviceidle force-idle"
                        val unforceCmd = "dumpsys deviceidle unforce"
                        CommandTweakCard(
                            title = "Force Deep Doze Immediately",
                            beginnerHint = "Puts Android into deep standby right now, pausing background network syncs and alarms until you wake or unforce it.",
                            riskLevel = RiskLevel.SAFE,
                            command = forceCmd,
                            priorSummary = null,
                            onRun = { runWithSnapshot("Force Deep Doze", forceCmd, unforceCmd) },
                            onRevert = { revertCommand("Doze", forceCmd, unforceCmd) },
                            onCopy = { copyToClipboard(context, forceCmd, onShowMessage) }
                        )
                    }

                    item(key = "deck3_appops_standby") {
                        val pkg = appOpsPkg.trim().ifBlank { "com.google.android.apps.messaging" }
                        var selectedOp by rememberSaveable { mutableStateOf("RUN_ANY_IN_BACKGROUND") }
                        var selectedBucket by rememberSaveable { mutableStateOf("restricted") }
                        val appOpCmd = "cmd appops set $pkg $selectedOp ignore"
                        val appOpRev = "cmd appops set $pkg $selectedOp allow"
                        val bucketCmd = "am set-standby-bucket $pkg $selectedBucket"
                        val bucketRev = "am set-standby-bucket $pkg active"

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, WorkbenchHairline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Target App for AppOps, Standby & Game Mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    OutlinedTextField(
                                        value = appOpsPkg,
                                        onValueChange = { appOpsPkg = it },
                                        label = { Text("Package Name") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            CommandTweakCard(
                                title = "Per-App AppOps Restriction ($selectedOp)",
                                beginnerHint = "Blocks background wakeups, partial wake locks, or boot auto-start for a noisy app. Delayed notifications are the main trade-off.",
                                riskLevel = RiskLevel.CAUTION,
                                command = appOpCmd,
                                priorSummary = snapshots["appops:$pkg:$selectedOp"]?.priorValue,
                                onRun = { runWithSnapshot("AppOp $selectedOp", appOpCmd, appOpRev) },
                                onRevert = { revertCommand("AppOp $selectedOp", appOpCmd, appOpRev) },
                                onCopy = { copyToClipboard(context, appOpCmd, onShowMessage) }
                            ) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf("RUN_ANY_IN_BACKGROUND", "WAKE_LOCK", "BOOT_COMPLETED", "RUN_IN_BACKGROUND").forEach { op ->
                                        FilterChip(
                                            selected = selectedOp == op,
                                            onClick = { selectedOp = op },
                                            label = { Text(op, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }

                            CommandTweakCard(
                                title = "App Standby Bucket ($selectedBucket)",
                                beginnerHint = "Assigns an app's background scheduling budget from `active` (unrestricted) down to `restricted` (minimal wakeups).",
                                riskLevel = RiskLevel.SAFE,
                                command = bucketCmd,
                                priorSummary = null,
                                onRun = { runWithSnapshot("Standby Bucket", bucketCmd, bucketRev) },
                                onRevert = { revertCommand("Standby Bucket", bucketCmd, bucketRev) },
                                onCopy = { copyToClipboard(context, bucketCmd, onShowMessage) }
                            ) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("active", "working_set", "rare", "restricted").forEach { b ->
                                        FilterChip(
                                            selected = selectedBucket == b,
                                            onClick = { selectedBucket = b },
                                            label = { Text(b, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }

                            var gameMode by rememberSaveable { mutableStateOf("performance") }
                            val gameCmd = "cmd game mode $gameMode $pkg"
                            val gameRev = "cmd game mode standard $pkg"
                            CommandTweakCard(
                                title = "Per-App Game Mode ($gameMode)",
                                beginnerHint = "Hints Android's GameManager to prioritize sustained frame rate (`performance`) or cooler battery draw (`battery`).",
                                riskLevel = RiskLevel.SAFE,
                                command = gameCmd,
                                priorSummary = null,
                                onRun = { runWithSnapshot("Game Mode $gameMode", gameCmd, gameRev) },
                                onRevert = { revertCommand("Game Mode", gameCmd, gameRev) },
                                onCopy = { copyToClipboard(context, gameCmd, onShowMessage) }
                            ) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("performance", "battery", "standard").forEach { m ->
                                        FilterChip(
                                            selected = gameMode == m,
                                            onClick = { gameMode = m },
                                            label = { Text(m, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "deck3_fixed_perf_and_cached") {
                        val perfCmd = "cmd power set-fixed-performance-mode-enabled true"
                        val perfRev = "cmd power set-fixed-performance-mode-enabled false"
                        val maxCachedVal = maxCachedInput.toIntOrNull()?.coerceIn(8, 128) ?: 32
                        val cachedCmd = "cmd device_config put activity_manager max_cached_processes $maxCachedVal"
                        val cachedRev = "cmd device_config delete activity_manager max_cached_processes"
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CommandTweakCard(
                                title = "Fixed Performance Mode",
                                beginnerHint = "Locks CPU/GPU clocks to a steady upper baseline for benchmarking or sustained emulation; increases heat and battery use.",
                                riskLevel = RiskLevel.CAUTION,
                                command = perfCmd,
                                priorSummary = null,
                                onRun = { runWithSnapshot("Fixed Performance", perfCmd, perfRev) },
                                onRevert = { revertCommand("Fixed Performance", perfCmd, perfRev) },
                                onCopy = { copyToClipboard(context, perfCmd, onShowMessage) }
                            )
                            CommandTweakCard(
                                title = "Max Cached Background Processes ($maxCachedVal)",
                                beginnerHint = "Tunes how many suspended apps Android keeps warm in RAM. Higher values reduce reloads on 12–16 GB RAM devices.",
                                riskLevel = RiskLevel.CAUTION,
                                command = cachedCmd,
                                priorSummary = snapshots["device_config:activity_manager:max_cached_processes"]?.priorValue,
                                onRun = { runWithSnapshot("Max Cached Processes", cachedCmd, cachedRev) },
                                onRevert = { revertCommand("Max Cached Processes", cachedCmd, cachedRev) },
                                onCopy = { copyToClipboard(context, cachedCmd, onShowMessage) }
                            ) {
                                OutlinedTextField(
                                    value = maxCachedInput,
                                    onValueChange = { maxCachedInput = it.filter { c -> c.isDigit() }.take(3) },
                                    label = { Text("Cached Process Cap (8–128)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // =========================================================================
                // DECK 4: PRIVACY, PRIVATE DNS & COMPANION PERMISSIONS
                // =========================================================================
                3 -> {
                    item(key = "deck4_private_dns") {
                        val dnsPresets = listOf(
                            "Off" to ("settings put global private_dns_mode off"),
                            "Automatic" to ("settings put global private_dns_mode opportunistic"),
                            "Cloudflare" to ("settings put global private_dns_mode hostname && settings put global private_dns_specifier one.one.one.one"),
                            "Quad9" to ("settings put global private_dns_mode hostname && settings put global private_dns_specifier dns.quad9.net"),
                            "Mullvad" to ("settings put global private_dns_mode hostname && settings put global private_dns_specifier dns.mullvad.net"),
                            "AdGuard" to ("settings put global private_dns_mode hostname && settings put global private_dns_specifier dns.adguard-dns.com")
                        )
                        var selectedDns by rememberSaveable { mutableStateOf("Quad9") }
                        val activeCmd = dnsPresets.firstOrNull { it.first == selectedDns }?.second
                            ?: "settings put global private_dns_mode hostname && settings put global private_dns_specifier ${customDnsHost.trim()}"
                        val revCmd = "settings put global private_dns_mode opportunistic"

                        CommandTweakCard(
                            title = "Encrypted Private DNS (DoT)",
                            beginnerHint = "Routes DNS lookups over encrypted DNS-over-TLS to block trackers or ISP snooping. Revert restores Automatic mode.",
                            riskLevel = RiskLevel.SAFE,
                            command = activeCmd,
                            priorSummary = snapshots["settings:global:private_dns_mode"]?.priorValue,
                            onRun = { runWithSnapshot("Private DNS ($selectedDns)", activeCmd, revCmd) },
                            onRevert = { revertCommand("Private DNS", activeCmd, revCmd) },
                            onCopy = { copyToClipboard(context, activeCmd, onShowMessage) }
                        ) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                (dnsPresets.map { it.first } + "Custom").forEach { name ->
                                    FilterChip(
                                        selected = selectedDns == name,
                                        onClick = { selectedDns = name },
                                        label = { Text(name, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                            if (selectedDns == "Custom") {
                                OutlinedTextField(
                                    value = customDnsHost,
                                    onValueChange = { customDnsHost = it.trim() },
                                    label = { Text("Custom DoT Hostname") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    item(key = "deck4_scan_killswitches") {
                        val wifiScanCmd = "settings put global wifi_scan_always_enabled 0"
                        val bleScanCmd = "settings put global ble_scan_always_enabled 0"
                        val captiveCmd = "settings put global captive_portal_mode 0"
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CommandTweakCard(
                                title = "Disable Background Wi-Fi Scanning",
                                beginnerHint = "Stops apps and location services from silently scanning nearby Wi-Fi BSSIDs even when Wi-Fi is switched off.",
                                riskLevel = RiskLevel.SAFE,
                                command = wifiScanCmd,
                                priorSummary = snapshots["settings:global:wifi_scan_always_enabled"]?.priorValue,
                                onRun = { runWithSnapshot("Disable Wi-Fi Scan", wifiScanCmd, "settings put global wifi_scan_always_enabled 1") },
                                onRevert = { revertCommand("Wi-Fi Scan", wifiScanCmd, "settings put global wifi_scan_always_enabled 1") },
                                onCopy = { copyToClipboard(context, wifiScanCmd, onShowMessage) }
                            )
                            CommandTweakCard(
                                title = "Disable Background BLE Beacon Scanning",
                                beginnerHint = "Prevents passive Bluetooth Low Energy scanning in the background, reducing location leakage and idle radio drain.",
                                riskLevel = RiskLevel.SAFE,
                                command = bleScanCmd,
                                priorSummary = snapshots["settings:global:ble_scan_always_enabled"]?.priorValue,
                                onRun = { runWithSnapshot("Disable BLE Scan", bleScanCmd, "settings put global ble_scan_always_enabled 1") },
                                onRevert = { revertCommand("BLE Scan", bleScanCmd, "settings put global ble_scan_always_enabled 1") },
                                onCopy = { copyToClipboard(context, bleScanCmd, onShowMessage) }
                            )
                            CommandTweakCard(
                                title = "Disable Captive Portal Connectivity Check",
                                beginnerHint = "Stops Android from pinging Google's connectivity check server on Wi-Fi join. Public hotel/cafe portals may need manual browser sign-in.",
                                riskLevel = RiskLevel.CAUTION,
                                command = captiveCmd,
                                priorSummary = snapshots["settings:global:captive_portal_mode"]?.priorValue,
                                onRun = { runWithSnapshot("Captive Portal Off", captiveCmd, "settings put global captive_portal_mode 1") },
                                onRevert = { revertCommand("Captive Portal", captiveCmd, "settings put global captive_portal_mode 1") },
                                onCopy = { copyToClipboard(context, captiveCmd, onShowMessage) }
                            )
                        }
                    }

                    item(key = "deck4_companion_grants") {
                        val pkg = context.packageName
                        val grantCmd = "pm grant $pkg android.permission.WRITE_SECURE_SETTINGS && " +
                            "pm grant $pkg android.permission.PACKAGE_USAGE_STATS && " +
                            "pm grant $pkg android.permission.DUMP"
                        val revokeCmd = "pm revoke $pkg android.permission.WRITE_SECURE_SETTINGS"
                        CommandTweakCard(
                            title = "Grant Companion Diagnostic Permissions",
                            beginnerHint = "Grants WRITE_SECURE_SETTINGS, PACKAGE_USAGE_STATS, and DUMP to ColdShell so system tweaks work seamlessly.",
                            riskLevel = RiskLevel.SAFE,
                            command = grantCmd,
                            priorSummary = if (routerStatus.hasWriteSecureSettings) "WRITE_SECURE_SETTINGS granted" else null,
                            onRun = { runWithSnapshot("Companion Grants", grantCmd, revokeCmd) },
                            onRevert = { revertCommand("Companion Grants", grantCmd, revokeCmd) },
                            onCopy = { copyToClipboard(context, grantCmd, onShowMessage) }
                        )
                    }

                    item(key = "deck4_restricted_settings") {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, WorkbenchHairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Android 13–18+ Restricted Settings Unlock Helper", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "Sideloaded apps need Restricted Settings unlocked before Notification Listener or Accessibility access can be enabled:\n" +
                                        "1. Tap Open App Info below.\n" +
                                        "2. Tap the top-right ⋮ menu -> Allow restricted settings, then return.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FilledTonalButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(
                                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                    Uri.fromParts("package", context.packageName, null)
                                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open App Info")
                                }
                            }
                        }
                    }
                }

                // =========================================================================
                // DECK 5: LIVE DIAGNOSTICS, FILTERED LOGCAT & SHELL MACROS
                // =========================================================================
                4 -> {
                    item(key = "deck5_diagnostics_macros") {
                        WirelessAdbDiagnosticsMacrosDeck(
                            onAppendLog = ::appendLog,
                            onShowMessage = onShowMessage
                        )
                    }
                }

                // =========================================================================
                // DECK 6: FEATURE FLAGS & HIDDEN SYSTEM MENUS
                // =========================================================================
                5 -> {
                    item(key = "deck6_feature_flags") {
                        FeatureFlagsAndHiddenMenusDeck(
                            snapshots = snapshots,
                            onAppendLog = ::appendLog,
                            onShowMessage = onShowMessage,
                            onShowUndoableMessage = onShowUndoableMessage
                        )
                    }
                }
            }

            // Shared Live OLED Output Console
            item(key = "workbench_live_console") {
                OledConsoleBox(
                    logs = consoleLogs,
                    title = "WIRELESS ADB CONSOLE (${routerStatus.activeBackend.badgeLabel})",
                    emptyPlaceholder = "> Ready. Commands execute over Built-In Wireless ADB (127.0.0.1) or Root with automatic rollback snapshots."
                )
            }

            item { Spacer(Modifier.height(14.dp)) }
        }
    }

    // 15-Second Mandatory Auto-Revert Safety Dialog for DPI / Resolution Overrides
    pendingDisplayGuard?.let { (summary, revertCmd) ->
        var secondsLeft by remember(summary) { mutableIntStateOf(15) }
        LaunchedEffect(summary) {
            while (secondsLeft > 0) {
                delay(1000L)
                secondsLeft--
            }
            val rev = UnifiedShellRouter.execute(context, revertCmd)
            appendLog("> [AUTO-REVERT 15s] $revertCmd -> ${rev.output}")
            onShowMessage("Auto-reverted display override for safety")
            pendingDisplayGuard = null
        }

        AlertDialog(
            onDismissRequest = {},
            title = { Text("Keep Display Change? (${secondsLeft}s)", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "$summary applied. Tap Keep Changes if your screen looks legible; otherwise ColdShell will automatically run `$revertCmd` in $secondsLeft seconds.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(onClick = {
                    pendingDisplayGuard = null
                    onShowMessage("Kept display change: $summary")
                }) { Text("Keep Changes") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingDisplayGuard = null
                    scope.launch {
                        val rev = UnifiedShellRouter.execute(context, revertCmd)
                        appendLog("> $revertCmd -> ${rev.output}")
                        onShowMessage("Display reset cleanly")
                    }
                }) { Text("Revert Now") }
            }
        )
    }

    if (showPairingOverlay) {
        WirelessAdbPairingDialog(
            onDismiss = { showPairingOverlay = false },
            onResultMessage = { msg ->
                appendLog("> $msg")
                onShowMessage(msg)
            }
        )
    }

    criticalPrompt?.let { (label, action) ->
        CriticalActionDialog(
            risk = SystemActionRisk(
                level = RiskLevel.CRITICAL,
                title = "Confirm Critical System Action",
                summary = "You are about to run '$label' on a core system target. Modifying core framework packages can cause crashes or bootloops.",
                sideEffects = "SystemUI crash, Play Services failure, or missing system settings.",
                recoveryHint = "Run `cmd package install-existing <pkg>` via ADB or restore from Recovery."
            ),
            confirmLabel = "Proceed",
            onConfirm = {
                criticalPrompt = null
                scope.launch { action() }
            },
            onDismiss = { criticalPrompt = null }
        )
    }
}

@Composable
private fun WirelessAdbConnectionCard(
    routerStatus: ShellRouterStatus,
    adbState: LocalAdbState,
    snapshotCount: Int,
    onLaunchPairing: () -> Unit,
    onReconnect: () -> Unit,
    onOpenDevOptions: () -> Unit
) {
    val active = routerStatus.activeBackend != ShellBackend.UNPRIVILEGED
    val badgeColor = when (routerStatus.activeBackend) {
        ShellBackend.ROOT -> BadgeVerified
        ShellBackend.LOCAL_ADB -> ElectricCyan
        ShellBackend.UNPRIVILEGED -> BadgeHardened
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, WorkbenchHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Wifi, contentDescription = null, tint = badgeColor, modifier = Modifier.size(18.dp))
                    Text("Built-In Wireless ADB Engine", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                StatusPill(
                    text = routerStatus.activeBackend.badgeLabel,
                    color = badgeColor,
                    pulsing = active
                )
            }

            Text(
                text = adbState.statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Port: ${adbState.connectPort ?: "mDNS"} • Stream: ${if (adbState.persistentStreamActive) "Persistent" else "Idle"}",
                    style = TelemetryTypography.metricSmall,
                    color = ElectricCyan,
                    modifier = Modifier.weight(1f)
                )
                StatusPill(
                    text = "$snapshotCount Snapshots",
                    color = if (snapshotCount > 0) BadgeVerified else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onLaunchPairing,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Launch Pairing Helper", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onReconnect,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reconnect", style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = onOpenDevOptions, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.Settings, contentDescription = "Developer Options", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/**
 * Reusable Beginner-Friendly Command Card:
 * Plain-English Title + Risk Badge + 1-Sentence Beginner Hint + Expandable Command Preview + [ Run ] / [ Revert ].
 */
@Composable
fun CommandTweakCard(
    title: String,
    beginnerHint: String,
    riskLevel: RiskLevel,
    command: String,
    priorSummary: String?,
    onRun: () -> Unit,
    onRevert: (() -> Unit)?,
    onCopy: () -> Unit,
    runLabel: String = "Run",
    extraControls: (@Composable () -> Unit)? = null
) {
    var previewExpanded by rememberSaveable(title) { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, WorkbenchHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                RiskLevelBadge(riskLevel)
            }

            Text(
                text = beginnerHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            extraControls?.invoke()

            if (!priorSummary.isNullOrBlank()) {
                Text(
                    text = "Captured before-value: $priorSummary",
                    style = TelemetryTypography.metricSmall,
                    color = BadgeVerified
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = previewExpanded,
                    onClick = { previewExpanded = !previewExpanded },
                    leadingIcon = { Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    trailingIcon = {
                        Icon(
                            if (previewExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    label = { Text("Command Preview", style = MaterialTheme.typography.labelSmall) }
                )

                Spacer(Modifier.weight(1f))

                if (onRevert != null) {
                    OutlinedButton(
                        onClick = onRevert,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Revert", style = MaterialTheme.typography.labelSmall)
                    }
                }

                Button(
                    onClick = onRun,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(runLabel, style = MaterialTheme.typography.labelSmall)
                }
            }

            AnimatedVisibility(visible = previewExpanded) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF05070A),
                    border = BorderStroke(0.75.dp, WorkbenchHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "> $command",
                            style = TelemetryTypography.metricSmall,
                            color = ElectricCyan,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onCopy, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy command", modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AxisScaleSlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall)
            Text(String.format(Locale.US, "%.2fx", value), style = TelemetryTypography.metricSmall, color = ElectricCyan)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..1.5f
        )
    }
}

internal fun copyToClipboard(context: Context, text: String, onShowMessage: (String) -> Unit) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("AMT Command", text))
    onShowMessage("Copied command to clipboard")
}
