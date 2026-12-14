package com.moneymanager.app.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.designsystem.AddEditBankOrCashDialog
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.AppIcons
import com.moneymanager.app.core.designsystem.BankAccountFormInput
import com.moneymanager.app.core.designsystem.BankLogoBadge
import com.moneymanager.app.core.designsystem.DonutChart
import com.moneymanager.app.core.designsystem.DonutSlice
import com.moneymanager.app.core.designsystem.EmptyStateView
import com.moneymanager.app.core.designsystem.IconBadge
import com.moneymanager.app.core.designsystem.IncomeExpenseVicoChart
import com.moneymanager.app.core.designsystem.LoadingView
import com.moneymanager.app.core.designsystem.MonthlyExpenseTrendVicoChart
import com.moneymanager.app.core.designsystem.PremiumCard
import com.moneymanager.app.core.designsystem.QuickAddAmountDialog
import com.moneymanager.app.core.designsystem.QuickTransferDialog
import com.moneymanager.app.core.designsystem.SectionHeader
import com.moneymanager.app.core.designsystem.StatusPill
import com.moneymanager.app.core.designsystem.tabular
import com.moneymanager.app.core.designsystem.transactionTypeColor
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DateFormatPreference
import com.moneymanager.app.core.model.ThemeMode
import com.moneymanager.app.core.model.TimeFilter
import com.moneymanager.app.core.model.Transaction
import com.moneymanager.app.core.model.TransactionType
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    state: DashboardUiState,
    onSelectFilter: (TimeFilter) -> Unit,
    onCustomDateRange: (java.time.LocalDate, java.time.LocalDate) -> Unit,
    onTogglePrivacy: () -> Unit,
    onToggleAccountVisibility: (String) -> Unit = {},
    onSaveBankOrCash: (BankAccountFormInput) -> Unit = {},
    onManualAddAmount: (accountId: String, amountInput: String, note: String) -> Unit = { _, _, _ -> },
    onQuickTransfer: (sourceId: String, destId: String, amountInput: String, note: String) -> Unit = { _, _, _, _ -> },
    onAddIncome: () -> Unit,
    onAddExpense: () -> Unit,
    onTransfer: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenTransactions: () -> Unit,
    onEditTransaction: (Transaction) -> Unit,
    onConfirmRecurring: (String) -> Unit,
    onSkipRecurring: (String) -> Unit,
    onOpenRecurring: () -> Unit,
    onLockVault: () -> Unit = {},
    onCycleTheme: () -> Unit = {},
    onConsumeFeedback: () -> Unit = {}
) {
    var showDateRangeDialog by remember { mutableStateOf(false) }
    var showAddBankDialog by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<Account?>(null) }
    var quickAddAccount by remember { mutableStateOf<Account?>(null) }
    var transferSourceAccountId by remember { mutableStateOf<String?>(null) }
    var showQuickTransferDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.feedbackMessage) {
        state.feedbackMessage?.let {
            snackbarHostState.showSnackbar(it)
            onConsumeFeedback()
        }
    }

    if (!state.isLoaded) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            LoadingView()
        }
        return
    }

    val currency = state.settings.currency
    val dateFormat = state.settings.dateFormat
    val catMap = remember(state.categories) { state.categories.associateBy { it.categoryId } }
    val accMap = remember(state.accounts) { state.accounts.associateBy { it.accountId } }
    val activeAccounts = remember(state.accounts) { state.accounts.filter { it.isActive } }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header + Offline badge + Theme + Lock
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (state.activeUserName.isNotBlank()) "Hi, ${state.activeUserName}" else "Money Manager",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = DateTimeUtils.formatDate(DateTimeUtils.todayIso(), dateFormat),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = AppColors.Teal.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = AppColors.Teal,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Offline Vault",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppColors.Teal
                                )
                            }
                        }
                        IconButton(onClick = onCycleTheme) {
                            Icon(
                                imageVector = when (state.settings.themeMode) {
                                    ThemeMode.LIGHT -> Icons.Rounded.LightMode
                                    ThemeMode.DARK -> Icons.Rounded.DarkMode
                                    ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                                },
                                contentDescription = "Switch theme mode",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        IconButton(onClick = onLockVault) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Lock vault",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            }

            // Hero Total Balance Card (with its OWN independent eye toggle)
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(AppColors.DeepNavy, Color(0xFF1D4068), Color(0xFF136F78))
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Total Balance (Banks + Cash)",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color(0xFFCBD8E8)
                            )
                            IconButton(onClick = onTogglePrivacy, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    imageVector = if (state.balanceMasked) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (state.balanceMasked) "Show total balance" else "Hide total balance",
                                    tint = Color.White
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = MoneyFormatter.format(
                                amountMinorUnits = state.totalActiveBalanceMinorUnits,
                                currency = currency,
                                maskBalance = state.balanceMasked
                            ),
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                    Text("Banks / Online", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD8E8))
                                    Text(
                                        MoneyFormatter.format(state.totalBanksBalanceMinorUnits, currency, maskBalance = state.balanceMasked),
                                        style = MaterialTheme.typography.labelLarge.tabular(),
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                            Surface(
                                color = Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                    Text("Cash in Hand", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD8E8))
                                    Text(
                                        MoneyFormatter.format(state.totalCashBalanceMinorUnits, currency, maskBalance = state.balanceMasked),
                                        style = MaterialTheme.typography.labelLarge.tabular(),
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Quick Actions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    QuickActionButton("Income", Icons.Rounded.Add, AppColors.Income, onAddIncome)
                    QuickActionButton("Expense", Icons.Rounded.Remove, AppColors.Expense, onAddExpense)
                    QuickActionButton("Transfer", Icons.Rounded.SwapHoriz, AppColors.DeepNavy) {
                        if (activeAccounts.size >= 2) {
                            transferSourceAccountId = activeAccounts.first().accountId
                            showQuickTransferDialog = true
                        } else {
                            onTransfer()
                        }
                    }
                    QuickActionButton("+ Bank", Icons.Rounded.AccountBalance, AppColors.Teal) {
                        editingAccount = null
                        showAddBankDialog = true
                    }
                    QuickActionButton("Reports", Icons.Rounded.Analytics, AppColors.Savings, onOpenReports)
                }
            }

            // My Banks & Cash Section (Multiple Indian banks + Cash with separate eye toggle, add, transfer, auto-monthly)
            item {
                SectionHeader(
                    title = "My Banks & Cash (${activeAccounts.size})",
                    actionLabel = "+ Add Bank / Cash",
                    onAction = {
                        editingAccount = null
                        showAddBankDialog = true
                    }
                )
            }

            if (activeAccounts.isEmpty()) {
                item {
                    PremiumCard {
                        EmptyStateView(
                            title = "Add Your Banks & Cash",
                            subtitle = "Choose from 40+ Indian banks (SBI, HDFC, ICICI, Axis, PNB, Kotak, PhonePe...) or type a custom bank name, plus Cash — with optional monthly auto-add.",
                            actionLabel = "Add Bank / Cash",
                            onAction = {
                                editingAccount = null
                                showAddBankDialog = true
                            }
                        )
                    }
                }
            } else {
                items(activeAccounts, key = { "bank_${it.accountId}" }) { acc ->
                    val isAccountHidden = acc.accountId in state.hiddenAccountIds
                    DashboardBankCard(
                        account = acc,
                        currency = currency,
                        dateFormat = dateFormat,
                        isHidden = isAccountHidden,
                        canTransfer = activeAccounts.size >= 2,
                        onToggleVisibility = { onToggleAccountVisibility(acc.accountId) },
                        onAddAmount = { quickAddAccount = acc },
                        onTransfer = {
                            transferSourceAccountId = acc.accountId
                            showQuickTransferDialog = true
                        },
                        onEdit = {
                            editingAccount = acc
                            showAddBankDialog = true
                        }
                    )
                }
                item {
                    TextButton(
                        onClick = onOpenAccounts,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Manage All Accounts & Archived History →", color = AppColors.Teal)
                    }
                }
            }

            // Pending recurring review banner
            if (state.pendingRecurring.isNotEmpty()) {
                item {
                    val first = state.pendingRecurring.first()
                    PremiumCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.EventRepeat,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${state.pendingRecurring.size} recurring transaction(s) due for review",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Text(
                                text = "${first.title} · ${MoneyFormatter.format(first.amountMinorUnits, currency)} · Due ${DateTimeUtils.formatDate(first.dueDate, dateFormat)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onConfirmRecurring(first.occurrenceKey) },
                                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) { Text("Record Now") }
                                OutlinedButton(
                                    onClick = { onSkipRecurring(first.occurrenceKey) },
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) { Text("Skip") }
                                if (state.pendingRecurring.size > 1) {
                                    TextButton(onClick = onOpenRecurring) { Text("View all") }
                                }
                            }
                        }
                    }
                }
            }

            // Time Filter Chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val labels = listOf(
                        TimeFilter.TODAY to "Today",
                        TimeFilter.THIS_WEEK to "This Week",
                        TimeFilter.THIS_MONTH to "This Month",
                        TimeFilter.THIS_YEAR to "This Year",
                        TimeFilter.CUSTOM to "Custom"
                    )
                    for ((filter, label) in labels) {
                        FilterChip(
                            selected = state.activeFilter == filter,
                            onClick = {
                                if (filter == TimeFilter.CUSTOM) {
                                    showDateRangeDialog = true
                                } else {
                                    onSelectFilter(filter)
                                }
                            },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }

            // Income / Expense Summary Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricSummaryCard(
                        title = "Income",
                        amountText = MoneyFormatter.format(state.summary.incomeMinorUnits, currency, maskBalance = state.balanceMasked),
                        changePercent = state.summary.incomeChangePercent,
                        accent = AppColors.Income,
                        icon = Icons.Rounded.ArrowDownward,
                        modifier = Modifier.weight(1f)
                    )
                    MetricSummaryCard(
                        title = "Expenses",
                        amountText = MoneyFormatter.format(state.summary.expenseMinorUnits, currency, maskBalance = state.balanceMasked),
                        changePercent = state.summary.expenseChangePercent,
                        accent = AppColors.Expense,
                        icon = Icons.Rounded.ArrowUpward,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Savings Summary Card
            item {
                PremiumCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(icon = Icons.Rounded.Savings, tint = AppColors.Savings)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Net Savings",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = MoneyFormatter.format(
                                        state.summary.savingsMinorUnits,
                                        currency,
                                        showSign = true,
                                        maskBalance = state.balanceMasked
                                    ),
                                    style = MaterialTheme.typography.titleLarge.tabular(),
                                    color = if (state.summary.savingsMinorUnits >= 0L) AppColors.Savings else AppColors.Expense
                                )
                            }
                        }
                        Surface(
                            color = AppColors.Savings.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (state.balanceMasked) "••%" else "${state.summary.savingsRatePercent.toPlainString()}%",
                                    style = MaterialTheme.typography.titleSmall.tabular(),
                                    color = AppColors.Savings
                                )
                                Text(
                                    text = "Savings Rate",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Income vs Expenses Chart (Vico)
            item {
                PremiumCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Income vs Expenses (Last 6 Months)", style = MaterialTheme.typography.titleMedium)
                        IncomeExpenseVicoChart(rows = state.monthlyTrend, currencySymbol = currency.symbol)
                    }
                }
            }

            // Monthly Expense Trend (Vico)
            item {
                PremiumCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Monthly Expense Trend", style = MaterialTheme.typography.titleMedium)
                        MonthlyExpenseTrendVicoChart(rows = state.monthlyTrend, currencySymbol = currency.symbol)
                    }
                }
            }

            // Category-wise Expense Donut
            item {
                PremiumCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Category-wise Expense Distribution", style = MaterialTheme.typography.titleMedium)
                        if (state.categoryBreakdown.isEmpty()) {
                            Text(
                                text = "No expenses recorded in this period.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            val slices = state.categoryBreakdown.take(6).map {
                                DonutSlice(
                                    label = it.categoryName,
                                    value = it.totalMinorUnits,
                                    color = Color(it.color),
                                    percentageLabel = "${it.percentage.toPlainString()}%"
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                DonutChart(
                                    slices = slices,
                                    centerTitle = "Spent",
                                    centerValue = if (state.balanceMasked) "••••" else MoneyFormatter.formatCompact(
                                        state.summary.expenseMinorUnits,
                                        currency
                                    ),
                                    diameter = 142.dp,
                                    strokeWidth = 20.dp
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    state.categoryBreakdown.take(5).forEach { item ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(item.color))
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = item.categoryName,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = "${item.percentage.toPlainString()}%",
                                                style = MaterialTheme.typography.labelSmall.tabular(),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Recent Transactions Header
            item {
                SectionHeader(
                    title = "Recent Transactions",
                    actionLabel = if (state.recentTransactions.isNotEmpty()) "See All" else null,
                    onAction = onOpenTransactions
                )
            }

            if (state.recentTransactions.isEmpty()) {
                item {
                    PremiumCard {
                        EmptyStateView(
                            title = if (state.accountCount == 0) "Start with a Bank or Cash" else "No Transactions Yet",
                            subtitle = if (state.accountCount == 0) {
                                "Add your first Indian bank account or Cash wallet above."
                            } else {
                                "Use + Add on any bank/cash card or the + button below."
                            },
                            actionLabel = if (state.accountCount == 0) "Add Bank / Cash" else "Add Expense",
                            onAction = if (state.accountCount == 0) {
                                { editingAccount = null; showAddBankDialog = true }
                            } else onAddExpense
                        )
                    }
                }
            } else {
                items(state.recentTransactions, key = { it.transactionId }) { tx ->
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
                        currency = currency,
                        dateFormat = dateFormat,
                        maskBalance = state.balanceMasked,
                        onClick = { onEditTransaction(tx) }
                    )
                }
            }
        }
    }

    if (showAddBankDialog) {
        AddEditBankOrCashDialog(
            existing = editingAccount,
            currency = currency,
            onDismiss = { showAddBankDialog = false },
            onSave = { form ->
                onSaveBankOrCash(form)
                showAddBankDialog = false
            }
        )
    }

    quickAddAccount?.let { targetAcc ->
        QuickAddAmountDialog(
            account = targetAcc,
            currency = currency,
            onDismiss = { quickAddAccount = null },
            onConfirm = { amount, note ->
                onManualAddAmount(targetAcc.accountId, amount, note)
                quickAddAccount = null
            }
        )
    }

    if (showQuickTransferDialog) {
        QuickTransferDialog(
            accounts = state.accounts,
            initialSourceId = transferSourceAccountId,
            currency = currency,
            onDismiss = { showQuickTransferDialog = false },
            onTransfer = { src, dst, amt, note ->
                onQuickTransfer(src, dst, amt, note)
                showQuickTransferDialog = false
            }
        )
    }

    if (showDateRangeDialog) {
        val rangePickerState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDateRangeDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val startMs = rangePickerState.selectedStartDateMillis
                        val endMs = rangePickerState.selectedEndDateMillis
                        if (startMs != null && endMs != null) {
                            val s = Instant.ofEpochMilli(startMs).atZone(ZoneOffset.UTC).toLocalDate()
                            val e = Instant.ofEpochMilli(endMs).atZone(ZoneOffset.UTC).toLocalDate()
                            onCustomDateRange(s, e)
                        }
                        showDateRangeDialog = false
                    }
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangeDialog = false }) { Text("Cancel") }
            }
        ) {
            DateRangePicker(state = rangePickerState, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun DashboardBankCard(
    account: Account,
    currency: CurrencyCode,
    dateFormat: DateFormatPreference,
    isHidden: Boolean,
    canTransfer: Boolean,
    onToggleVisibility: () -> Unit,
    onAddAmount: () -> Unit,
    onTransfer: () -> Unit,
    onEdit: () -> Unit
) {
    PremiumCard(contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BankLogoBadge(
                    bankCode = account.bankCode,
                    accountName = account.accountName,
                    accountType = account.accountType,
                    fallbackColor = account.accountColor,
                    size = 44.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = account.accountName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${account.accountType.label} · ${DateTimeUtils.formatDateTime(account.updatedAt, dateFormat)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = MoneyFormatter.format(account.currentBalanceMinorUnits, currency, maskBalance = isHidden),
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        color = if (account.currentBalanceMinorUnits >= 0L) MaterialTheme.colorScheme.onSurface else AppColors.Expense
                    )
                    IconButton(onClick = onToggleVisibility, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = if (isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (isHidden) "Show ${account.accountName} balance" else "Hide ${account.accountName} balance",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (account.autoDepositEnabled && account.autoMonthlyDepositMinorUnits != null && account.autoMonthlyDepositDay != null) {
                StatusPill(
                    label = "Auto +${MoneyFormatter.format(account.autoMonthlyDepositMinorUnits, currency, maskBalance = isHidden)}/mo on day ${account.autoMonthlyDepositDay}",
                    color = AppColors.Income
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAddAmount,
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Income),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onTransfer,
                    enabled = canTransfer,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Transfer", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onEdit,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit bank or auto monthly deposit", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(color.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun MetricSummaryCard(
    title: String,
    amountText: String,
    changePercent: BigDecimal?,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    PremiumCard(modifier = modifier, contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconBadge(icon = icon, tint = accent, size = 32.dp, iconSize = 16.dp)
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = amountText,
                style = MaterialTheme.typography.titleMedium.tabular(),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (changePercent != null) {
                val sign = if (changePercent >= BigDecimal.ZERO) "+" else ""
                Text(
                    text = "$sign${changePercent.toPlainString()}% vs prev",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = "No prior period data",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun TransactionRowCard(
    transaction: Transaction,
    categoryName: String,
    categoryIconKey: String,
    categoryColor: Color,
    accountLabel: String,
    currency: CurrencyCode,
    dateFormat: DateFormatPreference,
    maskBalance: Boolean = false,
    onClick: () -> Unit
) {
    val amtColor = transactionTypeColor(transaction.transactionType)
    val prefix = when (transaction.transactionType) {
        TransactionType.INCOME -> "+"
        TransactionType.EXPENSE -> "-"
        TransactionType.TRANSFER -> ""
    }
    PremiumCard(onClick = onClick, contentPadding = PaddingValues(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(
                icon = AppIcons.byKey(categoryIconKey),
                tint = categoryColor,
                size = 42.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = transaction.description.ifBlank { categoryName },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "$accountLabel · ${DateTimeUtils.formatDateTime(transaction.createdAt, dateFormat)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (maskBalance) {
                        "${currency.symbol}••••"
                    } else {
                        "$prefix${MoneyFormatter.format(transaction.amountMinorUnits, currency)}"
                    },
                    style = MaterialTheme.typography.titleSmall.tabular(),
                    color = amtColor
                )
                Text(
                    text = transaction.paymentMethod.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
