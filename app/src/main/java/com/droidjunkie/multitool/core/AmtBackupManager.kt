package com.droidjunkie.multitool.core

import android.content.Context
import android.net.Uri
import com.droidjunkie.multitool.data.MultiToolDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class AmtBackupSummary(
    val fileCount: Int,
    val encryptedBytes: Long
)

data class AmtRestoreSummary(
    val restoredFiles: Int,
    val databaseRestored: Boolean,
    val preferencesRestored: Boolean
)

/**
 * Portable AES-256-GCM encrypted full vault archive (.amtbackup).
 * Format:
 *   [8 bytes magic "AMTBKP01"]
 *   [16 bytes random PBKDF2 salt]
 *   [12 bytes random GCM IV]
 *   [N bytes AES-256-GCM ciphertext + 16-byte authentication tag]
 * Plaintext payload is a ZIP archive containing Room SQLite DB, DataStore/SharedPreferences,
 * and private vault attachments inside context.filesDir.
 */
object AmtBackupManager {
    private val MAGIC = "AMTBKP01".toByteArray(Charsets.US_ASCII)
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val PBKDF2_ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128

    private val VAULT_SUBFOLDERS = listOf("receipts", "cleaned", "pdfs", "media", "audio", "notary")

    fun encryptAmtArchive(zipPlaintext: ByteArray, passphrase: String): ByteArray {
        require(passphrase.length >= 6) { "Passphrase must be at least 6 characters" }
        val rng = SecureRandom()
        val salt = ByteArray(SALT_LEN).also(rng::nextBytes)
        val iv = ByteArray(IV_LEN).also(rng::nextBytes)
        val key = deriveKey(passphrase, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(zipPlaintext)

        return ByteArrayOutputStream(MAGIC.size + SALT_LEN + IV_LEN + ciphertext.size).apply {
            write(MAGIC)
            write(salt)
            write(iv)
            write(ciphertext)
        }.toByteArray()
    }

    fun decryptAmtArchive(encryptedBytes: ByteArray, passphrase: String): ByteArray {
        val minSize = MAGIC.size + SALT_LEN + IV_LEN + 16
        if (encryptedBytes.size < minSize) {
            throw IOException("Incorrect passphrase or corrupted archive")
        }
        val header = encryptedBytes.copyOfRange(0, MAGIC.size)
        if (!header.contentEquals(MAGIC)) {
            throw IOException("Incorrect passphrase or corrupted archive")
        }
        val salt = encryptedBytes.copyOfRange(MAGIC.size, MAGIC.size + SALT_LEN)
        val iv = encryptedBytes.copyOfRange(MAGIC.size + SALT_LEN, MAGIC.size + SALT_LEN + IV_LEN)
        val ciphertext = encryptedBytes.copyOfRange(MAGIC.size + SALT_LEN + IV_LEN, encryptedBytes.size)

        val key = deriveKey(passphrase, salt)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(ciphertext)
        } catch (_: GeneralSecurityException) {
            throw IOException("Incorrect passphrase or corrupted archive")
        }
    }

    suspend fun exportAmtBackup(
        context: Context,
        destUri: Uri,
        passphrase: String
    ): AmtBackupSummary = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        // Checkpoint Room WAL so the primary SQLite file contains all committed rows
        runCatching {
            val db = MultiToolDatabase.getInstance(appCtx)
            db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
        }

        val zipBaos = ByteArrayOutputStream()
        var fileCount = 0

