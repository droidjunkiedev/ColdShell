package com.droidjunkie.multitool.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Bitmap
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
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Choreographer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Wifi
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.droidjunkie.multitool.core.ApkInspector
import com.droidjunkie.multitool.core.CameraHardwareInspector
import com.droidjunkie.multitool.core.CoreClockInfo
import com.droidjunkie.multitool.core.CpuMemoryLab
import com.droidjunkie.multitool.core.DeviceDiagnostics
import com.droidjunkie.multitool.core.DeviceHardwareProfile
import com.droidjunkie.multitool.core.FileHashReport
import com.droidjunkie.multitool.core.FileHasher
import com.droidjunkie.multitool.core.InstalledAppDetails
import com.droidjunkie.multitool.core.InstalledAppSummary
import com.droidjunkie.multitool.core.PasswordGenerator
import com.droidjunkie.multitool.core.QrGenerator
import com.droidjunkie.multitool.core.StorageManager
import com.droidjunkie.multitool.core.ThermalZoneReading
import com.droidjunkie.multitool.core.WifiSecurity
import com.droidjunkie.multitool.data.AppPreferences
import com.droidjunkie.multitool.data.MultiToolDatabase
import com.droidjunkie.multitool.data.PreferencesManager
import com.droidjunkie.multitool.data.WifiCredentialEntity
import com.droidjunkie.multitool.ui.diagnostics.DeepBatteryAndRadioTab
import com.droidjunkie.multitool.ui.diagnostics.OledAndSensorBenchTab
import com.droidjunkie.multitool.ui.tools.ApkBundleAndBinaryAuditTab
import com.droidjunkie.multitool.ui.tools.StorageAndNetEngineeringTab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.log10
import kotlin.math.sqrt

// =================================================================================================
// 1. HARDWARE & SENSORS (Sub-Tabs: Battery & Power | Display & Touch | Sensors & Lab)
// =================================================================================================

@Composable
fun HardwareSensorsScreen(
    preferencesManager: PreferencesManager,
    preferences: AppPreferences,
    hardwareProfile: DeviceHardwareProfile,
    initialSubTab: Int = 0,
    onShowMessage: (String) -> Unit
) {
    val tabs = remember(hardwareProfile.isGoogleTensor) {
        buildList {
            add("Battery & Power")
            add("Battery & Radio Pro")
            add("CPU & Memory")
            add("Display & Touch")
            add("OLED & Calibration")
            add("Sensors & FFT")
            add("Camera2 & Ruler")
            add("Bench, Gamepad & HUD")
            if (hardwareProfile.isGoogleTensor) add("Tensor SoC Lab")
        }
    }
    var selectedTab by rememberSaveable { mutableIntStateOf(initialSubTab) }

    LaunchedEffect(initialSubTab, tabs.size) {
        if (initialSubTab in tabs.indices) selectedTab = initialSubTab
    }

    Column(modifier = Modifier.fillMaxSize()) {
        WorkbenchSubTabs(
            tabs = tabs,
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it }
        )
        when (selectedTab) {
            0 -> BatteryPowerTab(
                preferencesManager = preferencesManager,
                preferences = preferences,
                onShowMessage = onShowMessage
            )
            1 -> DeepBatteryAndRadioTab(onShowMessage = onShowMessage)
            2 -> CpuMemoryTab(onShowMessage = onShowMessage)
            3 -> DisplayTouchTab()
            4 -> OledAndSensorBenchTab(hardwareProfile = hardwareProfile, onShowMessage = onShowMessage)
            5 -> SensorsLabTab(onShowMessage = onShowMessage)
            6 -> Camera2RulerTab()
            7 -> BenchGamepadHudTab(onShowMessage = onShowMessage)
            else -> PixelTensorLabScreen(hardwareProfile = hardwareProfile, onShowMessage = onShowMessage)
        }
    }
}

