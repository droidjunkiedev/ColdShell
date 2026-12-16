package com.droidjunkie.multitool.core

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class SanitizeOptions(
    val customTrackingParams: Set<String> = emptySet(),
    val rewriteTwitterDomain: Boolean = false,
    val rewriteRedditDomain: Boolean = false,
    val rewriteYoutubeShort: Boolean = false
)

data class SanitizeResult(
    val originalUrl: String,
    val cleanedUrl: String,
    val removedParams: List<String>,
    val unwrappedRedirect: Boolean = false,
    val domainRewritten: Boolean = false
) {
    val wasModified: Boolean
        get() = originalUrl != cleanedUrl
}

data class ScannedBarcodeResult(
    val rawValue: String,
    val formatLabel: String,
    val valueTypeLabel: String,
    val sanitizedLink: SanitizeResult?
)

object LinkSanitizer {
    private val urlRegex = Regex(
        pattern = """https?://[^\s<>"]+""",
        option = RegexOption.IGNORE_CASE
    )

    private val trackingPrefixes = listOf(
        "utm_",
        "pf_rd_",
        "pd_rd_",
        "hsa_",
        "mtm_",
        "pk_",
        "icid",
        "__hs"
    )

    private val defaultTrackingParams = setOf(
        "fbclid", "gclid", "gbraid", "wbraid", "dclid", "msclkid", "twclid", "yclid",
        "mc_cid", "mc_eid", "igshid", "igsh", "si", "feature", "pp", "ref", "ref_src",
        "ref_url", "spm", "scm", "mkt_tok", "vero_id", "vero_conv", "_hsenc", "_hsmi",
        "hsctatracking", "oly_enc_id", "oly_anon_id", "rb_clickid", "s_cid", "wickedid",
        "tt_medium", "tt_content", "zanpid", "ved", "ei", "oq", "gs_lcrp", "sourceid",
        "aqs", "rlz", "tag", "linkcode", "camp", "creative", "ascsubtag", "psc", "dib",
        "dib_tag", "qid", "sr", "sp_csd", "crid", "sprefix", "th", "share_id", "s", "t",
        "context", "rdt", "share_source"
    )

    private val amazonRefSegmentRegex = Regex("""/ref=[^/?#]*""", RegexOption.IGNORE_CASE)

    fun extractUrl(input: String): String {
        val trimmed = input.trim()
        val match = urlRegex.find(trimmed)
        if (match != null) {
            return match.value.trimEnd('.', ',', ';', ')', ']', '!')
        }
        return trimmed
    }

    fun looksLikeUrl(value: String): Boolean {
        val trimmed = value.trim()
        return trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
    }

    fun sanitize(rawInput: String, options: SanitizeOptions = SanitizeOptions()): SanitizeResult {
        val extracted = extractUrl(rawInput)
        if (extracted.isBlank()) {
            return SanitizeResult(
                originalUrl = extracted,
                cleanedUrl = "",
                removedParams = emptyList()
            )
        }

        val normalizedInput = if (
            !extracted.startsWith("http://", ignoreCase = true) &&
            !extracted.startsWith("https://", ignoreCase = true) &&
            extracted.contains('.') &&
            !extracted.contains(' ')
        ) {
            "https://$extracted"
        } else {
            extracted
        }

        val parsed = runCatching { URI(normalizedInput) }.getOrNull()
            ?: return SanitizeResult(
                originalUrl = extracted,
                cleanedUrl = extracted,
                removedParams = emptyList()
            )

        val (unwrappedUri, unwrapped) = unwrapRedirectIfApplicable(parsed)
        val (workingUri, domainRewritten) = applyDomainRewrites(unwrappedUri, options)
        val removed = mutableListOf<String>()
        val customLower = options.customTrackingParams.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()

        val cleanedPath = cleanPath(workingUri, removed)
        val rawQuery = workingUri.rawQuery
        val keptQueryParts = mutableListOf<String>()

        if (!rawQuery.isNullOrEmpty()) {
            val hostLower = workingUri.host?.lowercase().orEmpty()
            for (segment in rawQuery.split('&')) {
                if (segment.isBlank()) continue
                val eqIndex = segment.indexOf('=')
                val rawKey = if (eqIndex >= 0) segment.substring(0, eqIndex) else segment
                val decodedKey = decodeComponent(rawKey)
                if (isTrackingParameter(decodedKey, hostLower, customLower)) {
                    removed += decodedKey
                } else {
                    keptQueryParts += segment
                }
            }
        }

        val cleanedQuery = keptQueryParts.takeIf { it.isNotEmpty() }?.joinToString("&")
        val cleanedFragment = workingUri.rawFragment?.takeUnless { frag ->
            frag.startsWith("utm_", ignoreCase = true) ||
                frag.contains("fbclid=", ignoreCase = true)
        }

        val rebuilt = buildUriString(
            scheme = workingUri.scheme,
            rawAuthority = workingUri.rawAuthority,
            rawPath = cleanedPath,
            rawQuery = cleanedQuery,
            rawFragment = cleanedFragment
        )

        return SanitizeResult(
            originalUrl = extracted,
            cleanedUrl = rebuilt,
            removedParams = removed.distinct(),
            unwrappedRedirect = unwrapped,
            domainRewritten = domainRewritten
        )
    }

