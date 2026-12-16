package com.droidjunkie.multitool.adb

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import com.droidjunkie.multitool.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class PairingNotificationService : Service() {

    companion object {
        const val CHANNEL_ID = "coldshell_adb_pairing"
        const val NOTIFICATION_ID = 7041
        const val KEY_PAIRING_CODE = "key_pairing_code"
        const val EXTRA_STATUS_OVERRIDE = "extra_status_override"
        const val EXTRA_IS_SUCCESS = "extra_is_success"

        @Volatile
        var currentPairingPort: Int? = null
            private set

        @Volatile
        var lastKnownPairingPort: Int? = null
            private set

        @Volatile
        var currentConnectPort: Int? = null
            private set

        @Volatile
        var lastKnownConnectPort: Int? = null
            private set

        @Volatile
        private var activeResolver: AdbMdnsResolver? = null

        fun latestPairingPort(): Int? =
            currentPairingPort ?: activeResolver?.pairingPort?.value ?: lastKnownPairingPort

        fun latestConnectPort(): Int? =
            currentConnectPort ?: activeResolver?.connectPort?.value ?: lastKnownConnectPort

        fun triggerRescan() {
            activeResolver?.startDiscovery()
        }

        fun start(context: Context) {
            val intent = Intent(context, PairingNotificationService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, PairingNotificationService::class.java))
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var mdnsResolver: AdbMdnsResolver
    private var observerJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        mdnsResolver = AdbMdnsResolver(this)
        activeResolver = mdnsResolver
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val statusOverride = intent?.getStringExtra(EXTRA_STATUS_OVERRIDE)
        val isSuccess = intent?.getBooleanExtra(EXTRA_IS_SUCCESS, false) ?: false

        val initialNotification = buildNotification(
            port = currentPairingPort ?: lastKnownPairingPort,
            statusOverride = statusOverride,
            showReplyInput = !isSuccess
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                initialNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, initialNotification)
        }

        if (observerJob == null) {
            mdnsResolver.startDiscovery()
            observerJob = serviceScope.launch {
                launch {
                    mdnsResolver.pairingPort.collectLatest { port ->
                        currentPairingPort = port
                        if (port != null && port > 0) {
                            lastKnownPairingPort = port
                        }
                        LocalAdbClient.syncDiscoveredPorts(
                            context = applicationContext,
                            pairingPort = port,
                            connectPort = currentConnectPort
                        )
                        updateNotification(port = port, statusOverride = null, showReplyInput = true)
                    }
                }
                launch {
                    mdnsResolver.connectPort.collectLatest { port ->
                        currentConnectPort = port
                        if (port != null && port > 0) {
                            lastKnownConnectPort = port
                        }
                        LocalAdbClient.syncDiscoveredPorts(
                            context = applicationContext,
                            pairingPort = currentPairingPort,
                            connectPort = port
                        )
                    }
                }
            }
        } else if (statusOverride != null) {
            updateNotification(
                port = currentPairingPort ?: lastKnownPairingPort,
                statusOverride = statusOverride,
                showReplyInput = !isSuccess
            )
        }

        return START_NOT_STICKY
    }

    private fun updateNotification(
        port: Int?,
        statusOverride: String?,
        showReplyInput: Boolean
    ) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(
            NOTIFICATION_ID,
            buildNotification(port, statusOverride, showReplyInput)
        )
    }

    private fun buildNotification(
        port: Int?,
        statusOverride: String?,
        showReplyInput: Boolean
    ): Notification {
        val title = when {
            statusOverride != null -> statusOverride
            port != null -> "Pairing service found (port $port)"
            else -> "Searching for pairing service..."
        }

        val text = when {
            statusOverride != null -> "Tap Stop to dismiss or return to ColdShell."
            port != null -> "Tap \"Enter pairing code\" below and type your 6-digit code."
            else -> "In Wireless Debugging, tap \"Pair device with pairing code\"."
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_catcher_tile)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setOngoing(true)
            .setOnlyAlertOnce(true)

        if (showReplyInput) {
            val remoteInput = RemoteInput.Builder(KEY_PAIRING_CODE)
                .setLabel("6-digit pairing code")
                .build()

            val replyIntent = Intent(this, PairingReplyReceiver::class.java).apply {
                action = PairingReplyReceiver.actionReply(this@PairingNotificationService)
            }

            val mutableFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_MUTABLE
            } else {
                0
            }
            val replyPendingIntent = PendingIntent.getBroadcast(
                this,
                1001,
                replyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or mutableFlag
            )

            val replyAction = NotificationCompat.Action.Builder(
                android.R.drawable.ic_menu_send,
                "Enter pairing code",
                replyPendingIntent
            )
                .addRemoteInput(remoteInput)
                .setAllowGeneratedReplies(false)
                .build()

            builder.addAction(replyAction)
        }

        val stopIntent = Intent(this, PairingReplyReceiver::class.java).apply {
            action = PairingReplyReceiver.actionStop(this@PairingNotificationService)
        }
        val stopPendingIntent = PendingIntent.getBroadcast(
            this,
            1002,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.addAction(
            android.R.drawable.ic_menu_close_clear_cancel,
            "Stop",
            stopPendingIntent
        )

        return builder.build()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Wireless ADB Pairing",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Displays inline pairing code prompt during Wireless Debugging setup"
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onDestroy() {
        activeResolver = null
        mdnsResolver.shutdown()
        serviceScope.cancel()
        currentPairingPort = null
        lastKnownPairingPort = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
