package com.moneymanager.app.core.storage

import com.moneymanager.app.core.common.AppDispatchers
import com.moneymanager.app.core.security.EncryptionManager
import com.moneymanager.app.core.security.KeyStatus
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Concurrency-safe encrypted JSON file storage engine.
 *
 * Exposes all required storage operations asynchronously on IO dispatcher:
 * - createFile()
 * - readFile()
 * - updateFile()
 * - deleteFile()
 * - validateFile()
 * - recoverFile()
 * - getFileVersion()
 *
 * Uses a Mutex to serialize concurrent writes and prevent file corruption.
 */
@Singleton
class SecureFileStorage @Inject constructor(
    val fileManager: FileManager,
    val encryptionManager: EncryptionManager,
    val json: Json,
    val dispatchers: AppDispatchers
) {
    private val mutex = Mutex()

    /**
     * Creates an isolated [SecureFileStorage] rooted strictly at `rootDir/<subDir>`
     * using a separate [keyProvider] (e.g. an authenticated user's unwrapped 256-bit DEK).
     */
    fun createScoped(
        subDir: String,
        keyProvider: com.moneymanager.app.core.security.CryptoKeyProvider
    ): SecureFileStorage {
        val scopedDir = fileManager.resolveSafe(subDir)
        val scopedFileManager = FileManager(scopedDir)
        val scopedEncryption = EncryptionManager(keyProvider, json)
        return SecureFileStorage(scopedFileManager, scopedEncryption, json, dispatchers)
    }

    suspend fun ensureKeyReady(): KeyStatus = withContext(dispatchers.io) {
        mutex.withLock {
            encryptionManager.ensureKey(fileManager.hasAnyEncryptedData())
        }
    }

    suspend fun createFile(relativePath: String, plaintextJson: String) =
        withContext(dispatchers.io) {
            mutex.withLock {
                val normalized = fileManager.normalizeRelativePath(relativePath)
                ensureKeyForWrite()
                val encrypted = encryptionManager.encryptString(plaintextJson, normalized)
                writeValidated(normalized, encrypted)
            }
        }

    suspend fun readFile(relativePath: String): String =
        withContext(dispatchers.io) {
            mutex.withLock {
                val normalized = fileManager.normalizeRelativePath(relativePath)
                if (!encryptionManager.hasKey() && fileManager.hasAnyEncryptedData()) {
                    throw KeyLostException("Encryption key is unavailable while encrypted files exist.")
                }
                val envelopeJson = fileManager.readUtf8(normalized)
                encryptionManager.decryptString(envelopeJson, normalized)
            }
        }

    suspend fun updateFile(relativePath: String, plaintextJson: String) =
        withContext(dispatchers.io) {
            mutex.withLock {
                val normalized = fileManager.normalizeRelativePath(relativePath)
                ensureKeyForWrite()
                val encrypted = encryptionManager.encryptString(plaintextJson, normalized)
                writeValidated(normalized, encrypted)
            }
        }

    suspend fun deleteFile(relativePath: String, deleteBackup: Boolean = false): Boolean =
        withContext(dispatchers.io) {
            mutex.withLock {
                fileManager.deleteFile(relativePath, deleteBackup)
            }
        }

    suspend fun exists(relativePath: String): Boolean =
        withContext(dispatchers.io) {
            mutex.withLock {
                fileManager.exists(relativePath)
            }
        }

    suspend fun <T> writeObject(
        relativePath: String,
        value: T,
        serializer: KSerializer<T>
    ) {
        val plaintext = json.encodeToString(serializer, value)
        updateFile(relativePath, plaintext)
    }

    suspend fun <T> readObjectOrNull(
        relativePath: String,
        serializer: KSerializer<T>
    ): T? {
        return try {
            val plaintext = readFile(relativePath)
            try {
                json.decodeFromString(serializer, plaintext)
            } catch (e: Exception) {
                throw InvalidJsonException("Decrypted payload JSON is invalid for '$relativePath'.", e)
            }
        } catch (_: MissingFileException) {
            null
        }
    }

    suspend fun validateFile(relativePath: String): FileHealthEntry =
        withContext(dispatchers.io) {
            mutex.withLock {
                validateFileLocked(fileManager.normalizeRelativePath(relativePath))
            }
        }

    internal fun validateFileLocked(normalizedPath: String): FileHealthEntry {
        val hasValidBak = checkBackupValidLocked(normalizedPath)
        if (!fileManager.exists(normalizedPath)) {
            return FileHealthEntry(
                relativePath = normalizedPath,
                status = FileHealthStatus.MISSING,
                hasValidBackup = hasValidBak,
                message = "File not created yet."
            )
        }
        if (!encryptionManager.hasKey()) {
            return FileHealthEntry(
                relativePath = normalizedPath,
                status = FileHealthStatus.KEY_LOST,
                hasValidBackup = false,
                message = "Android Keystore key is missing. Encrypted data cannot be decrypted without restoring a password-protected backup."
            )
        }
        return try {
            val rawEnvelope = fileManager.readUtf8(normalizedPath)
            val version = encryptionManager.getFileVersion(rawEnvelope, normalizedPath)
            val decrypted = encryptionManager.decryptString(rawEnvelope, normalizedPath)
            // Ensure decrypted bytes are valid JSON document
            json.parseToJsonElement(decrypted)
            FileHealthEntry(
                relativePath = normalizedPath,
                status = FileHealthStatus.HEALTHY,
                hasValidBackup = hasValidBak,
                message = "Verified AES-256-GCM encrypted JSON (v$version).",
                fileVersion = version
            )
        } catch (e: KeyLostException) {
            FileHealthEntry(normalizedPath, FileHealthStatus.KEY_LOST, false, e.message ?: "Key lost.")
        } catch (e: UnsupportedFileVersionException) {
            FileHealthEntry(normalizedPath, FileHealthStatus.UNSUPPORTED_VERSION, hasValidBak, e.message ?: "Unsupported version.")
        } catch (e: InvalidEncryptionTagException) {
            FileHealthEntry(normalizedPath, FileHealthStatus.INVALID_TAG, hasValidBak, e.message ?: "Invalid authentication tag.")
        } catch (e: InvalidJsonException) {
            FileHealthEntry(normalizedPath, FileHealthStatus.INVALID_JSON, hasValidBak, e.message ?: "Invalid JSON.")
        } catch (e: CorruptedFileException) {
            FileHealthEntry(normalizedPath, FileHealthStatus.CORRUPTED, hasValidBak, e.message ?: "Corrupted file.")
        } catch (e: Exception) {
            FileHealthEntry(normalizedPath, FileHealthStatus.CORRUPTED, hasValidBak, "Unexpected validation failure.")
        }
    }

    /**
     * Recovers a corrupted file from its verified `.bak` snapshot while quarantining the
     * damaged primary file so no evidence or data is silently discarded.
     */
    suspend fun recoverFile(relativePath: String): Boolean =
        withContext(dispatchers.io) {
            mutex.withLock {
                val normalized = fileManager.normalizeRelativePath(relativePath)
                if (!fileManager.backupExists(normalized)) {
                    return@withLock false
                }
                val timestamp = System.currentTimeMillis().toString()
                fileManager.quarantineCorruptedFile(normalized, timestamp)
                fileManager.restoreFromBackup(normalized) { backupRaw ->
                    val decrypted = encryptionManager.decryptString(backupRaw, normalized)
                    json.parseToJsonElement(decrypted)
                }
                true
            }
        }

    suspend fun getFileVersion(relativePath: String): Int? =
        withContext(dispatchers.io) {
            mutex.withLock {
                val normalized = fileManager.normalizeRelativePath(relativePath)
                if (!fileManager.exists(normalized)) return@withLock null
                val raw = fileManager.readUtf8(normalized)
                encryptionManager.getFileVersion(raw, normalized)
            }
        }

    suspend fun listEncryptedFiles(): List<String> =
        withContext(dispatchers.io) {
            mutex.withLock { fileManager.listEncryptedFiles() }
        }

    suspend fun listFilesInDir(relativeDir: String): List<String> =
        withContext(dispatchers.io) {
            mutex.withLock { fileManager.listFilesInDir(relativeDir) }
        }

    suspend fun wipeFilesOnly() =
        withContext(dispatchers.io) {
            mutex.withLock {
                fileManager.wipeAll()
            }
        }

    suspend fun deleteSubDirectory(relativeSubDir: String): Boolean =
        withContext(dispatchers.io) {
            mutex.withLock {
                fileManager.deleteSubDirectory(relativeSubDir)
            }
        }

    suspend fun wipeAllForAuthenticatedReset() =
        withContext(dispatchers.io) {
            mutex.withLock {
                fileManager.wipeAll()
                encryptionManager.deleteKey()
                encryptionManager.ensureKey(hasExistingEncryptedData = false)
            }
        }

    private fun ensureKeyForWrite() {
        val status = encryptionManager.ensureKey(fileManager.hasAnyEncryptedData())
        when (status) {
            KeyStatus.Ready, KeyStatus.CreatedNew -> Unit
            KeyStatus.MissingWithExistingData ->
                throw KeyLostException("Android Keystore key is missing while encrypted data files exist.")
            is KeyStatus.Error ->
                throw StorageException("Failed to initialize encryption key.", status.cause)
        }
    }

    private fun writeValidated(normalizedPath: String, encryptedJson: String) {
        fileManager.writeAtomicUtf8(
            relativePath = normalizedPath,
            content = encryptedJson,
            validateWrittenContent = { written ->
                val decrypted = encryptionManager.decryptString(written, normalizedPath)
                json.parseToJsonElement(decrypted)
            },
            isPreviousValid = { previous ->
                runCatching {
                    val decrypted = encryptionManager.decryptString(previous, normalizedPath)
                    json.parseToJsonElement(decrypted)
                    true
                }.getOrDefault(false)
            }
        )
    }

    private fun checkBackupValidLocked(normalizedPath: String): Boolean {
        if (!fileManager.backupExists(normalizedPath) || !encryptionManager.hasKey()) {
            return false
        }
        return runCatching {
            val bak = fileManager.readBackupUtf8(normalizedPath)
            val decrypted = encryptionManager.decryptString(bak, normalizedPath)
            json.parseToJsonElement(decrypted)
            true
        }.getOrDefault(false)
    }
}
