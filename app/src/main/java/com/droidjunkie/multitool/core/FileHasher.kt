package com.droidjunkie.multitool.core

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.security.MessageDigest

data class FileHashReport(
    val displayName: String,
    val sizeBytes: Long,
    val md5: String,
    val sha1: String,
    val sha256: String,
    val sha512: String
) {
    fun matchingAlgorithm(expectedHash: String): String? {
        val target = expectedHash.trim().replace(":", "").replace(" ", "").lowercase()
        if (target.isEmpty()) return null
        return when (target) {
            md5 -> "MD5"
            sha1 -> "SHA-1"
            sha256 -> "SHA-256"
            sha512 -> "SHA-512"
            else -> null
        }
    }
}

object FileHasher {
    suspend fun computeHashes(context: Context, uri: Uri): FileHashReport =
        withContext(Dispatchers.IO) {
            val md5 = MessageDigest.getInstance("MD5")
            val sha1 = MessageDigest.getInstance("SHA-1")
            val sha256 = MessageDigest.getInstance("SHA-256")
            val sha512 = MessageDigest.getInstance("SHA-512")

            var totalBytes = 0L
            val buffer = ByteArray(64 * 1024)
            context.contentResolver.openInputStream(uri)?.use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    md5.update(buffer, 0, read)
                    sha1.update(buffer, 0, read)
                    sha256.update(buffer, 0, read)
                    sha512.update(buffer, 0, read)
                    totalBytes += read
                }
            } ?: throw IOException("Unable to open selected file")

            FileHashReport(
                displayName = resolveDisplayName(context, uri),
                sizeBytes = totalBytes,
                md5 = md5.digest().toHex(),
                sha1 = sha1.digest().toHex(),
                sha256 = sha256.digest().toHex(),
                sha512 = sha512.digest().toHex()
            )
        }

    fun computeHashesForBytes(name: String, bytes: ByteArray): FileHashReport {
        return FileHashReport(
            displayName = name,
            sizeBytes = bytes.size.toLong(),
            md5 = MessageDigest.getInstance("MD5").digest(bytes).toHex(),
            sha1 = MessageDigest.getInstance("SHA-1").digest(bytes).toHex(),
            sha256 = MessageDigest.getInstance("SHA-256").digest(bytes).toHex(),
            sha512 = MessageDigest.getInstance("SHA-512").digest(bytes).toHex()
        )
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        return uri.lastPathSegment ?: "selected_file"
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
