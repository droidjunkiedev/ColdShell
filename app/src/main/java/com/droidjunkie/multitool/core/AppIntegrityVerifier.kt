package com.droidjunkie.multitool.core

import android.content.Context
import com.droidjunkie.multitool.BuildConfig
import com.droidjunkie.multitool.security.SigningIntegrity

data class AppIntegrityReport(
    val packageName: String,
    val versionName: String,
    val versionCode: Int,
    val signingSha256: String,
    val buildTypeLabel: String,
    val isReleaseSigned: Boolean,
    val distributionChannel: String,
    val verified: Boolean
)

/**
 * Runtime signing-certificate SHA-256 self-integrity verifier backed by SigningIntegrity.
 */
object AppIntegrityVerifier {
    fun verifySelf(context: Context): AppIntegrityReport {
        val status = SigningIntegrity.inspect(context)
        return AppIntegrityReport(
            packageName = context.packageName,
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            signingSha256 = status.sha256Formatted,
            buildTypeLabel = if (status.isReleaseSigned) "Release Signed" else "Debug Signed",
            isReleaseSigned = status.isReleaseSigned,
            distributionChannel = status.channel,
            verified = status.sha256Formatted != "UNAVAILABLE" && status.sha256Formatted.length >= 64
        )
    }
}
