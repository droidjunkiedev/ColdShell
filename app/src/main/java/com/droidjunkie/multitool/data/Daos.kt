package com.droidjunkie.multitool.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationLogDao {
    @Query("SELECT * FROM notification_logs ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<NotificationLogEntity>>

    @Query("SELECT * FROM notification_logs ORDER BY timestamp DESC")
    suspend fun getAllOnce(): List<NotificationLogEntity>

    @Query(
        """
        SELECT * FROM notification_logs
        WHERE appName LIKE '%' || :query || '%'
           OR title LIKE '%' || :query || '%'
           OR text LIKE '%' || :query || '%'
           OR extractedTokens LIKE '%' || :query || '%'
           OR packageName LIKE '%' || :query || '%'
        ORDER BY timestamp DESC
        """
    )
    fun search(query: String): Flow<List<NotificationLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: NotificationLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<NotificationLogEntity>)

    @Query("UPDATE notification_logs SET dismissed = 1 WHERE notificationKey = :key")
    suspend fun markDismissedByKey(key: String)

    @Query("DELETE FROM notification_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM notification_logs WHERE timestamp < :cutoffMillis")
    suspend fun deleteOlderThan(cutoffMillis: Long): Int

    @Query("DELETE FROM notification_logs")
    suspend fun clearAll()

    @Query(
        """
        DELETE FROM notification_logs
        WHERE id NOT IN (
            SELECT id FROM notification_logs
            ORDER BY timestamp DESC
            LIMIT :maxCount
        )
        """
    )
    suspend fun trimToLimit(maxCount: Int = 500)
}

@Dao
interface ClipboardSnapDao {
    @Query("SELECT * FROM clipboard_snaps ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<ClipboardSnapEntity>>

    @Query("SELECT * FROM clipboard_snaps ORDER BY timestamp DESC")
    suspend fun getAllOnce(): List<ClipboardSnapEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: ClipboardSnapEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<ClipboardSnapEntity>)

    @Query("DELETE FROM clipboard_snaps WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM clipboard_snaps WHERE timestamp < :cutoffMillis")
    suspend fun deleteOlderThan(cutoffMillis: Long): Int

    @Query("DELETE FROM clipboard_snaps")
    suspend fun clearAll()
}

@Dao
interface SanitizedLinkDao {
    @Query("SELECT * FROM sanitized_links ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<SanitizedLinkEntity>>

    @Query("SELECT * FROM sanitized_links ORDER BY timestamp DESC")
    suspend fun getAllOnce(): List<SanitizedLinkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: SanitizedLinkEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<SanitizedLinkEntity>)

    @Query("DELETE FROM sanitized_links WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM sanitized_links WHERE timestamp < :cutoffMillis")
    suspend fun deleteOlderThan(cutoffMillis: Long): Int

    @Query("DELETE FROM sanitized_links")
    suspend fun clearAll()
}

@Dao
interface ReceiptDao {
    @Query("SELECT * FROM receipts ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<ReceiptEntity>>

    @Query("SELECT * FROM receipts ORDER BY timestamp DESC")
    suspend fun getAllOnce(): List<ReceiptEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: ReceiptEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<ReceiptEntity>)

    @Update
    suspend fun update(entry: ReceiptEntity)

    @Query("DELETE FROM receipts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM receipts WHERE timestamp < :cutoffMillis")
    suspend fun deleteOlderThan(cutoffMillis: Long): Int

    @Query("DELETE FROM receipts")
    suspend fun clearAll()
}

@Dao
interface QrHistoryDao {
    @Query("SELECT * FROM qr_history ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<QrHistoryEntity>>

    @Query("SELECT * FROM qr_history ORDER BY timestamp DESC")
    suspend fun getAllOnce(): List<QrHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: QrHistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<QrHistoryEntity>)

    @Query("DELETE FROM qr_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM qr_history WHERE timestamp < :cutoffMillis")
    suspend fun deleteOlderThan(cutoffMillis: Long): Int

    @Query("DELETE FROM qr_history")
    suspend fun clearAll()
}

@Dao
interface WifiCredentialDao {
    @Query("SELECT * FROM wifi_credentials ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<WifiCredentialEntity>>

    @Query("SELECT * FROM wifi_credentials ORDER BY timestamp DESC")
    suspend fun getAllOnce(): List<WifiCredentialEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: WifiCredentialEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<WifiCredentialEntity>)

    @Query("DELETE FROM wifi_credentials WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM wifi_credentials")
    suspend fun clearAll()
}

