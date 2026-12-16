package com.moneymanager.app.feature.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.domain.FinancialCalculator
import com.moneymanager.app.core.domain.GoalProgress
import com.moneymanager.app.core.model.AppSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GoalsUiState(
    val goals: List<GoalProgress> = emptyList(),
    val totalSavedMinorUnits: Long = 0L,
    val settings: AppSettings = AppSettings(),
    val isHidden: Boolean = false,
    val feedbackMessage: String? = null
)

@HiltViewModel
class GoalsViewModel @Inject constructor(
    private val financeRepository: FinanceRepository
) : ViewModel() {

    private val _feedback = MutableStateFlow<String?>(null)

    val uiState: StateFlow<GoalsUiState> = combine(
        financeRepository.snapshot,
        financeRepository.visibility,
        _feedback
    ) { snapshot, vis, feedback ->
        val progressList = snapshot.savingsGoals.map { FinancialCalculator.calculateGoalProgress(it) }
        GoalsUiState(
            goals = progressList,
            totalSavedMinorUnits = snapshot.savingsGoals.fold(0L) { acc, g ->
                FinancialCalculator.safeAdd(acc, g.savedAmountMinorUnits)
            },
            settings = snapshot.settings,
            isHidden = vis.goalsHidden,
            feedbackMessage = feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GoalsUiState()
    )

    fun toggleVisibility() = financeRepository.toggleGoalsVisibility()

    fun saveGoal(
        existingId: String?,
        name: String,
        targetInput: String,
        initialSavedInput: String,
        targetDate: String,
        description: String,
        icon: String,
        color: Long
    ) {
        val targetMinor = MoneyFormatter.parseToMinorUnits(targetInput)
        if (targetMinor == null || targetMinor <= 0L) {
            _feedback.value = "Target amount must be greater than zero."
            return
        }
        val initialMinor = if (initialSavedInput.isBlank()) 0L
        else MoneyFormatter.parseToMinorUnits(initialSavedInput)
        if (initialMinor == null || initialMinor < 0L) {
            _feedback.value = "Saved amount cannot be negative."
            return
        }
        viewModelScope.launch {
            financeRepository.saveGoal(
                existingId = existingId,
                name = name,
                targetAmountMinorUnits = targetMinor,
                initialSavedMinorUnits = initialMinor,
                targetDate = targetDate.ifBlank { null },
                description = description.ifBlank { null },
                icon = icon,
                color = color
            ).onSuccess {
                _feedback.value = if (existingId == null) "Savings goal created." else "Goal updated."
            }.onFailure {
                _feedback.value = it.message ?: "Failed to save goal."
            }
        }
    }

    fun contribute(goalId: String, amountInput: String, isWithdraw: Boolean, note: String) {
        val minor = MoneyFormatter.parseToMinorUnits(amountInput)
        if (minor == null || minor <= 0L) {
            _feedback.value = "Enter a valid amount greater than zero."
            return
        }
        val delta = if (isWithdraw) -minor else minor
        viewModelScope.launch {
            financeRepository.adjustGoalContribution(goalId, delta, note.ifBlank { null })
                .onSuccess {
                    _feedback.value = if (isWithdraw) "Contribution removed." else "Contribution added."
                }
                .onFailure { _feedback.value = it.message ?: "Failed to update contribution." }
        }
    }

    fun deleteGoal(goalId: String) {
        viewModelScope.launch {
            financeRepository.deleteGoal(goalId)
                .onSuccess { _feedback.value = "Savings goal deleted." }
                .onFailure { _feedback.value = it.message }
        }
    }

    fun consumeFeedback() {
        _feedback.value = null
    }
}
