package com.droidjunkie.multitool.core

import android.content.Context
import android.net.Uri
import com.droidjunkie.multitool.data.ClipboardSnapEntity
import com.droidjunkie.multitool.data.IntervalTimerEntity
import com.droidjunkie.multitool.data.LedgerEntryEntity
import com.droidjunkie.multitool.data.MultiToolDatabase
import com.droidjunkie.multitool.data.NotificationLogEntity
import com.droidjunkie.multitool.data.QrHistoryEntity
import com.droidjunkie.multitool.data.ReceiptEntity
import com.droidjunkie.multitool.data.RootSnippetEntity
import com.droidjunkie.multitool.data.SanitizedLinkEntity
import com.droidjunkie.multitool.data.TotpAccountEntity
import com.droidjunkie.multitool.data.WaypointEntity
import com.droidjunkie.multitool.data.WifiCredentialEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

enum class VaultRestoreMode(val label: String) {
    MERGE("Merge with existing"),
    OVERWRITE("Overwrite selected modules")
}

data class VaultSelection(
    val receipts: Boolean = true,
    val links: Boolean = true,
    val qrHistory: Boolean = true,
    val notifications: Boolean = true,
    val clipboard: Boolean = true,
    val wifiCredentials: Boolean = true,
    val intervals: Boolean = true,
    val ledger: Boolean = true,
    val waypoints: Boolean = true,
    val voiceMemos: Boolean = true,
    val totpAccounts: Boolean = true,
    val rootSnippets: Boolean = true
)

data class VaultSummary(
    val exportedAt: Long,
    val receiptsCount: Int,
    val linksCount: Int,
    val qrCount: Int,
    val notificationsCount: Int,
    val clipboardCount: Int,
    val wifiCount: Int,
    val intervalsCount: Int,
    val ledgerCount: Int,
    val waypointsCount: Int = 0,
    val voiceMemosCount: Int = 0,
    val totpCount: Int = 0,
    val rootSnippetsCount: Int = 0
)

object VaultBackupManager {
    private val MAGIC = "DJVAULT1".toByteArray(StandardCharsets.US_ASCII)
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val GCM_TAG_BITS = 128
    private const val PBKDF2_ITERATIONS = 120_000
    private const val KEY_BITS = 256

