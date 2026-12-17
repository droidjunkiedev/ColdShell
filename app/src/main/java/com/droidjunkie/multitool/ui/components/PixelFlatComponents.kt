package com.droidjunkie.multitool.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidjunkie.multitool.data.ToolDestination
import com.droidjunkie.multitool.ui.theme.ElectricCyan
import com.droidjunkie.multitool.ui.theme.TelemetryTypography

val PixelTeal = Color(0xFF2DD4BF)
val PixelBlue = Color(0xFF60A5FA)
val PixelAmber = Color(0xFFFBBF24)
val PixelPurple = Color(0xFFC084FC)
val PixelRose = Color(0xFFFB7185)
val PixelEmerald = Color(0xFF34D399)
val PixelIndigo = Color(0xFF818CF8)
val PixelOrange = Color(0xFFFB923C)

/**
 * Borderless flat tonal telemetry / quick-status pill used in 2x2 grids across Command, Daily & Field, and System & Lab.
 */
@Composable
fun PixelTelemetryPill(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .height(74.dp)
            .let { base -> if (onClick != null) base.clickable(onClick = onClick) else base }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = TelemetryTypography.metricMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Borderless Pixel-style section header with optional compact tonal status pill.
 */
@Composable
fun PixelSectionHeader(
    title: String,
    pillText: String? = null,
    pillColor: Color = PixelEmerald,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!pillText.isNullOrBlank()) {
            Surface(
                shape = CircleShape,
                color = pillColor.copy(alpha = 0.14f)
            ) {
                Text(
                    text = pillText,
                    style = MaterialTheme.typography.labelSmall,
                    color = pillColor,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
    }
}

/**
 * Borderless flat list row with a 40dp circular colorful icon badge, single-line plain-English subtitle,
 * and a subtle trailing chevron.
 */
@Composable
fun PixelFlatToolRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    badgeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingBadge: String? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(badgeColor.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = badgeColor,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!trailingBadge.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = CircleShape,
                color = badgeColor.copy(alpha = 0.14f)
            ) {
                Text(
                    text = trailingBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Calm borderless banner shown in System & Lab when neither Wireless ADB nor Root is active.
 */
@Composable
fun PixelUnlockBanner(
    onConnect: () -> Unit,
    onResync: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(ElectricCyan.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Wifi, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Connect Wireless ADB or Root to unlock",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Pair once locally or tap re-sync after reboot",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onResync, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Filled.Refresh, contentDescription = "Re-Sync ADB", tint = ElectricCyan, modifier = Modifier.size(18.dp))
            }
            FilledTonalButton(onClick = onConnect) {
                Text("Connect", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Immutable
data class GlobalToolSearchEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val destination: ToolDestination,
    val nonRootSubTab: Int? = null,
    val settingsSubTab: Int? = null,
    val keywords: List<String>
)

object GlobalToolSearchRegistry {
    val entries: List<GlobalToolSearchEntry> = listOf(
        GlobalToolSearchEntry("display_motion", "Display & Motion", "Animations, refresh rate, DPI & dark mode", ToolDestination.NON_ROOT_WORKBENCH, nonRootSubTab = 0, keywords = listOf("animation", "0.5x", "0.75x", "refresh", "hz", "120hz", "60hz", "dpi", "resolution", "dark", "display", "motion", "speed")),
        GlobalToolSearchEntry("apps_debloat", "Apps & Debloat", "Disable bloatware, trim cache & export APKs", ToolDestination.NON_ROOT_WORKBENCH, nonRootSubTab = 1, keywords = listOf("debloat", "bloat", "cache", "trim", "ram", "reclaimer", "apk", "package", "uninstall", "disable", "aicore", "youtube", "pixel", "samsung")),
        GlobalToolSearchEntry("battery_bg", "Battery & Background", "Doze mode, wakelocks, standby & Game Mode", ToolDestination.NON_ROOT_WORKBENCH, nonRootSubTab = 2, keywords = listOf("battery", "doze", "wakelock", "standby", "appops", "game", "background", "drain", "cached")),
        GlobalToolSearchEntry("privacy_dns", "Privacy & DNS", "Private DNS, scan limits & permissions", ToolDestination.NON_ROOT_WORKBENCH, nonRootSubTab = 3, keywords = listOf("dns", "private dns", "quad9", "cloudflare", "mullvad", "adguard", "wifi scan", "ble", "permission", "restricted")),
        GlobalToolSearchEntry("logs_macros", "Logs & Macros", "Logcat export, dumpsys & .amtprofile runner", ToolDestination.NON_ROOT_WORKBENCH, nonRootSubTab = 4, keywords = listOf("logcat", "logs", "dumpsys", "macro", "rollback", "undo", "history", "amtprofile", "bug")),
        GlobalToolSearchEntry("hidden_flags", "Hidden Menus & Flags", "Desktop mode, SystemUI Tuner & feature flags", ToolDestination.NON_ROOT_WORKBENCH, nonRootSubTab = 5, keywords = listOf("flags", "device_config", "desktop", "freeform", "tuner", "4636", "radio", "hidden", "predictive")),
        GlobalToolSearchEntry("system_specs", "System Specs", "SoC, display capabilities & sensor health", ToolDestination.HARDWARE_SENSORS, keywords = listOf("specs", "soc", "tensor", "cpu", "sensor", "hdr", "widevine", "hardware", "thermal")),
        GlobalToolSearchEntry("cleanlink", "CleanLink", "Strip tracking parameters from URLs", ToolDestination.CLEANLINK_QR, keywords = listOf("cleanlink", "link", "url", "utm", "tracker", "strip")),
        GlobalToolSearchEntry("exif_strip", "EXIF Strip", "Remove location & camera metadata offline", ToolDestination.MEDIA_SCRUBBER, keywords = listOf("exif", "gps", "metadata", "photo", "scrub", "redact", "notary", "image")),
        GlobalToolSearchEntry("qr_gen", "QR Generator", "Create local QR codes with zero tracking", ToolDestination.CLEANLINK_QR, keywords = listOf("qr", "barcode", "scan", "code")),
        GlobalToolSearchEntry("notif_catcher", "Notification Catcher", "Private history for dismissed alerts", ToolDestination.ALERT_CLIP_CATCHER, keywords = listOf("notification", "alert", "catcher", "otp", "clipboard", "dismissed")),
        GlobalToolSearchEntry("receipts_vault", "Receipts Vault", "Offline receipt parser & warranty tracker", ToolDestination.RECEIPTS_DOCS, keywords = listOf("receipt", "ocr", "warranty", "invoice", "docs", "scan")),
        GlobalToolSearchEntry("intervals", "Intervals", "Maintenance reminders & recurring timers", ToolDestination.INTERVALS_BENCH, keywords = listOf("interval", "timer", "reminder", "maintenance", "stopwatch")),
        GlobalToolSearchEntry("files_media", "Files & Media", "Local gallery, PDF viewer & temp cache", ToolDestination.SYSTEM_FILES, keywords = listOf("files", "pdf", "explorer", "storage", "shred", "gallery", "media", "cache")),
        GlobalToolSearchEntry("auditor", "Permission & Tracker Auditor", "Flag sensitive permissions & APK trackers", ToolDestination.NETWORK_DEV_LAB, keywords = listOf("audit", "auditor", "permission", "tracker", "mic", "location", "unknown", "5g", "wifi", "vpn")),
        GlobalToolSearchEntry("vault_backup", "Encrypted Local Vault Backup", "Password-protected export & restore", ToolDestination.SETTINGS_SECURITY_HUB, settingsSubTab = 2, keywords = listOf("backup", "restore", "amtbackup", "vault", "encrypt", "export")),
        GlobalToolSearchEntry("bug_report", "Bug Report & Logs", "Flight Recorder, live logcat & support email", ToolDestination.SETTINGS_SECURITY_HUB, settingsSubTab = 4, keywords = listOf("bug", "crash", "report", "support", "flight", "diagnostics"))
    )

    fun search(query: String): List<GlobalToolSearchEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return entries.filter { entry ->
            entry.title.lowercase().contains(q) ||
                entry.subtitle.lowercase().contains(q) ||
                entry.keywords.any { it.contains(q) || q.contains(it) }
        }.take(6)
    }
}

@Composable
fun PixelGlobalSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String = "Search DNS, cache, EXIF, logcat…",
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth()
    ) {
        TextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(19.dp))
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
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
}
