package com.moneymanager.app.core.storage

import com.moneymanager.app.core.common.AppDispatchers
import com.moneymanager.app.core.common.DateTimeUtils
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Diagnoses encrypted storage integrity, cleans up orphaned interrupted-write temp files,
 * detects lost Keystore keys, and orchestrates safe recovery from verified `.bak` snapshots.
 *
 * Never silently deletes or overwrites corrupted primary records.
 */
@Singleton
class StorageRecoveryManager @Inject constructor(
    private val storage: SecureFileStorage,
    private val dispatchers: AppDispatchers
) {

    suspend fun runRootRegistryHealthCheck(): StorageHealthReport =
        withContext(dispatchers.io) {
            val cleanedTemps = storage.fileManager.cleanupOrphanedTempFiles()
            val rootFiles = storage.fileManager.listEncryptedFiles()
                .filterNot { it.startsWith("users/") }
            val keyPresent = storage.encryptionManager.hasKey()
            val keyLostWithData = !keyPresent && rootFiles.isNotEmpty()
            val entries = rootFiles.map { path -> storage.validateFile(path) }

            StorageHealthReport(
                keyPresent = keyPresent,
                isHardwareBacked = if (keyPresent) storage.encryptionManager.isHardwareBacked() else false,
                keyLostWithExistingData = keyLostWithData,
                orphanedTempFilesRemoved = cleanedTemps,
                entries = entries,
                scannedAtIso = DateTimeUtils.nowUtcIso()
            )
        }

    suspend fun runHealthCheck(targetStorage: SecureFileStorage = storage): StorageHealthReport =
        withContext(dispatchers.io) {
            val cleanedTemps = targetStorage.fileManager.cleanupOrphanedTempFiles()
            val files = targetStorage.fileManager.listEncryptedFiles()
            val keyPresent = targetStorage.encryptionManager.hasKey()
            val keyLostWithData = !keyPresent && files.isNotEmpty()
            val entries = files.map { path -> targetStorage.validateFile(path) }

            StorageHealthReport(
                keyPresent = keyPresent,
                isHardwareBacked = if (keyPresent) targetStorage.encryptionManager.isHardwareBacked() else false,
                keyLostWithExistingData = keyLostWithData,
                orphanedTempFilesRemoved = cleanedTemps,
                entries = entries,
                scannedAtIso = DateTimeUtils.nowUtcIso()
            )
        }

    suspend fun recoverCorruptedFile(
        relativePath: String,
        targetStorage: SecureFileStorage = storage
    ): Boolean = targetStorage.recoverFile(relativePath)

    suspend fun recoverAllRecoverableFiles(
        report: StorageHealthReport,
        targetStorage: SecureFileStorage = storage
    ): Int {
        var recoveredCount = 0
        for (entry in report.corruptedFiles) {
            if (entry.hasValidBackup) {
                val ok = runCatching { targetStorage.recoverFile(entry.relativePath) }.getOrDefault(false)
                if (ok) recoveredCount++
            }
        }
        return recoveredCount
    }
}
