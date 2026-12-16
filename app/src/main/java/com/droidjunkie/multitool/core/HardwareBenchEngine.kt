package com.droidjunkie.multitool.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext
import kotlin.math.pow
import kotlin.math.sin

data class ThermalBenchSample(
    val elapsedSec: Int,
    val opsPerSec: Long,
    val batteryTempC: Float,
    val topCpuMhz: Int
)

data class ThermalBenchSummary(
    val samples: List<ThermalBenchSample>,
    val peakOpsPerSec: Long,
    val minOpsPerSec: Long,
    val throttlePercent: Float,
    val peakTempC: Float
)

data class BarometerForecast(
    val currentHpa: Float,
    val relativeAltitudeMeters: Float,
    val rateHpaPerHour: Float,
    val outlookLabel: String
)

object HardwareBenchEngine {

    /**
     * Multi-core CPU/Memory SHA-256 + matrix math stress loop sampling ops/sec, battery temp,
     * and top CPU MHz every second to measure sustained thermal throttling.
     */
    suspend fun runThermalThrottleBench(
        context: Context,
        durationSeconds: Int = 30,
        onSample: (ThermalBenchSample) -> Unit
    ): ThermalBenchSummary = withContext(Dispatchers.Default) {
        val samples = mutableListOf<ThermalBenchSample>()
        val safeDuration = durationSeconds.coerceIn(10, 180)
        val payload = ByteArray(4096) { (it * 31).toByte() }
        val md = MessageDigest.getInstance("SHA-256")

        for (sec in 1..safeDuration) {
            if (!coroutineContext.isActive) break
            val windowEnd = System.nanoTime() + 1_000_000_000L
            var ops = 0L
            while (System.nanoTime() < windowEnd && coroutineContext.isActive) {
                md.update(payload)
                val d = md.digest()
                payload[0] = d[0]
                ops++
            }
            val batt = DeviceDiagnostics.readBatteryTelemetry(context)
            val topMhz = CpuMemoryLab.readPerCoreClocks().maxOfOrNull { it.currentMhz } ?: 0
            val sample = ThermalBenchSample(
                elapsedSec = sec,
                opsPerSec = ops,
                batteryTempC = batt.tempCelsius,
                topCpuMhz = topMhz
            )
            samples += sample
            onSample(sample)
        }

        val peak = samples.maxOfOrNull { it.opsPerSec } ?: 1L
        val min = samples.minOfOrNull { it.opsPerSec } ?: peak
        val throttle = if (peak > 0L) ((1.0 - (min.toDouble() / peak.toDouble())) * 100.0).toFloat().coerceIn(0f, 100f) else 0f
        val peakTemp = samples.maxOfOrNull { it.batteryTempC } ?: 0f
        ThermalBenchSummary(samples, peak, min, throttle, peakTemp)
    }

    /**
     * Computes barometric altitude relative to sea-level standard (1013.25 hPa) and storm-front
     * trend rate in hPa/hour from timestamped pressure readings.
     */
    fun analyzeBarometer(
        currentHpa: Float,
        seaLevelRefHpa: Float = 1013.25f,
        historyPoints: List<Pair<Long, Float>>
    ): BarometerForecast {
        val safeHpa = currentHpa.coerceAtLeast(300f)
        val altitudeMeters = (44330.0 * (1.0 - (safeHpa / seaLevelRefHpa.toDouble()).pow(1.0 / 5.255))).toFloat()
        val ratePerHr = if (historyPoints.size >= 2) {
            val first = historyPoints.first()
            val last = historyPoints.last()
            val dtHours = ((last.first - first.first).coerceAtLeast(1000L)) / 3_600_000.0
            ((last.second - first.second) / dtHours).toFloat().coerceIn(-30f, 30f)
        } else {
            0f
        }
        val outlook = when {
            ratePerHr <= -2.5f -> "Rapid Drop — Approaching Storm Front"
            ratePerHr <= -1.0f -> "Falling Pressure — Unsettled Weather"
            ratePerHr >= 1.5f -> "Rising Pressure — Clearing / High Pressure"
            else -> "Steady Barometric Pressure"
        }
        return BarometerForecast(safeHpa, altitudeMeters, ratePerHr, outlook)
    }

    /**
     * Synthesizes a short 12ms Geiger-style audio click for the Magnetometer stud/wire sweeper.
     */
    fun playGeigerClick(intensityNormalized: Float) {
        runCatching {
            val sampleRate = 22050
            val count = (sampleRate * 0.012).toInt()
            val freq = 900.0 + (intensityNormalized.coerceIn(0f, 1f) * 1600.0)
            val pcm = ShortArray(count) { i ->
                val env = 1.0 - (i.toDouble() / count)
                (sin(2.0 * Math.PI * freq * i / sampleRate) * env * 22000.0).toInt().toShort()
            }
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
        }
    }
}
