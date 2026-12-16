package com.droidjunkie.multitool.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.ToneGenerator
import android.net.Uri
import android.os.BatteryManager
import android.provider.Settings
import android.view.InputDevice
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.droidjunkie.multitool.core.AcousticStudioEngine
import com.droidjunkie.multitool.core.ApkForensicsReport
import com.droidjunkie.multitool.core.BootImageInspection
import com.droidjunkie.multitool.core.CellularLanEngine
import com.droidjunkie.multitool.core.CellularSnapshot
import com.droidjunkie.multitool.core.DeviceDiagnostics
import com.droidjunkie.multitool.core.HardwareBenchEngine
import com.droidjunkie.multitool.core.NoiseColor
import com.droidjunkie.multitool.core.OffGridMeshFieldEngine
import com.droidjunkie.multitool.core.PasswordGenerator
import com.droidjunkie.multitool.core.PitchReading
import com.droidjunkie.multitool.core.ThermalBenchSample
import com.droidjunkie.multitool.core.ThermalBenchSummary
import com.droidjunkie.multitool.data.ChargeCurvePointEntity
import com.droidjunkie.multitool.data.LocalScriptEntity
import com.droidjunkie.multitool.data.MeshMessageEntity
import com.droidjunkie.multitool.data.MultiToolDatabase
import com.droidjunkie.multitool.data.PasswordVaultEntity
import com.droidjunkie.multitool.service.FloatingOverlayService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt

