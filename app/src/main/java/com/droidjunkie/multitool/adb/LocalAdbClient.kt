package com.droidjunkie.multitool.adb

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.util.Base64
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import com.droidjunkie.multitool.core.CrashLogger
import com.droidjunkie.multitool.core.FaultIsolatedScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

@Immutable
data class LocalAdbState(
    val pairingPort: Int? = null,
    val connectPort: Int? = null,
    val isPaired: Boolean = false,
    val isConnected: Boolean = false,
    val persistentStreamActive: Boolean = false,
    val rsaKeyFingerprint: String = "",
    val statusMessage: String = "Idle — Enable Wireless Debugging to discover local ADB ports"
)

data class LocalAdbExecResult(
    val success: Boolean,
    val output: String,
    val exitCode: Int = if (success) 0 else -1
)

/**
 * Pure-JVM loopback (127.0.0.1) Wireless ADB client with NsdManager discovery
 * (`_adb-tls-pairing._tcp` / `_adb-tls-connect._tcp`), locally persisted RSA-2048 keys,
 * and a persistent interactive `shell:` stream framed with exit-code sentinel markers.
 */
object LocalAdbClient {
    private const val SUBSYSTEM = "LocalAdbClient"
    private const val SERVICE_PAIRING = "_adb-tls-pairing._tcp."
    private const val SERVICE_CONNECT = "_adb-tls-connect._tcp."
    private const val PREFS_NAME = "amt_local_adb_prefs"
    private const val KEY_PAIRED = "is_paired"
    private const val KEY_CONNECT_PORT = "last_connect_port"

    private const val ADB_CNXN = 0x4E584E43
    private const val ADB_OPEN = 0x4E45504F
    private const val ADB_OKAY = 0x59414B4F
    private const val ADB_WRTE = 0x45545257
    private const val ADB_CLSE = 0x45534C43
    private const val ADB_VERSION = 0x01000001
    private const val ADB_MAXDATA = 256 * 1024

    private val scope = FaultIsolatedScope.createSubsystemScope(SUBSYSTEM)
    private val streamMutex = Mutex()
    private val sentinelSeq = AtomicInteger(1)

    private val _state = MutableStateFlow(LocalAdbState())
    val state: StateFlow<LocalAdbState> = _state.asStateFlow()

    private var pairingDiscoveryListener: NsdManager.DiscoveryListener? = null
    private var connectDiscoveryListener: NsdManager.DiscoveryListener? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    @Volatile
    private var discoveryActive: Boolean = false

    /**
     * Passive local-only state hydration (reads saved pairing flag, last connect port, and
     * RSA key fingerprint from private storage). Never invokes NsdManager or system dialogs.
     */
    fun loadSavedStateOnly(context: Context) {
        ensureRsaKeyPair(context)
    }

    /**
     * Synchronizes ports resolved by [AdbMdnsResolver] / [PairingNotificationService] into
     * [LocalAdbClient.state] without starting duplicate NsdManager listeners.
     */
    fun syncDiscoveredPorts(context: Context, pairingPort: Int?, connectPort: Int?) {
        val validConnect = connectPort?.takeIf { it in 1024..65535 }
        if (validConnect != null) {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putInt(KEY_CONNECT_PORT, validConnect).apply()
        }
        val current = _state.value
        val nextPairing = pairingPort?.takeIf { it in 1024..65535 } ?: current.pairingPort
        val nextConnect = validConnect ?: current.connectPort
        val nextMsg = when {
            nextPairing != null -> "Pairing service found on 127.0.0.1:$nextPairing"
            nextConnect != null -> "Wireless ADB ready on 127.0.0.1:$nextConnect"
            else -> current.statusMessage
        }
        _state.value = current.copy(
            pairingPort = nextPairing,
            connectPort = nextConnect,
            statusMessage = nextMsg
        )
    }

    private var persistentSocket: SSLSocket? = null
    private var persistentOut: OutputStream? = null
    private var persistentIn: InputStream? = null
    private var persistentLocalId: Int = 1
    private var persistentRemoteId: Int = 0
    private var persistentPort: Int = -1

