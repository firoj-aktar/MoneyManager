package com.moneymanager.app.core.domain

import com.moneymanager.app.core.model.CashDenominationBreakdown
import com.moneymanager.app.core.model.CashDenominationCount
import com.moneymanager.app.core.model.CashDenominationKind
import com.moneymanager.app.core.model.Transaction
import com.moneymanager.app.core.model.TransactionType

data class CashDenominationInventoryItem(
    val kind: CashDenominationKind,
    val denominationRupees: Int,
    val count: Long
)

data class CashDenominationInventorySummary(
    val items: List<CashDenominationInventoryItem>,
    val uncountedBalanceMinorUnits: Long
) {
    val countedBalanceMinorUnits: Long
        get() = items.fold(0L) { total, item ->
            val denominationMinorUnits = Math.multiplyExact(item.denominationRupees.toLong(), 100L)
            FinancialCalculator.safeAdd(
                total,
                Math.multiplyExact(denominationMinorUnits, item.count)
            )
        }
}

object CashDenominationCalculator {
    fun inputKey(kind: CashDenominationKind, denominationRupees: Int): String =
        "${kind.name}:$denominationRupees"

    fun toInputMap(counts: List<CashDenominationCount>): Map<String, String> =
        counts
            .filter { it.count > 0 && it.denominationRupees > 0 }
            .associate { inputKey(it.kind, it.denominationRupees) to it.count.toString() }

    fun fromInputMap(inputs: Map<String, String>): List<CashDenominationCount> =
        inputs.mapNotNull { (key, rawCount) ->
            val parts = key.split(':', limit = 2)
            if (parts.size != 2) return@mapNotNull null
            val kind = CashDenominationKind.entries.firstOrNull { it.name == parts[0] }
                ?: return@mapNotNull null
            val denominationRupees = parts[1].toIntOrNull()
                ?.takeIf { it > 0 }
                ?: return@mapNotNull null
            val count = rawCount.toIntOrNull()
                ?.takeIf { it > 0 }
                ?: return@mapNotNull null
            CashDenominationCount(kind, denominationRupees, count)
        }

    fun totalMinorUnits(counts: List<CashDenominationCount>): Long =
        counts.fold(0L) { total, denomination ->
            if (denomination.denominationRupees <= 0 || denomination.count <= 0) {
                total
            } else {
                val valueMinorUnits = Math.multiplyExact(
                    denomination.denominationRupees.toLong(),
                    100L
                )
                val lineTotalMinorUnits = Math.multiplyExact(
                    valueMinorUnits,
                    denomination.count.toLong()
                )
                FinancialCalculator.safeAdd(total, lineTotalMinorUnits)
            }
        }

    fun transactionAmountMinorUnits(
        type: TransactionType,
        breakdown: CashDenominationBreakdown
    ): Long? {
        val tendered = totalMinorUnits(breakdown.tendered)
        return when (type) {
            TransactionType.INCOME -> tendered
            TransactionType.EXPENSE -> {
                val change = totalMinorUnits(breakdown.changeReturned)
                tendered.takeIf { it >= change }?.minus(change)
            }
            TransactionType.TRANSFER -> tendered
        }
    }

