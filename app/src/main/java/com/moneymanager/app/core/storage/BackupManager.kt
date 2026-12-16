package com.moneymanager.app.core.storage

import com.moneymanager.app.core.common.AppDispatchers
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.model.BackupMetadata
import com.moneymanager.app.core.model.BackupPayload
import com.moneymanager.app.core.model.PortableAccountProfile
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class BackupEnvelope(
    val formatVersion: Int = BackupManager.CURRENT_BACKUP_FORMAT_VERSION,
    val algorithm: String = "AES-256-GCM",
    val kdf: String = "PBKDF2WithHmacSHA256",
    val kdfIterations: Int = BackupManager.DEFAULT_KDF_ITERATIONS,
    val createdAt: String,
    val appVersion: String,
    val schemaVersion: Int,
    val salt: String,
    val iv: String,
    val sha256Checksum: String,
    val ciphertext: String
)

data class DecryptedBackupPreview(
    val metadata: BackupMetadata,
    val payload: BackupPayload
)

/**
 * Manual password-protected encrypted backup & staged rollback-safe restore manager.
 *
 * Security invariants:
 * - Independent of Android Keystore (uses separate user backup password + PBKDF2WithHmacSHA256).
 * - Random 32-byte salt and random 12-byte GCM IV per backup.
 * - SHA-256 integrity checksum + AES-256-GCM authenticated encryption binding header metadata as AAD.
 * - Full payload metadata (counts, accounts, etc.) is inside the encrypted ciphertext only.
 * - Restore stages & validates all files before swapping; preserves current dataset on any failure.
 */