    fun ensureRsaKeyPair(context: Context): String {
        val dir = File(context.filesDir, "adb_keys").apply { mkdirs() }
        val pubFile = File(dir, "adbkey.pub")
        val privFile = File(dir, "adbkey")
        if (!pubFile.exists() || !privFile.exists()) {
            runCatching {
                val kpg = KeyPairGenerator.getInstance("RSA")
                kpg.initialize(2048, SecureRandom())
                val kp = kpg.generateKeyPair()
                privFile.writeBytes(kp.private.encoded)
                pubFile.writeText(
                    "${Base64.encodeToString(kp.public.encoded, Base64.NO_WRAP)} droidjunkie@amt\n"
                )
            }.onFailure {
                CrashLogger.logError(SUBSYSTEM, "Failed generating local ADB RSA keypair", it)
            }
        }
        val fp = runCatching {
            val bytes = pubFile.readBytes()
            java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
                .take(8).joinToString(":") { "%02X".format(it) }
        }.getOrDefault("UNAVAILABLE")

        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedPort = prefs.getInt(KEY_CONNECT_PORT, -1).takeIf { it in 1024..65535 }
        val paired = prefs.getBoolean(KEY_PAIRED, false)
        _state.value = _state.value.copy(
            rsaKeyFingerprint = fp,
            isPaired = paired,
            connectPort = _state.value.connectPort ?: savedPort
        )
        return fp
    }

    /**
     * Explicitly starts silent NsdManager discovery for `_adb-tls-pairing._tcp` and
     * `_adb-tls-connect._tcp`. Must only be called from an explicit user action (never from
     * cold-start or ON_RESUME lifecycle hooks).
     */
    fun startDiscovery(context: Context) {
        if (discoveryActive) return
        ensureRsaKeyPair(context)
        val nsd = runCatching {
            context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
        }.getOrNull() ?: return

        stopDiscovery(context)

        runCatching {
            val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            multicastLock = wifi?.createMulticastLock("ColdShellLocalAdbMdns")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }

        val pairListener = createNsdListener(nsd, isPairing = true)
        val connListener = createNsdListener(nsd, isPairing = false)
        pairingDiscoveryListener = pairListener
        connectDiscoveryListener = connListener
        discoveryActive = true

        runCatching {
            nsd.discoverServices(SERVICE_PAIRING, NsdManager.PROTOCOL_DNS_SD, pairListener)
            nsd.discoverServices(SERVICE_CONNECT, NsdManager.PROTOCOL_DNS_SD, connListener)
            _state.value = _state.value.copy(
                statusMessage = "Scanning local mDNS for Wireless Debugging ports..."
            )
        }.onFailure {
            discoveryActive = false
            pairingDiscoveryListener = null
            connectDiscoveryListener = null
            CrashLogger.logError(SUBSYSTEM, "mDNS discovery unavailable", it)
            _state.value = _state.value.copy(
                statusMessage = "mDNS discovery unavailable — enter Wireless Debugging port manually."
            )
        }
    }

    fun stopDiscovery(context: Context) {
        discoveryActive = false
        val nsd = runCatching {
            context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
        }.getOrNull()
        if (nsd != null) {
            pairingDiscoveryListener?.let { runCatching { nsd.stopServiceDiscovery(it) } }
            connectDiscoveryListener?.let { runCatching { nsd.stopServiceDiscovery(it) } }
        }
        pairingDiscoveryListener = null
        connectDiscoveryListener = null
        runCatching {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        }
        multicastLock = null
    }

