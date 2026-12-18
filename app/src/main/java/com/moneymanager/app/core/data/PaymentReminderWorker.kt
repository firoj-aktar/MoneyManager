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
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * 100% offline WorkManager worker that posts local Android notifications for:
 * 1. Payment reminders, loan due dates, and borrowed amount reminders (1..6 custom clock slots/day).
 * 2. Optional Daily Expense Reminder ("Don't forget to record today's expenses!").
 *
 * Strictly idempotent: each reminder slot notifies at most once per `(dueDate, HH:mm)` slot key,
 * and the Daily Expense Reminder notifies at most once per calendar day.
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

            // 1. Multi-slot Payment Reminders
            val queue = storageRepository.getPaymentReminders()
            if (queue.isNotEmpty()) {
                var changed = false
                val updated = queue.map { item ->
                    val due = DateTimeUtils.parseLocalDate(item.dueDate)
                    if (item.isDone || due == null || due.isAfter(today)) {
                        item
                    } else {
                        val slots = effectiveNotifyTimes(item)
                        val sentSlots = item.notifiedSlotKeys.toMutableSet()
                        var itemChanged = false
                        var newlyNotified = false

                        for (slot in slots) {
                            val slotKey = "${item.dueDate}_$slot"
                            if (slotKey in sentSlots) continue
                            // Backward compatibility with legacy single-slot reminders already notified today
                            if (item.notifiedSlotKeys.isEmpty() && item.notifiedDate == todayIso && slot == item.notifyTime) {
                                sentSlots.add(slotKey)
                                itemChanged = true
                                continue
                            }
                            val targetTime = parseNotifyTime(slot)
                            val isDueNow = due.isBefore(today) || !nowTime.isBefore(targetTime)
                            if (!isDueNow) continue

                            val amtText = item.amountMinorUnits?.takeIf { it > 0L }?.let {
                                " · ${MoneyFormatter.format(it, CurrencyCode.INR, maskBalance = false)}"
                            }.orEmpty()
                            val dueLabel = if (due.isBefore(today)) {
                                "Overdue (${DateTimeUtils.formatDate(item.dueDate)})"
                            } else {
                                "Due today (${DateTimeUtils.formatDate(item.dueDate)} at ${formatTime12h(slot)})"
                            }
                            val noteText = item.note?.takeIf { it.isNotBlank() }?.let { "\n$it" }.orEmpty()
                            val body = "$dueLabel$amtText$noteText"
                            val posted = LocalNotificationHelper.showReminderNotification(
                                context = applicationContext,
                                reminderId = "${item.reminderId}_$slot",
                                title = "Payment Reminder: ${item.title}",
                                body = body
                            )
                            if (posted) {
                                sentSlots.add(slotKey)
                                itemChanged = true
                                newlyNotified = true
                            }
                            // For overdue reminders, send only one catch-up alert per worker run for remaining slots today.
                            if (due.isBefore(today) && newlyNotified) {
                                break
                            }
                        }

                        if (itemChanged) {
                            changed = true
                            item.copy(
                                notifiedDate = if (newlyNotified) todayIso else item.notifiedDate,
                                notifiedSlotKeys = sentSlots.sorted(),
                                updatedAt = DateTimeUtils.nowUtcIso()
                            )
                        } else {
                            item
                        }
                    }
                }
                if (changed) {
                    storageRepository.savePaymentReminders(updated)
                }
            }

            // 2. Daily "Add Today's Expenses" Reminder (strictly idempotent per calendar day)
            val dailyCfg = storageRepository.getDailyExpenseReminderConfig()
            if (dailyCfg.enabled && dailyCfg.lastNotifiedDate != todayIso) {
                val targetTime = parseNotifyTime(dailyCfg.notifyTime)
                if (!nowTime.isBefore(targetTime)) {
                    val posted = LocalNotificationHelper.showReminderNotification(
                        context = applicationContext,
                        reminderId = DAILY_EXPENSE_NOTIFICATION_ID,
                        title = "Daily Expense Reminder",
                        body = "Don't forget to record today's expenses & income in Money Manager!"
                    )
                    if (posted) {
                        storageRepository.saveDailyExpenseReminderConfig(
                            dailyCfg.copy(
                                lastNotifiedDate = todayIso,
                                updatedAt = DateTimeUtils.nowUtcIso()
                            )
                        )
                    }
                }
            }

            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val PERIODIC_WORK_NAME = "money_manager_payment_reminders_periodic"
        const val ONE_TIME_WORK_PREFIX = "money_manager_payment_reminder_"
        const val DAILY_EXPENSE_WORK_NAME = "money_manager_daily_expense_reminder"
        const val DAILY_EXPENSE_NOTIFICATION_ID = "daily_expense_reminder_alert"

        private val twelveHourFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

        fun parseNotifyTime(raw: String): LocalTime {
            val parts = raw.trim().split(":")
            val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
            val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
            return LocalTime.of(h, m)
        }

        fun formatTime24h(hour: Int, minute: Int): String =
            String.format(Locale.ENGLISH, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

        fun formatTime12h(rawHHmm: String): String =
            parseNotifyTime(rawHHmm).format(twelveHourFormatter)

        fun effectiveNotifyTimes(reminder: PaymentReminder): List<String> {
            val cleaned = reminder.notifyTimes
                .mapNotNull { normalizeHHmm(it) }
                .distinct()
                .sorted()
                .take(6)
            if (cleaned.isNotEmpty()) return cleaned
            return listOf(normalizeHHmm(reminder.notifyTime) ?: "09:00")
        }

        fun normalizeHHmm(raw: String): String? {
            val parts = raw.trim().split(":")
            if (parts.size != 2) return null
            val h = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            if (h !in 0..23 || m !in 0..59) return null
            return formatTime24h(h, m)
        }

        /**
         * Validates that a reminder is strictly in the future:
         * - Rejects dates before today.
         * - For today, requires at least one chosen slot strictly after current clock time.
         */
        fun validateFutureDateTime(
            dueDateIso: String,
            notifyTimes: List<String>,
            today: LocalDate = LocalDate.now(),
            nowTime: LocalTime = LocalTime.now()
        ): String? {
            val due = DateTimeUtils.parseLocalDate(dueDateIso)
                ?: return "Pick a valid future date."
            if (due.isBefore(today)) {
                return "Choose today (with a future time) or a future date."
            }
            val cleaned = notifyTimes.mapNotNull { normalizeHHmm(it) }.distinct()
            if (cleaned.isEmpty()) {
                return "Select at least one alert time."
            }
            if (due == today && cleaned.none { parseNotifyTime(it).isAfter(nowTime) }) {
                return "Pick a future clock time after ${nowTime.format(twelveHourFormatter)}."
            }
            return null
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
            cancelForReminder(context, reminder.reminderId)
            if (reminder.isDone) return
            val due = DateTimeUtils.parseLocalDate(reminder.dueDate) ?: return
            val slots = effectiveNotifyTimes(reminder)
            val now = LocalDateTime.now()
            val wm = WorkManager.getInstance(context)
            slots.forEachIndexed { idx, hhmm ->
                val targetDateTime = LocalDateTime.of(due, parseNotifyTime(hhmm))
                val delayMs = Duration.between(now, targetDateTime).toMillis().coerceAtLeast(0L)
                val request = OneTimeWorkRequestBuilder<PaymentReminderWorker>()
                    .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                    .build()
                wm.enqueueUniqueWork(
                    "${ONE_TIME_WORK_PREFIX}${reminder.reminderId}_$idx",
                    ExistingWorkPolicy.REPLACE,
                    request
                )
            }
        }

        fun cancelForReminder(context: Context, reminderId: String) {
            val wm = WorkManager.getInstance(context)
            wm.cancelUniqueWork("$ONE_TIME_WORK_PREFIX$reminderId")
            for (idx in 0 until 6) {
                wm.cancelUniqueWork("${ONE_TIME_WORK_PREFIX}${reminderId}_$idx")
            }
        }

        /**
         * Schedules (or cancels) the repeating daily "Add Today's Expenses" notification at [timeHHmm].
         * Uses a 24-hour PeriodicWorkRequest anchored via initial delay to the next occurrence of [timeHHmm].
         */
        fun scheduleDailyExpenseReminder(context: Context, enabled: Boolean, timeHHmm: String) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork(DAILY_EXPENSE_WORK_NAME)
                return
            }
            val targetTime = parseNotifyTime(timeHHmm)
            val now = LocalDateTime.now()
            var nextRun = LocalDateTime.of(now.toLocalDate(), targetTime)
            if (!nextRun.isAfter(now)) {
                nextRun = nextRun.plusDays(1)
            }
            val initialDelayMs = Duration.between(now, nextRun).toMillis().coerceAtLeast(0L)
            val request = PeriodicWorkRequestBuilder<PaymentReminderWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
                .build()
            wm.enqueueUniquePeriodicWork(
                DAILY_EXPENSE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
