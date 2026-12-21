package com.moneymanager.app.core.domain

import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DateFormatPreference
import com.moneymanager.app.core.model.FriendLoan
import com.moneymanager.app.core.model.FriendLoanEntry
import com.moneymanager.app.core.model.FriendLoanStatus
import com.moneymanager.app.core.model.FriendLoanType
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class FriendLoanLedgerKind {
    ADDED,
    REPAID
}

data class FriendLoanLedgerEvent(
    val id: String,
    val kind: FriendLoanLedgerKind,
    val amountMinorUnits: Long,
    val dateIso: String,
    val note: String?,
    val accountId: String,
    val excludedFromBank: Boolean,
    val runningBalanceMinorUnits: Long,
    val createdAt: String
)

/**
 * Pure domain helpers for Friend Lent & Borrow tracking, phone normalization,
 * automatic same-number matching, chronological ledger history, reminder dates,
 * and meaningful SIM SMS message templates.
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
     * Canonical comparison key so `+91 98765 43210` and `9876543210` match automatically.
     */
    fun canonicalPhoneMatchKey(raw: String): String {
        val digits = normalizePhoneNumber(raw).removePrefix("+")
        if (digits.length < 7) return ""
        return if (digits.length > 10) digits.takeLast(10) else digits
    }

    /**
     * Finds an active (unsettled) loan matching the same [loanType] and normalized phone number.
     */
    fun findMatchingActiveLoan(
        loans: List<FriendLoan>,
        loanType: FriendLoanType,
        rawPhoneNumber: String
    ): FriendLoan? {
        val targetKey = canonicalPhoneMatchKey(rawPhoneNumber)
        if (targetKey.isEmpty()) return null
        return loans.firstOrNull { loan ->
            !loan.isSettled &&
                loan.loanType == loanType &&
                remainingAmountMinorUnits(loan) > 0L &&
                canonicalPhoneMatchKey(loan.phoneNumber) == targetKey
        }
    }

    /**
     * Returns explicit [FriendLoan.entries], or synthesizes one for legacy single-entry loans.
     */
    fun effectiveEntries(loan: FriendLoan): List<FriendLoanEntry> {
        if (loan.entries.isNotEmpty()) return loan.entries
        return listOf(
            FriendLoanEntry(
                entryId = "init_${loan.loanId}",
                amountMinorUnits = loan.amountMinorUnits,
                accountId = loan.accountId,
                entryDate = loan.loanDate,
                note = loan.notes,
                excludedFromBank = loan.isPaidDirectlyForBorrower,
                createdAt = loan.createdAt
            )
        )
    }

    /**
     * Builds the full chronological ledger (additions & repayments) with exact running balance.
     */
    fun buildLedgerEvents(loan: FriendLoan): List<FriendLoanLedgerEvent> {
        data class RawEvent(
            val id: String,
            val kind: FriendLoanLedgerKind,
            val amountMinorUnits: Long,
            val dateIso: String,
            val note: String?,
            val accountId: String,
            val excludedFromBank: Boolean,
            val createdAt: String
        )

        val raw = mutableListOf<RawEvent>()
        effectiveEntries(loan).forEach { e ->
            raw.add(
                RawEvent(
                    id = e.entryId,
                    kind = FriendLoanLedgerKind.ADDED,
                    amountMinorUnits = e.amountMinorUnits,
                    dateIso = e.entryDate,
                    note = e.note,
                    accountId = e.accountId,
                    excludedFromBank = e.excludedFromBank,
                    createdAt = e.createdAt
                )
            )
        }
        loan.payments.forEach { p ->
            raw.add(
                RawEvent(
                    id = p.paymentId,
                    kind = FriendLoanLedgerKind.REPAID,
                    amountMinorUnits = p.amountMinorUnits,
                    dateIso = p.paymentDate,
                    note = p.note,
                    accountId = p.accountId,
                    excludedFromBank = false,
                    createdAt = p.createdAt
                )
            )
        }

        val sorted = raw.sortedWith(
            compareBy<RawEvent>({ it.dateIso }, { it.createdAt }, { it.kind.ordinal })
        )
        var running = 0L
        return sorted.map { ev ->
            running = when (ev.kind) {
                FriendLoanLedgerKind.ADDED -> FinancialCalculator.safeAdd(running, ev.amountMinorUnits)
                FriendLoanLedgerKind.REPAID -> FinancialCalculator.safeSubtract(running, ev.amountMinorUnits)
                    .coerceAtLeast(0L)
            }
            FriendLoanLedgerEvent(
                id = ev.id,
                kind = ev.kind,
                amountMinorUnits = ev.amountMinorUnits,
                dateIso = ev.dateIso,
                note = ev.note,
                accountId = ev.accountId,
                excludedFromBank = ev.excludedFromBank,
                runningBalanceMinorUnits = running,
                createdAt = ev.createdAt
            )
        }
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

    const val AUTO_FOOTER =
        "Note: This is an automated reminder message generated by Money Manager."

    fun buildPaymentHistoryLines(
        loan: FriendLoan,
        currency: CurrencyCode = CurrencyCode.INR,
        dateFormat: DateFormatPreference = DateFormatPreference.DD_MMM_YYYY
    ): List<String> {
        if (loan.payments.isEmpty()) return emptyList()
        return loan.payments.sortedWith(compareBy({ it.paymentDate }, { it.createdAt })).map { p ->
            val amt = MoneyFormatter.format(p.amountMinorUnits, currency, maskBalance = false)
            val dt = DateTimeUtils.formatDate(p.paymentDate, dateFormat)
            val verb = if (loan.loanType == FriendLoanType.LENT) "Received" else "Paid"
            val notePart = p.note?.trim()?.takeIf { it.isNotEmpty() }?.let { " ($it)" }.orEmpty()
            "- $verb $amt on $dt$notePart"
        }
    }

    fun buildFullHistoryLines(
        loan: FriendLoan,
        currency: CurrencyCode = CurrencyCode.INR,
        dateFormat: DateFormatPreference = DateFormatPreference.DD_MMM_YYYY
    ): List<String> {
        val events = buildLedgerEvents(loan)
        if (events.isEmpty()) return emptyList()
        return events.map { ev ->
            val amt = MoneyFormatter.format(ev.amountMinorUnits, currency, maskBalance = false)
            val dt = DateTimeUtils.formatDate(ev.dateIso, dateFormat)
            val reason = ev.note?.trim()?.takeIf { it.isNotEmpty() }?.let { " - $it" }.orEmpty()
            when (ev.kind) {
                FriendLoanLedgerKind.ADDED -> {
                    val label = if (loan.loanType == FriendLoanType.LENT) "Lent" else "Borrowed"
                    "+ $amt ($label) on $dt$reason"
                }
                FriendLoanLedgerKind.REPAID -> {
                    val label = if (loan.loanType == FriendLoanType.LENT) "Received" else "Repaid"
                    "- $amt ($label) on $dt$reason"
                }
            }
        }
    }

    /**
     * Generates distinct, clear, plain-text GSM SMS messages for:
     * - LENT (single, merged multi-entry, or partial with full history)
     * - BORROWED (single, merged multi-entry, direct pay, or partial with full history)
     * - SETTLED (full repayment / receipt confirmed with ₹0.00 pending)
     * Always appends the automated-message disclaimer footer.
     */
    fun buildDefaultMessage(
        loanType: FriendLoanType,
        friendName: String,
        remainingMinorUnits: Long,
        loanDateIso: String,
        reminderDateIso: String?,
        currency: CurrencyCode = CurrencyCode.INR,
        dateFormat: DateFormatPreference = DateFormatPreference.DD_MMM_YYYY,
        totalMinorUnits: Long = remainingMinorUnits,
        paidMinorUnits: Long = 0L,
        paymentHistoryLines: List<String> = emptyList(),
        isSettled: Boolean = false,
        isPaidDirectlyForBorrower: Boolean = false,
        reasonNote: String? = null,
        fullHistoryLines: List<String> = emptyList()
    ): String {
        val safeName = friendName.trim().ifBlank { "there" }
        val totalText = MoneyFormatter.format(totalMinorUnits.coerceAtLeast(remainingMinorUnits), currency, maskBalance = false)
        val paidText = MoneyFormatter.format(paidMinorUnits.coerceAtLeast(0L), currency, maskBalance = false)
        val remainingText = MoneyFormatter.format(remainingMinorUnits.coerceAtLeast(0L), currency, maskBalance = false)
        val zeroText = MoneyFormatter.format(0L, currency, maskBalance = false)
        val loanDateText = DateTimeUtils.formatDate(loanDateIso, dateFormat)
        val dueLine = reminderDateIso?.let { "Due Date: ${DateTimeUtils.formatDate(it, dateFormat)}" }
        val reasonLine = reasonNote?.trim()?.takeIf { it.isNotEmpty() }?.let { "Reason: $it" }
        val historyBlock = when {
            fullHistoryLines.size > 1 -> "Full History:\n" + fullHistoryLines.joinToString("\n")
            paymentHistoryLines.isNotEmpty() -> "Payments recorded:\n" + paymentHistoryLines.joinToString("\n")
            else -> null
        }

        if (isSettled || remainingMinorUnits <= 0L) {
            return buildSettledMessage(
                loanType = loanType,
                friendName = safeName,
                totalText = totalText,
                zeroText = zeroText,
                loanDateText = loanDateText,
                historyBlock = historyBlock
            )
        }

        val body = when (loanType) {
            FriendLoanType.LENT -> buildString {
                append("PAYMENT REMINDER (LENT)\n")
                append("Hi $safeName, friendly reminder regarding the money lent to you on $loanDateText.\n")
                append("Total Lent: $totalText\n")
                if (reasonLine != null && fullHistoryLines.size <= 1) {
                    append("$reasonLine\n")
                }
                if (isPaidDirectlyForBorrower) {
                    append("Note: Recorded directly (not deducted from my bank/cash account).\n")
                }
                if (paidMinorUnits > 0L) {
                    append("Already Paid: $paidText\n")
                }
                append("Pending Balance: $remainingText")
                if (dueLine != null) append("\n$dueLine")
                if (historyBlock != null) append("\n\n$historyBlock")
                append("\n\nPlease repay the pending amount when convenient. Thank you!")
            }

            FriendLoanType.BORROWED -> buildString {
                append("REPAYMENT NOTE (BORROWED)\n")
                append(
                    if (isPaidDirectlyForBorrower) {
                        "Hi $safeName, thank you for paying this amount directly for me on $loanDateText.\n"
                    } else {
                        "Hi $safeName, this is a record update for the money borrowed from you on $loanDateText.\n"
                    }
                )
                append("Total Borrowed: $totalText\n")
                if (reasonLine != null && fullHistoryLines.size <= 1) {
                    append("$reasonLine\n")
                }
                if (isPaidDirectlyForBorrower) {
                    append("This amount was paid directly for me and was not deposited into my account.\n")
                }
                if (paidMinorUnits > 0L) {
                    append("Already Repaid: $paidText\n")
                }
                append("Pending to Repay: $remainingText")
                if (dueLine != null) append("\n$dueLine")
                if (historyBlock != null) append("\n\n$historyBlock")
                append("\n\nI plan to repay the remaining balance on time. Thank you for your patience!")
            }
        }
        return "$body\n\n$AUTO_FOOTER"
    }

    /**
     * Generates a clear SMS message when an additional amount is merged into an existing active loan.
     */
    fun buildAdditionUpdateMessage(
        loan: FriendLoan,
        previousTotalMinorUnits: Long,
        addedAmountMinorUnits: Long,
        addedDateIso: String,
        addedNote: String?,
        currency: CurrencyCode = CurrencyCode.INR,
        dateFormat: DateFormatPreference = DateFormatPreference.DD_MMM_YYYY
    ): String {
        val safeName = loan.friendName.trim().ifBlank { "there" }
        val prevText = MoneyFormatter.format(previousTotalMinorUnits.coerceAtLeast(0L), currency, maskBalance = false)
        val addedText = MoneyFormatter.format(addedAmountMinorUnits.coerceAtLeast(0L), currency, maskBalance = false)
        val newTotalText = MoneyFormatter.format(loan.amountMinorUnits, currency, maskBalance = false)
        val paidMinor = paidAmountMinorUnits(loan)
        val paidText = MoneyFormatter.format(paidMinor, currency, maskBalance = false)
        val remainingText = MoneyFormatter.format(remainingAmountMinorUnits(loan), currency, maskBalance = false)
        val addedDateText = DateTimeUtils.formatDate(addedDateIso, dateFormat)
        val reasonPart = addedNote?.trim()?.takeIf { it.isNotEmpty() }?.let { " for $it" }.orEmpty()
        val dueLine = loan.reminderDate?.let { "\nDue Date: ${DateTimeUtils.formatDate(it, dateFormat)}" }.orEmpty()
        val historyLines = buildFullHistoryLines(loan, currency, dateFormat)
        val historyBlock = if (historyLines.isNotEmpty()) "\n\nFull History:\n" + historyLines.joinToString("\n") else ""

        val header = if (loan.loanType == FriendLoanType.LENT) "ADDITIONAL AMOUNT LENT" else "ADDITIONAL AMOUNT BORROWED"
        val intro = if (loan.loanType == FriendLoanType.LENT) {
            "Hi $safeName, added another lent entry to our existing record."
        } else {
            "Hi $safeName, added another borrowed entry to our existing record."
        }
        val totalLabel = if (loan.loanType == FriendLoanType.LENT) "New Total Lent" else "New Total Borrowed"
        val paidLine = if (paidMinor > 0L) "\nAlready ${if (loan.loanType == FriendLoanType.LENT) "Received" else "Repaid"}: $paidText" else ""
        val remainingLabel = if (loan.loanType == FriendLoanType.LENT) "Pending Balance" else "Pending to Repay"

        return "$header\n$intro\nPrevious Amount: $prevText\nAdded Again: +$addedText on $addedDateText$reasonPart\n$totalLabel: $newTotalText$paidLine\n$remainingLabel: $remainingText$dueLine$historyBlock\n\n$AUTO_FOOTER"
    }

    private fun buildSettledMessage(
        loanType: FriendLoanType,
        friendName: String,
        totalText: String,
        zeroText: String,
        loanDateText: String,
        historyBlock: String?
    ): String {
        val body = when (loanType) {
            FriendLoanType.LENT -> buildString {
                append("ACCOUNT SETTLED (LENT)\n")
                append("Hi $friendName, thank you! Your lent amount of $totalText (since $loanDateText) has been received in full.\n")
                append("Total Received: $totalText\n")
                append("Pending Balance: $zeroText (SETTLED)")
                if (historyBlock != null) append("\n\n$historyBlock")
                append("\n\nThank you for settling on time!")
            }
            FriendLoanType.BORROWED -> buildString {
                append("ACCOUNT SETTLED (BORROWED)\n")
                append("Hi $friendName, confirming that the amount of $totalText borrowed from you (since $loanDateText) is now repaid in full.\n")
                append("Total Repaid: $totalText\n")
                append("Pending Balance: $zeroText (SETTLED)")
                if (historyBlock != null) append("\n\n$historyBlock")
                append("\n\nThank you very much for your help!")
            }
        }
        return "$body\n\n$AUTO_FOOTER"
    }

    fun buildPartialPaymentMessage(
        loan: FriendLoan,
        justPaidMinorUnits: Long,
        paymentDateIso: String,
        currency: CurrencyCode = CurrencyCode.INR,
        dateFormat: DateFormatPreference = DateFormatPreference.DD_MMM_YYYY,
        paymentNote: String? = null
    ): String {
        val paid = paidAmountMinorUnits(loan)
        val remaining = remainingAmountMinorUnits(loan)
        val fullHistory = buildFullHistoryLines(loan, currency, dateFormat)
        val paymentHistory = buildPaymentHistoryLines(loan, currency, dateFormat)
        if (loan.isSettled || remaining <= 0L) {
            return buildDefaultMessage(
                loanType = loan.loanType,
                friendName = loan.friendName,
                remainingMinorUnits = 0L,
                loanDateIso = loan.loanDate,
                reminderDateIso = loan.reminderDate,
                currency = currency,
                dateFormat = dateFormat,
                totalMinorUnits = loan.amountMinorUnits,
                paidMinorUnits = paid,
                paymentHistoryLines = paymentHistory,
                isSettled = true,
                fullHistoryLines = fullHistory
            )
        }
        val safeName = loan.friendName.trim().ifBlank { "there" }
        val prevBalance = FinancialCalculator.safeAdd(remaining, justPaidMinorUnits)
        val prevBalanceText = MoneyFormatter.format(prevBalance, currency, maskBalance = false)
        val justPaidText = MoneyFormatter.format(justPaidMinorUnits, currency, maskBalance = false)
        val totalText = MoneyFormatter.format(loan.amountMinorUnits, currency, maskBalance = false)
        val paidText = MoneyFormatter.format(paid, currency, maskBalance = false)
        val remainingText = MoneyFormatter.format(remaining, currency, maskBalance = false)
        val dateText = DateTimeUtils.formatDate(paymentDateIso, dateFormat)
        val notePart = paymentNote?.trim()?.takeIf { it.isNotEmpty() }?.let { " ($it)" }.orEmpty()
        val dueLine = loan.reminderDate?.let { "\nDue Date: ${DateTimeUtils.formatDate(it, dateFormat)}" }.orEmpty()
        val historyBlock = when {
            fullHistory.size > 1 -> "\n\nFull History:\n" + fullHistory.joinToString("\n")
            paymentHistory.isNotEmpty() -> "\n\nPayments recorded:\n" + paymentHistory.joinToString("\n")
            else -> ""
        }

        val header = if (loan.loanType == FriendLoanType.LENT) "PARTIAL PAYMENT RECEIVED" else "PARTIAL REPAYMENT SENT"
        val verbLine = if (loan.loanType == FriendLoanType.LENT) {
            "Thank you $safeName! Received $justPaidText on $dateText$notePart."
        } else {
            "Hi $safeName, confirming I repaid $justPaidText on $dateText$notePart."
        }
        return "$header\n$verbLine\nPrevious Balance: $prevBalanceText\nDeducted Now: -$justPaidText\nTotal Amount: $totalText\nAlready Paid: $paidText\nRemaining Pending: $remainingText$dueLine$historyBlock\n\n$AUTO_FOOTER"
    }

    fun resolveSmsMessage(
        loan: FriendLoan,
        currency: CurrencyCode = CurrencyCode.INR,
        dateFormat: DateFormatPreference = DateFormatPreference.DD_MMM_YYYY
    ): String {
        val paid = paidAmountMinorUnits(loan)
        val remaining = remainingAmountMinorUnits(loan)
        val settled = loan.isSettled || remaining <= 0L
        val custom = loan.customSmsMessage?.trim().orEmpty()
        if (custom.isNotEmpty() && !settled) {
            return if (custom.contains(AUTO_FOOTER)) custom else "$custom\n\n$AUTO_FOOTER"
        }
        val entries = effectiveEntries(loan)
        val fullHistory = buildFullHistoryLines(loan, currency, dateFormat)
        if (!settled && entries.size > 1) {
            val latest = entries.last()
            val prevTotal = FinancialCalculator.safeSubtract(loan.amountMinorUnits, latest.amountMinorUnits)
                .coerceAtLeast(0L)
            return buildAdditionUpdateMessage(
                loan = loan,
                previousTotalMinorUnits = prevTotal,
                addedAmountMinorUnits = latest.amountMinorUnits,
                addedDateIso = latest.entryDate,
                addedNote = latest.note,
                currency = currency,
                dateFormat = dateFormat
            )
        }
        return buildDefaultMessage(
            loanType = loan.loanType,
            friendName = loan.friendName,
            remainingMinorUnits = remaining,
            loanDateIso = loan.loanDate,
            reminderDateIso = loan.reminderDate,
            currency = currency,
            dateFormat = dateFormat,
            totalMinorUnits = loan.amountMinorUnits,
            paidMinorUnits = paid,
            paymentHistoryLines = buildPaymentHistoryLines(loan, currency, dateFormat),
            isSettled = settled,
            isPaidDirectlyForBorrower = loan.isPaidDirectlyForBorrower,
            reasonNote = loan.notes,
            fullHistoryLines = fullHistory
        )
    }
}
