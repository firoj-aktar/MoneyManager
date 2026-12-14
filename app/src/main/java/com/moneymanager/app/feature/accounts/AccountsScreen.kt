package com.moneymanager.app.feature.accounts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.designsystem.AddEditBankOrCashDialog
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.BankAccountFormInput
import com.moneymanager.app.core.designsystem.BankLogoBadge
import com.moneymanager.app.core.designsystem.EmptyStateView
import com.moneymanager.app.core.designsystem.PremiumCard
import com.moneymanager.app.core.designsystem.QuickAddAmountDialog
import com.moneymanager.app.core.designsystem.QuickTransferDialog
import com.moneymanager.app.core.designsystem.StatusPill
import com.moneymanager.app.core.designsystem.tabular
import com.moneymanager.app.core.model.Account

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
    state: AccountsUiState,
    onSaveAccountForm: (BankAccountFormInput) -> Unit,
    onAddManualAmount: (accountId: String, amountInput: String, note: String) -> Unit,
    onQuickTransfer: (sourceId: String, destId: String, amountInput: String, note: String) -> Unit,
    onToggleTotalVisibility: () -> Unit,
    onToggleAccountVisibility: (String) -> Unit,
    onSetArchived: (accountId: String, archived: Boolean) -> Unit,
    onViewAccountTransactions: (accountId: String) -> Unit,
    onConsumeFeedback: () -> Unit,
    onBack: () -> Unit
) {
    var editingAccount by remember { mutableStateOf<Account?>(null) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var quickAddAccount by remember { mutableStateOf<Account?>(null) }
    var transferSourceId by remember { mutableStateOf<String?>(null) }
    var showTransferDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.feedbackMessage) {
        state.feedbackMessage?.let {
            snackbarHostState.showSnackbar(it)
            onConsumeFeedback()
        }
    }

    val activeRows = state.rows.filter { it.account.isActive }
    val archivedRows = state.rows.filter { !it.account.isActive }
    val currency = state.settings.currency
    val dateFormat = state.settings.dateFormat

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Banks, Wallets & Cash") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingAccount = null; showEditorDialog = true },
                containerColor = AppColors.Teal,
                contentColor = Color.White
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add bank or cash account")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PremiumCard(containerColor = AppColors.DeepNavy) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Total Active Balance",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color(0xFFCBD8E8)
                            )
                            IconButton(onClick = onToggleTotalVisibility, modifier = Modifier.size(30.dp)) {
                                Icon(
                                    imageVector = if (state.balanceMasked) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle total balance visibility",
                                    tint = Color.White
                                )
                            }
                        }
                        Text(
                            MoneyFormatter.format(state.totalActiveBalanceMinorUnits, currency, maskBalance = state.balanceMasked),
                            style = MaterialTheme.typography.displaySmall.tabular(),
                            color = Color.White
                        )
                        Text(
                            "Each bank and cash account has its own visibility toggle, manual add, transfer, and monthly auto-add.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF9CB4CE)
                        )
                    }
                }
            }

            if (state.rows.isEmpty()) {
                item {
                    EmptyStateView(
                        title = "No Banks or Cash Yet",
                        subtitle = "Choose from 40+ Indian banks (SBI, HDFC, ICICI, Axis, PNB, Kotak, etc.) or type a custom name, plus Cash.",
                        actionLabel = "Add Bank / Cash",
                        onAction = { editingAccount = null; showEditorDialog = true }
                    )
                }
            } else {
                if (activeRows.isNotEmpty()) {
                    item {
                        Text("Active Banks & Cash", style = MaterialTheme.typography.titleMedium)
                    }
                    items(activeRows, key = { it.account.accountId }) { row ->
                        val isHidden = row.account.accountId in state.hiddenAccountIds
                        AccountCardItem(
                            row = row,
                            currency = currency,
                            dateFormat = dateFormat,
                            isHidden = isHidden,
                            canTransfer = activeRows.size >= 2,
                            onToggleVisibility = { onToggleAccountVisibility(row.account.accountId) },
                            onViewTransactions = { onViewAccountTransactions(row.account.accountId) },
                            onAddAmount = { quickAddAccount = row.account },
                            onTransfer = {
                                transferSourceId = row.account.accountId
                                showTransferDialog = true
                            },
                            onEdit = { editingAccount = row.account; showEditorDialog = true },
                            onToggleArchive = { onSetArchived(row.account.accountId, true) }
                        )
                    }
                }
                if (archivedRows.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(4.dp))
                        Text("Archived Accounts (History Retained)", style = MaterialTheme.typography.titleMedium)
                    }
                    items(archivedRows, key = { it.account.accountId }) { row ->
                        val isHidden = row.account.accountId in state.hiddenAccountIds
                        AccountCardItem(
                            row = row,
                            currency = currency,
                            dateFormat = dateFormat,
                            isHidden = isHidden,
                            canTransfer = false,
                            onToggleVisibility = { onToggleAccountVisibility(row.account.accountId) },
                            onViewTransactions = { onViewAccountTransactions(row.account.accountId) },
                            onAddAmount = null,
                            onTransfer = null,
                            onEdit = { editingAccount = row.account; showEditorDialog = true },
                            onToggleArchive = { onSetArchived(row.account.accountId, false) }
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(64.dp)) }
        }
    }

    if (showEditorDialog) {
        AddEditBankOrCashDialog(
            existing = editingAccount,
            currency = currency,
            onDismiss = { showEditorDialog = false },
            onSave = { input ->
                onSaveAccountForm(input)
                showEditorDialog = false
            }
        )
    }

    quickAddAccount?.let { acc ->
        QuickAddAmountDialog(
            account = acc,
            currency = currency,
            onDismiss = { quickAddAccount = null },
            onConfirm = { amount, note ->
                onAddManualAmount(acc.accountId, amount, note)
                quickAddAccount = null
            }
        )
    }

    if (showTransferDialog) {
        QuickTransferDialog(
            accounts = state.rows.map { it.account },
            initialSourceId = transferSourceId,
            currency = currency,
            onDismiss = { showTransferDialog = false },
            onTransfer = { src, dst, amt, note ->
                onQuickTransfer(src, dst, amt, note)
                showTransferDialog = false
            }
        )
    }
}

