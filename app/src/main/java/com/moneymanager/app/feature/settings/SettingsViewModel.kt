package com.moneymanager.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.ActiveUserSession
import com.moneymanager.app.core.model.AppSettings
import com.moneymanager.app.core.model.AutoLockTimeout
import com.moneymanager.app.core.model.Category
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DateFormatPreference
import com.moneymanager.app.core.model.ThemeMode
import com.moneymanager.app.core.model.TransactionType
import com.moneymanager.app.core.security.PinVerifyResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val activeUser: ActiveUserSession? = null,
    val settings: AppSettings = AppSettings(),
    val pinEnabled: Boolean = false,
    val accounts: List<Account> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val feedbackMessage: String? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val financeRepository: FinanceRepository
) : ViewModel() {

    private val _feedback = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        financeRepository.snapshot,
        financeRepository.activeUser,
        financeRepository.pinEnabled,
        _feedback
    ) { snapshot, activeUser, pinEnabled, feedback ->
        SettingsUiState(
            activeUser = activeUser,
            settings = snapshot.settings,
            pinEnabled = pinEnabled,
            accounts = snapshot.accounts.filter { it.isActive },
            expenseCategories = snapshot.categories.filter { it.type == TransactionType.EXPENSE },
            feedbackMessage = feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun setTheme(mode: ThemeMode) = updateSetting { it.copy(themeMode = mode) }
    fun setCurrency(code: CurrencyCode) = updateSetting { it.copy(currency = code) }
    fun setDateFormat(pref: DateFormatPreference) = updateSetting { it.copy(dateFormat = pref) }
    fun setAutoLock(timeout: AutoLockTimeout) = updateSetting { it.copy(autoLockTimeout = timeout) }
    fun setBiometric(enabled: Boolean) {
        viewModelScope.launch {
            financeRepository.setAccountBiometricEnabled(enabled)
                .onSuccess {
                    _feedback.value = if (enabled) "Biometric quick unlock enabled for your account." else "Biometric quick unlock disabled."
                }
                .onFailure { _feedback.value = it.message ?: "Failed to update biometric setting." }
        }
    }
    fun setHideBalanceOnLaunch(enabled: Boolean) = updateSetting { it.copy(hideBalanceOnLaunch = enabled) }
    fun setScreenCaptureProtection(enabled: Boolean) = updateSetting { it.copy(screenCaptureProtection = enabled) }
    fun setDefaultAccount(accountId: String?) = updateSetting { it.copy(defaultAccountId = accountId) }
    fun setDefaultExpenseCategory(categoryId: String?) = updateSetting { it.copy(defaultExpenseCategoryId = categoryId) }

    fun setupOrChangePin(newPin: String, confirmPin: String) {
        if (newPin.length !in 4..6 || !newPin.all { it.isDigit() }) {
            _feedback.value = "PIN must be 4 to 6 numeric digits."
            return
        }
        if (newPin != confirmPin) {
            _feedback.value = "PIN confirmation does not match."
            return
        }
        viewModelScope.launch {
            val chars = newPin.toCharArray()
            try {
                financeRepository.setupPin(chars)
                    .onSuccess { _feedback.value = "App PIN configured securely." }
                    .onFailure { _feedback.value = it.message ?: "Failed to save PIN." }
            } finally {
                chars.fill('\u0000')
            }
        }
    }

    fun disablePin(currentPin: String) {
        viewModelScope.launch {
            val chars = currentPin.toCharArray()
            val verify = try {
                financeRepository.verifyPinWithoutUnlockChange(chars)
            } finally {
                chars.fill('\u0000')
            }
            if (verify is PinVerifyResult.Success) {
                financeRepository.disablePin()
                    .onSuccess { _feedback.value = "App lock disabled." }
            } else {
                _feedback.value = "Incorrect current PIN."
            }
        }
    }

    fun changePassword(currentPassword: String, newPassword: String, confirmPassword: String) {
        if (newPassword.length < 6) {
            _feedback.value = "New password / passcode must be at least 6 characters."
            return
        }
        if (newPassword != confirmPassword) {
            _feedback.value = "New password confirmation does not match."
            return
        }
        viewModelScope.launch {
            val cur = currentPassword.toCharArray()
            val nxt = newPassword.toCharArray()
            try {
                financeRepository.changeAccountPassword(cur, nxt)
                    .onSuccess { _feedback.value = "Account password updated securely." }
                    .onFailure { _feedback.value = it.message ?: "Failed to change password." }
            } finally {
                cur.fill('\u0000')
                nxt.fill('\u0000')
            }
        }
    }

    fun lockNow() {
        viewModelScope.launch {
            financeRepository.lockCurrentSession()
        }
    }

    fun logout() {
        viewModelScope.launch {
            financeRepository.logout()
        }
    }

    fun clearAllData(currentPassword: String) {
        viewModelScope.launch {
            val chars = currentPassword.toCharArray()
            val verified = try {
                financeRepository.verifyCurrentAccountPassword(chars)
            } finally {
                chars.fill('\u0000')
            }
            if (!verified) {
                _feedback.value = "Incorrect password. Account data was NOT deleted."
                return@launch
            }
            financeRepository.clearAllDataAuthenticated()
                .onSuccess { _feedback.value = "All data in this account was erased cleanly. Other accounts are unaffected." }
                .onFailure { _feedback.value = it.message ?: "Failed to erase account data." }
        }
    }

    fun consumeFeedback() {
        _feedback.value = null
    }

    private fun updateSetting(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            financeRepository.updateSettings(transform)
                .onFailure { _feedback.value = it.message ?: "Failed to update setting." }
        }
    }
}
