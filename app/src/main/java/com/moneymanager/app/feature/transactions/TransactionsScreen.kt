package com.moneymanager.app.feature.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.AppSearchField
import com.moneymanager.app.core.designsystem.BankLogoBadge
import com.moneymanager.app.core.designsystem.ColorfulBorderOptionChip
import com.moneymanager.app.core.designsystem.ColorfulDateRangePickerDialog
import com.moneymanager.app.core.designsystem.ConfirmDialog
import com.moneymanager.app.core.designsystem.EmptyStateView
import com.moneymanager.app.core.designsystem.IconBadge
import com.moneymanager.app.core.designsystem.LoadingView
import com.moneymanager.app.core.designsystem.LocalAppStrings
import com.moneymanager.app.core.designsystem.PremiumCard
import com.moneymanager.app.core.designsystem.StatusPill
import com.moneymanager.app.core.designsystem.tabular
import com.moneymanager.app.core.designsystem.transactionTypeColor
import com.moneymanager.app.core.domain.MessMessageFormatter
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DateFormatPreference
import com.moneymanager.app.core.model.FriendLoanType
import com.moneymanager.app.core.model.Transaction
import com.moneymanager.app.core.model.TransactionSort
import com.moneymanager.app.core.model.TransactionType
import com.moneymanager.app.feature.dashboard.TransactionRowCard
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    state: TransactionsUiState,
    onSearchChange: (String) -> Unit,
    onTypeFilter: (TransactionType?) -> Unit,
    onCategoryFilter: (String?) -> Unit,
    onAccountFilter: (String?) -> Unit,
    onDateRangeFilter: (LocalDate?, LocalDate?) -> Unit,
    onSortChange: (TransactionSort) -> Unit,
    onClearFilters: () -> Unit,
    onSelectTransaction: (Transaction?) -> Unit,
    onEditTransaction: (Transaction) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onAddTransaction: () -> Unit,
    onToggleTransactionVisibility: (String) -> Unit = {},
    onSetAllTransactionsVisibility: (TransactionType?, Boolean) -> Unit = { _, _ -> },
    onUnifiedFilter: (UnifiedFilter) -> Unit = {},
    onToggleLoanVisibility: (String) -> Unit = {},
    onToggleMessVisibility: () -> Unit = {},
    onOpenFriends: () -> Unit = {},
    onOpenMess: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    var showSortMenu by remember { mutableStateOf(false) }
    var showAccountMenu by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    if (!state.isLoaded) {
        LoadingView()
        return
    }

    val catMap = remember(state.categories) { state.categories.associateBy { it.categoryId } }
    val accMap = remember(state.accounts) { state.accounts.associateBy { it.accountId } }
    val hasActiveFilter = state.unifiedFilter != UnifiedFilter.ALL ||
        state.query.type != null ||
        state.query.categoryId != null ||
        state.query.accountId != null ||
        state.query.startDate != null ||
        state.query.searchQuery.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header + Search
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppSearchField(
                    value = state.query.searchQuery,
                    onValueChange = onSearchChange,
                    placeholderText = strings.searchPlaceholderTx,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    IconButton(onClick = { showSortMenu = true }) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort transactions")
                    }
                    DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                        TransactionSort.entries.forEach { sort ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (state.query.sort == sort) "✓ ${sort.label}" else sort.label
                                    )
                                },
                                onClick = {
                                    onSortChange(sort)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
            }

            // Unified Filter Chips (Income / Expense / Transfer / Lent & Borrow / Collections)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ColorfulBorderOptionChip(
                    label = strings.filterAll,
                    selected = state.unifiedFilter == UnifiedFilter.ALL,
                    accent = AppColors.Indigo,
                    onClick = {
                        onUnifiedFilter(UnifiedFilter.ALL)
                        onTypeFilter(null)
                    }
                )
                TransactionType.entries.forEach { type ->
                    val uf = when (type) {
                        TransactionType.INCOME -> UnifiedFilter.INCOME
                        TransactionType.EXPENSE -> UnifiedFilter.EXPENSE
                        TransactionType.TRANSFER -> UnifiedFilter.TRANSFER
                    }
                    val label = when (type) {
                        TransactionType.INCOME -> strings.filterIncome
                        TransactionType.EXPENSE -> strings.filterExpense
                        TransactionType.TRANSFER -> strings.filterTransfer
                    }
                    val isSelected = state.unifiedFilter == uf
                    ColorfulBorderOptionChip(
                        label = label,
                        selected = isSelected,
                        accent = transactionTypeColor(type),
                        onClick = {
                            if (isSelected) {
                                onUnifiedFilter(UnifiedFilter.ALL)
                                onTypeFilter(null)
                            } else {
                                onUnifiedFilter(uf)
                                onTypeFilter(type)
                            }
                        }
                    )
                }
                ColorfulBorderOptionChip(
                    label = strings.filterLentBorrow,
                    selected = state.unifiedFilter == UnifiedFilter.LENT_BORROW,
                    accent = Color(0xFFD97706),
                    onClick = {
                        val next = if (state.unifiedFilter == UnifiedFilter.LENT_BORROW) UnifiedFilter.ALL else UnifiedFilter.LENT_BORROW
                        onUnifiedFilter(next)
                    }
                )
                ColorfulBorderOptionChip(
                    label = strings.filterCollections,
                    selected = state.unifiedFilter == UnifiedFilter.COLLECTIONS,
                    accent = AppColors.Rose,
                    onClick = {
                        val next = if (state.unifiedFilter == UnifiedFilter.COLLECTIONS) UnifiedFilter.ALL else UnifiedFilter.COLLECTIONS
                        onUnifiedFilter(next)
                    }
                )

                // Account Filter with Bank Logo
                val selectedAccFilter = state.query.accountId?.let { accMap[it] }
                ColorfulBorderOptionChip(
                    label = selectedAccFilter?.accountName ?: "Account",
                    selected = state.query.accountId != null,
                    accent = selectedAccFilter?.let { Color(it.accountColor) } ?: AppColors.Teal,
                    onClick = { showAccountMenu = true },
                    leadingContent = {
                        if (selectedAccFilter != null) {
                            BankLogoBadge(
                                bankCode = selectedAccFilter.bankCode,
                                accountName = selectedAccFilter.accountName,
                                accountType = selectedAccFilter.accountType,
                                fallbackColor = selectedAccFilter.accountColor,
                                cashIconKey = selectedAccFilter.accountIcon,
                                size = 18.dp
                            )
                        } else {
                            Icon(
                                Icons.Rounded.FilterList,
                                contentDescription = null,
                                tint = AppColors.Teal,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                )
                DropdownMenu(expanded = showAccountMenu, onDismissRequest = { showAccountMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("All Accounts") },
                        onClick = { onAccountFilter(null); showAccountMenu = false }
                    )
                    state.accounts.forEach { acc ->
                        DropdownMenuItem(
                            leadingIcon = {
                                BankLogoBadge(
                                    bankCode = acc.bankCode,
                                    accountName = acc.accountName,
                                    accountType = acc.accountType,
                                    fallbackColor = acc.accountColor,
                                    cashIconKey = acc.accountIcon,
                                    size = 22.dp
                                )
                            },
                            text = { Text(acc.accountName) },
                            onClick = { onAccountFilter(acc.accountId); showAccountMenu = false }
                        )
                    }
                }

                // Category Filter
                val selectedCatFilter = state.query.categoryId?.let { catMap[it] }
                ColorfulBorderOptionChip(
                    label = selectedCatFilter?.name ?: "Category",
                    selected = selectedCatFilter != null,
                    accent = selectedCatFilter?.let { Color(it.color) } ?: Color(0xFF7C3AED),
                    onClick = { showCategoryMenu = true }
                )
                DropdownMenu(expanded = showCategoryMenu, onDismissRequest = { showCategoryMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("All Categories") },
                        onClick = { onCategoryFilter(null); showCategoryMenu = false }
                    )
                    state.categories.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text("${cat.name} (${cat.type.label})") },
                            onClick = { onCategoryFilter(cat.categoryId); showCategoryMenu = false }
                        )
                    }
                }

                ColorfulBorderOptionChip(
                    label = if (state.query.startDate != null && state.query.endDate != null) {
                        "${DateTimeUtils.formatShortDayMonth(state.query.startDate.toString())} - ${DateTimeUtils.formatShortDayMonth(state.query.endDate.toString())}"
                    } else "Date Range",
                    selected = state.query.startDate != null,
                    accent = Color(0xFF0284C7),
                    onClick = { showDatePicker = true }
                )

                if (hasActiveFilter) {
                    TextButton(onClick = onClearFilters) {
                        Text("Reset")
                    }
                }
            }

            if (state.transactions.isNotEmpty()) {
                val allHidden = state.transactions.all { it.isAmountHidden }
                val expList = state.transactions.filter { it.transactionType == TransactionType.EXPENSE }
                val incList = state.transactions.filter { it.transactionType == TransactionType.INCOME }
                val allExpHidden = expList.isNotEmpty() && expList.all { it.isAmountHidden }
                val allIncHidden = incList.isNotEmpty() && incList.all { it.isAmountHidden }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ColorfulBorderOptionChip(
                        label = if (allHidden) "Show All" else "Hide All",
                        selected = allHidden,
                        accent = AppColors.Indigo,
                        onClick = { onSetAllTransactionsVisibility(null, !allHidden) },
                        leadingContent = {
                            Icon(
                                if (allHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null,
                                tint = if (allHidden) Color.White else AppColors.Indigo,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    )
                    if (expList.isNotEmpty()) {
                        ColorfulBorderOptionChip(
                            label = if (allExpHidden) "Show Expenses" else "Hide Expenses",
                            selected = allExpHidden,
                            accent = AppColors.Expense,
                            onClick = { onSetAllTransactionsVisibility(TransactionType.EXPENSE, !allExpHidden) },
                            leadingContent = {
                                Icon(
                                    if (allExpHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = null,
                                    tint = if (allExpHidden) Color.White else AppColors.Expense,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        )
                    }
                    if (incList.isNotEmpty()) {
                        ColorfulBorderOptionChip(
                            label = if (allIncHidden) "Show Incomes" else "Hide Incomes",
                            selected = allIncHidden,
                            accent = AppColors.Income,
                            onClick = { onSetAllTransactionsVisibility(TransactionType.INCOME, !allIncHidden) },
                            leadingContent = {
                                Icon(
                                    if (allIncHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = null,
                                    tint = if (allIncHidden) Color.White else AppColors.Income,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        )
                    }
                }
            }
        }

        if (state.unifiedEntries.isEmpty()) {
            EmptyStateView(
                title = if (hasActiveFilter) "No Matching Entries" else "No Transactions Recorded",
                subtitle = if (hasActiveFilter) {
                    "Try adjusting your search or filter criteria."
                } else {
                    "All income, expenses, transfers, Lent & Borrow entries, and paid Group Collections appear together here."
                },
                actionLabel = if (hasActiveFilter) "Clear Filters" else "Add Transaction",
                onAction = if (hasActiveFilter) onClearFilters else onAddTransaction
            )
        } else {
            val grouped = remember(state.unifiedEntries, state.query.sort) {
                if (state.query.sort == TransactionSort.NEWEST || state.query.sort == TransactionSort.OLDEST) {
                    state.unifiedEntries.groupBy { it.date }
                } else {
                    mapOf("Results (${state.unifiedEntries.size})" to state.unifiedEntries)
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                grouped.forEach { (groupKey, itemsInGroup) ->
                    item(key = "hdr_$groupKey") {
                        val headerText = if (groupKey.startsWith("Results")) {
                            groupKey
                        } else {
                            DateTimeUtils.friendlyDateHeader(groupKey, state.settings.dateFormat)
                        }
                        Text(
                            text = headerText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    }
                    items(itemsInGroup, key = { it.entryKey }) { entry ->
                        when (entry) {
                            is UnifiedLedgerEntry.RegularTx -> {
                                val tx = entry.tx
                                val cat = tx.categoryId?.let { catMap[it] }
                                val acc = accMap[tx.accountId]
                                val destAcc = tx.destinationAccountId?.let { accMap[it] }
                                TransactionRowCard(
                                    transaction = tx,
                                    categoryName = cat?.name ?: if (tx.transactionType == TransactionType.TRANSFER) "Transfer" else "Uncategorized",
                                    categoryIconKey = cat?.icon ?: if (tx.transactionType == TransactionType.TRANSFER) "transfer" else "category",
                                    categoryColor = cat?.let { Color(it.color) } ?: transactionTypeColor(tx.transactionType),
                                    accountLabel = if (tx.transactionType == TransactionType.TRANSFER && destAcc != null) {
                                        "${acc?.accountName ?: "Account"} → ${destAcc.accountName}"
                                    } else {
                                        acc?.accountName ?: "Account"
                                    },
                                    currency = state.settings.currency,
                                    dateFormat = state.settings.dateFormat,
                                    account = acc,
                                    destinationAccount = destAcc,
                                    maskBalance = tx.isAmountHidden,
                                    onToggleMask = { onToggleTransactionVisibility(tx.transactionId) },
                                    onClick = { onSelectTransaction(tx) }
                                )
                            }

                            is UnifiedLedgerEntry.LoanPrincipalEntry -> {
                                val loan = entry.loan
                                val acc = accMap[loan.accountId]
                                val accent = if (loan.loanType == FriendLoanType.LENT) AppColors.Expense else AppColors.Income
                                val sign = if (loan.loanType == FriendLoanType.LENT) "-" else "+"
                                UnifiedExternalEntryCard(
                                    title = loan.friendName,
                                    badgeLabel = loan.loanType.shortLabel,
                                    badgeColor = accent,
                                    icon = Icons.Rounded.Payments,
                                    subtitle = "${acc?.accountName ?: "Account"} · ${DateTimeUtils.formatDateTime(loan.createdAt, state.settings.dateFormat)}",
                                    trailingLabel = "Lent & Borrow",
                                    amountText = "$sign${MoneyFormatter.format(loan.amountMinorUnits, state.settings.currency)}",
                                    amountColor = accent,
                                    currency = state.settings.currency,
                                    account = acc,
                                    isHidden = loan.isAmountHidden,
                                    onToggleMask = { onToggleLoanVisibility(loan.loanId) },
                                    onClick = onOpenFriends
                                )
                            }

                            is UnifiedLedgerEntry.LoanPaymentEntry -> {
                                val loan = entry.loan
                                val pay = entry.payment
                                val acc = accMap[pay.accountId]
                                val isReceivedBack = loan.loanType == FriendLoanType.LENT
                                val accent = if (isReceivedBack) AppColors.Income else AppColors.Expense
                                val sign = if (isReceivedBack) "+" else "-"
                                UnifiedExternalEntryCard(
                                    title = loan.friendName,
                                    badgeLabel = if (isReceivedBack) "Received" else "Repaid",
                                    badgeColor = AppColors.Teal,
                                    icon = Icons.Rounded.Payments,
                                    subtitle = "${acc?.accountName ?: "Account"} · ${DateTimeUtils.formatDateTime(pay.createdAt, state.settings.dateFormat)}",
                                    trailingLabel = "Repayment",
                                    amountText = "$sign${MoneyFormatter.format(pay.amountMinorUnits, state.settings.currency)}",
                                    amountColor = accent,
                                    currency = state.settings.currency,
                                    account = acc,
                                    isHidden = loan.isAmountHidden,
                                    onToggleMask = { onToggleLoanVisibility(loan.loanId) },
                                    onClick = onOpenFriends
                                )
                            }

                            is UnifiedLedgerEntry.GroupCollectionEntry -> {
                                val acc = entry.payment.paidAccountId?.let { accMap[it] }
                                val typeLabel = entry.config.groupType.ifBlank { "Group" }
                                val monthLabel = MessMessageFormatter.formatMonthLabel(entry.payment.monthKey)
                                val timeText = entry.payment.paidAt?.let { DateTimeUtils.formatDateTime(it, state.settings.dateFormat) } ?: monthLabel
                                UnifiedExternalEntryCard(
                                    title = "${entry.member.name} · ${entry.config.messName}",
                                    badgeLabel = typeLabel,
                                    badgeColor = AppColors.Rose,
                                    icon = Icons.Rounded.Groups,
                                    subtitle = "${acc?.accountName ?: monthLabel} · $timeText",
                                    trailingLabel = "Paid",
                                    amountText = "+${MoneyFormatter.format(entry.amountMinorUnits, state.settings.currency)}",
                                    amountColor = AppColors.Income,
                                    currency = state.settings.currency,
                                    account = acc,
                                    isHidden = entry.isAmountHidden,
                                    onToggleMask = onToggleMessVisibility,
                                    onClick = onOpenMess
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Transaction Details Bottom Sheet
    val selected = state.selectedTransaction
    if (selected != null) {
        val cat = selected.categoryId?.let { catMap[it] }
        val acc = accMap[selected.accountId]
        val dest = selected.destinationAccountId?.let { accMap[it] }
        ModalBottomSheet(onDismissRequest = { onSelectTransaction(null) }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        label = selected.transactionType.label,
                        color = transactionTypeColor(selected.transactionType)
                    )
                    if (selected.isRefundOrReversal) {
                        StatusPill(label = "Refund / Reversal", color = AppColors.Warning)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = MoneyFormatter.format(
                            selected.amountMinorUnits,
                            state.settings.currency,
                            maskBalance = selected.isAmountHidden
                        ),
                        style = MaterialTheme.typography.displaySmall.tabular(),
                        color = transactionTypeColor(selected.transactionType)
                    )
                    IconButton(onClick = { onToggleTransactionVisibility(selected.transactionId) }) {
                        Icon(
                            imageVector = if (selected.isAmountHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (selected.isAmountHidden) "Show amount" else "Hide amount",
                            tint = AppColors.Teal
                        )
                    }
                }
                Text(
                    text = selected.description.ifBlank { cat?.name ?: selected.transactionType.label },
                    style = MaterialTheme.typography.titleLarge
                )
                DetailRow("Date", DateTimeUtils.formatDate(selected.transactionDate, state.settings.dateFormat))
                DetailRow("Recorded", DateTimeUtils.formatDateTime(selected.createdAt, state.settings.dateFormat))
                if (cat != null) DetailRow("Category", cat.name)
                DetailAccountRow(
                    label = if (selected.transactionType == TransactionType.TRANSFER) "From Account" else "Account",
                    account = acc
                )
                if (dest != null) DetailAccountRow(label = "To Account", account = dest)
                DetailRow("Payment Method", selected.paymentMethod.label)
                if (selected.tags.isNotEmpty()) DetailRow("Tags", selected.tags.joinToString(", "))
                if (!selected.notes.isNullOrBlank()) DetailRow("Notes", selected.notes)

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onSelectTransaction(null)
                            onEditTransaction(selected)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Edit")
                    }
                    Button(
                        onClick = { pendingDeleteId = selected.transactionId },
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Expense),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Delete")
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (pendingDeleteId != null) {
        ConfirmDialog(
            title = "Delete Transaction?",
            message = "Account balances and reports will be recalculated immediately. This cannot be undone unless you restore a backup.",
            confirmText = "Delete",
            isDestructive = true,
            onConfirm = {
                val id = pendingDeleteId ?: return@ConfirmDialog
                pendingDeleteId = null
                onDeleteTransaction(id)
            },
            onDismiss = { pendingDeleteId = null }
        )
    }

    if (showDatePicker) {
        ColorfulDateRangePickerDialog(
            title = "Filter by Date Range",
            initialStart = state.query.startDate,
            initialEnd = state.query.endDate,
            dateFormat = state.settings.dateFormat,
            onDismiss = { showDatePicker = false },
            onRangeSelected = { s, e ->
                onDateRangeFilter(s, e)
                showDatePicker = false
            }
        )
    }
}

@Composable
private fun DetailAccountRow(
    label: String,
    account: com.moneymanager.app.core.model.Account?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (account != null) {
                BankLogoBadge(
                    bankCode = account.bankCode,
                    accountName = account.accountName,
                    accountType = account.accountType,
                    fallbackColor = account.accountColor,
                    cashIconKey = account.accountIcon,
                    size = 20.dp
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(account?.accountName ?: "Unknown", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
fun UnifiedExternalEntryCard(
    title: String,
    badgeLabel: String,
    badgeColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    subtitle: String,
    trailingLabel: String,
    amountText: String,
    amountColor: Color,
    currency: CurrencyCode,
    account: Account?,
    isHidden: Boolean,
    onToggleMask: () -> Unit,
    onClick: () -> Unit
) {
    PremiumCard(onClick = onClick, contentPadding = PaddingValues(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(
                icon = icon,
                tint = badgeColor,
                size = 42.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    StatusPill(label = badgeLabel, color = badgeColor)
                }
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (account != null) {
                        BankLogoBadge(
                            bankCode = account.bankCode,
                            accountName = account.accountName,
                            accountType = account.accountType,
                            fallbackColor = account.accountColor,
                            cashIconKey = account.accountIcon,
                            size = 15.dp
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (isHidden) "${currency.symbol}••••" else amountText,
                        style = MaterialTheme.typography.titleSmall.tabular(),
                        color = amountColor
                    )
                    Text(
                        text = trailingLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onToggleMask,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = if (isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (isHidden) "Show amount" else "Hide amount",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
