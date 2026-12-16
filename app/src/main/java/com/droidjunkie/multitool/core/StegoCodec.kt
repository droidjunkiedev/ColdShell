package com.droidjunkie.multitool.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class StegoEncodeResult(
    val outputFile: File,
    val outputUri: Uri,
    val embeddedBytes: Int
)

object StegoCodec {
    private val STEGO_MAGIC = "DJSTEG01".toByteArray(StandardCharsets.US_ASCII)

    suspend fun embedEncryptedMessage(
        context: Context,
        carrierImageUri: Uri,
        secretMessage: String,
        passphrase: String
    ): StegoEncodeResult = withContext(Dispatchers.IO) {
        require(secretMessage.isNotBlank()) { "Secret message must not be empty" }
        require(passphrase.length >= 4) { "Passphrase must be at least 4 characters" }

        try {
            val encrypted = VaultBackupManager.encryptPayload(
                secretMessage.toByteArray(StandardCharsets.UTF_8),
                passphrase
            )
            val payload = ByteBuffer.allocate(STEGO_MAGIC.size + 4 + encrypted.size)
                .put(STEGO_MAGIC)
                .putInt(encrypted.size)
                .put(encrypted)
                .array()

            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inMutable = true
            }
            val bitmap = context.contentResolver.openInputStream(carrierImageUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, opts)
            } ?: throw IOException("Unable to decode carrier image")

            val workBitmap = if (bitmap.config != Bitmap.Config.ARGB_8888 || !bitmap.isMutable) {
                bitmap.copy(Bitmap.Config.ARGB_8888, true).also { bitmap.recycle() }
            } else {
                bitmap
            }

            try {
                val width = workBitmap.width
                val height = workBitmap.height
                val pixels = IntArray(width * height)
                workBitmap.getPixels(pixels, 0, width, 0, 0, width, height)

                embedBytesInPixels(pixels, payload)
                workBitmap.setPixels(pixels, 0, width, 0, 0, width, height)

                val outDir = ExifScrubber.cleanedDirectory(context).apply { mkdirs() }
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
                val outFile = File(outDir, "stego_$stamp.png")

                FileOutputStream(outFile).use { out ->
                    if (!workBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        throw IOException("Failed to write lossless PNG")
                    }
                }

                StegoEncodeResult(
                    outputFile = outFile,
                    outputUri = ExifScrubber.getShareUri(context, outFile),
                    embeddedBytes = encrypted.size
                )
            } finally {
                workBitmap.recycle()
            }
        } catch (e: Exception) {
            CrashLogger.logError("StegoCodec", "Failed embedding encrypted stego PNG", e)
            throw e
        }
    }

    suspend fun extractEncryptedMessage(
        context: Context,
        stegoPngUri: Uri,
        passphrase: String
    ): String = withContext(Dispatchers.IO) {
        try {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmap = context.contentResolver.openInputStream(stegoPngUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, opts)
            } ?: throw IOException("Unable to decode PNG image")

            val pixels = try {
                IntArray(bitmap.width * bitmap.height).also { arr ->
                    bitmap.getPixels(arr, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                }
            } finally {
                bitmap.recycle()
            }

            val headerSize = STEGO_MAGIC.size + 4
            val header = extractBytesFromPixels(pixels, headerSize)
            val headerBuf = ByteBuffer.wrap(header)
            val magic = ByteArray(STEGO_MAGIC.size).also { headerBuf.get(it) }
            if (!magic.contentEquals(STEGO_MAGIC)) {
                throw IOException("No ColdShell stego payload found in this PNG")
            }
            val payloadLen = headerBuf.int
            val maxBytes = (pixels.size * 3) / 8 - headerSize
            if (payloadLen <= 0 || payloadLen > maxBytes) {
                throw IOException("Corrupted stego payload header")
            }

            val fullBytes = extractBytesFromPixels(pixels, headerSize + payloadLen)
            val encrypted = fullBytes.copyOfRange(headerSize, headerSize + payloadLen)
            val decrypted = VaultBackupManager.decryptPayload(encrypted, passphrase)
            String(decrypted, StandardCharsets.UTF_8)
        } catch (e: Exception) {
            CrashLogger.logError("StegoCodec", "Failed extracting stego PNG message", e)
            throw e
        }
    }

    internal fun embedBytesInPixels(pixels: IntArray, payload: ByteArray) {
        val totalBits = payload.size * 8
        val capacityBits = pixels.size * 3
        if (totalBits > capacityBits) {
            throw IOException("Carrier image too small (need $totalBits bits, have $capacityBits bits)")
        }

        var bitIndex = 0
        for (pIndex in pixels.indices) {
            if (bitIndex >= totalBits) break
            var pixel = pixels[pIndex]
            val a = (pixel ushr 24) and 0xFF
            var r = (pixel ushr 16) and 0xFF
            var g = (pixel ushr 8) and 0xFF
            var b = pixel and 0xFF

            if (bitIndex < totalBits) {
                r = (r and 0xFE) or readBit(payload, bitIndex++)
            }
            if (bitIndex < totalBits) {
                g = (g and 0xFE) or readBit(payload, bitIndex++)
            }
            if (bitIndex < totalBits) {
                b = (b and 0xFE) or readBit(payload, bitIndex++)
            }
            pixel = (a shl 24) or (r shl 16) or (g shl 8) or b
            pixels[pIndex] = pixel
        }
    }

    internal fun extractBytesFromPixels(pixels: IntArray, byteCount: Int): ByteArray {
        val totalBits = byteCount * 8
        val capacityBits = pixels.size * 3
        if (totalBits > capacityBits) {
            throw IOException("Requested $byteCount bytes exceeds pixel capacity")
        }
        val out = ByteArray(byteCount)
        var bitIndex = 0
        for (pIndex in pixels.indices) {
            if (bitIndex >= totalBits) break
            val pixel = pixels[pIndex]
            val r = (pixel ushr 16) and 1
            val g = (pixel ushr 8) and 1
            val b = pixel and 1

            if (bitIndex < totalBits) writeBit(out, bitIndex++, r)
            if (bitIndex < totalBits) writeBit(out, bitIndex++, g)
            if (bitIndex < totalBits) writeBit(out, bitIndex++, b)
        }
        return out
    }

    private fun readBit(data: ByteArray, bitIndex: Int): Int {
        val byteIdx = bitIndex / 8
        val bitOffset = 7 - (bitIndex % 8)
        return (data[byteIdx].toInt() ushr bitOffset) and 1
    }

    private fun writeBit(out: ByteArray, bitIndex: Int, bit: Int) {
        val byteIdx = bitIndex / 8
        val bitOffset = 7 - (bitIndex % 8)
        if (bit == 1) {
            out[byteIdx] = (out[byteIdx].toInt() or (1 shl bitOffset)).toByte()
        }
    }
}
