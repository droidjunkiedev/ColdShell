package com.droidjunkie.multitool.core

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import androidx.core.app.NotificationManagerCompat
import com.droidjunkie.multitool.service.CatcherTileService
import com.droidjunkie.multitool.widget.CatcherToggleWidget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface CatcherToggleResult {
    data object NeedsSystemPermission : CatcherToggleResult
    data class Toggled(val armed: Boolean) : CatcherToggleResult
}

object CatcherStateManager {
    private const val PREFS_NAME = "catcher_prefs"
    private const val KEY_CATCHER_ARMED = "catcher_armed"

    private val _armedFlow = MutableStateFlow(false)
    val armedFlow: StateFlow<Boolean> = _armedFlow.asStateFlow()

    fun isSystemPermissionGranted(context: Context): Boolean {
        return runCatching {
            NotificationManagerCompat
                .getEnabledListenerPackages(context.applicationContext)
                .contains(context.packageName)
        }.getOrDefault(false)
    }

    fun isArmedPreferenceEnabled(context: Context): Boolean {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_CATCHER_ARMED, true)
    }

    fun isCatcherArmed(context: Context): Boolean {
        return isSystemPermissionGranted(context) && isArmedPreferenceEnabled(context)
    }

    fun syncState(context: Context): Boolean {
        val armed = isCatcherArmed(context)
        _armedFlow.value = armed
        return armed
    }

    fun setCatcherArmed(context: Context, armed: Boolean): CatcherToggleResult {
        if (!isSystemPermissionGranted(context)) {
            _armedFlow.value = false
            notifyExternalSurfaces(context)
            return CatcherToggleResult.NeedsSystemPermission
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_CATCHER_ARMED, armed)
            .apply()
        _armedFlow.value = armed
        notifyExternalSurfaces(context)
        return CatcherToggleResult.Toggled(armed)
    }

    fun toggleCatcher(context: Context): CatcherToggleResult {
        if (!isSystemPermissionGranted(context)) {
            _armedFlow.value = false
            notifyExternalSurfaces(context)
            return CatcherToggleResult.NeedsSystemPermission
        }
        val next = !isArmedPreferenceEnabled(context)
        return setCatcherArmed(context, next)
    }

    fun notifyExternalSurfaces(context: Context) {
        val appCtx = context.applicationContext
        runCatching {
            CatcherToggleWidget.refreshAll(appCtx)
        }
        runCatching {
            TileService.requestListeningState(
                appCtx,
                ComponentName(appCtx, CatcherTileService::class.java)
            )
        }
    }
}
