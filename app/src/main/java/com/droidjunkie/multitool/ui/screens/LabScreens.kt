package com.droidjunkie.multitool.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Looper
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HideImage
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.droidjunkie.multitool.core.AcousticEngine
import com.droidjunkie.multitool.core.AcousticWaveform
import com.droidjunkie.multitool.core.AuditedAppPrivilege
import com.droidjunkie.multitool.core.BluetoothDeviceSummary
import com.droidjunkie.multitool.core.CrashLogger
import com.droidjunkie.multitool.core.DiffLine
import com.droidjunkie.multitool.core.GeneratedKeyPair
import com.droidjunkie.multitool.core.GeoMath
import com.droidjunkie.multitool.core.LinkSanitizer
import com.droidjunkie.multitool.core.NetworkDevInspector
import com.droidjunkie.multitool.core.PermissionAuditor
import com.droidjunkie.multitool.core.StegoCodec
import com.droidjunkie.multitool.core.StorageManager
import com.droidjunkie.multitool.core.TextLabTools
import com.droidjunkie.multitool.core.TotpCryptoEngine
import com.droidjunkie.multitool.core.UsbDeviceSummary
import com.droidjunkie.multitool.core.VoiceVaultManager
import com.droidjunkie.multitool.data.MultiToolDatabase
import com.droidjunkie.multitool.data.TotpAccountEntity
import com.droidjunkie.multitool.data.WaypointEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

// =================================================================================================
// 1. NETWORK & DEVELOPER LAB (Wi-Fi & VPN | USB & Bluetooth | ADB & Intents)
// =================================================================================================

import com.droidjunkie.multitool.core.DeviceHardwareProfile
import com.droidjunkie.multitool.ui.debloat.OemDebloatAndPowerSuiteTab
import com.droidjunkie.multitool.ui.diagnostics.DeepBatteryAndRadioTab
import com.droidjunkie.multitool.ui.diagnostics.WirelessAdbBridgeTab

