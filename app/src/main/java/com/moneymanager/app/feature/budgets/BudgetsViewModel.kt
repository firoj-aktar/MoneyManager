package com.moneymanager.app.feature.budgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.domain.BudgetProgress
import com.moneymanager.app.core.domain.FinancialCalculator
import com.moneymanager.app.core.model.AppSettings
import com.moneymanager.app.core.model.Category
import com.moneymanager.app.core.model.CategoryBudget
import com.moneymanager.app.core.model.PrivacyVisibilityState
import com.moneymanager.app.core.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import javax.inject.Inject

data class BudgetsUiState(
    val selectedMonth: YearMonth = YearMonth.now(),
    val progress: BudgetProgress? = null,
    val expenseCategories: List<Category> = emptyList(),
    val totalSpentThisMonthMinorUnits: Long = 0L,
    val settings: AppSettings = AppSettings(),
    val isHidden: Boolean = false,
    val feedbackMessage: String? = null
)

@HiltViewModel
class BudgetsViewModel @Inject constructor(
    private val financeRepository: FinanceRepository
) : ViewModel() {

    private val _selectedMonth = MutableStateFlow(YearMonth.now())
    private val _feedback = MutableStateFlow<String?>(null)

    val uiState: StateFlow<BudgetsUiState> = combine(
        financeRepository.snapshot,
        financeRepository.visibility,
        _selectedMonth,
        _feedback
    ) { snapshot, vis, month, feedback ->
        val budget = snapshot.budgets.find {
            it.year == month.year && it.month == month.monthValue
        }
        val progress = budget?.let {
            FinancialCalculator.calculateBudgetProgress(it, snapshot.transactions, snapshot.categories)
        }
        val spent = FinancialCalculator.calculatePeriodSummary(
            snapshot.transactions,
            month.atDay(1),
            month.atEndOfMonth(),
            includePreviousComparison = false
        ).expenseMinorUnits
        BudgetsUiState(
            selectedMonth = month,
            progress = progress,
            expenseCategories = snapshot.categories.filter { it.type == TransactionType.EXPENSE },
            totalSpentThisMonthMinorUnits = spent,
            settings = snapshot.settings,
            isHidden = vis.budgetsHidden,
            feedbackMessage = feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BudgetsUiState()
    )

    fun toggleVisibility() {
        financeRepository.toggleBudgetsVisibility()
    }

    fun previousMonth() {
        _selectedMonth.value = _selectedMonth.value.minusMonths(1)
    }

    fun nextMonth() {
        _selectedMonth.value = _selectedMonth.value.plusMonths(1)
    }

    fun saveBudget(
        existingId: String?,
        name: String,
        totalLimitInput: String,
        categoryLimitInputs: Map<String, String>
    ) {
        val totalMinor = MoneyFormatter.parseToMinorUnits(totalLimitInput)
        if (totalMinor == null || totalMinor <= 0L) {
            _feedback.value = "Total budget limit must be greater than zero."
            return
        }
        val catBudgets = mutableListOf<CategoryBudget>()
        for ((catId, raw) in categoryLimitInputs) {
            if (raw.isBlank()) continue
            val minor = MoneyFormatter.parseToMinorUnits(raw)
            if (minor == null || minor <= 0L) {
                _feedback.value = "All category limits must be valid positive amounts."
                return
            }
            catBudgets.add(CategoryBudget(categoryId = catId, limitMinorUnits = minor))
        }
        val ym = _selectedMonth.value
        viewModelScope.launch {
            financeRepository.saveBudget(
                existingId = existingId,
                name = name,
                month = ym.monthValue,
                year = ym.year,
                totalLimitMinorUnits = totalMinor,
                categoryBudgets = catBudgets
            ).onSuccess {
                _feedback.value = "Budget saved for ${ym.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${ym.year}."
            }.onFailure {
                _feedback.value = it.message ?: "Failed to save budget."
            }
        }
    }

    fun deleteBudget(budgetId: String) {
        viewModelScope.launch {
            financeRepository.deleteBudget(budgetId)
                .onSuccess { _feedback.value = "Budget removed." }
                .onFailure { _feedback.value = it.message }
        }
    }

    fun consumeFeedback() {
        _feedback.value = null
    }
}
