package com.droidjunkie.multitool.core

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest

data class InstalledAppSummary(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val isSystemApp: Boolean,
    val sourceApkPath: String,
    val apkSizeBytes: Long
)

data class InstalledAppDetails(
    val summary: InstalledAppSummary,
    val requestedPermissions: List<String>,
    val signingSha256: String
)

object ApkInspector {
    fun apksDirectory(context: Context): File = File(context.filesDir, "apks")

    suspend fun loadInstalledApps(
        context: Context,
        includeSystem: Boolean
    ): List<InstalledAppSummary> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val packages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledPackages(0)
        }

        packages.mapNotNull { pkg ->
            val appInfo = pkg.applicationInfo ?: return@mapNotNull null
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (!includeSystem && isSystem) return@mapNotNull null

            val label = runCatching { pm.getApplicationLabel(appInfo).toString() }
                .getOrDefault(pkg.packageName)
            val sourceDir = appInfo.sourceDir.orEmpty()
            val apkSize = if (sourceDir.isNotBlank()) {
                runCatching { File(sourceDir).length() }.getOrDefault(0L)
            } else {
                0L
            }
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkg.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pkg.versionCode.toLong()
            }

            InstalledAppSummary(
                appName = label,
                packageName = pkg.packageName,
                versionName = pkg.versionName ?: "unknown",
                versionCode = versionCode,
                minSdk = appInfo.minSdkVersion,
                targetSdk = appInfo.targetSdkVersion,
                isSystemApp = isSystem,
                sourceApkPath = sourceDir,
                apkSizeBytes = apkSize
            )
        }.sortedBy { it.appName.lowercase() }
    }

    suspend fun inspectAppDetails(
        context: Context,
        summary: InstalledAppSummary
    ): InstalledAppDetails = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNATURES
        }

        val pkgInfo: PackageInfo? = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(summary.packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(summary.packageName, flags)
            }
        }.getOrNull()

        val permissions = pkgInfo?.requestedPermissions?.toList().orEmpty().sorted()
        val sha256 = extractSigningSha256(pkgInfo)

        InstalledAppDetails(
            summary = summary,
            requestedPermissions = permissions,
            signingSha256 = sha256
        )
    }

    suspend fun extractBaseApk(context: Context, summary: InstalledAppSummary): File =
        withContext(Dispatchers.IO) {
            val source = File(summary.sourceApkPath)
            if (!source.exists() || !source.canRead()) {
                throw IOException("Cannot read base APK at ${summary.sourceApkPath}")
            }
            val outDir = apksDirectory(context).apply { mkdirs() }
            val safeVer = summary.versionName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val dest = File(outDir, "${summary.packageName}_v$safeVer.apk")
            FileInputStream(source).use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            }
            dest
        }

    fun listExtractedApks(context: Context): List<File> {
        val dir = apksDirectory(context)
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return dir.listFiles { f -> f.isFile && f.extension.equals("apk", true) }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()
    }

    fun deleteExtractedApk(file: File): Boolean = runCatching { file.exists() && file.delete() }.getOrDefault(false)

    fun getShareUri(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun extractSigningSha256(pkgInfo: PackageInfo?): String {
        if (pkgInfo == null) return "Unavailable"
        val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = pkgInfo.signingInfo
            val signatures = if (signingInfo?.hasMultipleSigners() == true) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo?.signingCertificateHistory
            }
            signatures?.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.signatures?.firstOrNull()?.toByteArray()
        }

        if (certBytes == null) return "Unavailable"
        val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        return digest.joinToString(":") { "%02X".format(it) }
    }
}
