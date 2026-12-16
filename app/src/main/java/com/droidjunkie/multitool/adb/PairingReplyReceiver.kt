package com.droidjunkie.multitool.adb

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.droidjunkie.multitool.shell.UnifiedShellRouter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.net.ConnectException
import java.net.SocketTimeoutException
import javax.net.ssl.SSLException

class PairingReplyReceiver : BroadcastReceiver() {

    companion object {
        fun actionReply(context: Context) = "${context.packageName}.ACTION_PAIR_CODE_REPLY"
        fun actionStop(context: Context) = "${context.packageName}.ACTION_STOP_PAIRING_SERVICE"
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            actionStop(context) -> {
                PairingNotificationService.stop(context)
            }

            actionReply(context) -> {
                val results = RemoteInput.getResultsFromIntent(intent) ?: return
                val rawCode = results.getCharSequence(PairingNotificationService.KEY_PAIRING_CODE)
                    ?.toString()
                    ?.filter { it.isDigit() }
                    .orEmpty()

                if (rawCode.length != 6) {
                    pushStatusUpdate(
                        context = context,
                        message = "Invalid code ($rawCode)—enter all 6 digits.",
                        isSuccess = false
                    )
                    return
                }

                val appContext = context.applicationContext
                pushStatusUpdate(
                    context = appContext,
                    message = "Scanning & pairing...",
                    isSuccess = false
                )

                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val cachedPort = PairingNotificationService.currentPairingPort
                            ?: PairingNotificationService.latestPairingPort()

                        val initialCandidates = if (cachedPort != null) {
                            listOf(cachedPort)
                        } else {
                            LocalhostAdbPortScanner.findOpenLoopbackPorts()
                        }

                        var pairedPort: Int? = null
                        for (port in initialCandidates) {
                            if (executeColdShellPairing(appContext, port, rawCode)) {
                                pairedPort = port
                                break
                            }
                        }

                        if (pairedPort == null && cachedPort != null) {
                            val scanned = LocalhostAdbPortScanner.findOpenLoopbackPorts()
                                .filter { it != cachedPort }
                            for (port in scanned) {
                                if (executeColdShellPairing(appContext, port, rawCode)) {
                                    pairedPort = port
                                    break
                                }
                            }
                        }

                        if (pairedPort == null) {
                            pushStatusUpdate(
                                context = appContext,
                                message = "Pairing failed—keep the pairing code dialog open and retry.",
                                isSuccess = false
                            )
                            return@launch
                        }

                        val connectedPort = executeColdShellConnect(
                            context = appContext,
                            host = "127.0.0.1",
                            pairingPortUsed = pairedPort
                        )

                        UnifiedShellRouter.probe(appContext)
                        pushStatusUpdate(
                            context = appContext,
                            message = if (connectedPort != null) {
                                "Paired & Connected!"
                            } else {
                                "Paired! Tap Reconnect in ColdShell."
                            },
                            isSuccess = true
                        )
                    } catch (e: Exception) {
                        pushStatusUpdate(
                            context = appContext,
                            message = "Pairing error: ${e.message ?: "connection closed"}",
                            isSuccess = false
                        )
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    private fun pushStatusUpdate(context: Context, message: String, isSuccess: Boolean) {
        val updateIntent = Intent(context, PairingNotificationService::class.java).apply {
            putExtra(PairingNotificationService.EXTRA_STATUS_OVERRIDE, message)
            putExtra(PairingNotificationService.EXTRA_IS_SUCCESS, isSuccess)
        }
        runCatching {
            context.startService(updateIntent)
        }
    }

    private suspend fun executeColdShellPairing(
        context: Context,
        port: Int,
        code: String
    ): Boolean = runCatching {
        LocalAdbClient.pairWithCode(context, port, code).success
    }.getOrDefault(false)

    /**
     * Waits 250ms after SPAKE2 pairing completes so Android tears down the ephemeral pairing port
     * and exposes adbd on the separate connect port. Explicitly excludes [pairingPortUsed] and
     * retries with a 400ms sweep so refused ports never crash the process.
     */
    private suspend fun executeColdShellConnect(
        context: Context,
        host: String,
        pairingPortUsed: Int
    ): Int? {
        delay(250L)

        repeat(2) { attempt ->
            if (attempt > 0) delay(400L)

            val candidateConnectPorts = buildList {
                PairingNotificationService.currentConnectPort
                    ?.takeIf { it != pairingPortUsed }
                    ?.let { add(it) }
                PairingNotificationService.latestConnectPort()
                    ?.takeIf { it != pairingPortUsed && it !in this }
                    ?.let { add(it) }

                val scanned = runCatching {
                    LocalhostAdbPortScanner.findOpenLoopbackPorts()
                }.getOrDefault(emptyList())
                    .filter { it != pairingPortUsed && it !in this }
                addAll(scanned)
            }

            for (port in candidateConnectPorts) {
                val connected = try {
                    LocalAdbClient.connectToPort(context, host, port).success
                } catch (_: ConnectException) {
                    false
                } catch (_: SocketTimeoutException) {
                    false
                } catch (_: SSLException) {
                    false
                } catch (_: Exception) {
                    false
                }
                if (connected) return port
            }
        }
        return null
    }
}