@Composable
private fun CpuMemoryTab(onShowMessage: (String) -> Unit) {
    val context = LocalContext.current
    var isResumed by remember { mutableStateOf(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { isResumed = true }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { isResumed = false }

    var clocks by remember { mutableStateOf(CpuMemoryLab.readPerCoreClocks()) }
    var thermals by remember { mutableStateOf(CpuMemoryLab.readThermalZones(12)) }
    var ram by remember { mutableStateOf(CpuMemoryLab.readRamAndZram(context)) }

    LaunchedEffect(isResumed) {
        if (!isResumed) return@LaunchedEffect
        while (isActive) {
            val (c, t, r) = withContext(Dispatchers.IO) {
                Triple(
                    CpuMemoryLab.readPerCoreClocks(),
                    CpuMemoryLab.readThermalZones(12),
                    CpuMemoryLab.readRamAndZram(context)
                )
            }
            clocks = c
            thermals = t
            ram = r
            delay(1500L)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Text("RAM & ZRAM Swap Telemetry", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                InlineFeatureGuideNote(
                    "LTPO 120Hz Lock keeps supported panels at peak refresh rate (toggleable in Customization Studio). On GrapheneOS or hardened kernels, blocked sysfs/procfs nodes automatically show calm Kernel Protected badges."
                )
                KeyValueRow(
                    "Physical RAM Used",
                    "${StorageManager.formatBytes(ram.usedRamBytes)} / ${StorageManager.formatBytes(ram.totalRamBytes)}"
                )
                AccentProgressBar(progress = ram.usedRamFraction)
                KeyValueRow("Available RAM", StorageManager.formatBytes(ram.availRamBytes))
                KeyValueRow(
                    "ZRAM / Swap Used",
                    when {
                        ram.procMeminfoProtected -> "Hardened"
                        ram.swapTotalKb > 0L -> "${StorageManager.formatBytes(ram.zramUsedKb * 1024L)} / ${StorageManager.formatBytes(ram.swapTotalKb * 1024L)}"
                        else -> "No ZRAM swap reported"
                    }
                )
                Button(
                    onClick = {
                        val freed = CpuMemoryLab.triggerLocalMemoryTrim()
                        ram = CpuMemoryLab.readRamAndZram(context)
                        onShowMessage("Trimmed app heap (reclaimed ~${StorageManager.formatBytes(freed)})")
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Trim Memory Now")
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val allProtected = clocks.isNotEmpty() && clocks.all { it.kernelProtected }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Live Per-Core CPU Frequencies (${clocks.size} cores)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        if (allProtected) {
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)) {
                                Text(
                                    "Kernel Protected",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider()
                    if (allProtected) {
                        Text(
                            "Per-core cpufreq sysfs nodes are restricted by this hardened kernel (normal on GrapheneOS).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        clocks.forEach { core ->
                            val ratio = if (core.maxMhz > 0) (core.currentMhz.toFloat() / core.maxMhz.toFloat()).coerceIn(0f, 1f) else 0f
                            KeyValueRow(
                                "CPU ${core.coreIndex}",
                                if (core.kernelProtected) "Kernel Protected" else "${core.currentMhz} MHz (max ${core.maxMhz} MHz)"
                            )
                            AccentProgressBar(progress = ratio)
                        }
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Hardware Thermal Zones", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        if (thermals.isEmpty()) {
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)) {
                                Text(
                                    "Hardened",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider()
                    if (thermals.isEmpty()) {
                        Text(
                            "/sys/class/thermal/ is protected by kernel hardening. Battery temperature remains available in Battery & Power.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        thermals.forEach { z ->
                            KeyValueRow(z.name, String.format(Locale.US, "%.1f °C", z.tempCelsius), highlightError = z.tempCelsius >= 60f)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BatteryPowerTab(
    preferencesManager: PreferencesManager,
    preferences: AppPreferences,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var telemetry by remember { mutableStateOf(DeviceDiagnostics.readBatteryTelemetry(context)) }
    var showFahrenheit by rememberSaveable { mutableStateOf(false) }
    var lastAlertedKey by remember { mutableStateOf("") }

    fun triggerLocalChimeAndVibrate(reason: String) {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_ALARM, 85)
            tg.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 400)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(VibratorManager::class.java)
                vm?.defaultVibrator?.vibrate(VibrationEffect.createOneShot(300L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Vibrator::class.java)
                v?.vibrate(VibrationEffect.createOneShot(300L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
        onShowMessage(reason)
    }

    var isResumed by remember { mutableStateOf(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { isResumed = true }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { isResumed = false }

    LaunchedEffect(
        isResumed,
        preferences.batteryGuardEnabled,
        preferences.batteryChargeThresholdPct,
        preferences.thermalThresholdC
    ) {
        if (!isResumed) return@LaunchedEffect
        while (isActive) {
            val fresh = withContext(Dispatchers.IO) { DeviceDiagnostics.readBatteryTelemetry(context) }
            telemetry = fresh
            if (preferences.batteryGuardEnabled) {
                val chargeHit = fresh.statusLabel == "Charging" && fresh.levelPercent >= preferences.batteryChargeThresholdPct
                val thermalHit = fresh.tempCelsius >= preferences.thermalThresholdC
                val key = "${chargeHit}_${thermalHit}_${fresh.levelPercent}"
                if ((chargeHit || thermalHit) && key != lastAlertedKey) {
                    lastAlertedKey = key
                    val msg = buildString {
                        if (chargeHit) append("Charge reached ${fresh.levelPercent}% (limit ${preferences.batteryChargeThresholdPct}%)")
                        if (chargeHit && thermalHit) append(" • ")
                        if (thermalHit) append("Thermal spike ${String.format(Locale.US, "%.1f°C", fresh.tempCelsius)}")
                    }
                    triggerLocalChimeAndVibrate(msg)
                }
            }
            delay(1000L)
        }
    }

    val watts = (telemetry.voltageMv / 1000f) * (telemetry.currentMa / 1000f)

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
                        Icon(Icons.Filled.BatteryChargingFull, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("${telemetry.levelPercent}%", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            Text("${telemetry.statusLabel} • ${telemetry.pluggedLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    FilterChip(
                        selected = showFahrenheit,
                        onClick = { showFahrenheit = !showFahrenheit },
                        label = {
                            Text(
                                if (showFahrenheit) String.format(Locale.US, "%.1f °F", telemetry.tempFahrenheit)
                                else String.format(Locale.US, "%.1f °C", telemetry.tempCelsius)
                            )
                        }
                    )
                }
                AccentProgressBar(progress = telemetry.levelPercent / 100f)
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Battery & Thermal Guard", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Chimes & vibrates locally when charge or thermal limit is reached.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = preferences.batteryGuardEnabled,
                            onCheckedChange = { enabled ->
                                preferencesManager.update { it.copy(batteryGuardEnabled = enabled) }
                            }
                        )
                    }
                    HorizontalDivider()
                    Text("Charge Limit Alarm: ${preferences.batteryChargeThresholdPct}%", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = preferences.batteryChargeThresholdPct.toFloat(),
                        onValueChange = { v ->
                            preferencesManager.update { it.copy(batteryChargeThresholdPct = v.toInt().coerceIn(70, 95)) }
                        },
                        valueRange = 70f..95f
                    )
                    Text(String.format(Locale.US, "Thermal Spike Limit: %.1f °C", preferences.thermalThresholdC), style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = preferences.thermalThresholdC,
                        onValueChange = { v ->
                            preferencesManager.update { it.copy(thermalThresholdC = v.coerceIn(38f, 46f)) }
                        },
                        valueRange = 38f..46f
                    )
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Live Electrical Telemetry", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    HorizontalDivider()
                    KeyValueRow("Instant Current", String.format(Locale.US, "%.1f mA", telemetry.currentMa))
                    KeyValueRow("Average Current", String.format(Locale.US, "%.1f mA", telemetry.averageCurrentMa))
                    KeyValueRow("Voltage", "${telemetry.voltageMv} mV")
                    KeyValueRow("Estimated Power", String.format(Locale.US, "%.2f W", watts))
                    KeyValueRow(
                        "Temperature",
                        String.format(Locale.US, "%.1f °C / %.1f °F", telemetry.tempCelsius, telemetry.tempFahrenheit)
                    )
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Battery Health & Cycles", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    HorizontalDivider()
                    KeyValueRow("Battery Health", telemetry.healthLabel)
                    KeyValueRow("Charge Cycle Count", telemetry.cycleCount?.toString() ?: "Unavailable on this ROM/API")
                    KeyValueRow(
                        "Estimated Full Capacity",
                        telemetry.estimatedCapacityMah?.let { "$it mAh" } ?: "Unavailable"
                    )
                    KeyValueRow("Chemistry / Tech", telemetry.technology)
                }
            }
        }
    }
}

@Composable
private fun Camera2RulerTab() {
    val context = LocalContext.current
    val lenses = remember(context) { CameraHardwareInspector.inspectAllCameras(context) }
    val xdpi = remember(context) { context.resources.displayMetrics.xdpi.coerceAtLeast(160f) }
    var useInches by rememberSaveable { mutableStateOf(false) }
    var protractorAngle by remember { mutableFloatStateOf(45f) }
    val primaryCol = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Calibrated Screen Ruler (xdpi = ${xdpi.toInt()})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    FilterChip(
                        selected = useInches,
                        onClick = { useInches = !useInches },
                        label = { Text(if (useInches) "Inches" else "Millimeters") }
                    )
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    val pxPerInch = xdpi
                    val pxPerMm = pxPerInch / 25.4f
                    if (useInches) {
                        val stepPx = pxPerInch / 8f
                        var i = 0
                        while (i * stepPx < size.width) {
                            val x = i * stepPx
                            val tickH = when {
                                i % 8 == 0 -> 44f
                                i % 4 == 0 -> 32f
                                i % 2 == 0 -> 22f
                                else -> 14f
                            }
                            drawLine(
                                color = if (i % 8 == 0) primaryCol else onSurface.copy(alpha = 0.7f),
                                start = Offset(x, 0f),
                                end = Offset(x, tickH),
                                strokeWidth = if (i % 8 == 0) 3f else 1.5f
                            )
                            i++
                        }
                    } else {
                        var mm = 0
                        while (mm * pxPerMm < size.width) {
                            val x = mm * pxPerMm
                            val tickH = when {
                                mm % 10 == 0 -> 46f
                                mm % 5 == 0 -> 30f
                                else -> 16f
                            }
                            drawLine(
                                color = if (mm % 10 == 0) primaryCol else onSurface.copy(alpha = 0.7f),
                                start = Offset(x, 0f),
                                end = Offset(x, tickH),
                                strokeWidth = if (mm % 10 == 0) 3f else 1.5f
                            )
                            mm++
                        }
                    }
                }
                Text(
                    if (useInches) "Major ticks = 1 inch • Medium = 1/2 in • Small = 1/8 in"
                    else "Major ticks = 10 mm (1 cm) • Medium = 5 mm • Small = 1 mm",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Interactive Angle Protractor: ${protractorAngle.toInt()}°",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    ) {
                        val origin = Offset(size.width / 2f, size.height - 12f)
                        val radius = minOf(size.width / 2f - 16f, size.height - 24f)
                        drawArc(
                            color = onSurface.copy(alpha = 0.25f),
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = Offset(origin.x - radius, origin.y - radius),
                            size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                            style = Stroke(3f)
                        )
                        drawLine(onSurface.copy(alpha = 0.4f), Offset(origin.x - radius, origin.y), Offset(origin.x + radius, origin.y), 2f)
                        val rad = Math.toRadians(180.0 - protractorAngle.toDouble())
                        val end = Offset(
                            origin.x + radius * kotlin.math.cos(rad).toFloat(),
                            origin.y - radius * kotlin.math.sin(rad).toFloat()
                        )
                        drawLine(primaryCol, origin, end, 5f)
                        drawCircle(primaryCol, 7f, end)
                    }
                    Slider(
                        value = protractorAngle,
                        onValueChange = { protractorAngle = it },
                        valueRange = 0f..180f
                    )
                }
            }
        }

        item {
            SectionHeader(title = "Camera2 Hardware Lenses (${lenses.size})")
        }
        if (lenses.isEmpty()) {
            item { EmptyStateCard("No Camera2 lenses reported by CameraManager.") }
        } else {
            items(lenses, key = { it.cameraId }) { lens ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Camera #${lens.cameraId} • ${lens.facingLabel} (${lens.hardwareLevel})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        KeyValueRow("Sensor Size", lens.sensorSizeMm)
                        KeyValueRow("Focal Lengths", lens.focalLengthsMm)
                        KeyValueRow("Apertures", lens.apertures)
                        KeyValueRow("RAW (DNG) Support", if (lens.supportsRawDng) "Yes" else "No")
                        KeyValueRow("Flash Unit", if (lens.hasFlash) "Available" else "None")
                    }
                }
            }
        }
    }
}

@Composable
private fun DisplayTouchTab() {
    val context = LocalContext.current
    val diag = remember(context) { DeviceDiagnostics.readDisplayDiagnostics(context) }
    var showDeadPixelTest by remember { mutableStateOf(false) }
    var showTouchDigitizer by remember { mutableStateOf(false) }
    var showGrayUniformity by remember { mutableStateOf(false) }
    var showMotionJitter by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Text("Display, HDR & Widevine DRM", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                HorizontalDivider()
                KeyValueRow("Resolution", "${diag.widthPx} × ${diag.heightPx} px")
                KeyValueRow("Active Refresh Rate", String.format(Locale.US, "%.1f Hz", diag.activeRefreshRateHz))
                KeyValueRow(
                    "Supported Refresh Rates",
                    if (diag.supportedRefreshRatesHz.isNotEmpty()) {
                        diag.supportedRefreshRatesHz.joinToString(", ") { "${it.toInt()} Hz" }
                    } else "60 Hz"
                )
                KeyValueRow(
                    "HDR Capabilities",
                    if (diag.hdrTypes.isNotEmpty()) diag.hdrTypes.joinToString(", ") else "SDR only"
                )
                KeyValueRow("Widevine Security Level", diag.widevineLevel)
                KeyValueRow("Widevine CDM Version", diag.widevineVersion)
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Interactive Panel, OLED & Motion Tests", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Button(onClick = { showDeadPixelTest = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Dead-Pixel Color Cycler (R/G/B/W/Black)")
                    }
                    FilledTonalButton(onClick = { showGrayUniformity = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("OLED Gray Uniformity Slides (5%–50%)")
                    }
                    FilledTonalButton(onClick = { showMotionJitter = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("120Hz/165Hz Motion & Choreographer Jitter Test")
                    }
                    OutlinedButton(onClick = { showTouchDigitizer = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.TouchApp, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Multi-Touch Digitizer Grid")
                    }
                }
            }
        }
    }

    if (showDeadPixelTest) DeadPixelTestDialog(onDismiss = { showDeadPixelTest = false })
    if (showTouchDigitizer) MultiTouchDigitizerDialog(onDismiss = { showTouchDigitizer = false })
    if (showGrayUniformity) OledGrayUniformityDialog(onDismiss = { showGrayUniformity = false })
    if (showMotionJitter) MotionJitterTestDialog(onDismiss = { showMotionJitter = false })
}

@Composable
private fun OledGrayUniformityDialog(onDismiss: () -> Unit) {
    val grays = remember {
        listOf(
            "5% Gray (Low Brightness Banding)" to Color(0xFF0D0D0D),
            "10% Gray" to Color(0xFF1A1A1A),
            "15% Gray" to Color(0xFF262626),
            "25% Gray" to Color(0xFF404040),
            "50% Gray" to Color(0xFF808080)
        )
    }
    var idx by remember { mutableIntStateOf(0) }
    val (label, bg) = grays[idx]

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bg)
                .clickable { idx = (idx + 1) % grays.size }
        ) {
            Row(
                modifier = Modifier.align(Alignment.TopCenter).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("$label — Tap to cycle", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelLarge)
                IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White) }
            }
        }
    }
}

