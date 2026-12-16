package com.droidjunkie.multitool.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.droidjunkie.multitool.BuildConfig
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import javax.security.auth.x500.X500Principal

data class SigningStatus(
    val versionLabel: String,
    val channel: String,
    val sha256Formatted: String,
    val isReleaseSigned: Boolean
)

object SigningIntegrity {

    private val DEBUG_DN = X500Principal("CN=Android Debug,O=Android,C=US")

    fun inspect(context: Context): SigningStatus {
        val pm = context.packageManager
        val pkgName = context.packageName

        val certBytes = runCatching {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                    val pkgInfo = pm.getPackageInfo(
                        pkgName,
                        PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                    )
                    val signingInfo = pkgInfo.signingInfo
                    signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
                        ?: signingInfo?.signingCertificateHistory?.firstOrNull()?.toByteArray()
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> {
                    @Suppress("DEPRECATION")
                    val pkgInfo = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
                    val signingInfo = pkgInfo.signingInfo
                    signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
                        ?: signingInfo?.signingCertificateHistory?.firstOrNull()?.toByteArray()
                }
                else -> {
                    @Suppress("DEPRECATION")
                    val pkgInfo = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
                    @Suppress("DEPRECATION")
                    pkgInfo.signatures?.firstOrNull()?.toByteArray()
                }
            }
        }.getOrNull()

        val sha256 = certBytes?.let { bytes ->
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            digest.joinToString(":") { "%02X".format(it) }
        } ?: "UNAVAILABLE"

        val isDebugCert = try {
            val certFactory = CertificateFactory.getInstance("X.509")
            val cert = certFactory.generateCertificate(certBytes?.inputStream()) as X509Certificate
            cert.subjectX500Principal == DEBUG_DN
        } catch (_: Exception) {
            BuildConfig.DEBUG
        }

        return SigningStatus(
            versionLabel = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            channel = BuildConfig.DISTRIBUTION_CHANNEL,
            sha256Formatted = sha256,
            isReleaseSigned = !isDebugCert && !BuildConfig.DEBUG
        )
    }
}
