package com.moneymanager.app.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.domain.FinancialCalculator
import com.moneymanager.app.core.domain.FriendLoanSmsFormatter
import com.moneymanager.app.core.domain.MessMessageFormatter
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.Budget
import com.moneymanager.app.core.model.Category
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DateFormatPreference
import com.moneymanager.app.core.model.FriendLoan
import com.moneymanager.app.core.model.FriendLoanType
import com.moneymanager.app.core.model.PaymentReminder
import com.moneymanager.app.core.model.RecurringTransaction
import com.moneymanager.app.core.model.SavingsGoal
import com.moneymanager.app.core.model.Transaction
import com.moneymanager.app.core.model.TransactionType
import com.moneymanager.app.feature.help.HelpGuideCatalog
import com.moneymanager.app.feature.help.HelpGuideTopic
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

enum class GlobalSearchScope(val label: String) {
    ALL("All"),
    BANKS("Banks & Cash"),
    TRANSACTIONS("Transactions"),
    LENT_BORROW("Lend & Borrow"),
    COLLECTIONS("Collections"),
    CATEGORIES("Categories"),
    OTHER("More")
}

sealed class GlobalSearchResult {
    abstract val key: String
    abstract val title: String
    abstract val subtitle: String
    abstract val badgeLabel: String
    abstract val amountLabel: String?
    abstract val scope: GlobalSearchScope

    data class AccountHit(
        val account: Account,
        override val key: String,
        override val title: String,
        override val subtitle: String,
        override val badgeLabel: String,
        override val amountLabel: String?
    ) : GlobalSearchResult() {
        override val scope = GlobalSearchScope.BANKS
    }

    data class TransactionHit(
        val tx: Transaction,
        override val key: String,
        override val title: String,
        override val subtitle: String,
        override val badgeLabel: String,
        override val amountLabel: String?
    ) : GlobalSearchResult() {
        override val scope = GlobalSearchScope.TRANSACTIONS
    }

    data class LoanHit(
        val loan: FriendLoan,
        override val key: String,
        override val title: String,
        override val subtitle: String,
        override val badgeLabel: String,
        override val amountLabel: String?
    ) : GlobalSearchResult() {
        override val scope = GlobalSearchScope.LENT_BORROW
    }

    data class GroupMemberHit(
        override val key: String,
        override val title: String,
        override val subtitle: String,
        override val badgeLabel: String,
        override val amountLabel: String?
    ) : GlobalSearchResult() {
        override val scope = GlobalSearchScope.COLLECTIONS
    }

    data class CategoryHit(
        val category: Category,
        override val key: String,
        override val title: String,
        override val subtitle: String,
        override val badgeLabel: String
    ) : GlobalSearchResult() {
        override val amountLabel: String? = null
        override val scope = GlobalSearchScope.CATEGORIES
    }

    data class BudgetHit(
        val budget: Budget,
        override val key: String,
        override val title: String,
        override val subtitle: String,
        override val badgeLabel: String,
        override val amountLabel: String?
    ) : GlobalSearchResult() {
        override val scope = GlobalSearchScope.OTHER
    }

    data class GoalHit(
        val goal: SavingsGoal,
        override val key: String,
        override val title: String,
        override val subtitle: String,
        override val badgeLabel: String,
        override val amountLabel: String?
    ) : GlobalSearchResult() {
        override val scope = GlobalSearchScope.OTHER
    }

    data class RecurringHit(
        val rule: RecurringTransaction,
        override val key: String,
        override val title: String,
        override val subtitle: String,
        override val badgeLabel: String,
        override val amountLabel: String?
    ) : GlobalSearchResult() {
        override val scope = GlobalSearchScope.OTHER
    }

    data class ReminderHit(
        val reminder: PaymentReminder,
        override val key: String,
        override val title: String,
        override val subtitle: String,
        override val badgeLabel: String,
        override val amountLabel: String?
    ) : GlobalSearchResult() {
        override val scope = GlobalSearchScope.OTHER
    }

