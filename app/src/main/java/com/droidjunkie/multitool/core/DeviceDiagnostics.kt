package com.droidjunkie.multitool.core

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.MediaDrm
import android.os.BatteryManager
import android.os.Build
import android.view.Display
import android.view.WindowManager
import java.util.UUID

data class BatteryTelemetry(
    val levelPercent: Int,
    val statusLabel: String,
    val pluggedLabel: String,
    val healthLabel: String,
    val currentMa: Float,
    val averageCurrentMa: Float,
    val voltageMv: Int,
    val tempCelsius: Float,
    val tempFahrenheit: Float,
    val cycleCount: Int?,
    val estimatedCapacityMah: Int?,
    val technology: String
)

data class DisplayDiagnostics(
    val activeRefreshRateHz: Float,
    val supportedRefreshRatesHz: List<Float>,
    val widthPx: Int,
    val heightPx: Int,
    val hdrTypes: List<String>,
    val widevineLevel: String,
    val widevineVersion: String
)

object DeviceDiagnostics {
    private val WIDEVINE_UUID = UUID(-0x121074568629b532L, -0x5c37d8232ae2de13L)

    fun readBatteryTelemetry(context: Context): BatteryTelemetry {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val bm = context.getSystemService(BatteryManager::class.java)

        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.takeIf { it > 0 } ?: 100
        val percent = if (level >= 0) (level * 100) / scale else bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 0

        val status = when (batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
            else -> "Unknown"
        }

        val plugged = when (batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Adapter"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> "On Battery"
        }

        val health = when (batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Unknown"
        }

        val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = tempTenths / 10f
        val tempF = tempC * 9f / 5f + 32f
        val tech = batteryIntent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: "Li-ion"

        val currentNowUa = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0
        val currentAvgUa = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE) ?: 0
        val chargeCounterUah = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) ?: 0

        val estCapacityMah = if (chargeCounterUah > 0 && percent > 5) {
            ((chargeCounterUah / 1000.0) / (percent / 100.0)).toInt()
        } else {
            null
        }

        val cycleCount: Int? = run {
            val fromExtra = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                batteryIntent?.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1)?.takeIf { it >= 0 }
            } else {
                null
            }
            if (fromExtra != null) {
                fromExtra
            } else {
                // Fallback: query BatteryManager.BATTERY_PROPERTY_CYCLE_COUNT when supported on API 34+
                runCatching {
                    val field = BatteryManager::class.java.getField("BATTERY_PROPERTY_CYCLE_COUNT")
                    val propId = field.getInt(null)
                    bm?.getIntProperty(propId)?.takeIf { it >= 0 && it != Int.MIN_VALUE }
                }.getOrNull()
            }
        }

        return BatteryTelemetry(
            levelPercent = percent.coerceIn(0, 100),
            statusLabel = status,
            pluggedLabel = plugged,
            healthLabel = health,
            currentMa = currentNowUa / 1000f,
            averageCurrentMa = currentAvgUa / 1000f,
            voltageMv = voltageMv,
            tempCelsius = tempC,
            tempFahrenheit = tempF,
            cycleCount = cycleCount,
            estimatedCapacityMah = estCapacityMah,
            technology = tech
        )
    }

    fun readDisplayDiagnostics(context: Context): DisplayDiagnostics {
        val wm = context.getSystemService(WindowManager::class.java)
        val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { context.display }.getOrNull()
        } else {
            @Suppress("DEPRECATION")
            wm?.defaultDisplay
        }

        val activeHz = display?.refreshRate ?: 60f
        val supportedHz = display?.supportedModes
            ?.map { it.refreshRate }
            ?.distinctBy { it.toInt() }
            ?.sortedDescending()
            .orEmpty()

        val width = display?.mode?.physicalWidth ?: context.resources.displayMetrics.widthPixels
        val height = display?.mode?.physicalHeight ?: context.resources.displayMetrics.heightPixels

        val rawHdrTypes: IntArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            display?.mode?.supportedHdrTypes
        } else {
            @Suppress("DEPRECATION")
            display?.hdrCapabilities?.supportedHdrTypes
        }
        val hdrCaps = rawHdrTypes?.map { type ->
            when (type) {
                Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> "Dolby Vision"
                Display.HdrCapabilities.HDR_TYPE_HDR10 -> "HDR10"
                Display.HdrCapabilities.HDR_TYPE_HLG -> "HLG"
                Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> "HDR10+"
                else -> "HDR ($type)"
            }
        }?.distinct().orEmpty()

        val (wvLevel, wvVersion) = readWidevineInfo()

        return DisplayDiagnostics(
            activeRefreshRateHz = activeHz,
            supportedRefreshRatesHz = supportedHz,
            widthPx = width,
            heightPx = height,
            hdrTypes = hdrCaps,
            widevineLevel = wvLevel,
            widevineVersion = wvVersion
        )
    }

    private fun readWidevineInfo(): Pair<String, String> {
        var drm: MediaDrm? = null
        return try {
            drm = MediaDrm(WIDEVINE_UUID)
            val level = runCatching { drm.getPropertyString("securityLevel") }.getOrDefault("Unknown")
            val version = runCatching { drm.getPropertyString(MediaDrm.PROPERTY_VERSION) }.getOrDefault("Unknown")
            level to version
        } catch (_: Exception) {
            "Unavailable" to "N/A"
        } finally {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { drm?.close() }
            } else {
                @Suppress("DEPRECATION")
                runCatching { drm?.release() }
            }
        }
    }
}
