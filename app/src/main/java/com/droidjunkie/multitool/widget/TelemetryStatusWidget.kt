package com.droidjunkie.multitool.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import com.droidjunkie.multitool.R
import com.droidjunkie.multitool.core.DeviceDiagnostics
import com.droidjunkie.multitool.core.DeviceProfileManager
import com.droidjunkie.multitool.core.FileOpsManager
import com.droidjunkie.multitool.core.StorageManager
import java.util.Locale

/**
 * Compact 4x1 OLED Home Screen Telemetry Widget showing live Battery %, Temp, mA,
 * Free Storage GB, and detected SoC / OS posture badge.
 */
class TelemetryStatusWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            updateWidget(context, appWidgetManager, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_TELEMETRY) {
            updateAllWidgets(context)
        }
    }

    companion object {
        const val ACTION_REFRESH_TELEMETRY = "com.droidjunkie.multitool.ACTION_REFRESH_TELEMETRY"

        fun updateAllWidgets(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, TelemetryStatusWidget::class.java))
            ids.forEach { id -> updateWidget(context, mgr, id) }
        }

        private fun updateWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val batt = DeviceDiagnostics.readBatteryTelemetry(context)
            val storage = FileOpsManager.readDeviceStorageStats()
            val profile = DeviceProfileManager.ensureInitialized(context)
            val freeStr = if (storage.freeBytes > 0L) StorageManager.formatBytes(storage.freeBytes) else "—"

            val views = RemoteViews(context.packageName, R.layout.widget_telemetry_status).apply {
                setTextViewText(R.id.widget_telemetry_title, "${profile.deviceDisplayName} • ${profile.socFamily.displayName}")
                setTextViewText(R.id.widget_telemetry_badge, if (profile.isGrapheneOS) "HARDENED" else "OFFLINE")
                setTextViewText(
                    R.id.widget_telemetry_metrics,
                    String.format(
                        Locale.US,
                        "Batt %d%% • %.1f°C • %dmA • %s Free",
                        batt.levelPercent,
                        batt.tempCelsius,
                        batt.currentMa.toInt(),
                        freeStr
                    )
                )
                setTextViewText(
                    R.id.widget_telemetry_sub,
                    "${profile.osLabel} • ${profile.maxRefreshRateHz.toInt()}Hz • Tap to refresh"
                )
            }

            val refreshIntent = Intent(context, TelemetryStatusWidget::class.java).apply {
                action = ACTION_REFRESH_TELEMETRY
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
            val pi = PendingIntent.getBroadcast(context, widgetId, refreshIntent, flags)
            views.setOnClickPendingIntent(R.id.widget_telemetry_root, pi)

            mgr.updateAppWidget(widgetId, views)
        }
    }
}