    data class HelpHit(
        val topic: HelpGuideTopic,
        override val key: String,
        override val title: String,
        override val subtitle: String,
        override val badgeLabel: String
    ) : GlobalSearchResult() {
        override val amountLabel: String? = null
        override val scope = GlobalSearchScope.OTHER
    }
}

data class GlobalSearchUiState(
    val query: String = "",
    val selectedScope: GlobalSearchScope = GlobalSearchScope.ALL,
    val results: List<GlobalSearchResult> = emptyList(),
    val totalCount: Int = 0,
    val currency: CurrencyCode = CurrencyCode.INR,
    val dateFormat: DateFormatPreference = DateFormatPreference.DD_MMM_YYYY,
    val isBalanceMasked: Boolean = false
)

@HiltViewModel
class GlobalSearchViewModel @Inject constructor(
    private val financeRepository: FinanceRepository
) : ViewModel() {

    private val _query = MutableStateFlow("")
    private val _scope = MutableStateFlow(GlobalSearchScope.ALL)

    val uiState: StateFlow<GlobalSearchUiState> = combine(
        financeRepository.snapshot,
        financeRepository.visibility,
        financeRepository.paymentReminders,
        _query,
        _scope
    ) { snapshot, vis, reminders, rawQuery, scope ->
        val q = rawQuery.trim().lowercase()
        val currency = snapshot.settings.currency
        val dateFormat = snapshot.settings.dateFormat
        val allHits = if (q.isEmpty()) {
            emptyList()
        } else {
            val hits = mutableListOf<GlobalSearchResult>()
            val accMap = snapshot.accounts.associateBy { it.accountId }
            val catMap = snapshot.categories.associateBy { it.categoryId }

            // 1. Banks / Wallets / Cash
            snapshot.accounts.forEach { acc ->
                val bal = FinancialCalculator.calculateAccountBalance(
                    acc, snapshot.transactions, snapshot.friendLoans, snapshot.messData.payments
                )
                val hay = "${acc.accountName} ${acc.accountType.label} ${acc.bankCode.orEmpty()} bank cash wallet card".lowercase()
                if (hay.contains(q)) {
                    val hidden = vis.totalBalanceHidden || acc.accountId in snapshot.settings.hiddenAccountIds
                    hits.add(
                        GlobalSearchResult.AccountHit(
                            account = acc.copy(currentBalanceMinorUnits = bal),
                            key = "acc_${acc.accountId}",
                            title = acc.accountName,
                            subtitle = "${acc.accountType.label}${if (!acc.isActive) " · Off" else ""}",
                            badgeLabel = if (acc.accountType.name == "CASH") "Cash" else "Bank",
                            amountLabel = MoneyFormatter.format(bal, currency, maskBalance = hidden)
                        )
                    )
                }
            }

            // 2. Transactions (Income / Expense / Transfer)
            snapshot.transactions.forEach { tx ->
                val cat = tx.categoryId?.let { catMap[it] }
                val acc = accMap[tx.accountId]
                val dest = tx.destinationAccountId?.let { accMap[it] }
                val amountStr = MoneyFormatter.format(tx.amountMinorUnits, currency, maskBalance = false)
                val hay = "${tx.description} ${tx.notes.orEmpty()} ${tx.tags.joinToString(" ")} ${tx.transactionType.label} ${tx.paymentMethod.label} ${cat?.name.orEmpty()} ${acc?.accountName.orEmpty()} ${dest?.accountName.orEmpty()} $amountStr".lowercase()
                if (hay.contains(q)) {
                    val prefix = when (tx.transactionType) {
                        TransactionType.INCOME -> "+"
                        TransactionType.EXPENSE -> "-"
                        TransactionType.TRANSFER -> ""
                    }
                    hits.add(
                        GlobalSearchResult.TransactionHit(
                            tx = tx,
                            key = "tx_${tx.transactionId}",
                            title = tx.description.ifBlank { cat?.name ?: tx.transactionType.label },
                            subtitle = "${acc?.accountName ?: "Account"} · ${DateTimeUtils.formatDate(tx.transactionDate, dateFormat)}",
                            badgeLabel = tx.transactionType.label,
                            amountLabel = if (tx.isAmountHidden) "${currency.symbol}••••" else "$prefix$amountStr"
                        )
                    )
                }
            }

            // 3. Lent & Borrow
            snapshot.friendLoans.forEach { loan ->
                val acc = accMap[loan.accountId]
                val rem = FriendLoanSmsFormatter.remainingAmountMinorUnits(loan)
                val hay = "${loan.friendName} ${loan.phoneNumber} ${loan.notes.orEmpty()} ${loan.loanType.shortLabel} lent lend borrow ${acc?.accountName.orEmpty()}".lowercase()
                if (hay.contains(q)) {
                    hits.add(
                        GlobalSearchResult.LoanHit(
                            loan = loan,
                            key = "loan_${loan.loanId}",
                            title = loan.friendName,
                            subtitle = "${loan.phoneNumber.ifBlank { "No phone" }} · ${acc?.accountName ?: "Account"}",
                            badgeLabel = if (loan.loanType == FriendLoanType.LENT) "Lent" else "Borrowed",
                            amountLabel = if (loan.isAmountHidden) "${currency.symbol}••••"
                            else MoneyFormatter.format(rem, currency, maskBalance = false)
                        )
                    )
                }
            }

            // 4. Group Collections (groups + members)
            val groups = snapshot.messData.resolvedGroups()
            val groupsById = groups.associateBy { it.groupId }
            groups.forEach { g ->
                val hay = "${g.config.messName} ${g.config.groupType} group collection mess school".lowercase()
                if (hay.contains(q)) {
                    hits.add(
                        GlobalSearchResult.GroupMemberHit(
                            key = "grp_${g.groupId}",
                            title = g.config.messName,
                            subtitle = "Collection Group · ${g.config.groupType}",
                            badgeLabel = g.config.groupType.ifBlank { "Group" },
                            amountLabel = null
                        )
                    )
                }
            }
            snapshot.messData.members.forEach { m ->
                val g = groupsById[m.groupId]
                val extra = m.customFieldValues.values.joinToString(" ")
                val hay = "${m.name} ${m.phoneNumber} ${m.roomOrNote.orEmpty()} $extra ${g?.config?.messName.orEmpty()} ${g?.config?.groupType.orEmpty()} collection member".lowercase()
                if (hay.contains(q)) {
                    hits.add(
                        GlobalSearchResult.GroupMemberHit(
                            key = "mem_${m.memberId}",
                            title = m.name,
                            subtitle = "${g?.config?.messName ?: "Group"} · ${m.phoneNumber.ifBlank { "Member" }}",
                            badgeLabel = "Member",
                            amountLabel = if (vis.messHidden) "${currency.symbol}••••"
                            else MoneyFormatter.format(m.monthlyAmountMinorUnits, currency, maskBalance = false)
                        )
                    )
                }
            }

            // 5. Categories
            snapshot.categories.forEach { cat ->
                val hay = "${cat.name} ${cat.type.label} category".lowercase()
                if (hay.contains(q)) {
                    hits.add(
                        GlobalSearchResult.CategoryHit(
                            category = cat,
                            key = "cat_${cat.categoryId}",
                            title = cat.name,
                            subtitle = "${cat.type.label} Category",
                            badgeLabel = "Category"
                        )
                    )
                }
            }

            // 6. Budgets
            snapshot.budgets.forEach { b ->
                val mLabel = MessMessageFormatter.formatMonthLabel("${b.year}-${b.month.toString().padStart(2, '0')}")
                val hay = "${b.budgetName} $mLabel budget".lowercase()
                if (hay.contains(q)) {
                    hits.add(
                        GlobalSearchResult.BudgetHit(
                            budget = b,
                            key = "bud_${b.budgetId}",
                            title = b.budgetName,
                            subtitle = mLabel,
                            badgeLabel = "Budget",
                            amountLabel = if (snapshot.settings.hideBudgetsByDefault) "${currency.symbol}••••"
                            else MoneyFormatter.format(b.totalLimitMinorUnits, currency, maskBalance = false)
                        )
                    )
                }
            }

            // 7. Savings Goals
            snapshot.savingsGoals.forEach { g ->
                val hay = "${g.goalName} ${g.description.orEmpty()} savings goal".lowercase()
                if (hay.contains(q)) {
                    hits.add(
                        GlobalSearchResult.GoalHit(
                            goal = g,
                            key = "goal_${g.goalId}",
                            title = g.goalName,
                            subtitle = "Target ${MoneyFormatter.format(g.targetAmountMinorUnits, currency, maskBalance = snapshot.settings.hideGoalsByDefault)}",
                            badgeLabel = "Goal",
                            amountLabel = MoneyFormatter.format(g.savedAmountMinorUnits, currency, maskBalance = snapshot.settings.hideGoalsByDefault)
                        )
                    )
                }
            }

            // 8. Recurring Rules
            snapshot.recurringTransactions.forEach { r ->
                val hay = "${r.title} ${r.notes.orEmpty()} ${r.recurrenceType.label} recurring auto".lowercase()
                if (hay.contains(q)) {
                    hits.add(
                        GlobalSearchResult.RecurringHit(
                            rule = r,
                            key = "rec_${r.recurringId}",
                            title = r.title,
                            subtitle = "${r.recurrenceType.label} · Next ${DateTimeUtils.formatDate(r.nextExecutionDate, dateFormat)}",
                            badgeLabel = "Recurring",
                            amountLabel = MoneyFormatter.format(r.amountMinorUnits, currency, maskBalance = snapshot.settings.hideRecurringByDefault)
                        )
                    )
                }
            }

            // 9. Payment Reminders / Alerts
            reminders.forEach { rem ->
                val hay = "${rem.title} ${rem.note.orEmpty()} alert reminder notification".lowercase()
                if (hay.contains(q)) {
                    hits.add(
                        GlobalSearchResult.ReminderHit(
                            reminder = rem,
                            key = "rem_${rem.reminderId}",
                            title = rem.title,
                            subtitle = "Due ${DateTimeUtils.formatDate(rem.dueDate, dateFormat)}",
                            badgeLabel = if (rem.isDone) "Done" else "Alert",
                            amountLabel = rem.amountMinorUnits?.let { MoneyFormatter.format(it, currency, maskBalance = false) }
                        )
                    )
                }
            }

            // 10. Help Guide Topics
            HelpGuideCatalog.topics.forEach { topic ->
                val hay = "${topic.title} ${topic.summary} ${topic.keywords} help guide".lowercase()
                if (hay.contains(q)) {
                    hits.add(
                        GlobalSearchResult.HelpHit(
                            topic = topic,
                            key = "help_${topic.id}",
                            title = topic.title,
                            subtitle = topic.summary,
                            badgeLabel = "Help"
                        )
                    )
                }
            }

            hits
        }

        val scoped = if (scope == GlobalSearchScope.ALL) allHits else allHits.filter { it.scope == scope }
        GlobalSearchUiState(
            query = rawQuery,
            selectedScope = scope,
            results = scoped,
            totalCount = allHits.size,
            currency = currency,
            dateFormat = dateFormat,
            isBalanceMasked = vis.totalBalanceHidden
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GlobalSearchUiState()
    )

    fun updateQuery(text: String) {
        _query.value = text
    }

    fun selectScope(scope: GlobalSearchScope) {
        _scope.value = scope
    }
}
