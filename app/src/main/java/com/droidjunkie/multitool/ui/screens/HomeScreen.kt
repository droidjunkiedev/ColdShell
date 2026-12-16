package com.droidjunkie.multitool.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HideImage
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Palette
import androidx.compose.runtime.rememberCoroutineScope
import com.droidjunkie.multitool.R
import com.droidjunkie.multitool.core.CatcherStateManager
import com.droidjunkie.multitool.core.DeviceHardwareProfile
import com.droidjunkie.multitool.core.FileOpsManager
import com.droidjunkie.multitool.core.HomeTelemetryPoller
import com.droidjunkie.multitool.core.SetupChecklistStore
import com.droidjunkie.multitool.core.StorageManager
import com.droidjunkie.multitool.core.VaultSemanticIndexer
import kotlinx.coroutines.launch
import com.droidjunkie.multitool.data.AppPreferences
import com.droidjunkie.multitool.data.BentoTileConfig
import com.droidjunkie.multitool.data.BentoTileId
import com.droidjunkie.multitool.data.MultiToolDatabase
import com.droidjunkie.multitool.data.PreferencesManager
import com.droidjunkie.multitool.data.ToolDestination
import com.droidjunkie.multitool.ui.home.SiliconHeroBanner
import com.topjohnwu.superuser.Shell
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pixel UI / Material 3 Expressive borderless stepped tonal Bento tile modifier:
 * - Single-tap opens immediately with subtle tactile press scale (0.97f).
 * - Long-press drag lifts to 1.04f with primary ring glow.
 * - Resting state uses pure 0.75dp white-6% hairline (zero neon border clutter).
 */
fun Modifier.bentoTileModifier(
    isDragging: Boolean = false,
    onTap: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val primary = MaterialTheme.colorScheme.primary

    LaunchedEffect(pressed) {
        if (pressed) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val targetScale = when {
        isDragging -> 1.04f
        pressed -> 0.96f
        else -> 1f
    }
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "pixel_bento_scale"
    )

    val shape = RoundedCornerShape(22.dp)
    val hairline = if (isDragging) primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(shape)
        .border(
            width = if (isDragging) 1.8.dp else 1.dp,
            color = hairline,
            shape = shape
        )
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onTap
        )
}

data class CommandPaletteShortcut(
    val id: String,
    val title: String,
    val subtitle: String,
    val keywords: List<String>,
    val destination: ToolDestination,
    val subTab: Int? = null
)

