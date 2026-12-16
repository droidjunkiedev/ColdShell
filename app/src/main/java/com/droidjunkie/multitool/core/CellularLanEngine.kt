package com.droidjunkie.multitool.core

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellIdentityLte
import android.telephony.CellIdentityNr
import android.telephony.CellSignalStrengthLte
import android.telephony.CellSignalStrengthNr
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.ServerSocket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

data class CellTowerInfo(
    val rat: String, // NR 5G, LTE
    val bandLabel: String,
    val pci: Int,
    val arfcn: Int,
    val rsrpDbm: Int,
    val sinrDb: Int?,
    val registered: Boolean
)

data class CellularSnapshot(
    val operatorName: String,
    val networkTypeLabel: String,
    val imsRegisteredHint: String,
    val towers: List<CellTowerInfo>,
    val permissionMissing: Boolean = false
)

data class BootImageInspection(
    val fileName: String,
    val sizeBytes: Long,
    val validAndroidMagic: Boolean,
    val headerVersion: Int,
    val kernelSize: Int,
    val ramdiskSize: Int,
    val pageSize: Int,
    val sha256: String,
    val summary: String
)

data class ApkForensicsReport(
    val packageName: String,
    val nativeAbis: List<String>,
    val nativeLibs: List<String>,
    val detectedTrackers: List<String>,
    val dexCount: Int
)

object CellularLanEngine {

    @SuppressLint("MissingPermission")
    fun readCellularSnapshot(context: Context): CellularSnapshot {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasPhone = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            ?: return CellularSnapshot("Unavailable", "No Radio", "Unknown", emptyList(), permissionMissing = false)

        val operator = runCatching { tm.networkOperatorName.orEmpty().ifBlank { "No SIM / Offline" } }.getOrDefault("Unavailable")
        val netType = if (hasPhone) {
            runCatching {
                when (tm.dataNetworkType) {
                    TelephonyManager.NETWORK_TYPE_NR -> "5G NR"
                    TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE"
                    TelephonyManager.NETWORK_TYPE_HSPAP, TelephonyManager.NETWORK_TYPE_UMTS -> "3G UMTS/HSPA"
                    TelephonyManager.NETWORK_TYPE_EDGE, TelephonyManager.NETWORK_TYPE_GPRS -> "2G GSM"
                    else -> "Offline / Idle"
                }
            }.getOrDefault("Unavailable")
        } else {
            "Grant Phone Permission"
        }

        val imsHint = runCatching {
            val volteProp = readProp("persist.dbg.volte_avail_ovr")
            val vowifiProp = readProp("persist.dbg.wfc_avail_ovr")
            when {
                volteProp == "1" && vowifiProp == "1" -> "VoLTE + VoWiFi Capable"
                volteProp == "1" -> "VoLTE Capable"
                else -> "Check *#*#4636#*#* for live IMS"
            }
        }.getOrDefault("Check *#*#4636#*#*")

        if (!hasFine) {
            return CellularSnapshot(operator, netType, imsHint, emptyList(), permissionMissing = true)
        }

        val towers = mutableListOf<CellTowerInfo>()
        runCatching {
            val infos = tm.allCellInfo.orEmpty()
            for (ci in infos) {
                when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && ci is CellInfoNr -> {
                        val id = ci.cellIdentity as? CellIdentityNr
                        val ss = ci.cellSignalStrength as? CellSignalStrengthNr
                        if (id != null && ss != null) {
                            val arfcn = id.nrarfcn
                            towers += CellTowerInfo(
                                rat = "5G NR",
                                bandLabel = nrBandFromArfcn(arfcn),
                                pci = id.pci,
                                arfcn = arfcn,
                                rsrpDbm = ss.ssRsrp,
                                sinrDb = ss.ssSinr.takeIf { it != Int.MAX_VALUE },
                                registered = ci.isRegistered
                            )
                        }
                    }

                    ci is CellInfoLte -> {
                        val id: CellIdentityLte = ci.cellIdentity
                        val ss: CellSignalStrengthLte = ci.cellSignalStrength
                        val earfcn = id.earfcn
                        towers += CellTowerInfo(
                            rat = "4G LTE",
                            bandLabel = lteBandFromEarfcn(earfcn),
                            pci = id.pci,
                            arfcn = earfcn,
                            rsrpDbm = ss.rsrp,
                            sinrDb = ss.rssnr.takeIf { it != Int.MAX_VALUE },
                            registered = ci.isRegistered
                        )
                    }
                }
            }
        }.onFailure {
            CrashLogger.logError("CellularLanEngine", "Failed reading cell info", it)
        }

