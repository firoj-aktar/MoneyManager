package com.moneymanager.app.core.domain

import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.Category
import com.moneymanager.app.core.model.PaymentMethod
import com.moneymanager.app.core.model.Transaction
import com.moneymanager.app.core.model.TransactionSort
import com.moneymanager.app.core.model.TransactionType
import java.time.LocalDate

sealed interface ValidationResult {
    data object Valid : ValidationResult
    data class Invalid(val message: String) : ValidationResult
}

data class TransactionQuery(
    val searchQuery: String = "",
    val type: TransactionType? = null,
    val categoryId: String? = null,
    val accountId: String? = null,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val sort: TransactionSort = TransactionSort.NEWEST
)

object TransactionValidator {

    fun validate(
        type: TransactionType,
        amountMinorUnits: Long,
        categoryId: String?,
        accountId: String?,
        destinationAccountId: String?,
        transactionDate: String,
        description: String,
        accounts: List<Account>,
        categories: List<Category>,
        existingTransactionId: String? = null
    ): ValidationResult {
        if (amountMinorUnits <= 0L) {
            return ValidationResult.Invalid("Amount must be greater than zero.")
        }
        if (amountMinorUnits > MoneyFormatter.MAX_SAFE_MINOR_UNITS) {
            return ValidationResult.Invalid("Amount exceeds the maximum supported limit.")
        }
        if (!DateTimeUtils.isValidTransactionDate(transactionDate)) {
            return ValidationResult.Invalid("Please select a valid transaction date.")
        }
        if (accountId.isNullOrBlank()) {
            return ValidationResult.Invalid("Please select an account.")
        }
        val sourceAccount = accounts.find { it.accountId == accountId }
            ?: return ValidationResult.Invalid("Selected account was not found.")
        if (existingTransactionId == null && !sourceAccount.isActive) {
            return ValidationResult.Invalid("Cannot add new transactions to a deactivated account.")
        }

        if (type == TransactionType.TRANSFER) {
            if (destinationAccountId.isNullOrBlank()) {
                return ValidationResult.Invalid("Please select a destination account.")
            }
            if (destinationAccountId == accountId) {
                return ValidationResult.Invalid("Source and destination accounts must be different.")
            }
            val destAccount = accounts.find { it.accountId == destinationAccountId }
                ?: return ValidationResult.Invalid("Destination account was not found.")
            if (existingTransactionId == null && !destAccount.isActive) {
                return ValidationResult.Invalid("Cannot transfer to a deactivated account.")
            }
        } else {
            if (categoryId.isNullOrBlank()) {
                return ValidationResult.Invalid("Please select a category.")
            }
            val category = categories.find { it.categoryId == categoryId }
                ?: return ValidationResult.Invalid("Selected category was not found.")
            if (category.type != type) {
                return ValidationResult.Invalid("Selected category does not match ${type.label}.")
            }
        }

        if (description.trim().length > 140) {
            return ValidationResult.Invalid("Description must be 140 characters or fewer.")
        }
        return ValidationResult.Valid
    }

    /**
     * Guards against accidental rapid duplicate submission (same type, amount, account, date, desc)
     * within a short window unless explicitly created separately.
     */
    fun isLikelyRapidDuplicate(
        existing: List<Transaction>,
        type: TransactionType,
        amountMinorUnits: Long,
        accountId: String,
        destinationAccountId: String?,
        transactionDate: String,
        description: String,
        nowEpochMs: Long = System.currentTimeMillis(),
        windowSeconds: Long = 10L
    ): Boolean {
        val descNorm = description.trim().lowercase()
        return existing.any { tx ->
            if (tx.transactionType != type ||
                tx.amountMinorUnits != amountMinorUnits ||
                tx.accountId != accountId ||
                tx.destinationAccountId != destinationAccountId ||
                tx.transactionDate != transactionDate ||
                tx.description.trim().lowercase() != descNorm
            ) {
                false
            } else {
                val createdMs = runCatching { java.time.Instant.parse(tx.createdAt).toEpochMilli() }
                    .getOrDefault(0L)
                kotlin.math.abs(nowEpochMs - createdMs) <= windowSeconds * 1000L
            }
        }
    }
}

object TransactionFilterEngine {

