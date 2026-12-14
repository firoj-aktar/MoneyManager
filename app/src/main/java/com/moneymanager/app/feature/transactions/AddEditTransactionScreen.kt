package com.moneymanager.app.feature.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.AppIcons
import com.moneymanager.app.core.designsystem.IconBadge
import com.moneymanager.app.core.designsystem.NumericAmountKeypad
import com.moneymanager.app.core.designsystem.PremiumCard
import com.moneymanager.app.core.designsystem.tabular
import com.moneymanager.app.core.designsystem.transactionTypeColor
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.Category
import com.moneymanager.app.core.model.CurrencyCode
import com.moneymanager.app.core.model.DateFormatPreference
import com.moneymanager.app.core.model.PaymentMethod
import com.moneymanager.app.core.model.TransactionType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditTransactionScreen(
    form: AddEditTransactionState,
    accounts: List<Account>,
    categories: List<Category>,
    currency: CurrencyCode,
    dateFormat: DateFormatPreference,
    onTypeChange: (TransactionType) -> Unit,
    onDigit: (String) -> Unit,
    onDecimal: () -> Unit,
    onBackspace: () -> Unit,
    onClearAmount: () -> Unit,
    onCategoryChange: (String) -> Unit,
    onAccountChange: (String) -> Unit,
    onDestAccountChange: (String) -> Unit,
    onDateChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onTagsChange: (String) -> Unit,
    onPaymentMethodChange: (PaymentMethod) -> Unit,
    onRefundToggle: (Boolean) -> Unit,
    onSave: () -> Unit,
    onCreateAccountShortcut: () -> Unit,
    onBack: () -> Unit
) {
    var showDatePicker by remember { mutableStateOf(false) }
    val activeAccounts = remember(accounts) { accounts.filter { it.isActive } }
    val matchingCategories = remember(categories, form.type) {
        categories.filter { it.type == form.type }
    }
    val accent = transactionTypeColor(form.type)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (form.existingId == null) "Add ${form.type.label}" else "Edit ${form.type.label}")
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Type selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TransactionType.entries.forEach { t ->
                    val selected = form.type == t
                    FilterChip(
                        selected = selected,
                        onClick = { onTypeChange(t) },
                        label = {
                            Text(t.label, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                        },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = transactionTypeColor(t),
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            // Amount display + custom keypad
            PremiumCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "${currency.symbol}${form.amountInput.ifEmpty { "0.00" }}",
                        style = MaterialTheme.typography.displaySmall.tabular(),
                        color = accent
                    )
                    NumericAmountKeypad(
                        onDigit = onDigit,
                        onDecimal = onDecimal,
                        onBackspace = onBackspace,
                        onClear = onClearAmount
                    )
                }
            }

            if (activeAccounts.isEmpty()) {
                PremiumCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Create an account before recording transactions.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Button(onClick = onCreateAccountShortcut) {
                            Text("Create Account")
                        }
                    }
                }
            }

            // Account selector
            if (activeAccounts.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (form.type == TransactionType.TRANSFER) "From Account" else "Account",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activeAccounts.forEach { acc ->
                            FilterChip(
                                selected = form.accountId == acc.accountId,
                                onClick = { onAccountChange(acc.accountId) },
                                label = { Text(acc.accountName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                }
            }

            // Destination account for transfer
            if (form.type == TransactionType.TRANSFER && activeAccounts.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(text = "To Account", style = MaterialTheme.typography.titleSmall)
                    val destCandidates = activeAccounts.filter { it.accountId != form.accountId }
                    if (destCandidates.isEmpty()) {
                        Text(
                            "Add a second active account to make transfers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.Warning
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            destCandidates.forEach { acc ->
                                FilterChip(
                                    selected = form.destinationAccountId == acc.accountId,
                                    onClick = { onDestAccountChange(acc.accountId) },
                                    label = { Text(acc.accountName) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AppColors.Teal,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Category selector (Income / Expense only)
            if (form.type != TransactionType.TRANSFER) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(text = "Category", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        matchingCategories.forEach { cat ->
                            val selected = form.categoryId == cat.categoryId
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clickable { onCategoryChange(cat.categoryId) }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                IconBadge(
                                    icon = AppIcons.byKey(cat.icon),
                                    tint = if (selected) Color.White else Color(cat.color),
                                    backgroundColor = if (selected) Color(cat.color) else Color(cat.color).copy(alpha = 0.14f),
                                    size = 44.dp
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Date Picker row
            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.CalendarToday, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Date: ${DateTimeUtils.formatDate(form.transactionDate, dateFormat)}")
            }

            // Payment method
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text = "Payment Method", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaymentMethod.entries.forEach { method ->
                        FilterChip(
                            selected = form.paymentMethod == method,
                            onClick = { onPaymentMethodChange(method) },
                            label = { Text(method.label) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = form.description,
                onValueChange = onDescriptionChange,
                label = { Text("Description") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = form.notes,
                onValueChange = onNotesChange,
                label = { Text("Notes (optional)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            OutlinedTextField(
                value = form.tagsInput,
                onValueChange = onTagsChange,
                label = { Text("Tags (comma separated, optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            if (form.type != TransactionType.TRANSFER) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Refund / Reversal", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Explicitly tag this transaction as a refund or reversal entry.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = form.isRefundOrReversal, onCheckedChange = onRefundToggle)
                }
            }

            if (!form.errorMessage.isNullOrBlank()) {
                Text(
                    text = form.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.Expense
                )
            }

            Button(
                onClick = onSave,
                enabled = !form.isSubmitting && activeAccounts.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    when {
                        form.isSubmitting -> "Saving..."
                        form.existingId == null -> "Save ${form.type.label}"
                        else -> "Update ${form.type.label}"
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showDatePicker) {
        val initialMs = DateTimeUtils.isoDateToUtcEpochMillis(form.transactionDate)
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMs)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { ms ->
                        onDateChange(DateTimeUtils.epochMillisToIsoDate(ms))
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