internal object CommandPaletteRegistry {
    val shortcuts: List<CommandPaletteShortcut> = listOf(
        CommandPaletteShortcut("exif", "Media Scrubber & Redact", "Strip EXIF, finger-paint blur & Ed25519 .djproof", listOf("exif", "scrub", "redact", "blur", "notary", "watermark", "metadata"), ToolDestination.MEDIA_SCRUBBER),
        CommandPaletteShortcut("adb", "Network, Cellular & ADB Lab", "5G NR/LTE bands, Wireless ADB, OTG & Terminal", listOf("adb", "cellular", "5g", "lte", "wifi", "vpn", "wireless", "usb", "otg", "lan", "drop"), ToolDestination.NETWORK_DEV_LAB),
        CommandPaletteShortcut("terminal", "Sandboxed Local Terminal", "Run shell scripts & APK tracker/.so forensics", listOf("terminal", "shell", "bash", "script", "apk", "forensics", "tracker"), ToolDestination.NETWORK_DEV_LAB),
        CommandPaletteShortcut("fft", "CPU, Display, FFT & Sensors", "120Hz jitter, audio FFT spectrum, barometer & Geiger", listOf("fft", "cpu", "thermal", "battery", "display", "120hz", "sensor", "gamepad", "hud", "camera", "ruler", "barometer"), ToolDestination.HARDWARE_SENSORS),
        CommandPaletteShortcut("totp", "Privacy, 2FA & Crypto Vault", "Offline TOTP 2FA, Password/Seed Vault, Stego PNG, JWT", listOf("totp", "2fa", "password", "seed", "crypto", "ed25519", "rsa", "stego", "jwt", "base64", "hash"), ToolDestination.PRIVACY_TEXT_LAB),
        CommandPaletteShortcut("obd", "Field Reference & OBD-II", "P0xxx codes, 12V wire drop, gear RPM, solar, knots, radio", listOf("obd", "p0", "morse", "nato", "resistor", "12v", "solar", "knot", "first aid", "gmrs", "frs", "noaa"), ToolDestination.FIELD_REFERENCE),
        CommandPaletteShortcut("shred", "Storage & File Explorer", "Browse files, 3-Pass Shredder, AES archive, UFS bench", listOf("shred", "file", "explorer", "storage", "zip", "duplicate", "ufs", "benchmark", "pdf"), ToolDestination.SYSTEM_FILES, subTab = 0),
        CommandPaletteShortcut("reader", "Media & File Reader", "Offline video/audio player, 8× EXIF viewer, code & CSV", listOf("video", "audio", "player", "reader", "csv", "code", "json", "xml", "image"), ToolDestination.MEDIA_FILE_READER),
        CommandPaletteShortcut("receipt", "Receipts, OCR & Manuals", "ML Kit receipt scanner, PDF merger & Reference Q&A", listOf("receipt", "ocr", "scan", "manual", "bundle", "barcode"), ToolDestination.RECEIPTS_DOCS),
        CommandPaletteShortcut("cleanlink", "CleanLink & Optical QR", "Strip tracking params & animated QR air-gap transfer", listOf("link", "url", "qr", "tracker", "optical", "vcard"), ToolDestination.CLEANLINK_QR),
        CommandPaletteShortcut("catcher", "Alert Catcher & Macros", "Dismissed notifications, spam leaderboard & text macros", listOf("alert", "notification", "clip", "clipboard", "macro", "spam", "otp"), ToolDestination.ALERT_CLIP_CATCHER),
        CommandPaletteShortcut("acoustic", "Acoustic & Voice Bench", "165Hz speaker eject, pitch tuner, noise synth & FSK modem", listOf("speaker", "tuner", "pitch", "noise", "pink", "brown", "fsk", "voice", "mic"), ToolDestination.ACOUSTIC_VOICE_BENCH),
        CommandPaletteShortcut("gps", "Pocket Field & Off-Grid Mesh", "GNSS waypoints, AES-GCM mesh, sun/moon compass & tamper", listOf("gps", "gnss", "compass", "mesh", "sun", "moon", "pedometer", "tamper", "siren"), ToolDestination.GPS_COMPASS),
        CommandPaletteShortcut("root", "Root & Kernel Workbench", "Boot partition backup/flash, sysctl, debloater & dmesg", listOf("root", "magisk", "kernelsu", "sysctl", "debloat", "hosts", "dmesg", "kernel"), ToolDestination.ROOT_WORKBENCH),
        CommandPaletteShortcut("tensor", "Pixel & Tensor Lab", "Tensor clusters, AICore reclaimer, Shannon modem & HBM", listOf("tensor", "pixel", "aicore", "shannon", "hbm", "cycle"), ToolDestination.PIXEL_TENSOR_LAB),
        CommandPaletteShortcut("logcat", "Diagnostics, Logs & Report", "Crash flight recorder, live logcat & SoC diagnostic copy", listOf("logcat", "crash", "diagnostic", "log", "bug"), ToolDestination.SETTINGS_SECURITY_HUB, subTab = 4),
        CommandPaletteShortcut("backup", "Encrypted .djvault Backup", "AES-256-GCM offline backup & selective vault restore", listOf("backup", "restore", "djvault", "export", "import"), ToolDestination.SETTINGS_SECURITY_HUB, subTab = 2),
        CommandPaletteShortcut("theme", "Customization Studio", "OLED surface, RGB accent, 120Hz lock, language & icons", listOf("theme", "rgb", "oled", "language", "icon", "tile", "layout"), ToolDestination.CUSTOMIZATION_STUDIO, subTab = 0)
    )

    fun match(query: String, isTensor: Boolean): List<CommandPaletteShortcut> {
        val q = query.trim().lowercase(Locale.US)
        if (q.length < 2) return emptyList()
        return shortcuts
            .filter { sc -> sc.destination != ToolDestination.PIXEL_TENSOR_LAB || isTensor }
            .filter { sc ->
                sc.title.lowercase(Locale.US).contains(q) ||
                    sc.keywords.any { kw -> kw.contains(q) || q.contains(kw) }
            }
            .take(4)
    }
}

private sealed interface BentoRowItem {
    val key: String
    val contentType: String

