package com.moneymanager.app.core.data

import android.content.Context
import com.moneymanager.app.BuildConfig
import com.moneymanager.app.core.device.SafBackupFolderHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Watches committed data changes in [FinanceRepository] and automatically writes an
 * updated AES-256-GCM encrypted `.mmbak` file to the user's chosen SAF folder
 * (e.g., `Downloads/MoneyManagerBackups`), debounced by 3 seconds on Dispatchers.IO.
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

    @OptIn(FlowPreview::class)
    fun start() {
        if (started) return
        started = true
        scope.launch {
            financeRepository.autoBackupVersion
                .drop(1)
                .debounce(DEBOUNCE_MS)
                .collect {
                    runAutoBackupInternal()
                }
        }
    }

    suspend fun runNow(): Result<Int> = backupMutex.withLock {
        executeBackupWrite()
    }

    private suspend fun runAutoBackupInternal() {
        backupMutex.withLock {
            val cfg = financeRepository.autoBackupConfig.value
            if (!cfg.enabled || cfg.folderTreeUri.isBlank() || cfg.backupPassword.length < 8) {
                return
            }
            if (!financeRepository.isAuthenticated.value || financeRepository.isLocked.value) {
                return
            }
            executeBackupWrite()
        }
    }

    private suspend fun executeBackupWrite(): Result<Int> {
        val cfg = financeRepository.autoBackupConfig.value
        if (!cfg.enabled || cfg.folderTreeUri.isBlank()) {
            return Result.failure(IllegalStateException("Auto-backup folder is not enabled."))
        }
        if (cfg.backupPassword.length < 8) {
            return Result.failure(IllegalStateException("Backup password is missing or too short."))
        }
        if (!SafBackupFolderHelper.hasPersistedPermission(appContext, cfg.folderTreeUri)) {
            val msg = "Folder access permission lost. Please re-select your backup folder."
            financeRepository.markAutoBackupResult(0, msg)
            return Result.failure(IllegalStateException(msg))
        }
        val pwdChars = cfg.backupPassword.toCharArray()
        return try {
            val (json, meta) = financeRepository.exportEncryptedBackup(pwdChars, BuildConfig.VERSION_NAME)
            val writeRes = SafBackupFolderHelper.writeBackupFile(
                context = appContext,
                treeUriString = cfg.folderTreeUri,
                fileName = cfg.fileName.ifBlank { "money_manager_auto_backup.mmbak" },
                contentJson = json
            )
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

    companion object {
        private const val DEBOUNCE_MS = 3_000L
    }
}
