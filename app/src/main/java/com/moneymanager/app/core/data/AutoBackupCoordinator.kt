package com.moneymanager.app.core.data

import android.content.Context
import com.moneymanager.app.BuildConfig
import com.moneymanager.app.core.device.SafBackupFolderHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Watches committed data changes in [FinanceRepository] and immediately updates the
 * single lifetime AES-256-GCM encrypted backup file at
 * `Phone Storage/MoneyManagerBackUps/MoneyManager_Backup.mmbak` (outside `Download/`),
 * or inside the user's chosen SAF folder.
 * Uses `conflate()` + [Mutex] so every action triggers backup immediately while
 * coalescing rapid back-to-back edits into the latest state.
 * 100% offline — zero INTERNET permission, zero cloud uploads.
 */
@Singleton
class AutoBackupCoordinator @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val financeRepository: FinanceRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val backupMutex = Mutex()

    @Volatile
    private var started = false

    @Volatile
    private var lastAttemptedVersion = 0L

    fun start() {
        if (started) return
        started = true
        scope.launch {
            financeRepository.autoBackupVersion
                .drop(1)
                .conflate()
                .collect { version ->
                    runAutoBackupInternal(version)
                }
        }
    }

    fun flushIfPending() {
        val currentVersion = financeRepository.autoBackupVersion.value
        if (currentVersion > lastAttemptedVersion) {
            scope.launch {
                runAutoBackupInternal(currentVersion)
            }
        }
    }

    suspend fun runNow(): Result<Int> = backupMutex.withLock {
        val targetVersion = financeRepository.autoBackupVersion.value
        executeBackupWrite().also {
            lastAttemptedVersion = maxOf(lastAttemptedVersion, targetVersion)
        }
    }

    private suspend fun runAutoBackupInternal(targetVersion: Long) {
        backupMutex.withLock {
            val cfg = financeRepository.autoBackupConfig.value
            val hasDestination = cfg.useDownloadsMediaStore || cfg.folderTreeUri.isNotBlank()
            if (!cfg.enabled || !hasDestination || cfg.backupPassword.length < 8) {
                return
            }
            if (!financeRepository.isAuthenticated.value || financeRepository.isLocked.value) {
                return
            }
            executeBackupWrite()
            lastAttemptedVersion = maxOf(lastAttemptedVersion, targetVersion)
        }
    }

    private suspend fun executeBackupWrite(): Result<Int> {
        val cfg = financeRepository.autoBackupConfig.value
        if (!cfg.enabled || (!cfg.useDownloadsMediaStore && cfg.folderTreeUri.isBlank())) {
            return Result.failure(IllegalStateException("Auto-backup is not enabled."))
        }
        if (cfg.backupPassword.length < 8) {
            return Result.failure(IllegalStateException("Backup password is missing or too short."))
        }
        val hasRootAccess = SafBackupFolderHelper.hasRootStorageAccess(appContext)
        val hasCustomSaf = cfg.folderTreeUri.isNotBlank() &&
            SafBackupFolderHelper.hasPersistedPermission(appContext, cfg.folderTreeUri)
        if (!cfg.enabled || (!hasRootAccess && !hasCustomSaf)) {
            val msg = "Enable storage access for ${SafBackupFolderHelper.ROOT_BACKUP_DISPLAY_PATH} to auto-update ${SafBackupFolderHelper.DEFAULT_AUTO_BACKUP_FILENAME}."
            financeRepository.markAutoBackupResult(0, msg)
            return Result.failure(IllegalStateException(msg))
        }
        val pwdChars = cfg.backupPassword.toCharArray()
        val targetFileName = SafBackupFolderHelper.DEFAULT_AUTO_BACKUP_FILENAME
        return try {
            val (json, meta) = financeRepository.exportEncryptedBackup(pwdChars, BuildConfig.VERSION_NAME)
            val writeRes: Result<Unit> = if (hasRootAccess && cfg.folderTreeUri.isBlank()) {
                SafBackupFolderHelper.writeSingleRootBackupFile(
                    context = appContext,
                    contentJson = json
                ).onSuccess { uriStr ->
                    if (uriStr != cfg.mediaStoreFileUri) {
                        financeRepository.updateAutoBackupMediaStoreUri(uriStr)
                    }
                }.map { Unit }
            } else {
                SafBackupFolderHelper.writeBackupFile(
                    context = appContext,
                    treeUriString = cfg.folderTreeUri,
                    fileName = targetFileName,
                    contentJson = json
                )
            }
            writeRes.onSuccess {
                financeRepository.markAutoBackupResult(meta.transactionCount, null)
            }.onFailure { err ->
                financeRepository.markAutoBackupResult(0, err.message ?: "Auto-backup write failed.")
            }
            writeRes.map { meta.transactionCount }
        } catch (e: Exception) {
            financeRepository.markAutoBackupResult(0, e.message ?: "Auto-backup encryption failed.")
            Result.failure(e)
        } finally {
            pwdChars.fill('\u0000')
        }
    }
}
