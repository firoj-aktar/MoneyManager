package com.moneymanager.app

import com.moneymanager.app.core.domain.CashDenominationCalculator
import com.moneymanager.app.core.model.CashDenominationBreakdown
import com.moneymanager.app.core.model.CashDenominationCount
import com.moneymanager.app.core.model.CashDenominationKind
import com.moneymanager.app.core.model.PaymentMethod
import com.moneymanager.app.core.model.Transaction
import com.moneymanager.app.core.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CashDenominationCalculatorTest {
    @Test
    fun incomeCountsIndianNotesAndCoins() {
        val breakdown = CashDenominationBreakdown(
            tendered = listOf(
                CashDenominationCount(CashDenominationKind.NOTE, 20, 2),
                CashDenominationCount(CashDenominationKind.COIN, 5, 1)
            )
        )

        assertEquals(
            4_500L,
            CashDenominationCalculator.transactionAmountMinorUnits(TransactionType.INCOME, breakdown)
        )
    }

    @Test
    fun expenseAmountSubtractsChangeReturned() {
        val breakdown = CashDenominationBreakdown(
            tendered = listOf(CashDenominationCount(CashDenominationKind.NOTE, 20, 1)),
            changeReturned = listOf(CashDenominationCount(CashDenominationKind.NOTE, 10, 1))
        )

        assertEquals(
            1_000L,
            CashDenominationCalculator.transactionAmountMinorUnits(TransactionType.EXPENSE, breakdown)
        )
    }

    @Test
    fun expenseChangeCannotExceedCashTendered() {
        val breakdown = CashDenominationBreakdown(
            tendered = listOf(CashDenominationCount(CashDenominationKind.NOTE, 10, 1)),
            changeReturned = listOf(CashDenominationCount(CashDenominationKind.NOTE, 20, 1))
        )

        assertNull(
            CashDenominationCalculator.transactionAmountMinorUnits(TransactionType.EXPENSE, breakdown)
        )
    }

    @Test
    fun cashInventoryAddsIncomeAndReconcilesExpenseChange() {
        val transactions = listOf(
            transaction(
                id = "income",
                type = TransactionType.INCOME,
                accountId = "cash",
                amountMinorUnits = 4_000L,
                breakdown = CashDenominationBreakdown(
                    tendered = listOf(CashDenominationCount(CashDenominationKind.NOTE, 20, 2))
                )
            ),
            transaction(
                id = "expense",
                type = TransactionType.EXPENSE,
                accountId = "cash",
                amountMinorUnits = 1_000L,
                breakdown = CashDenominationBreakdown(
                    tendered = listOf(CashDenominationCount(CashDenominationKind.NOTE, 20, 1)),
                    changeReturned = listOf(CashDenominationCount(CashDenominationKind.NOTE, 10, 1))
                )
            )
        )

        val inventory = CashDenominationCalculator.calculateAccountInventory(
            accountId = "cash",
            openingBalanceMinorUnits = 5_000L,
            transactions = transactions
        )

        assertEquals(3_000L, inventory.countedBalanceMinorUnits)
        assertEquals(5_000L, inventory.uncountedBalanceMinorUnits)
        assertEquals(1L, inventory.items.single { it.denominationRupees == 20 }.count)
        assertEquals(1L, inventory.items.single { it.denominationRupees == 10 }.count)
    }

    @Test
    fun cashToCashTransferMovesDenominationsBetweenAccounts() {
        val transactions = listOf(
            transaction(
                id = "income",
                type = TransactionType.INCOME,
                accountId = "cash-a",
                amountMinorUnits = 4_000L,
                breakdown = CashDenominationBreakdown(
                    tendered = listOf(CashDenominationCount(CashDenominationKind.NOTE, 20, 2))
                )
            ),
            transaction(
                id = "transfer",
                type = TransactionType.TRANSFER,
                accountId = "cash-a",
                destinationAccountId = "cash-b",
                amountMinorUnits = 2_000L,
                breakdown = CashDenominationBreakdown(
                    tendered = listOf(CashDenominationCount(CashDenominationKind.NOTE, 20, 1))
                )
            )
        )

        val source = CashDenominationCalculator.calculateAccountInventory("cash-a", 5_000L, transactions)
        val destination = CashDenominationCalculator.calculateAccountInventory("cash-b", 0L, transactions)

        assertEquals(1L, source.items.single { it.denominationRupees == 20 }.count)
        assertEquals(1L, destination.items.single { it.denominationRupees == 20 }.count)
        assertEquals(5_000L, source.uncountedBalanceMinorUnits)
    }

    private fun transaction(
        id: String,
        type: TransactionType,
        accountId: String,
        amountMinorUnits: Long,
        breakdown: CashDenominationBreakdown,
        destinationAccountId: String? = null
    ) = Transaction(
        transactionId = id,
        transactionType = type,
        amountMinorUnits = amountMinorUnits,
        categoryId = null,
        accountId = accountId,
        destinationAccountId = destinationAccountId,
        description = id,
        transactionDate = "2026-12-19",
        createdAt = "2026-12-19T10:00:00Z",
        updatedAt = "2026-12-19T10:00:00Z",
        paymentMethod = PaymentMethod.CASH,
        cashDenominationBreakdown = breakdown
    )
}