    suspend fun exportEncryptedVault(
        context: Context,
        destinationUri: Uri,
        password: String,
        selection: VaultSelection
    ): VaultSummary = withContext(Dispatchers.IO) {
        require(password.length >= 6) { "Passphrase must be at least 6 characters" }
        val db = MultiToolDatabase.getInstance(context)
        val root = JSONObject()
        val now = System.currentTimeMillis()
        root.put("version", 1)
        root.put("exportedAt", now)

        val receipts = if (selection.receipts) db.receiptDao().getAllOnce() else emptyList()
        val links = if (selection.links) db.sanitizedLinkDao().getAllOnce() else emptyList()
        val qr = if (selection.qrHistory) db.qrHistoryDao().getAllOnce() else emptyList()
        val notifs = if (selection.notifications) db.notificationLogDao().getAllOnce() else emptyList()
        val clips = if (selection.clipboard) db.clipboardSnapDao().getAllOnce() else emptyList()
        val wifi = if (selection.wifiCredentials) db.wifiCredentialDao().getAllOnce() else emptyList()
        val intervals = if (selection.intervals) db.intervalTimerDao().getAllOnce() else emptyList()
        val ledger = if (selection.ledger) db.ledgerEntryDao().getAllOnce() else emptyList()
        val waypoints = if (selection.waypoints) db.waypointDao().getAllOnce() else emptyList()
        val voiceFiles = if (selection.voiceMemos) VoiceVaultManager.listVoiceMemos(context) else emptyList()
        val totpAccounts = if (selection.totpAccounts) db.totpAccountDao().getAllOnce() else emptyList()
        val rootSnippets = if (selection.rootSnippets) db.rootSnippetDao().getAllOnce() else emptyList()

        root.put("receipts", JSONArray().apply {
            receipts.forEach { r ->
                put(JSONObject().apply {
                    put("merchant", r.merchant)
                    put("date", r.date)
                    put("totalAmount", r.totalAmount)
                    put("currency", r.currency)
                    put("returnWindowDays", r.returnWindowDays)
                    put("notes", r.notes)
                    put("itemCount", r.itemCount)
                    put("rawText", r.rawText)
                    put("timestamp", r.timestamp)
                })
            }
        })
        root.put("links", JSONArray().apply {
            links.forEach { l ->
                put(JSONObject().apply {
                    put("originalUrl", l.originalUrl)
                    put("cleanedUrl", l.cleanedUrl)
                    put("removedParamsCount", l.removedParamsCount)
                    put("removedParamsSummary", l.removedParamsSummary)
                    put("timestamp", l.timestamp)
                })
            }
        })
        root.put("qrHistory", JSONArray().apply {
            qr.forEach { q ->
                put(JSONObject().apply {
                    put("content", q.content)
                    put("label", q.label)
                    put("timestamp", q.timestamp)
                })
            }
        })
        root.put("notifications", JSONArray().apply {
            notifs.forEach { n ->
                put(JSONObject().apply {
                    put("packageName", n.packageName)
                    put("appName", n.appName)
                    put("title", n.title)
                    put("text", n.text)
                    put("extractedTokens", n.extractedTokens)
                    put("dismissed", n.dismissed)
                    put("timestamp", n.timestamp)
                    put("notificationKey", n.notificationKey)
                })
            }
        })
        root.put("clipboard", JSONArray().apply {
            clips.forEach { c ->
                put(JSONObject().apply {
                    put("content", c.content)
                    put("source", c.source)
                    put("timestamp", c.timestamp)
                })
            }
        })
        root.put("wifiCredentials", JSONArray().apply {
            wifi.forEach { w ->
                put(JSONObject().apply {
                    put("ssid", w.ssid)
                    put("password", w.password)
                    put("security", w.security)
                    put("hidden", w.hidden)
                    put("notes", w.notes)
                    put("timestamp", w.timestamp)
                })
            }
        })
        root.put("intervals", JSONArray().apply {
            intervals.forEach { t ->
                put(JSONObject().apply {
                    put("title", t.title)
                    put("intervalDays", t.intervalDays)
                    put("lastResetMillis", t.lastResetMillis)
                    put("notes", t.notes)
                    put("createdAt", t.createdAt)
                })
            }
        })
        root.put("ledger", JSONArray().apply {
            ledger.forEach { e ->
                put(JSONObject().apply {
                    put("title", e.title)
                    put("amount", e.amount)
                    put("category", e.category)
                    put("notes", e.notes)
                    put("timestamp", e.timestamp)
                })
            }
        })
        root.put("waypoints", JSONArray().apply {
            waypoints.forEach { wp ->
                put(JSONObject().apply {
                    put("name", wp.name)
                    put("latitude", wp.latitude)
                    put("longitude", wp.longitude)
                    put("altitudeMeters", wp.altitudeMeters)
                    put("notes", wp.notes)
                    put("timestamp", wp.timestamp)
                })
            }
        })
        root.put("voiceMemos", JSONArray().apply {
            voiceFiles.forEach { f ->
                runCatching {
                    val encoded = Base64.getEncoder().encodeToString(f.readBytes())
                    put(JSONObject().apply {
                        put("fileName", f.name)
                        put("dataBase64", encoded)
                    })
                }
            }
        })
        root.put("totpAccounts", JSONArray().apply {
            totpAccounts.forEach { t ->
                put(JSONObject().apply {
                    put("issuer", t.issuer)
                    put("accountName", t.accountName)
                    put("secretBase32", t.secretBase32)
                    put("digits", t.digits)
                    put("periodSeconds", t.periodSeconds)
                    put("algorithm", t.algorithm)
                    put("timestamp", t.timestamp)
                })
            }
        })
        root.put("rootSnippets", JSONArray().apply {
            rootSnippets.forEach { s ->
                put(JSONObject().apply {
                    put("title", s.title)
                    put("command", s.command)
                    put("notes", s.notes)
                    put("timestamp", s.timestamp)
                })
            }
        })

        try {
            val encryptedBytes = encryptPayload(root.toString().toByteArray(StandardCharsets.UTF_8), password)
            context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                out.write(encryptedBytes)
            } ?: throw IOException("Unable to write .djvault output stream")
        } catch (e: Exception) {
            CrashLogger.logError("VaultBackupManager", "Failed exporting encrypted .djvault archive", e)
            throw e
        }

