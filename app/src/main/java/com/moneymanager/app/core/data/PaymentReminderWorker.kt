package com.moneymanager.app.core.data

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.device.LocalNotificationHelper
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.PaymentReminder
import com.moneymanager.app.core.storage.StorageRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * 100% offline WorkManager worker that posts local Android notifications for due
 * payment reminders, loan due dates, and borrowed amount reminders.
 * Strictly idempotent: each reminder notifies at most once per calendar day.
 */
@HiltWorker
class PaymentReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val storageRepository: StorageRepository
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val today = LocalDate.now()
            val todayIso = today.toString()
            val nowTime = LocalTime.now()
            val queue = storageRepository.getPaymentReminders()
            if (queue.isEmpty()) return Result.success()

            var changed = false
            val updated = queue.map { item ->
                val due = DateTimeUtils.parseLocalDate(item.dueDate)
                if (item.isDone || due == null || due.isAfter(today) || item.notifiedDate == todayIso) {
                    item
                } else {
                    val targetTime = parseNotifyTime(item.notifyTime)
                    val isDueNow = due.isBefore(today) || !nowTime.isBefore(targetTime)
                    if (!isDueNow) {
                        item
                    } else {
                        val amtText = item.amountMinorUnits?.takeIf { it > 0L }?.let {
                            " · ${MoneyFormatter.format(it, CurrencyCode.INR, maskBalance = false)}"
                        }.orEmpty()
                        val dueLabel = if (due.isBefore(today)) {
                            "Overdue (${DateTimeUtils.formatDate(item.dueDate)})"
                        } else {
                            "Due today (${DateTimeUtils.formatDate(item.dueDate)})"
                        }
                        val noteText = item.note?.takeIf { it.isNotBlank() }?.let { "\n$it" }.orEmpty()
                        val body = "$dueLabel$amtText$noteText"
                        val posted = LocalNotificationHelper.showReminderNotification(
                            context = applicationContext,
                            reminderId = item.reminderId,
                            title = "Payment Reminder: ${item.title}",
                            body = body
                        )
                        if (posted) {
                            changed = true
                            item.copy(notifiedDate = todayIso, updatedAt = DateTimeUtils.nowUtcIso())
                        } else {
                            item
                        }
                    }
                }
            }
            if (changed) {
                storageRepository.savePaymentReminders(updated)
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val PERIODIC_WORK_NAME = "money_manager_payment_reminders_periodic"
        const val ONE_TIME_WORK_PREFIX = "money_manager_payment_reminder_"

        fun parseNotifyTime(raw: String): LocalTime {
            val parts = raw.trim().split(":")
            val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
            val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
            return LocalTime.of(h, m)
        }

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<PaymentReminderWorker>(6, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun scheduleForReminder(context: Context, reminder: PaymentReminder) {
            if (reminder.isDone) {
                cancelForReminder(context, reminder.reminderId)
                return
            }
            val due = DateTimeUtils.parseLocalDate(reminder.dueDate) ?: return
            val targetDateTime = LocalDateTime.of(due, parseNotifyTime(reminder.notifyTime))
            val delayMs = Duration.between(LocalDateTime.now(), targetDateTime).toMillis().coerceAtLeast(0L)
            val request = OneTimeWorkRequestBuilder<PaymentReminderWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                "$ONE_TIME_WORK_PREFIX${reminder.reminderId}",
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        fun cancelForReminder(context: Context, reminderId: String) {
            WorkManager.getInstance(context).cancelUniqueWork("$ONE_TIME_WORK_PREFIX$reminderId")
        }
    }
}