@Composable
private fun MotionJitterTestDialog(onDismiss: () -> Unit) {
    var measuredFps by remember { mutableFloatStateOf(0f) }
    var jitterMs by remember { mutableFloatStateOf(0f) }
    var phase by remember { mutableFloatStateOf(0f) }

    DisposableEffect(Unit) {
        val choreographer = Choreographer.getInstance()
        var lastNs = 0L
        var emaDeltaMs = 16.6f
        val callback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (lastNs != 0L) {
                    val deltaMs = (frameTimeNanos - lastNs) / 1_000_000f
                    if (deltaMs in 1f..200f) {
                        jitterMs = kotlin.math.abs(deltaMs - emaDeltaMs)
                        emaDeltaMs = emaDeltaMs * 0.9f + deltaMs * 0.1f
                        measuredFps = (1000f / emaDeltaMs).coerceIn(1f, 240f)
                        phase = (phase + deltaMs * 0.45f) % 1000f
                    }
                }
                lastNs = frameTimeNanos
                choreographer.postFrameCallback(this)
            }
        }
        choreographer.postFrameCallback(callback)
        onDispose { choreographer.removeFrameCallback(callback) }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val barW = 48f
                val x1 = (phase / 1000f) * size.width
                val x2 = ((phase * 2f) % 1000f / 1000f) * size.width
                drawRect(Color.Cyan, topLeft = Offset(x1, size.height * 0.3f), size = androidx.compose.ui.geometry.Size(barW, 120f))
                drawRect(Color.Green, topLeft = Offset(x2, size.height * 0.55f), size = androidx.compose.ui.geometry.Size(barW, 120f))
            }
            Row(
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(String.format(Locale.US, "%.1f FPS", measuredFps), color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(String.format(Locale.US, "Frame Jitter: %.2f ms", jitterMs), color = Color.Cyan, style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White) }
            }
        }
    }
}