@Composable
private fun AccountCardItem(
    row: com.moneymanager.app.core.domain.AccountReportRow,
    currency: com.moneymanager.app.core.model.CurrencyCode,
    dateFormat: com.moneymanager.app.core.model.DateFormatPreference,
    isHidden: Boolean,
    canTransfer: Boolean,
    onToggleVisibility: () -> Unit,
    onViewTransactions: () -> Unit,
    onAddAmount: (() -> Unit)?,
    onTransfer: (() -> Unit)?,
    onEdit: () -> Unit,
    onToggleArchive: () -> Unit
) {
    val acc = row.account
    PremiumCard(onClick = onViewTransactions) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BankLogoBadge(
                    bankCode = acc.bankCode,
                    accountName = acc.accountName,
                    accountType = acc.accountType,
                    fallbackColor = acc.accountColor,
                    size = 44.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(acc.accountName, style = MaterialTheme.typography.titleMedium)
                        if (!acc.isActive) {
                            Spacer(Modifier.width(6.dp))
                            StatusPill("Archived", AppColors.Warning)
                        }
                    }
                    Text(
                        "${acc.accountType.label} · ${DateTimeUtils.formatDateTime(acc.updatedAt, dateFormat)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        MoneyFormatter.format(row.computedBalanceMinorUnits, currency, maskBalance = isHidden),
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        color = if (row.computedBalanceMinorUnits >= 0L) MaterialTheme.colorScheme.onSurface else AppColors.Expense
                    )
                    IconButton(onClick = onToggleVisibility, modifier = Modifier.size(30.dp)) {
                        Icon(
                            if (isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Toggle ${acc.accountName} visibility",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (acc.autoDepositEnabled && acc.autoMonthlyDepositMinorUnits != null && acc.autoMonthlyDepositDay != null) {
                StatusPill(
                    label = "Auto +${MoneyFormatter.format(acc.autoMonthlyDepositMinorUnits, currency, maskBalance = isHidden)}/mo on day ${acc.autoMonthlyDepositDay}",
                    color = AppColors.Income
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Opening: ${MoneyFormatter.format(acc.openingBalanceMinorUnits, currency, maskBalance = isHidden)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit account")
                    }
                    IconButton(onClick = onToggleArchive, modifier = Modifier.size(32.dp)) {
                        Icon(
                            if (acc.isActive) Icons.Rounded.Archive else Icons.Rounded.Unarchive,
                            contentDescription = if (acc.isActive) "Archive" else "Restore"
                        )
                    }
                }
            }

            if (onAddAmount != null && onTransfer != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onAddAmount,
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Income),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Amount")
                    }
                    OutlinedButton(
                        onClick = onTransfer,
                        enabled = canTransfer,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Transfer")
                    }
                }
            }
        }
    }
}
