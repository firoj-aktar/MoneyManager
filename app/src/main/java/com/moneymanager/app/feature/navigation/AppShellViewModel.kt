package com.moneymanager.app.feature.navigation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.device.LocalNotificationHelper
import com.moneymanager.app.core.model.ActiveUserSession
import com.moneymanager.app.core.model.AppSettings
import com.moneymanager.app.core.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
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
    val settings: AppSettings = AppSettings(),
    val showRestorePrompt: Boolean = false
)

@HiltViewModel
class AppShellViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val financeRepository: FinanceRepository
) : ViewModel() {

    val uiState: StateFlow<AppShellUiState> = combine(
        financeRepository.activeUser,
        financeRepository.snapshot,
        financeRepository.settingsOnly,
        financeRepository.autoBackupConfig
    ) { user, snapshot, settingsOnly, autoBackupCfg ->
        val looksEmpty = snapshot.isLoaded &&
            snapshot.accounts.isEmpty() &&
            snapshot.transactions.isEmpty() &&
            snapshot.friendLoans.isEmpty()
        AppShellUiState(
            activeUser = user,
            activeAccountCount = snapshot.accounts.count { it.isActive },
            totalTransactions = snapshot.transactions.size,
            settings = if (snapshot.isLoaded) snapshot.settings else settingsOnly,
            showRestorePrompt = looksEmpty && !autoBackupCfg.dismissedRestorePrompt && !autoBackupCfg.enabled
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

    fun logout() {
        viewModelScope.launch {
            LocalNotificationHelper.cancelAllNotifications(appContext)
            financeRepository.logout()
        }
    }
}
