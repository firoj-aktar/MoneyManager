package com.moneymanager.app.core.domain

import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.Budget
import com.moneymanager.app.core.model.BudgetAlertLevel
import com.moneymanager.app.core.model.Category
import com.moneymanager.app.core.model.FriendLoan
import com.moneymanager.app.core.model.FriendLoanType
import com.moneymanager.app.core.model.MessPaymentRecord
import com.moneymanager.app.core.model.PaymentMethod
import com.moneymanager.app.core.model.SavingsGoal
import com.moneymanager.app.core.model.TimeFilter
import com.moneymanager.app.core.model.Transaction
import com.moneymanager.app.core.model.TransactionType
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

data class PeriodSummary(
    val incomeMinorUnits: Long,
    val expenseMinorUnits: Long,
    val savingsMinorUnits: Long,
    val savingsRatePercent: BigDecimal, // e.g. 32.50
    val transactionCount: Int,
    val previousIncomeMinorUnits: Long = 0L,
    val previousExpenseMinorUnits: Long = 0L,
    val incomeChangePercent: BigDecimal? = null,
    val expenseChangePercent: BigDecimal? = null
)

data class CategoryBreakdownItem(
    val categoryId: String,
    val categoryName: String,
    val icon: String,
    val color: Long,
    val totalMinorUnits: Long,
    val percentage: BigDecimal,
    val transactionCount: Int
)

data class MonthlyCashFlowRow(
    val month: Int, // 1..12
    val year: Int,
    val monthLabel: String,
    val incomeMinorUnits: Long,
    val expenseMinorUnits: Long,
    val savingsMinorUnits: Long
)

data class YearlyReport(
    val year: Int,
    val months: List<MonthlyCashFlowRow>,
    val totalIncomeMinorUnits: Long,
    val totalExpenseMinorUnits: Long,
    val totalSavingsMinorUnits: Long,
    val savingsRatePercent: BigDecimal
)

data class AccountReportRow(
    val account: Account,
    val computedBalanceMinorUnits: Long,
    val totalIncomeMinorUnits: Long,
    val totalExpenseMinorUnits: Long,
    val incomingTransferMinorUnits: Long,
    val outgoingTransferMinorUnits: Long,
    val transactionCount: Int
)

data class PaymentMethodReportRow(
    val paymentMethod: PaymentMethod,
    val expenseMinorUnits: Long,
    val incomeMinorUnits: Long,
    val transferMinorUnits: Long,
    val expenseSharePercent: BigDecimal,
    val transactionCount: Int
)

data class CategoryBudgetProgress(
    val categoryId: String,
    val categoryName: String,
    val color: Long,
    val icon: String,
    val limitMinorUnits: Long,
    val spentMinorUnits: Long,
    val remainingMinorUnits: Long,
    val utilizationPercent: BigDecimal,
    val alertLevel: BudgetAlertLevel
)

data class BudgetProgress(
    val budget: Budget,
    val totalSpentMinorUnits: Long,
    val totalRemainingMinorUnits: Long,
    val totalUtilizationPercent: BigDecimal,
    val overallAlertLevel: BudgetAlertLevel,
    val categoryProgress: List<CategoryBudgetProgress>
)

data class GoalProgress(
    val goal: SavingsGoal,
    val remainingMinorUnits: Long,
    val completionPercent: BigDecimal,
    val isCompleted: Boolean
)

data class FriendLoanSummary(
    val toReceiveMinorUnits: Long,
    val toPayMinorUnits: Long,
    val netPositionMinorUnits: Long,
    val activeLentCount: Int,
    val activeBorrowedCount: Int,
    val settledCount: Int,
    val overdueCount: Int
)

/**
 * Central domain financial calculation engine.
 *
 * STRICT INVARIANTS:
 * - Zero Double or Float arithmetic anywhere.
 * - Uses checked Long arithmetic (overflow-safe) and BigDecimal for percentages.
 * - Transfers NEVER affect overall income, expense, or wealth totals.
 * - Opening balances are tracked separately from transaction income.
 * - Savings goal contributions are NEVER double-counted as income or expense.
 */
object FinancialCalculator {

    private val HUNDRED = BigDecimal(100)
    private val THRESHOLD_WARNING = BigDecimal(75)
    private val THRESHOLD_ALERT = BigDecimal(90)

