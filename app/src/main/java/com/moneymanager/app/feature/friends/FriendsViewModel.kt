package com.moneymanager.app.feature.friends

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.data.FriendReminderSmsWorker
import com.moneymanager.app.core.data.PaymentReminderWorker
import com.moneymanager.app.core.device.ContactEntry
import com.moneymanager.app.core.device.ContactsReader
import com.moneymanager.app.core.device.SmsSendResult
import com.moneymanager.app.core.domain.FinancialCalculator
import com.moneymanager.app.core.domain.FriendLoanSmsFormatter
import com.moneymanager.app.core.domain.FriendLoanSummary
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.AppSettings
import com.moneymanager.app.core.model.FriendLoan
import com.moneymanager.app.core.model.FriendLoanType
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class FriendLoanFilter(val label: String) {
    ALL("All"),
    LENT("Lent"),
    BORROWED("Borrowed"),
    SETTLED("Settled")
}

data class SmsFallbackRequest(
    val phoneNumber: String,
    val message: String,
    val friendName: String
)

data class FriendLoanFormInput(
    val existingId: String? = null,
    val loanType: FriendLoanType = FriendLoanType.LENT,
    val friendName: String = "",
    val phoneNumber: String = "",
    val isFromContacts: Boolean = false,
    val amountInput: String = "",
    val accountId: String = "",
    val loanDate: String = DateTimeUtils.todayIso(),
    val dueDate: String = "",
    val notes: String = "",
    val autoSmsEnabled: Boolean = true,
    val reminderAfterDaysInput: String = "7",
    val autoSmsTimes: List<String> = listOf("09:00"),
    val customSmsMessage: String = "",
    val sendSmsNow: Boolean = false,
    val setPhoneNotification: Boolean = false,
    val isPaidDirectlyForBorrower: Boolean = false
)

data class FriendsUiState(
    val loans: List<FriendLoan> = emptyList(),
    val filteredLoans: List<FriendLoan> = emptyList(),
    val activeAccounts: List<Account> = emptyList(),
    val accountsById: Map<String, Account> = emptyMap(),
    val summary: FriendLoanSummary = FriendLoanSummary(0L, 0L, 0L, 0, 0, 0, 0),
    val settings: AppSettings = AppSettings(),
    val balanceMasked: Boolean = false,
    val lentMasked: Boolean = false,
    val borrowedMasked: Boolean = false,
    val filter: FriendLoanFilter = FriendLoanFilter.ALL,
    val searchQuery: String = "",
    val contacts: List<ContactEntry> = emptyList(),
    val isLoadingContacts: Boolean = false,
    val sendingLoanId: String? = null,
    val feedbackMessage: String? = null,
    val smsFallbackRequest: SmsFallbackRequest? = null,
    val postPaymentSmsPrompt: Pair<FriendLoan, String>? = null
)

private data class FriendsLocalState(
    val filter: FriendLoanFilter = FriendLoanFilter.ALL,
    val searchQuery: String = "",
    val contacts: List<ContactEntry> = emptyList(),
    val isLoadingContacts: Boolean = false,
    val sendingLoanId: String? = null,
    val feedbackMessage: String? = null,
    val smsFallbackRequest: SmsFallbackRequest? = null,
    val postPaymentSmsPrompt: Pair<FriendLoan, String>? = null
)