    fun query(
        transactions: List<Transaction>,
        categories: List<Category>,
        accounts: List<Account>,
        query: TransactionQuery
    ): List<Transaction> {
        val catNames = categories.associate { it.categoryId to it.name.lowercase() }
        val accNames = accounts.associate { it.accountId to it.accountName.lowercase() }
        val needle = query.searchQuery.trim().lowercase()

        val filtered = transactions.filter { tx ->
            if (query.type != null && tx.transactionType != query.type) return@filter false
            if (query.categoryId != null && tx.categoryId != query.categoryId) return@filter false
            if (query.accountId != null &&
                tx.accountId != query.accountId &&
                tx.destinationAccountId != query.accountId
            ) return@filter false

            val date = DateTimeUtils.parseLocalDate(tx.transactionDate) ?: return@filter false
            if (query.startDate != null && date.isBefore(query.startDate)) return@filter false
            if (query.endDate != null && date.isAfter(query.endDate)) return@filter false

            if (needle.isNotEmpty()) {
                val matchesDesc = tx.description.lowercase().contains(needle)
                val matchesNotes = tx.notes?.lowercase()?.contains(needle) == true
                val matchesCat = tx.categoryId?.let { catNames[it]?.contains(needle) } == true
                val matchesAcc = accNames[tx.accountId]?.contains(needle) == true ||
                    tx.destinationAccountId?.let { accNames[it]?.contains(needle) } == true
                val matchesTags = tx.tags.any { it.lowercase().contains(needle) }
                val matchesPayment = tx.paymentMethod.label.lowercase().contains(needle)
                if (!matchesDesc && !matchesNotes && !matchesCat && !matchesAcc && !matchesTags && !matchesPayment) {
                    return@filter false
                }
            }
            true
        }

        return when (query.sort) {
            TransactionSort.NEWEST -> filtered.sortedWith(
                compareByDescending<Transaction> { it.transactionDate }.thenByDescending { it.createdAt }
            )
            TransactionSort.OLDEST -> filtered.sortedWith(
                compareBy<Transaction> { it.transactionDate }.thenBy { it.createdAt }
            )
            TransactionSort.HIGHEST_AMOUNT -> filtered.sortedWith(
                compareByDescending<Transaction> { it.amountMinorUnits }.thenByDescending { it.transactionDate }
            )
            TransactionSort.LOWEST_AMOUNT -> filtered.sortedWith(
                compareBy<Transaction> { it.amountMinorUnits }.thenByDescending { it.transactionDate }
            )
        }
    }
}

object RecurringScheduleEngine {

    fun nextOccurrenceDate(
        currentDate: LocalDate,
        recurrenceType: com.moneymanager.app.core.model.RecurrenceType,
        customIntervalDays: Int
    ): LocalDate = when (recurrenceType) {
        com.moneymanager.app.core.model.RecurrenceType.DAILY -> currentDate.plusDays(1)
        com.moneymanager.app.core.model.RecurrenceType.WEEKLY -> currentDate.plusWeeks(1)
        com.moneymanager.app.core.model.RecurrenceType.MONTHLY -> currentDate.plusMonths(1)
        com.moneymanager.app.core.model.RecurrenceType.YEARLY -> currentDate.plusYears(1)
        com.moneymanager.app.core.model.RecurrenceType.CUSTOM_DAYS ->
            currentDate.plusDays(customIntervalDays.coerceAtLeast(1).toLong())
    }

    /**
     * Generates idempotent pending occurrences due up to [asOfDate].
     * Never duplicates already-generated or skipped occurrences or already-pending keys.
     */
    fun computeDuePendingOccurrences(
        rules: List<com.moneymanager.app.core.model.RecurringTransaction>,
        existingTransactions: List<Transaction>,
        existingPending: List<com.moneymanager.app.core.model.PendingRecurringOccurrence>,
        asOfDate: LocalDate = LocalDate.now(),
        maxPerRule: Int = 12
    ): List<com.moneymanager.app.core.model.PendingRecurringOccurrence> {
        val existingTxKeys = existingTransactions
            .mapNotNull { tx ->
                if (tx.recurringSourceId != null && tx.recurringOccurrenceDate != null) {
                    "${tx.recurringSourceId}_${tx.recurringOccurrenceDate}"
                } else null
            }
            .toSet()
        val pendingKeys = existingPending.map { it.occurrenceKey }.toMutableSet()
        val additions = mutableListOf<com.moneymanager.app.core.model.PendingRecurringOccurrence>()

        for (rule in rules) {
            if (!rule.isActive) continue
            val endDate = rule.endDate?.let { DateTimeUtils.parseLocalDate(it) }
            var nextDate = DateTimeUtils.parseLocalDate(rule.nextExecutionDate) ?: continue
            val skippedSet = rule.skippedOccurrenceDates.toSet()
            var generatedCount = 0

            while (!nextDate.isAfter(asOfDate) && generatedCount < maxPerRule) {
                if (endDate != null && nextDate.isAfter(endDate)) break
                val dateIso = nextDate.toString()
                val key = "${rule.recurringId}_$dateIso"
                if (key !in existingTxKeys && key !in pendingKeys && dateIso !in skippedSet) {
                    additions.add(
                        com.moneymanager.app.core.model.PendingRecurringOccurrence(
                            occurrenceKey = key,
                            recurringId = rule.recurringId,
                            dueDate = dateIso,
                            title = rule.title,
                            transactionType = rule.transactionType,
                            amountMinorUnits = rule.amountMinorUnits,
                            categoryId = rule.categoryId,
                            accountId = rule.accountId,
                            destinationAccountId = rule.destinationAccountId,
                            paymentMethod = rule.paymentMethod,
                            notes = rule.notes
                        )
                    )
                    pendingKeys.add(key)
                }
                nextDate = nextOccurrenceDate(nextDate, rule.recurrenceType, rule.customIntervalDays)
                generatedCount++
            }
        }
        return existingPending + additions
    }

    fun paymentMethodLabel(method: PaymentMethod): String = method.label
}
