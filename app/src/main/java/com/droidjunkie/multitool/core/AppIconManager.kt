package com.droidjunkie.multitool.core

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.droidjunkie.multitool.data.AppIconVariant

object AppIconManager {
    fun applyAppIcon(context: Context, selected: AppIconVariant): Boolean {
        val pm = context.packageManager
        return runCatching {
            // Enable the target alias first so the launcher icon never disappears
            pm.setComponentEnabledSetting(
                ComponentName(context, selected.aliasClassName),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            AppIconVariant.entries
                .filter { it != selected }
                .forEach { other ->
                    pm.setComponentEnabledSetting(
                        ComponentName(context, other.aliasClassName),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            true
        }.onFailure {
            CrashLogger.logError("AppIconManager", "Failed switching launcher icon alias", it)
        }.getOrDefault(false)
    }
}
