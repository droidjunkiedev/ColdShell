package com.droidjunkie.multitool.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidjunkie.multitool.core.DeviceHardwareProfile
import com.droidjunkie.multitool.data.AppPreferences
import com.droidjunkie.multitool.data.PreferencesManager
import com.droidjunkie.multitool.data.ToolDestination
import com.droidjunkie.multitool.ui.theme.ElectricCyan
import com.droidjunkie.multitool.ui.theme.TelemetryTypography
import java.util.Locale

private enum class ToolkitFilter(val label: String) {
    ALL("All"),
    NON_ROOT_ADB("Non-Root / ADB"),
    ROOT_KERNEL("Root & Kernel"),
    PRIVACY_NETWORK("Privacy & Network"),
    UTILITIES_APK("Utilities & APK")
}

private data class ToolkitEntry(
    val destination: ToolDestination,
    val filter: ToolkitFilter,
    val outcomeTitle: String,
    val cleanDesc: String,
    val engineerMeta: String,
    val keywords: String
)

@Composable
fun ToolkitDirectoryScreen(
    preferencesManager: PreferencesManager,
    preferences: AppPreferences,
    hardwareProfile: DeviceHardwareProfile,
    onNavigate: (ToolDestination) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var activeFilter by rememberSaveable { mutableStateOf(ToolkitFilter.ALL) }

    val allEntries = remember(hardwareProfile.isGoogleTensor) {
        buildList {
            add(ToolkitEntry(ToolDestination.NON_ROOT_WORKBENCH, ToolkitFilter.NON_ROOT_ADB, "Wireless ADB Console", "Built-in Wireless ADB animations, 15s DPI tuner, OEM debloat, AppOps, logcat & DeviceConfig flags", "UID 2000 • 127.0.0.1 • WRITE_SECURE_SETTINGS", "adb wireless debloat animations dpi appops standby flags deviceconfig logcat"))
            if (com.droidjunkie.multitool.BuildConfig.ENABLE_FULL_ROOT_FLASHING) {
                add(ToolkitEntry(ToolDestination.USB_OTG_RESCUE, ToolkitFilter.NON_ROOT_ADB, "USB-C OTG Rescue", "Push APKs, debloat, or send Fastboot commands to a second phone via USB-C", "UsbManager • 0xFF/0x42 Bulk Endpoints", "usb otg fastboot adb second phone rescue"))
            }
            add(ToolkitEntry(ToolDestination.PROFILES_ENCYCLOPEDIA, ToolkitFilter.NON_ROOT_ADB, ".amtprofile Packs & Encyclopedia", "Export/import setup JSON packs and search plain-English sysfs & AppOps guides", "JSON v1 • sysfs / governor / AppOps ref", "profile pack json encyclopedia sysfs governor"))
            add(ToolkitEntry(ToolDestination.ROOT_WORKBENCH, ToolkitFilter.ROOT_KERNEL, "Root & Boot Workbench", "Magisk/KernelSU/APatch module flasher, boot patcher, partition vault & firewall", "libsu:nio • /data/adb • dd • iptables", "root magisk kernelsu apatch flash boot selinux zygisk"))
            if (hardwareProfile.isGoogleTensor) {
                add(ToolkitEntry(ToolDestination.PIXEL_TENSOR_LAB, ToolkitFilter.ROOT_KERNEL, "Pixel & Tensor Lab", "Tensor cluster boost clocks, battery cycle count, AICore reclaimer & HBM", "gs*/zuma • power_supply • Shannon RIL", "pixel tensor aicore cycle count hbm"))
            }
            add(ToolkitEntry(ToolDestination.MEDIA_SCRUBBER, ToolkitFilter.PRIVACY_NETWORK, "Media Scrubber & Notary", "Strip photo EXIF/GPS metadata, redact faces/text & sign Ed25519 proofs", "ExifInterface • Ed25519 .djproof", "exif gps scrub blur redact notary"))
            add(ToolkitEntry(ToolDestination.CLEANLINK_QR, ToolkitFilter.PRIVACY_NETWORK, "CleanLink & Safe QR", "Strip tracking parameters from URLs and scan/generate offline QR codes", "Regex sanitizer • ZXing • ML Kit", "link url tracker qr barcode"))
            add(ToolkitEntry(ToolDestination.PRIVACY_TEXT_LAB, ToolkitFilter.PRIVACY_NETWORK, "Privacy, 2FA & Crypto", "Offline TOTP authenticator, password/seed generator & LSB steganography", "RFC 6238 • Ed25519 • AES-GCM", "2fa totp password crypto stego"))
            add(ToolkitEntry(ToolDestination.NETWORK_DEV_LAB, ToolkitFilter.PRIVACY_NETWORK, "Network, 5G & Power Suite", "5G NR/LTE signal meters, Wi-Fi 6E/7 congestion, OEM debloat & Permission Auditor", "TelephonyManager • WifiManager • UnifiedShellRouter", "5g lte wifi vpn radio adb permissions"))
            add(ToolkitEntry(ToolDestination.ALERT_CLIP_CATCHER, ToolkitFilter.PRIVACY_NETWORK, "Alert & Clip Catcher", "Log dismissed notifications, OTP regex extraction & local clipboard vault", "NotificationListenerService • Room", "notification clipboard otp catcher"))
            add(ToolkitEntry(ToolDestination.SYSTEM_FILES, ToolkitFilter.UTILITIES_APK, "Storage, APK Auditor & Files", "File explorer, PDF reader, pre-install APK auditor, split .apks installer & fstrim", "StatFs • PackageInstaller • AVB0/CrAU", "files pdf apk apks bundle hash fstrim benchmark"))
            add(ToolkitEntry(ToolDestination.RECEIPTS_DOCS, ToolkitFilter.UTILITIES_APK, "Receipts & PDF Scanner", "Offline OCR receipt vault, return-window tracker & multi-page PDF merger", "ML Kit Text • PdfDocument • Room", "receipt ocr pdf scan document"))
            add(ToolkitEntry(ToolDestination.MEDIA_FILE_READER, ToolkitFilter.UTILITIES_APK, "Media & File Reader", "Offline video/audio player, 8x zoom EXIF viewer & dark-mode code/JSON reader", "MediaPlayer • Local SAF", "video audio player reader code json"))
            add(ToolkitEntry(ToolDestination.ACOUSTIC_VOICE_BENCH, ToolkitFilter.UTILITIES_APK, "Acoustic & Voice Bench", "Live microphone FFT spectrum analyzer, decibel meter & offline voice vault", "AudioRecord • Radix-2 FFT", "audio fft decibel mic voice"))
            add(ToolkitEntry(ToolDestination.GPS_COMPASS, ToolkitFilter.UTILITIES_APK, "Pocket Field Tools & LAN Drop", "Compass, level, local Wi-Fi LAN Drop, OBD-II codes, intervals, ledger & torch", "SensorManager • OBD-II • CameraManager", "gps compass level obd lan drop torch"))
        }
    }

    val filtered = remember(query, activeFilter, allEntries) {
        val q = query.trim().lowercase(Locale.US)
        allEntries.filter { entry ->
            (activeFilter == ToolkitFilter.ALL || entry.filter == activeFilter) &&
                (q.isBlank() ||
                    entry.outcomeTitle.lowercase(Locale.US).contains(q) ||
                    entry.cleanDesc.lowercase(Locale.US).contains(q) ||
                    entry.engineerMeta.lowercase(Locale.US).contains(q) ||
                    entry.keywords.contains(q))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Pinned Universal Search Bar
        item(key = "toolkit_search") {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, Color(0xFF1E1E24)),
                modifier = Modifier.fillMaxWidth()
            ) {
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("What do you want to do?", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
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

        // Horizontal Filter Chips
        item(key = "toolkit_filter_chips") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ToolkitFilter.entries, key = { it.name }) { chip ->
                    FilterChip(
                        selected = activeFilter == chip,
                        onClick = { activeFilter = chip },
                        label = { Text(chip.label) },
                        shape = CircleShape
                    )
                }
            }
        }

        items(filtered, key = { it.destination.id }) { entry ->
            val isPinned = entry.destination.id in preferences.pinnedFavoriteIds
            Surface(
                onClick = { onNavigate(entry.destination) },
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, Color(0xFF1E1E24)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(entry.outcomeTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(entry.cleanDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (preferences.engineerMode) {
                            Text(entry.engineerMeta, style = TelemetryTypography.metricSmall, color = ElectricCyan)
                        }
                    }
                    IconButton(
                        onClick = {
                            preferencesManager.update { p ->
                                val cur = p.pinnedFavoriteIds.toMutableList()
                                if (entry.destination.id in cur) {
                                    cur.remove(entry.destination.id)
                                    onShowMessage("Unpinned ${entry.outcomeTitle}")
                                } else {
                                    if (cur.size >= 4) cur.removeAt(0)
                                    cur.add(entry.destination.id)
                                    onShowMessage("Pinned ${entry.outcomeTitle} to Command")
                                }
                                p.copy(pinnedFavoriteIds = cur)
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = "Pin to Command",
                            tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}
