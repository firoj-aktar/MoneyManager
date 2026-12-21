package com.moneymanager.app.feature.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.data.PaymentReminderWorker
import com.moneymanager.app.core.device.ProfilePhotoHelper
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.ActiveUserSession
import com.moneymanager.app.core.model.AppLanguage
import com.moneymanager.app.core.model.AppSettings
import com.moneymanager.app.core.model.AutoLockTimeout
import com.moneymanager.app.core.model.Category
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DateFormatPreference
import com.moneymanager.app.core.model.ThemeMode
import com.moneymanager.app.core.model.TransactionType
import com.moneymanager.app.core.security.PinVerifyResult
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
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
    @ApplicationContext private val appContext: Context,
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
    fun setLanguage(language: AppLanguage) = updateSetting { it.copy(language = language) }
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
    fun setHideBanksByDefault(enabled: Boolean) {
        viewModelScope.launch {
            financeRepository.updateDefaultBankAmountsHidden(enabled)
                .onFailure { _feedback.value = it.message ?: "Failed to update bank visibility default." }
        }
    }
    fun setHideIncomeByDefault(enabled: Boolean) = updateSetting { it.copy(hideIncomeByDefault = enabled) }
    fun setHideExpenseByDefault(enabled: Boolean) = updateSetting { it.copy(hideExpenseByDefault = enabled) }
    fun setHideSavingsByDefault(enabled: Boolean) = updateSetting { it.copy(hideSavingsByDefault = enabled) }
    fun setHideExpenseHistoryByDefault(enabled: Boolean) {
        viewModelScope.launch {
            financeRepository.updateDefaultTransactionHistoryHidden(TransactionType.EXPENSE, enabled)
                .onFailure { _feedback.value = it.message ?: "Failed to update expense history default." }
        }
    }
    fun setHideIncomeHistoryByDefault(enabled: Boolean) {
        viewModelScope.launch {
            financeRepository.updateDefaultTransactionHistoryHidden(TransactionType.INCOME, enabled)
                .onFailure { _feedback.value = it.message ?: "Failed to update income history default." }
        }
    }
    fun setHideTransferHistoryByDefault(enabled: Boolean) {
        viewModelScope.launch {
            financeRepository.updateDefaultTransactionHistoryHidden(TransactionType.TRANSFER, enabled)
                .onFailure { _feedback.value = it.message ?: "Failed to update transfer history default." }
        }
    }
    fun setHideBudgetsByDefault(enabled: Boolean) = updateSetting { it.copy(hideBudgetsByDefault = enabled) }
    fun setHideReportsByDefault(enabled: Boolean) = updateSetting { it.copy(hideReportsByDefault = enabled) }
    fun setHideGoalsByDefault(enabled: Boolean) = updateSetting { it.copy(hideGoalsByDefault = enabled) }
    fun setHideRecurringByDefault(enabled: Boolean) = updateSetting { it.copy(hideRecurringByDefault = enabled) }
    fun setHideFriendsByDefault(enabled: Boolean) {
        viewModelScope.launch {
            financeRepository.updateDefaultFriendsHidden(enabled)
                .onFailure { _feedback.value = it.message ?: "Failed to update Lent & Borrow visibility default." }
        }
    }
    fun setHideMessByDefault(enabled: Boolean) = updateSetting { it.copy(hideMessByDefault = enabled) }
    fun setScreenCaptureProtection(enabled: Boolean) = updateSetting { it.copy(screenCaptureProtection = enabled) }
    fun setDefaultAccount(accountId: String?) = updateSetting { it.copy(defaultAccountId = accountId) }
    fun setDefaultExpenseCategory(categoryId: String?) = updateSetting { it.copy(defaultExpenseCategoryId = categoryId) }

    fun setDailyExpenseReminder(enabled: Boolean, timeHHmm: String) {
        val normalizedTime = PaymentReminderWorker.normalizeHHmm(timeHHmm) ?: "20:00"
        viewModelScope.launch {
            financeRepository.updateSettings {
                it.copy(
                    dailyExpenseReminderEnabled = enabled,
                    dailyExpenseReminderTime = normalizedTime
                )
            }.onSuccess {
                PaymentReminderWorker.scheduleDailyExpenseReminder(appContext, enabled, normalizedTime)
                _feedback.value = if (enabled) {
                    "Daily expense reminder set for ${PaymentReminderWorker.formatTime12h(normalizedTime)}."
                } else {
                    "Daily expense reminder turned off."
                }
            }.onFailure {
                _feedback.value = it.message ?: "Failed to update daily reminder."
            }
        }
    }

    fun saveProfilePhoto(uri: Uri, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val result = ProfilePhotoHelper.loadAndEncodeAvatar(appContext, uri).fold(
                onSuccess = { b64 ->
                    financeRepository.updateSettings { it.copy(profilePhotoBase64 = b64) }.map { Unit }
                },
                onFailure = { Result.failure(it) }
            )
            result.onSuccess {
                _feedback.value = "Profile photo updated!"
            }.onFailure {
                _feedback.value = it.message ?: "Could not save selected image."
            }
            onResult(result)
        }
    }

    fun removeProfilePhoto() {
        viewModelScope.launch {
            financeRepository.updateSettings { it.copy(profilePhotoBase64 = null) }
                .onSuccess { _feedback.value = "Profile photo removed." }
                .onFailure { _feedback.value = it.message ?: "Failed to remove photo." }
        }
    }

    fun updateProfile(newName: String, newPhone: String, currentPassword: String) {
        if (newName.isBlank()) {
            _feedback.value = "Please enter your name."
            return
        }
        if (currentPassword.isBlank()) {
            _feedback.value = "Enter your current password to save profile changes."
            return
        }
        viewModelScope.launch {
            val pwd = currentPassword.toCharArray()
            try {
                financeRepository.updateUserProfile(newName, newPhone, pwd)
                    .onSuccess {
                        _feedback.value = "Profile updated! Name & mobile number saved securely."
                    }
                    .onFailure {
                        _feedback.value = it.message ?: "Failed to update profile."
                    }
            } finally {
                pwd.fill('\u0000')
            }
        }
    }

    fun setupOrChangePin(newPin: String, confirmPin: String) {
        if (newPin.length != 4 || !newPin.all { it.isDigit() }) {
            _feedback.value = "Quick PIN must be exactly 4 numeric digits."
            return
        }
        if (newPin != confirmPin) {
            _feedback.value = "4-digit PIN confirmation does not match."
            return
        }
        viewModelScope.launch {
            val chars = newPin.toCharArray()
            try {
                financeRepository.setupPin(chars)
                    .onSuccess { _feedback.value = "4-digit Quick PIN enabled for reopening." }
                    .onFailure { _feedback.value = it.message ?: "Failed to save Quick PIN." }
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
                    .onSuccess { _feedback.value = "4-digit Quick PIN removed." }
            } else {
                _feedback.value = "Incorrect current 4-digit PIN."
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
