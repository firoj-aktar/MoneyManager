package com.moneymanager.app.feature.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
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
import com.moneymanager.app.core.designsystem.AppColors
import com.moneymanager.app.core.designsystem.ConfirmDialog
import com.moneymanager.app.core.designsystem.EmptyStateView
import com.moneymanager.app.core.designsystem.LoadingView
import com.moneymanager.app.core.designsystem.StatusPill
import com.moneymanager.app.core.designsystem.tabular
import com.moneymanager.app.core.designsystem.transactionTypeColor
import com.moneymanager.app.core.model.Transaction
import com.moneymanager.app.core.model.TransactionSort
import com.moneymanager.app.core.model.TransactionType
import com.moneymanager.app.feature.dashboard.TransactionRowCard
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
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
    onAddTransaction: () -> Unit
) {
    var showSortMenu by remember { mutableStateOf(false) }
    var showAccountMenu by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    if (!state.isLoaded) {
        LoadingView()
        return
    }

    val catMap = remember(state.categories) { state.categories.associateBy { it.categoryId } }
    val accMap = remember(state.accounts) { state.accounts.associateBy { it.accountId } }
    val hasActiveFilter = state.query.type != null ||
        state.query.categoryId != null ||
        state.query.accountId != null ||
        state.query.startDate != null ||
        state.query.searchQuery.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header + Search
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Transactions",
                    style = MaterialTheme.typography.headlineSmall
                )
                Row {
                    IconButton(onClick = { showSortMenu = true }) {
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

            OutlinedTextField(
                value = state.query.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search description, category, account, tags...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.query.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = state.query.type == null,
                    onClick = { onTypeFilter(null) },
                    label = { Text("All") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
                TransactionType.entries.forEach { type ->
                    FilterChip(
                        selected = state.query.type == type,
                        onClick = { onTypeFilter(if (state.query.type == type) null else type) },
                        label = { Text(type.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = transactionTypeColor(type),
                            selectedLabelColor = Color.White
                        )
                    )
                }

                // Account Filter
                FilterChip(
                    selected = state.query.accountId != null,
                    onClick = { showAccountMenu = true },
                    leadingIcon = { Icon(Icons.Rounded.FilterList, contentDescription = null) },
                    label = {
                        Text(state.query.accountId?.let { accMap[it]?.accountName } ?: "Account")
                    }
                )
                DropdownMenu(expanded = showAccountMenu, onDismissRequest = { showAccountMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("All Accounts") },
                        onClick = { onAccountFilter(null); showAccountMenu = false }
                    )
                    state.accounts.forEach { acc ->
                        DropdownMenuItem(
                            text = { Text(acc.accountName) },
                            onClick = { onAccountFilter(acc.accountId); showAccountMenu = false }
                        )
                    }
                }

                // Category Filter
                FilterChip(
                    selected = state.query.categoryId != null,
                    onClick = { showCategoryMenu = true },
                    label = {
                        Text(state.query.categoryId?.let { catMap[it]?.name } ?: "Category")
                    }
                )
                DropdownMenu(expanded = showCategoryMenu, onDismissRequest = { showCategoryMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("All Categories") },
                        onClick = { onCategoryFilter(null); showCategoryMenu = false }
                    )
                    state.categories.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text("${cat.name} (${cat.type.label})") },
                            onClick = { onCategoryFilter(cat.categoryId); showCategoryMenu = false }
                        )
                    }
                }

                FilterChip(
                    selected = state.query.startDate != null,
                    onClick = { showDatePicker = true },
                    label = {
                        Text(
                            if (state.query.startDate != null && state.query.endDate != null) {
                                "${DateTimeUtils.formatShortDayMonth(state.query.startDate.toString())} - ${DateTimeUtils.formatShortDayMonth(state.query.endDate.toString())}"
                            } else "Date Range"
                        )
                    }
                )

                if (hasActiveFilter) {
                    TextButton(onClick = onClearFilters) {
                        Text("Reset")
                    }
                }
            }
        }

        if (state.transactions.isEmpty()) {
            EmptyStateView(
                title = if (hasActiveFilter) "No Matching Transactions" else "No Transactions Recorded",
                subtitle = if (hasActiveFilter) {
                    "Try adjusting your search or filter criteria."
                } else {
                    "Add an income, expense, or account transfer to start building your history."
                },
                actionLabel = if (hasActiveFilter) "Clear Filters" else "Add Transaction",
                onAction = if (hasActiveFilter) onClearFilters else onAddTransaction
            )
        } else {
            val grouped = remember(state.transactions, state.query.sort) {
                if (state.query.sort == TransactionSort.NEWEST || state.query.sort == TransactionSort.OLDEST) {
                    state.transactions.groupBy { it.transactionDate }
                } else {
                    mapOf("Results (${state.transactions.size})" to state.transactions)
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                grouped.forEach { (groupKey, itemsInGroup) ->
                    item(key = "hdr_$groupKey") {
                        val headerText = if (groupKey.startsWith("Results")) {
                            groupKey
                        } else {
                            DateTimeUtils.friendlyDateHeader(groupKey, state.settings.dateFormat)
                        }
                        Text(
                            text = headerText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    }
                    items(itemsInGroup, key = { it.transactionId }) { tx ->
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
                            maskBalance = state.balanceMasked,
                            onClick = { onSelectTransaction(tx) }
                        )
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
                Text(
                    text = MoneyFormatter.format(selected.amountMinorUnits, state.settings.currency),
                    style = MaterialTheme.typography.displaySmall.tabular(),
                    color = transactionTypeColor(selected.transactionType)
                )
                Text(
                    text = selected.description.ifBlank { cat?.name ?: selected.transactionType.label },
                    style = MaterialTheme.typography.titleLarge
                )
                DetailRow("Date", DateTimeUtils.formatDate(selected.transactionDate, state.settings.dateFormat))
                DetailRow("Recorded", DateTimeUtils.formatDateTime(selected.createdAt, state.settings.dateFormat))
                if (cat != null) DetailRow("Category", cat.name)
                DetailRow(
                    if (selected.transactionType == TransactionType.TRANSFER) "From Account" else "Account",
                    acc?.accountName ?: "Unknown"
                )
                if (dest != null) DetailRow("To Account", dest.accountName)
                DetailRow("Payment Method", selected.paymentMethod.label)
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
        val picker = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val s = picker.selectedStartDateMillis?.let {
                        Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    val e = picker.selectedEndDateMillis?.let {
                        Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    onDateRangeFilter(s, e)
                    showDatePicker = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DateRangePicker(state = picker, modifier = Modifier.weight(1f))
        }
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
