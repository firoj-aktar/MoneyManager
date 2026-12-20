package com.moneymanager.app.feature.accounts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.designsystem.bankCardGradient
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
import com.moneymanager.app.core.domain.CashDenominationInventorySummary
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.AccountType
import com.moneymanager.app.core.model.CashDenominationBreakdown
import com.moneymanager.app.core.model.CashDenominationKind
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.domain.CashDenominationInventoryItem

@Composable
fun AccountsScreen(
    state: AccountsUiState,
    onSaveAccountForm: (BankAccountFormInput) -> Unit,
    onAddManualAmount: (
        accountId: String,
        amountInput: String,
        note: String,
        cashBreakdown: CashDenominationBreakdown?
    ) -> Unit,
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
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingAccount = null; showEditorDialog = true },
                shape = CircleShape,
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
            contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            // Top PhonePe Screenshot 3 Promo-style Total Balance Card with tilted dark mini-card illustration
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    MoneyFormatter.format(state.totalActiveBalanceMinorUnits, currency, maskBalance = state.balanceMasked),
                                    style = MaterialTheme.typography.headlineSmall.tabular(),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                IconButton(onClick = onToggleTotalVisibility, modifier = Modifier.size(26.dp)) {
                                    Icon(
                                        imageVector = if (state.balanceMasked) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle total balance",
                                        tint = AppColors.Teal,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                "${activeRows.size} Active · ${deactivatedRows.size} Off · Separate eye per bank",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        // Sleek tilted card visual echoing Screenshot 3
                        Box(
                            modifier = Modifier
                                .size(width = 74.dp, height = 48.dp)
                                .rotate(-12f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Brush.linearGradient(AppColors.HeroCardGradient))
                                .padding(8.dp)
                        ) {
                            Text(
                                text = currency.symbol,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = AppColors.TealLight,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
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
                    item { Spacer(Modifier.height(8.dp)) }
                    items(activeRows, key = { it.account.accountId }) { row ->
                        val isHidden = row.account.accountId in state.hiddenAccountIds
                        AccountCardItem(
                            row = row,
                            cashInventory = state.cashInventoriesByAccount[row.account.accountId],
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

                // Soft blue-lavender inline quick-transfer strip (echoing Screenshot 3's "Use Fingerprint... | Try Now")
                if (activeRows.size >= 2) {
                    item {
                        Surface(
                            color = Color(0xFFEDF2FF),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .clickable {
                                    transferSourceId = activeRows.first().account.accountId
                                    showTransferDialog = true
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Rounded.SwapHoriz,
                                        contentDescription = null,
                                        tint = Color(0xFF2563EB),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        "Transfer between Banks & Cash instantly",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF1E293B)
                                    )
                                }
                                Text(
                                    "Transfer",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AppColors.Teal
                                )
                            }
                        }
                    }
                }

                if (deactivatedRows.isNotEmpty()) {
                    item {
                        Text(
                            "Deactivated (${deactivatedRows.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    items(deactivatedRows, key = { it.account.accountId }) { row ->
                        val isHidden = row.account.accountId in state.hiddenAccountIds
                        AccountCardItem(
                            row = row,
                            cashInventory = state.cashInventoriesByAccount[row.account.accountId],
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

                // Bottom PhonePe Screenshot 3 "Add new payment method" flat row!
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingAccount = null; showEditorDialog = true }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Add new bank or cash",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    "Bank Account, Credit Card, Wallet & Cash",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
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
            onConfirm = { amount, note, cashBreakdown ->
                onAddManualAmount(acc.accountId, amount, note, cashBreakdown)
                quickAddAccount = null
            }
        )
    }

    if (showTransferDialog) {
        QuickTransferDialog(
            accounts = state.rows.map { it.account.copy(currentBalanceMinorUnits = it.computedBalanceMinorUnits) },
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
    cashInventory: CashDenominationInventorySummary?,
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
    val gradColors = remember(acc.bankCode, acc.accountType, acc.accountColor) {
        bankCardGradient(acc)
    }
    val primaryAccent = gradColors.first()
    val isActive = acc.isActive

    Surface(
        onClick = onViewTransactions,
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        shadowElevation = if (isActive) 8.dp else 2.dp,
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (isActive) 0.25f else 0.12f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 7.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        if (isActive) gradColors
                        else listOf(Color(0xFF475569), Color(0xFF334155), Color(0xFF1E293B))
                    )
                )
        ) {
            // Subtle decorative translucent orbs for a true virtual debit/bank card look
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(120.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .size(90.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.06f))
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Row 1: Crisp white-framed Bank Logo + Name + Type/Excluded badges + Edit/Delete/Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        shadowElevation = 2.dp,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(3.dp)) {
                            BankLogoBadge(
                                bankCode = acc.bankCode,
                                accountName = acc.accountName,
                                accountType = acc.accountType,
                                fallbackColor = acc.accountColor,
                                cashIconKey = acc.accountIcon,
                                size = 38.dp
                            )
                        }
                    }

                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = acc.accountName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = Color.White.copy(alpha = 0.18f),
                                shape = CircleShape
                            ) {
                                Text(
                                    text = if (isActive) acc.accountType.label else "${acc.accountType.label} · Off",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            if (!acc.includeInTotal) {
                                Surface(
                                    color = Color(0xFFFDE68A),
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = "Not in Total",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF78350F),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit bank", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete account", tint = Color(0xFFFCA5A5), modifier = Modifier.size(18.dp))
                    }
                }

                // Row 2: Big bold white balance + Eye toggle + Active status toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Available Balance",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.74f)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = MoneyFormatter.format(row.computedBalanceMinorUnits, currency, maskBalance = isHidden),
                                style = MaterialTheme.typography.headlineSmall.tabular(),
                                fontWeight = FontWeight.ExtraBold,
                                color = if (row.computedBalanceMinorUnits >= 0L) Color.White else Color(0xFFFCA5A5)
                            )
                            IconButton(
                                onClick = onToggleVisibility,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.16f))
                            ) {
                                Icon(
                                    if (isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle ${acc.accountName} visibility",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (isActive) "Active" else "Off",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Switch(
                            checked = isActive,
                            onCheckedChange = { onToggleActive() },
                            colors = highVisibilitySwitchColors(Color(0xFF10B981))
                        )
                    }
                }

                if (acc.accountType == AccountType.CASH && currency == CurrencyCode.INR) {
                    CashDenominationBalance(
                        inventory = cashInventory,
                        currency = currency,
                        isHidden = isHidden
                    )
                }

                if (acc.autoDepositEnabled && acc.autoMonthlyDepositMinorUnits != null && acc.autoMonthlyDepositDay != null) {
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Auto +${MoneyFormatter.format(acc.autoMonthlyDepositMinorUnits, currency, maskBalance = isHidden)}/mo on day ${acc.autoMonthlyDepositDay}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFD1FAE5),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = "Added ${MoneyFormatter.format(acc.openingBalanceMinorUnits, currency, maskBalance = isHidden)} · ${DateTimeUtils.formatDateTime(acc.updatedAt, dateFormat)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1
                )

                // Row 3: Crisp solid-white & frosted pill action buttons
                if (onAddAmount != null && onTransfer != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onAddAmount,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = primaryAccent
                            ),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 38.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Money", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onTransfer,
                            enabled = canTransfer,
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = Color.White
                            ),
                            border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.65f)),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 38.dp)
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Transfer", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CashDenominationBalance(
    inventory: CashDenominationInventorySummary?,
    currency: CurrencyCode,
    isHidden: Boolean
) {
    Surface(
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                "Cash denominations",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            if (isHidden) {
                Text(
                    "Denomination details hidden",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
            } else if (inventory == null || inventory.items.isEmpty()) {
                Text(
                    "No counted notes or coins yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
            } else {
                val coins = inventory.items.filter { it.kind == CashDenominationKind.COIN }
                val notes = inventory.items.filter { it.kind == CashDenominationKind.NOTE }
                if (coins.isNotEmpty()) {
                    Text(
                        "Coins: ${formatCashInventoryItems(coins)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White
                    )
                }
                if (notes.isNotEmpty()) {
                    Text(
                        "Notes: ${formatCashInventoryItems(notes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White
                    )
                }
                Text(
                    "Counted total: ${MoneyFormatter.format(inventory.countedBalanceMinorUnits, currency)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
            }
            if (!isHidden && inventory != null && inventory.uncountedBalanceMinorUnits != 0L) {
                Text(
                    "${if (inventory.uncountedBalanceMinorUnits > 0L) "Uncounted balance" else "Count mismatch"}: ${
                        MoneyFormatter.format(inventory.uncountedBalanceMinorUnits, currency)
                    }",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFFFE08A)
                )
            }
        }
    }
}

private fun formatCashInventoryItems(items: List<CashDenominationInventoryItem>): String =
    items.joinToString(" · ") { "₹${it.denominationRupees} x ${it.count}" }
