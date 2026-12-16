package com.droidjunkie.multitool.core

import android.app.ActivityManager
import android.content.Context
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class CoreClockInfo(
    val coreIndex: Int,
    val currentMhz: Int,
    val maxMhz: Int,
    val kernelProtected: Boolean = false
)

data class ThermalZoneReading(
    val name: String,
    val tempCelsius: Float
)

data class RamZramSnapshot(
    val totalRamBytes: Long,
    val availRamBytes: Long,
    val usedRamBytes: Long,
    val lowMemory: Boolean,
    val swapTotalKb: Long,
    val swapFreeKb: Long,
    val zramUsedKb: Long,
    val procMeminfoProtected: Boolean = false
) {
    val usedRamFraction: Float
        get() = if (totalRamBytes > 0L) (usedRamBytes.toFloat() / totalRamBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

object CpuMemoryLab {
    fun readPerCoreClocks(): List<CoreClockInfo> {
        val cores = Runtime.getRuntime().availableProcessors().coerceIn(1, 16)
        return (0 until cores).map { i ->
            val curKhz = readLongFile("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_cur_freq")
            val maxKhz = readLongFile("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq") ?: curKhz
            val isProtected = curKhz == null || curKhz <= 0L
            CoreClockInfo(
                coreIndex = i,
                currentMhz = ((curKhz ?: 0L) / 1000L).toInt().coerceAtLeast(0),
                maxMhz = ((maxKhz ?: 0L) / 1000L).toInt().coerceAtLeast(0),
                kernelProtected = isProtected
            )
        }
    }

    fun readThermalZones(maxZones: Int = 12): List<ThermalZoneReading> {
        return runCatching {
            val dir = File("/sys/class/thermal")
            if (!dir.exists() || !dir.isDirectory) return@runCatching emptyList()
            val zones = dir.listFiles { f -> f.isDirectory && f.name.startsWith("thermal_zone") }
                ?.sortedBy { it.name.removePrefix("thermal_zone").toIntOrNull() ?: 999 }
                .orEmpty()

            val results = mutableListOf<ThermalZoneReading>()
            for (zone in zones) {
                if (results.size >= maxZones) break
                val type = runCatching { File(zone, "type").readText().trim() }.getOrNull() ?: continue
                val rawTemp = readLongFile(File(zone, "temp").absolutePath) ?: continue
                val celsius = if (rawTemp > 1000L || rawTemp < -1000L) rawTemp / 1000f else rawTemp.toFloat()
                if (celsius in -20f..130f) {
                    results += ThermalZoneReading(type, celsius)
                }
            }
            results
        }.getOrDefault(emptyList())
    }

    fun readRamAndZram(context: Context): RamZramSnapshot {
        val am = context.getSystemService(ActivityManager::class.java)
        val memInfo = ActivityManager.MemoryInfo()
        runCatching { am?.getMemoryInfo(memInfo) }

        var swapTotalKb = 0L
        var swapFreeKb = 0L
        val meminfoReadable = runCatching {
            val f = File("/proc/meminfo")
            if (!f.exists() || !f.canRead()) return@runCatching false
            f.forEachLine { line ->
                when {
                    line.startsWith("SwapTotal:") -> swapTotalKb = extractKb(line)
                    line.startsWith("SwapFree:") -> swapFreeKb = extractKb(line)
                }
            }
            true
        }.getOrDefault(false)

        val usedRam = (memInfo.totalMem - memInfo.availMem).coerceAtLeast(0L)
        val zramUsed = (swapTotalKb - swapFreeKb).coerceAtLeast(0L)
        return RamZramSnapshot(
            totalRamBytes = memInfo.totalMem,
            availRamBytes = memInfo.availMem,
            usedRamBytes = usedRam,
            lowMemory = memInfo.lowMemory,
            swapTotalKb = swapTotalKb,
            swapFreeKb = swapFreeKb,
            zramUsedKb = zramUsed,
            procMeminfoProtected = !meminfoReadable
        )
    }

    fun triggerLocalMemoryTrim(): Long {
        val before = Runtime.getRuntime().freeMemory()
        System.gc()
        System.runFinalization()
        val after = Runtime.getRuntime().freeMemory()
        return (after - before).coerceAtLeast(0L)
    }

    /**
     * Radix-2 Cooley-Tukey FFT returning normalized magnitude bins (0f..1f) for audio spectrum display.
     */
    fun computeMagnitudeSpectrum(pcmSamples: ShortArray, binCount: Int = 24): List<Float> {
        val n = 256
        if (pcmSamples.size < n) return List(binCount) { 0f }
        val real = DoubleArray(n)
        val imag = DoubleArray(n)
        for (i in 0 until n) {
            // Hann window
            val w = 0.5 * (1.0 - cos(2.0 * PI * i / (n - 1)))
            real[i] = (pcmSamples[i] / 32768.0) * w
        }

        // Bit-reversal permutation
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenR = cos(ang)
            val wLenI = sin(ang)
            var i = 0
            while (i < n) {
                var wR = 1.0
                var wI = 0.0
                for (k in 0 until len / 2) {
                    val uR = real[i + k]
                    val uI = imag[i + k]
                    val vR = real[i + k + len / 2] * wR - imag[i + k + len / 2] * wI
                    val vI = real[i + k + len / 2] * wI + imag[i + k + len / 2] * wR
                    real[i + k] = uR + vR
                    imag[i + k] = uI + vI
                    real[i + k + len / 2] = uR - vR
                    imag[i + k + len / 2] = uI - vI
                    val nextWR = wR * wLenR - wI * wLenI
                    wI = wR * wLenI + wI * wLenR
                    wR = nextWR
                }
                i += len
            }
            len = len shl 1
        }

        val half = n / 2
        val stride = (half / binCount).coerceAtLeast(1)
        return List(binCount) { b ->
            val start = b * stride
            val end = ((b + 1) * stride).coerceAtMost(half)
            var peak = 0.0
            for (k in start until end) {
                val mag = sqrt(real[k] * real[k] + imag[k] * imag[k]) / (n / 4.0)
                if (mag > peak) peak = mag
            }
            (peak * 2.5).toFloat().coerceIn(0f, 1f)
        }
    }

    private fun readLongFile(path: String): Long? {
        return runCatching {
            val f = File(path)
            if (f.exists() && f.canRead()) f.readText().trim().toLongOrNull() else null
        }.getOrNull()
    }

    private fun extractKb(line: String): Long {
        return Regex("""\d+""").find(line)?.value?.toLongOrNull() ?: 0L
    }
}
