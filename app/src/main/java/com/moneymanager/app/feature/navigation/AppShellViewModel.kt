package com.moneymanager.app.feature.navigation

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneymanager.app.core.data.AutoBackupCoordinator
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.device.LocalNotificationHelper
import com.moneymanager.app.core.device.ProfilePhotoHelper
import com.moneymanager.app.core.device.SafBackupFolderHelper
import com.moneymanager.app.core.model.ActiveUserSession
import com.moneymanager.app.core.model.AppSettings
import com.moneymanager.app.core.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AppShellUiState(
    val activeUser: ActiveUserSession? = null,
    val activeAccountCount: Int = 0,
    val totalTransactions: Int = 0,
    val pendingReminderCount: Int = 0,
    val settings: AppSettings = AppSettings(),
    val showRestorePrompt: Boolean = false,
    val showAutoBackupSetupPrompt: Boolean = false
)

@HiltViewModel
class AppShellViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val financeRepository: FinanceRepository,
    private val autoBackupCoordinator: AutoBackupCoordinator
) : ViewModel() {

    private val hasCheckedBackupFolder = MutableStateFlow(false)
    private val hasLocalBackupFile = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            financeRepository.activeUser.collect { user ->
                if (user != null) {
                    val found = SafBackupFolderHelper.findAllLocalBackupFilesBestEffort(appContext).isNotEmpty()
                    hasLocalBackupFile.value = found
                    hasCheckedBackupFolder.value = true
                } else {
                    hasCheckedBackupFolder.value = false
                    hasLocalBackupFile.value = false
                }
            }
        }
    }

    val uiState: StateFlow<AppShellUiState> = combine(
        financeRepository.activeUser,
        financeRepository.snapshot,
        financeRepository.settingsOnly,
        financeRepository.autoBackupConfig,
        financeRepository.paymentReminders,
        hasCheckedBackupFolder,
        hasLocalBackupFile
    ) { args ->
        val user = args[0] as ActiveUserSession?
        val snapshot = args[1] as com.moneymanager.app.core.model.FinanceSnapshot
        val settingsOnly = args[2] as AppSettings
        val autoBackupCfg = args[3] as com.moneymanager.app.core.model.AutoBackupConfig
        @Suppress("UNCHECKED_CAST")
        val reminders = args[4] as List<com.moneymanager.app.core.model.PaymentReminder>
        val checkedFolder = args[5] as Boolean
        val foundBackupFile = args[6] as Boolean

        val hasData = snapshot.accounts.isNotEmpty() ||
            snapshot.transactions.isNotEmpty() ||
            snapshot.friendLoans.isNotEmpty()
        val looksEmpty = snapshot.isLoaded && !hasData
        // Only prompt to manually upload a backup AFTER checking internally and confirming NO backup file exists.
        val showRestore = looksEmpty && checkedFolder && !foundBackupFile &&
            !autoBackupCfg.dismissedRestorePrompt && !autoBackupCfg.enabled
        val showAutoSetup = snapshot.isLoaded && hasData &&
            !autoBackupCfg.enabled && !autoBackupCfg.dismissedAutoBackupPrompt && !showRestore
        val pendingAlerts = reminders.count { !it.isDone }
        AppShellUiState(
            activeUser = user,
            activeAccountCount = snapshot.accounts.count { it.isActive },
            totalTransactions = snapshot.transactions.size,
            pendingReminderCount = pendingAlerts,
            settings = if (snapshot.isLoaded) snapshot.settings else settingsOnly,
            showRestorePrompt = showRestore,
            showAutoBackupSetupPrompt = showAutoSetup
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppShellUiState()
    )

    fun dismissRestorePrompt() {
        viewModelScope.launch {
            financeRepository.dismissRestorePrompt()
        }
    }

    fun enableDownloadsAutoBackup(password: String, confirmPassword: String) {
        if (password.length < 8 || password != confirmPassword) return
        viewModelScope.launch {
            financeRepository.enableDownloadsAutoBackup(password)
                .onSuccess { autoBackupCoordinator.runNow() }
        }
    }

    fun dismissAutoBackupSetupPrompt() {
        viewModelScope.launch {
            financeRepository.dismissAutoBackupSetupPrompt()
        }
    }

    fun cycleThemeMode() {
        val current = financeRepository.settingsOnly.value.themeMode
        val next = when (current) {
            ThemeMode.SYSTEM -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.SYSTEM
        }
        viewModelScope.launch {
            financeRepository.updateGlobalThemeMode(next)
        }
    }

    fun lockVault() {
        viewModelScope.launch {
            financeRepository.lockCurrentSession()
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
            onResult(result)
        }
    }

    fun removeProfilePhoto() {
        viewModelScope.launch {
            financeRepository.updateSettings { it.copy(profilePhotoBase64 = null) }
        }
    }

    fun updateProfile(newName: String, newPhone: String, currentPassword: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val pwd = currentPassword.toCharArray()
            val res = try {
                financeRepository.updateUserProfile(newName, newPhone, pwd).map { Unit }
            } finally {
                pwd.fill('\u0000')
            }
            onResult(res)
        }
    }

    fun logout() {
        viewModelScope.launch {
            autoBackupCoordinator.flushIfPending()
            LocalNotificationHelper.cancelAllNotifications(appContext)
            financeRepository.logout()
        }
    }
}
