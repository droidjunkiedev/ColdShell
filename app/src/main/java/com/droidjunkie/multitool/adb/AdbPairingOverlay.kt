package com.droidjunkie.multitool.adb

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.droidjunkie.multitool.shell.UnifiedShellRouter
import com.droidjunkie.multitool.ui.theme.BadgeVerified
import com.droidjunkie.multitool.ui.theme.ElectricCyan
import com.droidjunkie.multitool.ui.theme.TelemetryTypography
import kotlinx.coroutines.launch

/**
 * Shizuku-style Wireless Debugging Pairing Helper with automatic mDNS port discovery,
 * sticky foreground notification inline RemoteInput reply, and saved-key post-reboot reconnect.
 */
@Composable
fun WirelessAdbPairingDialog(
    onDismiss: () -> Unit,
    onResultMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val adbState by LocalAdbClient.state.collectAsStateWithLifecycle()

    var pairCodeInput by rememberSaveable { mutableStateOf("") }

    fun launchPairingServiceAndDevOptions(ctx: Context) {
        PairingNotificationService.start(ctx)
        runCatching {
            ctx.startActivity(
                Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        onResultMessage("Pairing Helper active — open Wireless Debugging > Pair device with pairing code")
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchPairingServiceAndDevOptions(context)
        } else {
            onResultMessage("Notification permission is required for inline pairing code entry.")
        }
    }

    LaunchedEffect(Unit) {
        LocalAdbClient.loadSavedStateOnly(context)
    }
    DisposableEffect(Unit) {
        onDispose {
            LocalAdbClient.stopDiscovery(context)
        }
    }

    val discoveredPairingPort = PairingNotificationService.currentPairingPort ?: adbState.pairingPort
    val discoveredConnectPort = PairingNotificationService.currentConnectPort ?: adbState.connectPort

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Wireless ADB Pairing Helper", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(adbState.statusMessage, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "Pairing Port: ${discoveredPairingPort ?: "Auto (mDNS)"} • Connect Port: ${discoveredConnectPort ?: "Auto (mDNS)"}",
                            style = TelemetryTypography.metricSmall,
                            color = if (discoveredPairingPort != null || discoveredConnectPort != null) BadgeVerified else ElectricCyan
                        )
                        Text(
                            "127.0.0.1 Loopback • RSA Key: ${adbState.rsaKeyFingerprint}",
                            style = TelemetryTypography.metricSmall,
                            color = ElectricCyan
                        )
                    }
                }

                Text(
                    "1. Tap Pairing Helper below to start the sticky notification and open Developer Options.\n" +
                        "2. Open Wireless Debugging -> Pair device with pairing code.\n" +
                        "3. Pull down the notification shade and type the 6-digit code inline (no port typing needed).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) != PackageManager.PERMISSION_GRANTED
                            ) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                launchPairingServiceAndDevOptions(context)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pairing Helper", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Dev Options", style = MaterialTheme.typography.labelSmall)
                    }
                }

                OutlinedTextField(
                    value = pairCodeInput,
                    onValueChange = { pairCodeInput = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text("6-Digit Code (Optional Split-Screen Fallback)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FilledTonalButton(
                    onClick = {
                        scope.launch {
                            val res = LocalAdbClient.reconnect(context, discoveredConnectPort)
                            UnifiedShellRouter.probe(context)
                            onResultMessage(res.output)
                            if (res.success) onDismiss()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reconnect Local ADB (Saved Keys)")
                }
            }
        },
        confirmButton = {
            Button(
                enabled = discoveredPairingPort != null && pairCodeInput.length == 6,
                onClick = {
                    val port = discoveredPairingPort ?: return@Button
                    val code = pairCodeInput
                    scope.launch {
                        val res = LocalAdbClient.pairWithCode(context, port, code)
                        if (res.success && discoveredConnectPort != null) {
                            LocalAdbClient.reconnect(context, discoveredConnectPort)
                        }
                        UnifiedShellRouter.probe(context)
                        onResultMessage(res.output)
                        if (res.success) onDismiss()
                    }
                }
            ) { Text("Pair Now") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        PairingNotificationService.stop(context)
                        onResultMessage("Pairing Helper notification stopped")
                    }
                ) { Text("Stop Helper") }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}
