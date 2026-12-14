package com.moneymanager.app.feature.security

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.security.PinVerifyResult
import com.moneymanager.app.core.storage.StorageHealthReport
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AppLockUiState(
    val isInitializing: Boolean = true,
    val isLocked: Boolean = false,
    val pinEnabled: Boolean = false,
    val expectedPinLength: Int = 4,
    val biometricEnabled: Boolean = false,
    val enteredPin: String = "",
    val errorMessage: String? = null,
    val lockoutRemainingSeconds: Long = 0L,
    val healthReport: StorageHealthReport? = null,
    val statusMessage: String? = null
)

@HiltViewModel
class AppLockViewModel @Inject constructor(
    private val financeRepository: FinanceRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AppLockUiState())
    val uiState: StateFlow<AppLockUiState> = _uiState.asStateFlow()

    val isLockedFlow = financeRepository.isLocked
    val healthReportFlow = financeRepository.healthReport
    val settingsFlow = financeRepository.settingsOnly

    init {
        initialize()
        observeLockState()
    }

    private fun observeLockState() {
        viewModelScope.launch {
            financeRepository.isLocked.collect { locked ->
                _uiState.value = _uiState.value.copy(
                    isLocked = locked,
                    enteredPin = if (locked) "" else _uiState.value.enteredPin,
                    errorMessage = if (!locked) null else _uiState.value.errorMessage
                )
            }
        }
        viewModelScope.launch {
            financeRepository.settingsOnly.collect { settings ->
                _uiState.value = _uiState.value.copy(
                    biometricEnabled = settings.biometricEnabled
                )
            }
        }
        viewModelScope.launch {
            financeRepository.healthReport.collect { report ->
                _uiState.value = _uiState.value.copy(healthReport = report)
            }
        }
    }

    fun initialize() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isInitializing = true, errorMessage = null)
            val report = financeRepository.initializeSecurityState()
            val authConfig = if (!report.keyLostWithExistingData) {
                runCatching { financeRepository.getAuthConfig() }.getOrNull()
            } else null
            val settings = financeRepository.settingsOnly.value
            val lockout = if (authConfig != null && authConfig.isPinEnabled) {
                financeRepository.remainingLockoutSeconds()
            } else 0L

            _uiState.value = _uiState.value.copy(
                isInitializing = false,
                isLocked = authConfig?.isPinEnabled == true,
                pinEnabled = authConfig?.isPinEnabled == true,
                expectedPinLength = authConfig?.pinLength ?: 4,
                biometricEnabled = settings.biometricEnabled,
                lockoutRemainingSeconds = lockout,
                healthReport = report
            )

            if (lockout > 0L) {
                startLockoutTicker()
            }

            if (!report.hasIssues && authConfig?.isPinEnabled != true) {
                financeRepository.unlockAndLoad()
            }
        }
    }

    fun onDigitPressed(digit: String) {
        val current = _uiState.value
        if (current.lockoutRemainingSeconds > 0L) return
        if (current.enteredPin.length >= current.expectedPinLength) return
        val next = current.enteredPin + digit
        _uiState.value = current.copy(enteredPin = next, errorMessage = null)
        if (next.length == current.expectedPinLength) {
            submitPin(next)
        }
    }

    fun onBackspace() {
        val current = _uiState.value
        if (current.enteredPin.isEmpty()) return
        _uiState.value = current.copy(
            enteredPin = current.enteredPin.dropLast(1),
            errorMessage = null
        )
    }

    fun onClearPin() {
        _uiState.value = _uiState.value.copy(enteredPin = "", errorMessage = null)
    }

    fun submitPin(pinStr: String = _uiState.value.enteredPin) {
        viewModelScope.launch {
            val chars = pinStr.toCharArray()
            val result = try {
                financeRepository.verifyPin(chars)
            } finally {
                chars.fill('\u0000')
            }
            when (result) {
                PinVerifyResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        isLocked = false,
                        enteredPin = "",
                        errorMessage = null,
                        lockoutRemainingSeconds = 0L
                    )
                }
                is PinVerifyResult.InvalidPin -> {
                    val msg = if (result.lockoutSeconds > 0L) {
                        "Too many incorrect attempts. Try again in ${result.lockoutSeconds}s."
                    } else {
                        "Incorrect PIN. ${result.remainingAttemptsBeforeDelay} attempt(s) before cooldown."
                    }
                    _uiState.value = _uiState.value.copy(
                        enteredPin = "",
                        errorMessage = msg,
                        lockoutRemainingSeconds = result.lockoutSeconds
                    )
                    if (result.lockoutSeconds > 0L) {
                        startLockoutTicker()
                    }
                }
                is PinVerifyResult.LockedOut -> {
                    _uiState.value = _uiState.value.copy(
                        enteredPin = "",
                        errorMessage = "Locked temporarily. Try again in ${result.remainingSeconds}s.",
                        lockoutRemainingSeconds = result.remainingSeconds
                    )
                    startLockoutTicker()
                }
                PinVerifyResult.PinNotConfigured -> {
                    financeRepository.unlockAndLoad()
                }
            }
        }
    }

    fun onBiometricAuthenticated() {
        viewModelScope.launch {
            financeRepository.unlockAndLoad()
            _uiState.value = _uiState.value.copy(
                isLocked = false,
                enteredPin = "",
                errorMessage = null
            )
        }
    }

    fun recoverAllBackups() {
        viewModelScope.launch {
            val recovered = financeRepository.recoverAllRecoverable()
            _uiState.value = _uiState.value.copy(
                statusMessage = if (recovered > 0) {
                    "Recovered $recovered file(s) from verified backups."
                } else {
                    "No recoverable local backups were available."
                }
            )
        }
    }

    fun resetStorageAfterKeyLoss() {
        viewModelScope.launch {
            financeRepository.clearAllDataAuthenticated()
            _uiState.value = _uiState.value.copy(
                statusMessage = "Storage reset complete. New encryption key generated."
            )
        }
    }

    fun restoreFromBackup(envelopeJson: String, password: String) {
        viewModelScope.launch {
            try {
                val chars = password.toCharArray()
                val preview = try {
                    financeRepository.previewBackup(envelopeJson, chars)
                } finally {
                    chars.fill('\u0000')
                }
                val isKeyLost = _uiState.value.healthReport?.keyLostWithExistingData == true
                financeRepository.applyBackupRestore(preview, recreateKeyIfLost = isKeyLost)
                    .onSuccess {
                        _uiState.value = _uiState.value.copy(
                            statusMessage = "Backup restored successfully (${preview.metadata.transactionCount} transactions).",
                            errorMessage = null
                        )
                    }
                    .onFailure { e ->
                        _uiState.value = _uiState.value.copy(errorMessage = e.message ?: "Restore failed.")
                    }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = e.message ?: "Failed to decrypt backup.")
            }
        }
    }

    private fun startLockoutTicker() {
        viewModelScope.launch {
            while (_uiState.value.lockoutRemainingSeconds > 0L) {
                delay(1000L)
                val next = (_uiState.value.lockoutRemainingSeconds - 1L).coerceAtLeast(0L)
                _uiState.value = _uiState.value.copy(
                    lockoutRemainingSeconds = next,
                    errorMessage = if (next > 0L) "Locked temporarily. Try again in ${next}s." else null
                )
            }
        }
    }
}
