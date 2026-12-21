package com.moneymanager.app.feature.recurring

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.AppTextAreaField
import com.moneymanager.app.core.designsystem.AppTextField
import com.moneymanager.app.core.designsystem.BankLogoBadge
import com.moneymanager.app.core.designsystem.ColorfulBorderOptionChip
import com.moneymanager.app.core.designsystem.ColorfulDateFieldCard
import com.moneymanager.app.core.designsystem.ColorfulDatePickerDialog
import com.moneymanager.app.core.designsystem.CompactInteractiveDialog
import com.moneymanager.app.core.designsystem.ConfirmDialog
import com.moneymanager.app.core.designsystem.DynamicWrapExpandableChips
import com.moneymanager.app.core.designsystem.EmptyStateView
import com.moneymanager.app.core.designsystem.PremiumCard
import com.moneymanager.app.core.designsystem.StatusPill
import com.moneymanager.app.core.designsystem.highVisibilitySwitchColors
import com.moneymanager.app.core.designsystem.tabular
import com.moneymanager.app.core.designsystem.transactionTypeColor
import com.moneymanager.app.core.model.PaymentMethod
import com.moneymanager.app.core.model.RecurrenceType
import com.moneymanager.app.core.model.RecurringTransaction
import com.moneymanager.app.core.model.TransactionType