// =================================================================================================
// 1. HARDWARE ADDON: Thermal Bench, Charge Curve, Gamepad/HID, Floating HUD, Barometer & Geiger
// =================================================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BenchGamepadHudTab(
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val database = remember(context) { MultiToolDatabase.getInstance(context) }
    val chargePoints by remember(database) { database.chargeCurveDao().observeRecent() }.collectAsStateWithLifecycle(emptyList())
    val hudRunning by FloatingOverlayService.runningFlow.collectAsStateWithLifecycle()

    // Thermal bench state
    var benchDurationSec by rememberSaveable { mutableIntStateOf(30) }
    var benchRunning by remember { mutableStateOf(false) }
    var benchJob by remember { mutableStateOf<Job?>(null) }
    val benchSamples = remember { mutableStateListOf<ThermalBenchSample>() }
    var benchSummary by remember { mutableStateOf<ThermalBenchSummary?>(null) }

    // Barometer & Geiger Magnetometer state
    var pressureHpa by remember { mutableFloatStateOf(1013.25f) }
    var hasBarometer by remember { mutableStateOf(false) }
    val baroHistory = remember { mutableStateListOf<Pair<Long, Float>>() }
    var geigerActive by remember { mutableStateOf(false) }
    var magneticUt by remember { mutableFloatStateOf(45f) }
    var lastClickMs by remember { mutableLongStateOf(0L) }

    // Gamepad / HID devices
    var gamepads by remember { mutableStateOf<List<String>>(emptyList()) }

    fun scanGamepads() {
        val ids = InputDevice.getDeviceIds()
        val found = mutableListOf<String>()
        for (id in ids) {
            val dev = InputDevice.getDevice(id) ?: continue
            val src = dev.sources
            if ((src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            ) {
                found += "${dev.name} (VID:0x${dev.vendorId.toString(16)} PID:0x${dev.productId.toString(16)})"
            }
        }
        gamepads = found
    }

    LaunchedEffect(Unit) { scanGamepads() }

    DisposableEffect(geigerActive) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val baro = sm.getDefaultSensor(Sensor.TYPE_PRESSURE)
        val mag = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        hasBarometer = baro != null

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_PRESSURE -> {
                        pressureHpa = event.values[0]
                        val now = System.currentTimeMillis()
                        if (baroHistory.isEmpty() || now - baroHistory.last().first >= 5000L) {
                            if (baroHistory.size >= 36) baroHistory.removeAt(0)
                            baroHistory.add(now to pressureHpa)
                        }
                    }

                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        val magField = sqrt(
                            event.values[0] * event.values[0] +
                                event.values[1] * event.values[1] +
                                event.values[2] * event.values[2]
                        )
                        magneticUt = magField
                        if (geigerActive && magField > 65f) {
                            val now = System.currentTimeMillis()
                            val interval = (380L - ((magField - 65f) * 3f).toLong()).coerceIn(60L, 380L)
                            if (now - lastClickMs >= interval) {
                                lastClickMs = now
                                HardwareBenchEngine.playGeigerClick(((magField - 60f) / 140f).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        baro?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL) }
        mag?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onDispose { sm.unregisterListener(listener) }
    }

    val baroForecast = remember(pressureHpa, baroHistory.size) {
        HardwareBenchEngine.analyzeBarometer(pressureHpa, 1013.25f, baroHistory.toList())
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Floating FPS / Thermal / Wattage HUD Pill
        item {
            HeroWorkbenchCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Layers, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Floating FPS / Thermal / Wattage HUD", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Draggable overlay pill above any app.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Switch(
                        checked = hudRunning,
                        onCheckedChange = { enable ->
                            if (enable) {
                                if (!Settings.canDrawOverlays(context)) {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")).apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                        )
                                    }
                                    onShowMessage("Grant 'Display over other apps' permission to show floating HUD")
                                } else {
                                    FloatingOverlayService.start(context)
                                    onShowMessage("Floating HUD started")
                                }
                            } else {
                                FloatingOverlayService.stop(context)
                                onShowMessage("Floating HUD stopped")
                            }
                        }
                    )
                }
            }
        }

        // 3-Minute CPU/RAM Thermal Throttling Benchmark
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("CPU / RAM Thermal Throttling Loop Benchmark", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(15 to "15s Quick", 60 to "1 Min", 180 to "3 Min Full").forEach { (sec, lbl) ->
                            FilterChip(
                                selected = benchDurationSec == sec,
                                onClick = { if (!benchRunning) benchDurationSec = sec },
                                label = { Text(lbl) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (benchRunning) {
                                    benchJob?.cancel()
                                    benchRunning = false
                                } else {
                                    benchSamples.clear()
                                    benchSummary = null
                                    benchRunning = true
                                    benchJob = scope.launch {
                                        val res = HardwareBenchEngine.runThermalThrottleBench(context, benchDurationSec) { sample ->
                                            benchSamples += sample
                                        }
                                        benchSummary = res
                                        benchRunning = false
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(if (benchRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (benchRunning) "Stop (${benchSamples.size}/${benchDurationSec}s)" else "Run Benchmark")
                        }
                    }

                    if (benchSamples.size >= 2) {
                        val primary = MaterialTheme.colorScheme.primary
                        val maxOps = benchSamples.maxOf { it.opsPerSec }.coerceAtLeast(1L)
                        Canvas(modifier = Modifier.fillMaxWidth().height(72.dp)) {
                            val path = Path()
                            val step = size.width / (benchSamples.size - 1).coerceAtLeast(1)
                            benchSamples.forEachIndexed { i, s ->
                                val x = i * step
                                val y = size.height * (1f - (s.opsPerSec.toFloat() / maxOps.toFloat()) * 0.85f) - 4f
                                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            drawPath(path, color = primary, style = Stroke(width = 4f, cap = StrokeCap.Round))
                        }
                    }

                    benchSummary?.let { sum ->
                        KeyValueRow("Peak / Min Ops/s", "${sum.peakOpsPerSec} / ${sum.minOpsPerSec}")
                        KeyValueRow("Sustained Throttling", String.format(Locale.US, "%.1f%% drop", sum.throttlePercent))
                        KeyValueRow("Peak Battery Temp", String.format(Locale.US, "%.1f °C", sum.peakTempC))
                    }
                }
            }
        }

        // Passive Charging Wattage Curve Logger
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Charging Wattage Curve (${chargePoints.size} pts)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    scope.launch(Dispatchers.IO) {
                                        val b = DeviceDiagnostics.readBatteryTelemetry(context)
                                        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
                                        val cc = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
                                        val watts = ((b.voltageMv / 1000.0) * (abs(b.currentMa) / 1000.0)).toFloat()
                                        database.chargeCurveDao().insert(
                                            ChargeCurvePointEntity(
                                                levelPct = b.levelPercent,
                                                watts = watts,
                                                tempC = b.tempCelsius,
                                                voltageMv = b.voltageMv,
                                                currentMa = b.currentMa,
                                                chargeCounterUah = cc
                                            )
                                        )
                                        withContext(Dispatchers.Main) {
                                            onShowMessage(String.format(Locale.US, "Logged %.1fW @ %d%%", watts, b.levelPercent))
                                        }
                                    }
                                }
                            ) { Text("Log Sample") }
                            if (chargePoints.isNotEmpty()) {
                                OutlinedButton(onClick = { scope.launch(Dispatchers.IO) { database.chargeCurveDao().clearAll() } }) { Text("Clear") }
                            }
                        }
                    }
                    chargePoints.firstOrNull()?.let { latest ->
                        KeyValueRow("Latest Sample", String.format(Locale.US, "%.1f W • %d%% • %.1f°C", latest.watts, latest.levelPct, latest.tempC))
                        if (latest.chargeCounterUah > 0L) {
                            KeyValueRow("Charge Counter", "${latest.chargeCounterUah / 1000L} mAh remaining")
                        }
                    }
                }
            }
        }

        // Magnetometer Geiger Sweeper & Barometric Storm-Front Predictor
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Sensors, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Magnetometer Geiger Sweeper", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(String.format(Locale.US, "Field: %.1f µT (clicks > 65 µT)", magneticUt), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Switch(checked = geigerActive, onCheckedChange = { geigerActive = it })
                    }
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Barometric Micro-Altimeter & Storm Predictor", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (!hasBarometer) {
                            Surface(
                                shape = androidx.compose.foundation.shape.CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest
                            ) {
                                Text(
                                    "Sensor Not Present",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    if (!hasBarometer) {
                        Text("No hardware barometer detected on this device.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        KeyValueRow("Pressure", String.format(Locale.US, "%.2f hPa", baroForecast.currentHpa))
                        KeyValueRow("Relative Altitude", String.format(Locale.US, "%.1f m", baroForecast.relativeAltitudeMeters))
                        KeyValueRow("Trend Rate", String.format(Locale.US, "%+.2f hPa/hr", baroForecast.rateHpaPerHour))
                        Text(baroForecast.outlookLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Physical Gamepad / HID Stick Drift & Polling Tester
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.SportsEsports, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Gamepad / HID Controller Inspector", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = { scanGamepads() }) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Scan controllers")
                        }
                    }
                    if (gamepads.isEmpty()) {
                        Text("No Bluetooth or USB HID gamepads connected. Connect a controller and tap Refresh to inspect VID/PID & joystick ranges.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        gamepads.forEach { gp ->
                            Text("• $gp", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 2. NETWORK/DEV ADDON: Cellular 5G/LTE Inspector, LAN Drop Probe & boot.img Verifier
// =================================================================================================

@Composable
fun CellularLanAndOtgTab(
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cellSnap by remember { mutableStateOf<CellularSnapshot?>(null) }
    var lanProbeStatus by remember { mutableStateOf<String?>(null) }
    var bootInspect by remember { mutableStateOf<BootImageInspection?>(null) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        cellSnap = CellularLanEngine.readCellularSnapshot(context)
    }

    val bootImgPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val name = uri.lastPathSegment?.substringAfterLast('/') ?: "boot.img"
                    bootInspect = CellularLanEngine.inspectBootImage(context, uri, name)
                }.onFailure { onShowMessage("Boot image inspect failed: ${it.message}") }
            }
        }
    }

    LaunchedEffect(Unit) {
        cellSnap = CellularLanEngine.readCellularSnapshot(context)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.CellTower, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("5G NR & LTE Cellular Band Inspector", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = { cellSnap = CellularLanEngine.readCellularSnapshot(context) }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh cell info")
                    }
                }
                cellSnap?.let { snap ->
                    KeyValueRow("Operator", snap.operatorName)
                    KeyValueRow("Data RAT", snap.networkTypeLabel)
                    KeyValueRow("IMS / VoLTE", snap.imsRegisteredHint)
                    if (snap.permissionMissing) {
                        Button(
                            onClick = {
                                permLauncher.launch(
                                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.READ_PHONE_STATE)
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Grant Local Radio & Location Permissions") }
                    } else if (snap.towers.isEmpty()) {
                        Text("No serving LTE/5G NR cells reported right now.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        snap.towers.take(6).forEach { t ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        "${t.rat} • ${t.bandLabel} ${if (t.registered) "[SERVING]" else "[NEIGHBOR]"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (t.registered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        "PCI ${t.pci}  •  ARFCN ${t.arfcn}  •  RSRP ${t.rsrpDbm} dBm${t.sinrDb?.let { "  •  SINR $it dB" } ?: ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_APN_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }.onFailure { onShowMessage("APN Settings unavailable on this ROM") }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("APN Settings") }
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("RadioInfo", "*#*#4636#*#*"))
                            onShowMessage("Copied *#*#4636#*#* for Phone Dialer")
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Copy *#*#4636") }
                }
            }
        }

        // Local-Subnet HTTP File Drop Server Probe
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Local Wi-Fi HTTP File Drop Server", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    InlineFeatureGuideNote(
                        "LAN Drop tests local-subnet browser file transfer without cloud servers. ColdShell enforces loopback/local-subnet privacy—use Optical QR or USB/SAF for air-gapped transfers."
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                val (_, msg) = CellularLanEngine.probeLanDropCapability(8484)
                                lanProbeStatus = msg
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Probe Local LAN Drop Socket (:8484)") }
                    lanProbeStatus?.let { status ->
                        Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // USB OTG boot.img Header & SHA-256 Verifier + Wireless ADB Snippets
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("USB OTG boot.img Verifier & ADB Snippets", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    KeyValueRow("Non-Root Shell Engine", "Built-In Wireless ADB (127.0.0.1)")
                    Button(
                        onClick = { bootImgPicker.launch(arrayOf("*/*")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Inspect boot.img / init_boot.img")
                    }
                    bootInspect?.let { b ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(b.fileName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(b.summary, style = MaterialTheme.typography.bodySmall, color = if (b.validAndroidMagic) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                                Text("SHA-256: ${b.sha256}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                    HorizontalDivider()
                    Text("Wireless ADB One-Tap Commands (Tap to Copy)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    val adbSnippets = listOf(
                        "Disable Phantom Process Killer" to "adb shell device_config put activity_manager max_phantom_processes 2147483647",
                        "Set 0.5x Animation Scale" to "adb shell settings put global animator_duration_scale 0.5",
                        "Grant Usage Stats" to "adb shell appops set ${context.packageName} GET_USAGE_STATS allow"
                    )
                    adbSnippets.forEach { (title, cmd) ->
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText(title, cmd))
                                onShowMessage("Copied '$title' command")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 3. NETWORK/DEV ADDON: Sandboxed Built-In Terminal Emulator & APK Tracker/.so Forensics Scanner
// =================================================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LocalTerminalAndForensicsTab(
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val database = remember(context) { MultiToolDatabase.getInstance(context) }
    val scripts by remember(database) { database.localScriptDao().observeAll() }.collectAsStateWithLifecycle(emptyList())

    var commandText by rememberSaveable { mutableStateOf("uname -a && uptime") }
    var execMode by rememberSaveable { mutableStateOf("STANDARD") }
    var terminalOutput by remember { mutableStateOf("$ Ready. Enter a local shell command or tap a quick symbol.") }
    var running by remember { mutableStateOf(false) }

    var forensicsPkg by rememberSaveable { mutableStateOf(context.packageName) }
    var forensicsReport by remember { mutableStateOf<ApkForensicsReport?>(null) }

    fun execute(cmd: String) {
        if (cmd.isBlank()) return
        running = true
        scope.launch {
            val (code, out) = CellularLanEngine.runSandboxedCommand(cmd, mode = execMode)
            terminalOutput = "$ [$execMode] $cmd\n(exit $code)\n$out"
            running = false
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
                    Icon(Icons.Filled.Terminal, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Sandboxed Local Terminal & Script Runner", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("STANDARD", "WIRELESS_ADB", "ROOT").forEach { m ->
                        FilterChip(selected = execMode == m, onClick = { execMode = m }, label = { Text(m) })
                    }
                }
                OutlinedTextField(
                    value = commandText,
                    onValueChange = { commandText = it },
                    label = { Text("Shell command") },
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                // Custom symbol & quick-command bar
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("|", "grep ", "getprop ", "df -h", "ls -la", "dmesg | tail -n 30").forEach { sym ->
                        FilledTonalButton(
                            onClick = { commandText = if (commandText.isBlank()) sym else "$commandText $sym" },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) { Text(sym.trim(), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { execute(commandText) },
                        enabled = !running,
                        modifier = Modifier.weight(1f)
                    ) { Text(if (running) "Running…" else "Run Command") }
                    OutlinedButton(
                        onClick = {
                            if (commandText.isNotBlank()) {
                                scope.launch(Dispatchers.IO) {
                                    database.localScriptDao().insert(
                                        LocalScriptEntity(
                                            name = commandText.take(24),
                                            command = commandText.trim(),
                                            mode = execMode
                                        )
                                    )
                                }
                                onShowMessage("Saved local script")
                            }
                        }
                    ) { Text("Save") }
                }

                Surface(
                    color = Color(0xFF060A0E),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(175.dp)
                ) {
                    Text(
                        text = terminalOutput,
                        color = Color(0xFF00E5A0),
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(10.dp).verticalScroll(rememberScrollState())
                    )
                }
            }
        }

        if (scripts.isNotEmpty()) {
            item { SectionHeader("Saved Scripts (${scripts.size})") }
            items(scripts, key = { it.id }) { s ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${s.name} [${s.mode}]", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(s.command, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = { commandText = s.command; execMode = s.mode; execute(s.command) }) { Text("Run") }
                        IconButton(onClick = { scope.launch(Dispatchers.IO) { database.localScriptDao().deleteById(s.id) } }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete")
                        }
                    }
                }
            }
        }

        // APK Tracker & Native .so Library Scanner
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("APK Tracker & Native .so Forensics Scanner", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = forensicsPkg,
                        onValueChange = { forensicsPkg = it },
                        label = { Text("Installed Package Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                runCatching {
                                    forensicsReport = CellularLanEngine.scanApkForensics(context, forensicsPkg.trim())
                                }.onFailure { onShowMessage("Scan failed: ${it.message}") }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Scan APK Trackers & .so Libraries") }

                    forensicsReport?.let { rep ->
                        KeyValueRow("DEX Files", "${rep.dexCount}")
                        KeyValueRow("Native ABIs", rep.nativeAbis.ifEmpty { listOf("Pure JVM/Kotlin") }.joinToString(", "))
                        KeyValueRow(
                            "Detected Trackers",
                            rep.detectedTrackers.ifEmpty { listOf("None detected ✓") }.joinToString(", ")
                        )
                        if (rep.nativeLibs.isNotEmpty()) {
                            Text(
                                "Native .so (${rep.nativeLibs.size}): ${rep.nativeLibs.take(12).joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 4. PRIVACY & CRYPTO ADDON: Offline Password & 12/24-Word Recovery Seed Vault
// =================================================================================================

@Composable
fun PasswordAndSeedVaultTab(
    database: MultiToolDatabase,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val entries by remember(database) { database.passwordVaultDao().observeAll() }.collectAsStateWithLifecycle(emptyList())

    var label by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("PASSWORD") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Offline Password & Recovery Seed Vault", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                InlineFeatureGuideNote(
                    "TOTP 2FA generates offline 30-second codes, Duress PIN (in Settings & Security) opens an empty decoy vault if coerced, and .amtbackup archives encrypt everything with AES-256-GCM."
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = kind == "PASSWORD", onClick = { kind = "PASSWORD" }, label = { Text("Password") })
                    FilterChip(selected = kind == "SEED_PHRASE", onClick = { kind = "SEED_PHRASE" }, label = { Text("12/24-Word Seed") })
                }
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Service / Wallet Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username / Email (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = secret, onValueChange = { secret = it }, label = { Text(if (kind == "SEED_PHRASE") "Recovery Seed Words" else "Password / Passphrase") }, minLines = if (kind == "SEED_PHRASE") 3 else 1, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            secret = if (kind == "SEED_PHRASE") {
                                PasswordGenerator.generateDicewarePassphrase(wordCount = 12, separator = " ")
                            } else {
                                PasswordGenerator.generateDicewarePassphrase(wordCount = 5, separator = "-")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Diceware Gen") }
                    Button(
                        onClick = {
                            if (label.isNotBlank() && secret.isNotBlank()) {
                                scope.launch(Dispatchers.IO) {
                                    database.passwordVaultDao().insert(
                                        PasswordVaultEntity(
                                            label = label.trim(),
                                            username = username.trim(),
                                            secretValue = secret.trim(),
                                            kind = kind
                                        )
                                    )
                                }
                                label = ""
                                username = ""
                                secret = ""
                                onShowMessage("Saved to offline vault")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Save Entry") }
                }
            }
        }

        item { SectionHeader("Vault Entries (${entries.size})") }
        if (entries.isEmpty()) {
            item { EmptyStateCard("No saved passwords or recovery seeds yet.") }
        } else {
            items(entries, key = { it.id }) { e ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(e.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${e.kind} ${if (e.username.isNotBlank()) "• ${e.username}" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText(e.label, e.secretValue))
                                onShowMessage("Copied ${e.label} (auto-wipes in 30s)")
                                scope.launch {
                                    delay(30_000L)
                                    runCatching { cm.setPrimaryClip(ClipData.newPlainText("", "")) }
                                }
                            }
                        ) { Icon(Icons.Filled.ContentCopy, contentDescription = "Copy secret") }
                        IconButton(onClick = { scope.launch(Dispatchers.IO) { database.passwordVaultDao().deleteById(e.id) } }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete")
                        }
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 5. ACOUSTIC STUDIO ADDON: Chromatic Pitch Tuner, White/Pink/Brown Noise & Air-Gap FSK Modem
// =================================================================================================

@SuppressLint("MissingPermission")
@Composable
fun AcousticStudioV5Tab(
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Pitch Tuner
    var tunerRunning by remember { mutableStateOf(false) }
    var pitchReading by remember { mutableStateOf(PitchReading(0f, "--", 0f)) }

    // Noise Generator
    var activeNoise by remember { mutableStateOf<NoiseColor?>(null) }
    var noiseJob by remember { mutableStateOf<Job?>(null) }

    // FSK Air-Gap Modem
    var fskText by rememberSaveable { mutableStateOf("HELLO AIRGAP") }
    var ultrasonic by rememberSaveable { mutableStateOf(false) }
    var fskStatus by remember { mutableStateOf("") }

    val micPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) tunerRunning = true else onShowMessage("Microphone permission needed for live Pitch Tuner")
    }

    LaunchedEffect(tunerRunning) {
        if (!tunerRunning) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            val sr = 44100
            val bufSize = AudioRecord.getMinBufferSize(sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(4096)
            val rec = runCatching {
                AudioRecord(MediaRecorder.AudioSource.MIC, sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufSize)
            }.getOrNull() ?: return@withContext
            val samples = ShortArray(2048)
            try {
                rec.startRecording()
                while (isActive && tunerRunning) {
                    val read = rec.read(samples, 0, samples.size)
                    if (read > 512) {
                        val hz = AcousticStudioEngine.detectDominantPitchHz(samples, sr)
                        pitchReading = AcousticStudioEngine.frequencyToPitch(hz)
                    }
                    delay(120L)
                }
            } finally {
                runCatching { rec.stop(); rec.release() }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            tunerRunning = false
            noiseJob?.cancel()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Chromatic Pitch Tuner
        item {
            HeroWorkbenchCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Real-Time Chromatic Pitch Tuner (A4 = 440Hz)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(pitchReading.noteName, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(
                            String.format(Locale.US, "%.1f Hz  •  %+.1f cents", pitchReading.frequencyHz, pitchReading.centsOff),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Button(
                        onClick = {
                            if (tunerRunning) {
                                tunerRunning = false
                            } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                tunerRunning = true
                            } else {
                                micPerm.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    ) { Text(if (tunerRunning) "Stop Tuner" else "Start Tuner") }
                }
            }
        }

        // White / Pink / Brown Noise Synthesizer
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Mathematical Noise Generator (Offline Synth)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NoiseColor.entries.forEach { color ->
                            val selected = activeNoise == color
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    noiseJob?.cancel()
                                    if (selected) {
                                        activeNoise = null
                                    } else {
                                        activeNoise = color
                                        noiseJob = scope.launch { AcousticStudioEngine.streamNoise(color) }
                                    }
                                },
                                label = { Text(color.label.removeSuffix(" Noise")) }
                            )
                        }
                    }
                }
            }
        }

        // Air-Gap Acoustic / Ultrasonic FSK Data Modem
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Air-Gap Acoustic FSK Data Modem", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Encodes short text into dual-tone FSK audio chirps (1800/2400 Hz audible or 17.2/18.4 kHz ultrasonic) and verifies Goertzel decoding.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = fskText,
                        onValueChange = { fskText = it.take(64) },
                        label = { Text("Payload (max 64 bytes)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Ultrasonic Band (17.2 / 18.4 kHz)", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = ultrasonic, onCheckedChange = { ultrasonic = it })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                scope.launch {
                                    val pcm = AcousticStudioEngine.encodeTextToFskPcm(fskText, ultrasonic = ultrasonic)
                                    val verified = AcousticStudioEngine.decodeFskPcmToText(pcm, ultrasonic = ultrasonic)
                                    fskStatus = "Transmitting ${pcm.size} samples • Loopback decode: '$verified'"
                                    AcousticStudioEngine.playPcmOnce(pcm)
                                    onShowMessage("FSK acoustic chirp transmitted")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Transmit FSK Chirp") }
                    }
                    if (fskStatus.isNotEmpty()) {
                        Text(fskStatus, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 6. POCKET UTILITIES ADDON: Off-Grid Encrypted Mesh, Celestial Sun/Moon, Pedometer, Tamper & Dead-Man
// =================================================================================================

@Composable
fun OffGridMeshAndSurvivalTab(
    database: MultiToolDatabase,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val messages by remember(database) { database.meshMessageDao().observeAll() }.collectAsStateWithLifecycle(emptyList())

    // Celestial Sun/Moon
    var latText by rememberSaveable { mutableStateOf("37.7749") }
    var lonText by rememberSaveable { mutableStateOf("-122.4194") }
    val celestial = remember(latText, lonText) {
        OffGridMeshFieldEngine.computeCelestialBearings(
            latText.toDoubleOrNull() ?: 37.7749,
            lonText.toDoubleOrNull() ?: -122.4194
        )
    }

    // Encrypted Off-Grid Mesh
    var channelKey by rememberSaveable { mutableStateOf("OFFGRID-ALPHA") }
    var meshBody by remember { mutableStateOf("") }
    var decodeInput by remember { mutableStateOf("") }

    // Step Pedometer & Seismograph Perimeter Tamper Alarm
    var stepCount by remember { mutableFloatStateOf(0f) }
    var tamperArmed by remember { mutableStateOf(false) }
    var tamperTripped by remember { mutableStateOf(false) }
    var baselineAccel by remember { mutableFloatStateOf(9.81f) }

    // Dead-Man's Switch Countdown Siren
    var deadManSeconds by remember { mutableIntStateOf(0) }
    var deadManArmed by remember { mutableStateOf(false) }

    LaunchedEffect(deadManArmed) {
        if (!deadManArmed) return@LaunchedEffect
        while (isActive && deadManArmed && deadManSeconds > 0) {
            delay(1000L)
            deadManSeconds--
        }
        if (deadManArmed && deadManSeconds == 0) {
            runCatching {
                val tg = ToneGenerator(AudioManager.STREAM_ALARM, 100)
                tg.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 3000)
            }
            onShowMessage("DEAD-MAN'S SWITCH SIREN TRIGGERED!")
            deadManArmed = false
        }
    }

    DisposableEffect(tamperArmed) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val stepSensor = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        val accelSensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_STEP_COUNTER -> stepCount = event.values[0]
                    Sensor.TYPE_ACCELEROMETER -> {
                        val mag = sqrt(event.values[0] * event.values[0] + event.values[1] * event.values[1] + event.values[2] * event.values[2])
                        if (tamperArmed && !tamperTripped && abs(mag - baselineAccel) > 2.2f) {
                            tamperTripped = true
                            runCatching {
                                val tg = ToneGenerator(AudioManager.STREAM_ALARM, 100)
                                tg.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 1500)
                            }
                            onShowMessage("SEISMOGRAPH PERIMETER ALARM TRIPPED!")
                        } else if (!tamperArmed) {
                            baselineAccel = mag
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        stepSensor?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        accelSensor?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onDispose { sm.unregisterListener(listener) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Astronomical Sun/Moon Azimuth & Shadow Compass
        item {
            HeroWorkbenchCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.WbSunny, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Sun / Moon Azimuth & Shadow Compass", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = latText, onValueChange = { latText = it }, label = { Text("Lat") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = lonText, onValueChange = { lonText = it }, label = { Text("Lon") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                KeyValueRow("Sun Azimuth / Elevation", String.format(Locale.US, "%.1f° / %.1f°", celestial.sunAzimuthDeg, celestial.sunElevationDeg))
                KeyValueRow("Shadow Direction", String.format(Locale.US, "%.1f°", celestial.shadowAzimuthDeg))
                KeyValueRow("Lunar Phase", "${celestial.moonPhaseName} (${celestial.moonIlluminationPct}% lit)")
            }
        }

        // Seismograph Tamper Alarm, Step Pedometer & Dead-Man's Switch
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Perimeter Tamper, Pedometer & Dead-Man's Switch", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    KeyValueRow("Hardware Step Counter (Boot)", "${stepCount.toLong()} steps")
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Seismograph Perimeter Tamper Alarm", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Text(if (tamperTripped) "TRIPPED! Motion detected" else "Place phone flat; sounds siren on vibration.", style = MaterialTheme.typography.labelSmall, color = if (tamperTripped) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = tamperArmed, onCheckedChange = { tamperArmed = it; if (!it) tamperTripped = false })
                    }
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Dead-Man's Switch Check-In Siren", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Text(if (deadManArmed) "Siren in ${deadManSeconds}s — tap Check-In!" else "Auto-siren if you miss a timed check-in.", style = MaterialTheme.typography.labelSmall)
                        }
                        if (deadManArmed) {
                            Button(
                                onClick = { deadManArmed = false; deadManSeconds = 0; onShowMessage("Checked in safely") },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                            ) {
                                Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Check-In")
                            }
                        } else {
                            FilledTonalButton(onClick = { deadManSeconds = 60; deadManArmed = true }) { Text("Arm 60s") }
                        }
                    }
                }
            }
        }

        // Zero-Cloud AES-GCM Encrypted Off-Grid Mesh Relay
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Zero-Cloud Encrypted Mesh Packet Studio", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(value = channelKey, onValueChange = { channelKey = it }, label = { Text("Shared Channel Key") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = meshBody, onValueChange = { meshBody = it }, label = { Text("Message + Coordinates") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            if (meshBody.isNotBlank() && channelKey.length >= 4) {
                                val envelope = OffGridMeshFieldEngine.encryptMeshPacket(meshBody.trim(), channelKey)
                                scope.launch(Dispatchers.IO) {
                                    database.meshMessageDao().insert(
                                        MeshMessageEntity(
                                            senderAlias = "Local Node",
                                            body = meshBody.trim(),
                                            latitude = latText.toDoubleOrNull(),
                                            longitude = lonText.toDoubleOrNull(),
                                            encryptedEnvelope = envelope
                                        )
                                    )
                                }
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("MeshPacket", envelope))
                                meshBody = ""
                                onShowMessage("Encrypted DJMESH1 packet copied & logged")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Encrypt & Copy Mesh Packet") }

                    OutlinedTextField(value = decodeInput, onValueChange = { decodeInput = it }, label = { Text("Paste DJMESH1:... packet to decrypt") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(
                        onClick = {
                            val plain = OffGridMeshFieldEngine.decryptMeshPacket(decodeInput, channelKey)
                            onShowMessage(if (plain != null) "Decrypted: $plain" else "Wrong channel key or corrupted packet")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Decrypt Incoming Packet") }
                }
            }
        }

        if (messages.isNotEmpty()) {
            item { SectionHeader("Local Mesh Log (${messages.size})") }
            items(messages.take(10), key = { it.id }) { m ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(m.body, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        Text(m.encryptedEnvelope.take(48) + "…", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
