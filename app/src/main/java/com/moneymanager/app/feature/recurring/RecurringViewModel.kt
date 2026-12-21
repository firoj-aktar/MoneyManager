package com.moneymanager.app.feature.recurring

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.domain.FinancialCalculator
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.AppSettings
import com.moneymanager.app.core.model.Category
import com.moneymanager.app.core.model.PaymentMethod
import com.moneymanager.app.core.model.PendingRecurringOccurrence
import com.moneymanager.app.core.model.RecurrenceType
import com.moneymanager.app.core.model.RecurringTransaction
import com.moneymanager.app.core.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RecurringUiState(
    val rules: List<RecurringTransaction> = emptyList(),
    val pending: List<PendingRecurringOccurrence> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val isHidden: Boolean = false,
    val feedbackMessage: String? = null
) {
    val activeRuleCount: Int
        get() = rules.count { it.isActive }

    val activeRuleAmountMinorUnits: Long
        get() = rules.asSequence()
            .filter { it.isActive }
            .fold(0L) { total, rule ->
                FinancialCalculator.safeAdd(total, rule.amountMinorUnits)
            }
}

@HiltViewModel
class RecurringViewModel @Inject constructor(
    private val financeRepository: FinanceRepository
) : ViewModel() {

    private val _feedback = MutableStateFlow<String?>(null)

    val uiState: StateFlow<RecurringUiState> = combine(
        financeRepository.snapshot,
        financeRepository.visibility,
        _feedback
    ) { snapshot, vis, feedback ->
        RecurringUiState(
            rules = snapshot.recurringTransactions,
            pending = snapshot.pendingRecurring,
            accounts = snapshot.accounts,
            categories = snapshot.categories,
            settings = snapshot.settings,
            isHidden = vis.recurringHidden,
            feedbackMessage = feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RecurringUiState()
    )

    fun toggleVisibility() = financeRepository.toggleRecurringVisibility()

    fun saveRule(
        existingId: String?,
        title: String,
        type: TransactionType,
        amountInput: String,
        categoryId: String?,
        accountId: String,
        destinationAccountId: String?,
        paymentMethod: PaymentMethod,
        recurrenceType: RecurrenceType,
        customIntervalDays: String,
        startDate: String,
        endDate: String,
        notes: String
    ) {
        val minor = MoneyFormatter.parseToMinorUnits(amountInput)
        if (minor == null || minor <= 0L) {
            _feedback.value = "Amount must be greater than zero."
            return
        }
        val interval = customIntervalDays.toIntOrNull()?.coerceAtLeast(1) ?: 30
        viewModelScope.launch {
            financeRepository.saveRecurring(
                existingId = existingId,
                title = title,
                type = type,
                amountMinorUnits = minor,
                categoryId = categoryId,
                accountId = accountId,
                destinationAccountId = destinationAccountId,
                paymentMethod = paymentMethod,
                recurrenceType = recurrenceType,
                customIntervalDays = interval,
                startDate = startDate.ifBlank { DateTimeUtils.todayIso() },
                endDate = endDate.ifBlank { null },
                notes = notes.ifBlank { null }
            ).onSuccess {
                _feedback.value = if (existingId == null) "Recurring rule created." else "Recurring rule updated."
            }.onFailure {
                _feedback.value = it.message ?: "Failed to save recurring rule."
            }
        }
    }

    fun setActive(recurringId: String, active: Boolean) {
        viewModelScope.launch {
            financeRepository.setRecurringActive(recurringId, active)
                .onSuccess { _feedback.value = if (active) "Rule resumed." else "Rule paused." }
        }
    }

    fun deleteRule(recurringId: String) {
        viewModelScope.launch {
            financeRepository.deleteRecurring(recurringId)
                .onSuccess { _feedback.value = "Recurring rule deleted." }
        }
    }

    fun confirmPending(key: String) {
        viewModelScope.launch {
            financeRepository.confirmPendingRecurring(key)
                .onSuccess { _feedback.value = "Transaction recorded." }
                .onFailure { _feedback.value = it.message ?: "Failed to record." }
        }
    }

    fun skipPending(key: String) {
        viewModelScope.launch {
            financeRepository.skipPendingRecurring(key)
                .onSuccess { _feedback.value = "Occurrence skipped." }
        }
    }

    fun checkNow() {
        viewModelScope.launch {
            val added = financeRepository.checkDueRecurringOccurrences()
            _feedback.value = if (added > 0) "Found $added new due occurrence(s)." else "No new due occurrences."
        }
    }

    fun consumeFeedback() {
        _feedback.value = null
    }
}
