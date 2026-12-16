package com.droidjunkie.multitool.core

import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

data class JwtDecodeResult(
    val headerJson: String,
    val payloadJson: String,
    val signaturePresent: Boolean
)

data class DiffLine(
    val prefix: String,
    val content: String
)

object TextLabTools {
    fun base64Encode(input: String): String =
        Base64.getEncoder().encodeToString(input.toByteArray(StandardCharsets.UTF_8))

    fun base64Decode(input: String): String {
        val normalized = input.trim().replace("\n", "").replace("\r", "")
        val bytes = runCatching { Base64.getDecoder().decode(normalized) }
            .getOrElse { Base64.getUrlDecoder().decode(normalized) }
        return String(bytes, StandardCharsets.UTF_8)
    }

    fun urlEncode(input: String): String =
        URLEncoder.encode(input, StandardCharsets.UTF_8.name())

    fun urlDecode(input: String): String =
        URLDecoder.decode(input, StandardCharsets.UTF_8.name())

    fun decodeJwt(token: String): JwtDecodeResult {
        val parts = token.trim().split(".")
        require(parts.size >= 2) { "JWT must have at least header.payload segments" }
        val headerRaw = decodeBase64UrlSegment(parts[0])
        val payloadRaw = decodeBase64UrlSegment(parts[1])
        return JwtDecodeResult(
            headerJson = prettyPrintJson(headerRaw),
            payloadJson = prettyPrintJson(payloadRaw),
            signaturePresent = parts.size >= 3 && parts[2].isNotBlank()
        )
    }

    fun prettyPrintJson(raw: String): String {
        val trimmed = raw.trim()
        return when {
            trimmed.startsWith("{") -> JSONObject(trimmed).toString(2)
            trimmed.startsWith("[") -> JSONArray(trimmed).toString(2)
            else -> throw IllegalArgumentException("Input is not a valid JSON object or array")
        }
    }

    fun epochToFormatted(rawEpoch: String): Pair<String, String> {
        val parsed = rawEpoch.trim().toLongOrNull()
            ?: throw IllegalArgumentException("Enter a numeric Unix timestamp (seconds or milliseconds)")
        val millis = if (kotlin.math.abs(parsed) < 10_000_000_000L) parsed * 1000L else parsed
        val date = Date(millis)
        val utcFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val localFmt = SimpleDateFormat("EEE, MMM d yyyy HH:mm:ss z", Locale.getDefault())
        return utcFmt.format(date) to localFmt.format(date)
    }

    fun diffLines(left: String, right: String): List<DiffLine> {
        val a = left.lines()
        val b = right.lines()
        val out = mutableListOf<DiffLine>()
        val maxLen = maxOf(a.size, b.size)
        for (i in 0 until maxLen) {
            val l = a.getOrNull(i)
            val r = b.getOrNull(i)
            when {
                l == r && l != null -> out += DiffLine(" ", l)
                l != null && r == null -> out += DiffLine("-", l)
                l == null && r != null -> out += DiffLine("+", r)
                else -> {
                    out += DiffLine("-", l.orEmpty())
                    out += DiffLine("+", r.orEmpty())
                }
            }
        }
        return out
    }

    fun generateUuidV4(): String = UUID.randomUUID().toString()

    private fun decodeBase64UrlSegment(segment: String): String {
        val pad = when (segment.length % 4) {
            2 -> "=="
            3 -> "="
            else -> ""
        }
        val decoded = Base64.getUrlDecoder().decode(segment + pad)
        return String(decoded, StandardCharsets.UTF_8)
    }
}
