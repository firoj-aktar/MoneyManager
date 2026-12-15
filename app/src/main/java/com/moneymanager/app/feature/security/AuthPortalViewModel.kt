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

data class AuthPortalUiState(
    val isInitializing: Boolean = true,
    val isAuthenticated: Boolean = false,
    val isQuickLocked: Boolean = false,
    val quickPinEnabled: Boolean = false,
    val quickBiometricEnabled: Boolean = false,
    val quickEnteredPin: String = "",
    val quickLockoutSeconds: Long = 0L,
    val quickErrorMessage: String? = null,
    val isBusy: Boolean = false,
    val selectedTab: Int = 0, // 0 = Sign In, 1 = Create Account
    val displayName: String = "",
    val phoneInput: String = "",
    val passwordInput: String = "",
    val confirmPasswordInput: String = "",
    val migrateLegacyData: Boolean = false,
    val hasLegacyData: Boolean = false,
    val biometricQuickUnlockAvailable: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val healthReport: StorageHealthReport? = null
)

@HiltViewModel
class AuthPortalViewModel @Inject constructor(
    private val financeRepository: FinanceRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthPortalUiState())
    val uiState: StateFlow<AuthPortalUiState> = _uiState.asStateFlow()

    val settingsFlow = financeRepository.settingsOnly

    init {
        observeSession()
        initialize()
    }

    private fun observeSession() {
        viewModelScope.launch {
            financeRepository.isAuthenticated.collect { authed ->
                _uiState.value = _uiState.value.copy(
                    isAuthenticated = authed,
                    passwordInput = "",
                    confirmPasswordInput = "",
                    phoneInput = if (!authed && _uiState.value.isAuthenticated) "" else _uiState.value.phoneInput,
                    displayName = if (!authed && _uiState.value.isAuthenticated) "" else _uiState.value.displayName
                )
            }
        }
        viewModelScope.launch {
            financeRepository.isQuickLocked.collect { locked ->
                _uiState.value = _uiState.value.copy(
                    isQuickLocked = locked,
                    quickEnteredPin = if (locked) "" else _uiState.value.quickEnteredPin,
                    quickErrorMessage = if (!locked) null else _uiState.value.quickErrorMessage
                )
            }
        }
        viewModelScope.launch {
            financeRepository.activeUser.collect { session ->
                _uiState.value = _uiState.value.copy(
                    quickPinEnabled = session?.quickPinEnabled == true,
                    quickBiometricEnabled = session?.biometricEnabled == true
                )
            }
        }
        viewModelScope.launch {
            financeRepository.biometricQuickUnlockAvailable.collect { available ->
                _uiState.value = _uiState.value.copy(biometricQuickUnlockAvailable = available)
            }
        }
        viewModelScope.launch {
            financeRepository.hasLegacyData.collect { hasLegacy ->
                _uiState.value = _uiState.value.copy(hasLegacyData = hasLegacy)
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
            val authed = financeRepository.isAuthenticated.value
            val quickLocked = financeRepository.isQuickLocked.value
            val session = financeRepository.activeUser.value
            val lockout = if (authed && quickLocked && session?.quickPinEnabled == true) {
                runCatching { financeRepository.remainingLockoutSeconds() }.getOrDefault(0L)
            } else 0L

            _uiState.value = _uiState.value.copy(
                isInitializing = false,
                isAuthenticated = authed,
                isQuickLocked = quickLocked,
                quickPinEnabled = session?.quickPinEnabled == true,
                quickBiometricEnabled = session?.biometricEnabled == true,
                quickLockoutSeconds = lockout,
                hasLegacyData = financeRepository.hasLegacyData.value,
                biometricQuickUnlockAvailable = financeRepository.biometricQuickUnlockAvailable.value,
                healthReport = report
            )
            if (lockout > 0L) {
                startQuickLockoutTicker()
            }
        }
    }

    fun selectTab(tab: Int) {
        _uiState.value = _uiState.value.copy(
            selectedTab = tab,
            errorMessage = null,
            statusMessage = null,
            passwordInput = "",
            confirmPasswordInput = ""
        )
    }

    fun onNameChange(value: String) {
        _uiState.value = _uiState.value.copy(displayName = value, errorMessage = null)
    }

    fun onPhoneChange(value: String) {
        val filtered = value.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }.take(20)
        _uiState.value = _uiState.value.copy(phoneInput = filtered, errorMessage = null)
    }

    fun onPasswordChange(value: String) {
        _uiState.value = _uiState.value.copy(passwordInput = value, errorMessage = null)
    }

    fun onConfirmPasswordChange(value: String) {
        _uiState.value = _uiState.value.copy(confirmPasswordInput = value, errorMessage = null)
    }

    fun onMigrateLegacyToggle(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(migrateLegacyData = enabled)
    }

    fun signIn() {
        val state = _uiState.value
        if (state.isBusy) return
        if (state.phoneInput.isBlank() || state.passwordInput.isBlank()) {
            _uiState.value = state.copy(errorMessage = "Enter your mobile number and password.")
            return
        }
        _uiState.value = state.copy(isBusy = true, errorMessage = null)
        viewModelScope.launch {
            val pwd = state.passwordInput.toCharArray()
            val result = try {
                financeRepository.loginWithPhone(state.phoneInput, pwd)
            } finally {
                pwd.fill('\u0000')
            }
            result.onSuccess {
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    isAuthenticated = true,
                    isQuickLocked = false,
                    passwordInput = "",
                    confirmPasswordInput = "",
                    errorMessage = null
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    passwordInput = "",
                    errorMessage = err.message ?: "Invalid mobile number or password."
                )
            }
        }
    }

    fun register() {
        val state = _uiState.value
        if (state.isBusy) return
        if (state.displayName.isBlank()) {
            _uiState.value = state.copy(errorMessage = "Please enter your name.")
            return
        }
        if (state.passwordInput.length < 6) {
            _uiState.value = state.copy(errorMessage = "Password / passcode must be at least 6 characters.")
            return
        }
        if (state.passwordInput != state.confirmPasswordInput) {
            _uiState.value = state.copy(errorMessage = "Passwords do not match.")
            return
        }
        _uiState.value = state.copy(isBusy = true, errorMessage = null)
        viewModelScope.launch {
            val pwd = state.passwordInput.toCharArray()
            val result = try {
                financeRepository.registerAccount(
                    displayName = state.displayName,
                    rawPhone = state.phoneInput,
                    password = pwd,
                    migrateLegacyDataIfPresent = state.migrateLegacyData
                )
            } finally {
                pwd.fill('\u0000')
            }
            result.onSuccess {
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    isAuthenticated = true,
                    isQuickLocked = false,
                    passwordInput = "",
                    confirmPasswordInput = "",
                    errorMessage = null
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isBusy = false,
                    errorMessage = err.message ?: "Could not create account."
                )
            }
        }
    }

    fun onBiometricAuthenticated() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBusy = true, errorMessage = null)
            financeRepository.unlockWithBiometricSession()
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        isBusy = false,
                        isAuthenticated = true,
                        isQuickLocked = false,
                        errorMessage = null
                    )
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isBusy = false,
                        errorMessage = err.message ?: "Biometric unlock unavailable. Please sign in with your mobile number."
                    )
                }
        }
    }

    // --- 4-Digit Quick PIN & Biometric on Reopen ---

    fun onQuickPinDigit(digit: String) {
        val current = _uiState.value
        if (!current.quickPinEnabled || current.quickLockoutSeconds > 0L) return
        if (current.quickEnteredPin.length >= 4) return
        val next = current.quickEnteredPin + digit
        _uiState.value = current.copy(quickEnteredPin = next, quickErrorMessage = null)
        if (next.length == 4) {
            submitQuickPin(next)
        }
    }

    fun onQuickPinBackspace() {
        val current = _uiState.value
        if (current.quickEnteredPin.isEmpty()) return
        _uiState.value = current.copy(
            quickEnteredPin = current.quickEnteredPin.dropLast(1),
            quickErrorMessage = null
        )
    }

    private fun submitQuickPin(pinStr: String) {
        viewModelScope.launch {
            val chars = pinStr.toCharArray()
            val result = try {
                financeRepository.verifyPin(chars)
            } finally {
                chars.fill('\u0000')
            }
            when (result) {
                PinVerifyResult.Success -> {
                    val stillLocked = financeRepository.isQuickLocked.value
                    val loadErr = financeRepository.snapshotLoadError.value
                    _uiState.value = _uiState.value.copy(
                        isQuickLocked = stillLocked,
                        quickEnteredPin = "",
                        quickErrorMessage = if (stillLocked) loadErr ?: "Could not load your vault. Please try again." else null,
                        quickLockoutSeconds = 0L
                    )
                }
                is PinVerifyResult.InvalidPin -> {
                    val msg = if (result.lockoutSeconds > 0L) {
                        "Too many incorrect attempts. Try again in ${result.lockoutSeconds}s."
                    } else {
                        "Incorrect PIN. ${result.remainingAttemptsBeforeDelay} attempt(s) before cooldown."
                    }
                    _uiState.value = _uiState.value.copy(
                        quickEnteredPin = "",
                        quickErrorMessage = msg,
                        quickLockoutSeconds = result.lockoutSeconds
                    )
                    if (result.lockoutSeconds > 0L) {
                        startQuickLockoutTicker()
                    }
                }
                is PinVerifyResult.LockedOut -> {
                    _uiState.value = _uiState.value.copy(
                        quickEnteredPin = "",
                        quickErrorMessage = "Locked temporarily. Try again in ${result.remainingSeconds}s.",
                        quickLockoutSeconds = result.remainingSeconds
                    )
                    startQuickLockoutTicker()
                }
                PinVerifyResult.PinNotConfigured -> {
                    _uiState.value = _uiState.value.copy(isQuickLocked = false)
                }
            }
        }
    }

    fun onQuickBiometricSuccess() {
        viewModelScope.launch {
            financeRepository.unlockQuickSessionWithBiometric()
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        isQuickLocked = false,
                        quickEnteredPin = "",
                        quickErrorMessage = null
                    )
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        quickErrorMessage = err.message ?: "Biometric unlock failed."
                    )
                }
        }
    }

    fun onSignOutFromQuickLock() {
        viewModelScope.launch {
            financeRepository.logout()
            _uiState.value = _uiState.value.copy(
                isAuthenticated = false,
                isQuickLocked = false,
                quickEnteredPin = "",
                quickErrorMessage = null,
                errorMessage = null
            )
        }
    }

    private fun startQuickLockoutTicker() {
        viewModelScope.launch {
            while (_uiState.value.quickLockoutSeconds > 0L) {
                delay(1000L)
                val next = (_uiState.value.quickLockoutSeconds - 1L).coerceAtLeast(0L)
                _uiState.value = _uiState.value.copy(
                    quickLockoutSeconds = next,
                    quickErrorMessage = if (next > 0L) "Locked temporarily. Try again in ${next}s." else null
                )
            }
        }
    }

    fun cycleThemeMode() {
        val current = financeRepository.settingsOnly.value.themeMode
        val next = when (current) {
            com.moneymanager.app.core.model.ThemeMode.SYSTEM -> com.moneymanager.app.core.model.ThemeMode.LIGHT
            com.moneymanager.app.core.model.ThemeMode.LIGHT -> com.moneymanager.app.core.model.ThemeMode.DARK
            com.moneymanager.app.core.model.ThemeMode.DARK -> com.moneymanager.app.core.model.ThemeMode.SYSTEM
        }
        viewModelScope.launch {
            financeRepository.updateGlobalThemeMode(next)
        }
    }

    fun recoverAllBackups() {
        viewModelScope.launch {
            val count = financeRepository.recoverAllRecoverable()
            _uiState.value = _uiState.value.copy(
                statusMessage = if (count > 0) "Recovered $count file(s) from backups." else "No recoverable backups available."
            )
        }
    }

    fun resetStorageAfterKeyLoss() {
        viewModelScope.launch {
            financeRepository.clearAllDataAuthenticated()
            _uiState.value = _uiState.value.copy(
                statusMessage = "Storage reset complete. You can now create a new account."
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
                financeRepository.applyBackupRestore(preview, recreateKeyIfLost = true)
                    .onSuccess {
                        _uiState.value = _uiState.value.copy(
                            statusMessage = "Backup restored (${preview.metadata.transactionCount} transactions).",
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
}
