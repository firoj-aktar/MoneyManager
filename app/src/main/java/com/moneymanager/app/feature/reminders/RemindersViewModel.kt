package com.moneymanager.app.feature.reminders

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.data.PaymentReminderWorker
import com.moneymanager.app.core.device.LocalNotificationHelper
import com.moneymanager.app.core.model.AppSettings
import com.moneymanager.app.core.model.PaymentReminder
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

enum class ReminderFilter(val label: String) {
    UPCOMING("Pending"),
    OVERDUE("Overdue"),
    DONE("Done"),
    ALL("All")
}

data class RemindersUiState(
    val reminders: List<PaymentReminder> = emptyList(),
    val filtered: List<PaymentReminder> = emptyList(),
    val filter: ReminderFilter = ReminderFilter.UPCOMING,
    val settings: AppSettings = AppSettings(),
    val overdueCount: Int = 0,
    val pendingCount: Int = 0,
    val feedbackMessage: String? = null
)

@HiltViewModel
class RemindersViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val financeRepository: FinanceRepository
) : ViewModel() {

    private val _filter = MutableStateFlow(ReminderFilter.UPCOMING)
    private val _feedback = MutableStateFlow<String?>(null)

    val uiState: StateFlow<RemindersUiState> = combine(
        financeRepository.paymentReminders,
        financeRepository.snapshot,
        _filter,
        _feedback
    ) { reminders, snap, filter, feedback ->
        val today = LocalDate.now()
        val overdue = reminders.count {
            val d = DateTimeUtils.parseLocalDate(it.dueDate)
            !it.isDone && d != null && d.isBefore(today)
        }
        val pending = reminders.count { !it.isDone }
        val filtered = reminders.filter { r ->
            val d = DateTimeUtils.parseLocalDate(r.dueDate)
            when (filter) {
                ReminderFilter.UPCOMING -> !r.isDone
                ReminderFilter.OVERDUE -> !r.isDone && d != null && d.isBefore(today)
                ReminderFilter.DONE -> r.isDone
                ReminderFilter.ALL -> true
            }
        }.sortedWith(compareBy<PaymentReminder> { it.isDone }.thenBy { it.dueDate }.thenBy { it.notifyTime })

        RemindersUiState(
            reminders = reminders,
            filtered = filtered,
            filter = filter,
            settings = snap.settings,
            overdueCount = overdue,
            pendingCount = pending,
            feedbackMessage = feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RemindersUiState()
    )

    fun setFilter(filter: ReminderFilter) {
        _filter.value = filter
    }

    fun saveReminder(
        existingId: String?,
        title: String,
        amountInput: String,
        dueDate: String,
        notifyTimes: List<String>,
        note: String
    ) {
        val amountMinor = if (amountInput.isBlank()) null else MoneyFormatter.parseToMinorUnits(amountInput)
        if (amountInput.isNotBlank() && (amountMinor == null || amountMinor <= 0L)) {
            _feedback.value = "Enter a valid amount or leave blank."
            return
        }
        val futureErr = PaymentReminderWorker.validateFutureDateTime(dueDate, notifyTimes)
        if (futureErr != null) {
            _feedback.value = futureErr
            return
        }
        viewModelScope.launch {
            val cleanedSlots = notifyTimes
                .mapNotNull { PaymentReminderWorker.normalizeHHmm(it) }
                .distinct()
                .sorted()
                .take(6)
            financeRepository.savePaymentReminder(
                existingId = existingId,
                title = title,
                amountMinorUnits = amountMinor,
                dueDate = dueDate,
                notifyTime = cleanedSlots.first(),
                notifyTimes = cleanedSlots,
                note = note,
                linkedType = "CUSTOM"
            ).onSuccess { saved ->
                PaymentReminderWorker.scheduleForReminder(appContext, saved)
                _feedback.value = if (existingId == null) {
                    "Notification reminder scheduled (${cleanedSlots.size}x/day)."
                } else {
                    "Reminder updated (${cleanedSlots.size}x/day)."
                }
            }.onFailure {
                _feedback.value = it.message ?: "Could not save reminder."
            }
        }
    }

    fun toggleDone(reminder: PaymentReminder, done: Boolean) {
        viewModelScope.launch {
            financeRepository.setPaymentReminderDone(reminder.reminderId, done)
                .onSuccess { updated ->
                    PaymentReminderWorker.scheduleForReminder(appContext, updated)
                    _feedback.value = if (done) "Marked done." else "Reopened reminder."
                }
                .onFailure { _feedback.value = it.message ?: "Could not update reminder." }
        }
    }

    fun deleteReminder(reminderId: String) {
        viewModelScope.launch {
            financeRepository.deletePaymentReminder(reminderId)
                .onSuccess {
                    PaymentReminderWorker.cancelForReminder(appContext, reminderId)
                    _feedback.value = "Reminder deleted."
                }
                .onFailure { _feedback.value = it.message ?: "Could not delete reminder." }
        }
    }

    fun testNotification(reminder: PaymentReminder) {
        val amtText = reminder.amountMinorUnits?.let {
            " · ${MoneyFormatter.format(it, uiState.value.settings.currency)}"
        }.orEmpty()
        val ok = LocalNotificationHelper.showReminderNotification(
            context = appContext,
            reminderId = "test_${reminder.reminderId}",
            title = "Payment Reminder: ${reminder.title}",
            body = "Due ${DateTimeUtils.formatDate(reminder.dueDate, uiState.value.settings.dateFormat)}$amtText"
        )
        _feedback.value = if (ok) "Test notification sent!" else "Allow notification permission to show alerts."
    }

    fun postFeedback(msg: String) {
        _feedback.value = msg
    }

    fun consumeFeedback() {
        _feedback.value = null
    }
}
