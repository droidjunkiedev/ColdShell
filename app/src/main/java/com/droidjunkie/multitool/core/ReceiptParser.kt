package com.droidjunkie.multitool.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class ReceiptLineItem(
    val description: String,
    val amount: Double
)

data class ParsedReceipt(
    val merchant: String,
    val date: String,
    val currency: String,
    val subtotal: Double?,
    val tax: Double?,
    val total: Double,
    val lineItems: List<ReceiptLineItem>,
    val rawText: String
)

object ReceiptParser {
    private val priceRegex = Regex("""(?<!\d)(-?[$€£¥]?\s*\d{1,3}(?:,\d{3})*\.\d{2})\b""")
    private val dateRegexes = listOf(
        Regex("""\b\d{4}[-/]\d{1,2}[-/]\d{1,2}\b"""),
        Regex("""\b\d{1,2}[-/]\d{1,2}[-/]\d{2,4}\b"""),
        Regex(
            """\b(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*\.?\s+\d{1,2},?\s+\d{2,4}\b""",
            RegexOption.IGNORE_CASE
        ),
        Regex(
            """\b\d{1,2}\s+(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*\.?\s+\d{2,4}\b""",
            RegexOption.IGNORE_CASE
        )
    )

    private val totalKeywords = listOf(
        "grand total", "total due", "amount due", "balance due", "order total", "total"
    )
    private val subtotalKeywords = listOf("subtotal", "sub total", "sub-total")
    private val taxKeywords = listOf("sales tax", "tax", "vat", "gst", "hst")
    private val summaryExclusionKeywords = listOf(
        "total", "subtotal", "sub total", "sub-total", "tax", "vat", "gst",
        "change", "cash", "visa", "mastercard", "amex", "debit", "credit",
        "tender", "paid", "balance", "tip", "gratuity", "rounding"
    )
    private val nonMerchantWords = setOf(
        "receipt", "welcome", "thank you", "customer copy", "merchant copy", "invoice", "sales receipt"
    )

    fun receiptsDirectory(context: Context): File = File(context.filesDir, "receipts")

    suspend fun saveReceiptPhotoToVault(context: Context, sourceUri: Uri): File =
        withContext(Dispatchers.IO) {
            val dir = receiptsDirectory(context).apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
            val outFile = File(dir, "receipt_$stamp.jpg")

            val bitmap = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input)
            } ?: throw IOException("Unable to decode receipt image")

            try {
                FileOutputStream(outFile).use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)) {
                        throw IOException("Failed to save receipt photo")
                    }
                }
            } catch (e: Exception) {
                CrashLogger.logError("ReceiptParser", "Failed saving receipt photo to private vault", e)
                outFile.delete()
                throw e
            } finally {
                bitmap.recycle()
            }
            outFile
        }

    fun deleteReceiptPhoto(photoPath: String) {
        if (photoPath.isNotBlank()) {
            runCatching { File(photoPath).delete() }
        }
    }

    suspend fun recognizeAndParse(context: Context, imageUri: Uri): ParsedReceipt {
        return try {
            val rawText = recognizeText(context, imageUri)
            parseText(rawText)
        } catch (e: Exception) {
            CrashLogger.logError("ReceiptParser", "Offline ML Kit OCR receipt recognition failed", e)
            throw e
        }
    }

    private suspend fun recognizeText(context: Context, imageUri: Uri): String =
        withContext(Dispatchers.IO) {
            val image = InputImage.fromFilePath(context, imageUri)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            try {
                suspendCancellableCoroutine { continuation ->
                    recognizer.process(image)
                        .addOnSuccessListener { visionText ->
                            if (continuation.isActive) continuation.resume(visionText.text)
                        }
                        .addOnFailureListener { exception ->
                            if (continuation.isActive) continuation.resumeWithException(exception)
                        }
                }
            } finally {
                recognizer.close()
            }
        }

    fun parseText(rawText: String): ParsedReceipt {
        val lines = rawText
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()

        val currency = detectCurrency(rawText)
        val merchant = extractMerchant(lines)
        val date = extractDate(rawText)

        var subtotal: Double? = null
        var tax: Double? = null
        var explicitTotal: Double? = null
        val allAmounts = mutableListOf<Double>()
        val lineItems = mutableListOf<ReceiptLineItem>()

        for (line in lines) {
            val lower = line.lowercase()
            val matches = priceRegex.findAll(line).toList()
            if (matches.isEmpty()) continue

            val lastMatch = matches.last()
            val amount = parseAmount(lastMatch.value) ?: continue
            if (amount > 0.0) allAmounts += amount

            when {
                subtotalKeywords.any { lower.contains(it) } -> subtotal = amount

                taxKeywords.any { kw ->
                    Regex("""\b${Regex.escape(kw)}\b""").containsMatchIn(lower)
                } && !lower.contains("total") -> {
                    tax = (tax ?: 0.0) + amount
                }

                totalKeywords.any { lower.contains(it) } &&
                    subtotalKeywords.none { lower.contains(it) } -> {
                    explicitTotal = amount
                }

                summaryExclusionKeywords.none { kw ->
                    Regex("""\b${Regex.escape(kw)}\b""").containsMatchIn(lower)
                } -> {
                    val description = line.substring(0, lastMatch.range.first)
                        .trim()
                        .trimEnd('.', '-', ':', '$', '€', '£', '¥')
                        .trim()
                    if (description.length >= 2 && description.any { it.isLetter() }) {
                        lineItems += ReceiptLineItem(description = description, amount = amount)
                    }
                }
            }
        }

        val resolvedTotal = when {
            explicitTotal != null -> explicitTotal
            subtotal != null && tax != null -> subtotal + tax
            else -> allAmounts.maxOrNull() ?: 0.0
        }

        return ParsedReceipt(
            merchant = merchant,
            date = date,
            currency = currency,
            subtotal = subtotal,
            tax = tax,
            total = resolvedTotal,
            lineItems = lineItems,
            rawText = rawText
        )
    }

    private fun detectCurrency(text: String): String = when {
        text.contains('€') || text.contains("EUR", ignoreCase = true) -> "€"
        text.contains('£') || text.contains("GBP", ignoreCase = true) -> "£"
        text.contains('¥') || text.contains("JPY", ignoreCase = true) -> "¥"
        else -> "$"
    }

    private fun extractMerchant(lines: List<String>): String {
        for (line in lines.take(6)) {
            val lower = line.lowercase()
            val hasLetters = line.any { it.isLetter() }
            val isMostlyNumber = line.count { it.isDigit() } > line.count { it.isLetter() }
            val isUrlOrEmail = lower.contains("www.") || lower.contains("http") || lower.contains("@")
            val isGeneric = nonMerchantWords.any { lower == it }
            val hasPrice = priceRegex.containsMatchIn(line)

            if (hasLetters && !isMostlyNumber && !isUrlOrEmail && !isGeneric && !hasPrice) {
                return line.take(60)
            }
        }
        return "Unknown Merchant"
    }

    private fun extractDate(text: String): String {
        for (regex in dateRegexes) {
            val match = regex.find(text)
            if (match != null) return match.value
        }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    private fun parseAmount(raw: String): Double? {
        val cleaned = raw
            .replace("$", "")
            .replace("€", "")
            .replace("£", "")
            .replace("¥", "")
            .replace(",", "")
            .replace(" ", "")
        return cleaned.toDoubleOrNull()
    }
}
