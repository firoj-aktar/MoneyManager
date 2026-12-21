package com.moneymanager.app.feature.transactions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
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
import com.moneymanager.app.core.model.CashDenominationCount
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DateFormatPreference
import com.moneymanager.app.core.model.FriendLoanType
import com.moneymanager.app.core.model.Transaction
import com.moneymanager.app.core.model.TransactionSort
import com.moneymanager.app.core.model.TransactionType
import com.moneymanager.app.feature.dashboard.TransactionRowCard
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    onEditLoan: (String) -> Unit = {},
    onOpenMess: () -> Unit = {},
    onOpenReports: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    var showSortMenu by remember { mutableStateOf(false) }
    var showAccountMenu by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    // Single top eye toggle — defaults to Show mode (false); controls ALL amounts below!
    var hideAllAmounts by remember { mutableStateOf(false) }
    var showFiltersPanel by remember { mutableStateOf(false) }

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
        // PhonePe History Header: Soft Lavender Pill Search Bar + Filter Sliders + Eye + Sort (Screenshot 2!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        AppSearchField(
                            value = state.query.searchQuery,
                            onValueChange = onSearchChange,
                            placeholderText = "Search"
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(22.dp)
                            .background(MaterialTheme.colorScheme.outline)
                    )
                    IconButton(
                        onClick = { showFiltersPanel = !showFiltersPanel },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Toggle filters",
                            tint = if (showFiltersPanel || hasActiveFilter) AppColors.Teal else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(
                    onClick = { hideAllAmounts = !hideAllAmounts },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (hideAllAmounts) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (hideAllAmounts) "Show all amounts" else "Hide all amounts",
                        tint = if (hideAllAmounts) AppColors.Expense else AppColors.Teal
                    )
                }
                Box {
                    IconButton(onClick = { showSortMenu = true }, modifier = Modifier.size(36.dp)) {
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

            // Spend Insights card (PhonePe Screenshot 2 style!)
            if (!showFiltersPanel && !hasActiveFilter) {
                Surface(
                    onClick = onOpenReports,
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Spend Insights",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.onSurface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                            Text(
                                text = "View charts, trends & category breakdown",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(Color(0xFFFFD6A5), Color(0xFFE9D5FF), Color(0xFF9333EA).copy(alpha = 0.25f))
                                    )
                                )
                        )
                    }
                }
            }

            // Expandable 2-Tier Wrapped Filter Panel (zero horizontal scroll!)
            if (showFiltersPanel || hasActiveFilter) {
            // Filter Tier 1: Primary Type Selector (wrapped FlowRow — zero horizontal scroll)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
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
                                if (type == TransactionType.TRANSFER) {
                                    onCategoryFilter(null)
                                }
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
                        if (next != UnifiedFilter.ALL) onCategoryFilter(null)
                    }
                )
                ColorfulBorderOptionChip(
                    label = strings.filterCollections,
                    selected = state.unifiedFilter == UnifiedFilter.COLLECTIONS,
                    accent = AppColors.Rose,
                    onClick = {
                        val next = if (state.unifiedFilter == UnifiedFilter.COLLECTIONS) UnifiedFilter.ALL else UnifiedFilter.COLLECTIONS
                        onUnifiedFilter(next)
                        if (next != UnifiedFilter.ALL) onCategoryFilter(null)
                    }
                )
            }

            // Filter Tier 2: Contextual Sub-Filters based on Tier 1 (wrapped FlowRow — zero horizontal scroll)
            val showCategoryFilter = state.unifiedFilter == UnifiedFilter.ALL ||
                state.unifiedFilter == UnifiedFilter.INCOME ||
                state.unifiedFilter == UnifiedFilter.EXPENSE
            val availableCategories = when (state.unifiedFilter) {
                UnifiedFilter.INCOME -> state.categories.filter { it.type == TransactionType.INCOME }
                UnifiedFilter.EXPENSE -> state.categories.filter { it.type == TransactionType.EXPENSE }
                else -> state.categories
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                val selectedAccFilter = state.query.accountId?.let { accMap[it] }
                Box {
                    ColorfulBorderOptionChip(
                        label = selectedAccFilter?.accountName ?: "Bank / Cash",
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
                }

                if (showCategoryFilter) {
                    val selectedCatFilter = state.query.categoryId?.let { catMap[it] }
                    Box {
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
                            availableCategories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text("${cat.name} (${cat.type.label})") },
                                    onClick = { onCategoryFilter(cat.categoryId); showCategoryMenu = false }
                                )
                            }
                        }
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
                contentPadding = PaddingValues(top = 0.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                grouped.forEach { (groupKey, itemsInGroup) ->
                    item(key = "hdr_$groupKey") {
                        val headerText = if (groupKey.startsWith("Results")) {
                            groupKey
                        } else {
                            DateTimeUtils.friendlyDateHeader(groupKey, state.settings.dateFormat)
                        }
                        val groupTotal = itemsInGroup.fold(0L) { acc, e ->
                            acc + e.amountMinorUnits
                        }
                        // PhonePe Screenshot 2 full-width soft gray-lavender date/month bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = headerText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (hideAllAmounts) "${state.settings.currency.symbol}••••"
                                    else MoneyFormatter.format(groupTotal, state.settings.currency),
                                    style = MaterialTheme.typography.titleSmall.tabular(),
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.width(2.dp))
                                Icon(
                                    Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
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
                                    maskBalance = hideAllAmounts,
                                    onToggleMask = { hideAllAmounts = !hideAllAmounts },
                                    onClick = { onSelectTransaction(tx) }
                                )
                            }

                            is UnifiedLedgerEntry.LoanPrincipalEntry -> {
                                val loan = entry.loan
                                val acc = accMap[loan.accountId]
                                val accent = when {
                                    loan.isPaidDirectlyForBorrower -> AppColors.Teal
                                    loan.loanType == FriendLoanType.LENT -> AppColors.Expense
                                    else -> AppColors.Income
                                }
                                val sign = when {
                                    loan.isPaidDirectlyForBorrower -> ""
                                    loan.loanType == FriendLoanType.LENT -> "-"
                                    else -> "+"
                                }
                                UnifiedExternalEntryCard(
                                    title = loan.friendName,
                                    badgeLabel = when {
                                        loan.isPaidDirectlyForBorrower && loan.loanType == FriendLoanType.BORROWED -> "Not Added"
                                        loan.isPaidDirectlyForBorrower && loan.loanType == FriendLoanType.LENT -> "Not Deducted"
                                        else -> loan.loanType.shortLabel
                                    },
                                    badgeColor = accent,
                                    icon = Icons.Rounded.Payments,
                                    subtitle = when {
                                        loan.isPaidDirectlyForBorrower -> "No bank/cash affected · ${DateTimeUtils.formatDateTime(loan.createdAt, state.settings.dateFormat)}"
                                        acc != null -> "${acc.accountName} · ${DateTimeUtils.formatDateTime(loan.createdAt, state.settings.dateFormat)}"
                                        else -> "Direct · ${DateTimeUtils.formatDateTime(loan.createdAt, state.settings.dateFormat)}"
                                    },
                                    trailingLabel = "Lend & Borrow",
                                    amountText = "$sign${MoneyFormatter.format(loan.amountMinorUnits, state.settings.currency)}",
                                    amountColor = accent,
                                    currency = state.settings.currency,
                                    account = acc,
                                    isHidden = hideAllAmounts,
                                    onToggleMask = { hideAllAmounts = !hideAllAmounts },
                                    onClick = { onEditLoan(loan.loanId) }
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
                                    isHidden = hideAllAmounts,
                                    onToggleMask = { hideAllAmounts = !hideAllAmounts },
                                    onClick = { onEditLoan(loan.loanId) }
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
                                    isHidden = hideAllAmounts,
                                    onToggleMask = { hideAllAmounts = !hideAllAmounts },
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
                selected.cashDenominationBreakdown?.let { cashBreakdown ->
                    if (cashBreakdown.tendered.isNotEmpty()) {
                        DetailRow(
                            when (selected.transactionType) {
                                TransactionType.EXPENSE -> "Cash paid"
                                TransactionType.INCOME -> "Cash received"
                                TransactionType.TRANSFER -> "Cash transferred"
                            },
                            formatCashDenominations(cashBreakdown.tendered)
                        )
                    }
                    if (cashBreakdown.changeReturned.isNotEmpty()) {
                        DetailRow(
                            "Change returned",
                            formatCashDenominations(cashBreakdown.changeReturned)
                        )
                    }
                }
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

private fun formatCashDenominations(counts: List<CashDenominationCount>): String =
    counts
        .filter { it.count > 0 && it.denominationRupees > 0 }
        .joinToString(", ") { "${it.count} x ₹${it.denominationRupees} ${it.kind.name.lowercase()}" }
        .ifBlank { "None" }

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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (isHidden) "${currency.symbol}••••" else amountText,
                        style = MaterialTheme.typography.titleSmall.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = amountColor
                    )
                    IconButton(
                        onClick = onToggleMask,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = if (isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (isHidden) "Show amount" else "Hide amount",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = trailingLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (account != null) {
                        BankLogoBadge(
                            bankCode = account.bankCode,
                            accountName = account.accountName,
                            accountType = account.accountType,
                            fallbackColor = account.accountColor,
                            cashIconKey = account.accountIcon,
                            size = 16.dp
                        )
                    }
                }
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(start = 74.dp),
            color = MaterialTheme.colorScheme.outline
        )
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