@Singleton
class BackupManager @Inject constructor(
    private val storageRepository: StorageRepository,
    private val secureFileStorage: SecureFileStorage,
    private val json: Json,
    private val dispatchers: AppDispatchers
) {
    private val secureRandom = SecureRandom()

    fun validateBackupPassword(password: CharArray): String? {
        if (password.size < MIN_PASSWORD_LENGTH) {
            return "Backup password must be at least $MIN_PASSWORD_LENGTH characters."
        }
        return null
    }

    suspend fun createEncryptedBackupJson(
        password: CharArray,
        appVersion: String = "1.0.0",
        kdfIterations: Int = DEFAULT_KDF_ITERATIONS,
        accountProfile: PortableAccountProfile? = null
    ): Pair<String, BackupMetadata> = withContext(dispatchers.io) {
        val passwordError = validateBackupPassword(password)
        require(passwordError == null) { passwordError ?: "Invalid backup password." }

        val accounts = storageRepository.getAccounts()
        val categories = storageRepository.getCategories()
        val budgets = storageRepository.getBudgets()
        val goals = storageRepository.getSavingsGoals()
        val recurring = storageRepository.getRecurringTransactions()
        val friendLoans = storageRepository.getFriendLoans()
        val messData = storageRepository.getMessData()
        val paymentReminders = runCatching { storageRepository.getVaultPaymentReminders() }.getOrDefault(emptyList())
        val settings = storageRepository.getSettings()
        val months = storageRepository.listTransactionMonths()
        val txByMonth = months.associateWith { month ->
            storageRepository.getTransactionsForMonth(month)
        }.filterValues { it.isNotEmpty() }

        val nowIso = DateTimeUtils.nowUtcIso()
        val metadata = BackupMetadata(
            backupId = UUID.randomUUID().toString(),
            createdAt = nowIso,
            appVersion = appVersion,
            schemaVersion = 1,
            accountCount = accounts.size,
            categoryCount = categories.size,
            transactionCount = txByMonth.values.sumOf { it.size },
            budgetCount = budgets.size,
            goalCount = goals.size,
            recurringCount = recurring.size,
            friendLoanCount = friendLoans.size
        )
        val payload = BackupPayload(
            metadata = metadata,
            accounts = accounts,
            categories = categories,
            budgets = budgets,
            savingsGoals = goals,
            recurringTransactions = recurring,
            friendLoans = friendLoans,
            messData = messData,
            paymentReminders = paymentReminders,
            transactionsByMonth = txByMonth,
            settings = settings,
            accountProfile = accountProfile
        )

        val plaintextBytes = json.encodeToString(BackupPayload.serializer(), payload)
            .toByteArray(StandardCharsets.UTF_8)
        val salt = ByteArray(SALT_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
        val derivedKeyBytes = deriveKey(password, salt, kdfIterations)

        try {
            val aad = buildBackupAad(CURRENT_BACKUP_FORMAT_VERSION, nowIso, appVersion, 1)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(derivedKeyBytes, "AES"),
                GCMParameterSpec(TAG_LENGTH_BITS, iv)
            )
            cipher.updateAAD(aad)
            val ciphertext = cipher.doFinal(plaintextBytes)
            val checksum = sha256Hex(ciphertext)
            val encoder = Base64.getEncoder()

            val envelope = BackupEnvelope(
                formatVersion = CURRENT_BACKUP_FORMAT_VERSION,
                algorithm = "AES-256-GCM",
                kdf = "PBKDF2WithHmacSHA256",
                kdfIterations = kdfIterations,
                createdAt = nowIso,
                appVersion = appVersion,
                schemaVersion = 1,
                salt = encoder.encodeToString(salt),
                iv = encoder.encodeToString(iv),
                sha256Checksum = checksum,
                ciphertext = encoder.encodeToString(ciphertext)
            )
            json.encodeToString(BackupEnvelope.serializer(), envelope) to metadata
        } finally {
            plaintextBytes.fill(0)
            derivedKeyBytes.fill(0)
        }
    }

    suspend fun decryptAndVerifyBackup(
        envelopeJson: String,
        password: CharArray
    ): DecryptedBackupPreview = withContext(dispatchers.io) {
        if (envelopeJson.isBlank()) {
            throw BackupIntegrityException("Selected backup file is empty.")
        }
        val envelope = try {
            json.decodeFromString(BackupEnvelope.serializer(), envelopeJson)
        } catch (e: Exception) {
            throw BackupIntegrityException("Invalid backup file format.", e)
        }
        if (envelope.formatVersion != CURRENT_BACKUP_FORMAT_VERSION) {
            throw BackupVersionException(
                "Unsupported backup format version: ${envelope.formatVersion}. Supported version is $CURRENT_BACKUP_FORMAT_VERSION."
            )
        }
        if (envelope.schemaVersion != 1) {
            throw BackupVersionException(
                "Incompatible backup data schema version: ${envelope.schemaVersion}."
            )
        }
        if (envelope.algorithm != "AES-256-GCM" || envelope.kdf != "PBKDF2WithHmacSHA256") {
            throw BackupIntegrityException("Unsupported encryption or KDF algorithm in backup.")
        }
        if (envelope.kdfIterations < MIN_ACCEPTED_ITERATIONS) {
            throw BackupIntegrityException("Backup KDF iteration count is below minimum security threshold.")
        }

        val decoder = Base64.getDecoder()
        val salt = try { decoder.decode(envelope.salt) } catch (e: Exception) {
            throw BackupIntegrityException("Corrupted backup salt.", e)
        }
        val iv = try { decoder.decode(envelope.iv) } catch (e: Exception) {
            throw BackupIntegrityException("Corrupted backup IV.", e)
        }
        val ciphertext = try { decoder.decode(envelope.ciphertext) } catch (e: Exception) {
            throw BackupIntegrityException("Corrupted backup ciphertext.", e)
        }
        if (iv.size != IV_LENGTH_BYTES) {
            throw BackupIntegrityException("Invalid backup IV size.")
        }
        val computedChecksum = sha256Hex(ciphertext)
        if (!MessageDigest.isEqual(
                computedChecksum.toByteArray(StandardCharsets.UTF_8),
                envelope.sha256Checksum.lowercase().toByteArray(StandardCharsets.UTF_8)
            )
        ) {
            throw BackupIntegrityException("Backup integrity checksum mismatch. File may be corrupted or modified.")
        }

        val derivedKeyBytes = deriveKey(password, salt, envelope.kdfIterations)
        var plaintext: ByteArray? = null
        try {
            val aad = buildBackupAad(
                envelope.formatVersion,
                envelope.createdAt,
                envelope.appVersion,
                envelope.schemaVersion
            )
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(derivedKeyBytes, "AES"),
                GCMParameterSpec(TAG_LENGTH_BITS, iv)
            )
            cipher.updateAAD(aad)
            plaintext = try {
                cipher.doFinal(ciphertext)
            } catch (e: AEADBadTagException) {
                throw BackupPasswordException("Incorrect backup password or tampered backup file.", e)
            }
            val payloadJson = String(plaintext, StandardCharsets.UTF_8)
            val payload = try {
                json.decodeFromString(BackupPayload.serializer(), payloadJson)
            } catch (e: Exception) {
                throw BackupIntegrityException("Decrypted backup payload is not valid Money Manager JSON.", e)
            }
            DecryptedBackupPreview(metadata = payload.metadata, payload = payload)
        } finally {
            derivedKeyBytes.fill(0)
            plaintext?.fill(0)
        }
    }

    /**
     * Performs a safe restore that preserves the existing dataset on any failure.
     * Even if the Android Keystore key was lost, restoring from a password-protected backup
     * safely resets only the lost key (after archiving corrupt/old files in `.pre-restore`)
     * and writes all restored records under a fresh AES-256-GCM Keystore key.
     */
    suspend fun restoreFromVerifiedPayload(
        payload: BackupPayload,
        recreateKeyIfLost: Boolean = false
    ) = withContext(dispatchers.io) {
        val activeStorage = storageRepository.currentVaultStorage()
        val rootDir = activeStorage.fileManager.rootDir
        val snapshotDir = File(rootDir, ".pre-restore-${System.currentTimeMillis()}")
        var snapshotCreated = false
        try {
            // Snapshot current encrypted files before modifying anything.
            if (activeStorage.fileManager.hasAnyEncryptedData()) {
                snapshotDir.mkdirs()
                rootDir.listFiles()?.forEach { child ->
                    if (!child.name.startsWith(".pre-restore")) {
                        val dest = File(snapshotDir, child.name)
                        if (child.isDirectory) {
                            child.copyRecursively(dest, overwrite = true)
                        } else if (child.isFile) {
                            child.copyTo(dest, overwrite = true)
                        }
                    }
                }
                snapshotCreated = true
            }

            if (recreateKeyIfLost && !activeStorage.encryptionManager.hasKey()) {
                // Remove old undecryptable files (already snapshotted) and generate a new Keystore key.
                activeStorage.fileManager.wipeAll()
                activeStorage.encryptionManager.ensureKey(hasExistingEncryptedData = false)
            }

            storageRepository.replaceAllDataForRestore(
                accounts = payload.accounts,
                categories = payload.categories,
                budgets = payload.budgets,
                savingsGoals = payload.savingsGoals,
                recurringTransactions = payload.recurringTransactions,
                friendLoans = payload.friendLoans,
                messData = payload.messData,
                transactionsByMonth = payload.transactionsByMonth,
                settings = payload.settings.copy(seededDefaultCategories = true)
            )
            if (payload.paymentReminders.isNotEmpty()) {
                storageRepository.saveVaultPaymentReminders(payload.paymentReminders)
            }

            // Verify every primary file after writing.
            val checkFiles = activeStorage.fileManager.listEncryptedFiles()
            for (path in checkFiles) {
                val health = activeStorage.validateFile(path)
                if (health.status != FileHealthStatus.HEALTHY) {
                    throw BackupIntegrityException("Post-restore verification failed for '$path': ${health.message}")
                }
            }

            // Clean up snapshot only after full verification succeeded.
            if (snapshotCreated) {
                snapshotDir.deleteRecursively()
            }
        } catch (t: Throwable) {
            if (snapshotCreated && snapshotDir.exists()) {
                // Roll back to pre-restore snapshot.
                rootDir.listFiles()?.forEach { child ->
                    if (child.canonicalPath != snapshotDir.canonicalPath) {
                        child.deleteRecursively()
                    }
                }
                snapshotDir.listFiles()?.forEach { child ->
                    val dest = File(rootDir, child.name)
                    if (child.isDirectory) {
                        child.copyRecursively(dest, overwrite = true)
                    } else if (child.isFile) {
                        child.copyTo(dest, overwrite = true)
                    }
                }
                snapshotDir.deleteRecursively()
                storageRepository.clearInMemoryCache()
            }
            throw t
        }
    }

    private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun buildBackupAad(
        formatVersion: Int,
        createdAt: String,
        appVersion: String,
        schemaVersion: Int
    ): ByteArray = "MMBACKUP|v$formatVersion|$schemaVersion|$appVersion|$createdAt"
        .toByteArray(StandardCharsets.UTF_8)

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val CURRENT_BACKUP_FORMAT_VERSION = 1
        const val DEFAULT_KDF_ITERATIONS = 210_000
        const val MIN_ACCEPTED_ITERATIONS = 50_000
        const val MIN_PASSWORD_LENGTH = 8
        const val SALT_LENGTH_BYTES = 32
        const val IV_LENGTH_BYTES = 12
        const val KEY_LENGTH_BITS = 256
        const val TAG_LENGTH_BITS = 128
    }
}
