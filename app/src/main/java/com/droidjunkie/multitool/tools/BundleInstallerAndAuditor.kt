package com.droidjunkie.multitool.tools

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import com.droidjunkie.multitool.core.CrashLogger
import com.droidjunkie.multitool.shell.BridgeCommandResult
import com.droidjunkie.multitool.shell.PrivilegedShellBridge
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ApkPreInstallAudit(
    val fileName: String,
    val packageName: String,
    val versionName: String,
    val minSdk: Int,
    val targetSdk: Int,
    val signingSha256: String,
    val dangerousPermissions: List<String>,
    val detectedTrackers: List<String>,
    val totalPermissions: Int
)

data class BinaryHeaderInspection(
    val fileName: String,
    val formatLabel: String,
    val magicHex: String,
    val details: List<Pair<String, String>>
)

data class StorageTreemapBucket(
    val label: String,
    val path: String,
    val bytes: Long,
    val fileCount: Int
)

data class StorageBenchmarkResult(
    val sequentialWriteMbPerSec: Double,
    val sequentialReadMbPerSec: Double,
    val random4kReadIops: Double
)

/**
 * Phase 4 APK/Bundle Installer & Auditor, boot.img/payload.bin AVB Inspector,
 * Storage Treemap/fstrim/Benchmark, Archive Inspector, WoL & Private DNS Engineering Engine.
 */
object BundleInstallerAndAuditor {

    private val DANGEROUS_PERMS = setOf(
        "android.permission.CAMERA",
        "android.permission.RECORD_AUDIO",
        "android.permission.ACCESS_FINE_LOCATION",
        "android.permission.ACCESS_BACKGROUND_LOCATION",
        "android.permission.READ_CONTACTS",
        "android.permission.READ_SMS",
        "android.permission.SEND_SMS",
        "android.permission.READ_CALL_LOG",
        "android.permission.READ_EXTERNAL_STORAGE",
        "android.permission.MANAGE_EXTERNAL_STORAGE",
        "android.permission.SYSTEM_ALERT_WINDOW",
        "android.permission.REQUEST_INSTALL_PACKAGES",
        "android.permission.QUERY_ALL_PACKAGES"
    )

    private val TRACKER_SIGNATURES = listOf(
        "firebase" to "Google Firebase Analytics",
        "crashlytics" to "Firebase Crashlytics",
        "facebook" to "Meta / Facebook SDK",
        "appsflyer" to "AppsFlyer Attribution",
        "adjust" to "Adjust Tracker",
        "mixpanel" to "Mixpanel Telemetry",
        "amplitude" to "Amplitude Analytics",
        "branch" to "Branch.io DeepLink Tracker",
        "flurry" to "Yahoo Flurry",
        "doubleclick" to "Google Ads / DoubleClick",
        "onesignal" to "OneSignal Push SDK",
        "sentry" to "Sentry Telemetry"
    )

    val privateDnsPresets: List<Pair<String, String>> = listOf(
        "Cloudflare (1.1.1.1)" to "one.one.one.one",
        "Quad9 Security" to "dns.quad9.net",
        "Mullvad AdBlock" to "adblock.dns.mullvad.net",
        "AdGuard DNS" to "dns.adguard-dns.com"
    )

