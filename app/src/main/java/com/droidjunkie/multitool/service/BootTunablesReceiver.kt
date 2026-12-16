package com.droidjunkie.multitool.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.droidjunkie.multitool.core.CrashLogger
import com.droidjunkie.multitool.core.DeviceProfileManager
import com.droidjunkie.multitool.core.RootShell
import com.droidjunkie.multitool.data.PreferencesManager
import java.util.concurrent.TimeUnit

class BootTunablesReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val prefs = PreferencesManager.getInstance(context).current
        if (!prefs.rootApplyOnBoot) return

        // Enforce mandatory 60-second post-boot safety delay to prevent bootloops
        val work = OneTimeWorkRequestBuilder<BootTunablesWorker>()
            .setInitialDelay(60L, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            "android_junkie_boot_tunables",
            ExistingWorkPolicy.REPLACE,
            work
        )
    }
}

class BootTunablesWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val prefs = PreferencesManager.getInstance(applicationContext).current
        if (!prefs.rootApplyOnBoot) return Result.success()
        return runCatching {
            val status = RootShell.probeRoot()
            if (status.isRooted) {
                val profile = DeviceProfileManager.ensureInitialized(applicationContext)
                RootShell.applyBootTunables(
                    policies = profile.cpuPolicies,
                    blockDevice = profile.primaryBlockDevice,
                    governor = prefs.rootBootGovernor,
                    ioScheduler = prefs.rootBootIoScheduler,
                    tcpCongestion = prefs.rootBootTcpCongestion,
                    swappiness = prefs.rootBootSwappiness
                )
            }
            Result.success()
        }.onFailure {
            CrashLogger.logError("BootTunablesWorker", "Failed applying post-boot root tunables", it)
        }.getOrDefault(Result.failure())
    }
}
