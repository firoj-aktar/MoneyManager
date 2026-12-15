package com.moneymanager.app.core.domain

import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DateFormatPreference
import com.moneymanager.app.core.model.MessData
import com.moneymanager.app.core.model.MessMember
import com.moneymanager.app.core.model.MessPaymentRecord
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

data class MessMonthSummary(
    val monthKey: String,
    val activeMemberCount: Int,
    val paidCount: Int,
    val unpaidCount: Int,
    val totalExpectedMinorUnits: Long,
    val totalCollectedMinorUnits: Long,
    val totalPendingMinorUnits: Long
)

/**
 * Pure domain helpers for Mess Manager calculations, SMS placeholder templates,
 * and idempotent monthly reminder schedule checks.
 */
object MessMessageFormatter {

    fun ordinal(day: Int): String = when {
        day in 11..13 -> "${day}th"
        day % 10 == 1 -> "${day}st"
        day % 10 == 2 -> "${day}nd"
        day % 10 == 3 -> "${day}rd"
        else -> "${day}th"
    }

    fun formatMonthLabel(monthKey: String): String {
        val ym = runCatching { YearMonth.parse(monthKey) }.getOrNull() ?: return monthKey
        return DateTimeUtils.formatMonthYear(ym, full = true)
    }

    fun formatDueDateLabel(monthKey: String, dueDay: Int, dateFormat: DateFormatPreference = DateFormatPreference.DD_MMM_YYYY): String {
        val ym = runCatching { YearMonth.parse(monthKey) }.getOrNull() ?: return "${ordinal(dueDay)} of month"
        val day = dueDay.coerceIn(1, ym.lengthOfMonth())
        return DateTimeUtils.formatDate(ym.atDay(day), dateFormat)
    }

    fun renderTemplate(
        template: String,
        memberName: String,
        messName: String,
        formattedAmount: String,
        monthLabel: String,
        dueDateLabel: String,
        customFieldValues: Map<String, String> = emptyMap()
    ): String {
        var result = template
            .replace("{name}", memberName.trim().ifBlank { "Member" })
            .replace("{mess}", messName.trim().ifBlank { "Group" })
            .replace("{amount}", formattedAmount)
            .replace("{month}", monthLabel)
            .replace("{dueDate}", dueDateLabel)
        for ((k, v) in customFieldValues) {
            result = result.replace("{$k}", v.trim())
        }
        return result
    }

    fun renderMemberMessage(
        template: String,
        memberName: String,
        messName: String,
        amountMinorUnits: Long,
        monthKey: String,
        dueDayOfMonth: Int,
        currency: CurrencyCode = CurrencyCode.INR,
        dateFormat: DateFormatPreference = DateFormatPreference.DD_MMM_YYYY,
        customFieldValues: Map<String, String> = emptyMap()
    ): String {
        return renderTemplate(
            template = template,
            memberName = memberName,
            messName = messName,
            formattedAmount = MoneyFormatter.format(amountMinorUnits, currency, maskBalance = false),
            monthLabel = formatMonthLabel(monthKey),
            dueDateLabel = formatDueDateLabel(monthKey, dueDayOfMonth, dateFormat),
            customFieldValues = customFieldValues
        )
    }

    fun computeMonthSummary(messData: MessData, monthKey: String): MessMonthSummary {
        return computeMonthSummaryForMembers(
            members = messData.members,
            payments = messData.payments,
            monthKey = monthKey
        )
    }

    fun computeMonthSummaryForGroup(messData: MessData, groupId: String, monthKey: String): MessMonthSummary {
        val groupMembers = messData.members.filter { it.groupId == groupId }
        val groupPayments = messData.payments.filter { it.groupId == groupId }
        return computeMonthSummaryForMembers(
            members = groupMembers,
            payments = groupPayments,
            monthKey = monthKey
        )
    }

    private fun computeMonthSummaryForMembers(
        members: List<MessMember>,
        payments: List<MessPaymentRecord>,
        monthKey: String
    ): MessMonthSummary {
        val activeMembers = members.filter { it.isActive }
        val paymentMap = payments
            .filter { it.monthKey == monthKey }
            .associateBy { it.memberId }

        var expected = 0L
        var collected = 0L
        var paidCount = 0

        for (member in activeMembers) {
            val rec = paymentMap[member.memberId]
            val amt = rec?.expectedAmountMinorUnits?.takeIf { it > 0L } ?: member.monthlyAmountMinorUnits
            expected = FinancialCalculator.safeAdd(expected, amt)
            if (rec?.isPaid == true) {
                paidCount++
                val paidAmt = rec.paidAmountMinorUnits.takeIf { it > 0L } ?: amt
                collected = FinancialCalculator.safeAdd(collected, paidAmt)
            }
        }
        val unpaidCount = (activeMembers.size - paidCount).coerceAtLeast(0)
        val pending = FinancialCalculator.safeSubtract(expected, collected).coerceAtLeast(0L)

        return MessMonthSummary(
            monthKey = monthKey,
            activeMemberCount = activeMembers.size,
            paidCount = paidCount,
            unpaidCount = unpaidCount,
            totalExpectedMinorUnits = expected,
            totalCollectedMinorUnits = collected,
            totalPendingMinorUnits = pending
        )
    }

    fun paymentForMember(
        payments: List<MessPaymentRecord>,
        member: MessMember,
        monthKey: String
    ): MessPaymentRecord {
        return payments.find { it.memberId == member.memberId && it.monthKey == monthKey }
            ?: MessPaymentRecord(
                memberId = member.memberId,
                monthKey = monthKey,
                expectedAmountMinorUnits = member.monthlyAmountMinorUnits,
                groupId = member.groupId
            )
    }

    /**
     * Determines whether an automated Mess reminder broadcast is due today.
     * Strict idempotency: never triggers twice on the same calendar day.
     */
    fun isAutoBroadcastDue(
        reminderStartDay: Int,
        repeatIntervalDays: Int,
        lastBroadcastDateIso: String?,
        today: LocalDate = LocalDate.now()
    ): Boolean {
        if (today.dayOfMonth < reminderStartDay.coerceIn(1, 28)) return false
        val last = lastBroadcastDateIso?.let { DateTimeUtils.parseLocalDate(it) }
        if (last == today) return false
        if (last == null) return true
        // If a new month has started since last broadcast, start fresh on/after reminderStartDay.
        if (YearMonth.from(last) != YearMonth.from(today)) return true
        if (repeatIntervalDays <= 0) return false // One-time per month
        return ChronoUnit.DAYS.between(last, today) >= repeatIntervalDays.toLong()
    }
}