    // -------------------------------------------------------------------------
    // 1. Pre-Install APK Auditor (SHA-256 cert, SDK, trackers, dangerous perms)
    // -------------------------------------------------------------------------
    suspend fun auditApkUri(context: Context, uri: Uri): ApkPreInstallAudit? = withContext(Dispatchers.IO) {
        val tempApk = File(context.cacheDir, "amt_audit_${System.currentTimeMillis()}.apk")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempApk).use { out -> input.copyTo(out) }
            } ?: return@withContext null

            val pm = context.packageManager
            val flags = PackageManager.GET_PERMISSIONS or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(tempApk.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(tempApk.absolutePath, flags)
            } ?: return@withContext null

            val appInfo = info.applicationInfo
            val perms = info.requestedPermissions?.toList().orEmpty()
            val dangerous = perms.filter { it in DANGEROUS_PERMS }.map { it.substringAfterLast('.') }

            val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
                    ?: info.signingInfo?.signingCertificateHistory?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                info.signatures?.firstOrNull()?.toByteArray()
            }
            val sha256 = certBytes?.let { bytes ->
                MessageDigest.getInstance("SHA-256").digest(bytes)
                    .joinToString(":") { "%02X".format(it) }
            } ?: "Unsigned / v2+ cert unreadable pre-install"

            val trackersFound = mutableSetOf<String>()
            runCatching {
                ZipFile(tempApk).use { zf ->
                    val entries = zf.entries()
                    while (entries.hasMoreElements()) {
                        val name = entries.nextElement().name.lowercase(Locale.US)
                        TRACKER_SIGNATURES.forEach { (sig, label) ->
                            if (name.contains(sig)) trackersFound += label
                        }
                    }
                }
            }

            ApkPreInstallAudit(
                fileName = uri.lastPathSegment?.substringAfterLast('/') ?: tempApk.name,
                packageName = info.packageName,
                versionName = info.versionName ?: "Unknown",
                minSdk = appInfo?.minSdkVersion ?: 0,
                targetSdk = appInfo?.targetSdkVersion ?: 0,
                signingSha256 = sha256,
                dangerousPermissions = dangerous,
                detectedTrackers = trackersFound.sorted(),
                totalPermissions = perms.size
            )
        } catch (e: Exception) {
            CrashLogger.logError("BundleAuditor", "Pre-install APK audit failed", e)
            null
        } finally {
            runCatching { tempApk.delete() }
        }
    }

    // -------------------------------------------------------------------------
    // 2. Multi-APK PackageInstaller Session (.apks / .xapk / .apk) & Exporter
    // -------------------------------------------------------------------------
    suspend fun installSplitBundle(context: Context, uri: Uri): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val tempArchive = File(context.cacheDir, "amt_bundle_${System.currentTimeMillis()}.zip")
        val extractDir = File(context.cacheDir, "amt_splits_${System.currentTimeMillis()}")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempArchive).use { out -> input.copyTo(out) }
            } ?: return@withContext false to "Could not read selected bundle."

            val apkFiles = mutableListOf<File>()
            val isZip = isZipMagic(tempArchive)
            if (isZip) {
                extractDir.mkdirs()
                ZipFile(tempArchive).use { zf ->
                    val entries = zf.entries()
                    while (entries.hasMoreElements()) {
                        val entry = entries.nextElement()
                        if (!entry.isDirectory && entry.name.endsWith(".apk", ignoreCase = true)) {
                            val safeName = entry.name.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_")
                            val outApk = File(extractDir, safeName)
                            zf.getInputStream(entry).use { zin ->
                                FileOutputStream(outApk).use { fout -> zin.copyTo(fout) }
                            }
                            apkFiles += outApk
                        }
                    }
                }
            }
            if (apkFiles.isEmpty()) {
                // Treat as standalone APK
                apkFiles += tempArchive
            }

            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            val sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                apkFiles.forEachIndexed { idx, apk ->
                    session.openWrite("split_$idx.apk", 0, apk.length()).use { out ->
                        FileInputStream(apk).use { fin -> fin.copyTo(out) }
                        session.fsync(out)
                    }
                }
                val callbackIntent = Intent("com.droidjunkie.multitool.INSTALL_RESULT").setPackage(context.packageName)
                val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val statusPi = PendingIntent.getBroadcast(context, sessionId, callbackIntent, piFlags)
                session.commit(statusPi.intentSender)
            }
            true to "Committed PackageInstaller session with ${apkFiles.size} APK split(s)."
        } catch (e: Exception) {
            CrashLogger.logError("BundleInstaller", "Split bundle install failed", e)
            false to (e.message ?: "Bundle install failed")
        } finally {
            runCatching { tempArchive.delete() }
            runCatching { extractDir.deleteRecursively() }
        }
    }

    suspend fun exportInstalledBundle(context: Context, packageName: String): Pair<Boolean, String> =
        withContext(Dispatchers.IO) {
            try {
                val appInfo = context.packageManager.getApplicationInfo(packageName.trim(), 0)
                val apkPaths = buildList {
                    appInfo.sourceDir?.let { add(it) }
                    appInfo.splitSourceDirs?.forEach { add(it) }
                }.map { File(it) }.filter { it.exists() && it.canRead() }

                if (apkPaths.isEmpty()) return@withContext false to "No readable APK files for $packageName"

                val outDir = File(context.filesDir, "apks").apply { mkdirs() }
                val outBundle = File(outDir, "${packageName.trim()}_bundle.apks")
                ZipOutputStream(FileOutputStream(outBundle)).use { zos ->
                    apkPaths.forEach { apk ->
                        zos.putNextEntry(ZipEntry(apk.name))
                        FileInputStream(apk).use { it.copyTo(zos) }
                        zos.closeEntry()
                    }
                }
                true to "Exported ${apkPaths.size} APK(s) -> ${outBundle.name} (${outBundle.length() / 1024} KB)"
            } catch (e: Exception) {
                CrashLogger.logError("BundleExporter", "Export bundle failed for $packageName", e)
                false to (e.message ?: "Bundle export failed")
            }
        }

    // -------------------------------------------------------------------------
    // 3. boot.img / payload.bin / AVB0 Header Inspector
    // -------------------------------------------------------------------------
    suspend fun inspectBinaryUri(context: Context, uri: Uri): BinaryHeaderInspection? = withContext(Dispatchers.IO) {
        try {
            val head = ByteArray(1024)
            val readLen = context.contentResolver.openInputStream(uri)?.use { it.read(head) } ?: return@withContext null
            val slice = head.copyOf(readLen.coerceAtLeast(0))
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "image.bin"
            parseBinaryHeader(name, slice)
        } catch (e: Exception) {
            CrashLogger.logError("BinaryInspector", "Header inspection failed", e)
            null
        }
    }

    internal fun parseBinaryHeader(fileName: String, header: ByteArray): BinaryHeaderInspection {
        val magicHex = header.take(8).joinToString(" ") { "%02X".format(it) }
        val magicAscii = header.take(8).map { b -> if (b in 32..126) b.toInt().toChar() else '.' }.joinToString("")

        // Android Boot Image ("ANDROID!")
        if (header.size >= 48 && magicAscii.startsWith("ANDROID!")) {
            val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            val kernelSize = bb.getInt(8)
            val ramdiskSize = bb.getInt(16)
            val headerVersion = bb.getInt(40)
            val osVersionRaw = if (header.size >= 48) bb.getInt(44) else 0
            return BinaryHeaderInspection(
                fileName = fileName,
                formatLabel = "Android Boot Image (boot.img / init_boot.img)",
                magicHex = magicHex,
                details = listOf(
                    "Magic" to "ANDROID!",
                    "Header Version" to "v$headerVersion",
                    "Kernel Size" to "$kernelSize bytes",
                    "Ramdisk Size" to "$ramdiskSize bytes",
                    "OS Version Field" to "0x${osVersionRaw.toString(16).uppercase(Locale.US)}"
                )
            )
        }

        // Android A/B OTA payload.bin ("CrAU")
        if (header.size >= 24 && magicAscii.startsWith("CrAU")) {
            val bb = ByteBuffer.wrap(header).order(ByteOrder.BIG_ENDIAN)
            val fileFormatVer = bb.getLong(4)
            val manifestSize = bb.getLong(12)
            val metaSigSize = bb.getInt(20)
            return BinaryHeaderInspection(
                fileName = fileName,
                formatLabel = "A/B OTA Payload (payload.bin)",
                magicHex = magicHex,
                details = listOf(
                    "Magic" to "CrAU",
                    "Format Version" to "$fileFormatVer",
                    "Manifest Size" to "$manifestSize bytes",
                    "Metadata Sig Size" to "$metaSigSize bytes"
                )
            )
        }

        // Android Verified Boot ("AVB0")
        if (header.size >= 128 && magicAscii.startsWith("AVB0")) {
            val bb = ByteBuffer.wrap(header).order(ByteOrder.BIG_ENDIAN)
            val libMajor = bb.getInt(4)
            val libMinor = bb.getInt(8)
            val flags = bb.getInt(120)
            val flagsLabel = when (flags) {
                0 -> "0 (Enforcing dm-verity & Verification)"
                1 -> "1 (HASHTREE_DISABLED / dm-verity OFF)"
                2 -> "2 (VERIFICATION_DISABLED)"
                3 -> "3 (Both dm-verity & Verification DISABLED)"
                else -> "0x${flags.toString(16)}"
            }
            return BinaryHeaderInspection(
                fileName = fileName,
                formatLabel = "AVB VBMeta Descriptor (vbmeta.img)",
                magicHex = magicHex,
                details = listOf(
                    "Magic" to "AVB0",
                    "libavb Version" to "$libMajor.$libMinor",
                    "AVB Flags" to flagsLabel
                )
            )
        }

        // Common Archives (.zip, .7z, .zst, .xz, .gz)
        val archiveLabel = when {
            header.size >= 4 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte() -> "ZIP / APK / APKS Archive"
            header.size >= 6 && header[0] == 0x37.toByte() && header[1] == 0x7A.toByte() -> "7-Zip Archive (.7z)"
            header.size >= 4 && header[0] == 0x28.toByte() && header[1] == 0xB5.toByte() && header[2] == 0x2F.toByte() -> "Zstandard Compressed (.zst)"
            header.size >= 2 && header[0] == 0x1F.toByte() && header[1] == 0x8B.toByte() -> "GZIP Archive (.gz)"
            else -> "Raw Binary / Unknown Image"
        }
        return BinaryHeaderInspection(
            fileName = fileName,
            formatLabel = archiveLabel,
            magicHex = magicHex,
            details = listOf(
                "ASCII Signature" to magicAscii,
                "Header Bytes Read" to "${header.size} bytes"
            )
        )
    }

    // -------------------------------------------------------------------------
    // 4. Storage Treemap Breakdown, Manual fstrim, 4K Benchmark & Archive Extract
    // -------------------------------------------------------------------------
    suspend fun scanStorageBreakdown(context: Context): List<StorageTreemapBucket> = withContext(Dispatchers.IO) {
        val extRoot = Environment.getExternalStorageDirectory()
        val targets = listOf(
            "App Private Vault (filesDir)" to context.filesDir,
            "App Temp Cache (cacheDir)" to context.cacheDir,
            "Downloads" to File(extRoot, "Download"),
            "Camera & DCIM" to File(extRoot, "DCIM"),
            "Orphaned Thumbnails" to File(extRoot, "DCIM/.thumbnails"),
            "Android OBB Packages" to File(extRoot, "Android/obb"),
            "Pictures & Screenshots" to File(extRoot, "Pictures")
        )
        targets.map { (label, dir) ->
            val (bytes, count) = computeDirStatsBounded(dir, maxDepth = 4)
            StorageTreemapBucket(label, dir.absolutePath, bytes, count)
        }.sortedByDescending { it.bytes }
    }

    suspend fun runManualFstrim(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!Shell.getShell().isRoot) {
                return@runCatching false to "Root required for `sm fstrim` (or run via ADB: `adb shell sm fstrim`)."
            }
            val res = Shell.cmd("sm fstrim").exec()
            if (res.isSuccess) true to "Flash TRIM completed (sm fstrim)."
            else false to "fstrim exited with code ${res.code}"
        }.onFailure {
            CrashLogger.logError("StorageEng", "fstrim failed", it)
        }.getOrDefault(false to "fstrim blocked")
    }

    suspend fun runStorageBenchmark(context: Context): StorageBenchmarkResult = withContext(Dispatchers.IO) {
        val benchFile = File(context.cacheDir, "amt_bench_${System.currentTimeMillis()}.tmp")
        try {
            val totalMb = 16
            val block = ByteArray(256 * 1024) { (it and 0xFF).toByte() }
            val t0 = System.nanoTime()
            FileOutputStream(benchFile).use { fos ->
                repeat(totalMb * 4) { fos.write(block) }
                fos.fd.sync()
            }
            val writeSec = ((System.nanoTime() - t0) / 1_000_000_000.0).coerceAtLeast(0.001)
            val writeMbS = totalMb / writeSec

            val t1 = System.nanoTime()
            val readBuf = ByteArray(256 * 1024)
            FileInputStream(benchFile).use { fis ->
                while (fis.read(readBuf) > 0) { /* consume */ }
            }
            val readSec = ((System.nanoTime() - t1) / 1_000_000_000.0).coerceAtLeast(0.001)
            val readMbS = totalMb / readSec

            // 4K Random Read IOPS estimate (256 random seeks)
            val t2 = System.nanoTime()
            val smallBuf = ByteArray(4096)
            java.io.RandomAccessFile(benchFile, "r").use { raf ->
                val maxPos = (benchFile.length() - 4096L).coerceAtLeast(1L)
                for (i in 0 until 256) {
                    val pos = ((i * 65521L) % maxPos)
                    raf.seek(pos)
                    raf.read(smallBuf)
                }
            }
            val randSec = ((System.nanoTime() - t2) / 1_000_000_000.0).coerceAtLeast(0.001)
            val iops = 256.0 / randSec

            StorageBenchmarkResult(writeMbS, readMbS, iops)
        } finally {
            runCatching { benchFile.delete() }
        }
    }

    suspend fun extractZipToVault(context: Context, uri: Uri): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val outDir = File(context.filesDir, "extracted_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            var count = 0
            context.contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val dest = File(outDir, entry.name).canonicalFile
                        if (dest.path.startsWith(outDir.canonicalPath)) {
                            if (entry.isDirectory) {
                                dest.mkdirs()
                            } else {
                                dest.parentFile?.mkdirs()
                                FileOutputStream(dest).use { fos -> zis.copyTo(fos) }
                                count++
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } ?: return@withContext false to "Unable to open archive URI"
            true to "Extracted $count file(s) into ${outDir.name}"
        } catch (e: Exception) {
            CrashLogger.logError("ArchiveExtractor", "ZIP extraction failed", e)
            false to (e.message ?: "Archive extraction failed (only standard ZIP is extracted natively)")
        }
    }

    // -------------------------------------------------------------------------
    // 5. Network Engineering: Wake-on-LAN, Local Port Probe & Private DNS
    // -------------------------------------------------------------------------
    internal fun buildWakeOnLanMagicPacket(macAddress: String): ByteArray? {
        val hex = macAddress.trim().replace(":", "").replace("-", "")
        if (hex.length != 12 || !hex.matches(Regex("^[0-9A-Fa-f]{12}$"))) return null
        val macBytes = ByteArray(6) { i ->
            hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        val packet = ByteArray(6 + 16 * 6)
        for (i in 0 until 6) packet[i] = 0xFF.toByte()
        for (rep in 0 until 16) {
            System.arraycopy(macBytes, 0, packet, 6 + rep * 6, 6)
        }
        return packet
    }

    suspend fun sendWakeOnLan(macAddress: String, broadcastIp: String = "255.255.255.255"): Pair<Boolean, String> =
        withContext(Dispatchers.IO) {
            val payload = buildWakeOnLanMagicPacket(macAddress)
                ?: return@withContext false to "Invalid MAC address (use AA:BB:CC:DD:EE:FF)"
            try {
                DatagramSocket().use { sock ->
                    sock.broadcast = true
                    val addr = InetAddress.getByName(broadcastIp.trim().ifBlank { "255.255.255.255" })
                    val dp = DatagramPacket(payload, payload.size, addr, 9)
                    sock.send(dp)
                }
                true to "Sent 102-byte WoL Magic Packet to $macAddress via $broadcastIp:9"
            } catch (se: SecurityException) {
                false to "Blocked by Zero-Network Sandbox (INTERNET permission intentionally stripped for privacy)."
            } catch (e: Exception) {
                CrashLogger.logError("NetworkEng", "WoL send failed", e)
                false to (e.message ?: "Wake-on-LAN failed")
            }
        }

    suspend fun probeLocalHostPorts(hostIp: String, ports: List<Int>): Pair<List<Int>, String> =
        withContext(Dispatchers.IO) {
            val openPorts = mutableListOf<Int>()
            try {
                for (port in ports) {
                    val sock = Socket()
                    try {
                        sock.connect(InetSocketAddress(hostIp.trim(), port), 220)
                        openPorts += port
                    } catch (_: Exception) {
                        // closed/timeout
                    } finally {
                        runCatching { sock.close() }
                    }
                }
                openPorts to "Scanned ${ports.size} ports on $hostIp (${openPorts.size} open)"
            } catch (se: SecurityException) {
                emptyList<Int>() to "Socket probe blocked by Zero-Network Sandbox (INTERNET permission stripped)."
            } catch (e: Exception) {
                emptyList<Int>() to (e.message ?: "Port scan unavailable")
            }
        }

    suspend fun setPrivateDnsHostname(hostname: String): BridgeCommandResult {
        val clean = hostname.trim()
        if (!clean.matches(Regex("^[A-Za-z0-9.-]{3,128}$"))) {
            return BridgeCommandResult(false, false, "", "Invalid DoT/DoH hostname")
        }
        return PrivilegedShellBridge.executePrivileged(
            "settings put global private_dns_mode hostname && settings put global private_dns_specifier $clean"
        )
    }

    private fun isZipMagic(file: File): Boolean = runCatching {
        FileInputStream(file).use { fis ->
            val b = ByteArray(4)
            fis.read(b) == 4 && b[0] == 0x50.toByte() && b[1] == 0x4B.toByte()
        }
    }.getOrDefault(false)

    private fun computeDirStatsBounded(dir: File, maxDepth: Int): Pair<Long, Int> {
        if (!dir.exists() || !dir.canRead()) return 0L to 0
        var totalBytes = 0L
        var fileCount = 0
        fun walk(node: File, depth: Int) {
            if (depth > maxDepth) return
            val children = runCatching { node.listFiles() }.getOrNull() ?: return
            for (c in children) {
                if (c.isFile) {
                    totalBytes += c.length()
                    fileCount++
                } else if (c.isDirectory) {
                    walk(c, depth + 1)
                }
            }
        }
        walk(dir, 0)
        return totalBytes to fileCount
    }
}