    fun safeAdd(a: Long, b: Long): Long = try {
        Math.addExact(a, b)
    } catch (e: ArithmeticException) {
        throw IllegalStateException("Monetary overflow while adding amounts.", e)
    }

    fun safeSubtract(a: Long, b: Long): Long = try {
        Math.subtractExact(a, b)
    } catch (e: ArithmeticException) {
        throw IllegalStateException("Monetary overflow while subtracting amounts.", e)
    }

    /**
     * Computes an account's exact balance:
     * openingBalance + income - expense + incomingTransfers - outgoingTransfers
     * - lentPrincipal + lentRepayments + borrowedPrincipal - borrowedRepayments
     *
     * Note: Friend lent/borrow entries adjust cash/bank balances without distorting
     * Income, Expense, Budgets, or Savings Rate totals.
     */
    fun calculateAccountBalance(
        account: Account,
        allTransactions: List<Transaction>,
        friendLoans: List<FriendLoan> = emptyList(),
        messPayments: List<MessPaymentRecord> = emptyList()
    ): Long {
        var balance = account.openingBalanceMinorUnits
        for (tx in allTransactions) {
            when (tx.transactionType) {
                TransactionType.INCOME -> {
                    if (tx.accountId == account.accountId) {
                        balance = safeAdd(balance, tx.amountMinorUnits)
                    }
                }
                TransactionType.EXPENSE -> {
                    if (tx.accountId == account.accountId) {
                        balance = safeSubtract(balance, tx.amountMinorUnits)
                    }
                }
                TransactionType.TRANSFER -> {
                    if (tx.accountId == account.accountId) {
                        balance = safeSubtract(balance, tx.amountMinorUnits)
                    }
                    if (tx.destinationAccountId == account.accountId) {
                        balance = safeAdd(balance, tx.amountMinorUnits)
                    }
                }
            }
        }
        for (loan in friendLoans) {
            if (loan.entries.isNotEmpty()) {
                for (entry in loan.entries) {
                    if (!entry.excludedFromBank && entry.accountId.isNotBlank() && entry.accountId == account.accountId) {
                        balance = when (loan.loanType) {
                            FriendLoanType.LENT -> safeSubtract(balance, entry.amountMinorUnits)
                            FriendLoanType.BORROWED -> safeAdd(balance, entry.amountMinorUnits)
                        }
                    }
                }
            } else if (!loan.isPaidDirectlyForBorrower && loan.accountId.isNotBlank() && loan.accountId == account.accountId) {
                balance = when (loan.loanType) {
                    FriendLoanType.LENT -> safeSubtract(balance, loan.amountMinorUnits)
                    FriendLoanType.BORROWED -> safeAdd(balance, loan.amountMinorUnits)
                }
            }
            for (payment in loan.payments) {
                if (payment.accountId.isNotBlank() && payment.accountId == account.accountId) {
                    balance = when (loan.loanType) {
                        FriendLoanType.LENT -> safeAdd(balance, payment.amountMinorUnits)
                        FriendLoanType.BORROWED -> safeSubtract(balance, payment.amountMinorUnits)
                    }
                }
            }
        }
        for (mp in messPayments) {
            if (mp.isPaid && mp.paidAccountId == account.accountId) {
                val amt = mp.paidAmountMinorUnits.takeIf { it > 0L } ?: mp.expectedAmountMinorUnits
                if (amt > 0L) balance = safeAdd(balance, amt)
            }
        }
        return balance
    }

    /**
     * Returns accounts with freshly computed `currentBalanceMinorUnits`.
     */
    fun recomputeAccountBalances(
        accounts: List<Account>,
        allTransactions: List<Transaction>,
        friendLoans: List<FriendLoan> = emptyList(),
        messPayments: List<MessPaymentRecord> = emptyList()
    ): List<Account> {
        return accounts.map { account ->
            account.copy(
                currentBalanceMinorUnits = calculateAccountBalance(account, allTransactions, friendLoans, messPayments)
            )
        }
    }

