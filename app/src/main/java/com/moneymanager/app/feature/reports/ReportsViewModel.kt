package com.moneymanager.app.feature.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.domain.AccountReportRow
import com.moneymanager.app.core.domain.CategoryBreakdownItem
import com.moneymanager.app.core.domain.FinancialCalculator
import com.moneymanager.app.core.domain.PaymentMethodReportRow
import com.moneymanager.app.core.domain.PeriodSummary
import com.moneymanager.app.core.domain.YearlyReport
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.AppSettings
import com.moneymanager.app.core.model.Category
import com.moneymanager.app.core.model.PrivacyVisibilityState
import com.moneymanager.app.core.model.Transaction
import com.moneymanager.app.core.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

enum class ReportTab(val label: String) {
    MONTHLY("Monthly"),
    YEARLY("Yearly"),
    CATEGORY("Category"),
    ACCOUNT("Account"),
    PAYMENT("Payment"),
    CUSTOM("Custom")
}

data class CustomReportFilter(
    val startDate: LocalDate = YearMonth.now().atDay(1),
    val endDate: LocalDate = LocalDate.now(),
    val type: TransactionType? = null,
    val categoryId: String? = null,
    val accountId: String? = null
)

data class ReportsUiState(
    val activeTab: ReportTab = ReportTab.MONTHLY,
    val selectedMonth: YearMonth = YearMonth.now(),
    val selectedYear: Int = YearMonth.now().year,
    val categoryTypeToggle: TransactionType = TransactionType.EXPENSE,
    val customFilter: CustomReportFilter = CustomReportFilter(),
    val monthlySummary: PeriodSummary = PeriodSummary(0L, 0L, 0L, BigDecimal.ZERO, 0),
    val monthlyTransactions: List<Transaction> = emptyList(),
    val yearlyReport: YearlyReport = FinancialCalculator.calculateYearlyReport(emptyList(), YearMonth.now().year),
    val categoryBreakdown: List<CategoryBreakdownItem> = emptyList(),
    val accountRows: List<AccountReportRow> = emptyList(),
    val paymentRows: List<PaymentMethodReportRow> = emptyList(),
    val customTransactions: List<Transaction> = emptyList(),
    val customSummary: PeriodSummary = PeriodSummary(0L, 0L, 0L, BigDecimal.ZERO, 0),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val isHidden: Boolean = false,
    val allTransactions: List<Transaction> = emptyList()
)

@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val financeRepository: FinanceRepository
) : ViewModel() {

    private val _tab = MutableStateFlow(ReportTab.MONTHLY)
    private val _month = MutableStateFlow(YearMonth.now())
    private val _year = MutableStateFlow(YearMonth.now().year)
    private val _catType = MutableStateFlow(TransactionType.EXPENSE)
    private val _custom = MutableStateFlow(CustomReportFilter())

    val uiState: StateFlow<ReportsUiState> = combine(
        financeRepository.snapshot,
        financeRepository.visibility,
        _tab,
        _month,
        _year,
        _catType,
        _custom
    ) { values ->
        val snapshot = values[0] as com.moneymanager.app.core.model.FinanceSnapshot
        val visibility = values[1] as PrivacyVisibilityState
        val tab = values[2] as ReportTab
        val month = values[3] as YearMonth
        val year = values[4] as Int
        val catType = values[5] as TransactionType
        val custom = values[6] as CustomReportFilter

        val monthTx = FinancialCalculator.filterByDateRange(
            snapshot.transactions,
            month.atDay(1),
            month.atEndOfMonth()
        )
        val monthSummary = FinancialCalculator.calculatePeriodSummary(
            snapshot.transactions,
            month.atDay(1),
            month.atEndOfMonth(),
            includePreviousComparison = true
        )
        val yearly = FinancialCalculator.calculateYearlyReport(snapshot.transactions, year)
        val catBreakdown = FinancialCalculator.calculateCategoryBreakdown(
            monthTx,
            snapshot.categories,
            catType
        )
        val accountRows = FinancialCalculator.calculateAccountReport(
            snapshot.accounts,
            snapshot.transactions,
            snapshot.friendLoans,
            snapshot.messData.payments
        )
        val paymentRows = FinancialCalculator.calculatePaymentMethodReport(monthTx)

        val safeStart = if (custom.endDate.isBefore(custom.startDate)) custom.endDate else custom.startDate
        val safeEnd = if (custom.endDate.isBefore(custom.startDate)) custom.startDate else custom.endDate
        val customTx = FinancialCalculator.filterByDateRange(
            snapshot.transactions,
            safeStart,
            safeEnd
        ).filter { tx ->
            (custom.type == null || tx.transactionType == custom.type) &&
                (custom.categoryId == null || tx.categoryId == custom.categoryId) &&
                (custom.accountId == null || tx.accountId == custom.accountId || tx.destinationAccountId == custom.accountId)
        }
        val customSum = FinancialCalculator.calculatePeriodSummary(
            customTx,
            safeStart,
            safeEnd,
            includePreviousComparison = false
        )

        ReportsUiState(
            activeTab = tab,
            selectedMonth = month,
            selectedYear = year,
            categoryTypeToggle = catType,
            customFilter = custom,
            monthlySummary = monthSummary,
            monthlyTransactions = monthTx,
            yearlyReport = yearly,
            categoryBreakdown = catBreakdown,
            accountRows = accountRows,
            paymentRows = paymentRows,
            customTransactions = customTx,
            customSummary = customSum,
            accounts = snapshot.accounts,
            categories = snapshot.categories,
            settings = snapshot.settings,
            isHidden = visibility.reportsHidden,
            allTransactions = snapshot.transactions
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReportsUiState()
    )

    fun toggleVisibility() = financeRepository.toggleReportsVisibility()

    fun selectTab(tab: ReportTab) {
        _tab.value = tab
    }

    fun prevMonth() { _month.value = _month.value.minusMonths(1) }
    fun nextMonth() { _month.value = _month.value.plusMonths(1) }
    fun prevYear() { _year.value = _year.value - 1 }
    fun nextYear() { _year.value = _year.value + 1 }
    fun toggleCategoryType(type: TransactionType) { _catType.value = type }
    fun updateCustomFilter(transform: (CustomReportFilter) -> CustomReportFilter) {
        _custom.value = transform(_custom.value)
    }
}