@HiltViewModel
class FriendsViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val financeRepository: FinanceRepository
) : ViewModel() {

    private val localState = MutableStateFlow(FriendsLocalState())

    val uiState: StateFlow<FriendsUiState> = combine(
        financeRepository.snapshot,
        financeRepository.visibility,
        localState
    ) { snapshot, vis, local ->
        val loans = snapshot.friendLoans.sortedWith(
            compareBy<FriendLoan> { it.isSettled }
                .thenByDescending { it.loanDate }
                .thenByDescending { it.createdAt }
        )
        val q = local.searchQuery.trim().lowercase()
        val filtered = loans.filter { loan ->
            val matchesFilter = when (local.filter) {
                FriendLoanFilter.ALL -> true
                FriendLoanFilter.LENT -> !loan.isSettled && loan.loanType == FriendLoanType.LENT
                FriendLoanFilter.BORROWED -> !loan.isSettled && loan.loanType == FriendLoanType.BORROWED
                FriendLoanFilter.SETTLED -> loan.isSettled
            }
            val matchesSearch = q.isEmpty() ||
                loan.friendName.lowercase().contains(q) ||
                loan.phoneNumber.lowercase().contains(q) ||
                loan.notes.orEmpty().lowercase().contains(q)
            matchesFilter && matchesSearch
        }
        val liveAccounts = snapshot.accounts.map { acc ->
            val liveBal = FinancialCalculator.calculateAccountBalance(
                account = acc,
                allTransactions = snapshot.transactions,
                friendLoans = snapshot.friendLoans,
                messPayments = snapshot.messData.payments
            )
            acc.copy(currentBalanceMinorUnits = liveBal)
        }
        FriendsUiState(
            loans = loans,
            filteredLoans = filtered,
            activeAccounts = liveAccounts.filter { it.isActive },
            accountsById = liveAccounts.associateBy { it.accountId },
            summary = FinancialCalculator.calculateFriendLoanSummary(loans),
            settings = snapshot.settings,
            balanceMasked = vis.friendsTotalHidden,
            lentMasked = vis.friendsLentHidden,
            borrowedMasked = vis.friendsBorrowedHidden,
            filter = local.filter,
            searchQuery = local.searchQuery,
            contacts = local.contacts,
            isLoadingContacts = local.isLoadingContacts,
            sendingLoanId = local.sendingLoanId,
            feedbackMessage = local.feedbackMessage,
            smsFallbackRequest = local.smsFallbackRequest,
            postPaymentSmsPrompt = local.postPaymentSmsPrompt
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FriendsUiState()
    )

    fun setFilter(filter: FriendLoanFilter) {
        localState.value = localState.value.copy(filter = filter)
    }

    fun setSearchQuery(query: String) {
        localState.value = localState.value.copy(searchQuery = query)
    }

    fun togglePrivacyMask() {
        financeRepository.toggleFriendsTotalVisibility()
    }

    fun toggleLentVisibility() {
        financeRepository.toggleFriendsLentVisibility()
    }

    fun toggleBorrowedVisibility() {
        financeRepository.toggleFriendsBorrowedVisibility()
    }

    fun toggleLoanVisibility(loanId: String) {
        viewModelScope.launch {
            financeRepository.toggleFriendLoanAmountVisibility(loanId)
        }
    }

    fun loadContacts(query: String = "") {
        viewModelScope.launch {
            localState.value = localState.value.copy(isLoadingContacts = true)
            val list = ContactsReader.searchContacts(appContext, query)
            localState.value = localState.value.copy(contacts = list, isLoadingContacts = false)
        }
    }

    fun saveLoan(input: FriendLoanFormInput) {
        val amountMinor = MoneyFormatter.parseToMinorUnits(input.amountInput)
        if (amountMinor == null || amountMinor <= 0L) {
            postFeedback("Enter a valid amount greater than zero.")
            return
        }
        val days = input.reminderAfterDaysInput.toIntOrNull()?.coerceIn(1, 365) ?: 7
        val customMsg = input.customSmsMessage.trim().takeIf { it.isNotEmpty() }

        viewModelScope.launch {
            val result = if (input.existingId == null) {
                financeRepository.createFriendLoan(
                    loanType = input.loanType,
                    friendName = input.friendName,
                    rawPhoneNumber = input.phoneNumber,
                    isFromContacts = input.isFromContacts,
                    amountMinorUnits = amountMinor,
                    accountId = input.accountId,
                    loanDate = input.loanDate,
                    notes = input.notes,
                    autoSmsEnabled = input.autoSmsEnabled,
                    reminderAfterDays = days,
                    customSmsMessage = customMsg,
                    sendSmsNow = input.sendSmsNow,
                    autoSmsTimes = input.autoSmsTimes,
                    isPaidDirectlyForBorrower = input.isPaidDirectlyForBorrower,
                    dueDate = input.dueDate
                )
            } else {
                financeRepository.updateFriendLoan(
                    loanId = input.existingId,
                    loanType = input.loanType,
                    friendName = input.friendName,
                    rawPhoneNumber = input.phoneNumber,
                    isFromContacts = input.isFromContacts,
                    amountMinorUnits = amountMinor,
                    accountId = input.accountId,
                    loanDate = input.loanDate,
                    notes = input.notes,
                    autoSmsEnabled = input.autoSmsEnabled,
                    reminderAfterDays = days,
                    customSmsMessage = customMsg,
                    autoSmsTimes = input.autoSmsTimes,
                    isPaidDirectlyForBorrower = input.isPaidDirectlyForBorrower,
                    dueDate = input.dueDate
                )
            }

            result.onSuccess { loan ->
                if (loan.autoSmsEnabled && loan.reminderDate != null && !loan.isSettled) {
                    FriendReminderSmsWorker.scheduleForDueDate(
                        appContext,
                        loan.loanId,
                        loan.reminderDate,
                        loan.autoSmsTimes
                    )
                } else {
                    FriendReminderSmsWorker.cancelForLoan(appContext, loan.loanId)
                }
                if (input.setPhoneNotification && loan.reminderDate != null && !loan.isSettled) {
                    val label = if (loan.loanType == FriendLoanType.BORROWED) "Repay ${loan.friendName}" else "Collect from ${loan.friendName}"
                    financeRepository.savePaymentReminder(
                        title = label,
                        amountMinorUnits = loan.amountMinorUnits,
                        dueDate = loan.reminderDate,
                        notifyTime = "09:00",
                        note = loan.notes,
                        linkedType = if (loan.loanType == FriendLoanType.BORROWED) "LOAN_BORROWED" else "LOAN_LENT",
                        linkedId = loan.loanId
                    ).onSuccess { rem ->
                        PaymentReminderWorker.scheduleForReminder(appContext, rem)
                    }
                }
                val smsNote = when {
                    input.sendSmsNow && loan.smsStatus == com.moneymanager.app.core.model.SmsDeliveryStatus.SENT ->
                        " · SMS sent via SIM!"
                    input.sendSmsNow && loan.smsStatus == com.moneymanager.app.core.model.SmsDeliveryStatus.PERMISSION_REQUIRED -> {
                        val settings = uiState.value.settings
                        val fallbackMsg = FriendLoanSmsFormatter.resolveSmsMessage(loan, settings.currency, settings.dateFormat)
                        localState.value = localState.value.copy(
                            smsFallbackRequest = SmsFallbackRequest(loan.phoneNumber, fallbackMsg, loan.friendName)
                        )
                        " · Grant SMS permission to send directly."
                    }
                    input.sendSmsNow && loan.lastSmsError != null -> " · SMS failed: ${loan.lastSmsError}"
                    loan.autoSmsEnabled && loan.reminderDate != null ->
                        " · Auto-SMS set for ${DateTimeUtils.formatDate(loan.reminderDate, uiState.value.settings.dateFormat)} (${loan.autoSmsTimes.size}x/day)"
                    else -> ""
                }
                val feedbackPrefix = when {
                    input.existingId != null -> "Entry updated"
                    loan.entries.size > 1 -> "Added to existing ${loan.friendName} record (Total: ${MoneyFormatter.format(loan.amountMinorUnits, uiState.value.settings.currency, maskBalance = false)})"
                    else -> "${loan.loanType.shortLabel} entry saved"
                }
                postFeedback(feedbackPrefix + smsNote)
            }.onFailure { err ->
                postFeedback(err.message ?: "Could not save entry.")
            }
        }
    }

    fun addPayment(
        loanId: String,
        amountInput: String,
        accountId: String,
        paymentDate: String,
        note: String
    ) {
        val amountMinor = MoneyFormatter.parseToMinorUnits(amountInput)
        if (amountMinor == null || amountMinor <= 0L) {
            postFeedback("Enter a valid repayment amount.")
            return
        }
        viewModelScope.launch {
            financeRepository.addFriendLoanPayment(loanId, amountMinor, accountId, paymentDate, note)
                .onSuccess { updated ->
                    val settings = uiState.value.settings
                    val hasValidPhone = FriendLoanSmsFormatter.isValidPhoneNumber(updated.phoneNumber)
                    if (updated.isSettled) {
                        FriendReminderSmsWorker.cancelForLoan(appContext, updated.loanId)
                        postFeedback("${updated.friendName} marked settled! Auto-SMS cancelled.")
                    } else {
                        postFeedback("Payment recorded and bank/cash balance updated.")
                    }
                    if (hasValidPhone) {
                        val suggestedSms = FriendLoanSmsFormatter.buildPartialPaymentMessage(
                            loan = updated,
                            justPaidMinorUnits = amountMinor,
                            paymentDateIso = paymentDate,
                            currency = settings.currency,
                            dateFormat = settings.dateFormat,
                            paymentNote = note
                        )
                        localState.value = localState.value.copy(
                            postPaymentSmsPrompt = updated to suggestedSms
                        )
                    }
                }
                .onFailure { err ->
                    postFeedback(err.message ?: "Could not record payment.")
                }
        }
    }

    fun deleteLoan(loanId: String) {
        viewModelScope.launch {
            financeRepository.deleteFriendLoan(loanId)
                .onSuccess {
                    FriendReminderSmsWorker.cancelForLoan(appContext, loanId)
                    postFeedback("Entry deleted and balance updated.")
                }
                .onFailure { err ->
                    postFeedback(err.message ?: "Could not delete entry.")
                }
        }
    }

    fun sendSmsNow(loan: FriendLoan, customMessage: String? = null) {
        viewModelScope.launch {
            localState.value = localState.value.copy(sendingLoanId = loan.loanId)
            val result = financeRepository.sendFriendLoanSmsNow(loan.loanId, customMessage)
            localState.value = localState.value.copy(sendingLoanId = null)

            result.onSuccess { sendRes ->
                when (sendRes) {
                    is SmsSendResult.Sent -> {
                        postFeedback("SMS sent to ${loan.friendName} (${loan.phoneNumber}) via SIM.")
                    }
                    SmsSendResult.PermissionDenied -> {
                        val settings = uiState.value.settings
                        val fallbackMsg = customMessage?.trim()?.takeIf { it.isNotEmpty() }
                            ?: FriendLoanSmsFormatter.resolveSmsMessage(loan, settings.currency, settings.dateFormat)
                        localState.value = localState.value.copy(
                            smsFallbackRequest = SmsFallbackRequest(loan.phoneNumber, fallbackMsg, loan.friendName),
                            feedbackMessage = "SMS permission needed for direct SIM send."
                        )
                    }
                    is SmsSendResult.Failed -> {
                        postFeedback("SMS failed: ${sendRes.reason}")
                    }
                }
            }.onFailure { err ->
                postFeedback(err.message ?: "Could not send SMS.")
            }
        }
    }

    fun consumeFeedback() {
        localState.value = localState.value.copy(feedbackMessage = null)
    }

    fun dismissPostPaymentSmsPrompt() {
        localState.value = localState.value.copy(postPaymentSmsPrompt = null)
    }

    fun dismissSmsFallback() {
        localState.value = localState.value.copy(smsFallbackRequest = null)
    }

    fun postFeedback(message: String) {
        localState.value = localState.value.copy(feedbackMessage = message)
    }
}
