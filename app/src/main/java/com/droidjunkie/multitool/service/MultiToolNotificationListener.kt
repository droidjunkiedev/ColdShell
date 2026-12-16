package com.droidjunkie.multitool.service

import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import com.droidjunkie.multitool.core.CatcherStateManager
import com.droidjunkie.multitool.core.CrashLogger
import com.droidjunkie.multitool.data.MultiToolDatabase
import com.droidjunkie.multitool.data.NotificationFilterMode
import com.droidjunkie.multitool.data.NotificationLogEntity
import com.droidjunkie.multitool.data.PreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MultiToolNotificationListener : NotificationListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        CatcherStateManager.syncState(applicationContext)
        CatcherStateManager.notifyExternalSurfaces(applicationContext)
    }

    override fun onListenerDisconnected() {
        _isConnected.value = false
        CatcherStateManager.syncState(applicationContext)
        CatcherStateManager.notifyExternalSurfaces(applicationContext)
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (!CatcherStateManager.isCatcherArmed(applicationContext)) return
        captureNotification(sbn, dismissed = false)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (!CatcherStateManager.isCatcherArmed(applicationContext)) return
        val statusBarNotification = sbn ?: return
        val key = statusBarNotification.key.orEmpty()
        if (key.isNotBlank()) {
            serviceScope.launch {
                try {
                    val dao = MultiToolDatabase.getInstance(applicationContext).notificationLogDao()
                    dao.markDismissedByKey(key)
                } catch (e: Exception) {
                    CrashLogger.logError("NotificationListener", "Failed marking dismissed notification", e)
                }
            }
        }
    }

    private fun captureNotification(sbn: StatusBarNotification?, dismissed: Boolean) {
        val statusBarNotification = sbn ?: return
        val pkg = statusBarNotification.packageName ?: return

        if (pkg == packageName) return
        if (statusBarNotification.isOngoing) return

        val prefs = PreferencesManager.getInstance(applicationContext).current
        when (prefs.notifFilterMode) {
            NotificationFilterMode.ALL -> Unit
            NotificationFilterMode.ALLOWLIST -> {
                if (prefs.notifFilterPackages.isNotEmpty() && pkg !in prefs.notifFilterPackages) return
            }
            NotificationFilterMode.BLOCKLIST -> {
                if (pkg in prefs.notifFilterPackages) return
            }
        }

        val notification = statusBarNotification.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val regularText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val body = when {
            bigText.isNotEmpty() -> bigText
            regularText.isNotEmpty() -> regularText
            else -> subText
        }

        if (title.isEmpty() && body.isEmpty()) return

        val tokens = extractRegexTokens("$title $body", prefs.customNotifRegex)
        val appName = resolveAppLabel(pkg)
        val entry = NotificationLogEntity(
            packageName = pkg,
            appName = appName,
            title = title.ifEmpty { appName },
            text = body,
            extractedTokens = tokens.joinToString(", "),
            dismissed = dismissed,
            timestamp = statusBarNotification.postTime,
            notificationKey = statusBarNotification.key.orEmpty()
        )

        serviceScope.launch {
            try {
                val dao = MultiToolDatabase.getInstance(applicationContext).notificationLogDao()
                dao.insert(entry)
                dao.trimToLimit(MAX_STORED_NOTIFICATIONS)
            } catch (e: Exception) {
                CrashLogger.logError("NotificationListener", "Failed persisting notification log", e)
            }
        }
    }

    override fun onDestroy() {
        _isConnected.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun resolveAppLabel(packageName: String): String {
        return runCatching {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        }.getOrElse {
            if (it is PackageManager.NameNotFoundException) packageName else packageName
        }
    }

    companion object {
        private const val MAX_STORED_NOTIFICATIONS = 500

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun isNotificationAccessEnabled(context: Context): Boolean {
            return NotificationManagerCompat
                .getEnabledListenerPackages(context)
                .contains(context.packageName)
        }

        fun extractRegexTokens(text: String, pattern: String): List<String> {
            if (pattern.isBlank() || text.isBlank()) return emptyList()
            val regex = runCatching { Regex(pattern) }.getOrNull() ?: return emptyList()
            return regex.findAll(text)
                .map { it.value.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(6)
                .toList()
        }
    }
}