    /**
     * Sum of all active account balances included in Total Balance.
     * Accounts with `includeInTotal = false` remain fully usable everywhere while being excluded here.
     */
    fun calculateTotalActiveBalance(
        accounts: List<Account>,
        allTransactions: List<Transaction>,
        friendLoans: List<FriendLoan> = emptyList(),
        messPayments: List<MessPaymentRecord> = emptyList()
    ): Long {
        var total = 0L
        for (account in accounts) {
            if (account.isActive && account.includeInTotal) {
                total = safeAdd(total, calculateAccountBalance(account, allTransactions, friendLoans, messPayments))
            }
        }
        return total
    }

    /**
     * Computes summary totals across all Lent & Borrow friend records using exact Long math.
     */
    fun calculateFriendLoanSummary(
        friendLoans: List<FriendLoan>,
        today: LocalDate = LocalDate.now()
    ): FriendLoanSummary {
        var toReceive = 0L
        var toPay = 0L
        var activeLent = 0
        var activeBorrowed = 0
        var settled = 0
        var overdue = 0
        for (loan in friendLoans) {
            val remaining = FriendLoanSmsFormatter.remainingAmountMinorUnits(loan)
            if (loan.isSettled || remaining <= 0L) {
                settled++
            } else {
                when (loan.loanType) {
                    FriendLoanType.LENT -> {
                        toReceive = safeAdd(toReceive, remaining)
                        activeLent++
                    }
                    FriendLoanType.BORROWED -> {
                        toPay = safeAdd(toPay, remaining)
                        activeBorrowed++
                    }
                }
                val daysLeft = FriendLoanSmsFormatter.daysUntilReminder(loan.reminderDate, today)
                if (daysLeft != null && daysLeft < 0L) {
                    overdue++
                }
            }
        }
        return FriendLoanSummary(
            toReceiveMinorUnits = toReceive,
            toPayMinorUnits = toPay,
            netPositionMinorUnits = safeSubtract(toReceive, toPay),
            activeLentCount = activeLent,
            activeBorrowedCount = activeBorrowed,
            settledCount = settled,
            overdueCount = overdue
        )
    }

    fun calculateDateRange(
        filter: TimeFilter,
        today: LocalDate = LocalDate.now(),
        customStart: LocalDate? = null,
        customEnd: LocalDate? = null
    ): Pair<LocalDate, LocalDate> {
        return when (filter) {
            TimeFilter.TODAY -> today to today
            TimeFilter.THIS_WEEK -> {
                val start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val end = start.plusDays(6)
                start to end
            }
            TimeFilter.THIS_MONTH -> {
                val ym = YearMonth.from(today)
                ym.atDay(1) to ym.atEndOfMonth()
            }
            TimeFilter.THIS_YEAR -> {
                LocalDate.of(today.year, 1, 1) to LocalDate.of(today.year, 12, 31)
            }
            TimeFilter.CUSTOM -> {
                val start = customStart ?: YearMonth.from(today).atDay(1)
                val end = customEnd ?: today
                if (end.isBefore(start)) end to start else start to end
            }
        }
    }

    fun filterByDateRange(
        transactions: List<Transaction>,
        startDate: LocalDate,
        endDate: LocalDate
    ): List<Transaction> {
        return transactions.filter { tx ->
            val d = DateTimeUtils.parseLocalDate(tx.transactionDate) ?: return@filter false
            !d.isBefore(startDate) && !d.isAfter(endDate)
        }
    }

    fun calculatePeriodSummary(
        transactions: List<Transaction>,
        startDate: LocalDate,
        endDate: LocalDate,
        includePreviousComparison: Boolean = true
    ): PeriodSummary {
        val periodTx = filterByDateRange(transactions, startDate, endDate)
        var income = 0L
        var expense = 0L
        for (tx in periodTx) {
            when (tx.transactionType) {
                TransactionType.INCOME -> income = safeAdd(income, tx.amountMinorUnits)
                TransactionType.EXPENSE -> expense = safeAdd(expense, tx.amountMinorUnits)
                TransactionType.TRANSFER -> Unit // Transfers excluded from income & expense.
            }
        }
        val savings = safeSubtract(income, expense)
        val savingsRate = calculatePercentage(savings, income)

        var prevIncome = 0L
        var prevExpense = 0L
        var incomeChange: BigDecimal? = null
        var expenseChange: BigDecimal? = null

        if (includePreviousComparison) {
            val (prevStart, prevEnd) = previousEquivalentRange(startDate, endDate)
            val prevTx = filterByDateRange(transactions, prevStart, prevEnd)
            for (tx in prevTx) {
                when (tx.transactionType) {
                    TransactionType.INCOME -> prevIncome = safeAdd(prevIncome, tx.amountMinorUnits)
                    TransactionType.EXPENSE -> prevExpense = safeAdd(prevExpense, tx.amountMinorUnits)
                    TransactionType.TRANSFER -> Unit
                }
            }
            incomeChange = calculateChangePercent(income, prevIncome)
            expenseChange = calculateChangePercent(expense, prevExpense)
        }

        return PeriodSummary(
            incomeMinorUnits = income,
            expenseMinorUnits = expense,
            savingsMinorUnits = savings,
            savingsRatePercent = savingsRate,
            transactionCount = periodTx.size,
            previousIncomeMinorUnits = prevIncome,
            previousExpenseMinorUnits = prevExpense,
            incomeChangePercent = incomeChange,
            expenseChangePercent = expenseChange
        )
    }

