package com.moneymanager.app.core.designsystem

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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.common.MoneyFormatter
import com.moneymanager.app.core.domain.CashDenominationCalculator
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.AccountType
import com.moneymanager.app.core.model.CashDenominationBreakdown
import com.moneymanager.app.core.model.CashDenominationKind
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
    val autoMonthlyDayInput: String,
    val includeInTotal: Boolean = true
)

/**
 * Compact, interactive modal for adding/editing Indian & international banks, wallets, or Cash.
 * - First row: Radio buttons (Bank / Online vs Cash).
 * - Compact search box with search icon on the RIGHT side.
 * - When an existing bank is picked from the list, its logo and name are locked/disabled.
 * - Manual custom bank toggle unlocks name entry and logo accent color selection.
 * - Purpose selector (Salary, Savings, Current, Business, Joint, FD, RD, NRE/NRO, Credit Card, Wallet, Other).
 * - Cash mode shows selectable money-style logos.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditBankOrCashDialog(
    existing: Account?,
    currency: CurrencyCode,
    existingAccounts: List<Account> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (BankAccountFormInput) -> Unit
) {
    var isCashMode by remember { mutableStateOf(existing?.accountType == AccountType.CASH) }
    var useCustomBankName by remember {
        mutableStateOf(
            existing != null && existing.accountType != AccountType.CASH && existing.bankCode == null
        )
    }
    var searchQuery by remember { mutableStateOf("") }
    var selectedBankCode by remember { mutableStateOf(existing?.bankCode) }
    var name by remember { mutableStateOf(existing?.accountName ?: "") }
    var type by remember { mutableStateOf(existing?.accountType ?: AccountType.SAVINGS) }
    var cashIconKey by remember {
        mutableStateOf(
            if (existing?.accountType == AccountType.CASH) existing.accountIcon.ifBlank { "payments" }
            else "payments"
        )
    }
    var addedMoney by remember {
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
    var includeInTotal by remember { mutableStateOf(existing?.includeInTotal ?: true) }

    val otherAccounts = remember(existingAccounts, existing?.accountId) {
        existingAccounts.filter { it.accountId != existing?.accountId }
    }
    fun normName(s: String): String = s.trim().lowercase().replace(Regex("\\s+"), " ")
    fun kindGroup(t: AccountType): String = if (t == AccountType.CREDIT_CARD) "CARD" else "BANK"

    val effectiveType = if (isCashMode) AccountType.CASH else type
    val effectiveBankCode = if (isCashMode) "cash" else if (useCustomBankName) null else selectedBankCode

    val sameBankExistsAsBank = !isCashMode && !useCustomBankName && selectedBankCode != null &&
        otherAccounts.any {
            it.bankCode?.equals(selectedBankCode, ignoreCase = true) == true && kindGroup(it.accountType) == "BANK"
        }
    val sameBankExistsAsCard = !isCashMode && !useCustomBankName && selectedBankCode != null &&
        otherAccounts.any {
            it.bankCode?.equals(selectedBankCode, ignoreCase = true) == true && kindGroup(it.accountType) == "CARD"
        }

    val nameConflict = name.isNotBlank() && otherAccounts.any { normName(it.accountName) == normName(name) }
    val duplicateError: String? = when {
        nameConflict -> "An account named '${name.trim()}' already exists. Name must be different."
        !isCashMode && !useCustomBankName && selectedBankCode != null && kindGroup(effectiveType) == "CARD" && sameBankExistsAsCard ->
            "This bank's Credit Card is already added. Choose a different card or edit the existing one."
        !isCashMode && !useCustomBankName && selectedBankCode != null && kindGroup(effectiveType) == "BANK" && sameBankExistsAsBank ->
            "This bank account is already added. To add its Credit Card, select 'Credit Card' below."
        else -> null
    }

    // Unlock name editing for custom bank, cash, OR Credit Card mode (so cards can be uniquely named like "SBI SimplyCLICK Card")
    val existingBankSelected = !isCashMode && !useCustomBankName && selectedBankCode != null && type != AccountType.CREDIT_CARD
    val suggestions = remember(searchQuery, isCashMode) {
        IndianBankCatalog.search(searchQuery, onlyCash = isCashMode)
    }

    CompactInteractiveDialog(
        title = when {
            existing != null -> "Edit ${existing.accountName}"
            isCashMode -> "Add Cash Account"
            type == AccountType.CREDIT_CARD -> "Add Credit Card"
            else -> "Add Bank / Online Account"
        },
        onDismiss = onDismiss,
        leadingContent = {
            BankLogoBadge(
                bankCode = if (isCashMode) "cash" else selectedBankCode,
                accountName = name.ifBlank { if (isCashMode) "Cash" else "BK" },
                accountType = effectiveType,
                fallbackColor = selectedColor,
                cashIconKey = cashIconKey,
                size = 30.dp
            )
        },
        headerGradientColors = when {
            isCashMode -> listOf(Color(0xFF0E6B47), AppColors.Income)
            type == AccountType.CREDIT_CARD -> listOf(Color(0xFF4C1D95), Color(0xFF7C3AED))
            else -> AppColors.HeaderGradient
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        BankAccountFormInput(
                            existingId = existing?.accountId,
                            name = name.trim(),
                            type = effectiveType,
                            openingBalanceInput = addedMoney,
                            color = selectedColor,
                            icon = if (isCashMode) cashIconKey else "account_balance",
                            bankCode = effectiveBankCode,
                            autoDepositEnabled = autoEnabled,
                            autoMonthlyAmountInput = autoAmount,
                            autoMonthlyDayInput = autoDay,
                            includeInTotal = includeInTotal
                        )
                    )
                },
                enabled = name.isNotBlank() && duplicateError == null,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 36.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (type == AccountType.CREDIT_CARD && !isCashMode) Color(0xFF7C3AED) else AppColors.Teal
                )
            ) {
                Text(if (existing == null) "Save" else "Update", style = MaterialTheme.typography.labelMedium)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 36.dp)
            ) {
                Text("Cancel", style = MaterialTheme.typography.labelMedium)
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Line 1: Radio Buttons (Bank / Online vs Cash)
            if (existing == null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        InteractiveRadioOption(
                            label = "Bank / Online",
                            selected = !isCashMode,
                            accent = AppColors.Teal,
                            onClick = {
                                isCashMode = false
                                if (type == AccountType.CASH) type = AccountType.SAVINGS
                                if (selectedBankCode == "cash") {
                                    selectedBankCode = null
                                    name = ""
                                }
                            }
                        )
                        InteractiveRadioOption(
                            label = "Cash",
                            selected = isCashMode,
                            accent = AppColors.Income,
                            onClick = {
                                isCashMode = true
                                useCustomBankName = false
                                type = AccountType.CASH
                                selectedBankCode = "cash"
                                selectedColor = IndianBankCatalog.cashLogoOptions
                                    .find { it.iconKey == cashIconKey }?.primaryColor ?: 0xFF16A36A
                                if (name.isBlank() || IndianBankCatalog.byCode(selectedBankCode) != null) {
                                    name = "Cash in Hand"
                                }
                            }
                        )
                    }
                }
            }

            if (!isCashMode) {
                // Unified compact search box with search icon on RIGHT side
                AppSearchField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholderText = "Search Indian & global banks (SBI, HDFC, HSBC, Fi...)"
                )

                // Bank Suggestion List
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 136.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                ) {
                    LazyColumn(modifier = Modifier.padding(4.dp)) {
                        items(suggestions, key = { it.code }) { bank ->
                            val isSelected = selectedBankCode == bank.code && !useCustomBankName
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isSelected) AppColors.Teal.copy(alpha = 0.14f)
                                        else Color.Transparent
                                    )
                                    .clickable {
                                        useCustomBankName = false
                                        selectedBankCode = bank.code
                                        selectedColor = bank.primaryColor
                                        val alreadyHasBank = otherAccounts.any {
                                            it.bankCode?.equals(bank.code, ignoreCase = true) == true && kindGroup(it.accountType) == "BANK"
                                        }
                                        val alreadyHasCard = otherAccounts.any {
                                            it.bankCode?.equals(bank.code, ignoreCase = true) == true && kindGroup(it.accountType) == "CARD"
                                        }
                                        if (alreadyHasBank && !alreadyHasCard) {
                                            type = AccountType.CREDIT_CARD
                                            name = "${bank.name} Credit Card"
                                        } else {
                                            type = bank.defaultAccountType
                                            name = bank.name
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BankLogoBadge(
                                    bankCode = bank.code,
                                    accountName = bank.name,
                                    accountType = bank.defaultAccountType,
                                    fallbackColor = bank.primaryColor,
                                    size = 28.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bank.name, style = MaterialTheme.typography.bodySmall, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal)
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
                                    "Bank not found — tick 'Custom bank name' below to add it manually.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    }
                }

                // Toggle for manual custom bank name when bank isn't in list
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            useCustomBankName = !useCustomBankName
                            if (useCustomBankName) {
                                selectedBankCode = null
                                name = ""
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = useCustomBankName,
                        onCheckedChange = { checked ->
                            useCustomBankName = checked
                            if (checked) {
                                selectedBankCode = null
                                name = ""
                            }
                        },
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Bank not in list? Add custom name manually",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Live Emblem + Bank/Cash Name Field (DISABLED when existing bank is selected!)
            Row(verticalAlignment = Alignment.CenterVertically) {
                BankLogoBadge(
                    bankCode = if (isCashMode) "cash" else selectedBankCode,
                    accountName = name.ifBlank { if (isCashMode) "Cash" else "BK" },
                    accountType = if (isCashMode) AccountType.CASH else type,
                    fallbackColor = selectedColor,
                    cashIconKey = cashIconKey,
                    size = 40.dp
                )
                Spacer(Modifier.width(8.dp))
                AppTextField(
                    value = name,
                    onValueChange = { if (!existingBankSelected) name = it },
                    enabled = !existingBankSelected,
                    label = {
                        Text(
                            when {
                                isCashMode -> "Cash Name"
                                existingBankSelected -> "Bank Name (Locked)"
                                else -> "Custom Bank Name"
                            }
                        )
                    },
                    trailingIcon = {
                        if (existingBankSelected) {
                            Icon(Icons.Rounded.Lock, contentDescription = "Locked", modifier = Modifier.size(16.dp))
                        }
                    },
                    singleLine = true,
                    isError = duplicateError != null,
                    modifier = Modifier.weight(1f)
                )
            }

            if (duplicateError != null) {
                Surface(
                    color = AppColors.Expense.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = duplicateError,
                        style = MaterialTheme.typography.labelSmall,
                        color = AppColors.Expense,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            } else if (!isCashMode && type == AccountType.CREDIT_CARD && sameBankExistsAsBank) {
                Surface(
                    color = Color(0xFF7C3AED).copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AccountTypeHighlightBadge(AccountType.CREDIT_CARD)
                        Text(
                            text = "Same bank allowed! Clearly marked as Credit Card separately from your Bank account.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF7C3AED)
                        )
                    }
                }
            }

            // Cash Mode: Selectable money-look logo icons
            if (isCashMode) {
                Text("Select Cash / Money Logo", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IndianBankCatalog.cashLogoOptions.forEach { opt ->
                        val selected = cashIconKey == opt.iconKey
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) AppColors.Income.copy(alpha = 0.14f) else Color.Transparent
                                )
                                .border(
                                    width = if (selected) 1.5.dp else 0.dp,
                                    color = if (selected) AppColors.Income else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    cashIconKey = opt.iconKey
                                    selectedColor = opt.primaryColor
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            BankLogoBadge(
                                bankCode = "cash",
                                accountName = opt.label,
                                accountType = AccountType.CASH,
                                fallbackColor = opt.primaryColor,
                                cashIconKey = opt.iconKey,
                                size = 34.dp
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(opt.label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            } else {
                // Account purpose / sub-type chips in responsive phone-width grid (2 initial rows + Show More)
                Text("Bank Account Type", style = MaterialTheme.typography.labelMedium)
                DynamicWrapExpandableChips(
                    items = IndianBankCatalog.bankPurposeTypes,
                    initialVisibleCount = 6,
                    horizontalSpacing = 7.dp,
                    verticalSpacing = 7.dp,
                    accentColor = AppColors.Teal
                ) { purpose ->
                    val isCard = purpose == AccountType.CREDIT_CARD
                    val chipColor = accountTypeAccentColor(purpose)
                    ColorfulBorderOptionChip(
                        label = purpose.label,
                        selected = type == purpose,
                        accent = chipColor,
                        onClick = {
                            val prevWasCard = type == AccountType.CREDIT_CARD
                            type = purpose
                            if (isCard && !prevWasCard && !useCustomBankName && selectedBankCode != null) {
                                if (!name.contains("card", ignoreCase = true) && name.isNotBlank()) {
                                    name = "$name Credit Card"
                                }
                            } else if (!isCard && prevWasCard && !useCustomBankName && selectedBankCode != null) {
                                val catalog = IndianBankCatalog.byCode(selectedBankCode)
                                if (catalog != null) name = catalog.name
                            }
                        }
                    )
                }
            }

            // Logo accent color picker — ONLY shown when adding custom bank name or Cash (disabled for existing bank!)
            if (useCustomBankName || isCashMode) {
                Text("Logo Color", style = MaterialTheme.typography.labelMedium)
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
            }

            AppTextField(
                value = addedMoney,
                onValueChange = { addedMoney = it },
                label = { Text("Added Money (${currency.symbol})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Include / Exclude from Total Balance (account stays fully usable!)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        (if (includeInTotal) AppColors.Teal else AppColors.Warning).copy(alpha = 0.55f),
                        RoundedCornerShape(12.dp)
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            "Include in Total Balance",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            if (includeInTotal) "Counted in dashboard Total & Banks/Cash subtotals."
                            else "Hidden from Total Balance. Still usable for Income, Expense & Transfers!",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (includeInTotal) MaterialTheme.colorScheme.onSurfaceVariant else AppColors.Warning
                        )
                    }
                    Switch(
                        checked = includeInTotal,
                        onCheckedChange = { includeInTotal = it },
                        colors = highVisibilitySwitchColors(AppColors.Teal)
                    )
                }
            }

            // Auto-add fixed monthly deposit toggle
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Add Every Month", style = MaterialTheme.typography.labelLarge)
                            Text(
                                "Credit a fixed amount monthly (salary / allowance).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = autoEnabled,
                            onCheckedChange = { autoEnabled = it },
                            colors = highVisibilitySwitchColors(AppColors.Teal)
                        )
                    }
                    if (autoEnabled) {
                        var showDayPicker by remember { mutableStateOf(false) }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppTextField(
                                value = autoAmount,
                                onValueChange = { autoAmount = it },
                                label = { Text("Amount (${currency.symbol})") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1.3f)
                            )
                            Surface(
                                onClick = { showDayPicker = true },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(top = 8.dp)
                                    .height(52.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.CalendarMonth,
                                        contentDescription = "Pick monthly day",
                                        tint = AppColors.Teal,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        "Day ${autoDay.ifBlank { "1" }}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        if (showDayPicker) {
                            ColorfulDayOfMonthPickerDialog(
                                title = "Auto-Add Monthly Day",
                                initialDay = autoDay.toIntOrNull() ?: 1,
                                onDismiss = { showDayPicker = false },
                                onDaySelected = { picked ->
                                    autoDay = picked.toString()
                                    showDayPicker = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact interactive manual amount addition modal storing exact date & 12-hour timestamp.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickAddAmountDialog(
    account: Account,
    currency: CurrencyCode,
    onDismiss: () -> Unit,
    onConfirm: (amountInput: String, note: String, cashBreakdown: CashDenominationBreakdown?) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var cashCounts by remember(account.accountId) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var showCashCounts by remember(account.accountId) { mutableStateOf(false) }
    var amountMode by remember(account.accountId) { mutableStateOf("DIRECT") } // DIRECT, COUNT
    val isIndianCashAccount = account.accountType == AccountType.CASH && currency == CurrencyCode.INR
    val countedCash = CashDenominationCalculator.fromInputMap(cashCounts)
    val countedTotalMinorUnits = CashDenominationCalculator.totalMinorUnits(countedCash)
    val enteredAmountMinorUnits = MoneyFormatter.parseToMinorUnits(amount)
    val cashCountMatchesAmount = !isIndianCashAccount ||
        countedCash.isEmpty() ||
        enteredAmountMinorUnits == countedTotalMinorUnits
    val nowLabel = remember { DateTimeUtils.formatDateTime(DateTimeUtils.nowUtcIso()) }
    val quickAmounts = remember(currency) {
        when (currency) {
            CurrencyCode.INR -> listOf(100L, 200L, 500L, 1000L, 2000L)
            CurrencyCode.USD -> listOf(5L, 10L, 20L, 50L, 100L)
            CurrencyCode.EUR -> listOf(5L, 10L, 20L, 50L, 100L)
            else -> listOf(10L, 20L, 50L, 100L, 500L)
        }
    }

    CompactInteractiveDialog(
        title = "Add Money - ${account.accountName}",
        onDismiss = onDismiss,
        leadingContent = {
            BankLogoBadge(
                bankCode = account.bankCode,
                accountName = account.accountName,
                accountType = account.accountType,
                fallbackColor = account.accountColor,
                cashIconKey = account.accountIcon,
                size = 28.dp
            )
        },
        headerGradientColors = listOf(Color(0xFF0E6B47), AppColors.Income),
        confirmButton = {
            val savedBreakdown = if (isIndianCashAccount && countedCash.isNotEmpty()) {
                CashDenominationBreakdown(tendered = countedCash)
            } else {
                null
            }
            Button(
                onClick = { onConfirm(amount, note, savedBreakdown) },
                enabled = amount.isNotBlank() && cashCountMatchesAmount,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 36.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Income)
            ) { Text("Add Now", style = MaterialTheme.typography.labelMedium) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 36.dp)
            ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Timestamp: $nowLabel",
                style = MaterialTheme.typography.labelSmall,
                color = AppColors.Teal
            )
            if (isIndianCashAccount) {
                Text("How do you want to add cash?", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ColorfulBorderOptionChip(
                        label = "Direct amount",
                        selected = amountMode == "DIRECT",
                        accent = AppColors.Teal,
                        onClick = { amountMode = "DIRECT" }
                    )
                    ColorfulBorderOptionChip(
                        label = "Count notes & coins",
                        selected = amountMode == "COUNT",
                        accent = AppColors.Income,
                        onClick = { amountMode = "COUNT"; showCashCounts = true }
                    )
                }
            }
            AppTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text("Amount (${currency.symbol})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Quick choose amount", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                quickAmounts.forEach { qa ->
                    val label = "${currency.symbol}$qa"
                    ColorfulBorderOptionChip(
                        label = label,
                        selected = enteredAmountMinorUnits == qa * 100L,
                        accent = Color(0xFF0284C7),
                        onClick = { amount = MoneyFormatter.minorToEditableString(qa * 100L) }
                    )
                }
            }
            if (isIndianCashAccount) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Cash denominations (optional)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Count notes and coins to calculate the total.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = { showCashCounts = !showCashCounts; if (showCashCounts) amountMode = "COUNT" },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(if (showCashCounts) "Hide" else "Count cash")
                    }
                }
                if (showCashCounts || amountMode == "COUNT") {
                    CashDenominationCountFields(
                        title = "Cash received",
                        counts = cashCounts,
                        isChangeReturned = false,
                        onCountChange = { kind, denomination, count, _ ->
                            val key = CashDenominationCalculator.inputKey(kind, denomination)
                            cashCounts = cashCounts + (key to count.filter(Char::isDigit).take(5))
                        }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Counted total", style = MaterialTheme.typography.titleSmall)
                        Text(
                            MoneyFormatter.format(countedTotalMinorUnits, currency),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = AppColors.Teal
                        )
                    }
                    if (
                        countedTotalMinorUnits > 0L &&
                        enteredAmountMinorUnits != countedTotalMinorUnits
                    ) {
                        Text(
                            "Counted total differs from the amount above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = {
                                amount = MoneyFormatter.minorToEditableString(countedTotalMinorUnits)
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Use counted total")
                        }
                    }
                }
            }
            AppTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional, e.g. Salary / Cash Deposit)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Compact interactive transfer modal supporting Bank → Bank, Online → Cash, and Cash → Online.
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
    val srcAvailMinor = if (srcAcc != null && srcAcc.accountType != AccountType.CREDIT_CARD) {
        srcAcc.currentBalanceMinorUnits
    } else null
    val parsedAmtMinor = MoneyFormatter.parseToMinorUnits(amount) ?: 0L
    val exceedsBalance = srcAvailMinor != null && parsedAmtMinor > srcAvailMinor
    val modeLabel = when {
        srcAcc?.accountType == AccountType.CASH && dstAcc != null && dstAcc.accountType != AccountType.CASH -> "Cash → Online"
        srcAcc != null && srcAcc.accountType != AccountType.CASH && dstAcc?.accountType == AccountType.CASH -> "Online → Cash"
        else -> "Bank → Bank"
    }

    CompactInteractiveDialog(
        title = "Transfer Money ($modeLabel)",
        onDismiss = onDismiss,
        leadingContent = {
            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        },
        confirmButton = {
            Button(
                onClick = { onTransfer(sourceId, destId, amount, note) },
                enabled = active.size >= 2 && sourceId.isNotBlank() && destId.isNotBlank() && sourceId != destId && amount.isNotBlank() && !exceedsBalance,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AppColors.Teal,
                    disabledContainerColor = AppColors.Teal.copy(alpha = 0.16f),
                    disabledContentColor = AppColors.Teal
                )
            ) { Text("Transfer", style = MaterialTheme.typography.labelMedium) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 36.dp)
            ) { Text("Cancel", style = MaterialTheme.typography.labelMedium) }
        }
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (active.size < 2) {
                Text(
                    "Activate at least 2 accounts (e.g. a Bank and Cash) to transfer money.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.Warning
                )
            } else {
                DynamicWrapExpandableChips(
                    items = buildList {
                        val firstCash = active.firstOrNull { it.accountType == AccountType.CASH }
                        val firstOnline = active.firstOrNull { it.accountType != AccountType.CASH }
                        val onlineAccounts = active.filter { it.accountType != AccountType.CASH }
                        if (firstOnline != null && firstCash != null) {
                            add(Triple("Online → Cash", firstOnline.accountId to firstCash.accountId, Color(0xFFD97706)))
                            add(Triple("Cash → Online", firstCash.accountId to firstOnline.accountId, AppColors.Income))
                        }
                        if (onlineAccounts.size >= 2) {
                            add(Triple("Bank → Bank", onlineAccounts[0].accountId to onlineAccounts[1].accountId, Color(0xFF4F46E5)))
                        }
                    },
                    horizontalSpacing = 7.dp,
                    verticalSpacing = 7.dp
                ) { (label, ids, chipColor) ->
                    ColorfulBorderOptionChip(
                        label = label,
                        selected = modeLabel == label,
                        accent = chipColor,
                        onClick = { sourceId = ids.first; destId = ids.second }
                    )
                }

                Text("From", style = MaterialTheme.typography.labelMedium)
                DynamicWrapExpandableChips(
                    items = active,
                    horizontalSpacing = 7.dp,
                    verticalSpacing = 7.dp
                ) { acc ->
                    ColorfulBorderOptionChip(
                        label = acc.accountName,
                        selected = sourceId == acc.accountId,
                        accent = Color(acc.accountColor),
                        onClick = {
                            sourceId = acc.accountId
                            if (destId == acc.accountId) {
                                destId = active.firstOrNull { it.accountId != acc.accountId }?.accountId.orEmpty()
                            }
                        },
                        leadingContent = {
                            BankLogoBadge(acc.bankCode, acc.accountName, acc.accountType, acc.accountColor, acc.accountIcon, size = 18.dp)
                        }
                    )
                }

                Text("To", style = MaterialTheme.typography.labelMedium)
                DynamicWrapExpandableChips(
                    items = active.filter { it.accountId != sourceId },
                    horizontalSpacing = 7.dp,
                    verticalSpacing = 7.dp
                ) { acc ->
                    ColorfulBorderOptionChip(
                        label = acc.accountName,
                        selected = destId == acc.accountId,
                        accent = Color(acc.accountColor),
                        onClick = { destId = acc.accountId },
                        leadingContent = {
                            BankLogoBadge(acc.bankCode, acc.accountName, acc.accountType, acc.accountColor, acc.accountIcon, size = 18.dp)
                        }
                    )
                }

                val srcAvailLabel = if (srcAvailMinor != null && srcAcc != null) {
                    MoneyFormatter.format(srcAvailMinor.coerceAtLeast(0L), currency, maskBalance = false)
                } else null
                AppTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount (${currency.symbol})") },
                    isError = exceedsBalance,
                    supportingText = if (srcAvailLabel != null && srcAcc != null) {
                        {
                            Text(
                                if (exceedsBalance) "Insufficient balance in ${srcAcc.accountName}! Available: $srcAvailLabel"
                                else "Available in ${srcAcc.accountName}: $srcAvailLabel"
                            )
                        }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                AppTextField(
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
    }
}
