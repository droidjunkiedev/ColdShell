package com.droidjunkie.multitool.core

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AuditedAppPrivilege(
    val appName: String,
    val packageName: String,
    val isSystem: Boolean,
    val privileges: List<String>,
    val foregroundMinutes24h: Long
)

object PermissionAuditor {
    private val sensitivePermissions = mapOf(
        "android.permission.RECORD_AUDIO" to "Microphone",
        "android.permission.ACCESS_FINE_LOCATION" to "Precise Location",
        "android.permission.ACCESS_BACKGROUND_LOCATION" to "Background Location",
        "android.permission.REQUEST_INSTALL_PACKAGES" to "Install Unknown Apps",
        "android.permission.SYSTEM_ALERT_WINDOW" to "Overlay (Draw Over Apps)",
        "android.permission.BIND_ACCESSIBILITY_SERVICE" to "Accessibility Service",
        "android.permission.READ_SMS" to "Read SMS",
        "android.permission.RECEIVE_BOOT_COMPLETED" to "Auto-Start on Boot"
    )

    suspend fun auditPrivilegedApps(
        context: Context,
        includeSystem: Boolean = false
    ): List<AuditedAppPrivilege> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val powerMgr = context.getSystemService(PowerManager::class.java)
        val usageMap = readForegroundMinutesLast24h(context)

        val flags = PackageManager.GET_PERMISSIONS
        val packages = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(flags)
            }
        }.getOrDefault(emptyList())

        packages.mapNotNull { pkg ->
            val appInfo = pkg.applicationInfo ?: return@mapNotNull null
            val isSys = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (!includeSystem && isSys) return@mapNotNull null

            val found = mutableListOf<String>()
            val req = pkg.requestedPermissions.orEmpty()
            val reqFlags = pkg.requestedPermissionsFlags ?: IntArray(0)

            for (i in req.indices) {
                val perm = req[i]
                val label = sensitivePermissions[perm] ?: continue
                val granted = i < reqFlags.size && (reqFlags[i] and android.content.pm.PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
                if (granted || perm == "android.permission.BIND_ACCESSIBILITY_SERVICE") {
                    found += label
                }
            }

            if (powerMgr?.isIgnoringBatteryOptimizations(pkg.packageName) == true) {
                found += "Unrestricted Battery"
            }

            if (found.isEmpty()) return@mapNotNull null

            val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg.packageName)
            AuditedAppPrivilege(
                appName = label,
                packageName = pkg.packageName,
                isSystem = isSys,
                privileges = found.distinct(),
                foregroundMinutes24h = usageMap[pkg.packageName] ?: 0L
            )
        }.sortedByDescending { it.privileges.size * 1000L + it.foregroundMinutes24h }
    }

    private fun readForegroundMinutesLast24h(context: Context): Map<String, Long> {
        return runCatching {
            val usm = context.getSystemService(UsageStatsManager::class.java) ?: return emptyMap()
            val end = System.currentTimeMillis()
            val start = end - 24L * 60L * 60L * 1000L
            usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
                .orEmpty()
                .associate { it.packageName to (it.totalTimeInForeground / 60_000L) }
        }.getOrDefault(emptyMap())
    }
}
