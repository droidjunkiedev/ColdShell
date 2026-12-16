package com.droidjunkie.multitool.diagnostics

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellSignalStrengthNr
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.droidjunkie.multitool.core.CrashLogger
import com.droidjunkie.multitool.core.DeviceDiagnostics
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class DeepBatteryAnalytics(
    val levelPct: Int,
    val statusLabel: String,
    val voltageMv: Int,
    val currentMa: Float,
    val wattageW: Float,
    val tempC: Float,
    val thermalAlertLabel: String,
    val cycleCount: Int?,
    val designCapacityMah: Int?,
    val estimatedFullMah: Int?,
    val healthPct: Int?,
    val sysfsProtected: Boolean
)

data class RadioSignalSnapshot(
    val networkType: String,
    val bandInfo: String,
    val rsrpDbm: Int?,
    val rsrqDb: Int?,
    val sinrDb: Int?,
    val signalQualityLabel: String,
    val permissionGranted: Boolean
)

data class WifiChannelCongestion(
    val bandLabel: String,
    val channel: Int,
    val frequencyMhz: Int,
    val networkCount: Int,
    val strongestDbm: Int
)

data class SensorCalibrationSnapshot(
    val hasGyroscope: Boolean,
    val hasMagnetometer: Boolean,
    val hasAccelerometer: Boolean,
    val hasBarometer: Boolean
)

/**
 * Deep Hardware, Battery Analytics, 5G NR/LTE & Wi-Fi 6E/7 Analyzer, and Sensor Calibration Engine.
 * Zero-panic hardened fallbacks on GrapheneOS and restricted kernels.
 */
object DeepDiagnosticsEngine {

    fun readBatteryAnalytics(context: Context): DeepBatteryAnalytics {
        val base = DeviceDiagnostics.readBatteryTelemetry(context)
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager

        val designMah = readDesignCapacityMah(context)
        val sysfsFullUah = readSysfsInt("/sys/class/power_supply/battery/charge_full")
        val chargeCounterUah = runCatching {
            bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
        }.getOrNull()?.takeIf { it > 0 }

        val actualFullMah = when {
            sysfsFullUah != null && sysfsFullUah > 100_000 -> sysfsFullUah / 1000
            sysfsFullUah != null && sysfsFullUah > 500 -> sysfsFullUah
            chargeCounterUah != null && base.levelPercent > 15 -> {
                ((chargeCounterUah / 1000.0) / (base.levelPercent / 100.0)).roundToInt()
            }
            else -> base.estimatedCapacityMah
        }

        val healthPct = if (designMah != null && designMah > 0 && actualFullMah != null && actualFullMah > 0) {
            ((actualFullMah.toFloat() / designMah.toFloat()) * 100f).roundToInt().coerceIn(40, 105)
        } else {
            null
        }

        val watts = abs((base.voltageMv / 1000f) * (base.currentMa / 1000f))
        val thermalAlert = classifyThermalAlert(base.tempCelsius)
        val sysfsBlocked = sysfsFullUah == null && base.cycleCount == null

        return DeepBatteryAnalytics(
            levelPct = base.levelPercent,
            statusLabel = base.statusLabel,
            voltageMv = base.voltageMv,
            currentMa = base.currentMa,
            wattageW = watts,
            tempC = base.tempCelsius,
            thermalAlertLabel = thermalAlert,
            cycleCount = base.cycleCount,
            designCapacityMah = designMah,
            estimatedFullMah = actualFullMah,
            healthPct = healthPct,
            sysfsProtected = sysfsBlocked
        )
    }

    @SuppressLint("MissingPermission")
    fun readCellularRadioSnapshot(context: Context): RadioSignalSnapshot {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPerm) {
            return RadioSignalSnapshot(
                networkType = "Location Permission Required",
                bandInfo = "Grant Fine Location for live RSRP/RSRQ/SINR",
                rsrpDbm = null,
                rsrqDb = null,
                sinrDb = null,
                signalQualityLabel = "Permission Required",
                permissionGranted = false
            )
        }

        return runCatching {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            val cells = tm?.allCellInfo.orEmpty()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val nr = cells.filterIsInstance<CellInfoNr>().firstOrNull { it.isRegistered }
                if (nr != null) {
                    val ss = nr.cellSignalStrength as? CellSignalStrengthNr
                    val rsrp = ss?.ssRsrp?.takeIf { it != Int.MAX_VALUE }
                    val rsrq = ss?.ssRsrq?.takeIf { it != Int.MAX_VALUE }
                    val sinr = ss?.ssSinr?.takeIf { it != Int.MAX_VALUE }
                    val id = nr.cellIdentity as? android.telephony.CellIdentityNr
                    val arfcn = id?.nrarfcn?.takeIf { it != Int.MAX_VALUE }
                    return@runCatching RadioSignalSnapshot(
                        networkType = "5G NR",
                        bandInfo = if (arfcn != null) "NR-ARFCN $arfcn" else "5G NR Registered",
                        rsrpDbm = rsrp,
                        rsrqDb = rsrq,
                        sinrDb = sinr,
                        signalQualityLabel = classifyRsrpQuality(rsrp),
                        permissionGranted = true
                    )
                }
            }