@Dao
interface IntervalTimerDao {
    @Query("SELECT * FROM interval_timers ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<IntervalTimerEntity>>

    @Query("SELECT * FROM interval_timers ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<IntervalTimerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: IntervalTimerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<IntervalTimerEntity>)

    @Update
    suspend fun update(entry: IntervalTimerEntity)

    @Query("DELETE FROM interval_timers WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM interval_timers")
    suspend fun clearAll()
}

@Dao
interface LedgerEntryDao {
    @Query("SELECT * FROM ledger_entries ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<LedgerEntryEntity>>

    @Query("SELECT * FROM ledger_entries ORDER BY timestamp DESC")
    suspend fun getAllOnce(): List<LedgerEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: LedgerEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<LedgerEntryEntity>)

    @Query("DELETE FROM ledger_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM ledger_entries WHERE timestamp < :cutoffMillis")
    suspend fun deleteOlderThan(cutoffMillis: Long): Int

    @Query("DELETE FROM ledger_entries")
    suspend fun clearAll()
}

@Dao
interface WaypointDao {
    @Query("SELECT * FROM waypoints ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<WaypointEntity>>

    @Query("SELECT * FROM waypoints ORDER BY timestamp DESC")
    suspend fun getAllOnce(): List<WaypointEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: WaypointEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<WaypointEntity>)

    @Query("DELETE FROM waypoints WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM waypoints")
    suspend fun clearAll()
}

@Dao
interface TotpAccountDao {
    @Query("SELECT * FROM totp_accounts ORDER BY issuer ASC, accountName ASC")
    fun observeAll(): Flow<List<TotpAccountEntity>>

    @Query("SELECT * FROM totp_accounts ORDER BY timestamp DESC")
    suspend fun getAllOnce(): List<TotpAccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: TotpAccountEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<TotpAccountEntity>)

    @Query("DELETE FROM totp_accounts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM totp_accounts")
    suspend fun clearAll()
}

@Dao
interface RootSnippetDao {
    @Query("SELECT * FROM root_snippets ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<RootSnippetEntity>>

    @Query("SELECT * FROM root_snippets ORDER BY timestamp DESC")
    suspend fun getAllOnce(): List<RootSnippetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: RootSnippetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<RootSnippetEntity>)

    @Query("DELETE FROM root_snippets WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM root_snippets")
    suspend fun clearAll()
}

// v0.5-beta DAOs

@Dao
interface PasswordVaultDao {
    @Query("SELECT * FROM password_vault ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<PasswordVaultEntity>>

    @Query("SELECT * FROM password_vault ORDER BY timestamp DESC")
    suspend fun getAllOnce(): List<PasswordVaultEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: PasswordVaultEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<PasswordVaultEntity>)

    @Query("DELETE FROM password_vault WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM password_vault")
    suspend fun clearAll()
}

@Dao
interface TextMacroDao {
    @Query("SELECT * FROM text_macros ORDER BY shortcutKey ASC")
    fun observeAll(): Flow<List<TextMacroEntity>>

    @Query("SELECT * FROM text_macros ORDER BY shortcutKey ASC")
    suspend fun getAllOnce(): List<TextMacroEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: TextMacroEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<TextMacroEntity>)

    @Query("DELETE FROM text_macros WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM text_macros")
    suspend fun clearAll()
}

@Dao
interface ReferenceDocDao {
    @Query("SELECT * FROM reference_docs ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<ReferenceDocEntity>>

    @Query("SELECT * FROM reference_docs ORDER BY timestamp DESC")
    suspend fun getAllOnce(): List<ReferenceDocEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: ReferenceDocEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<ReferenceDocEntity>)

    @Query("DELETE FROM reference_docs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM reference_docs")
    suspend fun clearAll()
}

@Dao
interface ChargeCurveDao {
    @Query("SELECT * FROM charge_curve_points ORDER BY timestamp DESC LIMIT 120")
    fun observeRecent(): Flow<List<ChargeCurvePointEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: ChargeCurvePointEntity): Long

    @Query("DELETE FROM charge_curve_points")
    suspend fun clearAll()
}

@Dao
interface LocalScriptDao {
    @Query("SELECT * FROM local_scripts ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<LocalScriptEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: LocalScriptEntity): Long

    @Query("DELETE FROM local_scripts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM local_scripts")
    suspend fun clearAll()
}

@Dao
interface MeshMessageDao {
    @Query("SELECT * FROM mesh_messages ORDER BY timestamp DESC LIMIT 200")
    fun observeAll(): Flow<List<MeshMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: MeshMessageEntity): Long

    @Query("DELETE FROM mesh_messages")
    suspend fun clearAll()
}