@Composable
fun RecurringScreen(
    state: RecurringUiState,
    onSaveRule: (
        existingId: String?,
        title: String,
        type: TransactionType,
        amount: String,
        categoryId: String?,
        accountId: String,
        destAccountId: String?,
        method: PaymentMethod,
        recurrence: RecurrenceType,
        customDays: String,
        startDate: String,
        endDate: String,
        notes: String
    ) -> Unit,
    onToggleActive: (String, Boolean) -> Unit,
    onDeleteRule: (String) -> Unit,
    onConfirmPending: (String) -> Unit,
    onSkipPending: (String) -> Unit,
    onCheckNow: () -> Unit,
    onToggleVisibility: () -> Unit = {},
    onConsumeFeedback: () -> Unit
) {
    var showEditor by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<RecurringTransaction?>(null) }
    var deleteRuleId by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.feedbackMessage) {
        state.feedbackMessage?.let {
            snackbarHostState.showSnackbar(it)
            onConsumeFeedback()
        }
    }

    val currency = state.settings.currency
    val dateFormat = state.settings.dateFormat
    val accMap = remember(state.accounts) { state.accounts.associateBy { it.accountId } }
    val catMap = remember(state.categories) { state.categories.associateBy { it.categoryId } }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingRule = null; showEditor = true },
                shape = androidx.compose.foundation.shape.CircleShape,
                containerColor = AppColors.Teal,
                contentColor = Color.White
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add recurring rule")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PremiumCard(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Due recurring items are queued for review — never silently duplicated.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onToggleVisibility) {
                            Icon(
                                imageVector = if (state.isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle recurring amounts"
                            )
                        }
                        IconButton(onClick = onCheckNow) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Check due items")
                        }
                    }
                }
            }

            if (state.rules.isNotEmpty()) {
                item {
                    PremiumCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EventRepeat,
                                contentDescription = null,
                                tint = AppColors.Teal
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Active recurring total", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${state.activeRuleCount} active ${if (state.activeRuleCount == 1) "rule" else "rules"} · frequencies vary",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                MoneyFormatter.format(
                                    state.activeRuleAmountMinorUnits,
                                    currency,
                                    maskBalance = state.isHidden
                                ),
                                style = MaterialTheme.typography.titleSmall.tabular(),
                                color = AppColors.Teal
                            )
                        }
                    }
                }
            }

            if (state.pending.isNotEmpty()) {
                item {
                    Text("Pending Review (${state.pending.size})", style = MaterialTheme.typography.titleMedium)
                }
                items(state.pending, key = { it.occurrenceKey }) { p ->
                    PremiumCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(p.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    MoneyFormatter.format(p.amountMinorUnits, currency, maskBalance = state.isHidden),
                                    style = MaterialTheme.typography.titleSmall.tabular(),
                                    color = transactionTypeColor(p.transactionType)
                                )
                            }
                            val pAcc = accMap[p.accountId]
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Due ${DateTimeUtils.formatDate(p.dueDate, dateFormat)} · ",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (pAcc != null) {
                                    BankLogoBadge(
                                        bankCode = pAcc.bankCode,
                                        accountName = pAcc.accountName,
                                        accountType = pAcc.accountType,
                                        fallbackColor = pAcc.accountColor,
                                        cashIconKey = pAcc.accountIcon,
                                        size = 16.dp
                                    )
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(
                                    pAcc?.accountName ?: "Account",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onConfirmPending(p.occurrenceKey) },
                                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Income),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Confirm & Record") }
                                OutlinedButton(
                                    onClick = { onSkipPending(p.occurrenceKey) },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Skip") }
                            }
                        }
                    }
                }
            }

            if (state.rules.isEmpty()) {
                item {
                    EmptyStateView(
                        title = "No Recurring Rules",
                        subtitle = "Schedule salary, rent, EMI, utilities, or subscriptions with idempotent confirmation controls.",
                        actionLabel = if (state.accounts.isNotEmpty()) "Add Rule" else null,
                        onAction = { editingRule = null; showEditor = true }
                    )
                }
            } else {
                item {
                    Text("Scheduled Rules (${state.rules.size})", style = MaterialTheme.typography.titleMedium)
                }
                items(state.rules, key = { it.recurringId }) { rule ->
                    PremiumCard(onClick = { editingRule = rule; showEditor = true }) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(rule.title, style = MaterialTheme.typography.titleSmall)
                                        Spacer(Modifier.width(6.dp))
                                        StatusPill(rule.recurrenceType.label, AppColors.Teal)
                                    }
                                    val rAcc = accMap[rule.accountId]
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            "${catMap[rule.categoryId]?.name ?: rule.transactionType.label} · ",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (rAcc != null) {
                                            BankLogoBadge(
                                                bankCode = rAcc.bankCode,
                                                accountName = rAcc.accountName,
                                                accountType = rAcc.accountType,
                                                fallbackColor = rAcc.accountColor,
                                                cashIconKey = rAcc.accountIcon,
                                                size = 16.dp
                                            )
                                            Spacer(Modifier.width(4.dp))
                                        }
                                        Text(
                                            rAcc?.accountName ?: "Account",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    MoneyFormatter.format(rule.amountMinorUnits, currency, maskBalance = state.isHidden),
                                    style = MaterialTheme.typography.titleSmall.tabular(),
                                    color = transactionTypeColor(rule.transactionType)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Next: ${DateTimeUtils.formatDate(rule.nextExecutionDate, dateFormat)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = rule.isActive,
                                        onCheckedChange = { onToggleActive(rule.recurringId, it) },
                                        colors = highVisibilitySwitchColors(AppColors.Income)
                                    )
                                    IconButton(onClick = { deleteRuleId = rule.recurringId }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete rule", tint = AppColors.Expense)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(64.dp)) }
        }
    }

    if (showEditor) {
        val activeAccounts = state.accounts.filter { it.isActive }
        var title by remember { mutableStateOf(editingRule?.title ?: "") }
        var type by remember { mutableStateOf(editingRule?.transactionType ?: TransactionType.EXPENSE) }
        var amount by remember {
            mutableStateOf(editingRule?.amountMinorUnits?.let { MoneyFormatter.minorToEditableString(it) } ?: "")
        }
        var accountId by remember {
            mutableStateOf(editingRule?.accountId ?: activeAccounts.firstOrNull()?.accountId.orEmpty())
        }
        var destAccountId by remember { mutableStateOf(editingRule?.destinationAccountId) }
        var categoryId by remember {
            mutableStateOf(editingRule?.categoryId ?: state.categories.firstOrNull { it.type == type }?.categoryId)
        }
        var recurrence by remember { mutableStateOf(editingRule?.recurrenceType ?: RecurrenceType.MONTHLY) }
        var customDays by remember { mutableStateOf((editingRule?.customIntervalDays ?: 30).toString()) }
        var startDate by remember { mutableStateOf(editingRule?.startDate ?: DateTimeUtils.todayIso()) }
        var endDate by remember { mutableStateOf(editingRule?.endDate ?: "") }
        var method by remember { mutableStateOf(editingRule?.paymentMethod ?: PaymentMethod.BANK_TRANSFER) }
        var notes by remember { mutableStateOf(editingRule?.notes ?: "") }

        CompactInteractiveDialog(
            title = if (editingRule == null) "New Recurring Rule" else "Edit Recurring Rule",
            onDismiss = { showEditor = false },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveRule(
                            editingRule?.recurringId, title, type, amount, categoryId,
                            accountId, destAccountId, method, recurrence, customDays, startDate, endDate, notes
                        )
                        showEditor = false
                    },
                    enabled = title.isNotBlank() && amount.isNotBlank() && accountId.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
                ) { Text("Save", style = MaterialTheme.typography.labelMedium) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showEditor = false },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
            }
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppTextField(value = title, onValueChange = { title = it }, label = { Text("Title (e.g. Monthly Rent)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                AppTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DynamicWrapExpandableChips(
                    items = TransactionType.entries.toList(),
                    initialVisibleCount = TransactionType.entries.size,
                    horizontalSpacing = 7.dp,
                    verticalSpacing = 7.dp
                ) { t ->
                    ColorfulBorderOptionChip(
                        label = t.label,
                        selected = type == t,
                        accent = transactionTypeColor(t),
                        onClick = {
                            type = t
                            categoryId = state.categories.firstOrNull { it.type == t }?.categoryId
                        }
                    )
                }
                Text("Account", style = MaterialTheme.typography.labelMedium)
                DynamicWrapExpandableChips(
                    items = activeAccounts,
                    initialVisibleCount = activeAccounts.size,
                    horizontalSpacing = 7.dp,
                    verticalSpacing = 7.dp
                ) { acc ->
                    ColorfulBorderOptionChip(
                        label = acc.accountName,
                        selected = accountId == acc.accountId,
                        accent = Color(acc.accountColor),
                        onClick = { accountId = acc.accountId },
                        leadingContent = {
                            BankLogoBadge(
                                bankCode = acc.bankCode,
                                accountName = acc.accountName,
                                accountType = acc.accountType,
                                fallbackColor = acc.accountColor,
                                cashIconKey = acc.accountIcon,
                                size = 18.dp
                            )
                        }
                    )
                }
                if (type == TransactionType.TRANSFER) {
                    Text("Destination Account", style = MaterialTheme.typography.labelMedium)
                    val destAccs = activeAccounts.filter { it.accountId != accountId }
                    DynamicWrapExpandableChips(
                        items = destAccs,
                        initialVisibleCount = destAccs.size,
                        horizontalSpacing = 7.dp,
                        verticalSpacing = 7.dp
                    ) { acc ->
                        ColorfulBorderOptionChip(
                            label = acc.accountName,
                            selected = destAccountId == acc.accountId,
                            accent = Color(acc.accountColor),
                            onClick = { destAccountId = acc.accountId },
                            leadingContent = {
                                BankLogoBadge(
                                    bankCode = acc.bankCode,
                                    accountName = acc.accountName,
                                    accountType = acc.accountType,
                                    fallbackColor = acc.accountColor,
                                    cashIconKey = acc.accountIcon,
                                    size = 18.dp
                                )
                            }
                        )
                    }
                } else {
                    Text("Category", style = MaterialTheme.typography.labelMedium)
                    val typeCats = state.categories.filter { it.type == type }
                    DynamicWrapExpandableChips(
                        items = typeCats,
                        initialVisibleCount = 8,
                        horizontalSpacing = 7.dp,
                        verticalSpacing = 7.dp,
                        accentColor = transactionTypeColor(type)
                    ) { cat ->
                        ColorfulBorderOptionChip(
                            label = cat.name,
                            selected = categoryId == cat.categoryId,
                            accent = Color(cat.color),
                            onClick = { categoryId = cat.categoryId }
                        )
                    }
                }
                Text("Frequency", style = MaterialTheme.typography.labelMedium)
                DynamicWrapExpandableChips(
                    items = RecurrenceType.entries.toList(),
                    initialVisibleCount = RecurrenceType.entries.size,
                    horizontalSpacing = 7.dp,
                    verticalSpacing = 7.dp,
                    accentColor = AppColors.Indigo
                ) { r ->
                    val rAccent = when (r) {
                        RecurrenceType.DAILY -> AppColors.Rose
                        RecurrenceType.WEEKLY -> Color(0xFFD97706)
                        RecurrenceType.MONTHLY -> AppColors.Teal
                        RecurrenceType.YEARLY -> Color(0xFF2563EB)
                        RecurrenceType.CUSTOM_DAYS -> Color(0xFF7C3AED)
                    }
                    ColorfulBorderOptionChip(
                        label = r.label,
                        selected = recurrence == r,
                        accent = rAccent,
                        onClick = { recurrence = r }
                    )
                }
                if (recurrence == RecurrenceType.CUSTOM_DAYS) {
                    AppTextField(
                        value = customDays,
                        onValueChange = { customDays = it },
                        label = { Text("Interval (days)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                var showStartPicker by remember { mutableStateOf(false) }
                var showEndPicker by remember { mutableStateOf(false) }
                ColorfulDateFieldCard(
                    label = "Start Date",
                    dateIso = startDate,
                    dateFormat = dateFormat,
                    accent = AppColors.Teal,
                    onClick = { showStartPicker = true }
                )
                ColorfulDateFieldCard(
                    label = "End Date (Optional)",
                    dateIso = endDate.ifBlank { null },
                    dateFormat = dateFormat,
                    placeholder = "No end date (repeats ongoing)",
                    accent = AppColors.Indigo,
                    onClear = { endDate = "" },
                    onClick = { showEndPicker = true }
                )
                if (showStartPicker) {
                    ColorfulDatePickerDialog(
                        title = "Start Date",
                        initialDateIso = startDate,
                        dateFormat = dateFormat,
                        onDismiss = { showStartPicker = false },
                        onDateSelected = {
                            startDate = it
                            showStartPicker = false
                        }
                    )
                }
                if (showEndPicker) {
                    ColorfulDatePickerDialog(
                        title = "End Date",
                        initialDateIso = endDate.ifBlank { null },
                        dateFormat = dateFormat,
                        allowClear = true,
                        accentGradient = listOf(AppColors.DeepNavy, AppColors.Indigo),
                        onDismiss = { showEndPicker = false },
                        onDateSelected = {
                            endDate = it
                            showEndPicker = false
                        },
                        onClear = { endDate = "" }
                    )
                }
                AppTextAreaField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    initialHeight = 84.dp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    deleteRuleId?.let { id ->
        ConfirmDialog(
            title = "Delete Recurring Rule?",
            message = "Previously recorded transactions will remain intact.",
            confirmText = "Delete",
            isDestructive = true,
            onConfirm = {
                deleteRuleId = null
                onDeleteRule(id)
            },
            onDismiss = { deleteRuleId = null }
        )
    }
}
