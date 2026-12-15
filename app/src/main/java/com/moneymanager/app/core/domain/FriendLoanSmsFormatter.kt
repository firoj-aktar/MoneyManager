package com.moneymanager.app.core.domain

import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DateFormatPreference
import com.moneymanager.app.core.model.FriendLoan
import com.moneymanager.app.core.model.FriendLoanStatus
import com.moneymanager.app.core.model.FriendLoanType
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Pure domain helpers for Friend Lent & Borrow tracking, phone normalization,
 * reminder date calculation, and SIM SMS message templates.
 */
object FriendLoanSmsFormatter {

    /**
     * Keeps leading '+' (if present) and digits only, stripping spaces/hyphens/brackets.
     */
    fun normalizePhoneNumber(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val hasPlus = trimmed.startsWith("+")
        val digits = trimmed.filter(Char::isDigit)
        return if (hasPlus && digits.isNotEmpty()) "+$digits" else digits
    }

    /**
     * Validates that a phone number has between 7 and 15 digits (supports local & E.164).
     */
    fun isValidPhoneNumber(raw: String): Boolean {
        val normalized = normalizePhoneNumber(raw)
        val digitsOnly = normalized.removePrefix("+")
        return digitsOnly.length in 7..15
    }

    fun paidAmountMinorUnits(loan: FriendLoan): Long {
        var total = 0L
        for (p in loan.payments) {
            total = FinancialCalculator.safeAdd(total, p.amountMinorUnits)
        }
        return total
    }

    fun remainingAmountMinorUnits(loan: FriendLoan): Long {
        if (loan.isSettled) return 0L
        return FinancialCalculator.safeSubtract(loan.amountMinorUnits, paidAmountMinorUnits(loan))
            .coerceAtLeast(0L)
    }

    fun statusOf(loan: FriendLoan): FriendLoanStatus {
        val remaining = remainingAmountMinorUnits(loan)
        val paid = paidAmountMinorUnits(loan)
        return when {
            loan.isSettled || remaining <= 0L -> FriendLoanStatus.SETTLED
            paid > 0L -> FriendLoanStatus.PARTIAL
            else -> FriendLoanStatus.ACTIVE
        }
    }

    fun computeReminderDate(loanDateIso: String, afterDays: Int): String {
        val base = DateTimeUtils.parseLocalDate(loanDateIso) ?: LocalDate.now()
        return base.plusDays(afterDays.coerceIn(1, 365).toLong()).toString()
    }

    /**
     * Signed day delta from [today] to the reminder date:
     * positive = days remaining, 0 = due today, negative = days overdue.
     */
    fun daysUntilReminder(reminderDateIso: String?, today: LocalDate = LocalDate.now()): Long? {
        val target = reminderDateIso?.let { DateTimeUtils.parseLocalDate(it) } ?: return null
        return ChronoUnit.DAYS.between(today, target)
    }

    fun buildDefaultMessage(
        loanType: FriendLoanType,
        friendName: String,
        remainingMinorUnits: Long,
        loanDateIso: String,
        reminderDateIso: String?,
        currency: CurrencyCode = CurrencyCode.INR,
        dateFormat: DateFormatPreference = DateFormatPreference.DD_MMM_YYYY
    ): String {
        val safeName = friendName.trim().ifBlank { "there" }
        val amountText = MoneyFormatter.format(remainingMinorUnits, currency, maskBalance = false)
        val loanDateText = DateTimeUtils.formatDate(loanDateIso, dateFormat)
        val dueText = reminderDateIso?.let { " by ${DateTimeUtils.formatDate(it, dateFormat)}" }.orEmpty()
        return when (loanType) {
            FriendLoanType.LENT ->
                "Hi $safeName, friendly reminder that $amountText is pending from the money lent on $loanDateText$dueText. Please repay when convenient. Thank you!"
            FriendLoanType.BORROWED ->
                "Hi $safeName, note regarding $amountText borrowed from you on $loanDateText. I plan to settle this amount$dueText. Thank you!"
        }
    }

    fun resolveSmsMessage(
        loan: FriendLoan,
        currency: CurrencyCode = CurrencyCode.INR,
        dateFormat: DateFormatPreference = DateFormatPreference.DD_MMM_YYYY
    ): String {
        val custom = loan.customSmsMessage?.trim().orEmpty()
        if (custom.isNotEmpty()) return custom
        return buildDefaultMessage(
            loanType = loan.loanType,
            friendName = loan.friendName,
            remainingMinorUnits = remainingAmountMinorUnits(loan).takeIf { it > 0L } ?: loan.amountMinorUnits,
            loanDateIso = loan.loanDate,
            reminderDateIso = loan.reminderDate,
            currency = currency,
            dateFormat = dateFormat
        )
    }
}
