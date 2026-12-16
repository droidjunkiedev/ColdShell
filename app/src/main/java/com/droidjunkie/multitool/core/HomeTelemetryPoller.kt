package com.droidjunkie.multitool.core

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class HomeTelemetrySnapshot(
    val storage: DeviceStorageStats = DeviceStorageStats(0L, 0L, 0L),
    val battery: BatteryTelemetry = BatteryTelemetry(
        levelPercent = 0,
        statusLabel = "Unknown",
        pluggedLabel = "None",
        healthLabel = "Good",
        currentMa = 0f,
        averageCurrentMa = 0f,
        voltageMv = 0,
        tempCelsius = 0f,
        tempFahrenheit = 32f,
        cycleCount = null,
        estimatedCapacityMah = null,
        technology = ""
    ),
    val wifiVpn: WifiVpnSnapshot = WifiVpnSnapshot(
        ssid = "Offline",
        bssid = "N/A",
        linkSpeedMbps = 0,
        frequencyMhz = 0,
        bandLabel = "Offline",
        rssiDbm = 0,
        signalBars = 0,
        ipv4Addresses = emptyList(),
        ipv6Addresses = emptyList(),
        dnsServers = emptyList(),
        vpnActive = false
    ),
    val topCpuMhz: Int = 0,
    val usedRamMb: Long = 0L,
    val totalRamMb: Long = 0L,
    val currentHistory: List<Float> = emptyList(),
    val initialized: Boolean = false
)

/**
 * Shared off-main-thread telemetry poller (Dispatchers.IO, 1.5s interval, paused in background)
 * so Home Bento scrolling stays locked at 120Hz/144Hz/165Hz without I/O or sysfs blocking.
 */
object HomeTelemetryPoller {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(HomeTelemetrySnapshot())
    val state: StateFlow<HomeTelemetrySnapshot> = _state.asStateFlow()

    private var pollingJob: Job? = null
    private val rollingHistory = ArrayDeque<Float>(12)

    fun start(context: Context) {
        if (pollingJob?.isActive == true) return
        val appCtx = context.applicationContext
        pollingJob = scope.launch {
            while (isActive) {
                sampleOnce(appCtx)
                delay(1500L)
            }
        }
    }

    fun stop() {
        pollingJob?.cancel()
        pollingJob = null
    }

    fun refreshNow(context: Context) {
        val appCtx = context.applicationContext
        scope.launch { sampleOnce(appCtx) }
    }

    private fun sampleOnce(context: Context) {
        runCatching {
            val storage = FileOpsManager.readDeviceStorageStats()
            val battery = DeviceDiagnostics.readBatteryTelemetry(context)
            val wifiVpn = NetworkDevInspector.readWifiVpnSnapshot(context)
            val topCpu = CpuMemoryLab.readPerCoreClocks().maxOfOrNull { it.currentMhz } ?: 0
            val mem = CpuMemoryLab.readRamAndZram(context)

            if (rollingHistory.size >= 12) rollingHistory.removeFirst()
            rollingHistory.addLast(battery.currentMa)

            _state.value = HomeTelemetrySnapshot(
                storage = storage,
                battery = battery,
                wifiVpn = wifiVpn,
                topCpuMhz = topCpu,
                usedRamMb = mem.usedRamBytes / (1024L * 1024L),
                totalRamMb = mem.totalRamBytes / (1024L * 1024L),
                currentHistory = rollingHistory.toList(),
                initialized = true
            )
        }.onFailure {
            CrashLogger.logError("HomeTelemetry", "Background telemetry poll failed", it)
        }
    }
}
