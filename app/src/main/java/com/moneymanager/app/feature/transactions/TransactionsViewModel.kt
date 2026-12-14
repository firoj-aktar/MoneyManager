package com.moneymanager.app.feature.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.domain.TransactionFilterEngine
import com.moneymanager.app.core.domain.TransactionQuery
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.AppSettings
import com.moneymanager.app.core.model.Category
import com.moneymanager.app.core.model.PaymentMethod
import com.moneymanager.app.core.model.Transaction
import com.moneymanager.app.core.model.TransactionSort
import com.moneymanager.app.core.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class TransactionsUiState(
    val isLoaded: Boolean = false,
    val transactions: List<Transaction> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val query: TransactionQuery = TransactionQuery(),
    val selectedTransaction: Transaction? = null,
    val balanceMasked: Boolean = false,
    val feedbackMessage: String? = null
)

data class AddEditTransactionState(
    val existingId: String? = null,
    val type: TransactionType = TransactionType.EXPENSE,
    val amountInput: String = "",
    val categoryId: String? = null,
    val accountId: String? = null,
    val destinationAccountId: String? = null,
    val description: String = "",
    val notes: String = "",
    val tagsInput: String = "",
    val transactionDate: String = DateTimeUtils.todayIso(),
    val paymentMethod: PaymentMethod = PaymentMethod.UPI,
    val isRefundOrReversal: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val financeRepository: FinanceRepository
) : ViewModel() {

    private val _query = MutableStateFlow(TransactionQuery())
    private val _selectedTx = MutableStateFlow<Transaction?>(null)
    private val _feedback = MutableStateFlow<String?>(null)

    private val _formState = MutableStateFlow(AddEditTransactionState())
    val formState: StateFlow<AddEditTransactionState> = _formState

    val uiState: StateFlow<TransactionsUiState> = combine(
        financeRepository.snapshot,
        financeRepository.privacyMasked,
        _query,
        _selectedTx,
        _feedback
    ) { snapshot, masked, query, selected, feedback ->
        val filtered = TransactionFilterEngine.query(
            transactions = snapshot.transactions,
            categories = snapshot.categories,
            accounts = snapshot.accounts,
            query = query
        )
        TransactionsUiState(
            isLoaded = snapshot.isLoaded,
            transactions = filtered,
            accounts = snapshot.accounts,
            categories = snapshot.categories,
            settings = snapshot.settings,
            query = query,
            selectedTransaction = selected,
            balanceMasked = masked,
            feedbackMessage = feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TransactionsUiState()
    )

    fun updateSearch(text: String) {
        _query.value = _query.value.copy(searchQuery = text)
    }

    fun updateTypeFilter(type: TransactionType?) {
        _query.value = _query.value.copy(type = type)
    }

    fun updateCategoryFilter(categoryId: String?) {
        _query.value = _query.value.copy(categoryId = categoryId)
    }

    fun updateAccountFilter(accountId: String?) {
        _query.value = _query.value.copy(accountId = accountId)
    }

    fun updateDateRangeFilter(start: LocalDate?, end: LocalDate?) {
        _query.value = _query.value.copy(startDate = start, endDate = end)
    }

    fun updateSort(sort: TransactionSort) {
        _query.value = _query.value.copy(sort = sort)
    }

    fun clearFilters() {
        _query.value = TransactionQuery()
    }

    fun selectTransaction(tx: Transaction?) {
        _selectedTx.value = tx
    }

    fun deleteTransaction(txId: String) {
        viewModelScope.launch {
            financeRepository.deleteTransaction(txId)
                .onSuccess {
                    _selectedTx.value = null
                    _feedback.value = "Transaction deleted."
                }
                .onFailure { _feedback.value = it.message ?: "Failed to delete transaction." }
        }
    }

    fun consumeFeedback() {
        _feedback.value = null
    }

    // --- Add / Edit Form ---

    fun prepareForm(typeParam: String?, txId: String?, accountIdParam: String?) {
        val snap = financeRepository.snapshot.value
        val activeAccounts = snap.accounts.filter { it.isActive }
        val existing = txId?.takeIf { it.isNotBlank() }?.let { id ->
            snap.transactions.find { it.transactionId == id }
        }
        if (existing != null) {
            _formState.value = AddEditTransactionState(
                existingId = existing.transactionId,
                type = existing.transactionType,
                amountInput = MoneyFormatter.minorToEditableString(existing.amountMinorUnits),
                categoryId = existing.categoryId,
                accountId = existing.accountId,
                destinationAccountId = existing.destinationAccountId,
                description = existing.description,
                notes = existing.notes.orEmpty(),
                tagsInput = existing.tags.joinToString(", "),
                transactionDate = existing.transactionDate,
                paymentMethod = existing.paymentMethod,
                isRefundOrReversal = existing.isRefundOrReversal
            )
        } else {
            val initialType = runCatching {
                TransactionType.valueOf(typeParam ?: "EXPENSE")
            }.getOrDefault(TransactionType.EXPENSE)
            val defaultAccount = accountIdParam?.takeIf { it.isNotBlank() }
                ?: snap.settings.defaultAccountId?.takeIf { id -> activeAccounts.any { it.accountId == id } }
                ?: activeAccounts.firstOrNull()?.accountId
            val defaultDest = activeAccounts.firstOrNull { it.accountId != defaultAccount }?.accountId
            val defaultCat = when (initialType) {
                TransactionType.INCOME -> snap.settings.defaultIncomeCategoryId
                    ?: snap.categories.firstOrNull { it.type == TransactionType.INCOME }?.categoryId
                TransactionType.EXPENSE -> snap.settings.defaultExpenseCategoryId
                    ?: snap.categories.firstOrNull { it.type == TransactionType.EXPENSE }?.categoryId
                TransactionType.TRANSFER -> null
            }
            _formState.value = AddEditTransactionState(
                type = initialType,
                accountId = defaultAccount,
                destinationAccountId = if (initialType == TransactionType.TRANSFER) defaultDest else null,
                categoryId = defaultCat,
                transactionDate = DateTimeUtils.todayIso()
            )
        }
    }

    fun onFormTypeChange(type: TransactionType) {
        val snap = financeRepository.snapshot.value
        val activeAccounts = snap.accounts.filter { it.isActive }
        val current = _formState.value
        val nextCat = if (type == TransactionType.TRANSFER) {
            null
        } else {
            snap.categories.firstOrNull { it.type == type }?.categoryId
        }
        val nextDest = if (type == TransactionType.TRANSFER) {
            current.destinationAccountId?.takeIf { it != current.accountId }
                ?: activeAccounts.firstOrNull { it.accountId != current.accountId }?.accountId
        } else null
        _formState.value = current.copy(
            type = type,
            categoryId = nextCat,
            destinationAccountId = nextDest,
            errorMessage = null
        )
    }

    fun onFormDigit(digit: String) {
        val current = _formState.value.amountInput
        if (current.contains(".")) {
            val decimals = current.substringAfter(".")
            if (decimals.length >= 2) return
        }
        if (current.replace(".", "").length >= 11) return
        val updated = if (current == "0") digit else current + digit
        _formState.value = _formState.value.copy(amountInput = updated, errorMessage = null)
    }

    fun onFormDecimal() {
        val current = _formState.value.amountInput
        if (current.contains(".")) return
        val updated = if (current.isEmpty()) "0." else "$current."
        _formState.value = _formState.value.copy(amountInput = updated, errorMessage = null)
    }

    fun onFormBackspace() {
        _formState.value = _formState.value.copy(
            amountInput = _formState.value.amountInput.dropLast(1),
            errorMessage = null
        )
    }

    fun onFormClearAmount() {
        _formState.value = _formState.value.copy(amountInput = "", errorMessage = null)
    }

    fun onFormCategoryChange(categoryId: String) {
        _formState.value = _formState.value.copy(categoryId = categoryId, errorMessage = null)
    }

    fun onFormAccountChange(accountId: String) {
        val cur = _formState.value
        val nextDest = if (cur.destinationAccountId == accountId) null else cur.destinationAccountId
        _formState.value = cur.copy(accountId = accountId, destinationAccountId = nextDest, errorMessage = null)
    }

    fun onFormDestAccountChange(accountId: String) {
        _formState.value = _formState.value.copy(destinationAccountId = accountId, errorMessage = null)
    }

    fun onFormDateChange(isoDate: String) {
        _formState.value = _formState.value.copy(transactionDate = isoDate, errorMessage = null)
    }

    fun onFormDescriptionChange(text: String) {
        _formState.value = _formState.value.copy(description = text, errorMessage = null)
    }

    fun onFormNotesChange(text: String) {
        _formState.value = _formState.value.copy(notes = text, errorMessage = null)
    }

    fun onFormTagsChange(text: String) {
        _formState.value = _formState.value.copy(tagsInput = text, errorMessage = null)
    }

    fun onFormPaymentMethodChange(method: PaymentMethod) {
        _formState.value = _formState.value.copy(paymentMethod = method, errorMessage = null)
    }

    fun onFormRefundToggle(enabled: Boolean) {
        _formState.value = _formState.value.copy(isRefundOrReversal = enabled)
    }

    fun submitForm(onSuccess: () -> Unit) {
        val form = _formState.value
        if (form.isSubmitting) return // Prevent duplicate tap submissions

        val amountMinor = MoneyFormatter.parseToMinorUnits(form.amountInput)
        if (amountMinor == null || amountMinor <= 0L) {
            _formState.value = form.copy(errorMessage = "Enter a valid amount greater than zero.")
            return
        }
        if (form.accountId.isNullOrBlank()) {
            _formState.value = form.copy(errorMessage = "Please select or create an account first.")
            return
        }

        _formState.value = form.copy(isSubmitting = true, errorMessage = null)
        viewModelScope.launch {
            val tags = form.tagsInput.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            val result = financeRepository.saveTransaction(
                existingId = form.existingId,
                type = form.type,
                amountMinorUnits = amountMinor,
                categoryId = form.categoryId,
                accountId = form.accountId,
                destinationAccountId = form.destinationAccountId,
                description = form.description,
                notes = form.notes,
                transactionDate = form.transactionDate,
                tags = tags,
                paymentMethod = form.paymentMethod,
                isRefundOrReversal = form.isRefundOrReversal
            )
            result.onSuccess {
                _formState.value = _formState.value.copy(isSubmitting = false, errorMessage = null)
                _feedback.value = if (form.existingId == null) "Transaction saved." else "Transaction updated."
                onSuccess()
            }.onFailure { err ->
                _formState.value = _formState.value.copy(
                    isSubmitting = false,
                    errorMessage = err.message ?: "Failed to save transaction."
                )
            }
        }
    }
}