            val lte = cells.filterIsInstance<CellInfoLte>().firstOrNull { it.isRegistered }
            if (lte != null) {
                val ss = lte.cellSignalStrength
                val rsrp = ss.rsrp.takeIf { it != Int.MAX_VALUE }
                val rsrq = ss.rsrq.takeIf { it != Int.MAX_VALUE }
                val sinr = ss.rssnr.takeIf { it != Int.MAX_VALUE }
                val earfcn = lte.cellIdentity.earfcn.takeIf { it != Int.MAX_VALUE }
                return@runCatching RadioSignalSnapshot(
                    networkType = "4G LTE",
                    bandInfo = if (earfcn != null) "EARFCN $earfcn • PCI ${lte.cellIdentity.pci}" else "LTE Registered",
                    rsrpDbm = rsrp,
                    rsrqDb = rsrq,
                    sinrDb = sinr,
                    signalQualityLabel = classifyRsrpQuality(rsrp),
                    permissionGranted = true
                )
            }

            RadioSignalSnapshot(
                networkType = "No Active 5G/LTE Cell",
                bandInfo = "Airplane mode, Wi-Fi only, or no SIM registered",
                rsrpDbm = null,
                rsrqDb = null,
                sinrDb = null,
                signalQualityLabel = "Idle",
                permissionGranted = true
            )
        }.onFailure {
            CrashLogger.logError("DeepDiagnostics", "Cellular cellInfo probe failed", it)
        }.getOrElse {
            RadioSignalSnapshot("Kernel Protected", "Modem telemetry unavailable", null, null, null, "Unavailable", true)
        }
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    fun scanWifiChannelCongestion(context: Context): List<WifiChannelCongestion> {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) return emptyList()

        return runCatching {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                ?: return@runCatching emptyList()
            val results = wm.scanResults.orEmpty()
            val grouped = results.groupBy { it.frequency }
            grouped.map { (freq, list) ->
                val (band, ch) = frequencyToBandAndChannel(freq)
                WifiChannelCongestion(
                    bandLabel = band,
                    channel = ch,
                    frequencyMhz = freq,
                    networkCount = list.size,
                    strongestDbm = list.maxOfOrNull { it.level } ?: -100
                )
            }.sortedWith(compareByDescending<WifiChannelCongestion> { it.networkCount }.thenByDescending { it.strongestDbm })
        }.onFailure {
            CrashLogger.logError("DeepDiagnostics", "Wi-Fi congestion scan failed", it)
        }.getOrDefault(emptyList())
    }

    fun launchRadioInfoActivity(context: Context): Boolean {
        val attempts = listOf(
            Intent(Intent.ACTION_MAIN).apply {
                setClassName("com.android.phone", "com.android.phone.settings.RadioInfo")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(Intent.ACTION_MAIN).apply {
                setClassName("com.android.settings", "com.android.settings.RadioInfo")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode("*#*#4636#*#*")}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        for (intent in attempts) {
            val ok = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (ok) return true
        }
        return false
    }

    fun probeSensorPresence(context: Context): SensorCalibrationSnapshot {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        return SensorCalibrationSnapshot(
            hasGyroscope = sm?.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null,
            hasMagnetometer = sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) != null,
            hasAccelerometer = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null,
            hasBarometer = sm?.getDefaultSensor(Sensor.TYPE_PRESSURE) != null
        )
    }

    internal fun classifyThermalAlert(tempC: Float): String = when {
        tempC >= 43.0f -> "Thermal Warning (${String.format(Locale.US, "%.1f°C", tempC)})"
        tempC >= 38.5f -> "Warm (${String.format(Locale.US, "%.1f°C", tempC)})"
        tempC > 0f -> "Nominal (${String.format(Locale.US, "%.1f°C", tempC)})"
        else -> "Kernel Protected"
    }

    internal fun classifyRsrpQuality(rsrpDbm: Int?): String = when {
        rsrpDbm == null -> "Unavailable"
        rsrpDbm >= -85 -> "Excellent"
        rsrpDbm >= -100 -> "Good"
        rsrpDbm >= -112 -> "Fair"
        else -> "Weak"
    }

    internal fun frequencyToBandAndChannel(freqMhz: Int): Pair<String, Int> = when {
        freqMhz in 2412..2472 -> "2.4 GHz" to ((freqMhz - 2407) / 5)
        freqMhz == 2484 -> "2.4 GHz" to 14
        freqMhz in 5160..5885 -> "5 GHz" to ((freqMhz - 5000) / 5)
        freqMhz in 5955..7115 -> "6 GHz (Wi-Fi 6E/7)" to ((freqMhz - 5950) / 5)
        else -> "${freqMhz} MHz" to 0
    }

    private fun readDesignCapacityMah(context: Context): Int? {
        val sysfsDesign = readSysfsInt("/sys/class/power_supply/battery/charge_full_design")
        if (sysfsDesign != null) {
            return if (sysfsDesign > 100_000) sysfsDesign / 1000 else sysfsDesign
        }
        return runCatching {
            val powerProfileClass = Class.forName("com.android.internal.os.PowerProfile")
            val ctor = powerProfileClass.getConstructor(Context::class.java)
            val profile = ctor.newInstance(context)
            val capacity = powerProfileClass.getMethod("getBatteryCapacity").invoke(profile) as? Double
            capacity?.roundToInt()?.takeIf { it > 500 }
        }.getOrNull()
    }

    private fun readSysfsInt(path: String): Int? = runCatching {
        val f = File(path)
        if (f.exists() && f.canRead()) f.readText().trim().toIntOrNull() else null
    }.getOrNull()
}