        ZipOutputStream(zipBaos).use { zos ->
            fun writeFile(file: File, entryName: String) {
                if (!file.exists() || !file.isFile || !file.canRead()) return
                zos.putNextEntry(ZipEntry(entryName))
                BufferedInputStream(FileInputStream(file)).use { it.copyTo(zos) }
                zos.closeEntry()
                fileCount++
            }

            // 1. Room SQLite database
            val dbFile = appCtx.getDatabasePath(MultiToolDatabase.DATABASE_NAME)
            writeFile(dbFile, "db/${MultiToolDatabase.DATABASE_NAME}")

            // 2. DataStore preferences
            val dsDir = File(appCtx.filesDir, "datastore")
            dsDir.listFiles()?.forEach { f ->
                if (f.isFile) writeFile(f, "datastore/${f.name}")
            }

            // 3. SharedPreferences XML
            val sharedPrefsDir = File(appCtx.applicationInfo.dataDir, "shared_prefs")
            sharedPrefsDir.listFiles()?.forEach { f ->
                if (f.isFile && f.name.endsWith(".xml")) {
                    writeFile(f, "shared_prefs/${f.name}")
                }
            }

            // 4. Saved private vault attachments
            for (folderName in VAULT_SUBFOLDERS) {
                val dir = File(appCtx.filesDir, folderName)
                dir.walkTopDown().filter { it.isFile }.forEach { f ->
                    val rel = f.relativeTo(appCtx.filesDir).path.replace(File.separatorChar, '/')
                    writeFile(f, "vault/$rel")
                }
            }
        }

        val encrypted = encryptAmtArchive(zipBaos.toByteArray(), passphrase)
        appCtx.contentResolver.openOutputStream(destUri)?.use { out ->
            out.write(encrypted)
            out.flush()
        } ?: throw IOException("Unable to open destination URI for writing")

        AmtBackupSummary(fileCount = fileCount, encryptedBytes = encrypted.size.toLong())
    }

    suspend fun importAmtBackup(
        context: Context,
        srcUri: Uri,
        passphrase: String
    ): AmtRestoreSummary = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val encrypted = appCtx.contentResolver.openInputStream(srcUri)?.use { it.readBytes() }
            ?: throw IOException("Unable to open backup file")

        val zipPlaintext = decryptAmtArchive(encrypted, passphrase)

        var restoredFiles = 0
        var dbRestored = false
        var prefsRestored = false

        val filesBase = appCtx.filesDir.canonicalFile
        val dataBase = File(appCtx.applicationInfo.dataDir).canonicalFile

        ZipInputStream(ByteArrayInputStream(zipPlaintext)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val name = entry.name.replace('\\', '/')
                    when {
                        name == "db/${MultiToolDatabase.DATABASE_NAME}" -> {
                            val dbFile = appCtx.getDatabasePath(MultiToolDatabase.DATABASE_NAME)
                            dbFile.parentFile?.mkdirs()
                            // Clear stale WAL/SHM sidecars before writing restored database
                            File("${dbFile.absolutePath}-wal").delete()
                            File("${dbFile.absolutePath}-shm").delete()
                            FileOutputStream(dbFile).use { zis.copyTo(it) }
                            dbRestored = true
                            restoredFiles++
                        }

                        name.startsWith("datastore/") -> {
                            val rel = name.removePrefix("datastore/")
                            if (!rel.contains("..")) {
                                val target = File(File(filesBase, "datastore"), rel).canonicalFile
                                if (target.path.startsWith(filesBase.path)) {
                                    target.parentFile?.mkdirs()
                                    FileOutputStream(target).use { zis.copyTo(it) }
                                    prefsRestored = true
                                    restoredFiles++
                                }
                            }
                        }

                        name.startsWith("shared_prefs/") -> {
                            val rel = name.removePrefix("shared_prefs/")
                            if (!rel.contains("..") && rel.endsWith(".xml")) {
                                val target = File(File(dataBase, "shared_prefs"), rel).canonicalFile
                                if (target.path.startsWith(dataBase.path)) {
                                    target.parentFile?.mkdirs()
                                    FileOutputStream(target).use { zis.copyTo(it) }
                                    prefsRestored = true
                                    restoredFiles++
                                }
                            }
                        }

                        name.startsWith("vault/") -> {
                            val rel = name.removePrefix("vault/")
                            if (!rel.contains("..")) {
                                val target = File(filesBase, rel).canonicalFile
                                if (target.path.startsWith(filesBase.path)) {
                                    target.parentFile?.mkdirs()
                                    FileOutputStream(target).use { zis.copyTo(it) }
                                    restoredFiles++
                                }
                            }
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        AmtRestoreSummary(
            restoredFiles = restoredFiles,
            databaseRestored = dbRestored,
            preferencesRestored = prefsRestored
        )
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val bytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(bytes, "AES")
    }
}
