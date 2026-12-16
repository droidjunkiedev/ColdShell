package com.droidjunkie.multitool.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        NotificationLogEntity::class,
        ClipboardSnapEntity::class,
        SanitizedLinkEntity::class,
        ReceiptEntity::class,
        QrHistoryEntity::class,
        WifiCredentialEntity::class,
        IntervalTimerEntity::class,
        LedgerEntryEntity::class,
        WaypointEntity::class,
        TotpAccountEntity::class,
        RootSnippetEntity::class,
        PasswordVaultEntity::class,
        TextMacroEntity::class,
        ReferenceDocEntity::class,
        ChargeCurvePointEntity::class,
        LocalScriptEntity::class,
        MeshMessageEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class MultiToolDatabase : RoomDatabase() {
    abstract fun notificationLogDao(): NotificationLogDao
    abstract fun clipboardSnapDao(): ClipboardSnapDao
    abstract fun sanitizedLinkDao(): SanitizedLinkDao
    abstract fun receiptDao(): ReceiptDao
    abstract fun qrHistoryDao(): QrHistoryDao
    abstract fun wifiCredentialDao(): WifiCredentialDao
    abstract fun intervalTimerDao(): IntervalTimerDao
    abstract fun ledgerEntryDao(): LedgerEntryDao
    abstract fun waypointDao(): WaypointDao
    abstract fun totpAccountDao(): TotpAccountDao
    abstract fun rootSnippetDao(): RootSnippetDao
    abstract fun passwordVaultDao(): PasswordVaultDao
    abstract fun textMacroDao(): TextMacroDao
    abstract fun referenceDocDao(): ReferenceDocDao
    abstract fun chargeCurveDao(): ChargeCurveDao
    abstract fun localScriptDao(): LocalScriptDao
    abstract fun meshMessageDao(): MeshMessageDao

    companion object {
        const val DATABASE_NAME = "multitool_db"

        @Volatile
        private var instance: MultiToolDatabase? = null

        fun getInstance(context: Context): MultiToolDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MultiToolDatabase::class.java,
                    DATABASE_NAME
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
