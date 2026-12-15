package com.moneymanager.app.feature.transactions

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.data.PaymentReminderWorker
import com.moneymanager.app.core.domain.AmountExpressionEvaluator
import com.moneymanager.app.core.domain.MessMessageFormatter
import com.moneymanager.app.core.domain.TransactionFilterEngine
import com.moneymanager.app.core.domain.TransactionQuery
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.AppSettings
import com.moneymanager.app.core.model.Category
import com.moneymanager.app.core.model.FriendLoan
import com.moneymanager.app.core.model.FriendLoanPayment
import com.moneymanager.app.core.model.MessConfig
import com.moneymanager.app.core.model.MessMember
import com.moneymanager.app.core.model.MessPaymentRecord
import com.moneymanager.app.core.model.PaymentMethod
import com.moneymanager.app.core.model.Transaction
import com.moneymanager.app.core.model.TransactionSort
import com.moneymanager.app.core.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * Unified display-only filter for the Transactions screen.
 * Lent & Borrow and Group Collections appear here for single-place visibility
 * without ever being double-counted into Income / Expense / Budgets / Savings totals.
 */
enum class UnifiedFilter {
    ALL,
    INCOME,
    EXPENSE,
    TRANSFER,
    LENT_BORROW,
    COLLECTIONS
}

sealed class UnifiedLedgerEntry {
    abstract val entryKey: String
    abstract val date: String
    abstract val sortTimestamp: String
    abstract val amountMinorUnits: Long
    abstract val isAmountHidden: Boolean

    data class RegularTx(val tx: Transaction) : UnifiedLedgerEntry() {
        override val entryKey: String = "tx_${tx.transactionId}"
        override val date: String = tx.transactionDate
        override val sortTimestamp: String = tx.createdAt
        override val amountMinorUnits: Long = tx.amountMinorUnits
        override val isAmountHidden: Boolean = tx.isAmountHidden
    }

    data class LoanPrincipalEntry(val loan: FriendLoan) : UnifiedLedgerEntry() {
        override val entryKey: String = "loan_${loan.loanId}"
        override val date: String = loan.loanDate
        override val sortTimestamp: String = loan.createdAt
        override val amountMinorUnits: Long = loan.amountMinorUnits
        override val isAmountHidden: Boolean = loan.isAmountHidden
    }

    data class LoanPaymentEntry(
        val loan: FriendLoan,
        val payment: FriendLoanPayment
    ) : UnifiedLedgerEntry() {
        override val entryKey: String = "loan_pay_${payment.paymentId}"
        override val date: String = payment.paymentDate
        override val sortTimestamp: String = payment.createdAt
        override val amountMinorUnits: Long = payment.amountMinorUnits
        override val isAmountHidden: Boolean = loan.isAmountHidden
    }

    data class GroupCollectionEntry(
        val config: MessConfig,
        val member: MessMember,
        val payment: MessPaymentRecord,
        override val isAmountHidden: Boolean
    ) : UnifiedLedgerEntry() {
        override val entryKey: String = "col_${payment.memberId}_${payment.monthKey}"
        override val date: String = payment.paidAt
            ?.take(10)
            ?.takeIf { DateTimeUtils.parseLocalDate(it) != null }
            ?: "${payment.monthKey}-01"
        override val sortTimestamp: String = payment.paidAt ?: "${payment.monthKey}-01T00:00:00Z"
        override val amountMinorUnits: Long = payment.paidAmountMinorUnits.takeIf { it > 0L }
            ?: payment.expectedAmountMinorUnits.takeIf { it > 0L }
            ?: member.monthlyAmountMinorUnits
    }
}

