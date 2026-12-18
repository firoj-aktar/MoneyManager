package com.moneymanager.app.feature.backup

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneymanager.app.BuildConfig
import com.moneymanager.app.core.data.AutoBackupCoordinator
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.device.SafBackupFileEntry
import com.moneymanager.app.core.device.SafBackupFolderHelper
import com.moneymanager.app.core.model.AutoBackupConfig
import com.moneymanager.app.core.storage.DecryptedBackupPreview
import com.moneymanager.app.core.storage.StorageHealthReport
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BackupUiState(
    val isBusy: Boolean = false,
    val healthReport: StorageHealthReport? = null,
    val pendingPreview: DecryptedBackupPreview? = null,
    val autoBackupConfig: AutoBackupConfig = AutoBackupConfig(),
    val scannedFiles: List<SafBackupFileEntry> = emptyList(),
    val scannedFolderName: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class BackupViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val financeRepository: FinanceRepository,
    private val autoBackupCoordinator: AutoBackupCoordinator
) : ViewModel() {

    private val _uiState = MutableStateFlow(BackupUiState())
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    init {
        runHealthCheck()
        viewModelScope.launch {
            financeRepository.autoBackupConfig.collect { cfg ->
                _uiState.value = _uiState.value.copy(autoBackupConfig = cfg)
            }
        }
    }

    fun runHealthCheck() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true, errorMessage = null)
            val report = financeRepository.runHealthCheck()
            _uiState.value = _uiState.value.copy(isBusy = false, healthReport = report)
        }
    }

    fun enableAutoBackupFolder(
        treeUri: Uri,
        password: String,
        confirmPassword: String
    ) {
        enableAutoBackupInternal(password, confirmPassword) {
            SafBackupFolderHelper.takePersistableReadWrite(appContext, treeUri)
            val displayName = SafBackupFolderHelper.resolveFolderDisplayName(appContext, treeUri)
            displayName to financeRepository.enableAutoBackup(
                folderTreeUri = treeUri.toString(),
                folderDisplayName = displayName,
                backupPassword = password
            )
        }
    }

    fun enableDownloadsAutoBackup(
        password: String,
        confirmPassword: String
    ) {
        enableAutoBackupInternal(password, confirmPassword) {
            SafBackupFolderHelper.ROOT_BACKUP_DISPLAY_PATH to financeRepository.enableDownloadsAutoBackup(
                backupPassword = password
            )
        }
    }

    private fun enableAutoBackupInternal(
        password: String,
        confirmPassword: String,
        saveConfig: suspend () -> Pair<String, Result<AutoBackupConfig>>
    ) {
        if (password.length < 8) {
            _uiState.value = _uiState.value.copy(errorMessage = "Backup password must be at least 8 characters.")
            return
        }
        if (password != confirmPassword) {
            _uiState.value = _uiState.value.copy(errorMessage = "Passwords do not match.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true, errorMessage = null, statusMessage = null)
            val (displayName, saveRes) = saveConfig()
            saveRes.onSuccess {
                val backupRes = autoBackupCoordinator.runNow()
                backupRes.onSuccess { txCount ->
                    _uiState.value = _uiState.value.copy(
                        isBusy = false,
                        statusMessage = "Auto-backup enabled for '$displayName' & saved ($txCount transactions). Every change updates it automatically!"
                    )
                }.onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isBusy = false,
                        errorMessage = "Settings saved, but initial backup failed: ${err.message}"
                    )
                }
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    errorMessage = err.message ?: "Could not enable auto-backup."
                )
            }
        }
    }

    fun runAutoBackupNow() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true, errorMessage = null, statusMessage = null)
            autoBackupCoordinator.runNow()
                .onSuccess { txCount ->
                    _uiState.value = _uiState.value.copy(
                        isBusy = false,
                        statusMessage = "Auto-backup updated ($txCount transactions)."
                    )
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isBusy = false,
                        errorMessage = err.message ?: "Auto-backup failed."
                    )
                }
        }
    }

    fun disableAutoBackup() {
        viewModelScope.launch {
            financeRepository.disableAutoBackup()
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        statusMessage = "Auto-backup turned off. Existing backup files were kept safely."
                    )
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(errorMessage = err.message ?: "Failed to disable auto-backup.")
                }
        }
    }

    fun scanDownloadsForBackups() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true, errorMessage = null, statusMessage = null)
            val files = SafBackupFolderHelper.findAllLocalBackupFilesBestEffort(appContext)
            if (files.isEmpty()) {
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    scannedFiles = emptyList(),
                    scannedFolderName = SafBackupFolderHelper.ROOT_BACKUP_DISPLAY_PATH,
                    errorMessage = "No .mmbak backup file found in ${SafBackupFolderHelper.ROOT_BACKUP_DISPLAY_PATH}. Use 'Restore from Encrypted Backup' or 'Scan Folder' to select one manually."
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    scannedFiles = files,
                    scannedFolderName = SafBackupFolderHelper.ROOT_BACKUP_DISPLAY_PATH,
                    statusMessage = "Found ${files.size} backup file(s). Select ${SafBackupFolderHelper.DEFAULT_AUTO_BACKUP_FILENAME} to restore."
                )
            }
        }
    }

    fun scanFolderForBackups(treeUri: Uri) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true, errorMessage = null, statusMessage = null)
            SafBackupFolderHelper.takePersistableReadWrite(appContext, treeUri)
            val folderName = SafBackupFolderHelper.resolveFolderDisplayName(appContext, treeUri)
            val files = SafBackupFolderHelper.findBackupFiles(appContext, treeUri.toString())
            if (files.isEmpty()) {
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    scannedFiles = emptyList(),
                    scannedFolderName = folderName,
                    errorMessage = "No .mmbak backup files found inside '$folderName'."
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    scannedFiles = files,
                    scannedFolderName = folderName,
                    statusMessage = "Found ${files.size} backup file(s) in '$folderName'. Select one to restore."
                )
            }
        }
    }

    fun dismissScannedFiles() {
        _uiState.value = _uiState.value.copy(scannedFiles = emptyList(), scannedFolderName = null)
    }

    fun readScannedBackup(entry: SafBackupFileEntry, onLoaded: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true, errorMessage = null)
            SafBackupFolderHelper.readBackupFile(appContext, entry.uri)
                .onSuccess { json ->
                    _uiState.value = _uiState.value.copy(isBusy = false, scannedFiles = emptyList(), scannedFolderName = null)
                    onLoaded(json)
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isBusy = false,
                        errorMessage = err.message ?: "Could not read backup file."
                    )
                }
        }
    }

    fun createBackupJson(
        password: String,
        confirmPassword: String,
        onReady: (String) -> Unit
    ) {
        if (password.length < 8) {
            _uiState.value = _uiState.value.copy(errorMessage = "Backup password must be at least 8 characters.")
            return
        }
        if (password != confirmPassword) {
            _uiState.value = _uiState.value.copy(errorMessage = "Passwords do not match.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true, errorMessage = null, statusMessage = null)
            val chars = password.toCharArray()
            try {
                val (json, meta) = financeRepository.exportEncryptedBackup(chars, BuildConfig.VERSION_NAME)
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    statusMessage = "Backup ready (${meta.accountCount} accounts, ${meta.transactionCount} transactions). Choose a save destination."
                )
                onReady(json)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    errorMessage = e.message ?: "Failed to create encrypted backup."
                )
            } finally {
                chars.fill('\u0000')
            }
        }
    }

    fun decryptAndPreviewBackup(envelopeJson: String, password: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true, errorMessage = null, statusMessage = null)
            val chars = password.toCharArray()
            try {
                val preview = financeRepository.previewBackup(envelopeJson, chars)
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    pendingPreview = preview,
                    errorMessage = null
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    errorMessage = e.message ?: "Backup verification failed."
                )
            } finally {
                chars.fill('\u0000')
            }
        }
    }

    fun confirmRestore() {
        val preview = _uiState.value.pendingPreview ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true, errorMessage = null)
            val keyLost = _uiState.value.healthReport?.keyLostWithExistingData == true
            financeRepository.applyBackupRestore(preview, recreateKeyIfLost = keyLost)
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        isBusy = false,
                        pendingPreview = null,
                        healthReport = financeRepository.healthReport.value,
                        statusMessage = "Restored ${preview.metadata.transactionCount} transactions and ${preview.metadata.accountCount} accounts safely."
                    )
                }
                .onFailure { e ->
                    _uiState.value = _uiState.value.copy(
                        isBusy = false,
                        pendingPreview = null,
                        errorMessage = e.message ?: "Restore failed; existing data was preserved."
                    )
                }
        }
    }

    fun dismissPreview() {
        _uiState.value = _uiState.value.copy(pendingPreview = null)
    }

    fun recoverAll() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true, errorMessage = null)
            val count = financeRepository.recoverAllRecoverable()
            _uiState.value = _uiState.value.copy(
                isBusy = false,
                healthReport = financeRepository.healthReport.value,
                statusMessage = if (count > 0) "Recovered $count file(s) from verified backups." else "All healthy; nothing required recovery."
            )
        }
    }

    fun setStatus(message: String) {
        _uiState.value = _uiState.value.copy(statusMessage = message)
    }

    fun setError(message: String) {
        _uiState.value = _uiState.value.copy(errorMessage = message)
    }
}