        return CellularSnapshot(
            operatorName = operator,
            networkTypeLabel = netType,
            imsRegisteredHint = imsHint,
            towers = towers.sortedByDescending { it.registered },
            permissionMissing = false
        )
    }

    fun nrBandFromArfcn(nrarfcn: Int): String = when (nrarfcn) {
        in 123400..130400 -> "n71 (600 MHz)"
        in 145800..149200 -> "n12 (700 MHz)"
        in 151600..160600 -> "n5 / n26 (850 MHz)"
        in 386000..398000 -> "n2 (1900 MHz)"
        in 422000..440000 -> "n66 (AWS)"
        in 499200..537999 -> "n41 (2.5 GHz)"
        in 620000..653333 -> "n78 (3.5 GHz C-Band)"
        in 620000..680000 -> "n77 (3.7 GHz C-Band)"
        else -> if (nrarfcn > 0) "NR ARFCN $nrarfcn" else "NR Unknown"
    }

    fun lteBandFromEarfcn(earfcn: Int): String = when (earfcn) {
        in 0..599 -> "B1 (2100)"
        in 600..1199 -> "B2 (1900)"
        in 1200..1949 -> "B3 (1800)"
        in 1950..2399 -> "B4 (AWS)"
        in 2400..2649 -> "B5 (850)"
        in 2750..3449 -> "B7 (2600)"
        in 5010..5179 -> "B12 (700)"
        in 5180..5279 -> "B13 (700)"
        in 5730..5849 -> "B17 (700)"
        in 6150..6449 -> "B20 (800)"
        in 66436..67335 -> "B66 (AWS-3)"
        in 68586..68935 -> "B71 (600)"
        else -> if (earfcn > 0) "LTE EARFCN $earfcn" else "LTE Unknown"
    }

    /**
     * Attempts to probe whether local LAN socket binding is permitted.
     * In ColdShell's hardened loopback build, outbound remote socket connections are blocked by OS policy
     * binding at the kernel/sandbox level; we report that cleanly without crashing.
     */
    suspend fun probeLanDropCapability(port: Int = 8484): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        try {
            ServerSocket(port).use { socket ->
                true to "Local socket ready on port ${socket.localPort}"
            }
        } catch (_: SecurityException) {
            false to "Zero-Network Sandbox enforced: INTERNET permission is stripped from this APK, so TCP sockets are blocked by Android OS. Use Optical Animated QR Transfer or USB/SAF export instead."
        } catch (e: Exception) {
            false to "LAN socket unavailable: ${e.message}"
        }
    }

    /**
     * Inspects an Android boot.img / init_boot.img header (ANDROID! magic, header version v0..v4,
     * kernel/ramdisk/page sizes) and computes SHA-256 digest offline.
     */
    suspend fun inspectBootImage(context: Context, uri: Uri, displayName: String): BootImageInspection =
        withContext(Dispatchers.IO) {
            val md = MessageDigest.getInstance("SHA-256")
            var totalSize = 0L
            val header = ByteArray(64)
            var headerFilled = 0

            context.contentResolver.openInputStream(uri)?.use { input ->
                val buf = ByteArray(32 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    if (headerFilled < header.size) {
                        val copyLen = minOf(read, header.size - headerFilled)
                        System.arraycopy(buf, 0, header, headerFilled, copyLen)
                        headerFilled += copyLen
                    }
                    md.update(buf, 0, read)
                    totalSize += read
                }
            } ?: error("Unable to open image stream")

            val magic = if (headerFilled >= 8) String(header, 0, 8, Charsets.US_ASCII) else ""
            val validMagic = magic == "ANDROID!"
            val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            val kernelSize = if (headerFilled >= 12) bb.getInt(8) else 0
            val ramdiskSize = if (headerFilled >= 20) bb.getInt(16) else 0
            val headerVersion = if (headerFilled >= 44) bb.getInt(40) else 0
            val pageSize = if (validMagic && headerVersion in 0..2 && headerFilled >= 40) {
                bb.getInt(36)
            } else if (validMagic && headerVersion >= 3) {
                4096
            } else {
                0
            }

            val sha256 = md.digest().joinToString("") { "%02x".format(it) }
            val summary = if (validMagic) {
                "Valid Android Boot Image v$headerVersion • Kernel ${kernelSize / 1024} KB • Ramdisk ${ramdiskSize / 1024} KB • Page $pageSize B"
            } else {
                "Not an ANDROID! boot image header (magic='${magic.replace('\u0000', '.')}') — verify before flashing!"
            }

            BootImageInspection(
                fileName = displayName,
                sizeBytes = totalSize,
                validAndroidMagic = validMagic,
                headerVersion = headerVersion,
                kernelSize = kernelSize,
                ramdiskSize = ramdiskSize,
                pageSize = pageSize,
                sha256 = sha256,
                summary = summary
            )
        }

    private val knownTrackerSignatures: Map<String, String> = mapOf(
        "appsflyer" to "AppsFlyer Analytics",
        "adjust" to "Adjust Attribution",
        "firebase" to "Firebase / Google Analytics",
        "crashlytics" to "Crashlytics Telemetry",
        "facebook" to "Meta / Facebook SDK",
        "doubleclick" to "Google AdMob / DoubleClick",
        "applovin" to "AppLovin Ads",
        "unityads" to "Unity Ads",
        "mixpanel" to "Mixpanel Tracking",
        "amplitude" to "Amplitude Analytics",
        "branch.io" to "Branch Deep-Link Tracker",
        "sentry" to "Sentry Telemetry",
        "onesignal" to "OneSignal Push Tracker",
        "braze" to "Braze Marketing SDK"
    )

    suspend fun scanApkForensics(context: Context, packageName: String): ApkForensicsReport =
        withContext(Dispatchers.IO) {
            val appInfo = context.packageManager.getApplicationInfo(packageName, 0)
            val apkFile = File(appInfo.sourceDir)
            val abis = linkedSetOf<String>()
            val libs = mutableListOf<String>()
            val trackers = linkedSetOf<String>()
            var dexCount = 0

            runCatching {
                ZipFile(apkFile).use { zip ->
                    val entries = zip.entries()
                    while (entries.hasMoreElements()) {
                        val name = entries.nextElement().name
                        val lower = name.lowercase(Locale.US)
                        if (name.startsWith("lib/") && name.endsWith(".so")) {
                            val parts = name.split("/")
                            if (parts.size >= 3) {
                                abis += parts[1]
                                libs += "${parts[1]}/${parts.last()}"
                            }
                        }
                        if (lower.endsWith(".dex")) dexCount++
                        for ((sig, label) in knownTrackerSignatures) {
                            if (lower.contains(sig)) trackers += label
                        }
                    }
                }
            }.onFailure {
                CrashLogger.logError("ApkForensics", "Failed scanning $packageName", it)
            }

            ApkForensicsReport(
                packageName = packageName,
                nativeAbis = abis.toList(),
                nativeLibs = libs.distinct().take(60),
                detectedTrackers = trackers.toList(),
                dexCount = dexCount
            )
        }

    suspend fun runSandboxedCommand(
        command: String,
        mode: String = "STANDARD",
        timeoutSeconds: Long = 10L
    ): Pair<Int, String> = withContext(Dispatchers.IO) {
        if (command.isBlank()) return@withContext 0 to ""
        if (mode == "ROOT") {
            val res = RootShell.exec(command)
            return@withContext res.exitCode to listOf(res.stdout, res.stderr).filter { it.isNotBlank() }.joinToString("\n")
        }
        try {
            val proc = ProcessBuilder("sh", "-c", command)
                .redirectErrorStream(true)
                .start()
            val finished = proc.waitFor(timeoutSeconds, TimeUnit.SECONDS)
            if (!finished) {
                proc.destroyForcibly()
                return@withContext -1 to "Timed out after ${timeoutSeconds}s"
            }
            val output = BufferedReader(InputStreamReader(proc.inputStream)).use { it.readText().trim() }
            proc.exitValue() to output
        } catch (e: Exception) {
            -1 to "Error: ${e.message}"
        }
    }

    private fun readProp(key: String): String = runCatching {
        val cls = Class.forName("android.os.SystemProperties")
        (cls.getMethod("get", String::class.java).invoke(null, key) as? String)?.trim().orEmpty()
    }.getOrDefault("")
}
