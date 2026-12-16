package com.droidjunkie.multitool.core

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

data class NotaryProofRecord(
    val proofFile: File,
    val sha256: String,
    val algorithm: String,
    val publicKeyBase64: String,
    val signatureBase64: String,
    val timestampUtcMillis: Long
)

/**
 * Offline Ed25519/ECDSA Tamper-Evident Notary Capture engine.
 * Stamps a local media capture with SHA-256 hash, timestamp, GNSS/barometer/magnetometer vector,
 * and saves a verifiable .djproof certificate inside filesDir/notary/.
 */
object NotaryProofEngine {

    private const val PREFS_NAME = "notary_identity_prefs"
    private const val KEY_ALGO = "algo"
    private const val KEY_PUB = "pub"
    private const val KEY_PRIV = "priv"

    fun notaryDir(context: Context): File =
        File(context.filesDir, "notary").apply { if (!exists()) mkdirs() }

    fun getOrCreateDeviceNotaryKey(context: Context): GeneratedKeyPair {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val pub = prefs.getString(KEY_PUB, null)
        val priv = prefs.getString(KEY_PRIV, null)
        val algo = prefs.getString(KEY_ALGO, null)
        if (!pub.isNullOrBlank() && !priv.isNullOrBlank() && !algo.isNullOrBlank()) {
            return GeneratedKeyPair(algo, pub, priv)
        }
        val kp = TotpCryptoEngine.generateKeyPair(useEd25519 = true)
        prefs.edit()
            .putString(KEY_ALGO, kp.algorithm)
            .putString(KEY_PUB, kp.publicKeyBase64)
            .putString(KEY_PRIV, kp.privateKeyBase64)
            .apply()
        return kp
    }

    fun createProof(
        context: Context,
        targetFile: File,
        latitude: Double? = null,
        longitude: Double? = null,
        pressureHpa: Float? = null,
        magneticUt: Float? = null,
        note: String = ""
    ): NotaryProofRecord {
        val bytes = targetFile.readBytes()
        val sha256 = MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }
        val now = System.currentTimeMillis()
        val kp = getOrCreateDeviceNotaryKey(context)

        val canonicalPayload = buildCanonicalPayload(
            fileName = targetFile.name,
            sizeBytes = bytes.size.toLong(),
            sha256 = sha256,
            timestampUtcMillis = now,
            latitude = latitude,
            longitude = longitude,
            pressureHpa = pressureHpa,
            magneticUt = magneticUt,
            note = note
        )
        val signature = TotpCryptoEngine.signMessage(kp.algorithm, kp.privateKeyBase64, canonicalPayload)

        val proofJson = JSONObject().apply {
            put("format", "djproof-v1")
            put("fileName", targetFile.name)
            put("sizeBytes", bytes.size.toLong())
            put("sha256", sha256)
            put("timestampUtcMillis", now)
            put("latitude", latitude ?: JSONObject.NULL)
            put("longitude", longitude ?: JSONObject.NULL)
            put("pressureHpa", pressureHpa?.toDouble() ?: JSONObject.NULL)
            put("magneticUt", magneticUt?.toDouble() ?: JSONObject.NULL)
            put("note", note)
            put("canonicalPayload", canonicalPayload)
            put("algorithm", kp.algorithm)
            put("publicKeyBase64", kp.publicKeyBase64)
            put("signatureBase64", signature)
        }

        val outFile = File(notaryDir(context), "${targetFile.nameWithoutExtension}_$now.djproof")
        outFile.writeText(proofJson.toString(2))
        return NotaryProofRecord(
            proofFile = outFile,
            sha256 = sha256,
            algorithm = kp.algorithm,
            publicKeyBase64 = kp.publicKeyBase64,
            signatureBase64 = signature,
            timestampUtcMillis = now
        )
    }

    fun verifyProofText(proofJsonText: String): Boolean = runCatching {
        val obj = JSONObject(proofJsonText)
        val algo = obj.getString("algorithm")
        val pub = obj.getString("publicKeyBase64")
        val sig = obj.getString("signatureBase64")
        val payload = obj.getString("canonicalPayload")
        TotpCryptoEngine.verifySignature(algo, pub, payload, sig)
    }.getOrDefault(false)

    fun listProofs(context: Context): List<File> =
        notaryDir(context).listFiles()
            ?.filter { it.isFile && it.name.endsWith(".djproof") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()

    private fun buildCanonicalPayload(
        fileName: String,
        sizeBytes: Long,
        sha256: String,
        timestampUtcMillis: Long,
        latitude: Double?,
        longitude: Double?,
        pressureHpa: Float?,
        magneticUt: Float?,
        note: String
    ): String = listOf(
        "file=$fileName",
        "size=$sizeBytes",
        "sha256=$sha256",
        "ts=$timestampUtcMillis",
        "lat=${latitude ?: "none"}",
        "lon=${longitude ?: "none"}",
        "hpa=${pressureHpa ?: "none"}",
        "magUt=${magneticUt ?: "none"}",
        "note=$note"
    ).joinToString("|")
}