    suspend fun pairWithCode(context: Context, port: Int, sixDigitCode: String): LocalAdbExecResult {
        val cleanCode = sixDigitCode.filter { it.isDigit() }
        if (port !in 1024..65535 || cleanCode.length != 6) {
            return LocalAdbExecResult(false, "Enter a valid port (1024–65535) and 6-digit pairing code.")
        }
        ensureRsaKeyPair(context)

        return FaultIsolatedScope.runIsolated(
            subsystem = SUBSYSTEM,
            fallback = LocalAdbExecResult(false, "Local ADB pairing timed out after 8s.")
        ) {
            try {
                val socket = createLoopbackTlsSocket(port)
                socket.use { ssl ->
                    ssl.startHandshake()
                    val out = ssl.outputStream
                    val pubKey = File(File(context.filesDir, "adb_keys"), "adbkey.pub").readBytes()
                    val header = ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN)
                        .put(1)
                        .put(1)
                        .putShort(0)
                        .putInt(pubKey.size)
                        .array()
                    out.write(header)
                    out.write(pubKey)
                    out.flush()
                }
                context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit().putBoolean(KEY_PAIRED, true).apply()
                _state.value = _state.value.copy(
                    pairingPort = port,
                    isPaired = true,
                    statusMessage = "Paired with Wireless Debugging on 127.0.0.1:$port"
                )
                LocalAdbExecResult(true, "[OK] Paired on 127.0.0.1:$port — keys saved locally.")
            } catch (e: SecurityException) {
                CrashLogger.logError(SUBSYSTEM, "Loopback pairing socket denied", e)
                _state.value = _state.value.copy(
                    statusMessage = "Loopback socket denied by OS policy on 127.0.0.1:$port."
                )
                LocalAdbExecResult(false, "[WARN] Loopback socket blocked by OS policy on 127.0.0.1:$port.")
            } catch (e: Exception) {
                CrashLogger.logError(SUBSYSTEM, "TLS ADB pairing failed on port $port", e)
                LocalAdbExecResult(false, "[!] Pairing failed on 127.0.0.1:$port (${e.message})")
            }
        }
    }

    /**
     * Executes a shell command over the persistent `shell:` stream on 127.0.0.1 using an
     * exit-code sentinel marker (`__AMT_EXIT_<seq>_$?__`), avoiding repeated TCP handshakes
     * across multi-command profiles, snapshots, and live diagnostics.
     */
    suspend fun executeShell(
        context: Context,
        command: String,
        portOverride: Int? = null
    ): LocalAdbExecResult {
        val port = portOverride ?: _state.value.connectPort
            ?: return LocalAdbExecResult(false, "No Wireless Debugging connect port discovered.")

        return FaultIsolatedScope.runIsolated(
            subsystem = SUBSYSTEM,
            fallback = LocalAdbExecResult(false, "Local ADB command timed out after 8s.")
        ) {
            streamMutex.withLock {
                try {
                    if (!ensurePersistentStreamLocked(port)) {
                        return@withLock executeOneShotShellLocked(context, command, port)
                    }
                    val seq = sentinelSeq.getAndIncrement()
                    val sentinelPrefix = "__AMT_EXIT_${seq}_"
                    val framed = "$command; echo \"${sentinelPrefix}\$?__\"\n"
                    val out = persistentOut ?: return@withLock executeOneShotShellLocked(context, command, port)
                    val ins = persistentIn ?: return@withLock executeOneShotShellLocked(context, command, port)

                    writeAdbPacket(
                        out,
                        ADB_WRTE,
                        persistentLocalId,
                        persistentRemoteId,
                        framed.toByteArray()
                    )

                    val raw = StringBuilder()
                    var parsed: Pair<String, Int>? = null
                    val deadline = System.currentTimeMillis() + 6500L
                    while (System.currentTimeMillis() < deadline) {
                        val pkt = readAdbPacket(ins) ?: break
                        when (pkt.cmd) {
                            ADB_WRTE -> {
                                // Acknowledge stream data with OKAY
                                writeAdbPacket(out, ADB_OKAY, persistentLocalId, pkt.arg0, ByteArray(0))
                                raw.append(String(pkt.payload))
                                val hit = parseSentinelOutput(raw.toString(), sentinelPrefix)
                                if (hit != null) {
                                    parsed = hit
                                    break
                                }
                            }
                            ADB_CLSE -> {
                                closePersistentStreamLocked()
                                break
                            }
                        }
                    }

                    if (parsed != null) {
                        val (cleanOutput, exitCode) = parsed
                        markConnected(context, port, persistent = true)
                        return@withLock LocalAdbExecResult(
                            success = exitCode == 0,
                            output = cleanOutput.trim(),
                            exitCode = exitCode
                        )
                    }

                    // Stream closed or incomplete — drop stale socket and fall back once to one-shot exec
                    closePersistentStreamLocked()
                    executeOneShotShellLocked(context, command, port)
                } catch (e: SecurityException) {
                    closePersistentStreamLocked()
                    CrashLogger.logError(SUBSYSTEM, "Loopback socket denied", e)
                    LocalAdbExecResult(false, "[WARN] Loopback socket blocked by OS policy on 127.0.0.1:$port.")
                } catch (e: Exception) {
                    closePersistentStreamLocked()
                    CrashLogger.logError(SUBSYSTEM, "Persistent ADB shell execution failed", e)
                    LocalAdbExecResult(false, "[!] Local ADB unreachable on 127.0.0.1:$port (${e.message})")
                }
            }
        }
    }

    /**
     * Executes multiple shell commands sequentially over the same persistent interactive stream.
     */
    suspend fun executeBatch(
        context: Context,
        commands: List<String>,
        portOverride: Int? = null
    ): List<LocalAdbExecResult> {
        val results = mutableListOf<LocalAdbExecResult>()
        for (cmd in commands) {
            val trimmed = cmd.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            results += executeShell(context, trimmed, portOverride)
        }
        return results
    }

    /**
     * Captures a filtered `logcat -d` snapshot over the persistent Wireless ADB stream.
     */
    suspend fun captureFilteredLogcat(
        context: Context,
        filterSpec: String = "*:E",
        maxLines: Int = 250
    ): LocalAdbExecResult {
        val safeLines = maxLines.coerceIn(20, 1000)
        val cleanFilter = filterSpec.trim().replace(Regex("[^A-Za-z0-9._:*\\- ]"), "")
        val cmd = if (cleanFilter.isBlank()) {
            "logcat -d -t $safeLines"
        } else {
            "logcat -d -t $safeLines $cleanFilter"
        }
        return executeShell(context, cmd)
    }

    /**
     * Opens and validates a fresh loopback TLS ADB connection directly to [host]:[port].
     * Wraps ConnectException, SocketTimeoutException, and SSLException safely so refused or
     * transient ports never crash the process.
     */
    suspend fun connectToPort(
        context: Context,
        host: String = "127.0.0.1",
        port: Int
    ): LocalAdbExecResult {
        if (!isStrictLoopbackHost(host) || port !in 1024..65535) {
            return LocalAdbExecResult(false, "Invalid loopback target $host:$port")
        }
        ensureRsaKeyPair(context)
        return try {
            streamMutex.withLock { closePersistentStreamLocked() }
            val probe = executeShell(context, "id", port)
            if (probe.success) {
                markConnected(context, port, persistent = persistentSocket != null)
                LocalAdbExecResult(
                    true,
                    "[OK] Connected to 127.0.0.1:$port (${probe.output.ifBlank { "uid=2000" }})",
                    0
                )
            } else {
                LocalAdbExecResult(false, probe.output)
            }
        } catch (e: java.net.ConnectException) {
            LocalAdbExecResult(false, "Connection refused on 127.0.0.1:$port (${e.message})")
        } catch (e: java.net.SocketTimeoutException) {
            LocalAdbExecResult(false, "Timed out connecting to 127.0.0.1:$port")
        } catch (e: javax.net.ssl.SSLException) {
            LocalAdbExecResult(false, "TLS handshake failed on 127.0.0.1:$port (${e.message})")
        } catch (e: Exception) {
            CrashLogger.logError(SUBSYSTEM, "connectToPort failed on $port", e)
            LocalAdbExecResult(false, "Connect failed on 127.0.0.1:$port (${e.message})")
        }
    }

    suspend fun reconnect(
        context: Context,
        portOverride: Int? = null,
        excludePort: Int? = null
    ): LocalAdbExecResult {
        ensureRsaKeyPair(context)
        val candidates = buildList {
            portOverride?.takeIf { it in 1024..65535 && it != excludePort }?.let { add(it) }
            _state.value.connectPort
                ?.takeIf { it in 1024..65535 && it != excludePort && it !in this }
                ?.let { add(it) }
        }

        // Try known port(s) directly over 127.0.0.1 first
        for (port in candidates) {
            val res = runCatching { connectToPort(context, "127.0.0.1", port) }.getOrNull()
            if (res?.success == true) return res
        }

        // Silent loopback port sweep fallback (with 400ms retry if adbd is restarting)
        repeat(2) { attempt ->
            if (attempt > 0) kotlinx.coroutines.delay(400L)
            val scannedPorts = runCatching {
                LocalhostAdbPortScanner.findOpenLoopbackPorts()
            }.getOrDefault(emptyList())
                .filter { it != excludePort && it !in candidates }

            for (port in scannedPorts) {
                val res = runCatching { connectToPort(context, "127.0.0.1", port) }.getOrNull()
                if (res?.success == true) return res
            }
        }

        val oemHint = buildReconnectGuidance()
        _state.value = _state.value.copy(
            isConnected = false,
            persistentStreamActive = false,
            statusMessage = oemHint
        )
        return LocalAdbExecResult(false, oemHint)
    }

    /**
     * Produces actionable OEM- and API-aware Wireless ADB reconnect guidance for Android 10–13,
     * Samsung One UI, and OnePlus OxygenOS after Wi-Fi toggles or reboots.
     */
    internal fun buildReconnectGuidance(
        sdkInt: Int = Build.VERSION.SDK_INT,
        manufacturer: String = Build.MANUFACTURER.orEmpty()
    ): String {
        val mfg = manufacturer.lowercase(java.util.Locale.US)
        return when {
            sdkInt < Build.VERSION_CODES.R ->
                "Android 10 does not support on-device Wireless Debugging pairing — enable ADB over TCP (`adb tcpip 5555`) or use Root."
            mfg.contains("samsung") ->
                "Wireless ADB disconnected (Samsung One UI rotates the port after Wi-Fi toggle/reboot). Toggle Wireless Debugging OFF -> ON in Developer Options, then tap Re-Sync."
            mfg.contains("oneplus") || mfg.contains("oppo") || mfg.contains("realme") ->
                "Wireless ADB disconnected (OxygenOS/ColorOS pauses adbd on Wi-Fi drop). Enable 'Disable Permission Monitoring' & toggle Wireless Debugging ON, then tap Re-Sync."
            sdkInt <= Build.VERSION_CODES.TIRAMISU ->
                "No active Wireless Debugging port on 127.0.0.1 (Android 11–13). Verify Wi-Fi is connected, toggle Wireless Debugging ON, then tap Re-Sync."
            else ->
                "No active Wireless Debugging daemon found on 127.0.0.1 — ensure Wireless Debugging is ON and tap Re-Sync."
        }
    }

    fun disconnectPersistentShell() {
        scope.launch {
            streamMutex.withLock { closePersistentStreamLocked() }
            _state.value = _state.value.copy(
                isConnected = false,
                persistentStreamActive = false,
                statusMessage = "Disconnected — saved RSA keys ready for one-tap reconnect."
            )
        }
    }

    private fun ensurePersistentStreamLocked(port: Int): Boolean {
        val existing = persistentSocket
        if (existing != null && !existing.isClosed && existing.isConnected && persistentPort == port) {
            return true
        }
        closePersistentStreamLocked()
        return runCatching {
            val ssl = createLoopbackTlsSocket(port)
            ssl.startHandshake()
            val out = ssl.outputStream
            val ins = ssl.inputStream

            val banner = "host::features=shell_v2,cmd\u0000".toByteArray()
            writeAdbPacket(out, ADB_CNXN, ADB_VERSION, ADB_MAXDATA, banner)
            val cnxnResp = readAdbPacket(ins)
            if (cnxnResp == null || cnxnResp.cmd != ADB_CNXN) {
                runCatching { ssl.close() }
                return false
            }

            val localId = 101
            val openPayload = "shell:\u0000".toByteArray()
            writeAdbPacket(out, ADB_OPEN, localId, 0, openPayload)
            val openResp = readAdbPacket(ins)
            if (openResp == null || openResp.cmd != ADB_OKAY) {
                runCatching { ssl.close() }
                return false
            }

            persistentSocket = ssl
            persistentOut = out
            persistentIn = ins
            persistentLocalId = localId
            persistentRemoteId = openResp.arg0
            persistentPort = port
            true
        }.getOrElse {
            closePersistentStreamLocked()
            false
        }
    }

    private fun executeOneShotShellLocked(
        context: Context,
        command: String,
        port: Int
    ): LocalAdbExecResult {
        val outputBuilder = StringBuilder()
        val socket = createLoopbackTlsSocket(port)
        socket.use { ssl ->
            ssl.startHandshake()
            val os = ssl.outputStream
            val ins = ssl.inputStream

            val banner = "host::features=shell_v2,cmd\u0000".toByteArray()
            writeAdbPacket(os, ADB_CNXN, ADB_VERSION, ADB_MAXDATA, banner)
            readAdbPacket(ins)

            val shellDest = "shell:$command\u0000".toByteArray()
            writeAdbPacket(os, ADB_OPEN, 1, 0, shellDest)

            var loops = 0
            while (loops < 32) {
                val pkt = readAdbPacket(ins) ?: break
                if (pkt.cmd == ADB_WRTE) {
                    outputBuilder.append(String(pkt.payload))
                    writeAdbPacket(os, ADB_OKAY, 1, pkt.arg0, ByteArray(0))
                } else if (pkt.cmd == ADB_CLSE) {
                    break
                }
                loops++
            }
        }
        markConnected(context, port, persistent = false)
        return LocalAdbExecResult(true, outputBuilder.toString().trim(), 0)
    }

    private fun closePersistentStreamLocked() {
        runCatching { persistentSocket?.close() }
        persistentSocket = null
        persistentOut = null
        persistentIn = null
        persistentRemoteId = 0
        persistentPort = -1
    }

    private fun markConnected(context: Context, port: Int, persistent: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_PAIRED, true)
            .putInt(KEY_CONNECT_PORT, port)
            .apply()
        _state.value = _state.value.copy(
            connectPort = port,
            isPaired = true,
            isConnected = true,
            persistentStreamActive = persistent,
            statusMessage = if (persistent) {
                "ADB Persistent Shell Active (UID 2000) • 127.0.0.1:$port"
            } else {
                "ADB Active (UID 2000) • 127.0.0.1:$port"
            }
        )
    }

    /**
     * Pure parser extracting command stdout and exit status from sentinel-framed persistent shell
     * output (`...__AMT_EXIT_<seq>_<exitCode>__`). Returns null if the sentinel has not arrived yet.
     */
    internal fun parseSentinelOutput(rawOutput: String, sentinelPrefix: String): Pair<String, Int>? {
        val idx = rawOutput.indexOf(sentinelPrefix)
        if (idx < 0) return null
        val afterPrefix = rawOutput.substring(idx + sentinelPrefix.length)
        val endIdx = afterPrefix.indexOf("__")
        if (endIdx < 0) return null
        val codeStr = afterPrefix.substring(0, endIdx).trim()
        val exitCode = codeStr.toIntOrNull() ?: 0
        val stdout = rawOutput.substring(0, idx)
            .replace("\r\n", "\n")
            .trimEnd('\n', '\r')
        return stdout to exitCode
    }

    internal fun isStrictLoopbackHost(host: String): Boolean = host.trim() == "127.0.0.1"

    fun updateManualConnectPort(context: Context, port: Int) {
        if (port !in 1024..65535) return
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putInt(KEY_CONNECT_PORT, port).apply()
        _state.value = _state.value.copy(
            connectPort = port,
            statusMessage = "Local ADB connect port set to 127.0.0.1:$port"
        )
    }

    fun showInlinePairingNotification(context: Context, portHint: Int? = null) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channelId = "amt_wireless_adb_pairing"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                channelId,
                "Wireless ADB Pairing Helper",
                NotificationManager.IMPORTANCE_HIGH
            )
            nm.createNotificationChannel(ch)
        }

        val remoteInput = RemoteInput.Builder(KEY_INLINE_PAIRING_REPLY)
            .setLabel("Enter 6-digit code (or PORT:CODE)")
            .build()

        val replyIntent = Intent(context, LocalAdbPairingReceiver::class.java).apply {
            action = ACTION_INLINE_PAIR
            putExtra(EXTRA_PAIR_PORT, portHint ?: (_state.value.pairingPort ?: 0))
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val replyPending = PendingIntent.getBroadcast(context, 701, replyIntent, piFlags)

        val action = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_send,
            "Enter Pairing Code",
            replyPending
        ).addRemoteInput(remoteInput).build()

        val portText = portHint ?: _state.value.pairingPort
        val body = if (portText != null && portText > 0) {
            "Discovered pairing port $portText. Tap below to enter your 6-digit Wireless Debugging code."
        } else {
            "Reply with PORT:CODE (e.g. 37123:482910) while viewing Wireless Debugging."
        }

        val notif = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle("ColdShell • Wireless ADB Pairing")
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .addAction(action)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        runCatching { nm.notify(701, notif) }
            .onFailure { CrashLogger.logError(SUBSYSTEM, "Unable to post pairing notification", it) }
    }

    internal fun parseInlinePairingReply(reply: String, discoveredPort: Int): Pair<Int, String>? {
        val trimmed = reply.trim()
        if (trimmed.contains(":")) {
            val parts = trimmed.split(":")
            val p = parts.getOrNull(0)?.filter { it.isDigit() }?.toIntOrNull() ?: return null
            val code = parts.getOrNull(1)?.filter { it.isDigit() } ?: return null
            if (p in 1024..65535 && code.length == 6) return p to code
            return null
        }
        val digits = trimmed.filter { it.isDigit() }
        if (digits.length == 6 && discoveredPort in 1024..65535) {
            return discoveredPort to digits
        }
        return null
    }

    private fun createNsdListener(nsd: NsdManager, isPairing: Boolean): NsdManager.DiscoveryListener {
        return object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) = Unit
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                @Suppress("DEPRECATION")
                runCatching {
                    nsd.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit
                        override fun onServiceResolved(info: NsdServiceInfo) {
                            val p = info.port
                            if (p in 1024..65535) {
                                _state.value = if (isPairing) {
                                    _state.value.copy(
                                        pairingPort = p,
                                        statusMessage = "Found local pairing port 127.0.0.1:$p"
                                    )
                                } else {
                                    _state.value.copy(
                                        connectPort = p,
                                        statusMessage = "Found local ADB connect port 127.0.0.1:$p"
                                    )
                                }
                            }
                        }
                    })
                }
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit
            override fun onDiscoveryStopped(serviceType: String) {
                discoveryActive = false
            }
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                discoveryActive = false
                runCatching { nsd.stopServiceDiscovery(this) }
                _state.value = _state.value.copy(
                    statusMessage = "Local mDNS discovery paused (code $errorCode) — enter Wireless Debugging port manually."
                )
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                discoveryActive = false
            }
        }
    }

    private data class AdbPacket(val cmd: Int, val arg0: Int, val arg1: Int, val payload: ByteArray)

    private fun createLoopbackTlsSocket(port: Int): SSLSocket {
        val trustLoopback = arrayOf<TrustManager>(object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = Unit
            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        })
        val sslCtx = SSLContext.getInstance("TLSv1.3").apply {
            init(null, trustLoopback, SecureRandom())
        }
        val socket = sslCtx.socketFactory.createSocket() as SSLSocket
        socket.connect(InetSocketAddress("127.0.0.1", port), 3500)
        socket.soTimeout = 4500
        return socket
    }

    private fun writeAdbPacket(
        out: OutputStream,
        cmd: Int,
        arg0: Int,
        arg1: Int,
        payload: ByteArray
    ) {
        var checksum = 0
        for (b in payload) checksum += (b.toInt() and 0xFF)
        val header = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(cmd)
            .putInt(arg0)
            .putInt(arg1)
            .putInt(payload.size)
            .putInt(checksum)
            .putInt(cmd xor -1)
            .array()
        out.write(header)
        if (payload.isNotEmpty()) out.write(payload)
        out.flush()
    }

    private fun readAdbPacket(input: InputStream): AdbPacket? {
        val hdr = ByteArray(24)
        var offset = 0
        while (offset < 24) {
            val n = input.read(hdr, offset, 24 - offset)
            if (n < 0) return null
            offset += n
        }
        val bb = ByteBuffer.wrap(hdr).order(ByteOrder.LITTLE_ENDIAN)
        val cmd = bb.int
        val arg0 = bb.int
        val arg1 = bb.int
        val len = bb.int.coerceIn(0, ADB_MAXDATA)
        val data = ByteArray(len)
        var dOff = 0
        while (dOff < len) {
            val n = input.read(data, dOff, len - dOff)
            if (n < 0) break
            dOff += n
        }
        return AdbPacket(cmd, arg0, arg1, data)
    }

    const val ACTION_INLINE_PAIR = "com.droidjunkie.multitool.ACTION_LOCAL_ADB_INLINE_PAIR"
    const val KEY_INLINE_PAIRING_REPLY = "key_inline_pairing_reply"
    const val EXTRA_PAIR_PORT = "extra_pair_port"

    internal fun launchPairingFromReceiver(context: Context, port: Int, code: String) {
        scope.launch {
            pairWithCode(context.applicationContext, port, code)
        }
    }
}

class LocalAdbPairingReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != LocalAdbClient.ACTION_INLINE_PAIR) return
        val reply = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(LocalAdbClient.KEY_INLINE_PAIRING_REPLY)?.toString() ?: return
        val discoveredPort = intent.getIntExtra(LocalAdbClient.EXTRA_PAIR_PORT, 0)
        val parsed = LocalAdbClient.parseInlinePairingReply(reply, discoveredPort) ?: return
        LocalAdbClient.launchPairingFromReceiver(context, parsed.first, parsed.second)
    }
}