data class TransactionsUiState(
    val isLoaded: Boolean = false,
    val transactions: List<Transaction> = emptyList(),
    val unifiedEntries: List<UnifiedLedgerEntry> = emptyList(),
    val unifiedFilter: UnifiedFilter = UnifiedFilter.ALL,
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
    val isAmountHidden: Boolean = false,
    val setReminder: Boolean = false,
    val reminderDate: String = LocalDate.now().plusDays(1).toString(),
    val reminderTime: String = "09:00",
    val reminderNote: String = "",
    val calculatedPreview: String? = null,
    val calcError: String? = null,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class TransactionsViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val financeRepository: FinanceRepository
) : ViewModel() {

    private val _query = MutableStateFlow(TransactionQuery())
    private val _unifiedFilter = MutableStateFlow(UnifiedFilter.ALL)
    private val _selectedTx = MutableStateFlow<Transaction?>(null)
    private val _feedback = MutableStateFlow<String?>(null)

    private val _formState = MutableStateFlow(AddEditTransactionState())
    val formState: StateFlow<AddEditTransactionState> = _formState

    private val filterControls = combine(_query, _unifiedFilter) { q, uf -> q to uf }

    val uiState: StateFlow<TransactionsUiState> = combine(
        financeRepository.snapshot,
        financeRepository.visibility,
        filterControls,
        _selectedTx,
        _feedback
    ) { snapshot, vis, (query, unifiedFilter), selected, feedback ->
        val accMap = snapshot.accounts.associateBy { it.accountId }
        val filteredRegular = when (unifiedFilter) {
            UnifiedFilter.LENT_BORROW, UnifiedFilter.COLLECTIONS -> emptyList()
            else -> TransactionFilterEngine.query(
                transactions = snapshot.transactions,
                categories = snapshot.categories,
                accounts = snapshot.accounts,
                query = query
            )
        }
        val unified = buildUnifiedEntries(
            regularTx = filteredRegular,
            friendLoans = snapshot.friendLoans,
            messData = snapshot.messData,
            messHidden = vis.messHidden,
            accountsById = accMap,
            query = query,
            unifiedFilter = unifiedFilter
        )
        val refreshedSelected = selected?.let { sel ->
            snapshot.transactions.find { it.transactionId == sel.transactionId } ?: sel
        }
        TransactionsUiState(
            isLoaded = snapshot.isLoaded,
            transactions = filteredRegular,
            unifiedEntries = unified,
            unifiedFilter = unifiedFilter,
            accounts = snapshot.accounts,
            categories = snapshot.categories,
            settings = snapshot.settings,
            query = query,
            selectedTransaction = refreshedSelected,
            balanceMasked = vis.totalBalanceHidden,
            feedbackMessage = feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TransactionsUiState()
    )

    private fun buildUnifiedEntries(
        regularTx: List<Transaction>,
        friendLoans: List<FriendLoan>,
        messData: com.moneymanager.app.core.model.MessData,
        messHidden: Boolean,
        accountsById: Map<String, Account>,
        query: TransactionQuery,
        unifiedFilter: UnifiedFilter
    ): List<UnifiedLedgerEntry> {
        val entries = mutableListOf<UnifiedLedgerEntry>()
        val search = query.searchQuery.trim().lowercase()

        fun matchesDateRange(dateIso: String): Boolean {
            if (query.startDate == null && query.endDate == null) return true
            val d = DateTimeUtils.parseLocalDate(dateIso) ?: return false
            if (query.startDate != null && d.isBefore(query.startDate)) return false
            if (query.endDate != null && d.isAfter(query.endDate)) return false
            return true
        }

        // 1. Regular Income / Expense / Transfer transactions
        regularTx.forEach { entries.add(UnifiedLedgerEntry.RegularTx(it)) }

        // 2. Lent & Borrow (any person) principals + repayments
        // Exclude when filtering by a specific income/expense category.
        val includeLoans = (unifiedFilter == UnifiedFilter.ALL || unifiedFilter == UnifiedFilter.LENT_BORROW) &&
            query.categoryId == null
        if (includeLoans) {
            for (loan in friendLoans) {
                val loanAccName = accountsById[loan.accountId]?.accountName.orEmpty().lowercase()
                val matchesLoanAcc = query.accountId == null || loan.accountId == query.accountId
                val matchesLoanSearch = search.isEmpty() ||
                    loan.friendName.lowercase().contains(search) ||
                    loan.phoneNumber.lowercase().contains(search) ||
                    loan.notes.orEmpty().lowercase().contains(search) ||
                    loan.loanType.shortLabel.lowercase().contains(search) ||
                    loanAccName.contains(search) ||
                    "lent".contains(search) && loan.loanType.name == "LENT" ||
                    "borrow".contains(search) && loan.loanType.name == "BORROWED"

                if (matchesLoanAcc && matchesDateRange(loan.loanDate) && matchesLoanSearch) {
                    entries.add(UnifiedLedgerEntry.LoanPrincipalEntry(loan))
                }

                for (pay in loan.payments) {
                    val payAccName = accountsById[pay.accountId]?.accountName.orEmpty().lowercase()
                    val matchesPayAcc = query.accountId == null || pay.accountId == query.accountId
                    val matchesPaySearch = search.isEmpty() ||
                        loan.friendName.lowercase().contains(search) ||
                        loan.phoneNumber.lowercase().contains(search) ||
                        pay.note.orEmpty().lowercase().contains(search) ||
                        payAccName.contains(search) ||
                        "repayment".contains(search) ||
                        "received".contains(search)

                    if (matchesPayAcc && matchesDateRange(pay.paymentDate) && matchesPaySearch) {
                        entries.add(UnifiedLedgerEntry.LoanPaymentEntry(loan, pay))
                    }
                }
            }
        }

        // 3. Group Collections (School / Mess / Tuition / Hostel / etc.) paid payments
        val includeCollections = (unifiedFilter == UnifiedFilter.ALL || unifiedFilter == UnifiedFilter.COLLECTIONS) &&
            query.categoryId == null
        if (includeCollections) {
            val membersById = messData.members.associateBy { it.memberId }
            val groupsById = messData.resolvedGroups().associateBy { it.groupId }
            for (payment in messData.payments) {
                if (!payment.isPaid) continue
                val member = membersById[payment.memberId] ?: continue
                val cfg = (groupsById[payment.groupId] ?: groupsById[member.groupId] ?: messData.groupById(null)).config
                val entry = UnifiedLedgerEntry.GroupCollectionEntry(
                    config = cfg,
                    member = member,
                    payment = payment,
                    isAmountHidden = messHidden
                )
                val accName = payment.paidAccountId?.let { accountsById[it]?.accountName }.orEmpty().lowercase()
                val matchesAcc = query.accountId == null || payment.paidAccountId == query.accountId
                val matchesSearch = search.isEmpty() ||
                    member.name.lowercase().contains(search) ||
                    member.phoneNumber.lowercase().contains(search) ||
                    member.roomOrNote.orEmpty().lowercase().contains(search) ||
                    cfg.messName.lowercase().contains(search) ||
                    cfg.groupType.lowercase().contains(search) ||
                    MessMessageFormatter.formatMonthLabel(payment.monthKey).lowercase().contains(search) ||
                    accName.contains(search) ||
                    "collection".contains(search) ||
                    "paid".contains(search)

                if (matchesAcc && matchesDateRange(entry.date) && matchesSearch) {
                    entries.add(entry)
                }
            }
        }

        val comparator = when (query.sort) {
            TransactionSort.NEWEST -> compareByDescending<UnifiedLedgerEntry> { it.date }
                .thenByDescending { it.sortTimestamp }
            TransactionSort.OLDEST -> compareBy<UnifiedLedgerEntry> { it.date }
                .thenBy { it.sortTimestamp }
            TransactionSort.HIGHEST_AMOUNT -> compareByDescending<UnifiedLedgerEntry> { it.amountMinorUnits }
                .thenByDescending { it.date }
            TransactionSort.LOWEST_AMOUNT -> compareBy<UnifiedLedgerEntry> { it.amountMinorUnits }
                .thenByDescending { it.date }
        }
        return entries.sortedWith(comparator)
    }

    fun updateSearch(text: String) {
        _query.value = _query.value.copy(searchQuery = text)
    }

    fun updateUnifiedFilter(filter: UnifiedFilter) {
        _unifiedFilter.value = filter
        val mappedType = when (filter) {
            UnifiedFilter.INCOME -> TransactionType.INCOME
            UnifiedFilter.EXPENSE -> TransactionType.EXPENSE
            UnifiedFilter.TRANSFER -> TransactionType.TRANSFER
            else -> null
        }
        _query.value = _query.value.copy(type = mappedType)
    }

    fun updateTypeFilter(type: TransactionType?) {
        _query.value = _query.value.copy(type = type)
        _unifiedFilter.value = when (type) {
            TransactionType.INCOME -> UnifiedFilter.INCOME
            TransactionType.EXPENSE -> UnifiedFilter.EXPENSE
            TransactionType.TRANSFER -> UnifiedFilter.TRANSFER
            null -> UnifiedFilter.ALL
        }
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
        _unifiedFilter.value = UnifiedFilter.ALL
        _query.value = TransactionQuery()
    }

    fun selectTransaction(tx: Transaction?) {
        _selectedTx.value = tx
    }

    fun toggleTransactionVisibility(txId: String) {
        viewModelScope.launch {
            financeRepository.toggleTransactionAmountVisibility(txId)
        }
    }

    fun toggleLoanAmountVisibility(loanId: String) {
        viewModelScope.launch {
            financeRepository.toggleFriendLoanAmountVisibility(loanId)
        }
    }

    fun toggleMessVisibility() {
        financeRepository.toggleMessVisibility()
    }

    fun setAllTransactionsVisibility(type: TransactionType?, hidden: Boolean) {
        viewModelScope.launch {
            financeRepository.setAllTransactionsVisibility(type, hidden)
        }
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
                isRefundOrReversal = existing.isRefundOrReversal,
                isAmountHidden = existing.isAmountHidden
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
            val defaultHidden = when (initialType) {
                TransactionType.INCOME -> snap.settings.hideIncomeHistoryByDefault
                TransactionType.EXPENSE -> snap.settings.hideExpenseHistoryByDefault
                TransactionType.TRANSFER -> snap.settings.hideTransferHistoryByDefault
            }
            _formState.value = AddEditTransactionState(
                type = initialType,
                accountId = defaultAccount,
                destinationAccountId = if (initialType == TransactionType.TRANSFER) defaultDest else null,
                categoryId = defaultCat,
                transactionDate = DateTimeUtils.todayIso(),
                isAmountHidden = defaultHidden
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
        val nextHidden = if (current.existingId == null) {
            when (type) {
                TransactionType.INCOME -> snap.settings.hideIncomeHistoryByDefault
                TransactionType.EXPENSE -> snap.settings.hideExpenseHistoryByDefault
                TransactionType.TRANSFER -> snap.settings.hideTransferHistoryByDefault
            }
        } else current.isAmountHidden
        _formState.value = current.copy(
            type = type,
            categoryId = nextCat,
            destinationAccountId = nextDest,
            isAmountHidden = nextHidden,
            errorMessage = null
        )
    }

    private fun refreshCalcState(amountInput: String): Pair<String?, String?> {
        if (!AmountExpressionEvaluator.containsOperator(amountInput)) return null to null
        return when (val res = AmountExpressionEvaluator.evaluate(amountInput, allowTrailingOperator = true)) {
            is AmountExpressionEvaluator.EvalResult.Value -> AmountExpressionEvaluator.formatEditable(res.amount) to null
            is AmountExpressionEvaluator.EvalResult.Error -> null to res.message
            null -> null to null
        }
    }

    fun onFormDigit(digit: String) {
        val current = _formState.value.amountInput
        if (current.length >= 42) return
        val operand = AmountExpressionEvaluator.currentOperand(current)
        if (operand.contains(".")) {
            val decimals = operand.substringAfter(".")
            if (decimals.length >= 2) return
        }
        if (operand.replace(".", "").length >= 11) return
        val updated = when {
            operand == "0" && digit == "00" -> current
            operand == "0" -> current.dropLast(1) + digit
            current.isEmpty() && digit == "00" -> "0"
            else -> current + digit
        }
        val (preview, calcErr) = refreshCalcState(updated)
        _formState.value = _formState.value.copy(
            amountInput = updated,
            calculatedPreview = preview,
            calcError = calcErr,
            errorMessage = null
        )
    }

    fun onFormDecimal() {
        val current = _formState.value.amountInput
        val operand = AmountExpressionEvaluator.currentOperand(current)
        if (operand.contains(".")) return
        val updated = if (operand.isEmpty()) "${current}0." else "$current."
        val (preview, calcErr) = refreshCalcState(updated)
        _formState.value = _formState.value.copy(
            amountInput = updated,
            calculatedPreview = preview,
            calcError = calcErr,
            errorMessage = null
        )
    }

    fun onFormOperator(op: String) {
        val normalizedOp = when (op) {
            "×", "*", "x", "X" -> "×"
            "÷", "/" -> "÷"
            "−", "-" -> "−"
            else -> "+"
        }
        val current = _formState.value.amountInput
        if (current.isEmpty()) {
            return
        }
        val last = current.last()
        val updated = if (AmountExpressionEvaluator.isOperatorChar(
                AmountExpressionEvaluator.normalize(last.toString()).first()
            )
        ) {
            current.dropLast(1) + normalizedOp
        } else if (last == '.') {
            "${current}0$normalizedOp"
        } else {
            current + normalizedOp
        }
        val (preview, calcErr) = refreshCalcState(updated)
        _formState.value = _formState.value.copy(
            amountInput = updated,
            calculatedPreview = preview,
            calcError = calcErr,
            errorMessage = null
        )
    }

    fun onFormEquals() {
        val current = _formState.value.amountInput
        if (current.isBlank()) return
        when (val res = AmountExpressionEvaluator.evaluate(current, allowTrailingOperator = true)) {
            is AmountExpressionEvaluator.EvalResult.Value -> {
                val formatted = AmountExpressionEvaluator.formatEditable(res.amount)
                _formState.value = _formState.value.copy(
                    amountInput = formatted,
                    calculatedPreview = null,
                    calcError = null,
                    errorMessage = null
                )
            }
            is AmountExpressionEvaluator.EvalResult.Error -> {
                _formState.value = _formState.value.copy(
                    calculatedPreview = null,
                    calcError = res.message
                )
            }
            null -> Unit
        }
    }

    fun onFormBackspace() {
        val updated = _formState.value.amountInput.dropLast(1)
        val (preview, calcErr) = refreshCalcState(updated)
        _formState.value = _formState.value.copy(
            amountInput = updated,
            calculatedPreview = preview,
            calcError = calcErr,
            errorMessage = null
        )
    }

    fun onFormClearAmount() {
        _formState.value = _formState.value.copy(
            amountInput = "",
            calculatedPreview = null,
            calcError = null,
            errorMessage = null
        )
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

    fun onFormAmountHiddenToggle(hidden: Boolean) {
        _formState.value = _formState.value.copy(isAmountHidden = hidden)
    }

    fun onFormSetReminderChange(enabled: Boolean) {
        _formState.value = _formState.value.copy(setReminder = enabled)
    }

    fun onFormReminderDateChange(isoDate: String) {
        _formState.value = _formState.value.copy(reminderDate = isoDate)
    }

    fun onFormReminderTimeChange(time: String) {
        _formState.value = _formState.value.copy(reminderTime = time)
    }

    fun onFormReminderNoteChange(note: String) {
        _formState.value = _formState.value.copy(reminderNote = note)
    }

    fun submitForm(onSuccess: () -> Unit) {
        val form = _formState.value
        if (form.isSubmitting) return // Prevent duplicate tap submissions

        val evalResult = AmountExpressionEvaluator.evaluate(form.amountInput, allowTrailingOperator = true)
        if (evalResult is AmountExpressionEvaluator.EvalResult.Error) {
            _formState.value = form.copy(calcError = evalResult.message, errorMessage = evalResult.message)
            return
        }
        val amountMinor = AmountExpressionEvaluator.toMinorUnits(form.amountInput)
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
                isRefundOrReversal = form.isRefundOrReversal,
                isAmountHidden = form.isAmountHidden
            )
            result.onSuccess { savedTx ->
                var remSuffix = ""
                if (form.setReminder) {
                    val catName = financeRepository.snapshot.value.categories
                        .find { it.categoryId == form.categoryId }?.name ?: form.type.label
                    val remTitle = form.description.trim().ifBlank { "Pay $catName" }
                    financeRepository.savePaymentReminder(
                        title = remTitle,
                        amountMinorUnits = amountMinor,
                        dueDate = form.reminderDate,
                        notifyTime = form.reminderTime,
                        note = form.reminderNote.ifBlank { form.notes },
                        linkedType = form.type.name,
                        linkedId = savedTx.transactionId
                    ).onSuccess { rem ->
                        PaymentReminderWorker.scheduleForReminder(appContext, rem)
                        remSuffix = " Reminder set!"
                    }
                }
                _formState.value = _formState.value.copy(isSubmitting = false, errorMessage = null)
                _feedback.value = (if (form.existingId == null) "Transaction saved." else "Transaction updated.") + remSuffix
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
