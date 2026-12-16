package com.moneymanager.app.feature.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.moneymanager.app.core.designsystem.AccountTypeHighlightBadge
import com.moneymanager.app.core.designsystem.AddEditBankOrCashDialog
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.AppIcons
import com.moneymanager.app.core.designsystem.BankAccountFormInput
import com.moneymanager.app.core.designsystem.BankLogoBadge
import com.moneymanager.app.core.designsystem.ColorfulBorderOptionChip
import com.moneymanager.app.core.designsystem.ColorfulDateRangePickerDialog
import com.moneymanager.app.core.designsystem.CompactInteractiveDialog
import com.moneymanager.app.core.designsystem.ConfirmDialog
import com.moneymanager.app.core.designsystem.DonutChart
import com.moneymanager.app.core.designsystem.DonutSlice
import com.moneymanager.app.core.designsystem.EmptyStateView
import com.moneymanager.app.core.designsystem.IconBadge
import com.moneymanager.app.core.designsystem.IncomeExpenseVicoChart
import com.moneymanager.app.core.designsystem.LoadingView
import com.moneymanager.app.core.designsystem.LocalAppStrings
import com.moneymanager.app.core.designsystem.MonthlyExpenseTrendVicoChart
import com.moneymanager.app.core.designsystem.PremiumCard
import com.moneymanager.app.core.designsystem.QuickAddAmountDialog
import com.moneymanager.app.core.designsystem.QuickTransferDialog
import com.moneymanager.app.core.designsystem.SectionHeader
import com.moneymanager.app.core.designsystem.StatusPill
import com.moneymanager.app.core.designsystem.tabular
import com.moneymanager.app.core.designsystem.transactionTypeColor
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.AccountType
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DateFormatPreference
import com.moneymanager.app.core.model.FriendLoanType
import com.moneymanager.app.core.model.ThemeMode
import com.moneymanager.app.core.model.TimeFilter
import com.moneymanager.app.core.model.Transaction
import com.moneymanager.app.core.model.TransactionType
import com.moneymanager.app.core.domain.MessMessageFormatter
import com.moneymanager.app.feature.transactions.UnifiedExternalEntryCard
import com.moneymanager.app.feature.transactions.UnifiedLedgerEntry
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
    onToggleBanksSubtotalVisibility: () -> Unit = {},
    onToggleCashSubtotalVisibility: () -> Unit = {},
    onToggleIncomeVisibility: () -> Unit = {},
    onToggleExpenseVisibility: () -> Unit = {},
    onToggleSavingsVisibility: () -> Unit = {},
    onToggleTransactionVisibility: (String) -> Unit = {},
    onToggleLoanVisibility: (String) -> Unit = {},
    onToggleMessVisibility: () -> Unit = {},
    onSetAllTransactionsVisibility: (Boolean) -> Unit = {},
    onToggleAccountVisibility: (String) -> Unit = {},
    onSaveBankOrCash: (BankAccountFormInput) -> Unit = {},
    onManualAddAmount: (accountId: String, amountInput: String, note: String) -> Unit = { _, _, _ -> },
    onQuickTransfer: (sourceId: String, destId: String, amountInput: String, note: String) -> Unit = { _, _, _, _ -> },
    onDeleteAccount: (accountId: String) -> Unit = {},
    onResetAddedMoney: (accountId: String) -> Unit = {},
    linkedRecordCount: (accountId: String) -> Int = { 0 },
    onAddIncome: () -> Unit,
    onAddExpense: () -> Unit,
    onTransfer: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenFriends: () -> Unit = {},
    onOpenMess: () -> Unit = {},
    onOpenReports: () -> Unit,
    onOpenTransactions: () -> Unit,
    onEditTransaction: (Transaction) -> Unit,
    onConfirmRecurring: (String) -> Unit,
    onSkipRecurring: (String) -> Unit,
    onOpenRecurring: () -> Unit,
    onOpenReminders: () -> Unit = {},
    onLockVault: () -> Unit = {},
    onCycleTheme: () -> Unit = {},
    onConsumeFeedback: () -> Unit = {},
    onEnsureLoaded: () -> Unit = {},
    onRetryLoad: () -> Unit = {}
) {
    var showDateRangeDialog by remember { mutableStateOf(false) }
    var showAddBankDialog by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<Account?>(null) }
    var quickAddAccount by remember { mutableStateOf<Account?>(null) }
    var transferSourceAccountId by remember { mutableStateOf<String?>(null) }
    var showQuickTransferDialog by remember { mutableStateOf(false) }
    var deleteAccountTarget by remember { mutableStateOf<Account?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val strings = LocalAppStrings.current
    LaunchedEffect(state.feedbackMessage) {
        state.feedbackMessage?.let {
            snackbarHostState.showSnackbar(it)
            onConsumeFeedback()
        }
    }

    if (!state.isLoaded) {
        var showManualRetry by remember { mutableStateOf(false) }
        LaunchedEffect(state.loadError) {
            if (state.loadError == null) {
                kotlinx.coroutines.delay(400L)
                onEnsureLoaded()
                kotlinx.coroutines.delay(3_600L)
                showManualRetry = true
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            if (state.loadError != null || showManualRetry) {
                PremiumCard {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = if (state.loadError != null) "Unable to Load Dashboard" else "Dashboard Taking Longer Than Expected",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = state.loadError ?: "Tap Retry to reload your encrypted records.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                showManualRetry = false
                                onRetryLoad()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
                        ) {
                            Text("Retry")
                        }
                    }
                }
            } else {
                LoadingView(label = "Loading dashboard...")
            }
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
            // Compact date + offline vault chip (main title, menu, theme & lock live in fixed Top Header)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = DateTimeUtils.formatDate(DateTimeUtils.todayIso(), dateFormat),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = AppColors.Teal.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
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
                                text = "Offline Encrypted Vault",
                                style = MaterialTheme.typography.labelSmall,
                                color = AppColors.Teal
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
                                text = "Remaining Money (Banks + Cash)",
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
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Banks / Online", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD8E8))
                                        Text(
                                            MoneyFormatter.format(state.totalBanksBalanceMinorUnits, currency, maskBalance = state.visibility.banksSubtotalHidden),
                                            style = MaterialTheme.typography.labelLarge.tabular(),
                                            color = Color.White,
                                            maxLines = 1
                                        )
                                    }
                                    IconButton(
                                        onClick = onToggleBanksSubtotalVisibility,
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (state.visibility.banksSubtotalHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = "Toggle banks total",
                                            tint = Color(0xFFCBD8E8),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            Surface(
                                color = Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Cash in Hand", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD8E8))
                                        Text(
                                            MoneyFormatter.format(state.totalCashBalanceMinorUnits, currency, maskBalance = state.visibility.cashSubtotalHidden),
                                            style = MaterialTheme.typography.labelLarge.tabular(),
                                            color = Color.White,
                                            maxLines = 1
                                        )
                                    }
                                    IconButton(
                                        onClick = onToggleCashSubtotalVisibility,
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (state.visibility.cashSubtotalHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = "Toggle cash total",
                                            tint = Color(0xFFCBD8E8),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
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

            // Quick access banner to Friends Lent & Borrow + SIM SMS reminders
            item {
                PremiumCard(
                    onClick = onOpenFriends,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconBadge(
                            icon = Icons.Rounded.Groups,
                            tint = AppColors.Warning,
                            size = 36.dp,
                            iconSize = 18.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.titleLentBorrow, style = MaterialTheme.typography.titleSmall)
                            Text(
                                strings.lentBorrowSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = AppColors.Teal)
                    }
                }
            }

            // Quick access banner to Group Collections (School, Mess, Tuition, Hostel, Society, etc.)
            item {
                PremiumCard(
                    onClick = onOpenMess,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconBadge(
                            icon = Icons.Rounded.Restaurant,
                            tint = AppColors.Rose,
                            size = 36.dp,
                            iconSize = 18.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.titleGroupCollections, style = MaterialTheme.typography.titleSmall)
                            Text(
                                strings.groupCollectionsSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = AppColors.Rose)
                    }
                }
            }

            // Quick access banner to Offline Payment / Loan Notification Reminders
            item {
                PremiumCard(
                    onClick = onOpenReminders,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconBadge(
                            icon = Icons.Rounded.NotificationsActive,
                            tint = AppColors.Indigo,
                            size = 36.dp,
                            iconSize = 18.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.titleReminders, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Offline phone alerts for bills, loans & due dates",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = AppColors.Indigo)
                    }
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
                        },
                        onDelete = { deleteAccountTarget = acc }
                    )
                }
                item {
                    TextButton(
                        onClick = onOpenAccounts,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Manage All Banks, Active/Deactivated →", color = AppColors.Teal)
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
                        Triple(TimeFilter.TODAY, "Today", AppColors.Income),
                        Triple(TimeFilter.THIS_WEEK, "This Week", AppColors.Teal),
                        Triple(TimeFilter.THIS_MONTH, "This Month", AppColors.Indigo),
                        Triple(TimeFilter.THIS_YEAR, "This Year", Color(0xFF2563EB)),
                        Triple(TimeFilter.CUSTOM, "Custom", Color(0xFF7C3AED))
                    )
                    for ((filter, label, accent) in labels) {
                        ColorfulBorderOptionChip(
                            label = label,
                            selected = state.activeFilter == filter,
                            accent = accent,
                            onClick = {
                                if (filter == TimeFilter.CUSTOM) {
                                    showDateRangeDialog = true
                                } else {
                                    onSelectFilter(filter)
                                }
                            }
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
                        amountText = MoneyFormatter.format(state.summary.incomeMinorUnits, currency, maskBalance = state.visibility.incomeSummaryHidden),
                        changePercent = state.summary.incomeChangePercent,
                        accent = AppColors.Income,
                        icon = Icons.Rounded.ArrowDownward,
                        isHidden = state.visibility.incomeSummaryHidden,
                        onToggleVisibility = onToggleIncomeVisibility,
                        modifier = Modifier.weight(1f)
                    )
                    MetricSummaryCard(
                        title = "Expenses",
                        amountText = MoneyFormatter.format(state.summary.expenseMinorUnits, currency, maskBalance = state.visibility.expenseSummaryHidden),
                        changePercent = state.summary.expenseChangePercent,
                        accent = AppColors.Expense,
                        icon = Icons.Rounded.ArrowUpward,
                        isHidden = state.visibility.expenseSummaryHidden,
                        onToggleVisibility = onToggleExpenseVisibility,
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
                                        maskBalance = state.visibility.savingsSummaryHidden
                                    ),
                                    style = MaterialTheme.typography.titleLarge.tabular(),
                                    color = if (state.summary.savingsMinorUnits >= 0L) AppColors.Savings else AppColors.Expense
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = AppColors.Savings.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = if (state.visibility.savingsSummaryHidden) "••%" else "${state.summary.savingsRatePercent.toPlainString()}%",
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
                            IconButton(
                                onClick = onToggleSavingsVisibility,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = if (state.visibility.savingsSummaryHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle savings visibility",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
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
                            val slices = remember(state.categoryBreakdown) {
                                state.categoryBreakdown.take(6).map {
                                    DonutSlice(
                                        label = it.categoryName,
                                        value = it.totalMinorUnits,
                                        color = Color(it.color),
                                        percentageLabel = "${it.percentage.toPlainString()}%"
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                DonutChart(
                                    slices = slices,
                                    centerTitle = "Spent",
                                    centerValue = if (state.visibility.expenseSummaryHidden) "••••" else MoneyFormatter.formatCompact(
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

            // Recent Transactions Header with separate Hide/Show All eye button
            item {
                val allRecentHidden = state.recentTransactions.isNotEmpty() && state.recentTransactions.all { it.isAmountHidden }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Transactions",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (state.recentEntries.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onSetAllTransactionsVisibility(!allRecentHidden) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = if (allRecentHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (allRecentHidden) "Show all amounts" else "Hide all amounts",
                                    tint = AppColors.Teal,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            TextButton(
                                onClick = onOpenTransactions,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("See All", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }
                }
            }

            if (state.recentEntries.isEmpty()) {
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
                items(state.recentEntries, key = { it.entryKey }) { entry ->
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
                                currency = currency,
                                dateFormat = dateFormat,
                                account = acc,
                                destinationAccount = destAcc,
                                maskBalance = tx.isAmountHidden,
                                onToggleMask = { onToggleTransactionVisibility(tx.transactionId) },
                                onClick = { onEditTransaction(tx) }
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
                                subtitle = "${acc?.accountName ?: "Account"} · ${DateTimeUtils.formatDateTime(loan.createdAt, dateFormat)}",
                                trailingLabel = "Lent & Borrow",
                                amountText = "$sign${MoneyFormatter.format(loan.amountMinorUnits, currency)}",
                                amountColor = accent,
                                currency = currency,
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
                                subtitle = "${acc?.accountName ?: "Account"} · ${DateTimeUtils.formatDateTime(pay.createdAt, dateFormat)}",
                                trailingLabel = "Repayment",
                                amountText = "$sign${MoneyFormatter.format(pay.amountMinorUnits, currency)}",
                                amountColor = accent,
                                currency = currency,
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
                            val timeText = entry.payment.paidAt?.let { DateTimeUtils.formatDateTime(it, dateFormat) } ?: monthLabel
                            UnifiedExternalEntryCard(
                                title = "${entry.member.name} · ${entry.config.messName}",
                                badgeLabel = typeLabel,
                                badgeColor = AppColors.Rose,
                                icon = Icons.Rounded.Groups,
                                subtitle = "${acc?.accountName ?: monthLabel} · $timeText",
                                trailingLabel = "Paid",
                                amountText = "+${MoneyFormatter.format(entry.amountMinorUnits, currency)}",
                                amountColor = AppColors.Income,
                                currency = currency,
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

    if (showAddBankDialog) {
        AddEditBankOrCashDialog(
            existing = editingAccount,
            currency = currency,
            existingAccounts = state.accounts,
            onDismiss = { showAddBankDialog = false },
            onSave = { form ->
                onSaveBankOrCash(form)
                showAddBankDialog = false
            }
        )
    }

    deleteAccountTarget?.let { acc ->
        val linked = linkedRecordCount(acc.accountId)
        if (linked == 0) {
            ConfirmDialog(
                title = "Delete '${acc.accountName}'?",
                message = "No transactions, loans, or recurring rules use this account. Deleting it removes it permanently.",
                confirmText = "Delete",
                isDestructive = true,
                onConfirm = {
                    deleteAccountTarget = null
                    onDeleteAccount(acc.accountId)
                },
                onDismiss = { deleteAccountTarget = null }
            )
        } else {
            CompactInteractiveDialog(
                title = "Delete '${acc.accountName}'?",
                onDismiss = { deleteAccountTarget = null },
                headerGradientColors = listOf(Color(0xFF991B1B), AppColors.Expense),
                confirmButton = {
                    Button(
                        onClick = {
                            deleteAccountTarget = null
                            onResetAddedMoney(acc.accountId)
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Warning)
                    ) { Text("Reset Added ${currency.symbol} to 0", style = MaterialTheme.typography.labelSmall) }
                },
                dismissButton = {
                    TextButton(
                        onClick = { deleteAccountTarget = null },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
                }
            ) {
                Text(
                    "'${acc.accountName}' has $linked linked record(s). Open 'Manage All Banks' to deactivate or review history, or reset its Added Money to ${currency.symbol}0.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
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
        ColorfulDateRangePickerDialog(
            title = "Dashboard Date Range",
            initialStart = state.customStartDate,
            initialEnd = state.customEndDate,
            dateFormat = dateFormat,
            onDismiss = { showDateRangeDialog = false },
            onRangeSelected = { s, e ->
                onCustomDateRange(s, e)
                showDateRangeDialog = false
            }
        )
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
    onEdit: () -> Unit,
    onDelete: () -> Unit = {}
) {
    val isCard = account.accountType == AccountType.CREDIT_CARD
    PremiumCard(
        contentPadding = PaddingValues(14.dp),
        modifier = if (isCard) {
            Modifier.border(BorderStroke(1.6.dp, Color(0xFF7C3AED).copy(alpha = 0.65f)), RoundedCornerShape(18.dp))
        } else Modifier
    ) {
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
                    cashIconKey = account.accountIcon,
                    size = 44.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = account.accountName,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        AccountTypeHighlightBadge(account.accountType)
                    }
                    Text(
                        text = DateTimeUtils.formatDateTime(account.updatedAt, dateFormat),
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onAddAmount,
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Income),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 34.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = onTransfer,
                    enabled = canTransfer,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 34.dp)
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Transfer", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = onEdit,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.heightIn(min = 34.dp)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit bank or auto monthly deposit", modifier = Modifier.size(14.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete account", tint = AppColors.Expense, modifier = Modifier.size(16.dp))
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
    isHidden: Boolean = false,
    onToggleVisibility: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    PremiumCard(modifier = modifier, contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    IconBadge(icon = icon, tint = accent, size = 30.dp, iconSize = 15.dp)
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (onToggleVisibility != null) {
                    IconButton(onClick = onToggleVisibility, modifier = Modifier.size(26.dp)) {
                        Icon(
                            imageVector = if (isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Toggle $title visibility",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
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
    account: Account? = null,
    destinationAccount: Account? = null,
    maskBalance: Boolean = false,
    onToggleMask: (() -> Unit)? = null,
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
                    if (destinationAccount != null) {
                        Text(
                            text = "${account?.accountName ?: "Account"} → ",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        BankLogoBadge(
                            bankCode = destinationAccount.bankCode,
                            accountName = destinationAccount.accountName,
                            accountType = destinationAccount.accountType,
                            fallbackColor = destinationAccount.accountColor,
                            cashIconKey = destinationAccount.accountIcon,
                            size = 15.dp
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${destinationAccount.accountName} · ${DateTimeUtils.formatDateTime(transaction.createdAt, dateFormat)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    } else {
                        Text(
                            text = "$accountLabel · ${DateTimeUtils.formatDateTime(transaction.createdAt, dateFormat)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(Modifier.width(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                if (onToggleMask != null) {
                    IconButton(
                        onClick = onToggleMask,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = if (maskBalance) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (maskBalance) "Show amount" else "Hide amount",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
