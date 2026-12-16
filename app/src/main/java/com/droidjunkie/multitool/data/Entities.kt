package com.droidjunkie.multitool.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "notification_logs",
    indices = [Index(value = ["timestamp"]), Index(value = ["packageName"])]
)
data class NotificationLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val extractedTokens: String = "",
    val dismissed: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
    val notificationKey: String = ""
)

@Entity(
    tableName = "clipboard_snaps",
    indices = [Index(value = ["timestamp"])]
)
data class ClipboardSnapEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val content: String,
    val source: String = "Manual",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "sanitized_links",
    indices = [Index(value = ["timestamp"])]
)
data class SanitizedLinkEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val originalUrl: String,
    val cleanedUrl: String,
    val removedParamsCount: Int,
    val removedParamsSummary: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "receipts",
    indices = [Index(value = ["timestamp"])]
)
data class ReceiptEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val merchant: String,
    val date: String,
    val totalAmount: Double,
    val currency: String = "$",
    val returnWindowDays: Int = 30,
    val notes: String = "",
    val photoPath: String = "",
    val itemCount: Int = 0,
    val rawText: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "qr_history",
    indices = [Index(value = ["timestamp"])]
)
data class QrHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val content: String,
    val label: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "wifi_credentials",
    indices = [Index(value = ["timestamp"])]
)
data class WifiCredentialEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val ssid: String,
    val password: String,
    val security: String = "WPA",
    val hidden: Boolean = false,
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "interval_timers",
    indices = [Index(value = ["lastResetMillis"])]
)
data class IntervalTimerEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val intervalDays: Int,
    val lastResetMillis: Long = System.currentTimeMillis(),
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "ledger_entries",
    indices = [Index(value = ["timestamp"])]
)
data class LedgerEntryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val amount: Double,
    val category: String = "General",
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "waypoints",
    indices = [Index(value = ["timestamp"])]
)
data class WaypointEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double = 0.0,
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "totp_accounts",
    indices = [Index(value = ["timestamp"])]
)
data class TotpAccountEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val issuer: String,
    val accountName: String,
    val secretBase32: String,
    val digits: Int = 6,
    val periodSeconds: Int = 30,
    val algorithm: String = "SHA1",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "root_snippets",
    indices = [Index(value = ["timestamp"])]
)
data class RootSnippetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val command: String,
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

// v0.5-beta additions

@Entity(
    tableName = "password_vault",
    indices = [Index(value = ["timestamp"])]
)
data class PasswordVaultEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val label: String,
    val username: String = "",
    val secretValue: String,
    val kind: String = "PASSWORD", // PASSWORD or SEED_PHRASE
    val category: String = "Credentials",
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "text_macros",
    indices = [Index(value = ["shortcutKey"])]
)
data class TextMacroEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val shortcutKey: String, // e.g. ;vin, ;date, ;sig
    val expansion: String,
    val description: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "reference_docs",
    indices = [Index(value = ["timestamp"])]
)
data class ReferenceDocEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val sourcePath: String = "",
    val content: String,
    val category: String = "Manual",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "charge_curve_points",
    indices = [Index(value = ["timestamp"])]
)
data class ChargeCurvePointEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val levelPct: Int,
    val watts: Float,
    val tempC: Float,
    val voltageMv: Int,
    val currentMa: Float,
    val chargeCounterUah: Long = 0L,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "local_scripts",
    indices = [Index(value = ["timestamp"])]
)
data class LocalScriptEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val command: String,
    val mode: String = "STANDARD", // STANDARD, WIRELESS_ADB, ROOT
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "mesh_messages",
    indices = [Index(value = ["timestamp"])]
)
data class MeshMessageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val senderAlias: String,
    val body: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val outgoing: Boolean = true,
    val encryptedEnvelope: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
