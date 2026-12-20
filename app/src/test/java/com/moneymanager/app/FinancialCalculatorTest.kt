package com.moneymanager.app

import com.moneymanager.app.core.domain.FinancialCalculator
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.AccountType
import com.moneymanager.app.core.model.Budget
import com.moneymanager.app.core.model.BudgetAlertLevel
import com.moneymanager.app.core.model.CategoryBudget
import com.moneymanager.app.core.model.DefaultCatalog
import com.moneymanager.app.core.model.FriendLoan
import com.moneymanager.app.core.model.FriendLoanType
import com.moneymanager.app.core.model.PaymentMethod
import com.moneymanager.app.core.model.SavingsGoal
import com.moneymanager.app.core.model.Transaction
import com.moneymanager.app.core.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class FinancialCalculatorTest {

    private val bank = Account(
        accountId = "acc_bank",
        accountName = "HDFC Bank",
        accountType = AccountType.BANK,
        openingBalanceMinorUnits = 1_000_000L, // ₹10,000.00
        createdAt = "2026-01-01T00:00:00Z",
        updatedAt = "2026-01-01T00:00:00Z"
    )
    private val cash = Account(
        accountId = "acc_cash",
        accountName = "Wallet Cash",
        accountType = AccountType.CASH,
        openingBalanceMinorUnits = 200_000L, // ₹2,000.00
        createdAt = "2026-01-01T00:00:00Z",
        updatedAt = "2026-01-01T00:00:00Z"
    )
    private val categories = DefaultCatalog.defaultCategories("2026-01-01T00:00:00Z")

    private fun tx(
        id: String,
        type: TransactionType,
        amount: Long,
        accountId: String = "acc_bank",
        destId: String? = null,
        catId: String? = if (type == TransactionType.INCOME) "inc_salary" else if (type == TransactionType.EXPENSE) "exp_food" else null,
        date: String = "2026-03-10",
        method: PaymentMethod = PaymentMethod.UPI
    ) = Transaction(
        transactionId = id,
        transactionType = type,
        amountMinorUnits = amount,
        categoryId = catId,
        accountId = accountId,
        destinationAccountId = destId,
        description = id,
        transactionDate = date,
        createdAt = "2026-03-10T10:00:00Z",
        updatedAt = "2026-03-10T10:00:00Z",
        paymentMethod = method
    )

    @Test
    fun `account balances and transfers preserve total wealth`() {
        val transactions = listOf(
            tx("1", TransactionType.INCOME, 5_000_000L, accountId = "acc_bank"),  // +50,000
            tx("2", TransactionType.EXPENSE, 1_000_000L, accountId = "acc_bank"), // -10,000
            tx("3", TransactionType.TRANSFER, 500_000L, accountId = "acc_bank", destId = "acc_cash") // bank -5k, cash +5k
        )

        val bankBal = FinancialCalculator.calculateAccountBalance(bank, transactions)
        val cashBal = FinancialCalculator.calculateAccountBalance(cash, transactions)
        val totalBal = FinancialCalculator.calculateTotalActiveBalance(listOf(bank, cash), transactions)

        assertEquals(4_500_000L, bankBal) // 10k + 50k - 10k - 5k = 45k
        assertEquals(700_000L, cashBal)   // 2k + 5k = 7k
        assertEquals(5_200_000L, totalBal) // 12k opening + 50k - 10k = 52k (transfer neutral!)
    }

    @Test
    fun `borrow paid directly for user is debt but does not increase account balance`() {
        val loan = FriendLoan(
            loanId = "loan_direct",
            loanType = FriendLoanType.BORROWED,
            friendName = "Asha",
            phoneNumber = "",
            amountMinorUnits = 25_000L,
            accountId = bank.accountId,
            loanDate = "2026-03-10",
            isPaidDirectlyForBorrower = true,
            createdAt = "2026-03-10T10:00:00Z",
            updatedAt = "2026-03-10T10:00:00Z"
        )

        assertEquals(
            bank.openingBalanceMinorUnits,
            FinancialCalculator.calculateAccountBalance(bank, emptyList(), friendLoans = listOf(loan))
        )
        assertEquals(25_000L, FinancialCalculator.calculateFriendLoanSummary(listOf(loan)).toPayMinorUnits)
    }

    @Test
    fun `repayment of direct paid borrow still reduces the paying account`() {
        val loan = FriendLoan(
            loanId = "loan_direct",
            loanType = FriendLoanType.BORROWED,
            friendName = "Asha",
            phoneNumber = "",
            amountMinorUnits = 25_000L,
            accountId = bank.accountId,
            loanDate = "2026-03-10",
            isPaidDirectlyForBorrower = true,
            payments = listOf(
                com.moneymanager.app.core.model.FriendLoanPayment(
                    paymentId = "payment_1",
                    amountMinorUnits = 5_000L,
                    accountId = bank.accountId,
                    paymentDate = "2026-03-11",
                    createdAt = "2026-03-11T10:00:00Z"
                )
            ),
            createdAt = "2026-03-10T10:00:00Z",
            updatedAt = "2026-03-11T10:00:00Z"
        )

        assertEquals(
            bank.openingBalanceMinorUnits - 5_000L,
            FinancialCalculator.calculateAccountBalance(bank, emptyList(), friendLoans = listOf(loan))
        )
    }

    @Test
    fun `period summary excludes transfers and computes exact savings rate`() {
        val transactions = listOf(
            tx("prev_inc", TransactionType.INCOME, 4_000_000L, date = "2026-02-15"),
            tx("prev_exp", TransactionType.EXPENSE, 1_000_000L, date = "2026-02-20"),
            tx("cur_inc", TransactionType.INCOME, 5_000_000L, date = "2026-03-01"),
            tx("cur_exp", TransactionType.EXPENSE, 2_000_000L, date = "2026-03-05"),
            tx("cur_tr", TransactionType.TRANSFER, 1_500_000L, destId = "acc_cash", date = "2026-03-06")
        )

        val summary = FinancialCalculator.calculatePeriodSummary(
            transactions = transactions,
            startDate = LocalDate.of(2026, 3, 1),
            endDate = LocalDate.of(2026, 3, 31),
            includePreviousComparison = true
        )

        assertEquals(5_000_000L, summary.incomeMinorUnits)
        assertEquals(2_000_000L, summary.expenseMinorUnits)
        assertEquals(3_000_000L, summary.savingsMinorUnits)
        assertEquals(BigDecimal("60.00"), summary.savingsRatePercent)
        assertEquals(BigDecimal("25.0"), summary.incomeChangePercent)  // +10k / 40k = +25%
        assertEquals(BigDecimal("100.0"), summary.expenseChangePercent) // +10k / 10k = +100%
    }

    @Test
    fun `category breakdown computes exact percentages`() {
        val transactions = listOf(
            tx("1", TransactionType.EXPENSE, 750_00L, catId = "exp_food"),
            tx("2", TransactionType.EXPENSE, 250_00L, catId = "exp_fuel"),
            tx("3", TransactionType.INCOME, 5_000_00L, catId = "inc_salary")
        )
        val breakdown = FinancialCalculator.calculateCategoryBreakdown(
            transactions, categories, TransactionType.EXPENSE
        )
        assertEquals(2, breakdown.size)
        assertEquals("Food", breakdown[0].categoryName)
        assertEquals(BigDecimal("75.00"), breakdown[0].percentage)
        assertEquals("Fuel", breakdown[1].categoryName)
        assertEquals(BigDecimal("25.00"), breakdown[1].percentage)
    }

    @Test
    fun `budget alerts trigger at 75 90 and 100 percent and ignore transfers and income`() {
        val budget = Budget(
            budgetId = "b1",
            budgetName = "March Budget",
            month = 3,
            year = 2026,
            totalLimitMinorUnits = 1_000_00L, // ₹1,000.00
            categoryBudgets = listOf(
                CategoryBudget("exp_food", 400_00L),
                CategoryBudget("exp_fuel", 300_00L),
                CategoryBudget("exp_rent", 300_00L)
            ),
            createdAt = "2026-03-01T00:00:00Z",
            updatedAt = "2026-03-01T00:00:00Z"
        )
        val transactions = listOf(
            tx("inc", TransactionType.INCOME, 5_000_00L, date = "2026-03-01"),
            tx("tr", TransactionType.TRANSFER, 2_000_00L, destId = "acc_cash", date = "2026-03-02"),
            tx("f1", TransactionType.EXPENSE, 300_00L, catId = "exp_food", date = "2026-03-03"), // 75%
            tx("fu1", TransactionType.EXPENSE, 270_00L, catId = "exp_fuel", date = "2026-03-04"), // 90%
            tx("r1", TransactionType.EXPENSE, 350_00L, catId = "exp_rent", date = "2026-03-05")   // 116.67% exceeded
        )
        val progress = FinancialCalculator.calculateBudgetProgress(budget, transactions, categories)
        assertEquals(920_00L, progress.totalSpentMinorUnits)
        assertEquals(80_00L, progress.totalRemainingMinorUnits)
        assertEquals(BudgetAlertLevel.ALERT_90, progress.overallAlertLevel)

        val food = progress.categoryProgress.first { it.categoryId == "exp_food" }
        val fuel = progress.categoryProgress.first { it.categoryId == "exp_fuel" }
        val rent = progress.categoryProgress.first { it.categoryId == "exp_rent" }
        assertEquals(BudgetAlertLevel.WARNING_75, food.alertLevel)
        assertEquals(BudgetAlertLevel.ALERT_90, fuel.alertLevel)
        assertEquals(BudgetAlertLevel.EXCEEDED, rent.alertLevel)
    }

    @Test
    fun `yearly report aggregates all 12 months accurately`() {
        val transactions = listOf(
            tx("jan", TransactionType.INCOME, 100_000L, date = "2026-01-10"),
            tx("feb", TransactionType.EXPENSE, 40_000L, date = "2026-02-10"),
            tx("dec", TransactionType.INCOME, 50_000L, date = "2026-12-10")
        )
        val report = FinancialCalculator.calculateYearlyReport(transactions, 2026)
        assertEquals(12, report.months.size)
        assertEquals(150_000L, report.totalIncomeMinorUnits)
        assertEquals(40_000L, report.totalExpenseMinorUnits)
        assertEquals(110_000L, report.totalSavingsMinorUnits)
        assertEquals(BigDecimal("73.33"), report.savingsRatePercent)
    }

    @Test
    fun `payment method report breaks down spending accurately`() {
        val transactions = listOf(
            tx("1", TransactionType.EXPENSE, 600_00L, method = PaymentMethod.UPI),
            tx("2", TransactionType.EXPENSE, 400_00L, method = PaymentMethod.CREDIT_CARD)
        )
        val rows = FinancialCalculator.calculatePaymentMethodReport(transactions)
        assertEquals(2, rows.size)
        assertEquals(PaymentMethod.UPI, rows[0].paymentMethod)
        assertEquals(BigDecimal("60.00"), rows[0].expenseSharePercent)
        assertEquals(PaymentMethod.CREDIT_CARD, rows[1].paymentMethod)
        assertEquals(BigDecimal("40.00"), rows[1].expenseSharePercent)
    }

    @Test
    fun `savings goal progress marks completion correctly`() {
        val goal = SavingsGoal(
            goalId = "g1",
            goalName = "Emergency Fund",
            targetAmountMinorUnits = 10_000_00L,
            savedAmountMinorUnits = 10_500_00L,
            createdAt = "2026-01-01T00:00:00Z",
            updatedAt = "2026-01-01T00:00:00Z"
        )
        val progress = FinancialCalculator.calculateGoalProgress(goal)
        assertEquals(0L, progress.remainingMinorUnits)
        assertTrue(progress.isCompleted)
        assertEquals(BigDecimal("105.00"), progress.completionPercent)
    }

    @Test
    fun `checked arithmetic rejects overflow`() {
        assertThrows(IllegalStateException::class.java) {
            FinancialCalculator.safeAdd(Long.MAX_VALUE, 1L)
        }
        assertThrows(IllegalStateException::class.java) {
            FinancialCalculator.safeSubtract(Long.MIN_VALUE, 1L)
        }
    }

    @Test
    fun `account with includeInTotal false is excluded from total while staying fully usable`() {
        val hiddenBank = Account(
            accountId = "acc_secret",
            accountName = "FD / Hidden Bank",
            accountType = AccountType.BANK,
            openingBalanceMinorUnits = 500_000L,
            includeInTotal = false,
            createdAt = "2026-01-01T00:00:00Z",
            updatedAt = "2026-01-01T00:00:00Z"
        )
        val txs = listOf(
            tx("t1", TransactionType.INCOME, 100_000L, accountId = hiddenBank.accountId),
            tx("t2", TransactionType.EXPENSE, 40_000L, accountId = hiddenBank.accountId),
            tx("t3", TransactionType.TRANSFER, 20_000L, accountId = hiddenBank.accountId, destId = cash.accountId)
        )
        // Excluded account balance updates accurately for Income, Expense & Transfer:
        // 500_000 + 100_000 - 40_000 - 20_000 = 540_000
        assertEquals(540_000L, FinancialCalculator.calculateAccountBalance(hiddenBank, txs))
        // Cash receives +20_000 transfer -> 220_000; bank stays 1_000_000 -> Total excludes hiddenBank = 1_220_000!
        val total = FinancialCalculator.calculateTotalActiveBalance(listOf(bank, cash, hiddenBank), txs)
        assertEquals(1_220_000L, total)
    }
}
