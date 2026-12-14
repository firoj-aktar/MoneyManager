package com.moneymanager.app.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.AccountType
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DefaultCatalog
import com.moneymanager.app.core.model.IndianBankCatalog

data class BankAccountFormInput(
    val existingId: String? = null,
    val name: String,
    val type: AccountType,
    val openingBalanceInput: String,
    val color: Long,
    val icon: String,
    val bankCode: String?,
    val autoDepositEnabled: Boolean,
    val autoMonthlyAmountInput: String,
    val autoMonthlyDayInput: String
)

/**
 * Dialog to add/edit any Indian bank (searchable suggestions + custom typed name),
 * wallet, or Cash account, including optional automatic fixed monthly deposit settings.
 */
@Composable
fun AddEditBankOrCashDialog(
    existing: Account?,
    currency: CurrencyCode,
    onDismiss: () -> Unit,
    onSave: (BankAccountFormInput) -> Unit
) {
    var isCashMode by remember { mutableStateOf(existing?.accountType == AccountType.CASH) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedBankCode by remember { mutableStateOf(existing?.bankCode) }
    var name by remember { mutableStateOf(existing?.accountName ?: "") }
    var type by remember { mutableStateOf(existing?.accountType ?: AccountType.BANK) }
    var openingBalance by remember {
        mutableStateOf(
            existing?.openingBalanceMinorUnits?.let { MoneyFormatter.minorToEditableString(it) } ?: ""
        )
    }
    var selectedColor by remember {
        mutableLongStateOf(existing?.accountColor ?: DefaultCatalog.accountColors.first())
    }
    var autoEnabled by remember { mutableStateOf(existing?.autoDepositEnabled ?: false) }
    var autoAmount by remember {
        mutableStateOf(
            existing?.autoMonthlyDepositMinorUnits?.let { MoneyFormatter.minorToEditableString(it) } ?: ""
        )
    }
    var autoDay by remember { mutableStateOf((existing?.autoMonthlyDepositDay ?: 1).toString()) }

    val suggestions = remember(searchQuery, isCashMode) {
        IndianBankCatalog.search(searchQuery, onlyCash = isCashMode)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    existing != null -> "Edit ${existing.accountName}"
                    isCashMode -> "Add Cash Account"
                    else -> "Add Bank / Online Account"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existing == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !isCashMode,
                            onClick = {
                                isCashMode = false
                                type = AccountType.BANK
                                if (selectedBankCode == "cash") {
                                    selectedBankCode = null
                                    name = ""
                                }
                            },
                            label = { Text("Bank / Online") },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                        FilterChip(
                            selected = isCashMode,
                            onClick = {
                                isCashMode = true
                                type = AccountType.CASH
                                selectedBankCode = "cash"
                                selectedColor = 0xFF16A36A
                                if (name.isBlank()) name = "Cash in Hand"
                            },
                            label = { Text("Cash") },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AppColors.Income,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                // Live Bank Emblem Preview + Name field (typed custom option)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BankLogoBadge(
                        bankCode = selectedBankCode,
                        accountName = name.ifBlank { if (isCashMode) "Cash" else "BK" },
                        accountType = type,
                        fallbackColor = selectedColor,
                        size = 44.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(if (isCashMode) "Cash Label" else "Bank / Custom Name") },
                        placeholder = { Text(if (isCashMode) "e.g. Home Cash" else "Pick below or type custom") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Searchable Indian Bank Suggestions
                if (!isCashMode) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search Indian Banks & Wallets") },
                        placeholder = { Text("SBI, HDFC, ICICI, Axis, PNB, PhonePe...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 150.dp)
                    ) {
                        LazyColumn(modifier = Modifier.padding(4.dp)) {
                            items(suggestions.take(15), key = { it.code }) { bank ->
                                val isSelected = selectedBankCode == bank.code
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                            else Color.Transparent
                                        )
                                        .clickable {
                                            selectedBankCode = bank.code
                                            name = bank.name
                                            selectedColor = bank.primaryColor
                                            type = bank.defaultAccountType
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BankLogoBadge(
                                        bankCode = bank.code,
                                        accountName = bank.name,
                                        accountType = bank.defaultAccountType,
                                        fallbackColor = bank.primaryColor,
                                        size = 30.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(bank.name, style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            bank.category,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (suggestions.isEmpty()) {
                                item {
                                    Text(
                                        "No match found — your typed bank name above will be saved as a custom bank.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(AccountType.BANK, AccountType.SAVINGS, AccountType.WALLET, AccountType.OTHER).forEach { t ->
                            FilterChip(
                                selected = type == t,
                                onClick = { type = t },
                                label = { Text(t.label) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = openingBalance,
                    onValueChange = { openingBalance = it },
                    label = { Text(if (existing == null) "Current / Opening Amount (${currency.symbol})" else "Opening Balance (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Color picker
                Text("Accent Color", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DefaultCatalog.accountColors.forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .then(
                                    if (selectedColor == c) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier
                                )
                                .clickable { selectedColor = c }
                        )
                    }
                }

                // Auto fixed monthly amount toggle
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto-Add Every Month", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Automatically credit a fixed amount each month (e.g. salary / allowance).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = autoEnabled, onCheckedChange = { autoEnabled = it })
                        }
                        if (autoEnabled) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = autoAmount,
                                    onValueChange = { autoAmount = it },
                                    label = { Text("Amount (${currency.symbol})") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1.4f)
                                )
                                OutlinedTextField(
                                    value = autoDay,
                                    onValueChange = { autoDay = it.filter(Char::isDigit).take(2) },
                                    label = { Text("Day (1-28)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        BankAccountFormInput(
                            existingId = existing?.accountId,
                            name = name.trim(),
                            type = type,
                            openingBalanceInput = openingBalance,
                            color = selectedColor,
                            icon = if (type == AccountType.CASH) "payments" else "account_balance",
                            bankCode = selectedBankCode,
                            autoDepositEnabled = autoEnabled,
                            autoMonthlyAmountInput = autoAmount,
                            autoMonthlyDayInput = autoDay
                        )
                    )
                },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
            ) {
                Text(if (existing == null) "Save" else "Update")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/**
 * One-tap manual amount addition dialog for any bank or cash account.
 * Stores exact date and 12-hour timestamp automatically.
 */
@Composable
fun QuickAddAmountDialog(
    account: Account,
    currency: CurrencyCode,
    onDismiss: () -> Unit,
    onConfirm: (amountInput: String, note: String) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val nowLabel = remember { DateTimeUtils.formatDateTime(DateTimeUtils.nowUtcIso()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BankLogoBadge(
                    bankCode = account.bankCode,
                    accountName = account.accountName,
                    accountType = account.accountType,
                    fallbackColor = account.accountColor,
                    size = 34.dp
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Add Amount", style = MaterialTheme.typography.titleMedium)
                    Text(
                        account.accountName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Recorded timestamp: $nowLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = AppColors.Teal
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount to Add (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional, e.g. Salary / Deposit)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(amount, note) },
                enabled = amount.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Income)
            ) { Text("Add Now") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/**
 * Dedicated Quick Transfer dialog supporting Bank → Bank, Online → Cash, and Cash → Online.
 */
@Composable
fun QuickTransferDialog(
    accounts: List<Account>,
    initialSourceId: String? = null,
    currency: CurrencyCode,
    onDismiss: () -> Unit,
    onTransfer: (sourceId: String, destId: String, amountInput: String, note: String) -> Unit
) {
    val active = remember(accounts) { accounts.filter { it.isActive } }
    var sourceId by remember {
        mutableStateOf(initialSourceId?.takeIf { id -> active.any { it.accountId == id } } ?: active.firstOrNull()?.accountId.orEmpty())
    }
    var destId by remember {
        mutableStateOf(active.firstOrNull { it.accountId != sourceId }?.accountId.orEmpty())
    }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val nowLabel = remember { DateTimeUtils.formatDateTime(DateTimeUtils.nowUtcIso()) }

    val srcAcc = active.find { it.accountId == sourceId }
    val dstAcc = active.find { it.accountId == destId }
    val modeLabel = when {
        srcAcc?.accountType == AccountType.CASH && dstAcc != null && dstAcc.accountType != AccountType.CASH -> "Cash → Online"
        srcAcc != null && srcAcc.accountType != AccountType.CASH && dstAcc?.accountType == AccountType.CASH -> "Online → Cash"
        else -> "Bank → Bank"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = AppColors.Teal)
                Spacer(Modifier.width(8.dp))
                Text("Transfer Money")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (active.size < 2) {
                    Text(
                        "Add at least 2 active accounts (for example, a Bank account and a Cash account) to transfer money between them.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.Warning
                    )
                } else {
                    // Quick preset chips for Cash -> Online / Online -> Cash / Bank -> Bank
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val firstCash = active.firstOrNull { it.accountType == AccountType.CASH }
                        val firstOnline = active.firstOrNull { it.accountType != AccountType.CASH }
                        val onlineAccounts = active.filter { it.accountType != AccountType.CASH }
                        if (firstOnline != null && firstCash != null) {
                            FilterChip(
                                selected = modeLabel == "Online → Cash",
                                onClick = {
                                    sourceId = firstOnline.accountId
                                    destId = firstCash.accountId
                                },
                                label = { Text("Online → Cash") }
                            )
                            FilterChip(
                                selected = modeLabel == "Cash → Online",
                                onClick = {
                                    sourceId = firstCash.accountId
                                    destId = firstOnline.accountId
                                },
                                label = { Text("Cash → Online") }
                            )
                        }
                        if (onlineAccounts.size >= 2) {
                            FilterChip(
                                selected = modeLabel == "Bank → Bank",
                                onClick = {
                                    sourceId = onlineAccounts[0].accountId
                                    destId = onlineAccounts[1].accountId
                                },
                                label = { Text("Bank → Bank") }
                            )
                        }
                    }

                    Text("From", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        active.forEach { acc ->
                            FilterChip(
                                selected = sourceId == acc.accountId,
                                onClick = {
                                    sourceId = acc.accountId
                                    if (destId == acc.accountId) {
                                        destId = active.firstOrNull { it.accountId != acc.accountId }?.accountId.orEmpty()
                                    }
                                },
                                leadingIcon = {
                                    BankLogoBadge(acc.bankCode, acc.accountName, acc.accountType, acc.accountColor, size = 20.dp)
                                },
                                label = { Text(acc.accountName) }
                            )
                        }
                    }

                    Text("To", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        active.filter { it.accountId != sourceId }.forEach { acc ->
                            FilterChip(
                                selected = destId == acc.accountId,
                                onClick = { destId = acc.accountId },
                                leadingIcon = {
                                    BankLogoBadge(acc.bankCode, acc.accountName, acc.accountType, acc.accountColor, size = 20.dp)
                                },
                                label = { Text(acc.accountName) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        label = { Text("Amount (${currency.symbol})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note (optional, e.g. ATM withdrawal)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "$modeLabel · $nowLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppColors.Teal
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onTransfer(sourceId, destId, amount, note) },
                enabled = active.size >= 2 && sourceId.isNotBlank() && destId.isNotBlank() && sourceId != destId && amount.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Teal)
            ) { Text("Transfer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
