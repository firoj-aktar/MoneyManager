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
import com.moneymanager.app.core.device.SmsSendResult
import com.moneymanager.app.core.device.SmsSender
import com.moneymanager.app.core.domain.MessMessageFormatter
import com.moneymanager.app.core.model.SmsDeliveryStatus
import com.moneymanager.app.core.storage.StorageRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * Offline WorkManager job that dispatches due Friend Lent & Borrow reminder SMS messages
 * directly via the phone's SIM card.
 *
 * Reads ONLY the Android Keystore AES-256-GCM encrypted `sms-schedules.enc` queue so due
 * reminders can still fire even if the app UI is locked/closed (while the user remains signed in).
 * Strictly idempotent: each reminder schedule is flagged `sent = true` immediately upon send.
 */
@HiltWorker
class FriendReminderSmsWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val storageRepository: StorageRepository,
    private val smsSender: SmsSender,
    private val financeRepository: FinanceRepository
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val today = LocalDate.now()
            val nowTime = LocalTime.now()
            val schedules = storageRepository.getSmsSchedules()
            if (schedules.isEmpty()) return Result.success()

            var anyChanged = false
            val updated = schedules.map { item ->
                val due = DateTimeUtils.parseLocalDate(item.dueDate)
                if (!item.enabled || item.sent || due == null || due.isAfter(today)) {
                    item
                } else {
                    val slots = item.sendTimes
                        .mapNotNull { raw -> parseSlotTime(raw)?.let { raw.trim() } }
                        .distinct()
                        .sorted()
                        .ifEmpty { listOf("09:00") }
                    val sentSet = item.sentSlotKeys.toMutableSet()
                    var itemChanged = false
                    var lastSentAt = item.sentAt
                    var lastStatus = item.lastStatus
                    var lastError = item.lastError

                    for (slot in slots) {
                        val slotKey = "${item.dueDate}_$slot"
                        if (slotKey in sentSet) continue
                        val slotLocalTime = parseSlotTime(slot) ?: LocalTime.of(9, 0)
                        // Fire if overdue (due < today) OR due today and current time has reached the chosen slot time.
                        val isSlotDue = due.isBefore(today) || !nowTime.isBefore(slotLocalTime)
                        if (!isSlotDue) continue

                        when (val result = smsSender.sendSms(item.phoneNumber, item.message)) {
                            is SmsSendResult.Sent -> {
                                sentSet.add(slotKey)
                                lastSentAt = result.sentAtIso
                                lastStatus = SmsDeliveryStatus.SENT
                                lastError = null
                                itemChanged = true
                            }
                            SmsSendResult.PermissionDenied -> {
                                lastStatus = SmsDeliveryStatus.PERMISSION_REQUIRED
                                lastError = "Grant SMS permission to auto-send reminders via SIM."
                                itemChanged = true
                                break
                            }
                            is SmsSendResult.Failed -> {
                                lastStatus = SmsDeliveryStatus.FAILED
                                lastError = result.reason
                                itemChanged = true
                                break
                            }
                        }
                    }

                    if (itemChanged) {
                        anyChanged = true
                        val allDone = slots.all { "${item.dueDate}_$it" in sentSet }
                        item.copy(
                            sent = allDone,
                            sentSlotKeys = sentSet.sorted(),
                            sentAt = lastSentAt,
                            lastStatus = lastStatus,
                            lastError = lastError,
                            updatedAt = DateTimeUtils.nowUtcIso()
                        )
                    } else {
                        item
                    }
                }
            }

            if (anyChanged) {
                storageRepository.saveSmsSchedules(updated)
                runCatching { financeRepository.syncFriendSmsStatusesIfUnlocked() }
            }

            // Also dispatch any due automatic Mess Manager reminder broadcasts to unpaid members.
            processDueMessSmsBroadcasts(today)

            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private suspend fun processDueMessSmsBroadcasts(today: LocalDate) {
        val queues = storageRepository.getMessSmsQueues()
        if (queues.isEmpty()) return
        var anyMessChanged = false
        val updatedQueues = queues.map { queue ->
            if (!queue.autoSmsEnabled || queue.unpaidMembers.isEmpty()) {
                queue
            } else if (!MessMessageFormatter.isAutoBroadcastDue(
                    reminderStartDay = queue.reminderStartDay,
                    repeatIntervalDays = queue.repeatIntervalDays,
                    lastBroadcastDateIso = queue.lastBroadcastDate,
                    today = today
                )
            ) {
                queue
            } else {
                var queueChanged = false
                var sentAny = false
                val updatedMembers = queue.unpaidMembers.map { m ->
                    val rendered = MessMessageFormatter.renderTemplate(
                        template = queue.reminderTemplate,
                        memberName = m.name,
                        messName = queue.messName,
                        formattedAmount = m.formattedAmount,
                        monthLabel = queue.monthLabel,
                        dueDateLabel = queue.dueDateLabel,
                        customFieldValues = m.customFieldValues
                    )
                    when (val res = smsSender.sendSms(m.phoneNumber, rendered)) {
                        is SmsSendResult.Sent -> {
                            queueChanged = true
                            sentAny = true
                            m.copy(
                                lastSentDate = today.toString(),
                                lastSentAt = res.sentAtIso,
                                lastStatus = SmsDeliveryStatus.SENT,
                                lastError = null
                            )
                        }
                        SmsSendResult.PermissionDenied -> {
                            queueChanged = true
                            m.copy(
                                lastStatus = SmsDeliveryStatus.PERMISSION_REQUIRED,
                                lastError = "Grant SMS permission to send Mess reminders via SIM."
                            )
                        }
                        is SmsSendResult.Failed -> {
                            queueChanged = true
                            m.copy(
                                lastStatus = SmsDeliveryStatus.FAILED,
                                lastError = res.reason
                            )
                        }
                    }
                }
                if (queueChanged) {
                    anyMessChanged = true
                    queue.copy(
                        lastBroadcastDate = if (sentAny) today.toString() else queue.lastBroadcastDate,
                        unpaidMembers = updatedMembers,
                        updatedAt = DateTimeUtils.nowUtcIso()
                    )
                } else queue
            }
        }
        if (anyMessChanged) {
            storageRepository.saveMessSmsQueues(updatedQueues)
            runCatching { financeRepository.syncMessSmsStatusesIfUnlocked() }
        }
    }

    companion object {
        const val PERIODIC_WORK_NAME = "money_manager_friend_sms_periodic"
        const val ONE_TIME_WORK_PREFIX = "money_manager_friend_sms_due_"

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<FriendReminderSmsWorker>(6, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        private fun parseSlotTime(hhmm: String): LocalTime? = runCatching {
            val parts = hhmm.trim().split(":")
            if (parts.size != 2) return null
            LocalTime.of(parts[0].toInt().coerceIn(0, 23), parts[1].toInt().coerceIn(0, 59))
        }.getOrNull()

        /**
         * Schedules a targeted exact-time check for each chosen slot (1..6 times per day)
         * on [dueDateIso] so auto-SMS triggers promptly at each selected hour and minute.
         */
        fun scheduleForDueDate(
            context: Context,
            loanId: String,
            dueDateIso: String,
            sendTimes: List<String> = listOf("09:00")
        ) {
            cancelForLoan(context, loanId)
            val due = DateTimeUtils.parseLocalDate(dueDateIso) ?: return
            val slots = sendTimes
                .mapNotNull { t -> parseSlotTime(t)?.let { t.trim() to it } }
                .distinctBy { it.first }
                .sortedBy { it.second }
                .take(6)
                .ifEmpty { listOf("09:00" to LocalTime.of(9, 0)) }
            val now = LocalDateTime.now()
            val wm = WorkManager.getInstance(context)
            slots.forEachIndexed { idx, (_, localTime) ->
                val targetTime = due.atTime(localTime)
                val delayMillis = Duration.between(now, targetTime).toMillis().coerceAtLeast(0L)
                val request = OneTimeWorkRequestBuilder<FriendReminderSmsWorker>()
                    .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                    .build()
                wm.enqueueUniqueWork(
                    "${ONE_TIME_WORK_PREFIX}${loanId}_$idx",
                    ExistingWorkPolicy.REPLACE,
                    request
                )
            }
        }

        fun cancelForLoan(context: Context, loanId: String) {
            val wm = WorkManager.getInstance(context)
            wm.cancelUniqueWork("$ONE_TIME_WORK_PREFIX$loanId")
            for (idx in 0 until 6) {
                wm.cancelUniqueWork("${ONE_TIME_WORK_PREFIX}${loanId}_$idx")
            }
        }
    }
}
