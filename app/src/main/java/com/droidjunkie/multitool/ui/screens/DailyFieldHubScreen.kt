package com.droidjunkie.multitool.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HideImage
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.droidjunkie.multitool.core.ExifScrubber
import com.droidjunkie.multitool.core.HomeTelemetryPoller
import com.droidjunkie.multitool.core.StorageManager
import com.droidjunkie.multitool.data.MultiToolDatabase
import com.droidjunkie.multitool.data.ToolDestination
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun DailyFieldHubScreen(
    onNavigate: (ToolDestination) -> Unit,
    onSearchNavigate: (GlobalToolSearchEntry) -> Unit = { hit -> onNavigate(hit.destination) }
) {
    val context = LocalContext.current
    val db = remember(context) { MultiToolDatabase.getInstance(context) }
    val telemetry by HomeTelemetryPoller.state.collectAsStateWithLifecycle()

    val notifications by remember(db) { db.notificationLogDao().observeAll() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val intervals by remember(db) { db.intervalTimerDao().observeAll() }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var scrubbedCount by remember { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) {
        scrubbedCount = withContext(Dispatchers.IO) {
            runCatching { ExifScrubber.listCleanedFiles(context).size }.getOrDefault(0)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        HomeTelemetryPoller.start(context)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        HomeTelemetryPoller.stop()
    }
    DisposableEffect(Unit) {
        HomeTelemetryPoller.start(context)
        onDispose { }
    }

    val freeStorageLabel = if (telemetry.storage.freeBytes > 0L) {
        StorageManager.formatBytes(telemetry.storage.freeBytes)
    } else {
        "—"
    }
    val searchHits = remember(searchQuery) { GlobalToolSearchRegistry.search(searchQuery) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "daily_global_search") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PixelGlobalSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search EXIF, CleanLink, DNS, cache, PDF…"
                )
                AnimatedVisibility(visible = searchHits.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        searchHits.forEach { hit ->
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
                    }
                }
            }
        }

        // 2x2 Flat Tonal Quick-Status Pills (matches System & Lab pixel-for-pixel)
        item(key = "daily_status_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PixelTelemetryPill(
                        label = "Storage",
                        value = freeStorageLabel,
                        accentColor = ElectricCyan,
                        icon = Icons.Filled.Storage,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(ToolDestination.SYSTEM_FILES) }
                    )
                    PixelTelemetryPill(
                        label = "Scrubbed",
                        value = "$scrubbedCount clean",
                        accentColor = PixelEmerald,
                        icon = Icons.Filled.HideImage,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(ToolDestination.MEDIA_SCRUBBER) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PixelTelemetryPill(
                        label = "Alerts",
                        value = "${notifications.size} logged",
                        accentColor = PixelAmber,
                        icon = Icons.Filled.Notifications,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(ToolDestination.ALERT_CLIP_CATCHER) }
                    )
                    PixelTelemetryPill(
                        label = "Intervals",
                        value = "${intervals.size} active",
                        accentColor = PixelPurple,
                        icon = Icons.Filled.Timer,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(ToolDestination.INTERVALS_BENCH) }
                    )
                }
            }
        }

        // Section: Privacy & Utility
        item(key = "sec_privacy_utility_header") {
            PixelSectionHeader(
                title = "Privacy & Utility",
                pillText = "Local Only",
                pillColor = PixelEmerald
            )
        }

        item(key = "row_cleanlink") {
            PixelFlatToolRow(
                title = "CleanLink",
                subtitle = "Strip tracking parameters from URLs",
                icon = Icons.Filled.Link,
                badgeColor = PixelBlue,
                onClick = { onNavigate(ToolDestination.CLEANLINK_QR) }
            )
        }
        item(key = "row_exif_strip") {
            PixelFlatToolRow(
                title = "EXIF Strip",
                subtitle = "Remove location & camera metadata offline",
                icon = Icons.Filled.HideImage,
                badgeColor = PixelEmerald,
                onClick = { onNavigate(ToolDestination.MEDIA_SCRUBBER) }
            )
        }
        item(key = "row_qr_generator") {
            PixelFlatToolRow(
                title = "QR Generator",
                subtitle = "Create local QR codes with zero tracking",
                icon = Icons.Filled.QrCode2,
                badgeColor = PixelTeal,
                onClick = { onNavigate(ToolDestination.CLEANLINK_QR) }
            )
        }
        item(key = "row_notif_catcher") {
            PixelFlatToolRow(
                title = "Notification Catcher",
                subtitle = "Private history for dismissed alerts",
                icon = Icons.Filled.Notifications,
                badgeColor = PixelAmber,
                onClick = { onNavigate(ToolDestination.ALERT_CLIP_CATCHER) }
            )
        }

        // Section: Records & Field
        item(key = "sec_records_field_header") {
            PixelSectionHeader(title = "Records & Field")
        }

        item(key = "row_receipts_vault") {
            PixelFlatToolRow(
                title = "Receipts Vault",
                subtitle = "Offline receipt parser & warranty tracker",
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                badgeColor = PixelPurple,
                onClick = { onNavigate(ToolDestination.RECEIPTS_DOCS) }
            )
        }
        item(key = "row_intervals") {
            PixelFlatToolRow(
                title = "Intervals",
                subtitle = "Maintenance reminders & recurring timers",
                icon = Icons.Filled.Timer,
                badgeColor = PixelOrange,
                onClick = { onNavigate(ToolDestination.INTERVALS_BENCH) }
            )
        }
        item(key = "row_files_media") {
            PixelFlatToolRow(
                title = "Files & Media",
                subtitle = "Local gallery, PDF viewer & temp cache",
                icon = Icons.Filled.FolderOpen,
                badgeColor = ElectricCyan,
                onClick = { onNavigate(ToolDestination.SYSTEM_FILES) }
            )
        }
        item(key = "row_2fa_crypto") {
            PixelFlatToolRow(
                title = "2FA & Crypto Vault",
                subtitle = "Offline TOTP codes & local encryption",
                icon = Icons.Filled.Key,
                badgeColor = PixelIndigo,
                onClick = { onNavigate(ToolDestination.PRIVACY_TEXT_LAB) }
            )
        }
        item(key = "row_field_kit") {
            PixelFlatToolRow(
                title = "Pocket Field & Torch",
                subtitle = "Compass, bubble level, dB & Morse beacon",
                icon = Icons.Filled.Explore,
                badgeColor = PixelRose,
                onClick = { onNavigate(ToolDestination.GPS_COMPASS) }
            )
        }

        item { Spacer(Modifier.height(14.dp)) }
    }
}