    fun calculateAccountInventory(
        accountId: String,
        openingBalanceMinorUnits: Long,
        transactions: List<Transaction>
    ): CashDenominationInventorySummary {
        val stock = mutableMapOf<Pair<CashDenominationKind, Int>, Long>()
        var uncountedBalance = openingBalanceMinorUnits

        transactions
            .asSequence()
            .filter { it.accountId == accountId || it.destinationAccountId == accountId }
            .sortedWith(compareBy<Transaction>({ it.transactionDate }, { it.createdAt }))
            .forEach { transaction ->
                val breakdown = transaction.cashDenominationBreakdown
                when (transaction.transactionType) {
                    TransactionType.INCOME -> if (transaction.accountId == accountId) {
                        if (breakdown == null) {
                            uncountedBalance = FinancialCalculator.safeAdd(
                                uncountedBalance,
                                transaction.amountMinorUnits
                            )
                        } else {
                            val tenderedTotal = totalMinorUnits(breakdown.tendered)
                            addToStock(stock, breakdown.tendered)
                            uncountedBalance = FinancialCalculator.safeAdd(
                                uncountedBalance,
                                FinancialCalculator.safeSubtract(transaction.amountMinorUnits, tenderedTotal)
                            )
                        }
                    }

                    TransactionType.EXPENSE -> if (transaction.accountId == accountId) {
                        if (breakdown == null) {
                            uncountedBalance = FinancialCalculator.safeSubtract(
                                uncountedBalance,
                                transaction.amountMinorUnits
                            )
                        } else {
                            uncountedBalance = applyCashOutflow(
                                stock = stock,
                                uncountedBalance = uncountedBalance,
                                transactionAmountMinorUnits = transaction.amountMinorUnits,
                                tendered = breakdown.tendered,
                                changeReturned = breakdown.changeReturned
                            )
                        }
                    }

                    TransactionType.TRANSFER -> {
                        if (transaction.accountId == accountId) {
                            uncountedBalance = if (breakdown == null) {
                                FinancialCalculator.safeSubtract(
                                    uncountedBalance,
                                    transaction.amountMinorUnits
                                )
                            } else {
                                applyCashOutflow(
                                    stock = stock,
                                    uncountedBalance = uncountedBalance,
                                    transactionAmountMinorUnits = transaction.amountMinorUnits,
                                    tendered = breakdown.tendered,
                                    changeReturned = emptyList()
                                )
                            }
                        }
                        if (transaction.destinationAccountId == accountId) {
                            if (breakdown == null) {
                                uncountedBalance = FinancialCalculator.safeAdd(
                                    uncountedBalance,
                                    transaction.amountMinorUnits
                                )
                            } else {
                                val tenderedTotal = totalMinorUnits(breakdown.tendered)
                                addToStock(stock, breakdown.tendered)
                                uncountedBalance = FinancialCalculator.safeAdd(
                                    uncountedBalance,
                                    FinancialCalculator.safeSubtract(transaction.amountMinorUnits, tenderedTotal)
                                )
                            }
                        }
                    }
                }
            }

        val items = stock.mapNotNull { (key, count) ->
            if (count <= 0L) null else CashDenominationInventoryItem(key.first, key.second, count)
        }.sortedWith(compareBy({ it.kind.ordinal }, { it.denominationRupees }))
        return CashDenominationInventorySummary(items, uncountedBalance)
    }

    private fun applyCashOutflow(
        stock: MutableMap<Pair<CashDenominationKind, Int>, Long>,
        uncountedBalance: Long,
        transactionAmountMinorUnits: Long,
        tendered: List<CashDenominationCount>,
        changeReturned: List<CashDenominationCount>
    ): Long {
        val tenderedTotal = totalMinorUnits(tendered)
        val changeTotal = totalMinorUnits(changeReturned)
        var nextUncountedBalance = uncountedBalance

        tendered.forEach { denomination ->
            val key = denomination.kind to denomination.denominationRupees
            val available = stock[key] ?: 0L
            val requested = denomination.count.toLong().coerceAtLeast(0L)
            val consumedFromStock = minOf(available, requested)
            if (consumedFromStock > 0L) {
                stock[key] = available - consumedFromStock
            }
            val consumedFromUncounted = requested - consumedFromStock
            if (consumedFromUncounted > 0L) {
                val valueMinorUnits = Math.multiplyExact(
                    Math.multiplyExact(denomination.denominationRupees.toLong(), 100L),
                    consumedFromUncounted
                )
                nextUncountedBalance = FinancialCalculator.safeSubtract(
                    nextUncountedBalance,
                    valueMinorUnits
                )
            }
        }
        addToStock(stock, changeReturned)
        val discrepancyMinorUnits = FinancialCalculator.safeSubtract(
            FinancialCalculator.safeSubtract(tenderedTotal, changeTotal),
            transactionAmountMinorUnits
        )
        return FinancialCalculator.safeAdd(nextUncountedBalance, discrepancyMinorUnits)
    }

    private fun addToStock(
        stock: MutableMap<Pair<CashDenominationKind, Int>, Long>,
        denominations: List<CashDenominationCount>
    ) {
        denominations.forEach { denomination ->
            if (denomination.denominationRupees > 0 && denomination.count > 0) {
                val key = denomination.kind to denomination.denominationRupees
                stock[key] = Math.addExact(stock[key] ?: 0L, denomination.count.toLong())
            }
        }
    }
}
