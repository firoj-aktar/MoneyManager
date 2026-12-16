package com.moneymanager.app.feature.accounts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.designsystem.AccountTypeHighlightBadge
import com.moneymanager.app.core.designsystem.AddEditBankOrCashDialog
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.BankAccountFormInput
import com.moneymanager.app.core.designsystem.BankLogoBadge
import com.moneymanager.app.core.designsystem.CompactInteractiveDialog
import com.moneymanager.app.core.designsystem.ConfirmDialog
import com.moneymanager.app.core.designsystem.EmptyStateView
import com.moneymanager.app.core.designsystem.GradientHeroCard
import com.moneymanager.app.core.designsystem.PremiumCard
import com.moneymanager.app.core.designsystem.QuickAddAmountDialog
import com.moneymanager.app.core.designsystem.QuickTransferDialog
import com.moneymanager.app.core.designsystem.StatusPill
import com.moneymanager.app.core.designsystem.highVisibilitySwitchColors
import com.moneymanager.app.core.designsystem.tabular
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.AccountType

@Composable
fun AccountsScreen(
    state: AccountsUiState,
    onSaveAccountForm: (BankAccountFormInput) -> Unit,
    onAddManualAmount: (accountId: String, amountInput: String, note: String) -> Unit,
    onQuickTransfer: (sourceId: String, destId: String, amountInput: String, note: String) -> Unit,
    onToggleTotalVisibility: () -> Unit,
    onToggleAccountVisibility: (String) -> Unit,
    onSetArchived: (accountId: String, deactivated: Boolean) -> Unit,
    onDeleteAccount: (accountId: String) -> Unit = {},
    onResetAddedMoney: (accountId: String) -> Unit = {},
    linkedRecordCount: (accountId: String) -> Int = { 0 },
    onViewAccountTransactions: (accountId: String) -> Unit,
    onConsumeFeedback: () -> Unit
) {
    var editingAccount by remember { mutableStateOf<Account?>(null) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var quickAddAccount by remember { mutableStateOf<Account?>(null) }
    var transferSourceId by remember { mutableStateOf<String?>(null) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var toggleActiveTarget by remember { mutableStateOf<Pair<Account, Boolean>?>(null) }
    var deleteTarget by remember { mutableStateOf<Account?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.feedbackMessage) {
        state.feedbackMessage?.let {
            snackbarHostState.showSnackbar(it)
            onConsumeFeedback()
        }
    }

    val activeRows = state.rows.filter { it.account.isActive }
    val deactivatedRows = state.rows.filter { !it.account.isActive }
    val currency = state.settings.currency
    val dateFormat = state.settings.dateFormat

    Scaffold(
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GradientHeroCard(
                    gradientColors = listOf(Color(0xFF0B2545), Color(0xFF155E75), Color(0xFF0D9488))
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Remaining Money",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color(0xFFCBD8E8)
                            )
                            IconButton(onClick = onToggleTotalVisibility, modifier = Modifier.size(30.dp)) {
                                Icon(
                                    imageVector = if (state.balanceMasked) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle remaining money visibility",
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
                            "${activeRows.size} active Â· ${deactivatedRows.size} deactivated Â· Separate eye toggle per bank & cash",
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
                        subtitle = "Choose from 70+ Indian & international banks or add a custom bank name, plus Cash with money logos.",
                        actionLabel = "Add Bank / Cash",
                        onAction = { editingAccount = null; showEditorDialog = true }
                    )
                }
            } else {
                if (activeRows.isNotEmpty()) {
                    item {
                        Text("Active Banks & Cash (${activeRows.size})", style = MaterialTheme.typography.titleMedium)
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
                            onDelete = { deleteTarget = row.account },
                            onToggleActive = { toggleActiveTarget = row.account to true }
                        )
                    }
                }
                if (deactivatedRows.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(4.dp))
                        Text("Deactivated Banks & Cash (${deactivatedRows.size})", style = MaterialTheme.typography.titleMedium)
                    }
                    items(deactivatedRows, key = { it.account.accountId }) { row ->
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
                            onDelete = { deleteTarget = row.account },
                            onToggleActive = { toggleActiveTarget = row.account to false }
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
            existingAccounts = state.rows.map { it.account },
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

    toggleActiveTarget?.let { (acc, deactivate) ->
        ConfirmDialog(
            title = if (deactivate) "Deactivate ${acc.accountName}?" else "Reactivate ${acc.accountName}?",
            message = if (deactivate) {
                "Historical transactions remain preserved, and no new entries can be added until reactivated."
            } else {
                "Reactivate ${acc.accountName} so it can be used for transactions and transfers again."
            },
            confirmText = if (deactivate) "Deactivate" else "Activate",
            isDestructive = deactivate,
            onConfirm = {
                toggleActiveTarget = null
                onSetArchived(acc.accountId, deactivate)
            },
            onDismiss = { toggleActiveTarget = null }
        )
    }

    deleteTarget?.let { acc ->
        val linked = linkedRecordCount(acc.accountId)
        if (linked == 0) {
            ConfirmDialog(
                title = "Delete '${acc.accountName}'?",
                message = "No transactions, loans, or recurring rules use this account. Deleting it removes it permanently.",
                confirmText = "Delete",
                isDestructive = true,
                onConfirm = {
                    deleteTarget = null
                    onDeleteAccount(acc.accountId)
                },
                onDismiss = { deleteTarget = null }
            )
        } else {
            CompactInteractiveDialog(
                title = "Delete '${acc.accountName}'?",
                onDismiss = { deleteTarget = null },
                headerGradientColors = listOf(Color(0xFF991B1B), AppColors.Expense),
                confirmButton = {
                    Button(
                        onClick = {
                            deleteTarget = null
                            onResetAddedMoney(acc.accountId)
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Warning)
                    ) { Text("Reset Added ${currency.symbol} to 0", style = MaterialTheme.typography.labelSmall) }
                },
                dismissButton = {
                    TextButton(
                        onClick = { deleteTarget = null },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "'${acc.accountName}' has $linked linked transaction(s) / loan(s) / rule(s). To keep all balances and reports accurate, it cannot be wiped directly.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "You can reset its Added Money to ${currency.symbol}0, deactivate it, or view its history to delete linked entries first.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (acc.isActive) {
                            OutlinedButton(
                                onClick = {
                                    deleteTarget = null
                                    onSetArchived(acc.accountId, true)
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 34.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) { Text("Deactivate", style = MaterialTheme.typography.labelSmall) }
                        }
                        OutlinedButton(
                            onClick = {
                                deleteTarget = null
                                onViewAccountTransactions(acc.accountId)
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 34.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) { Text("View History", style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
        }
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
    onDelete: () -> Unit = {},
    onToggleActive: () -> Unit
) {
    val acc = row.account
    val isCard = acc.accountType == AccountType.CREDIT_CARD
    PremiumCard(
        onClick = onViewTransactions,
        contentPadding = PaddingValues(14.dp),
        modifier = if (isCard) {
            Modifier.border(BorderStroke(1.6.dp, Color(0xFF7C3AED).copy(alpha = 0.65f)), RoundedCornerShape(18.dp))
        } else Modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BankLogoBadge(
                    bankCode = acc.bankCode,
                    accountName = acc.accountName,
                    accountType = acc.accountType,
                    fallbackColor = acc.accountColor,
                    cashIconKey = acc.accountIcon,
                    size = 42.dp
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(acc.accountName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f, fill = false))
                        AccountTypeHighlightBadge(acc.accountType)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill(
                            label = if (acc.isActive) "Active" else "Deactivated",
                            color = if (acc.isActive) AppColors.Income else AppColors.Warning
                        )
                        Text(
                            DateTimeUtils.formatDateTime(acc.updatedAt, dateFormat),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
                    color = AppColors.Teal
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Added Money: ${MoneyFormatter.format(acc.openingBalanceMinorUnits, currency, maskBalance = isHidden)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (acc.isActive) "Active" else "Off",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(4.dp))
                    Switch(
                        checked = acc.isActive,
                        onCheckedChange = { onToggleActive() },
                        colors = highVisibilitySwitchColors(AppColors.Income),
                        modifier = Modifier.heightIn(min = 26.dp)
                    )
                    IconButton(onClick = onEdit, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit bank", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete account", tint = AppColors.Expense, modifier = Modifier.size(16.dp))
                    }
                }
            }

            if (onAddAmount != null && onTransfer != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        Text("Add Money", style = MaterialTheme.typography.labelSmall)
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
                }
            }
        }
    }
}
