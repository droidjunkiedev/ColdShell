package com.droidjunkie.multitool.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.provider.Settings
import android.widget.RemoteViews
import com.droidjunkie.multitool.R
import com.droidjunkie.multitool.core.CatcherStateManager
import com.droidjunkie.multitool.core.CatcherToggleResult

class CatcherToggleWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { appWidgetId ->
            updateSingleWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TOGGLE_CATCHER) {
            when (CatcherStateManager.toggleCatcher(context)) {
                CatcherToggleResult.NeedsSystemPermission -> {
                    val settingsIntent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(settingsIntent)
                }

                is CatcherToggleResult.Toggled -> {
                    refreshAll(context)
                }
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_CATCHER = "com.droidjunkie.multitool.ACTION_TOGGLE_CATCHER"

        fun refreshAll(context: Context) {
            val appCtx = context.applicationContext
            val manager = AppWidgetManager.getInstance(appCtx)
            val ids = manager.getAppWidgetIds(ComponentName(appCtx, CatcherToggleWidget::class.java))
            if (ids.isEmpty()) return
            ids.forEach { id -> updateSingleWidget(appCtx, manager, id) }
        }

        private fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val granted = CatcherStateManager.isSystemPermissionGranted(context)
            val armed = CatcherStateManager.isCatcherArmed(context)

            val views = RemoteViews(context.packageName, R.layout.widget_catcher_toggle)

            when {
                !granted -> {
                    views.setTextViewText(R.id.widget_status_badge, "SETUP NEEDED")
                    views.setTextColor(R.id.widget_status_badge, Color.parseColor("#FFB74D"))
                    views.setTextViewText(R.id.widget_toggle_pill, "OFF")
                    views.setInt(R.id.widget_toggle_pill, "setBackgroundResource", R.drawable.widget_pill_off)
                    views.setTextColor(R.id.widget_toggle_pill, Color.parseColor("#E0E0E0"))
                }

                armed -> {
                    views.setTextViewText(R.id.widget_status_badge, "ARMED")
                    views.setTextColor(R.id.widget_status_badge, Color.parseColor("#4DD0E1"))
                    views.setTextViewText(R.id.widget_toggle_pill, "ON")
                    views.setInt(R.id.widget_toggle_pill, "setBackgroundResource", R.drawable.widget_pill_on)
                    views.setTextColor(R.id.widget_toggle_pill, Color.parseColor("#081316"))
                }

                else -> {
                    views.setTextViewText(R.id.widget_status_badge, "PAUSED")
                    views.setTextColor(R.id.widget_status_badge, Color.parseColor("#9E9E9E"))
                    views.setTextViewText(R.id.widget_toggle_pill, "OFF")
                    views.setInt(R.id.widget_toggle_pill, "setBackgroundResource", R.drawable.widget_pill_off)
                    views.setTextColor(R.id.widget_toggle_pill, Color.parseColor("#E0E0E0"))
                }
            }

            val toggleIntent = Intent(context, CatcherToggleWidget::class.java).apply {
                action = ACTION_TOGGLE_CATCHER
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                appWidgetId,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_catcher_root, pendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
