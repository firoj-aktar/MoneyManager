package com.moneymanager.app.feature.backup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneymanager.app.BuildConfig
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.storage.DecryptedBackupPreview
import com.moneymanager.app.core.storage.StorageHealthReport
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BackupUiState(
    val isBusy: Boolean = false,
    val healthReport: StorageHealthReport? = null,
    val pendingPreview: DecryptedBackupPreview? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class BackupViewModel @Inject constructor(
    private val financeRepository: FinanceRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(BackupUiState())
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    init {
        runHealthCheck()
    }

    fun runHealthCheck() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true, errorMessage = null)
            val report = financeRepository.runHealthCheck()
            _uiState.value = _uiState.value.copy(isBusy = false, healthReport = report)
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
