package com.moneymanager.app

import com.moneymanager.app.core.model.RecurrenceType
import com.moneymanager.app.core.model.RecurringTransaction
import com.moneymanager.app.core.model.TransactionType
import com.moneymanager.app.feature.recurring.RecurringUiState
import org.junit.Assert.assertEquals
import org.junit.Test

class RecurringUiStateTest {

    @Test
    fun activeRecurringTotalExcludesPausedRules() {
        val state = RecurringUiState(
            rules = listOf(
                recurringRule("rent", 125_000L),
                recurringRule("subscription", 2_500L),
                recurringRule("paused", 90_000L, isActive = false)
            )
        )

        assertEquals(2, state.activeRuleCount)
        assertEquals(127_500L, state.activeRuleAmountMinorUnits)
    }

    private fun recurringRule(
        id: String,
        amountMinorUnits: Long,
        isActive: Boolean = true
    ) = RecurringTransaction(
        recurringId = id,
        title = id,
        transactionType = TransactionType.EXPENSE,
        amountMinorUnits = amountMinorUnits,
        categoryId = null,
        accountId = "account",
        recurrenceType = RecurrenceType.MONTHLY,
        startDate = "2026-01-01",
        nextExecutionDate = "2026-01-01",
        isActive = isActive,
        createdAt = "2026-01-01T00:00:00Z",
        updatedAt = "2026-01-01T00:00:00Z"
    )
}
