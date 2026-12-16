package com.droidjunkie.multitool.core

import java.net.URI
import java.net.URLDecoder
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

data class ParsedOtpAuth(
    val issuer: String,
    val accountName: String,
    val secretBase32: String,
    val digits: Int,
    val periodSeconds: Int,
    val algorithm: String
)

data class GeneratedKeyPair(
    val algorithm: String,
    val publicKeyBase64: String,
    val privateKeyBase64: String
)

object TotpCryptoEngine {
    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun generateTotpCode(
        secretBase32: String,
        epochSeconds: Long = System.currentTimeMillis() / 1000L,
        periodSeconds: Int = 30,
        digits: Int = 6,
        algorithm: String = "SHA1"
    ): String {
        val keyBytes = decodeBase32(secretBase32)
        require(keyBytes.isNotEmpty()) { "Invalid Base32 secret" }
        val safePeriod = periodSeconds.coerceAtLeast(1)
        val safeDigits = digits.coerceIn(6, 8)
        val counter = epochSeconds / safePeriod
        val counterBytes = ByteBuffer.allocate(8).putLong(counter).array()

        val hmacAlgo = when (algorithm.uppercase()) {
            "SHA256" -> "HmacSHA256"
            "SHA512" -> "HmacSHA512"
            else -> "HmacSHA1"
        }
        val mac = Mac.getInstance(hmacAlgo)
        mac.init(SecretKeySpec(keyBytes, hmacAlgo))
        val hash = mac.doFinal(counterBytes)

        val offset = hash[hash.lastIndex].toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)
        val modulo = 10.0.pow(safeDigits).toInt()
        val otp = binary % modulo
        return otp.toString().padStart(safeDigits, '0')
    }

    fun secondsRemaining(epochSeconds: Long = System.currentTimeMillis() / 1000L, periodSeconds: Int = 30): Int {
        val p = periodSeconds.coerceAtLeast(1)
        return (p - (epochSeconds % p)).toInt()
    }

    fun parseOtpAuthUri(raw: String): ParsedOtpAuth {
        val uri = URI(raw.trim())
        require(uri.scheme.equals("otpauth", true) && uri.host.equals("totp", true)) {
            "Expected an otpauth://totp/... URI"
        }
        val labelRaw = URLDecoder.decode(uri.rawPath.orEmpty().removePrefix("/"), StandardCharsets.UTF_8.name())
        val labelParts = labelRaw.split(":", limit = 2)
        val labelIssuer = if (labelParts.size == 2) labelParts[0].trim() else ""
        val accountName = if (labelParts.size == 2) labelParts[1].trim() else labelRaw.trim()

        val params = mutableMapOf<String, String>()
        uri.rawQuery.orEmpty().split("&").forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val k = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8.name()).lowercase()
                val v = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8.name())
                params[k] = v
            }
        }

        val secret = params["secret"]?.trim()?.uppercase()?.replace(" ", "")
            ?: throw IllegalArgumentException("Missing secret parameter")
        val issuer = params["issuer"]?.trim()?.takeIf { it.isNotEmpty() } ?: labelIssuer.ifBlank { "Account" }
        val digits = params["digits"]?.toIntOrNull()?.coerceIn(6, 8) ?: 6
        val period = params["period"]?.toIntOrNull()?.coerceIn(10, 120) ?: 30
        val algo = params["algorithm"]?.uppercase() ?: "SHA1"

        return ParsedOtpAuth(
            issuer = issuer,
            accountName = accountName.ifBlank { issuer },
            secretBase32 = secret,
            digits = digits,
            periodSeconds = period,
            algorithm = algo
        )
    }

    fun decodeBase32(input: String): ByteArray {
        val clean = input.uppercase().replace("=", "").replace(" ", "").replace("-", "")
        if (clean.isEmpty()) return ByteArray(0)
        val out = ByteArray((clean.length * 5) / 8)
        var buffer = 0
        var bitsLeft = 0
        var outIndex = 0
        for (ch in clean) {
            val valIdx = BASE32_ALPHABET.indexOf(ch)
            if (valIdx < 0) throw IllegalArgumentException("Invalid Base32 character: $ch")
            buffer = (buffer shl 5) or valIdx
            bitsLeft += 5
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                if (outIndex < out.size) {
                    out[outIndex++] = ((buffer shr bitsLeft) and 0xFF).toByte()
                }
            }
        }
        return out.copyOf(outIndex)
    }

    fun generateKeyPair(useEd25519: Boolean): GeneratedKeyPair {
        val (algo, keyPair) = if (useEd25519) {
            runCatching {
                val gen = KeyPairGenerator.getInstance("Ed25519")
                "Ed25519" to gen.generateKeyPair()
            }.getOrElse {
                val gen = KeyPairGenerator.getInstance("EC").apply { initialize(256) }
                "EC-P256" to gen.generateKeyPair()
            }
        } else {
            val gen = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }
            "RSA-2048" to gen.generateKeyPair()
        }
        return GeneratedKeyPair(
            algorithm = algo,
            publicKeyBase64 = Base64.getEncoder().encodeToString(keyPair.public.encoded),
            privateKeyBase64 = Base64.getEncoder().encodeToString(keyPair.private.encoded)
        )
    }

    fun signMessage(algorithm: String, privateKeyBase64: String, message: String): String {
        val keyBytes = Base64.getDecoder().decode(privateKeyBase64.trim())
        val (keyAlgo, sigAlgo) = resolveSignAlgos(algorithm)
        val privKey = KeyFactory.getInstance(keyAlgo).generatePrivate(PKCS8EncodedKeySpec(keyBytes))
        val sig = Signature.getInstance(sigAlgo)
        sig.initSign(privKey)
        sig.update(message.toByteArray(StandardCharsets.UTF_8))
        return Base64.getEncoder().encodeToString(sig.sign())
    }

    fun verifySignature(
        algorithm: String,
        publicKeyBase64: String,
        message: String,
        signatureBase64: String
    ): Boolean {
        return runCatching {
            val keyBytes = Base64.getDecoder().decode(publicKeyBase64.trim())
            val sigBytes = Base64.getDecoder().decode(signatureBase64.trim())
            val (keyAlgo, sigAlgo) = resolveSignAlgos(algorithm)
            val pubKey = KeyFactory.getInstance(keyAlgo).generatePublic(X509EncodedKeySpec(keyBytes))
            val sig = Signature.getInstance(sigAlgo)
            sig.initVerify(pubKey)
            sig.update(message.toByteArray(StandardCharsets.UTF_8))
            sig.verify(sigBytes)
        }.getOrDefault(false)
    }

    private fun resolveSignAlgos(algorithm: String): Pair<String, String> = when {
        algorithm.startsWith("Ed25519", true) -> "Ed25519" to "Ed25519"
        algorithm.startsWith("EC", true) -> "EC" to "SHA256withECDSA"
        else -> "RSA" to "SHA256withRSA"
    }
}
