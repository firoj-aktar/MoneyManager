package com.moneymanager.app.feature.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.designsystem.BankAccountFormInput
import com.moneymanager.app.core.domain.AccountReportRow
import com.moneymanager.app.core.domain.CashDenominationCalculator
import com.moneymanager.app.core.domain.CashDenominationInventorySummary
import com.moneymanager.app.core.domain.FinancialCalculator
import com.moneymanager.app.core.model.AppSettings
import com.moneymanager.app.core.model.AccountType
import com.moneymanager.app.core.model.CashDenominationBreakdown
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AccountsUiState(
    val rows: List<AccountReportRow> = emptyList(),
    val cashInventoriesByAccount: Map<String, CashDenominationInventorySummary> = emptyMap(),
    val totalActiveBalanceMinorUnits: Long = 0L,
    val settings: AppSettings = AppSettings(),
    val balanceMasked: Boolean = false,
    val hiddenAccountIds: Set<String> = emptySet(),
    val feedbackMessage: String? = null
)

@HiltViewModel
class AccountsViewModel @Inject constructor(
    private val financeRepository: FinanceRepository
) : ViewModel() {

    private val _feedback = MutableStateFlow<String?>(null)

    val uiState: StateFlow<AccountsUiState> = combine(
        financeRepository.snapshot,
        financeRepository.privacyMasked,
        _feedback
    ) { snapshot, masked, feedback ->
        val rows = FinancialCalculator.calculateAccountReport(
            snapshot.accounts,
            snapshot.transactions,
            snapshot.friendLoans,
            snapshot.messData.payments
        )
        val cashInventoriesByAccount = snapshot.accounts
            .filter { it.accountType == AccountType.CASH }
            .associate { account ->
                account.accountId to CashDenominationCalculator.calculateAccountInventory(
                    accountId = account.accountId,
                    openingBalanceMinorUnits = account.openingBalanceMinorUnits,
                    transactions = snapshot.transactions
                )
            }
        AccountsUiState(
            rows = rows,
            cashInventoriesByAccount = cashInventoriesByAccount,
            totalActiveBalanceMinorUnits = FinancialCalculator.calculateTotalActiveBalance(
                snapshot.accounts,
                snapshot.transactions,
                snapshot.friendLoans,
                snapshot.messData.payments
            ),
            settings = snapshot.settings,
            balanceMasked = masked,
            hiddenAccountIds = snapshot.settings.hiddenAccountIds.toSet(),
            feedbackMessage = feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AccountsUiState()
    )

    fun saveAccountForm(input: BankAccountFormInput) {
        val openingMinor = if (input.openingBalanceInput.isBlank()) 0L
        else MoneyFormatter.parseToMinorUnits(input.openingBalanceInput)
        if (openingMinor == null) {
            _feedback.value = "Enter a valid added money amount."
            return
        }
        val autoAmountMinor = if (input.autoDepositEnabled) {
            MoneyFormatter.parseToMinorUnits(input.autoMonthlyAmountInput)
        } else null
        val autoDay = if (input.autoDepositEnabled) {
            input.autoMonthlyDayInput.toIntOrNull()
        } else null
        if (input.autoDepositEnabled && (autoAmountMinor == null || autoAmountMinor <= 0L)) {
            _feedback.value = "Enter a valid auto monthly amount."
            return
        }
        if (input.autoDepositEnabled && (autoDay == null || autoDay !in 1..28)) {
            _feedback.value = "Auto-add day must be between 1 and 28."
            return
        }
        viewModelScope.launch {
            val result = if (input.existingId == null) {
                financeRepository.createAccount(
                    name = input.name,
                    type = input.type,
                    openingBalanceMinorUnits = openingMinor,
                    color = input.color,
                    icon = input.icon,
                    bankCode = input.bankCode,
                    autoDepositEnabled = input.autoDepositEnabled,
                    autoMonthlyDepositMinorUnits = autoAmountMinor,
                    autoMonthlyDepositDay = autoDay,
                    includeInTotal = input.includeInTotal
                )
            } else {
                financeRepository.updateAccount(
                    accountId = input.existingId,
                    name = input.name,
                    type = input.type,
                    openingBalanceMinorUnits = openingMinor,
                    color = input.color,
                    icon = input.icon,
                    bankCode = input.bankCode,
                    autoDepositEnabled = input.autoDepositEnabled,
                    autoMonthlyDepositMinorUnits = autoAmountMinor,
                    autoMonthlyDepositDay = autoDay,
                    includeInTotal = input.includeInTotal
                )
            }
            result.onSuccess {
                _feedback.value = if (input.existingId == null) "Account created." else "Account updated."
            }.onFailure {
                _feedback.value = it.message ?: "Failed to save account."
            }
        }
    }

    fun addManualAmount(
        accountId: String,
        amountInput: String,
        note: String,
        cashBreakdown: CashDenominationBreakdown? = null
    ) {
        val minor = MoneyFormatter.parseToMinorUnits(amountInput)
        if (minor == null || minor <= 0L) {
            _feedback.value = "Enter an amount greater than zero."
            return
        }
        viewModelScope.launch {
            financeRepository.addManualAmountToAccount(
                accountId = accountId,
                amountMinorUnits = minor,
                note = note,
                cashDenominationBreakdown = cashBreakdown
            )
                .onSuccess { _feedback.value = "Amount added & timestamp saved." }
                .onFailure { _feedback.value = it.message ?: "Failed to add amount." }
        }
    }

    fun quickTransfer(sourceId: String, destId: String, amountInput: String, note: String) {
        val minor = MoneyFormatter.parseToMinorUnits(amountInput)
        if (minor == null || minor <= 0L) {
            _feedback.value = "Enter a valid transfer amount."
            return
        }
        viewModelScope.launch {
            financeRepository.transferBetweenAccounts(sourceId, destId, minor, note)
                .onSuccess { _feedback.value = "Transfer completed & timestamp saved." }
                .onFailure { _feedback.value = it.message ?: "Transfer failed." }
        }
    }

    fun toggleTotalVisibility() {
        financeRepository.togglePrivacyMask()
    }

    fun toggleAccountVisibility(accountId: String) {
        viewModelScope.launch {
            financeRepository.toggleAccountBalanceVisibility(accountId)
        }
    }

    fun setArchived(accountId: String, archived: Boolean) {
        viewModelScope.launch {
            financeRepository.setAccountArchived(accountId, archived)
                .onSuccess {
                    _feedback.value = if (archived) "Bank / account deactivated (history preserved)." else "Bank / account activated."
                }
                .onFailure { _feedback.value = it.message }
        }
    }

    fun linkedRecordCount(accountId: String): Int =
        financeRepository.countLinkedRecordsForAccount(accountId)

    fun resetAddedMoney(accountId: String) {
        viewModelScope.launch {
            financeRepository.resetAccountOpeningBalance(accountId)
                .onSuccess { _feedback.value = "Added money reset to 0." }
                .onFailure { _feedback.value = it.message ?: "Failed to reset added money." }
        }
    }

    fun deleteAccount(accountId: String) {
        viewModelScope.launch {
            financeRepository.deleteAccount(accountId)
                .onSuccess { _feedback.value = "Account deleted permanently." }
                .onFailure { _feedback.value = it.message ?: "Could not delete account." }
        }
    }

    fun consumeFeedback() {
        _feedback.value = null
    }
}
