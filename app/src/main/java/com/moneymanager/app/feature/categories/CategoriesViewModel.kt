package com.moneymanager.app.feature.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.model.AppSettings
import com.moneymanager.app.core.model.Category
import com.moneymanager.app.core.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CategoriesUiState(
    val categories: List<Category> = emptyList(),
    val usageCounts: Map<String, Int> = emptyMap(),
    val settings: AppSettings = AppSettings(),
    val feedbackMessage: String? = null
)

@HiltViewModel
class CategoriesViewModel @Inject constructor(
    private val financeRepository: FinanceRepository
) : ViewModel() {

    private val _feedback = MutableStateFlow<String?>(null)

    val uiState: StateFlow<CategoriesUiState> = combine(
        financeRepository.snapshot,
        _feedback
    ) { snapshot, feedback ->
        val counts = snapshot.transactions
            .mapNotNull { it.categoryId }
            .groupingBy { it }
            .eachCount()
        CategoriesUiState(
            categories = snapshot.categories,
            usageCounts = counts,
            settings = snapshot.settings,
            feedbackMessage = feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CategoriesUiState()
    )

    fun saveCategory(
        existingId: String?,
        name: String,
        type: TransactionType,
        icon: String,
        color: Long,
        monthlyBudgetInput: String
    ) {
        val budgetMinor = if (monthlyBudgetInput.isBlank()) null
        else MoneyFormatter.parseToMinorUnits(monthlyBudgetInput)
        if (monthlyBudgetInput.isNotBlank() && (budgetMinor == null || budgetMinor <= 0L)) {
            _feedback.value = "Monthly budget limit must be greater than zero."
            return
        }
        viewModelScope.launch {
            financeRepository.saveCategory(
                existingId = existingId,
                name = name,
                type = type,
                icon = icon,
                color = color,
                monthlyBudgetMinorUnits = budgetMinor
            ).onSuccess {
                _feedback.value = if (existingId == null) "Category created." else "Category updated."
            }.onFailure {
                _feedback.value = it.message ?: "Failed to save category."
            }
        }
    }

    fun deleteCategory(categoryId: String, reassignToCategoryId: String?) {
        viewModelScope.launch {
            financeRepository.deleteCategory(categoryId, reassignToCategoryId)
                .onSuccess { _feedback.value = "Category deleted." }
                .onFailure { _feedback.value = it.message ?: "Cannot delete category." }
        }
    }

    fun consumeFeedback() {
        _feedback.value = null
    }
}
