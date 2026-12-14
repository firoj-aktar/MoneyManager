package com.moneymanager.app.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.designsystem.BankAccountFormInput
import com.moneymanager.app.core.domain.CategoryBreakdownItem
import com.moneymanager.app.core.domain.FinancialCalculator
import com.moneymanager.app.core.domain.MonthlyCashFlowRow
import com.moneymanager.app.core.domain.PeriodSummary
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.AccountType
import com.moneymanager.app.core.model.AppSettings
import com.moneymanager.app.core.model.Category
import com.moneymanager.app.core.model.PendingRecurringOccurrence
import com.moneymanager.app.core.model.ThemeMode
import com.moneymanager.app.core.model.TimeFilter
import com.moneymanager.app.core.model.Transaction
import com.moneymanager.app.core.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class DashboardUiState(
    val isLoaded: Boolean = false,
    val totalActiveBalanceMinorUnits: Long = 0L,
    val totalBanksBalanceMinorUnits: Long = 0L,
    val totalCashBalanceMinorUnits: Long = 0L,
    val accountCount: Int = 0,
    val activeFilter: TimeFilter = TimeFilter.THIS_MONTH,
    val customStartDate: LocalDate? = null,
    val customEndDate: LocalDate? = null,
    val summary: PeriodSummary = PeriodSummary(0L, 0L, 0L, BigDecimal.ZERO, 0),
    val monthlyTrend: List<MonthlyCashFlowRow> = emptyList(),
    val categoryBreakdown: List<CategoryBreakdownItem> = emptyList(),
    val recentTransactions: List<Transaction> = emptyList(),
    val pendingRecurring: List<PendingRecurringOccurrence> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val balanceMasked: Boolean = false,
    val hiddenAccountIds: Set<String> = emptySet(),
    val activeUserName: String = "",
    val feedbackMessage: String? = null
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val financeRepository: FinanceRepository
) : ViewModel() {

    private val _selectedFilter = MutableStateFlow(TimeFilter.THIS_MONTH)
    private val _customRange = MutableStateFlow<Pair<LocalDate?, LocalDate?>>(null to null)
    private val _feedback = MutableStateFlow<String?>(null)

    val uiState: StateFlow<DashboardUiState> = combine(
        financeRepository.snapshot,
        financeRepository.privacyMasked,
        financeRepository.activeUser,
        _selectedFilter,
        _customRange,
        _feedback
    ) { args ->
        val snapshot = args[0] as com.moneymanager.app.core.model.FinanceSnapshot
        val masked = args[1] as Boolean
        val activeUser = args[2] as com.moneymanager.app.core.model.ActiveUserSession?
        val filter = args[3] as TimeFilter
        @Suppress("UNCHECKED_CAST")
        val customRange = args[4] as Pair<LocalDate?, LocalDate?>
        val feedback = args[5] as String?

        val (startDate, endDate) = FinancialCalculator.calculateDateRange(
            filter = filter,
            today = LocalDate.now(),
            customStart = customRange.first,
            customEnd = customRange.second
        )
        val filteredTx = FinancialCalculator.filterByDateRange(snapshot.transactions, startDate, endDate)
        val summary = FinancialCalculator.calculatePeriodSummary(
            transactions = snapshot.transactions,
            startDate = startDate,
            endDate = endDate,
            includePreviousComparison = true
        )
        val trend = FinancialCalculator.calculateLastNMonthsTrend(
            transactions = snapshot.transactions,
            endYearMonth = YearMonth.now(),
            monthCount = 6
        )
        val breakdown = FinancialCalculator.calculateCategoryBreakdown(
            transactions = filteredTx,
            categories = snapshot.categories,
            type = TransactionType.EXPENSE
        )
        val activeAccounts = snapshot.accounts.filter { it.isActive }
        val totalBalance = FinancialCalculator.calculateTotalActiveBalance(
            snapshot.accounts,
            snapshot.transactions
        )
        val banksTotal = activeAccounts
            .filter { it.accountType != AccountType.CASH }
            .fold(0L) { acc, a -> FinancialCalculator.safeAdd(acc, a.currentBalanceMinorUnits) }
        val cashTotal = activeAccounts
            .filter { it.accountType == AccountType.CASH }
            .fold(0L) { acc, a -> FinancialCalculator.safeAdd(acc, a.currentBalanceMinorUnits) }

        DashboardUiState(
            isLoaded = snapshot.isLoaded,
            totalActiveBalanceMinorUnits = totalBalance,
            totalBanksBalanceMinorUnits = banksTotal,
            totalCashBalanceMinorUnits = cashTotal,
            accountCount = activeAccounts.size,
            activeFilter = filter,
            customStartDate = startDate,
            customEndDate = endDate,
            summary = summary,
            monthlyTrend = trend,
            categoryBreakdown = breakdown,
            recentTransactions = snapshot.transactions.take(8),
            pendingRecurring = snapshot.pendingRecurring,
            accounts = snapshot.accounts,
            categories = snapshot.categories,
            settings = snapshot.settings,
            balanceMasked = masked,
            hiddenAccountIds = snapshot.settings.hiddenAccountIds.toSet(),
            activeUserName = activeUser?.displayName.orEmpty(),
            feedbackMessage = feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState()
    )

    fun selectFilter(filter: TimeFilter) {
        _selectedFilter.value = filter
    }

    fun setCustomDateRange(start: LocalDate, end: LocalDate) {
        _customRange.value = start to end
        _selectedFilter.value = TimeFilter.CUSTOM
    }

    fun togglePrivacyMask() {
        financeRepository.togglePrivacyMask()
    }

    fun toggleAccountVisibility(accountId: String) {
        viewModelScope.launch {
            financeRepository.toggleAccountBalanceVisibility(accountId)
        }
    }

    fun saveBankOrCashAccount(input: BankAccountFormInput) {
        val openingMinor = if (input.openingBalanceInput.isBlank()) 0L
        else MoneyFormatter.parseToMinorUnits(input.openingBalanceInput)
        if (openingMinor == null) {
            _feedback.value = "Enter a valid amount."
            return
        }
        val autoAmountMinor = if (input.autoDepositEnabled) {
            MoneyFormatter.parseToMinorUnits(input.autoMonthlyAmountInput)
        } else null
        val autoDay = if (input.autoDepositEnabled) {
            input.autoMonthlyDayInput.toIntOrNull()
        } else null
        if (input.autoDepositEnabled && (autoAmountMinor == null || autoAmountMinor <= 0L)) {
            _feedback.value = "Enter a valid monthly auto-add amount."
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
                    autoMonthlyDepositDay = autoDay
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
                    autoMonthlyDepositDay = autoDay
                )
            }
            result.onSuccess {
                _feedback.value = if (input.existingId == null) "${input.name} added." else "${input.name} updated."
            }.onFailure {
                _feedback.value = it.message ?: "Failed to save account."
            }
        }
    }

    fun addManualAmount(accountId: String, amountInput: String, note: String) {
        val minor = MoneyFormatter.parseToMinorUnits(amountInput)
        if (minor == null || minor <= 0L) {
            _feedback.value = "Enter an amount greater than zero."
            return
        }
        viewModelScope.launch {
            financeRepository.addManualAmountToAccount(accountId, minor, note)
                .onSuccess { _feedback.value = "Amount added & timestamp saved." }
                .onFailure { _feedback.value = it.message ?: "Failed to add amount." }
        }
    }

    fun quickTransfer(sourceId: String, destId: String, amountInput: String, note: String) {
        val minor = MoneyFormatter.parseToMinorUnits(amountInput)
        if (minor == null || minor <= 0L) {
            _feedback.value = "Enter a transfer amount greater than zero."
            return
        }
        viewModelScope.launch {
            financeRepository.transferBetweenAccounts(sourceId, destId, minor, note)
                .onSuccess { _feedback.value = "Transfer completed & timestamp saved." }
                .onFailure { _feedback.value = it.message ?: "Transfer failed." }
        }
    }

    fun confirmPendingRecurring(occurrenceKey: String) {
        viewModelScope.launch {
            financeRepository.confirmPendingRecurring(occurrenceKey)
        }
    }

    fun skipPendingRecurring(occurrenceKey: String) {
        viewModelScope.launch {
            financeRepository.skipPendingRecurring(occurrenceKey)
        }
    }

    fun lockVault() {
        viewModelScope.launch {
            financeRepository.lockCurrentSession()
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

    fun consumeFeedback() {
        _feedback.value = null
    }
}