    private fun previousEquivalentRange(startDate: LocalDate, endDate: LocalDate): Pair<LocalDate, LocalDate> {
        val isFullMonth = startDate.dayOfMonth == 1 &&
            YearMonth.from(startDate) == YearMonth.from(endDate) &&
            endDate == YearMonth.from(startDate).atEndOfMonth()
        return if (isFullMonth) {
            val prevYm = YearMonth.from(startDate).minusMonths(1)
            prevYm.atDay(1) to prevYm.atEndOfMonth()
        } else {
            val days = java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate) + 1L
            val prevEnd = startDate.minusDays(1)
            val prevStart = prevEnd.minusDays(days - 1L)
            prevStart to prevEnd
        }
    }

    fun calculateCategoryBreakdown(
        transactions: List<Transaction>,
        categories: List<Category>,
        type: TransactionType
    ): List<CategoryBreakdownItem> {
        require(type == TransactionType.EXPENSE || type == TransactionType.INCOME) {
            "Category breakdown supports EXPENSE or INCOME only."
        }
        val categoryMap = categories.associateBy { it.categoryId }
        val filtered = transactions.filter { it.transactionType == type }
        val grouped = filtered.groupBy { it.categoryId ?: "uncategorized" }
        var grandTotal = 0L
        for (tx in filtered) {
            grandTotal = safeAdd(grandTotal, tx.amountMinorUnits)
        }
        return grouped.map { (catId, txs) ->
            var catTotal = 0L
            for (tx in txs) {
                catTotal = safeAdd(catTotal, tx.amountMinorUnits)
            }
            val category = categoryMap[catId]
            CategoryBreakdownItem(
                categoryId = catId,
                categoryName = category?.name ?: "Uncategorized",
                icon = category?.icon ?: "category",
                color = category?.color ?: 0xFF64748B,
                totalMinorUnits = catTotal,
                percentage = calculatePercentage(catTotal, grandTotal),
                transactionCount = txs.size
            )
        }.sortedByDescending { it.totalMinorUnits }
    }

    fun calculateYearlyReport(
        transactions: List<Transaction>,
        year: Int
    ): YearlyReport {
        val monthRows = (1..12).map { month ->
            val ym = YearMonth.of(year, month)
            val monthTx = filterByDateRange(transactions, ym.atDay(1), ym.atEndOfMonth())
            var inc = 0L
            var exp = 0L
            for (tx in monthTx) {
                when (tx.transactionType) {
                    TransactionType.INCOME -> inc = safeAdd(inc, tx.amountMinorUnits)
                    TransactionType.EXPENSE -> exp = safeAdd(exp, tx.amountMinorUnits)
                    TransactionType.TRANSFER -> Unit
                }
            }
            MonthlyCashFlowRow(
                month = month,
                year = year,
                monthLabel = DateTimeUtils.formatShortMonth(month),
                incomeMinorUnits = inc,
                expenseMinorUnits = exp,
                savingsMinorUnits = safeSubtract(inc, exp)
            )
        }
        var totalInc = 0L
        var totalExp = 0L
        for (row in monthRows) {
            totalInc = safeAdd(totalInc, row.incomeMinorUnits)
            totalExp = safeAdd(totalExp, row.expenseMinorUnits)
        }
        val totalSav = safeSubtract(totalInc, totalExp)
        return YearlyReport(
            year = year,
            months = monthRows,
            totalIncomeMinorUnits = totalInc,
            totalExpenseMinorUnits = totalExp,
            totalSavingsMinorUnits = totalSav,
            savingsRatePercent = calculatePercentage(totalSav, totalInc)
        )
    }

    fun calculateLastNMonthsTrend(
        transactions: List<Transaction>,
        endYearMonth: YearMonth = YearMonth.now(),
        monthCount: Int = 6
    ): List<MonthlyCashFlowRow> {
        require(monthCount in 1..24) { "monthCount must be between 1 and 24." }
        return (monthCount - 1 downTo 0).map { offset ->
            val ym = endYearMonth.minusMonths(offset.toLong())
            val monthTx = filterByDateRange(transactions, ym.atDay(1), ym.atEndOfMonth())
            var inc = 0L
            var exp = 0L
            for (tx in monthTx) {
                when (tx.transactionType) {
                    TransactionType.INCOME -> inc = safeAdd(inc, tx.amountMinorUnits)
                    TransactionType.EXPENSE -> exp = safeAdd(exp, tx.amountMinorUnits)
                    TransactionType.TRANSFER -> Unit
                }
            }
            MonthlyCashFlowRow(
                month = ym.monthValue,
                year = ym.year,
                monthLabel = DateTimeUtils.formatShortMonth(ym.monthValue),
                incomeMinorUnits = inc,
                expenseMinorUnits = exp,
                savingsMinorUnits = safeSubtract(inc, exp)
            )
        }
    }

    fun calculateAccountReport(
        accounts: List<Account>,
        allTransactions: List<Transaction>,
        friendLoans: List<FriendLoan> = emptyList(),
        messPayments: List<MessPaymentRecord> = emptyList()
    ): List<AccountReportRow> {
        return accounts.map { account ->
            var inc = 0L
            var exp = 0L
            var inTr = 0L
            var outTr = 0L
            var count = 0
            for (tx in allTransactions) {
                when (tx.transactionType) {
                    TransactionType.INCOME -> if (tx.accountId == account.accountId) {
                        inc = safeAdd(inc, tx.amountMinorUnits)
                        count++
                    }
                    TransactionType.EXPENSE -> if (tx.accountId == account.accountId) {
                        exp = safeAdd(exp, tx.amountMinorUnits)
                        count++
                    }
                    TransactionType.TRANSFER -> {
                        if (tx.accountId == account.accountId) {
                            outTr = safeAdd(outTr, tx.amountMinorUnits)
                            count++
                        }
                        if (tx.destinationAccountId == account.accountId) {
                            inTr = safeAdd(inTr, tx.amountMinorUnits)
                            count++
                        }
                    }
                }
            }
            val balance = calculateAccountBalance(account, allTransactions, friendLoans, messPayments)
            AccountReportRow(
                account = account,
                computedBalanceMinorUnits = balance,
                totalIncomeMinorUnits = inc,
                totalExpenseMinorUnits = exp,
                incomingTransferMinorUnits = inTr,
                outgoingTransferMinorUnits = outTr,
                transactionCount = count
            )
        }
    }

    fun calculatePaymentMethodReport(transactions: List<Transaction>): List<PaymentMethodReportRow> {
        var totalExpense = 0L
        for (tx in transactions) {
            if (tx.transactionType == TransactionType.EXPENSE) {
                totalExpense = safeAdd(totalExpense, tx.amountMinorUnits)
            }
        }
        return PaymentMethod.entries.map { method ->
            val matching = transactions.filter { it.paymentMethod == method }
            var inc = 0L
            var exp = 0L
            var tr = 0L
            for (tx in matching) {
                when (tx.transactionType) {
                    TransactionType.INCOME -> inc = safeAdd(inc, tx.amountMinorUnits)
                    TransactionType.EXPENSE -> exp = safeAdd(exp, tx.amountMinorUnits)
                    TransactionType.TRANSFER -> tr = safeAdd(tr, tx.amountMinorUnits)
                }
            }
            PaymentMethodReportRow(
                paymentMethod = method,
                expenseMinorUnits = exp,
                incomeMinorUnits = inc,
                transferMinorUnits = tr,
                expenseSharePercent = calculatePercentage(exp, totalExpense),
                transactionCount = matching.size
            )
        }.filter { it.transactionCount > 0 || it.expenseMinorUnits > 0L }
            .sortedByDescending { it.expenseMinorUnits }
    }

    /**
     * Computes budget progress using ONLY actual EXPENSE transactions in that budget's month & year.
     * Excludes INCOME and TRANSFER transactions strictly.
     */
    fun calculateBudgetProgress(
        budget: Budget,
        transactions: List<Transaction>,
        categories: List<Category>
    ): BudgetProgress {
        val ym = YearMonth.of(budget.year, budget.month)
        val expenseTx = filterByDateRange(transactions, ym.atDay(1), ym.atEndOfMonth())
            .filter { it.transactionType == TransactionType.EXPENSE }

        var totalSpent = 0L
        for (tx in expenseTx) {
            totalSpent = safeAdd(totalSpent, tx.amountMinorUnits)
        }
        val categoryMap = categories.associateBy { it.categoryId }
        val spentByCategory = expenseTx.groupBy { it.categoryId ?: "" }
            .mapValues { (_, list) ->
                var s = 0L
                for (tx in list) s = safeAdd(s, tx.amountMinorUnits)
                s
            }

        val catProgress = budget.categoryBudgets.map { cb ->
            val cat = categoryMap[cb.categoryId]
            val spent = spentByCategory[cb.categoryId] ?: 0L
            val util = calculatePercentage(spent, cb.limitMinorUnits)
            CategoryBudgetProgress(
                categoryId = cb.categoryId,
                categoryName = cat?.name ?: "Category",
                color = cat?.color ?: 0xFF64748B,
                icon = cat?.icon ?: "category",
                limitMinorUnits = cb.limitMinorUnits,
                spentMinorUnits = spent,
                remainingMinorUnits = safeSubtract(cb.limitMinorUnits, spent),
                utilizationPercent = util,
                alertLevel = classifyBudgetAlert(util)
            )
        }.sortedByDescending { it.utilizationPercent }

        val totalUtil = calculatePercentage(totalSpent, budget.totalLimitMinorUnits)
        return BudgetProgress(
            budget = budget,
            totalSpentMinorUnits = totalSpent,
            totalRemainingMinorUnits = safeSubtract(budget.totalLimitMinorUnits, totalSpent),
            totalUtilizationPercent = totalUtil,
            overallAlertLevel = classifyBudgetAlert(totalUtil),
            categoryProgress = catProgress
        )
    }

    fun classifyBudgetAlert(utilizationPercent: BigDecimal): BudgetAlertLevel = when {
        utilizationPercent >= HUNDRED -> BudgetAlertLevel.EXCEEDED
        utilizationPercent >= THRESHOLD_ALERT -> BudgetAlertLevel.ALERT_90
        utilizationPercent >= THRESHOLD_WARNING -> BudgetAlertLevel.WARNING_75
        else -> BudgetAlertLevel.NORMAL
    }

    fun calculateGoalProgress(goal: SavingsGoal): GoalProgress {
        val remaining = (safeSubtract(goal.targetAmountMinorUnits, goal.savedAmountMinorUnits)).coerceAtLeast(0L)
        val completion = calculatePercentage(goal.savedAmountMinorUnits, goal.targetAmountMinorUnits)
        val completed = goal.isCompleted || (goal.targetAmountMinorUnits > 0L && goal.savedAmountMinorUnits >= goal.targetAmountMinorUnits)
        return GoalProgress(
            goal = goal,
            remainingMinorUnits = remaining,
            completionPercent = completion,
            isCompleted = completed
        )
    }

    /**
     * Computes `(numerator / denominator) * 100` using BigDecimal with scale 2 (HALF_UP).
     * Returns 0.00 when denominator is <= 0.
     */
    fun calculatePercentage(numerator: Long, denominator: Long): BigDecimal {
        if (denominator <= 0L) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        return BigDecimal.valueOf(numerator)
            .multiply(HUNDRED)
            .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP)
    }

    fun calculateChangePercent(current: Long, previous: Long): BigDecimal? {
        if (previous <= 0L) return null
        return BigDecimal.valueOf(safeSubtract(current, previous))
            .multiply(HUNDRED)
            .divide(BigDecimal.valueOf(previous), 1, RoundingMode.HALF_UP)
    }
}