    data class Wide(val tile: BentoTileConfig) : BentoRowItem {
        override val key: String = "wide_${tile.id.name}"
        override val contentType: String = "wide"
    }

    data class PairRow(val left: BentoTileConfig, val right: BentoTileConfig?) : BentoRowItem {
        override val key: String = "pair_${left.id.name}_${right?.id?.name ?: "empty"}"
        override val contentType: String = "pair"
    }
}

@Composable
fun HomeScreen(
    database: MultiToolDatabase,
    preferencesManager: PreferencesManager,
    preferences: AppPreferences,
    hardwareProfile: DeviceHardwareProfile,
    isDecoyMode: Boolean,
    onDraggingTileChanged: (Boolean) -> Unit,
    onNavigate: (ToolDestination) -> Unit,
    onOpenSystemFilesTab: (Int) -> Unit,
    onOpenHardwareTab: (Int) -> Unit,
    onQuickScanReceipt: () -> Unit,
    onOpenSettingsTab: (Int) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val hasDismissedChecklist by remember(context) {
        SetupChecklistStore.observeDismissed(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    var hasStorageAccess by remember { mutableStateOf(FileOpsManager.hasAllFilesAccess()) }
    var hasNotifAccess by remember { mutableStateOf(CatcherStateManager.isSystemPermissionGranted(context)) }

    // Background-safe off-main-thread telemetry polling (paused automatically on ON_PAUSE)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        CatcherStateManager.syncState(context)
        hasStorageAccess = FileOpsManager.hasAllFilesAccess()
        hasNotifAccess = CatcherStateManager.isSystemPermissionGranted(context)
        HomeTelemetryPoller.start(context)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        HomeTelemetryPoller.stop()
    }
    DisposableEffect(Unit) {
        HomeTelemetryPoller.start(context)
        onDispose { onDraggingTileChanged(false) }
    }

    // Room flows for semantic search, smart strip, and counts
    val receipts by remember(database) { database.receiptDao().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val docs by remember(database) { database.referenceDocDao().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val links by remember(database) { database.sanitizedLinkDao().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val totps by remember(database) { database.totpAccountDao().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val passwords by remember(database) { database.passwordVaultDao().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val notifications by remember(database) { database.notificationLogDao().observeAll() }.collectAsStateWithLifecycle(emptyList())
    val intervals by remember(database) { database.intervalTimerDao().observeAll() }.collectAsStateWithLifecycle(emptyList())

    var searchQuery by remember { mutableStateOf("") }
    val toolQuickHits = remember(searchQuery, hardwareProfile.isGoogleTensor) {
        CommandPaletteRegistry.match(searchQuery, hardwareProfile.isGoogleTensor)
    }
    val searchHits = remember(searchQuery, receipts, docs, links, totps, passwords, isDecoyMode) {
        if (searchQuery.isBlank()) {
            emptyList()
        } else {
            VaultSemanticIndexer.searchVault(
                query = searchQuery,
                receipts = if (isDecoyMode) emptyList() else receipts,
                docs = if (isDecoyMode) emptyList() else docs,
                links = if (isDecoyMode) emptyList() else links,
                totps = if (isDecoyMode) emptyList() else totps,
                passwords = if (isDecoyMode) emptyList() else passwords
            )
        }
    }

    val expiringReceipt = remember(receipts, isDecoyMode) {
        if (isDecoyMode) null else {
            val now = System.currentTimeMillis()
            receipts.firstOrNull { r ->
                val daysElapsed = ((now - r.timestamp) / 86_400_000L).toInt()
                (r.returnWindowDays - daysElapsed) in 0..5
            }
        }
    }

    // Drag-and-drop tile swap state (lifts dragging flag to lock Navigation Drawer)
    var draggingTileId by remember { mutableStateOf<BentoTileId?>(null) }
    var dragTranslation by remember { mutableStateOf(Offset.Zero) }
    val tileBounds = remember { mutableStateMapOf<BentoTileId, Rect>() }

    val visibleTiles = remember(preferences.bentoTiles, preferences.hiddenToolIds, hardwareProfile.isGoogleTensor) {
        preferences.bentoTiles.filter { cfg ->
            cfg.visible &&
                cfg.id.linkedDestination.id !in preferences.hiddenToolIds &&
                (cfg.id != BentoTileId.PIXEL_TENSOR || hardwareProfile.isGoogleTensor)
        }
    }

    val bentoRows = remember(visibleTiles) {
        val rows = mutableListOf<BentoRowItem>()
        var idx = 0
        while (idx < visibleTiles.size) {
            val cur = visibleTiles[idx]
            if (cur.wide) {
                rows += BentoRowItem.Wide(cur)
                idx++
            } else {
                val next = visibleTiles.getOrNull(idx + 1)?.takeIf { !it.wide }
                rows += BentoRowItem.PairRow(cur, next)
                idx += if (next != null) 2 else 1
            }
        }
        rows
    }

    fun swapTiles(from: BentoTileId, to: BentoTileId) {
        if (from == to) return
        preferencesManager.update { prefs ->
            val list = prefs.bentoTiles.toMutableList()
            val fromIdx = list.indexOfFirst { it.id == from }
            val toIdx = list.indexOfFirst { it.id == to }
            if (fromIdx >= 0 && toIdx >= 0) {
                val tmp = list[fromIdx]
                list[fromIdx] = list[toIdx]
                list[toIdx] = tmp
            }
            prefs.copy(bentoTiles = list)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Full CircleShape Pill Universal Command Palette Search Bar
        item(key = "command_palette", contentType = "search") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.06f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                stringResource(R.string.search_vault_placeholder),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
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

                // Tool Quick-Launch Cards surfaced ABOVE vault/math/OBD hits
                AnimatedVisibility(visible = toolQuickHits.isNotEmpty() || searchHits.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.06f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (toolQuickHits.isNotEmpty()) {
                                Text(
                                    "Quick-Launch Tools",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                                toolQuickHits.forEach { sc ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainer)
                                            .clickable {
                                                searchQuery = ""
                                                when {
                                                    sc.destination == ToolDestination.SYSTEM_FILES && sc.subTab != null ->
                                                        onOpenSystemFilesTab(sc.subTab)
                                                    sc.destination == ToolDestination.SETTINGS_SECURITY_HUB && sc.subTab != null ->
                                                        onOpenSettingsTab(sc.subTab)
                                                    else -> onNavigate(sc.destination)
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(sc.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(sc.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)) {
                                            Text(
                                                "Open",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            if (searchHits.isNotEmpty()) {
                                if (toolQuickHits.isNotEmpty()) {
                                    Text(
                                        "Vault & Inline Results",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                    )
                                }
                                searchHits.take(5).forEach { hit ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainer)
                                            .clickable {
                                                when (hit.sourceKind) {
                                                    "RECEIPT", "DOC" -> onNavigate(ToolDestination.RECEIPTS_DOCS)
                                                    "LINK" -> onNavigate(ToolDestination.CLEANLINK_QR)
                                                    "TOTP", "PASSWORD" -> onNavigate(ToolDestination.PRIVACY_TEXT_LAB)
                                                    "OBD" -> onNavigate(ToolDestination.FIELD_REFERENCE)
                                                    else -> onShowMessage(hit.title)
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(hit.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(hit.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
                                            Text(
                                                hit.category,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Device & Silicon Hero Banner (24.dp radius, gradient hairline, live telemetry strip)
        item(key = "silicon_hero_banner", contentType = "hero_banner") {
            val isRootGranted = remember { runCatching { Shell.isAppGrantedRoot() == true }.getOrDefault(false) }
            SiliconHeroBanner(
                hardwareProfile = hardwareProfile,
                biometricLockEnabled = preferences.biometricLockEnabled,
                isRooted = isRootGranted,
                onClickSecurity = { onOpenSettingsTab(0) },
                onClickHardware = { onOpenHardwareTab(0) }
            )
        }

        // 2b. Dismissible First-Boot Quick Setup Checklist (persisted in DataStore)
        if (!hasDismissedChecklist) {
            item(key = "quick_setup_checklist", contentType = "setup_checklist") {
                QuickSetupChecklistCard(
                    hasStorageAccess = hasStorageAccess,
                    hasNotifAccess = hasNotifAccess,
                    onOpenStorage = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !hasStorageAccess) {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                        Uri.parse("package:${context.packageName}")
                                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                )
                            }.onFailure { onOpenSystemFilesTab(0) }
                        } else {
                            onOpenSystemFilesTab(0)
                        }
                    },
                    onOpenNotifications = { onNavigate(ToolDestination.ALERT_CLIP_CATCHER) },
                    onOpenCustomize = { onNavigate(ToolDestination.CUSTOMIZATION_STUDIO) },
                    onDismiss = {
                        scope.launch { SetupChecklistStore.setDismissed(context, true) }
                    }
                )
            }
        }

        // 3. Contextual Smart Action Strip (expiring receipt return window)
        if (expiringReceipt != null) {
            item(key = "smart_strip", contentType = "smart_strip") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.06f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Return Window Ending Soon",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "${expiringReceipt.merchant} • ${expiringReceipt.currency}${String.format(Locale.US, "%.2f", expiringReceipt.totalAmount)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onNavigate(ToolDestination.RECEIPTS_DOCS) }) {
                            Text("Review")
                        }
                    }
                }
            }
        }

        // 4. Stutter-Free Borderless Stepped Tonal Bento Grid (Single-tap open, Long-press drag swap)
        items(
            items = bentoRows,
            key = { it.key },
            contentType = { it.contentType }
        ) { rowItem ->
            @Composable
            fun RenderTile(cfg: BentoTileConfig, modifier: Modifier) {
                val isDragging = draggingTileId == cfg.id
                Box(
                    modifier = modifier
                        .zIndex(if (isDragging) 20f else 0f)
                        .graphicsLayer {
                            if (isDragging) {
                                translationX = dragTranslation.x
                                translationY = dragTranslation.y
                            }
                        }
                        .onGloballyPositioned { coords ->
                            tileBounds[cfg.id] = coords.boundsInRoot()
                        }
                        .pointerInput(cfg.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    draggingTileId = cfg.id
                                    dragTranslation = Offset.Zero
                                    onDraggingTileChanged(true)
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDragEnd = {
                                    val dragged = draggingTileId
                                    val originBounds = dragged?.let { tileBounds[it] }
                                    if (dragged != null && originBounds != null) {
                                        val dropCenter = originBounds.center + dragTranslation
                                        val targetEntry = tileBounds.entries.firstOrNull { (id, rect) ->
                                            id != dragged && rect.contains(dropCenter)
                                        }
                                        if (targetEntry != null) {
                                            swapTiles(dragged, targetEntry.key)
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onShowMessage("Swapped ${dragged.title} ↔ ${targetEntry.key.title}")
                                        }
                                    }
                                    draggingTileId = null
                                    dragTranslation = Offset.Zero
                                    onDraggingTileChanged(false)
                                },
                                onDragCancel = {
                                    draggingTileId = null
                                    dragTranslation = Offset.Zero
                                    onDraggingTileChanged(false)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragTranslation += dragAmount
                                }
                            )
                        }
                ) {
                    BentoTileCard(
                        cfg = cfg,
                        isDragging = isDragging,
                        isDecoyMode = isDecoyMode,
                        caughtCount = if (isDecoyMode) 0 else notifications.size,
                        intervalsCount = intervals.size,
                        onNavigate = onNavigate,
                        onOpenSystemFilesTab = onOpenSystemFilesTab,
                        onOpenHardwareTab = onOpenHardwareTab,
                        onQuickScanReceipt = onQuickScanReceipt
                    )
                }
            }

            when (rowItem) {
                is BentoRowItem.Wide -> {
                    RenderTile(rowItem.tile, Modifier.fillMaxWidth())
                }

                is BentoRowItem.PairRow -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RenderTile(rowItem.left, Modifier.weight(1f))
                        if (rowItem.right != null) {
                            RenderTile(rowItem.right, Modifier.weight(1f))
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        item(key = "bottom_pad", contentType = "spacer") {
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun CompactPixelStatusStrip(
    hardwareProfile: DeviceHardwareProfile,
    biometricLockEnabled: Boolean,
    onClickSecurity: () -> Unit
) {
    val telemetry by HomeTelemetryPoller.state.collectAsStateWithLifecycle()
    val freeStr = if (telemetry.storage.freeBytes > 0L) {
        StorageManager.formatBytes(telemetry.storage.freeBytes)
    } else {
        "..."
    }
    val hzLabel = "${hardwareProfile.maxRefreshRateHz.roundToInt()}Hz"
    val primary = MaterialTheme.colorScheme.primary

    Surface(
        onClick = onClickSecurity,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.06f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(primary)
                )
                val prefix = if (hardwareProfile.isGrapheneOS) "GrapheneOS • Hardened" else "Offline Vault"
                Text(
                    text = "$prefix • ${hardwareProfile.socFamily.displayName} • $hzLabel • $freeStr",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (biometricLockEnabled) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "Vault Lock Active",
                    tint = primary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun BentoTileCard(
    cfg: BentoTileConfig,
    isDragging: Boolean,
    isDecoyMode: Boolean,
    caughtCount: Int,
    intervalsCount: Int,
    onNavigate: (ToolDestination) -> Unit,
    onOpenSystemFilesTab: (Int) -> Unit,
    onOpenHardwareTab: (Int) -> Unit,
    onQuickScanReceipt: () -> Unit
) {
    when (cfg.id) {
        BentoTileId.STORAGE_EXPLORER -> StorageExplorerTile(
            wide = cfg.wide,
            isDragging = isDragging,
            onOpen = { onOpenSystemFilesTab(0) }
        )

        BentoTileId.ALERT_CATCHER -> AlertCatcherLiveTile(
            wide = cfg.wide,
            isDragging = isDragging,
            caughtCount = caughtCount,
            onOpen = { onNavigate(ToolDestination.ALERT_CLIP_CATCHER) }
        )

        BentoTileId.BATTERY_THERMAL -> BatteryThermalLiveTile(
            wide = cfg.wide,
            isDragging = isDragging,
            onOpen = { onOpenHardwareTab(0) }
        )

        BentoTileId.CPU_WIFI_VPN -> CpuWifiLiveTile(
            wide = cfg.wide,
            isDragging = isDragging,
            onOpen = { onOpenHardwareTab(1) }
        )

        BentoTileId.SCAN_RECEIPT -> PixelNavBentoTile(
            title = "Receipts & Docs",
            subtitle = if (isDecoyMode) "Offline Vault" else "OCR • PDF • Q&A",
            icon = Icons.AutoMirrored.Filled.ReceiptLong,
            wide = cfg.wide,
            isDragging = isDragging,
            onTap = onQuickScanReceipt
        )

        BentoTileId.MEDIA_READER -> PixelNavBentoTile(
            title = "Media & File Reader",
            subtitle = "Video • Audio • EXIF • Code",
            icon = Icons.Filled.PlayCircle,
            wide = cfg.wide,
            isDragging = isDragging,
            onTap = { onNavigate(ToolDestination.MEDIA_FILE_READER) }
        )

        BentoTileId.PDF_READER -> PixelNavBentoTile(
            title = "PDF Reader",
            subtitle = "OLED Dark • Extract",
            icon = Icons.Filled.PictureAsPdf,
            wide = cfg.wide,
            isDragging = isDragging,
            onTap = { onOpenSystemFilesTab(1) }
        )

        BentoTileId.CLEANLINK_QR -> PixelNavBentoTile(
            title = "CleanLink & QR",
            subtitle = "Trackers • Optical QR",
            icon = Icons.Filled.Link,
            wide = cfg.wide,
            isDragging = isDragging,
            onTap = { onNavigate(ToolDestination.CLEANLINK_QR) }
        )

        BentoTileId.SCRUB_MEDIA -> PixelNavBentoTile(
            title = "Media Scrubber",
            subtitle = "Blur • EXIF • Notary",
            icon = Icons.Filled.Shield,
            wide = cfg.wide,
            isDragging = isDragging,
            onTap = { onNavigate(ToolDestination.MEDIA_SCRUBBER) }
        )

        BentoTileId.PRIVACY_TEXT -> PixelNavBentoTile(
            title = "Privacy, 2FA & Crypto",
            subtitle = "TOTP • Seeds • Stego",
            icon = Icons.Filled.HideImage,
            wide = cfg.wide,
            isDragging = isDragging,
            onTap = { onNavigate(ToolDestination.PRIVACY_TEXT_LAB) }
        )

        BentoTileId.HARDWARE_FFT -> PixelNavBentoTile(
            title = "CPU, Display & Sensors",
            subtitle = "Camera2 • FFT • HUD",
            icon = Icons.Filled.DeveloperBoard,
            wide = cfg.wide,
            isDragging = isDragging,
            onTap = { onOpenHardwareTab(2) }
        )

        BentoTileId.NETWORK_DEV -> PixelNavBentoTile(
            title = "Network & Cellular Lab",
            subtitle = "5G Bands • ADB • Shell",
            icon = Icons.Filled.Router,
            wide = cfg.wide,
            isDragging = isDragging,
            onTap = { onNavigate(ToolDestination.NETWORK_DEV_LAB) }
        )

        BentoTileId.PIXEL_TENSOR -> PixelNavBentoTile(
            title = "Pixel & Tensor Lab",
            subtitle = "Clusters • AICore • HBM",
            icon = Icons.Filled.Memory,
            wide = cfg.wide,
            isDragging = isDragging,
            onTap = { onNavigate(ToolDestination.PIXEL_TENSOR_LAB) }
        )

        BentoTileId.ROOT_WORKBENCH -> PixelNavBentoTile(
            title = "Root & Boot Workbench",
            subtitle = "Modules • Flash • Reboot",
            icon = Icons.Filled.Terminal,
            wide = cfg.wide,
            isDragging = isDragging,
            onTap = { onNavigate(ToolDestination.ROOT_WORKBENCH) }
        )

        BentoTileId.SPEAKER_VOICE -> PixelNavBentoTile(
            title = "Acoustic & Voice Bench",
            subtitle = "Tuner • Noise • FSK",
            icon = Icons.Filled.GraphicEq,
            wide = cfg.wide,
            isDragging = isDragging,
            onTap = { onNavigate(ToolDestination.ACOUSTIC_VOICE_BENCH) }
        )

        BentoTileId.GPS_FIELD -> PixelNavBentoTile(
            title = "Pocket Field Tools",
            subtitle = "GNSS • Mesh • OBD-II",
            icon = Icons.Filled.Explore,
            wide = cfg.wide,
            isDragging = isDragging,
            onTap = { onNavigate(ToolDestination.GPS_COMPASS) }
        )

        BentoTileId.INTERVALS -> PixelNavBentoTile(
            title = "Intervals & Bench",
            subtitle = "$intervalsCount active timers",
            icon = Icons.Filled.Timer,
            wide = cfg.wide,
            isDragging = isDragging,
            onTap = { onNavigate(ToolDestination.INTERVALS_BENCH) }
        )

        BentoTileId.TORCH_SOS -> PixelNavBentoTile(
            title = "Torch & Beacon",
            subtitle = "Flashlight • Morse SOS",
            icon = Icons.Filled.FlashlightOn,
            wide = cfg.wide,
            isDragging = isDragging,
            onTap = { onNavigate(ToolDestination.TORCH_BEACON) }
        )
    }
}

@Composable
private fun StorageExplorerTile(
    wide: Boolean,
    isDragging: Boolean,
    onOpen: () -> Unit
) {
    val telemetry by HomeTelemetryPoller.state.collectAsStateWithLifecycle()
    val stats = telemetry.storage
    val usedFraction = if (stats.totalBytes > 0L) (stats.usedBytes.toFloat() / stats.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    val animProgress by animateFloatAsState(targetValue = usedFraction, label = "storage_bar")
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceContainerHighest

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .height(if (wide) 120.dp else 132.dp)
            .bentoTileModifier(isDragging = isDragging, onTap = onOpen)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PixelIconBadge(icon = Icons.Filled.FolderOpen, tint = primary)
                    Column {
                        Text("Storage & File Explorer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (stats.totalBytes > 0L) "${StorageManager.formatBytes(stats.usedBytes)} / ${StorageManager.formatBytes(stats.totalBytes)}" else "Scanning storage…",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = if (stats.totalBytes > 0L) StorageManager.formatBytes(stats.freeBytes) else "—",
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    color = primary,
                    fontWeight = FontWeight.Bold
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
            ) {
                drawRoundRect(color = track, cornerRadius = CornerRadius(12f, 12f), size = size)
                drawRoundRect(color = primary, cornerRadius = CornerRadius(12f, 12f), size = Size(size.width * animProgress, size.height))
            }
        }
    }
}

@Composable
private fun AlertCatcherLiveTile(
    wide: Boolean,
    isDragging: Boolean,
    caughtCount: Int,
    onOpen: () -> Unit
) {
    val armed by CatcherStateManager.armedFlow.collectAsStateWithLifecycle()
    val dotColor = if (armed) MaterialTheme.colorScheme.primary else Color(0xFFF59E0B)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .height(if (wide) 118.dp else 132.dp)
            .bentoTileModifier(isDragging = isDragging, onTap = onOpen)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PixelIconBadge(icon = Icons.Filled.Notifications, tint = dotColor)
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Column {
                Text(
                    text = if (armed) "$caughtCount" else "Paused",
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = dotColor
                )
                Text("Alert & Clip Catcher", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun BatteryThermalLiveTile(
    wide: Boolean,
    isDragging: Boolean,
    onOpen: () -> Unit
) {
    val telemetry by HomeTelemetryPoller.state.collectAsStateWithLifecycle()
    val batt = telemetry.battery
    val history = telemetry.currentHistory
    val primary = MaterialTheme.colorScheme.primary

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .height(if (wide) 118.dp else 132.dp)
            .bentoTileModifier(isDragging = isDragging, onTap = onOpen)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PixelIconBadge(icon = Icons.Filled.BatteryChargingFull, tint = primary)
                Text(
                    text = "${batt.levelPercent}%",
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = primary
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
            ) {
                if (history.size >= 2) {
                    val maxAbs = history.maxOf { abs(it) }.coerceAtLeast(100f)
                    val path = Path()
                    val stepX = size.width / (history.size - 1).coerceAtLeast(1)
                    history.forEachIndexed { i, v ->
                        val norm = (abs(v) / maxAbs).coerceIn(0f, 1f)
                        val x = i * stepX
                        val y = size.height * (1f - norm * 0.85f) - 2f
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(path, color = primary, style = Stroke(width = 3.2f, cap = StrokeCap.Round))
                }
            }

            Column {
                Text("Battery & Thermal", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(
                    text = String.format(Locale.US, "%.1f°C • %d mA", batt.tempCelsius, batt.currentMa.toInt()),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CpuWifiLiveTile(
    wide: Boolean,
    isDragging: Boolean,
    onOpen: () -> Unit
) {
    val telemetry by HomeTelemetryPoller.state.collectAsStateWithLifecycle()
    val wifi = telemetry.wifiVpn
    val primary = MaterialTheme.colorScheme.primary

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .height(if (wide) 118.dp else 132.dp)
            .bentoTileModifier(isDragging = isDragging, onTap = onOpen)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PixelIconBadge(icon = Icons.Filled.Speed, tint = primary)
                Text(
                    text = if (wifi.vpnActive) "VPN" else wifi.bandLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = primary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            Column {
                Text(
                    text = if (telemetry.topCpuMhz > 0) "${telemetry.topCpuMhz} MHz" else "Kernel Protected",
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "RAM ${telemetry.usedRamMb}/${telemetry.totalRamMb} MB",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PixelNavBentoTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    wide: Boolean,
    isDragging: Boolean,
    onTap: () -> Unit
) {
    val showGuides = LocalShowFeatureGuides.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .height(if (wide) 108.dp else 124.dp)
            .bentoTileModifier(isDragging = isDragging, onTap = onTap)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            PixelIconBadge(icon = icon, tint = MaterialTheme.colorScheme.primary)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                AnimatedVisibility(visible = showGuides) {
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
}

@Composable
private fun QuickSetupChecklistCard(
    hasStorageAccess: Boolean,
    hasNotifAccess: Boolean,
    onOpenStorage: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenCustomize: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.06f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Quick Setup", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Optional local permissions & display preferences",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    onClick = onDismiss,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Text(
                        text = "Dismiss",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            QuickSetupRow(
                icon = Icons.Filled.FolderOpen,
                title = "Storage & Media Access",
                subtitle = if (hasStorageAccess) "Granted for File Explorer & Media Scrubber" else "Required for full File Explorer browsing",
                completed = hasStorageAccess,
                onClick = onOpenStorage
            )
            QuickSetupRow(
                icon = Icons.Filled.Notifications,
                title = "Notification Listener Access",
                subtitle = if (hasNotifAccess) "Enabled for Alert & Clip Catcher" else "Tap to grant (+ sideload Restricted Settings guide)",
                completed = hasNotifAccess,
                onClick = onOpenNotifications
            )
            QuickSetupRow(
                icon = Icons.Filled.Palette,
                title = "Display & Accent Preferences",
                subtitle = "120Hz lock, OLED theme, RGB accent & layout",
                completed = false,
                onClick = onOpenCustomize
            )
        }
    }
}

@Composable
private fun QuickSetupRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    completed: Boolean,
    onClick: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (completed) Icons.Filled.CheckCircle else icon,
            contentDescription = null,
            tint = if (completed) primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}
