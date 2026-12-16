package com.droidjunkie.multitool.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class WifiSecurity(val qrToken: String, val displayLabel: String) {
    WPA("WPA", "WPA/WPA2/WPA3"),
    WEP("WEP", "WEP"),
    OPEN("nopass", "Open (None)")
}

object QrGenerator {
    fun generateQrBitmap(
        content: String,
        sizePx: Int = 768,
        foregroundColor: Int = Color.BLACK,
        backgroundColor: Int = Color.WHITE
    ): Bitmap {
        require(content.isNotBlank()) { "QR content must not be blank" }
        require(sizePx > 0) { "QR size must be positive" }

        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 1
        )
        val bitMatrix = QRCodeWriter().encode(
            content,
            BarcodeFormat.QR_CODE,
            sizePx,
            sizePx,
            hints
        )

        val width = bitMatrix.width
        val height = bitMatrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (bitMatrix[x, y]) foregroundColor else backgroundColor
            }
        }

        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }

    fun buildWifiPayload(
        ssid: String,
        password: String,
        security: WifiSecurity = WifiSecurity.WPA,
        hidden: Boolean = false
    ): String {
        val escapedSsid = escapeWifiField(ssid.trim())
        val escapedPassword = escapeWifiField(password)
        val hiddenFlag = if (hidden) "true" else "false"
        return buildString {
            append("WIFI:T:")
            append(security.qrToken)
            append(";S:")
            append(escapedSsid)
            if (security != WifiSecurity.OPEN && escapedPassword.isNotEmpty()) {
                append(";P:")
                append(escapedPassword)
            }
            append(";H:")
            append(hiddenFlag)
            append(";;")
        }
    }

    fun buildPhonePayload(phoneNumber: String): String {
        val cleaned = phoneNumber.trim()
        return if (cleaned.startsWith("tel:", ignoreCase = true)) cleaned else "tel:$cleaned"
    }

    suspend fun saveQrToShareUri(context: Context, bitmap: Bitmap): Uri =
        withContext(Dispatchers.IO) {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
            val sharedDir = File(context.filesDir, "shared").apply { mkdirs() }
            val outFile = File(sharedDir, "qr_$stamp.png")

            FileOutputStream(outFile).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw IOException("Failed to save QR bitmap")
                }
            }

            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
        }

    private fun escapeWifiField(value: String): String {
        return value
            .replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace(":", "\\:")
            .replace("\"", "\\\"")
    }
}