        VaultSummary(
            exportedAt = now,
            receiptsCount = receipts.size,
            linksCount = links.size,
            qrCount = qr.size,
            notificationsCount = notifs.size,
            clipboardCount = clips.size,
            wifiCount = wifi.size,
            intervalsCount = intervals.size,
            ledgerCount = ledger.size,
            waypointsCount = waypoints.size,
            voiceMemosCount = voiceFiles.size,
            totpCount = totpAccounts.size,
            rootSnippetsCount = rootSnippets.size
        )
    }

    suspend fun restoreEncryptedVault(
        context: Context,
        sourceUri: Uri,
        password: String,
        selection: VaultSelection,
        mode: VaultRestoreMode
    ): VaultSummary = withContext(Dispatchers.IO) {
        val root = try {
            val rawBytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                ?: throw IOException("Unable to read .djvault file")
            val decrypted = decryptPayload(rawBytes, password)
            JSONObject(String(decrypted, StandardCharsets.UTF_8))
        } catch (e: Exception) {
            CrashLogger.logError("VaultBackupManager", "Failed restoring encrypted .djvault archive", e)
            throw e
        }
        val db = MultiToolDatabase.getInstance(context)

        var receiptsCount = 0
        var linksCount = 0
        var qrCount = 0
        var notifsCount = 0
        var clipCount = 0
        var wifiCount = 0
        var intervalsCount = 0
        var ledgerCount = 0

        if (selection.receipts && root.has("receipts")) {
            if (mode == VaultRestoreMode.OVERWRITE) db.receiptDao().clearAll()
            val arr = root.getJSONArray("receipts")
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ReceiptEntity(
                    merchant = o.optString("merchant", "Unknown"),
                    date = o.optString("date", ""),
                    totalAmount = o.optDouble("totalAmount", 0.0),
                    currency = o.optString("currency", "$"),
                    returnWindowDays = o.optInt("returnWindowDays", 30),
                    notes = o.optString("notes", ""),
                    itemCount = o.optInt("itemCount", 0),
                    rawText = o.optString("rawText", ""),
                    timestamp = o.optLong("timestamp", System.currentTimeMillis())
                )
            }
            db.receiptDao().insertAll(list)
            receiptsCount = list.size
        }

        if (selection.links && root.has("links")) {
            if (mode == VaultRestoreMode.OVERWRITE) db.sanitizedLinkDao().clearAll()
            val arr = root.getJSONArray("links")
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                SanitizedLinkEntity(
                    originalUrl = o.optString("originalUrl", ""),
                    cleanedUrl = o.optString("cleanedUrl", ""),
                    removedParamsCount = o.optInt("removedParamsCount", 0),
                    removedParamsSummary = o.optString("removedParamsSummary", ""),
                    timestamp = o.optLong("timestamp", System.currentTimeMillis())
                )
            }
            db.sanitizedLinkDao().insertAll(list)
            linksCount = list.size
        }

        if (selection.qrHistory && root.has("qrHistory")) {
            if (mode == VaultRestoreMode.OVERWRITE) db.qrHistoryDao().clearAll()
            val arr = root.getJSONArray("qrHistory")
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                QrHistoryEntity(
                    content = o.optString("content", ""),
                    label = o.optString("label", ""),
                    timestamp = o.optLong("timestamp", System.currentTimeMillis())
                )
            }
            db.qrHistoryDao().insertAll(list)
            qrCount = list.size
        }

        if (selection.notifications && root.has("notifications")) {
            if (mode == VaultRestoreMode.OVERWRITE) db.notificationLogDao().clearAll()
            val arr = root.getJSONArray("notifications")
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                NotificationLogEntity(
                    packageName = o.optString("packageName", ""),
                    appName = o.optString("appName", ""),
                    title = o.optString("title", ""),
                    text = o.optString("text", ""),
                    extractedTokens = o.optString("extractedTokens", ""),
                    dismissed = o.optBoolean("dismissed", false),
                    timestamp = o.optLong("timestamp", System.currentTimeMillis()),
                    notificationKey = o.optString("notificationKey", "")
                )
            }
            db.notificationLogDao().insertAll(list)
            notifsCount = list.size
        }

        if (selection.clipboard && root.has("clipboard")) {
            if (mode == VaultRestoreMode.OVERWRITE) db.clipboardSnapDao().clearAll()
            val arr = root.getJSONArray("clipboard")
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ClipboardSnapEntity(
                    content = o.optString("content", ""),
                    source = o.optString("source", "Vault"),
                    timestamp = o.optLong("timestamp", System.currentTimeMillis())
                )
            }
            db.clipboardSnapDao().insertAll(list)
            clipCount = list.size
        }

        if (selection.wifiCredentials && root.has("wifiCredentials")) {
            if (mode == VaultRestoreMode.OVERWRITE) db.wifiCredentialDao().clearAll()
            val arr = root.getJSONArray("wifiCredentials")
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                WifiCredentialEntity(
                    ssid = o.optString("ssid", ""),
                    password = o.optString("password", ""),
                    security = o.optString("security", "WPA"),
                    hidden = o.optBoolean("hidden", false),
                    notes = o.optString("notes", ""),
                    timestamp = o.optLong("timestamp", System.currentTimeMillis())
                )
            }
            db.wifiCredentialDao().insertAll(list)
            wifiCount = list.size
        }

        if (selection.intervals && root.has("intervals")) {
            if (mode == VaultRestoreMode.OVERWRITE) db.intervalTimerDao().clearAll()
            val arr = root.getJSONArray("intervals")
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                IntervalTimerEntity(
                    title = o.optString("title", ""),
                    intervalDays = o.optInt("intervalDays", 30),
                    lastResetMillis = o.optLong("lastResetMillis", System.currentTimeMillis()),
                    notes = o.optString("notes", ""),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
            db.intervalTimerDao().insertAll(list)
            intervalsCount = list.size
        }

        if (selection.ledger && root.has("ledger")) {
            if (mode == VaultRestoreMode.OVERWRITE) db.ledgerEntryDao().clearAll()
            val arr = root.getJSONArray("ledger")
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                LedgerEntryEntity(
                    title = o.optString("title", ""),
                    amount = o.optDouble("amount", 0.0),
                    category = o.optString("category", "General"),
                    notes = o.optString("notes", ""),
                    timestamp = o.optLong("timestamp", System.currentTimeMillis())
                )
            }
            db.ledgerEntryDao().insertAll(list)
            ledgerCount = list.size
        }

        var waypointsCount = 0
        if (selection.waypoints && root.has("waypoints")) {
            if (mode == VaultRestoreMode.OVERWRITE) db.waypointDao().clearAll()
            val arr = root.getJSONArray("waypoints")
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                WaypointEntity(
                    name = o.optString("name", "Waypoint"),
                    latitude = o.optDouble("latitude", 0.0),
                    longitude = o.optDouble("longitude", 0.0),
                    altitudeMeters = o.optDouble("altitudeMeters", 0.0),
                    notes = o.optString("notes", ""),
                    timestamp = o.optLong("timestamp", System.currentTimeMillis())
                )
            }
            db.waypointDao().insertAll(list)
            waypointsCount = list.size
        }

        var voiceMemosCount = 0
        if (selection.voiceMemos && root.has("voiceMemos")) {
            val audioDir = VoiceVaultManager.audioDirectory(context).apply { mkdirs() }
            if (mode == VaultRestoreMode.OVERWRITE) {
                audioDir.listFiles()?.forEach { it.delete() }
            }
            val arr = root.getJSONArray("voiceMemos")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val safeName = o.optString("fileName", "memo_$i.m4a")
                    .replace("/", "_")
                    .replace("..", "_")
                val b64 = o.optString("dataBase64", "")
                if (b64.isNotBlank()) {
                    runCatching {
                        val bytes = Base64.getDecoder().decode(b64)
                        File(audioDir, safeName).writeBytes(bytes)
                        voiceMemosCount++
                    }
                }
            }
        }

        var totpCount = 0
        if (selection.totpAccounts && root.has("totpAccounts")) {
            if (mode == VaultRestoreMode.OVERWRITE) db.totpAccountDao().clearAll()
            val arr = root.getJSONArray("totpAccounts")
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                TotpAccountEntity(
                    issuer = o.optString("issuer", "Account"),
                    accountName = o.optString("accountName", ""),
                    secretBase32 = o.optString("secretBase32", ""),
                    digits = o.optInt("digits", 6),
                    periodSeconds = o.optInt("periodSeconds", 30),
                    algorithm = o.optString("algorithm", "SHA1"),
                    timestamp = o.optLong("timestamp", System.currentTimeMillis())
                )
            }
            db.totpAccountDao().insertAll(list)
            totpCount = list.size
        }

        var rootSnippetsCount = 0
        if (selection.rootSnippets && root.has("rootSnippets")) {
            if (mode == VaultRestoreMode.OVERWRITE) db.rootSnippetDao().clearAll()
            val arr = root.getJSONArray("rootSnippets")
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                RootSnippetEntity(
                    title = o.optString("title", "Snippet"),
                    command = o.optString("command", ""),
                    notes = o.optString("notes", ""),
                    timestamp = o.optLong("timestamp", System.currentTimeMillis())
                )
            }
            db.rootSnippetDao().insertAll(list)
            rootSnippetsCount = list.size
        }

        VaultSummary(
            exportedAt = root.optLong("exportedAt", System.currentTimeMillis()),
            receiptsCount = receiptsCount,
            linksCount = linksCount,
            qrCount = qrCount,
            notificationsCount = notifsCount,
            clipboardCount = clipCount,
            wifiCount = wifiCount,
            intervalsCount = intervalsCount,
            ledgerCount = ledgerCount,
            waypointsCount = waypointsCount,
            voiceMemosCount = voiceMemosCount,
            totpCount = totpCount,
            rootSnippetsCount = rootSnippetsCount
        )
    }

    fun encryptPayload(plainBytes: ByteArray, password: String): ByteArray {
        val rng = SecureRandom()
        val salt = ByteArray(SALT_LEN).also { rng.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { rng.nextBytes(it) }
        val key = deriveKey(password, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(MAGIC)
        val ciphertext = cipher.doFinal(plainBytes)

        return ByteArrayOutputStream().apply {
            write(MAGIC)
            write(salt)
            write(iv)
            write(ciphertext)
        }.toByteArray()
    }

    fun decryptPayload(vaultBytes: ByteArray, password: String): ByteArray {
        val minHeader = MAGIC.size + SALT_LEN + IV_LEN + 16
        if (vaultBytes.size < minHeader) {
            throw IOException("Invalid .djvault file (truncated)")
        }
        val buf = ByteBuffer.wrap(vaultBytes)
        val header = ByteArray(MAGIC.size)
        buf.get(header)
        if (!header.contentEquals(MAGIC)) {
            throw IOException("Not a valid ColdShell .djvault archive")
        }
        val salt = ByteArray(SALT_LEN).also { buf.get(it) }
        val iv = ByteArray(IV_LEN).also { buf.get(it) }
        val ciphertext = ByteArray(buf.remaining()).also { buf.get(it) }

        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(MAGIC)
        return runCatching { cipher.doFinal(ciphertext) }
            .getOrElse { throw IOException("Decryption failed: wrong passphrase or corrupted archive") }
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(keyBytes, "AES")
    }
}