    suspend fun scanBarcodesFromUri(
        context: Context,
        imageUri: Uri,
        options: SanitizeOptions = SanitizeOptions()
    ): List<ScannedBarcodeResult> = withContext(Dispatchers.IO) {
        val image = InputImage.fromFilePath(context, imageUri)
        val scanner = BarcodeScanning.getClient()
        try {
            val barcodes = suspendCancellableCoroutine { cont ->
                scanner.process(image)
                    .addOnSuccessListener { list ->
                        if (cont.isActive) cont.resume(list)
                    }
                    .addOnFailureListener { ex ->
                        if (cont.isActive) cont.resumeWithException(ex)
                    }
            }
            barcodes.mapNotNull { barcode ->
                val raw = barcode.rawValue ?: return@mapNotNull null
                val sanitized = if (looksLikeUrl(raw)) sanitize(raw, options) else null
                ScannedBarcodeResult(
                    rawValue = raw,
                    formatLabel = formatBarcodeType(barcode.format),
                    valueTypeLabel = formatValueType(barcode.valueType),
                    sanitizedLink = sanitized
                )
            }
        } finally {
            scanner.close()
        }
    }

    private fun applyDomainRewrites(uri: URI, options: SanitizeOptions): Pair<URI, Boolean> {
        val host = uri.host?.lowercase() ?: return uri to false

        if (options.rewriteTwitterDomain && (host == "twitter.com" || host == "www.twitter.com" || host == "x.com" || host == "www.x.com" || host == "mobile.twitter.com")) {
            val rewritten = buildUriString(
                scheme = uri.scheme ?: "https",
                rawAuthority = "xcancel.com",
                rawPath = uri.rawPath,
                rawQuery = uri.rawQuery,
                rawFragment = uri.rawFragment
            )
            return (runCatching { URI(rewritten) }.getOrNull() ?: uri) to true
        }

        if (options.rewriteRedditDomain && (host == "www.reddit.com" || host == "reddit.com" || host == "m.reddit.com")) {
            val rewritten = buildUriString(
                scheme = uri.scheme ?: "https",
                rawAuthority = "old.reddit.com",
                rawPath = uri.rawPath,
                rawQuery = uri.rawQuery,
                rawFragment = uri.rawFragment
            )
            return (runCatching { URI(rewritten) }.getOrNull() ?: uri) to true
        }

        if (options.rewriteYoutubeShort && host == "youtu.be") {
            val videoId = uri.rawPath.orEmpty().trimStart('/').substringBefore('/')
            if (videoId.isNotBlank()) {
                val extraQuery = uri.rawQuery?.let { "&$it" }.orEmpty()
                val rewritten = buildUriString(
                    scheme = "https",
                    rawAuthority = "www.youtube.com",
                    rawPath = "/watch",
                    rawQuery = "v=$videoId$extraQuery",
                    rawFragment = uri.rawFragment
                )
                return (runCatching { URI(rewritten) }.getOrNull() ?: uri) to true
            }
        }

        return uri to false
    }

    private fun unwrapRedirectIfApplicable(uri: URI): Pair<URI, Boolean> {
        val host = uri.host?.lowercase().orEmpty()
        val path = uri.path.orEmpty()
        val query = uri.rawQuery ?: return uri to false

        val redirectParamKey = when {
            (host == "l.facebook.com" || host == "lm.facebook.com" || host == "l.instagram.com") &&
                (path.startsWith("/l.php") || path == "/") -> "u"

            (host == "www.google.com" || host == "google.com") && path == "/url" -> {
                val keys = parseRawQueryMap(query)
                when {
                    keys.containsKey("q") -> "q"
                    keys.containsKey("url") -> "url"
                    else -> null
                }
            }

            (host == "www.youtube.com" || host == "youtube.com") && path == "/redirect" -> "q"
            else -> null
        } ?: return uri to false

        val targetEncoded = parseRawQueryMap(query)[redirectParamKey] ?: return uri to false
        val targetDecoded = decodeComponent(targetEncoded)
        val targetUri = runCatching { URI(targetDecoded) }.getOrNull() ?: return uri to false
        if (targetUri.scheme.equals("http", ignoreCase = true) ||
            targetUri.scheme.equals("https", ignoreCase = true)
        ) {
            return targetUri to true
        }
        return uri to false
    }