@Composable
fun NetworkDevLabScreen(
    hardwareProfile: DeviceHardwareProfile,
    onShowMessage: (String) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        WorkbenchSubTabs(
            tabs = listOf(
                "Power Suite & Debloat",
                "Cellular & LAN",
                "5G & Wi-Fi 6E/7",
                "Wireless ADB",
                "Wi-Fi & VPN",
                "USB & Bluetooth",
                "ADB & Intents",
                "Terminal & Forensics",
                "Permission Auditor"
            ),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it }
        )
        when (selectedTab) {
            0 -> OemDebloatAndPowerSuiteTab(hardwareProfile = hardwareProfile, onShowMessage = onShowMessage)
            1 -> CellularLanAndOtgTab(onShowMessage)
            2 -> DeepBatteryAndRadioTab(onShowMessage)
            3 -> WirelessAdbBridgeTab(onShowMessage)
            4 -> WifiVpnTab(onShowMessage)
            5 -> UsbBluetoothTab(onShowMessage)
            6 -> AdbIntentsTab(onShowMessage)
            7 -> LocalTerminalAndForensicsTab(onShowMessage)
            else -> PermissionAuditorTab(onShowMessage)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PermissionAuditorTab(onShowMessage: (String) -> Unit) {
    val context = LocalContext.current
    var includeSystem by rememberSaveable { mutableStateOf(false) }
    var audited by remember { mutableStateOf<List<AuditedAppPrivilege>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(includeSystem) {
        loading = true
        audited = PermissionAuditor.auditPrivilegedApps(context, includeSystem = includeSystem)
        loading = false
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Permission & Wakelock Auditor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("Highlights apps with overlays, background location, APK install, accessibility, or unrestricted battery.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FilterChip(selected = includeSystem, onClick = { includeSystem = !includeSystem }, label = { Text("System") })
                }
                OutlinedButton(onClick = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                        .onFailure { onShowMessage("Unable to open Usage Access") }
                }) { Text("Grant Usage Access (Optional 24h Stats)") }
            }
        }

        if (loading) {
            item { Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        } else if (audited.isEmpty()) {
            item { EmptyStateCard("No apps with elevated privileges detected.") }
        } else {
            items(audited, key = { it.packageName }) { item ->
                val auditScope = rememberCoroutineScope()
                Card(
                    modifier = Modifier.fillMaxWidth().clickable {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${item.packageName}"))
                        runCatching { context.startActivity(intent) }
                    }
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(item.appName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            if (item.foregroundMinutes24h > 0) {
                                Text("${item.foregroundMinutes24h}m / 24h", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Text(item.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            item.privileges.forEach { priv ->
                                AssistChip(onClick = {}, label = { Text(priv) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${item.packageName}"))
                                    runCatching { context.startActivity(intent) }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("Revoke in Settings", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                            FilledTonalButton(
                                onClick = {
                                    auditScope.launch {
                                        val (res, _) = com.droidjunkie.multitool.core.CommandSnapshotStore.executeWithAutoSnapshot(
                                            context,
                                            "cmd appops set ${item.packageName} WAKE_LOCK ignore"
                                        )
                                        onShowMessage(
                                            if (res.success) "Revoked WAKE_LOCK for ${item.appName} (snapshot saved)"
                                            else "Connect Wireless ADB or use Revoke in Settings"
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("Block Wakelock", style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WifiVpnTab(onShowMessage: (String) -> Unit) {
    val context = LocalContext.current
    var snap by remember { mutableStateOf(NetworkDevInspector.readWifiVpnSnapshot(context)) }

    val locPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        snap = NetworkDevInspector.readWifiVpnSnapshot(context)
        if (!granted) onShowMessage("Location permission needed to read Wi-Fi SSID on Android")
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            snap = NetworkDevInspector.readWifiVpnSnapshot(context)
            delay(2000L)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Wifi, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(snap.ssid, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("${snap.bandLabel} • ${snap.rssiDbm} dBm • ${snap.linkSpeedMbps} Mbps", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    AssistChip(
                        onClick = {},
                        leadingIcon = {
                            Icon(
                                imageVector = if (snap.vpnActive) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(if (snap.vpnActive) "VPN Active" else "No VPN") }
                    )
                }

                if (snap.ssid.startsWith("Unavailable")) {
                    OutlinedButton(onClick = { locPerm.launch(Manifest.permission.ACCESS_FINE_LOCATION) }) {
                        Text("Grant Location to Reveal SSID")
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Radio & Local Interface Details (100% Offline)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    HorizontalDivider()
                    KeyValueRow("BSSID", snap.bssid)
                    KeyValueRow("Frequency", if (snap.frequencyMhz > 0) "${snap.frequencyMhz} MHz (${snap.bandLabel})" else "N/A")
                    KeyValueRow("Signal Strength", "${snap.rssiDbm} dBm (${snap.signalBars}/4 bars)")
                    KeyValueRow("Link Speed", "${snap.linkSpeedMbps} Mbps")
                    KeyValueRow("VPN Tunnel", if (snap.vpnActive) "Detected" else "Not detected")
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Local IPv4, IPv6 & DNS", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    HorizontalDivider()
                    KeyValueRow("IPv4", snap.ipv4Addresses.joinToString("\n").ifBlank { "None" })
                    KeyValueRow("IPv6", snap.ipv6Addresses.joinToString("\n").ifBlank { "None" })
                    KeyValueRow("DNS Servers", snap.dnsServers.joinToString(", ").ifBlank { "System default / restricted" })
                }
            }
        }
    }
}

@Composable
private fun UsbBluetoothTab(onShowMessage: (String) -> Unit) {
    val context = LocalContext.current
    var usbList by remember { mutableStateOf<List<UsbDeviceSummary>>(emptyList()) }
    var btList by remember { mutableStateOf<List<BluetoothDeviceSummary>>(emptyList()) }
    var btGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        )
    }

    fun refresh() {
        usbList = NetworkDevInspector.listUsbDevices(context)
        btList = NetworkDevInspector.listPairedBluetoothDevices(context)
    }

    val btPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        btGranted = granted
        refresh()
        if (!granted) onShowMessage("Bluetooth permission denied")
    }

    LaunchedEffect(Unit) { refresh() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Connected USB OTG Devices (${usbList.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                IconButton(onClick = { refresh() }) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh") }
            }
        }
        if (usbList.isEmpty()) {
            item { EmptyStateCard("No USB OTG peripherals currently attached.") }
        } else {
            items(usbList) { dev ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Usb, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(dev.productName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("VID ${dev.vendorIdHex} • PID ${dev.productIdHex} • Class ${dev.deviceClass}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                            Text(dev.deviceName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(title = "Paired Bluetooth Devices (${btList.size})")
        }
        if (!btGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            item {
                Button(onClick = { btPerm.launch(Manifest.permission.BLUETOOTH_CONNECT) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Bluetooth, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Grant Bluetooth Permission")
                }
            }
        } else if (btList.isEmpty()) {
            item { EmptyStateCard("No paired Bluetooth devices found (or Bluetooth is turned off).") }
        } else {
            items(btList) { bt ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Bluetooth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bt.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("${bt.majorClassLabel} • ${bt.address}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        bt.batteryPercent?.let { pct ->
                            AssistChip(onClick = {}, label = { Text("$pct%") })
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdbIntentsTab(onShowMessage: (String) -> Unit) {
    val context = LocalContext.current
    var status by remember { mutableStateOf(NetworkDevInspector.readSystemDevStatus(context)) }
    var testUri by rememberSaveable { mutableStateOf("geo:37.7749,-122.4194") }

    fun openSystemSettings(action: String, label: String) {
        runCatching { context.startActivity(Intent(action)) }
            .onFailure { onShowMessage("Unable to open $label on this device") }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("System Security & Animator Scales", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    IconButton(onClick = { status = NetworkDevInspector.readSystemDevStatus(context) }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
                    }
                }
                KeyValueRow("SELinux Mode", status.selinuxStatus)
                KeyValueRow("Verified Boot State", status.verifiedBootState)
                KeyValueRow("Developer Options", status.devOptionsStatusLabel)
                KeyValueRow("ADB Debugging", status.adbStatusLabel)
                KeyValueRow("Window Animation Scale", "${status.windowAnimationScale}x")
                KeyValueRow("Transition Animation Scale", "${status.transitionAnimationScale}x")
                KeyValueRow("Animator Duration Scale", "${status.animatorDurationScale}x")
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("System Deep Links", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { openSystemSettings(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, "Developer Options") }) {
                            Text("Developer Options")
                        }
                        FilledTonalButton(onClick = { openSystemSettings(Settings.ACTION_USAGE_ACCESS_SETTINGS, "Usage Access") }) {
                            Text("Usage / App Ops")
                        }
                        FilledTonalButton(onClick = { openSystemSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS, "Notification Access") }) {
                            Text("Notification Access")
                        }
                        FilledTonalButton(onClick = { openSystemSettings(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS, "Default Apps") }) {
                            Text("Default Apps")
                        }
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Custom Intent / URI Tester (ACTION_VIEW)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = testUri,
                        onValueChange = { testUri = it },
                        label = { Text("URI (e.g. geo:, tel:, mailto:, content://)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(testUri.trim()))
                                context.startActivity(intent)
                            }.onFailure {
                                CrashLogger.logError("AdbIntentsTab", "Custom ACTION_VIEW failed", it)
                                onShowMessage("No handler for URI: ${it.message}")
                            }
                        },
                        enabled = testUri.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Launch, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Fire ACTION_VIEW Intent")
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 2. PRIVACY & TEXT LAB (Stego PNG | Text & JWT Lab)
// =================================================================================================

@Composable
fun PrivacyTextLabScreen(
    database: MultiToolDatabase,
    initialSharedText: String? = null,
    onConsumedSharedText: () -> Unit = {},
    onShowMessage: (String) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(initialSharedText) {
        if (!initialSharedText.isNullOrBlank()) selectedTab = 3
    }

    Column(modifier = Modifier.fillMaxSize()) {
        WorkbenchSubTabs(
            tabs = listOf("2FA & Keys", "Passwords & Seeds", "Stego PNG", "Text & JWT Lab"),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it }
        )
        when (selectedTab) {
            0 -> TotpAndKeysTab(database = database, onShowMessage = onShowMessage)
            1 -> PasswordAndSeedVaultTab(database = database, onShowMessage = onShowMessage)
            2 -> StegoPngTab(onShowMessage)
            else -> TextJwtLabTab(
                initialText = initialSharedText,
                onConsumedInitialText = onConsumedSharedText,
                onShowMessage = onShowMessage
            )
        }
    }
}

@Composable
private fun TotpAndKeysTab(
    database: MultiToolDatabase,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember(database) { database.totpAccountDao() }
    val accounts by dao.observeAll().collectAsStateWithLifecycle(emptyList())

    var nowEpochSec by remember { mutableIntStateOf((System.currentTimeMillis() / 1000L).toInt()) }
    LaunchedEffect(Unit) {
        while (isActive) {
            nowEpochSec = (System.currentTimeMillis() / 1000L).toInt()
            delay(1000L)
        }
    }

    var issuerInput by rememberSaveable { mutableStateOf("") }
    var accountInput by rememberSaveable { mutableStateOf("") }
    var secretOrUri by rememberSaveable { mutableStateOf("") }

    // Keypair & Signature Studio state
    var useEd25519 by rememberSaveable { mutableStateOf(true) }
    var keyPair by remember { mutableStateOf<GeneratedKeyPair?>(null) }
    var signInput by rememberSaveable { mutableStateOf("ColdShell offline signature verification") }
    var signatureOut by rememberSaveable { mutableStateOf("") }
    var verifyResult by remember { mutableStateOf<Boolean?>(null) }

    val qrPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val scanned = LinkSanitizer.scanBarcodesFromUri(context, uri)
                    val otpRaw = scanned.firstOrNull { it.rawValue.startsWith("otpauth://", true) }?.rawValue
                        ?: throw IllegalArgumentException("No otpauth:// QR code found in image")
                    TotpCryptoEngine.parseOtpAuthUri(otpRaw)
                }.onSuccess { parsed ->
                    dao.insert(
                        TotpAccountEntity(
                            issuer = parsed.issuer,
                            accountName = parsed.accountName,
                            secretBase32 = parsed.secretBase32,
                            digits = parsed.digits,
                            periodSeconds = parsed.periodSeconds,
                            algorithm = parsed.algorithm
                        )
                    )
                    onShowMessage("Added 2FA token for ${parsed.issuer}")
                }.onFailure {
                    onShowMessage("QR import failed: ${it.message}")
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Text("Offline RFC 6238 TOTP Authenticator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = secretOrUri,
                    onValueChange = { secretOrUri = it },
                    label = { Text("Base32 Secret or otpauth://totp/... URI") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = issuerInput, onValueChange = { issuerInput = it }, label = { Text("Issuer") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = accountInput, onValueChange = { accountInput = it }, label = { Text("Account") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = secretOrUri.isNotBlank(),
                        onClick = {
                            runCatching {
                                if (secretOrUri.trim().startsWith("otpauth://", true)) {
                                    TotpCryptoEngine.parseOtpAuthUri(secretOrUri)
                                } else {
                                    val clean = secretOrUri.trim().uppercase().replace(" ", "")
                                    TotpCryptoEngine.generateTotpCode(clean) // validate Base32
                                    com.droidjunkie.multitool.core.ParsedOtpAuth(
                                        issuer = issuerInput.trim().ifBlank { "2FA Account" },
                                        accountName = accountInput.trim().ifBlank { "default" },
                                        secretBase32 = clean,
                                        digits = 6,
                                        periodSeconds = 30,
                                        algorithm = "SHA1"
                                    )
                                }
                            }.onSuccess { parsed ->
                                scope.launch {
                                    dao.insert(
                                        TotpAccountEntity(
                                            issuer = parsed.issuer,
                                            accountName = parsed.accountName,
                                            secretBase32 = parsed.secretBase32,
                                            digits = parsed.digits,
                                            periodSeconds = parsed.periodSeconds,
                                            algorithm = parsed.algorithm
                                        )
                                    )
                                    issuerInput = ""
                                    accountInput = ""
                                    secretOrUri = ""
                                    onShowMessage("Saved 2FA account locally")
                                }
                            }.onFailure { onShowMessage("Invalid secret/URI: ${it.message}") }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Add 2FA") }
                    FilledTonalButton(onClick = {
                        qrPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) { Text("Scan QR Image") }
                }
            }
        }

        if (accounts.isNotEmpty()) {
            items(accounts, key = { it.id }) { acc ->
                val code = runCatching {
                    TotpCryptoEngine.generateTotpCode(
                        secretBase32 = acc.secretBase32,
                        epochSeconds = nowEpochSec.toLong(),
                        periodSeconds = acc.periodSeconds,
                        digits = acc.digits,
                        algorithm = acc.algorithm
                    )
                }.getOrDefault("------")
                val rem = TotpCryptoEngine.secondsRemaining(nowEpochSec.toLong(), acc.periodSeconds)
                val formatted = if (code.length == 6) "${code.substring(0, 3)} ${code.substring(3)}" else code

                ElevatedCard(
                    modifier = Modifier.fillMaxWidth().clickable {
                        copyToClipboard(context, acc.issuer, code, sensitive = true)
                        onShowMessage("Copied ${acc.issuer} code")
                    }
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(acc.issuer, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(acc.accountName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(formatted, style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("${rem}s", style = MaterialTheme.typography.labelMedium)
                            IconButton(onClick = { scope.launch { dao.deleteById(acc.id) } }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete 2FA")
                            }
                        }
                        AccentProgressBar(progress = rem.toFloat() / acc.periodSeconds.coerceAtLeast(1).toFloat())
                    }
                }
            }
        }

        // Ed25519 / RSA Keypair & Signature Studio
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Offline Ed25519 / RSA Keypair & Signature Studio", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = useEd25519, onClick = { useEd25519 = true }, label = { Text("Ed25519 / EC") })
                        FilterChip(selected = !useEd25519, onClick = { useEd25519 = false }, label = { Text("RSA-2048") })
                        Spacer(Modifier.weight(1f))
                        Button(onClick = {
                            runCatching { TotpCryptoEngine.generateKeyPair(useEd25519) }
                                .onSuccess { kp ->
                                    keyPair = kp
                                    signatureOut = ""
                                    verifyResult = null
                                    onShowMessage("Generated ${kp.algorithm} keypair")
                                }
                                .onFailure { onShowMessage("Keygen failed: ${it.message}") }
                        }) { Text("Generate") }
                    }

                    keyPair?.let { kp ->
                        Text("Public Key (${kp.algorithm}):", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(kp.publicKeyBase64.take(120) + "...", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, modifier = Modifier.clickable {
                            copyToClipboard(context, "Public Key", kp.publicKeyBase64)
                            onShowMessage("Copied Public Key")
                        })
                        OutlinedTextField(value = signInput, onValueChange = { signInput = it }, label = { Text("Message to sign / verify") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = {
                                runCatching { TotpCryptoEngine.signMessage(kp.algorithm, kp.privateKeyBase64, signInput) }
                                    .onSuccess { sig ->
                                        signatureOut = sig
                                        verifyResult = null
                                    }
                                    .onFailure { onShowMessage("Sign failed: ${it.message}") }
                            }, modifier = Modifier.weight(1f)) { Text("Sign") }
                            OutlinedButton(
                                enabled = signatureOut.isNotBlank(),
                                onClick = {
                                    verifyResult = TotpCryptoEngine.verifySignature(kp.algorithm, kp.publicKeyBase64, signInput, signatureOut)
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("Verify") }
                        }
                        if (signatureOut.isNotBlank()) {
                            Text("Signature: ${signatureOut.take(96)}...", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall)
                        }
                        verifyResult?.let { ok ->
                            Text(
                                text = if (ok) "VALID SIGNATURE" else "INVALID SIGNATURE",
                                color = if (ok) Color(0xFF00C853) else MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StegoPngTab(onShowMessage: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var secretNote by rememberSaveable { mutableStateOf("") }
    var passphrase by rememberSaveable { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }
    var encodedFile by remember { mutableStateOf<File?>(null) }
    var decodedSecret by remember { mutableStateOf<String?>(null) }

    val embedPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                isBusy = true
                runCatching { StegoCodec.embedEncryptedMessage(context, uri, secretNote, passphrase) }
                    .onSuccess { res ->
                        encodedFile = res.outputFile
                        onShowMessage("Embedded ${res.embeddedBytes} encrypted bytes into ${res.outputFile.name}")
                    }
                    .onFailure { onShowMessage("Embed failed: ${it.message}") }
                isBusy = false
            }
        }
    }

    val decodePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                isBusy = true
                runCatching { StegoCodec.extractEncryptedMessage(context, uri, passphrase) }
                    .onSuccess { msg ->
                        decodedSecret = msg
                        onShowMessage("Decoded hidden AES-GCM note")
                    }
                    .onFailure { onShowMessage("Decode failed: ${it.message}") }
                isBusy = false
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.HideImage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Offline AES-GCM PNG Steganography", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    "Encrypts your secret text with PBKDF2 + AES-256-GCM and embeds it in the LSB pixels of a lossless PNG saved to filesDir/cleaned/.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Passphrase (min 4 chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = secretNote,
                    onValueChange = { secretNote = it },
                    label = { Text("Secret text to hide inside PNG") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 5
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = secretNote.isNotBlank() && passphrase.length >= 4 && !isBusy,
                        onClick = {
                            embedPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Pick Image & Embed") }
                    FilledTonalButton(
                        enabled = passphrase.length >= 4 && !isBusy,
                        onClick = { decodePicker.launch(arrayOf("image/png")) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Decode PNG") }
                }
            }
        }

        if (isBusy) {
            item { Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        }

        encodedFile?.let { file ->
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Stego PNG Created", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("${file.name} (${StorageManager.formatBytes(file.length())})", style = MaterialTheme.typography.bodySmall)
                        }
                        FilledTonalButton(onClick = {
                            val uri = com.droidjunkie.multitool.core.ExifScrubber.getShareUri(context, file)
                            shareFileUri(context, uri, "image/png", "Share Stego PNG")
                        }) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Share")
                        }
                    }
                }
            }
        }

        decodedSecret?.let { msg ->
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Extracted Hidden Message", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        Text(msg, style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(onClick = {
                            copyToClipboard(context, "Stego Message", msg, sensitive = true)
                            onShowMessage("Copied hidden message")
                        }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Copy")
                        }
                    }
                }
            }
        }
    }
}

private enum class TextToolMode(val label: String) {
    BASE64("Base64"),
    URL("URL"),
    JWT("JWT"),
    JSON("JSON"),
    EPOCH("Epoch"),
    DIFF("Diff"),
    UUID("UUID v4")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TextJwtLabTab(
    initialText: String?,
    onConsumedInitialText: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var mode by rememberSaveable { mutableStateOf(TextToolMode.BASE64) }
    var inputA by rememberSaveable { mutableStateOf("") }
    var inputB by rememberSaveable { mutableStateOf("") }
    var output by rememberSaveable { mutableStateOf("") }
    var diffOutput by remember { mutableStateOf<List<DiffLine>>(emptyList()) }

    LaunchedEffect(initialText) {
        if (!initialText.isNullOrBlank()) {
            inputA = initialText
            onConsumedInitialText()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TextToolMode.entries.forEach { m ->
                    FilterChip(selected = mode == m, onClick = { mode = m; output = ""; diffOutput = emptyList() }, label = { Text(m.label) })
                }
            }
        }

        if (mode != TextToolMode.UUID) {
            item {
                OutlinedTextField(
                    value = inputA,
                    onValueChange = { inputA = it },
                    label = { Text(if (mode == TextToolMode.DIFF) "Original Text (Left)" else "Input") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 6
                )
            }
        }

        if (mode == TextToolMode.DIFF) {
            item {
                OutlinedTextField(
                    value = inputB,
                    onValueChange = { inputB = it },
                    label = { Text("Modified Text (Right)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 6
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (mode) {
                    TextToolMode.BASE64 -> {
                        Button(onClick = {
                            runCatching { TextLabTools.base64Encode(inputA) }
                                .onSuccess { output = it }
                                .onFailure { onShowMessage(it.message ?: "Encode error") }
                        }, modifier = Modifier.weight(1f)) { Text("Encode") }
                        FilledTonalButton(onClick = {
                            runCatching { TextLabTools.base64Decode(inputA) }
                                .onSuccess { output = it }
                                .onFailure { onShowMessage("Invalid Base64: ${it.message}") }
                        }, modifier = Modifier.weight(1f)) { Text("Decode") }
                    }

                    TextToolMode.URL -> {
                        Button(onClick = { output = TextLabTools.urlEncode(inputA) }, modifier = Modifier.weight(1f)) { Text("URL Encode") }
                        FilledTonalButton(onClick = {
                            runCatching { TextLabTools.urlDecode(inputA) }
                                .onSuccess { output = it }
                                .onFailure { onShowMessage("Decode error: ${it.message}") }
                        }, modifier = Modifier.weight(1f)) { Text("URL Decode") }
                    }

                    TextToolMode.JWT -> {
                        Button(onClick = {
                            runCatching { TextLabTools.decodeJwt(inputA) }
                                .onSuccess { res ->
                                    output = "HEADER:\n${res.headerJson}\n\nPAYLOAD:\n${res.payloadJson}\n\nSignature Present: ${res.signaturePresent}"
                                }
                                .onFailure { onShowMessage("JWT decode error: ${it.message}") }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Decode JWT Offline") }
                    }

                    TextToolMode.JSON -> {
                        Button(onClick = {
                            runCatching { TextLabTools.prettyPrintJson(inputA) }
                                .onSuccess { output = it }
                                .onFailure { onShowMessage("Invalid JSON: ${it.message}") }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Pretty-Print JSON") }
                    }

                    TextToolMode.EPOCH -> {
                        Button(onClick = {
                            runCatching { TextLabTools.epochToFormatted(inputA) }
                                .onSuccess { (utc, local) -> output = "UTC:   $utc\nLocal: $local" }
                                .onFailure { onShowMessage(it.message ?: "Invalid epoch") }
                        }, modifier = Modifier.weight(1f)) { Text("Convert Epoch") }
                        FilledTonalButton(onClick = {
                            val nowSec = System.currentTimeMillis() / 1000L
                            inputA = nowSec.toString()
                            val (utc, local) = TextLabTools.epochToFormatted(inputA)
                            output = "Now:   $nowSec\nUTC:   $utc\nLocal: $local"
                        }) { Text("Now") }
                    }

                    TextToolMode.DIFF -> {
                        Button(onClick = {
                            diffOutput = TextLabTools.diffLines(inputA, inputB)
                        }, modifier = Modifier.fillMaxWidth()) { Text("Compare Lines") }
                    }

                    TextToolMode.UUID -> {
                        Button(onClick = {
                            output = (1..5).joinToString("\n") { TextLabTools.generateUuidV4() }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Generate 5 UUID v4s") }
                    }
                }
            }
        }

        if (output.isNotEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Output", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(output, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = {
                                copyToClipboard(context, "Text Lab", output)
                                onShowMessage("Copied output")
                            }) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Copy")
                            }
                            OutlinedButton(onClick = { shareText(context, output, "Share Text Lab output") }) {
                                Icon(Icons.Filled.Share, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Share")
                            }
                        }
                    }
                }
            }
        }

        if (diffOutput.isNotEmpty()) {
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Line-by-Line Diff", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        diffOutput.forEach { line ->
                            val col = when (line.prefix) {
                                "+" -> Color(0xFF00C853)
                                "-" -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            Text(
                                text = "${line.prefix} ${line.content}",
                                color = col,
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 3. ACOUSTIC & VOICE BENCH (Speaker Cleaner | Voice Vault)
// =================================================================================================

@Composable
fun AcousticVoiceBenchScreen(onShowMessage: (String) -> Unit) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        WorkbenchSubTabs(
            tabs = listOf("Speaker Cleaner", "Tuner, Noise & FSK", "Voice Vault"),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it }
        )
        when (selectedTab) {
            0 -> SpeakerCleanerTab(onShowMessage)
            1 -> AcousticStudioV5Tab(onShowMessage)
            else -> VoiceVaultTab(onShowMessage)
        }
    }
}

@Composable
private fun SpeakerCleanerTab(onShowMessage: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var waveform by rememberSaveable { mutableStateOf(AcousticWaveform.WATER_EJECT_165) }
    var balance by rememberSaveable { mutableFloatStateOf(0f) }
    var durationSec by rememberSaveable { mutableFloatStateOf(8f) }
    var isPlaying by remember { mutableStateOf(false) }
    var playJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose { playJob?.cancel() }
    }

    val balanceLabel = when {
        balance < -0.15f -> "Left (${(-balance * 100).toInt()}%)"
        balance > 0.15f -> "Right (${(balance * 100).toInt()}%)"
        else -> "Center (Balanced)"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("AudioTrack Speaker & Tone Bench", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                AcousticWaveform.entries.forEach { wf ->
                    FilterChip(
                        selected = waveform == wf,
                        onClick = { waveform = wf },
                        label = { Text(wf.label) }
                    )
                }
                Text(waveform.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Text("Stereo L/R Balance: $balanceLabel", style = MaterialTheme.typography.labelMedium)
                Slider(value = balance, onValueChange = { balance = it }, valueRange = -1f..1f)

                Text("Duration: ${durationSec.toInt()}s", style = MaterialTheme.typography.labelMedium)
                Slider(value = durationSec, onValueChange = { durationSec = it }, valueRange = 3f..20f)

                Button(
                    onClick = {
                        if (isPlaying) {
                            playJob?.cancel()
                            isPlaying = false
                        } else {
                            isPlaying = true
                            playJob = scope.launch {
                                runCatching { AcousticEngine.playWaveform(waveform, durationSec, balance) }
                                    .onFailure { onShowMessage("Playback error: ${it.message}") }
                                isPlaying = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isPlaying) "Stop Tone" else "Play ${waveform.label}")
                }
            }
        }
    }
}

@Composable
private fun VoiceVaultTab(onShowMessage: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var memos by remember { mutableStateOf<List<File>>(emptyList()) }
    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var activeRecordingFile by remember { mutableStateOf<File?>(null) }

    var playingPath by remember { mutableStateOf<String?>(null) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    fun refreshMemos() {
        scope.launch {
            memos = withContext(Dispatchers.IO) { VoiceVaultManager.listVoiceMemos(context) }
        }
    }

    fun stopPlayback() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        playingPath = null
    }

    fun stopRecording(save: Boolean) {
        val rec = recorder
        val file = activeRecordingFile
        recorder = null
        activeRecordingFile = null
        isRecording = false
        recordSeconds = 0
        if (rec != null) {
            runCatching { rec.stop() }.onFailure {
                if (save) file?.delete()
            }
            runCatching { rec.release() }
        }
        if (!save) file?.delete()
        refreshMemos()
    }

    fun startRecording() {
        stopPlayback()
        runCatching {
            val (rec, file) = VoiceVaultManager.createRecorder(context)
            rec.start()
            recorder = rec
            activeRecordingFile = file
            isRecording = true
            recordSeconds = 0
        }.onFailure {
            CrashLogger.logError("VoiceVaultTab", "Failed starting MediaRecorder", it)
            onShowMessage("Recording failed: ${it.message}")
            stopRecording(save = false)
        }
    }

    val micPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording() else onShowMessage("Microphone permission denied")
    }

    LaunchedEffect(Unit) { refreshMemos() }

    LaunchedEffect(isRecording) {
        while (isRecording && isActive) {
            delay(1000L)
            recordSeconds++
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stopRecording(save = false)
            stopPlayback()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Text("Private Voice Vault (.m4a)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Voice memos are recorded offline into private filesDir/audio/ and included in encrypted .djvault backups.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        if (isRecording) {
                            stopRecording(save = true)
                            onShowMessage("Saved voice memo")
                        } else {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                                PackageManager.PERMISSION_GRANTED
                            ) {
                                startRecording()
                            } else {
                                micPerm.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isRecording) "Stop Recording (${recordSeconds}s)" else "Record Private Memo")
                }
            }
        }

        item {
            SectionHeader(
                title = "Saved Memos (${memos.size})",
                showClear = memos.isNotEmpty(),
                onClear = {
                    stopPlayback()
                    scope.launch {
                        withContext(Dispatchers.IO) { memos.forEach { VoiceVaultManager.deleteVoiceMemo(it) } }
                        refreshMemos()
                    }
                }
            )
        }

        if (memos.isEmpty()) {
            item { EmptyStateCard("No private voice memos recorded yet.") }
        } else {
            items(memos, key = { it.absolutePath }) { memo ->
                val isThisPlaying = playingPath == memo.absolutePath
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            if (isThisPlaying) {
                                stopPlayback()
                            } else {
                                stopPlayback()
                                runCatching {
                                    val mp = VoiceVaultManager.createPlayer(memo) { stopPlayback() }
                                    mp.start()
                                    player = mp
                                    playingPath = memo.absolutePath
                                }.onFailure { onShowMessage("Playback error: ${it.message}") }
                            }
                        }) {
                            Icon(if (isThisPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow, contentDescription = "Play/Stop")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(memo.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${StorageManager.formatBytes(memo.length())} • ${formatTimestamp(memo.lastModified())}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = {
                            shareFileUri(context, VoiceVaultManager.getShareUri(context, memo), "audio/mp4", "Share voice memo")
                        }) { Icon(Icons.Filled.Share, contentDescription = "Share") }
                        IconButton(onClick = {
                            if (isThisPlaying) stopPlayback()
                            scope.launch {
                                withContext(Dispatchers.IO) { VoiceVaultManager.deleteVoiceMemo(memo) }
                                refreshMemos()
                            }
                        }) { Icon(Icons.Filled.Delete, contentDescription = "Delete") }
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 4. GPS & COMPASS (Offline GNSS, Magnetometer & Saved Waypoints)
// =================================================================================================

@SuppressLint("MissingPermission")
@Composable
fun GpsCompassScreen(
    database: MultiToolDatabase,
    onShowMessage: (String) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    Column(modifier = Modifier.fillMaxSize()) {
        WorkbenchSubTabs(
            tabs = listOf("GPS & Waypoints", "Mesh, Celestial & Perimeter"),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it }
        )
        when (selectedTab) {
            0 -> GpsWaypointsPrimaryTab(database = database, onShowMessage = onShowMessage)
            else -> OffGridMeshAndSurvivalTab(database = database, onShowMessage = onShowMessage)
        }
    }
}

@Composable
private fun GpsWaypointsPrimaryTab(
    database: MultiToolDatabase,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember(database) { database.waypointDao() }
    val waypoints by dao.observeAll().collectAsStateWithLifecycle(emptyList())

    var hasLocationPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var lat by remember { mutableDoubleStateOf(0.0) }
    var lon by remember { mutableDoubleStateOf(0.0) }
    var altitude by remember { mutableDoubleStateOf(0.0) }
    var accuracy by remember { mutableFloatStateOf(0f) }
    var speedMps by remember { mutableFloatStateOf(0f) }
    var hasFix by remember { mutableStateOf(false) }
    var satsUsed by remember { mutableIntStateOf(0) }
    var satsVisible by remember { mutableIntStateOf(0) }
    var azimuthDeg by remember { mutableFloatStateOf(0f) }

    var waypointName by rememberSaveable { mutableStateOf("") }
    var targetWaypointId by remember { mutableStateOf<Long?>(null) }

    val locPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasLocationPerm = granted
        if (!granted) onShowMessage("Fine Location permission is required for offline GPS")
    }

    // Magnetometer + Accelerometer compass
    DisposableEffect(context) {
        val sm = context.getSystemService(SensorManager::class.java)
        val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val mag = sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        val gravity = FloatArray(3)
        val geomagnetic = FloatArray(3)
        val rotMatrix = FloatArray(9)
        val orientation = FloatArray(3)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> System.arraycopy(event.values, 0, gravity, 0, 3)
                    Sensor.TYPE_MAGNETIC_FIELD -> System.arraycopy(event.values, 0, geomagnetic, 0, 3)
                }
                if (SensorManager.getRotationMatrix(rotMatrix, null, gravity, geomagnetic)) {
                    SensorManager.getOrientation(rotMatrix, orientation)
                    val deg = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                    azimuthDeg = deg
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        accel?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        mag?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onDispose { sm?.unregisterListener(listener) }
    }

    // Offline GPS & GnssStatus
    DisposableEffect(context, hasLocationPerm) {
        if (!hasLocationPerm) {
            onDispose {}
        } else {
            val lm = context.getSystemService(LocationManager::class.java)
            val locListener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    lat = location.latitude
                    lon = location.longitude
                    altitude = location.altitude
                    accuracy = location.accuracy
                    speedMps = location.speed
                    hasFix = true
                }
            }
            val gnssCallback = object : GnssStatus.Callback() {
                override fun onSatelliteStatusChanged(status: GnssStatus) {
                    satsVisible = status.satelliteCount
                    var used = 0
                    for (i in 0 until status.satelliteCount) {
                        if (status.usedInFix(i)) used++
                    }
                    satsUsed = used
                }
            }
            runCatching {
                lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let { loc ->
                    lat = loc.latitude
                    lon = loc.longitude
                    altitude = loc.altitude
                    accuracy = loc.accuracy
                    hasFix = true
                }
                lm?.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1500L, 0f, locListener, Looper.getMainLooper())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    lm?.registerGnssStatusCallback(ContextCompat.getMainExecutor(context), gnssCallback)
                } else {
                    @Suppress("DEPRECATION")
                    lm?.registerGnssStatusCallback(gnssCallback)
                }
            }
            onDispose {
                runCatching { lm?.removeUpdates(locListener) }
                runCatching { lm?.unregisterGnssStatusCallback(gnssCallback) }
            }
        }
    }

    val activeTarget = remember(waypoints, targetWaypointId) {
        waypoints.firstOrNull { it.id == targetWaypointId } ?: waypoints.firstOrNull()
    }
    val primaryCol = MaterialTheme.colorScheme.primary
    val tertiaryCol = MaterialTheme.colorScheme.tertiary
    val onSurface = MaterialTheme.colorScheme.onSurface

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!hasLocationPerm) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Offline GPS Permission Needed", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("Grant Fine Location for pure hardware GNSS satellite lock & waypoint bearing (zero map tiles, zero network).", style = MaterialTheme.typography.bodySmall)
                        Button(onClick = { locPermLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) }) {
                            Icon(Icons.Filled.MyLocation, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Enable Offline GPS")
                        }
                    }
                }
            }
        }

        item {
            HeroWorkbenchCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("${azimuthDeg.toInt()}° ${GeoMath.cardinalDirection(azimuthDeg)}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("GNSS Lock: $satsUsed / $satsVisible satellites", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Canvas(modifier = Modifier.size(92.dp)) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val r = size.minDimension / 2f - 4f
                        drawCircle(onSurface.copy(alpha = 0.25f), radius = r, center = c, style = Stroke(3f))

                        // North needle rotated by -azimuth
                        val northRad = Math.toRadians((-azimuthDeg - 90.0))
                        val nx = c.x + (r - 10f) * cos(northRad).toFloat()
                        val ny = c.y + (r - 10f) * sin(northRad).toFloat()
                        drawLine(Color.Red, c, Offset(nx, ny), strokeWidth = 5f)

                        // Bearing arrow to active waypoint if we have a fix
                        if (hasFix && activeTarget != null) {
                            val bearing = GeoMath.bearingDegrees(lat, lon, activeTarget.latitude, activeTarget.longitude)
                            val relRad = Math.toRadians((bearing - azimuthDeg - 90.0))
                            val bx = c.x + (r - 14f) * cos(relRad).toFloat()
                            val by = c.y + (r - 14f) * sin(relRad).toFloat()
                            drawLine(tertiaryCol, c, Offset(bx, by), strokeWidth = 6f)
                            drawCircle(primaryCol, radius = 5f, center = Offset(bx, by))
                        }
                    }
                }

                HorizontalDivider()
                if (hasFix) {
                    KeyValueRow("Decimal", String.format(Locale.US, "%.6f, %.6f", lat, lon))
                    KeyValueRow("DMS", "${GeoMath.toDms(lat, true)}  ${GeoMath.toDms(lon, false)}")
                    KeyValueRow("Accuracy / Altitude", String.format(Locale.US, "±%.1f m  •  %.1f m", accuracy, altitude))
                    KeyValueRow("Speed", String.format(Locale.US, "%.1f m/s (%.1f km/h)", speedMps, speedMps * 3.6f))
                } else {
                    Text("Waiting for GNSS hardware fix (step near a window or outdoors).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Pin Offline Waypoint", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = waypointName,
                        onValueChange = { waypointName = it },
                        label = { Text("Waypoint Name (e.g. Parked Car, Trailhead)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AssistChip(onClick = { waypointName = "Parked Car" }, label = { Text("Parked Car") })
                        AssistChip(onClick = { waypointName = "Trailhead" }, label = { Text("Trailhead") })
                        AssistChip(onClick = { waypointName = "Camp" }, label = { Text("Camp") })
                    }
                    Button(
                        enabled = hasFix,
                        onClick = {
                            val label = waypointName.trim().ifBlank { "Pin ${waypoints.size + 1}" }
                            scope.launch {
                                val id = dao.insert(
                                    WaypointEntity(
                                        name = label,
                                        latitude = lat,
                                        longitude = lon,
                                        altitudeMeters = altitude
                                    )
                                )
                                targetWaypointId = id
                                waypointName = ""
                                onShowMessage("Pinned '$label' offline")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Save Current GPS Pin")
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Saved Waypoints (${waypoints.size})",
                showClear = waypoints.isNotEmpty(),
                onClear = { scope.launch { dao.clearAll() } }
            )
        }

        if (waypoints.isEmpty()) {
            item { EmptyStateCard("Save GPS pins offline to navigate back using the live compass bearing arrow and distance readout.") }
        } else {
            items(waypoints, key = { it.id }) { wp ->
                val isSelected = activeTarget?.id == wp.id
                val distText = if (hasFix) {
                    val d = GeoMath.distanceMeters(lat, lon, wp.latitude, wp.longitude)
                    val b = GeoMath.bearingDegrees(lat, lon, wp.latitude, wp.longitude)
                    "${GeoMath.formatDistance(d)} • ${b.toInt()}° ${GeoMath.cardinalDirection(b.toFloat())}"
                } else {
                    String.format(Locale.US, "%.5f, %.5f", wp.latitude, wp.longitude)
                }

                Card(
                    colors = if (isSelected) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                    else CardDefaults.cardColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { targetWaypointId = wp.id }
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Explore, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(wp.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(distText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { scope.launch { dao.deleteById(wp.id) } }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete waypoint")
                        }
                    }
                }
            }
        }
    }
}