@Composable
private fun DeadPixelTestDialog(onDismiss: () -> Unit) {
    val colors = remember {
        listOf(
            "Red" to Color.Red,
            "Green" to Color.Green,
            "Blue" to Color.Blue,
            "White" to Color.White,
            "Black" to Color.Black,
            "Cyan" to Color.Cyan,
            "Magenta" to Color.Magenta
        )
    }
    var idx by remember { mutableIntStateOf(0) }
    val (label, bg) = colors[idx]
    val textColor = if (bg == Color.White || bg == Color.Green || bg == Color.Cyan) Color.Black else Color.White

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bg)
                .clickable { idx = (idx + 1) % colors.size }
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "$label (${idx + 1}/${colors.size}) — Tap screen to cycle",
                    color = textColor.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.labelLarge
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = textColor)
                }
            }
        }
    }
}

@Composable
private fun MultiTouchDigitizerDialog(onDismiss: () -> Unit) {
    val activePointers = remember { mutableStateMapOf<Long, Offset>() }
    val pointerPalette = remember {
        listOf(Color.Cyan, Color.Green, Color.Yellow, Color.Magenta, Color(0xFFFF6D00), Color(0xFF448AFF))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            activePointers.clear()
                            event.changes.forEach { change ->
                                if (change.pressed) {
                                    activePointers[change.id.value] = change.position
                                }
                            }
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 80f
                var x = 0f
                while (x < size.width) {
                    drawLine(Color.White.copy(alpha = 0.12f), Offset(x, 0f), Offset(x, size.height))
                    x += step
                }
                var y = 0f
                while (y < size.height) {
                    drawLine(Color.White.copy(alpha = 0.12f), Offset(0f, y), Offset(size.width, y))
                    y += step
                }

                activePointers.entries.forEachIndexed { idx, (_, pos) ->
                    val col = pointerPalette[idx % pointerPalette.size]
                    drawLine(col.copy(alpha = 0.45f), Offset(pos.x, 0f), Offset(pos.x, size.height), strokeWidth = 2f)
                    drawLine(col.copy(alpha = 0.45f), Offset(0f, pos.y), Offset(size.width, pos.y), strokeWidth = 2f)
                    drawCircle(col, radius = 64f, center = pos, style = Stroke(width = 5f))
                    drawCircle(col.copy(alpha = 0.3f), radius = 34f, center = pos)
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Active Touches: ${activePointers.size}",
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun SensorsLabTab(onShowMessage: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pitchDeg by remember { mutableFloatStateOf(0f) }
    var rollDeg by remember { mutableFloatStateOf(0f) }
    var gForce by remember { mutableFloatStateOf(1f) }
    var peakGForce by remember { mutableFloatStateOf(1f) }
    var vibrationHz by remember { mutableFloatStateOf(0f) }
    var lux by remember { mutableFloatStateOf(0f) }
    var hasLuxSensor by remember { mutableStateOf(false) }

    var magX by remember { mutableFloatStateOf(0f) }
    var magY by remember { mutableFloatStateOf(0f) }
    var magZ by remember { mutableFloatStateOf(0f) }
    var magBaseline by remember { mutableFloatStateOf(48f) }
    var hasMagSensor by remember { mutableStateOf(false) }

    var micRunning by remember { mutableStateOf(false) }
    var currentDb by remember { mutableFloatStateOf(0f) }
    var peakDb by remember { mutableFloatStateOf(0f) }
    var fftBins by remember { mutableStateOf(List(24) { 0f }) }
    var micJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(context) {
        val sm = context.getSystemService(SensorManager::class.java)
        val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val light = sm?.getDefaultSensor(Sensor.TYPE_LIGHT)
        val mag = sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        hasLuxSensor = light != null
        hasMagSensor = mag != null
        var prevDelta = 0f
        var crossings = 0
        var windowStartMs = System.currentTimeMillis()

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> {
                        val ax = event.values[0]
                        val ay = event.values[1]
                        val az = event.values[2]
                        pitchDeg = Math.toDegrees(atan2(ay.toDouble(), sqrt((ax * ax + az * az).toDouble()))).toFloat()
                        rollDeg = Math.toDegrees(atan2(-ax.toDouble(), az.toDouble())).toFloat()
                        val g = (sqrt((ax * ax + ay * ay + az * az).toDouble()) / 9.80665).toFloat()
                        gForce = g
                        if (g > peakGForce) peakGForce = g
                        val delta = g - 1f
                        if ((prevDelta < 0f && delta > 0.02f) || (prevDelta > 0f && delta < -0.02f)) {
                            crossings++
                        }
                        prevDelta = delta
                        val now = System.currentTimeMillis()
                        if (now - windowStartMs >= 1000L) {
                            vibrationHz = crossings / 2f
                            crossings = 0
                            windowStartMs = now
                        }
                    }
                    Sensor.TYPE_LIGHT -> lux = event.values[0]
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        magX = event.values[0]
                        magY = event.values[1]
                        magZ = event.values[2]
                    }
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        accel?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
        light?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        mag?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }

        onDispose {
            sm?.unregisterListener(listener)
            micJob?.cancel()
            micRunning = false
        }
    }

    @SuppressLint("MissingPermission")
    fun startDecibelMeter() {
        micJob?.cancel()
        micRunning = true
        peakDb = 0f
        micJob = scope.launch(Dispatchers.IO) {
            val sampleRate = 44100
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf
                )
            }.getOrNull()

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                withContext(Dispatchers.Main) {
                    micRunning = false
                    onShowMessage("Unable to initialize microphone")
                }
                return@launch
            }

            val buffer = ShortArray(minBuf / 2)
            try {
                recorder.startRecording()
                while (isActive) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var sumSq = 0.0
                        for (i in 0 until read) {
                            val s = buffer[i].toDouble()
                            sumSq += s * s
                        }
                        val rms = sqrt(sumSq / read).coerceAtLeast(1.0)
                        val db = (20.0 * log10(rms / 32767.0) + 96.0).toFloat().coerceIn(0f, 120f)
                        val spectrum = CpuMemoryLab.computeMagnitudeSpectrum(buffer, binCount = 24)
                        withContext(Dispatchers.Main) {
                            currentDb = db
                            if (db > peakDb) peakDb = db
                            fftBins = spectrum
                        }
                    }
                    delay(70L)
                }
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
            }
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startDecibelMeter() else onShowMessage("Microphone permission denied")
    }

    val magTotal = sqrt(magX * magX + magY * magY + magZ * magZ)
    val magDelta = magTotal - magBaseline
    val isLevel = kotlin.math.abs(pitchDeg) < 1.5f && kotlin.math.abs(rollDeg) < 1.5f
    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Bubble Level & Inclinometer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Canvas(modifier = Modifier.size(160.dp)) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val radius = size.minDimension / 2f - 8f
                        drawCircle(onSurface.copy(alpha = 0.25f), radius = radius, center = center, style = Stroke(3f))
                        drawCircle(onSurface.copy(alpha = 0.25f), radius = radius * 0.45f, center = center, style = Stroke(2f))
                        drawLine(onSurface.copy(alpha = 0.2f), Offset(center.x - radius, center.y), Offset(center.x + radius, center.y))
                        drawLine(onSurface.copy(alpha = 0.2f), Offset(center.x, center.y - radius), Offset(center.x, center.y + radius))

                        val dx = (rollDeg / 45f).coerceIn(-1f, 1f) * (radius - 20f)
                        val dy = (pitchDeg / 45f).coerceIn(-1f, 1f) * (radius - 20f)
                        val bubbleColor = if (isLevel) Color(0xFF00C853) else primaryColor
                        drawCircle(bubbleColor, radius = 18f, center = Offset(center.x + dx, center.y + dy))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Text(String.format(Locale.US, "Pitch: %.1f°", pitchDeg), fontWeight = FontWeight.Medium)
                        Text(String.format(Locale.US, "Roll: %.1f°", rollDeg), fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("G-Force & Vibration Meter", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = { peakGForce = gForce }) { Text("Reset Peak") }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(String.format(Locale.US, "%.2f g (Peak %.2f g)", gForce, peakGForce), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = primaryColor)
                        Text(String.format(Locale.US, "%.1f Hz", vibrationHz), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    AccentProgressBar(progress = (gForce / 4f).coerceIn(0f, 1f))
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Live Decibel Meter & Audio FFT Spectrum (Never Saved)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(String.format(Locale.US, "%.1f dB", currentDb), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text(String.format(Locale.US, "Peak: %.1f dB", peakDb), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(onClick = {
                            if (micRunning) {
                                micJob?.cancel()
                                micRunning = false
                            } else {
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                                    PackageManager.PERMISSION_GRANTED
                                ) {
                                    startDecibelMeter()
                                } else {
                                    audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        }) {
                            Icon(if (micRunning) Icons.Filled.MicOff else Icons.Filled.Mic, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (micRunning) "Stop" else "Start")
                        }
                    }
                    AccentProgressBar(progress = (currentDb / 110f).coerceIn(0f, 1f))
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(72.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        val count = fftBins.size.coerceAtLeast(1)
                        val gap = 4f
                        val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
                        fftBins.forEachIndexed { idx, mag ->
                            val h = (mag.coerceIn(0.04f, 1f)) * size.height
                            drawRect(
                                color = primaryColor,
                                topLeft = Offset(idx * (barW + gap), size.height - h),
                                size = androidx.compose.ui.geometry.Size(barW, h)
                            )
                        }
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ambient Light (Lux)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    if (hasLuxSensor) {
                        Text(String.format(Locale.US, "%.1f lx", lux), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        AccentProgressBar(progress = (lux / 2000f).coerceIn(0f, 1f))
                    } else {
                        Text("No light sensor available on this device.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Magnetometer / Stud Spike (µT)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = { magBaseline = magTotal }) { Text("Zero Baseline") }
                    }
                    if (hasMagSensor) {
                        val spike = kotlin.math.abs(magDelta) > 25f
                        Text(
                            text = String.format(Locale.US, "%.1f µT (Δ %+.1f µT)", magTotal, magDelta),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (spike) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                        AccentProgressBar(progress = (magTotal / 200f).coerceIn(0f, 1f))
                        Text(
                            String.format(Locale.US, "X: %.1f  Y: %.1f  Z: %.1f µT", magX, magY, magZ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text("No magnetometer sensor available on this device.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 2. SYSTEM & FILES (Sub-Tabs: APK Inspector | File Hasher | Credentials & Keys)
// =================================================================================================

@Composable
fun SystemFilesScreen(
    database: MultiToolDatabase,
    initialSubTab: Int = 0,
    externalPdfUri: Uri? = null,
    onConsumedExternalPdf: () -> Unit = {},
    onOpenInBuiltInReader: (java.io.File, String) -> Unit = { _, _ -> },
    onSendToMediaScrubber: (java.io.File) -> Unit = {},
    onShowMessage: (String) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(initialSubTab) }
    var pendingPdfUri by remember { mutableStateOf<Uri?>(null) }
    var pendingHashUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(initialSubTab) {
        if (initialSubTab in 0..6) selectedTab = initialSubTab
    }
    LaunchedEffect(externalPdfUri) {
        if (externalPdfUri != null) {
            pendingPdfUri = externalPdfUri
            selectedTab = 1
            onConsumedExternalPdf()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        WorkbenchSubTabs(
            tabs = listOf(
                "File Explorer",
                "PDF Reader",
                "APK Inspector",
                "Bundle & Binary Audit",
                "Storage & Net Eng",
                "File Hasher",
                "Credentials & Keys"
            ),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it }
        )
        when (selectedTab) {
            0 -> FileExplorerScreen(
                onOpenPdfUri = { uri ->
                    pendingPdfUri = uri
                    selectedTab = 1
                },
                onOpenInBuiltInReader = onOpenInBuiltInReader,
                onSendToMediaScrubber = onSendToMediaScrubber,
                onHashFileUri = { uri ->
                    pendingHashUri = uri
                    selectedTab = 5
                },
                onInspectApkFile = { file ->
                    onShowMessage("Switched to APK Inspector (${file.name})")
                    selectedTab = 2
                },
                onShowMessage = onShowMessage
            )

            1 -> PdfReaderScreen(
                externalPdfUri = pendingPdfUri,
                onConsumedExternalPdf = { pendingPdfUri = null },
                onShowMessage = onShowMessage
            )

            2 -> ApkInspectorTab(onShowMessage = onShowMessage)
            3 -> ApkBundleAndBinaryAuditTab(onShowMessage = onShowMessage)
            4 -> StorageAndNetEngineeringTab(onShowMessage = onShowMessage)
            5 -> FileHasherTab(
                externalFileUri = pendingHashUri,
                onConsumedExternalUri = { pendingHashUri = null },
                onShowMessage = onShowMessage
            )

            else -> CredentialsKeysTab(database = database, onShowMessage = onShowMessage)
        }
    }
}

@Composable
private fun ApkInspectorTab(onShowMessage: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var includeSystem by rememberSaveable { mutableStateOf(false) }
    var search by rememberSaveable { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<InstalledAppSummary>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var selectedDetails by remember { mutableStateOf<InstalledAppDetails?>(null) }
    var extractedApks by remember { mutableStateOf<List<File>>(emptyList()) }

    fun refreshExtracted() {
        scope.launch {
            extractedApks = withContext(Dispatchers.IO) { ApkInspector.listExtractedApks(context) }
        }
    }

    LaunchedEffect(includeSystem) {
        isLoading = true
        apps = ApkInspector.loadInstalledApps(context, includeSystem = includeSystem)
        isLoading = false
    }

    LaunchedEffect(Unit) { refreshExtracted() }

    val filtered = remember(apps, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) apps
        else apps.filter { it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("Search packages (${filtered.size})") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                FilterChip(
                    selected = includeSystem,
                    onClick = { includeSystem = !includeSystem },
                    label = { Text("System") }
                )
            }
        }

        if (extractedApks.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Extracted APKs in filesDir/apks/ (${extractedApks.size})",
                    showClear = true,
                    onClear = {
                        scope.launch {
                            withContext(Dispatchers.IO) { extractedApks.forEach { ApkInspector.deleteExtractedApk(it) } }
                            refreshExtracted()
                        }
                    }
                )
            }
            items(extractedApks, key = { it.absolutePath }) { apk ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Android, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(apk.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(StorageManager.formatBytes(apk.length()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = {
                            shareFileUri(
                                context,
                                ApkInspector.getShareUri(context, apk),
                                "application/vnd.android.package-archive",
                                "Share APK"
                            )
                        }) { Icon(Icons.Filled.Share, contentDescription = "Share APK") }
                        IconButton(onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) { ApkInspector.deleteExtractedApk(apk) }
                                refreshExtracted()
                            }
                        }) { Icon(Icons.Filled.Delete, contentDescription = "Delete APK") }
                    }
                }
            }
        }

        if (isLoading) {
            item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        } else {
            items(filtered, key = { it.packageName }) { app ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            scope.launch {
                                selectedDetails = ApkInspector.inspectAppDetails(context, app)
                            }
                        }
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.appName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "v${app.versionName} (${app.versionCode}) • min ${app.minSdk} / target ${app.targetSdk} • ${StorageManager.formatBytes(app.apkSizeBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }

    selectedDetails?.let { details ->
        Dialog(onDismissRequest = { selectedDetails = null }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                LazyColumn(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(details.summary.appName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(details.summary.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { selectedDetails = null }) {
                                Icon(Icons.Filled.Close, contentDescription = "Close")
                            }
                        }
                    }
                    item {
                        KeyValueRow("Version", "${details.summary.versionName} (${details.summary.versionCode})")
                        KeyValueRow("SDK Targets", "minSdk ${details.summary.minSdk} / targetSdk ${details.summary.targetSdk}")
                        KeyValueRow("APK Size", StorageManager.formatBytes(details.summary.apkSizeBytes))
                    }
                    item {
                        Text("Signing Certificate SHA-256", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    copyToClipboard(context, "SHA-256", details.signingSha256)
                                    onShowMessage("Copied SHA-256 fingerprint")
                                }
                        ) {
                            Text(
                                text = details.signingSha256,
                                modifier = Modifier.padding(10.dp),
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    item {
                        Button(
                            onClick = {
                                scope.launch {
                                    runCatching { ApkInspector.extractBaseApk(context, details.summary) }
                                        .onSuccess { file ->
                                            refreshExtracted()
                                            onShowMessage("Extracted ${file.name}")
                                        }
                                        .onFailure { onShowMessage("Extract failed: ${it.message}") }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Extract Base APK to filesDir/apks/")
                        }
                    }
                    item {
                        Text("Requested Permissions (${details.requestedPermissions.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    }
                    if (details.requestedPermissions.isEmpty()) {
                        item { Text("None declared", style = MaterialTheme.typography.bodySmall) }
                    } else {
                        items(details.requestedPermissions) { perm ->
                            Text(perm, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FileHasherTab(
    externalFileUri: Uri? = null,
    onConsumedExternalUri: () -> Unit = {},
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var report by remember { mutableStateOf<FileHashReport?>(null) }
    var isHashing by remember { mutableStateOf(false) }
    var compareHash by rememberSaveable { mutableStateOf("") }

    fun hashUri(uri: Uri) {
        scope.launch {
            isHashing = true
            runCatching { FileHasher.computeHashes(context, uri) }
                .onSuccess { report = it }
                .onFailure { onShowMessage("Hash failed: ${it.message}") }
            isHashing = false
        }
    }

    LaunchedEffect(externalFileUri) {
        if (externalFileUri != null) {
            hashUri(externalFileUri)
            onConsumedExternalUri()
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) hashUri(uri)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Text("Offline Cryptographic File Hasher", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Streams any file via Storage Access Framework to compute MD5, SHA-1, SHA-256, and SHA-512 in a single pass.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    enabled = !isHashing,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (report == null) "Select File to Hash" else "Hash Another File")
                }
            }
        }

        if (isHashing) {
            item {
                Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }

        report?.let { r ->
            item {
                val matchedAlgo = r.matchingAlgorithm(compareHash)
                val hasInput = compareHash.trim().isNotEmpty()
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(r.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("Size: ${StorageManager.formatBytes(r.sizeBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        OutlinedTextField(
                            value = compareHash,
                            onValueChange = { compareHash = it },
                            label = { Text("Paste expected checksum to verify") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )

                        if (hasInput) {
                            val matchBg = if (matchedAlgo != null) Color(0xFF1B5E20) else MaterialTheme.colorScheme.errorContainer
                            val matchFg = if (matchedAlgo != null) Color.White else MaterialTheme.colorScheme.onErrorContainer
                            Surface(
                                color = matchBg,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (matchedAlgo != null) Icons.Filled.CheckCircle else Icons.Filled.Error,
                                        contentDescription = null,
                                        tint = matchFg
                                    )
                                    Text(
                                        text = if (matchedAlgo != null) "MATCHED ($matchedAlgo)" else "MISMATCH — Hash does not match any algorithm",
                                        color = matchFg,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }

                        HorizontalDivider()
                        HashDigestRow("MD5", r.md5) {
                            copyToClipboard(context, "MD5", r.md5)
                            onShowMessage("Copied MD5")
                        }
                        HashDigestRow("SHA-1", r.sha1) {
                            copyToClipboard(context, "SHA-1", r.sha1)
                            onShowMessage("Copied SHA-1")
                        }
                        HashDigestRow("SHA-256", r.sha256) {
                            copyToClipboard(context, "SHA-256", r.sha256)
                            onShowMessage("Copied SHA-256")
                        }
                        HashDigestRow("SHA-512", r.sha512) {
                            copyToClipboard(context, "SHA-512", r.sha512)
                            onShowMessage("Copied SHA-512")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HashDigestRow(label: String, digest: String, onCopy: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onCopy)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy $label", modifier = Modifier.size(16.dp))
        }
        Text(digest, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun CredentialsKeysTab(
    database: MultiToolDatabase,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val wifiDao = remember(database) { database.wifiCredentialDao() }
    val savedWifis by wifiDao.observeAll().collectAsStateWithLifecycle(emptyList())

    // Password / Diceware state
    var dicewareMode by rememberSaveable { mutableStateOf(false) }
    var passLen by rememberSaveable { mutableFloatStateOf(20f) }
    var incUpper by rememberSaveable { mutableStateOf(true) }
    var incLower by rememberSaveable { mutableStateOf(true) }
    var incDigits by rememberSaveable { mutableStateOf(true) }
    var incSymbols by rememberSaveable { mutableStateOf(true) }
    var exclAmbiguous by rememberSaveable { mutableStateOf(true) }
    var diceWords by rememberSaveable { mutableFloatStateOf(5f) }
    var diceCap by rememberSaveable { mutableStateOf(true) }
    var diceDigit by rememberSaveable { mutableStateOf(true) }
    var generatedSecret by rememberSaveable {
        mutableStateOf(PasswordGenerator.generatePassword(20))
    }
    var wipeCountdown by remember { mutableIntStateOf(0) }
    var wipeJob by remember { mutableStateOf<Job?>(null) }

    // Wi-Fi QR Vault state
    var ssid by rememberSaveable { mutableStateOf("") }
    var wifiPass by rememberSaveable { mutableStateOf("") }
    var wifiSec by rememberSaveable { mutableStateOf(WifiSecurity.WPA) }
    var wifiHidden by rememberSaveable { mutableStateOf(false) }
    var wifiNotes by rememberSaveable { mutableStateOf("") }
    var activeWifiQr by remember { mutableStateOf<Pair<String, Bitmap>?>(null) }

    fun regenerateSecret() {
        generatedSecret = if (dicewareMode) {
            PasswordGenerator.generateDicewarePassphrase(
                wordCount = diceWords.toInt(),
                capitalize = diceCap,
                appendDigit = diceDigit
            )
        } else {
            PasswordGenerator.generatePassword(
                length = passLen.toInt(),
                includeLower = incLower,
                includeUpper = incUpper,
                includeDigits = incDigits,
                includeSymbols = incSymbols,
                excludeAmbiguous = exclAmbiguous
            )
        }
    }

    fun copySecretWith30sWipe(secret: String) {
        copyToClipboard(context, "Secret", secret, sensitive = true)
        onShowMessage("Copied — clipboard auto-wipes in 30s")
        wipeJob?.cancel()
        wipeJob = scope.launch {
            for (sec in 30 downTo 1) {
                wipeCountdown = sec
                delay(1000L)
            }
            clearClipboardIfMatches(context, secret)
            wipeCountdown = 0
            onShowMessage("Clipboard wiped")
        }
    }

    fun showWifiQr(entity: WifiCredentialEntity) {
        val sec = WifiSecurity.entries.firstOrNull { it.qrToken.equals(entity.security, true) || it.name == entity.security }
            ?: WifiSecurity.WPA
        val payload = QrGenerator.buildWifiPayload(entity.ssid, entity.password, sec, entity.hidden)
        scope.launch {
            runCatching { withContext(Dispatchers.Default) { QrGenerator.generateQrBitmap(payload) } }
                .onSuccess { activeWifiQr = entity.ssid to it }
                .onFailure { onShowMessage("QR error: ${it.message}") }
        }
    }

    val entropyBits = if (dicewareMode) {
        PasswordGenerator.estimateDicewareEntropyBits(diceWords.toInt(), diceDigit)
    } else {
        PasswordGenerator.estimatePasswordEntropyBits(passLen.toInt(), incLower, incUpper, incDigits, incSymbols, exclAmbiguous)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroWorkbenchCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("SecureRandom Key & Passphrase", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(String.format(Locale.US, "~%.0f bits", entropyBits), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !dicewareMode, onClick = { dicewareMode = false; regenerateSecret() }, label = { Text("Random Password") })
                    FilterChip(selected = dicewareMode, onClick = { dicewareMode = true; regenerateSecret() }, label = { Text("Diceware Passphrase") })
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = generatedSecret,
                        modifier = Modifier.padding(14.dp),
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (!dicewareMode) {
                    Text("Length: ${passLen.toInt()}", style = MaterialTheme.typography.labelMedium)
                    Slider(value = passLen, onValueChange = { passLen = it; regenerateSecret() }, valueRange = 8f..64f)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        FilterChip(selected = incUpper, onClick = { incUpper = !incUpper; regenerateSecret() }, label = { Text("A-Z") })
                        FilterChip(selected = incLower, onClick = { incLower = !incLower; regenerateSecret() }, label = { Text("a-z") })
                        FilterChip(selected = incDigits, onClick = { incDigits = !incDigits; regenerateSecret() }, label = { Text("0-9") })
                        FilterChip(selected = incSymbols, onClick = { incSymbols = !incSymbols; regenerateSecret() }, label = { Text("!@#") })
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Exclude ambiguous (O/0, l/1)", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = exclAmbiguous, onCheckedChange = { exclAmbiguous = it; regenerateSecret() })
                    }
                } else {
                    Text("Words: ${diceWords.toInt()}", style = MaterialTheme.typography.labelMedium)
                    Slider(value = diceWords, onValueChange = { diceWords = it; regenerateSecret() }, valueRange = 3f..10f)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = diceCap, onClick = { diceCap = !diceCap; regenerateSecret() }, label = { Text("Capitalize") })
                        FilterChip(selected = diceDigit, onClick = { diceDigit = !diceDigit; regenerateSecret() }, label = { Text("Append Digit") })
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { regenerateSecret() }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Generate")
                    }
                    Button(onClick = { copySecretWith30sWipe(generatedSecret) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (wipeCountdown > 0) "Wipes in ${wipeCountdown}s" else "Copy (30s Wipe)")
                    }
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Local Wi-Fi QR Vault", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(value = ssid, onValueChange = { ssid = it }, label = { Text("Wi-Fi SSID") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(
                        value = wifiPass,
                        onValueChange = { wifiPass = it },
                        label = { Text("Password") },
                        enabled = wifiSec != WifiSecurity.OPEN,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WifiSecurity.entries.forEach { sec ->
                            FilterChip(selected = wifiSec == sec, onClick = { wifiSec = sec }, label = { Text(sec.displayLabel) })
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Hidden SSID", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = wifiHidden, onCheckedChange = { wifiHidden = it })
                    }
                    OutlinedTextField(value = wifiNotes, onValueChange = { wifiNotes = it }, label = { Text("Notes (e.g. Guest VLAN)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Button(
                        onClick = {
                            val entity = WifiCredentialEntity(
                                ssid = ssid.trim(),
                                password = if (wifiSec == WifiSecurity.OPEN) "" else wifiPass,
                                security = wifiSec.qrToken,
                                hidden = wifiHidden,
                                notes = wifiNotes.trim()
                            )
                            scope.launch {
                                wifiDao.insert(entity)
                                showWifiQr(entity)
                                ssid = ""
                                wifiPass = ""
                                wifiNotes = ""
                                onShowMessage("Saved Wi-Fi credential to local Room vault")
                            }
                        },
                        enabled = ssid.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Save & Generate Wi-Fi QR")
                    }
                }
            }
        }

        activeWifiQr?.let { (networkName, bmp) ->
            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Scan to Join: $networkName", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Box(modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White).padding(10.dp)) {
                            Image(bitmap = bmp.asImageBitmap(), contentDescription = "Wi-Fi QR", modifier = Modifier.size(200.dp))
                        }
                        FilledTonalButton(onClick = {
                            scope.launch {
                                runCatching { QrGenerator.saveQrToShareUri(context, bmp) }
                                    .onSuccess { shareFileUri(context, it, "image/png", "Share Wi-Fi QR") }
                            }
                        }) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Share Wi-Fi QR")
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Saved Wi-Fi Networks (${savedWifis.size})",
                showClear = savedWifis.isNotEmpty(),
                onClear = { scope.launch { wifiDao.clearAll() } }
            )
        }
        if (savedWifis.isEmpty()) {
            item { EmptyStateCard("Save home/guest/lab Wi-Fi credentials offline to generate instant join QR codes.") }
        } else {
            items(savedWifis, key = { it.id }) { wifi ->
                Card(modifier = Modifier.fillMaxWidth().clickable { showWifiQr(wifi) }) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Wifi, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(wifi.ssid, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                buildString {
                                    append(wifi.security)
                                    if (wifi.hidden) append(" • Hidden")
                                    if (wifi.notes.isNotBlank()) append(" • ${wifi.notes}")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { showWifiQr(wifi) }) { Icon(Icons.Filled.QrCode2, contentDescription = "Show QR") }
                        IconButton(onClick = { scope.launch { wifiDao.deleteById(wifi.id) } }) { Icon(Icons.Filled.Delete, contentDescription = "Delete") }
                    }
                }
            }
        }
    }
}