    private fun cleanPath(uri: URI, removed: MutableList<String>): String {
        val rawPath = uri.rawPath.orEmpty()
        val host = uri.host?.lowercase().orEmpty()
        if (host.contains("amazon.") && amazonRefSegmentRegex.containsMatchIn(rawPath)) {
            removed += "path:ref"
            return amazonRefSegmentRegex.replace(rawPath, "")
        }
        return rawPath
    }

    private fun isTrackingParameter(
        key: String,
        hostLower: String,
        customLower: Set<String>
    ): Boolean {
        val lower = key.lowercase()
        if (lower in customLower) return true
        if (lower == "t" && (hostLower.contains("youtube.") || hostLower == "youtu.be")) {
            return false
        }
        if ((lower == "s" || lower == "t") &&
            !hostLower.contains("x.com") &&
            !hostLower.contains("twitter.com") &&
            !hostLower.contains("xcancel.com")
        ) {
            return false
        }
        if (trackingPrefixes.any { lower.startsWith(it) }) return true
        return lower in defaultTrackingParams
    }

    private fun parseRawQueryMap(rawQuery: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        for (part in rawQuery.split('&')) {
            val idx = part.indexOf('=')
            if (idx > 0) {
                val key = decodeComponent(part.substring(0, idx)).lowercase()
                map[key] = part.substring(idx + 1)
            }
        }
        return map
    }

    private fun decodeComponent(value: String): String {
        return runCatching {
            URLDecoder.decode(value, StandardCharsets.UTF_8.name())
        }.getOrDefault(value)
    }

    private fun buildUriString(
        scheme: String?,
        rawAuthority: String?,
        rawPath: String?,
        rawQuery: String?,
        rawFragment: String?
    ): String {
        return buildString {
            if (!scheme.isNullOrEmpty()) {
                append(scheme)
                append("://")
            }
            if (!rawAuthority.isNullOrEmpty()) append(rawAuthority)
            if (!rawPath.isNullOrEmpty()) append(rawPath)
            if (!rawQuery.isNullOrEmpty()) {
                append('?')
                append(rawQuery)
            }
            if (!rawFragment.isNullOrEmpty()) {
                append('#')
                append(rawFragment)
            }
        }
    }

    private fun formatBarcodeType(format: Int): String = when (format) {
        com.google.mlkit.vision.barcode.common.Barcode.FORMAT_QR_CODE -> "QR Code"
        com.google.mlkit.vision.barcode.common.Barcode.FORMAT_AZTEC -> "Aztec"
        com.google.mlkit.vision.barcode.common.Barcode.FORMAT_DATA_MATRIX -> "Data Matrix"
        com.google.mlkit.vision.barcode.common.Barcode.FORMAT_PDF417 -> "PDF417"
        com.google.mlkit.vision.barcode.common.Barcode.FORMAT_EAN_13 -> "EAN-13"
        com.google.mlkit.vision.barcode.common.Barcode.FORMAT_UPC_A -> "UPC-A"
        com.google.mlkit.vision.barcode.common.Barcode.FORMAT_CODE_128 -> "Code 128"
        else -> "Barcode"
    }

    private fun formatValueType(type: Int): String = when (type) {
        com.google.mlkit.vision.barcode.common.Barcode.TYPE_URL -> "URL"
        com.google.mlkit.vision.barcode.common.Barcode.TYPE_WIFI -> "Wi-Fi"
        com.google.mlkit.vision.barcode.common.Barcode.TYPE_EMAIL -> "Email"
        com.google.mlkit.vision.barcode.common.Barcode.TYPE_PHONE -> "Phone"
        com.google.mlkit.vision.barcode.common.Barcode.TYPE_SMS -> "SMS"
        com.google.mlkit.vision.barcode.common.Barcode.TYPE_GEO -> "Geo"
        com.google.mlkit.vision.barcode.common.Barcode.TYPE_CONTACT_INFO -> "Contact"
        else -> "Text"
    }
}
